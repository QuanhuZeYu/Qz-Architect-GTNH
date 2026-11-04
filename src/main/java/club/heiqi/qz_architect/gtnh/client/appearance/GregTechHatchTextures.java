package club.heiqi.qz_architect.gtnh.client.appearance;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;

import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.render.ISBRWorldContext;
import gregtech.api.render.TextureFactory;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;

/** MIT；标准Hatch的底纹与前面层只作为数据解释，完整cube和盖板仍由机器共同网格输出。 */
@SideOnly(Side.CLIENT)
final class GregTechHatchTextures {
    private static final String ROOT = "gregtech.api.metatileentity.", HATCH = ROOT + "implementations.MTEHatch",
        INPUT = HATCH + "InputBus", TIERED = ROOT + "implementations.MTETieredMachineBlock", COMMON = ROOT + "CommonMetaTileEntity";
    private static final Map<Integer, List<GregTechMachineTextures.Layer>> LAYERS = new HashMap<>();
    private static long resourceRevision = Long.MIN_VALUE;
    private static Abi abi;

    private GregTechHatchTextures() {}

    static synchronized IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition,
        SemanticValue state, int color, int facing) {
        SemanticValue profile = GregTechMetaProfiles.values(state, GregTechMetaProfiles.INPUT_BUS);
        if (!definition.profiles.has(GregTechMetaProfiles.INPUT_BUS)
            || !"tier_default".equals(SemanticFields.text(profile, "hatch_appearance")))
            throw gap("输入总线缺少正式tier_default机壳配置");
        Object prototype = definition.prototype();
        Class<?> type = prototype.getClass();
        if (!INPUT.equals(type.getName())) throw gap("尚未声明该Hatch原型的前面材质：" + type.getName());
        if (color < -1 || color > 15 || facing < 0 || facing > 5) throw gap("颜色或六侧朝向无效");
        int tier;
        try {
            if (abi == null || abi.type != type) abi = new Abi(type);
            tier = abi.tier.getByte(prototype);
        } catch (ReflectiveOperationException | SecurityException error) {
            throw gap("265标准InputBus材质ABI不可用：" + error.getClass().getSimpleName());
        }
        if (tier < 0 || tier >= 15) throw gap("原型等级超出265机壳纹理表");
        long revision = GregTechMachineResources.revision();
        if (revision != resourceRevision) {
            LAYERS.clear();
            resourceRevision = revision;
        }
        boolean indicators = GregTechMachineResources.hatchIndicators();
        return side -> layers(tier, color, facing == side, side, indicators, revision);
    }

    private static synchronized List<GregTechMachineTextures.Layer> layers(int tier, int color, boolean front, int side,
        boolean indicators, long revision) {
        if (side < 0 || side > 5) throw new IllegalArgumentException("Hatch材质面超出六侧");
        if (revision != GregTechMachineResources.revision()) throw gap("资源代次已变化，等待重编译");
        // tier、染色、实际六侧和前面资格均有固定有限域，缓存只持有本轮图集的不可变面层。
        int key = ((tier * 17 + color + 1) * 6 + side) * 2 + (front ? 1 : 0);
        List<GregTechMachineTextures.Layer> result = LAYERS.get(key);
        if (result != null) return result;
        Object[][] casings = Textures.BlockIcons.MACHINE_CASINGS;
        if (casings == null || tier >= casings.length || casings[tier] == null || casings[tier].length != 17
            || casings[tier][color + 1] == null) throw gap("原生等级/染色机壳底纹缺失");
        Object background = casings[tier][color + 1];
        Object[] textures;
        if (!front) textures = new Object[] { background };
        else {
            if (Textures.BlockIcons.OVERLAY_PIPE_COLORS == null || Textures.BlockIcons.OVERLAY_PIPE_COLORS.length != 17)
                throw gap("原生输入管口颜色表缺失");
            if (Textures.BlockIcons.OVERLAY_PIPE_IN == null || Textures.BlockIcons.OVERLAY_PIPE_COLORS[color + 1] == null
                || indicators && Textures.BlockIcons.ITEM_IN_SIGN == null) throw gap("原生输入管口或指示图标容器缺失");
            // 两个活动分支相同；颜色与朝向来自正式状态，不调用会读取live base的getTextures方法。
            Object input = TextureFactory.of(Textures.BlockIcons.OVERLAY_PIPE_IN),
                tint = TextureFactory.of(Textures.BlockIcons.OVERLAY_PIPE_COLORS[color + 1]);
            textures = indicators ? new Object[] { background, input, tint, TextureFactory.of(Textures.BlockIcons.ITEM_IN_SIGN) }
                : new Object[] { background, input, tint };
        }
        result = GregTechMachineTextures.layers(textures, side);
        if (revision != GregTechMachineResources.revision()) throw gap("材质准备期间资源代次已变化");
        LAYERS.put(key, result);
        return result;
    }

    /** 只缓存声明和等级字段；不调用材质/绘制回调，也不创建或修改原生TE。 */
    private static final class Abi {
        final Class<?> type;
        final Field tier;
        Abi(Class<?> type) throws ReflectiveOperationException {
            this.type = type;
            if (hasType(type, "gregtech.common.render.IMTERenderer")
                || hasType(type, "com.gtnewhorizon.structurelib.alignment.IAlignmentProvider"))
                throw gap("原型声明额外几何或对齐能力");
            tier = type.getField("mTier");
            if (!tier.getDeclaringClass().getName().equals(TIERED) || tier.getType() != byte.class
                || !Modifier.isFinal(tier.getModifiers())) throw gap("等级字段不属于固定MTETieredMachineBlock");
            Class<?> texture = Class.forName("gregtech.api.interfaces.ITexture", false, type.getClassLoader());
            Class<?> textureArray = Array.newInstance(texture, 0).getClass();
            require(type, "getTexture", HATCH, textureArray, IGregTechTileEntity.class, ForgeDirection.class,
                ForgeDirection.class, int.class, boolean.class, boolean.class);
            require(type, "getTextureSet", HATCH, Array.newInstance(texture, 0, 0, 0).getClass(), textureArray);
            require(type, "getCasingTexture", HATCH, texture);
            require(type, "getTexturesActive", INPUT, textureArray, texture);
            require(type, "getTexturesInactive", INPUT, textureArray, texture);
            require(type, "isFacingValid", INPUT, boolean.class, ForgeDirection.class);
            require(type, "renderInWorld", COMMON, boolean.class, ISBRWorldContext.class);
            require(type, "getCollisionBoundingBoxFromPool", COMMON, AxisAlignedBB.class, World.class, int.class, int.class, int.class);
        }
        private static void require(Class<?> type, String name, String owner, Class<?> result, Class<?>... parameters)
            throws ReflectiveOperationException {
            Method method = type.getMethod(name, parameters);
            if (!method.getDeclaringClass().getName().equals(owner) || method.getReturnType() != result)
                throw gap("材质方法声明或返回型不符：" + name);
        }
        private static boolean hasType(Class<?> type, String name) {
            if (type == null) return false;
            if (type.getName().equals(name) || hasType(type.getSuperclass(), name)) return true;
            for (Class<?> contract : type.getInterfaces()) if (hasType(contract, name)) return true;
            return false;
        }
    }

    private static VanillaBlockAppearance.Unavailable gap(String reason) {
        return new VanillaBlockAppearance.Unavailable("GT输入总线外观：" + reason);
    }
}
