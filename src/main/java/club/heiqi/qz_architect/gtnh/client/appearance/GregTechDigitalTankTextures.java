package club.heiqi.qz_architect.gtnh.client.appearance;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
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
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;

/** 精确265 Super/Quantum Tank的cube贴图；原数字显示和流体内容不冒充纹理层。 */
@SideOnly(Side.CLIENT)
final class GregTechDigitalTankTextures {
    private static final String STORAGE = "gregtech.common.tileentities.storage.", SUPER = STORAGE + "MTESuperTank",
        QUANTUM = STORAGE + "MTEQuantumTank", BASE = STORAGE + "MTEDigitalTankBase",
        BASIC = "gregtech.api.metatileentity.implementations.MTEBasicTank",
        TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock",
        COMMON = "gregtech.api.metatileentity.CommonMetaTileEntity";
    private static final int PLAIN = 0, PIPE = 1, TOP = 2;
    private static final Map<Class<?>, Field> TIERS = new HashMap<>();
    private static final Map<Integer, List<GregTechMachineTextures.Layer>> LAYERS = new HashMap<>();
    private static long resourceRevision = Long.MIN_VALUE;
    private GregTechDigitalTankTextures() {}

    static boolean matches(ForgeGregTechMachines.Definition definition) {
        Object prototype = definition.prototype();
        return prototype != null && (SUPER.equals(prototype.getClass().getName()) || QUANTUM.equals(prototype.getClass().getName()));
    }
    static synchronized IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition, int color, int facing) {
        if (!matches(definition) || definition.pipe) throw gap("不是精确Super Tank或Quantum Tank原型");
        if (color < -1 || color > 15 || facing < 0 || facing > 5) throw gap("缺少合法正式染色或六侧front");
        Object prototype = definition.prototype(); Class<?> type = prototype.getClass();
        final int tier;
        try {
            Field field = TIERS.get(type);
            if (field == null) { field = verify(type); TIERS.put(type, field); }
            tier = field.getByte(prototype);
        } catch (ReflectiveOperationException | SecurityException unavailable) { throw gap("265数字储液柜外观ABI不可用：" + unavailable.getClass().getSimpleName()); }
        if (SUPER.equals(type.getName()) ? tier < 1 || tier > 5 : tier < 6 || tier > 10) throw gap("数字储液柜等级超出固定原型域");
        long revision = GregTechMachineResources.revision();
        if (resourceRevision != revision) { LAYERS.clear(); resourceRevision = revision; }
        // 原Base.getTexture只按世界UP与front分支，void/lock/output/active均不选择材质，不读取动态原型字段。
        return side -> layers(tier, color, facing, side, revision);
    }
    private static synchronized List<GregTechMachineTextures.Layer> layers(int tier, int color, int facing, int side, long revision) {
        if (side < 0 || side > 5) throw gap("材质面超出六侧");
        if (revision != GregTechMachineResources.revision()) throw gap("资源代次已变化，等待数字储液柜重编译");
        int selection = side == 1 ? TOP : side == facing ? PIPE : PLAIN;
        int key = ((tier * 17 + color + 1) * 6 + side) * 3 + selection;
        List<GregTechMachineTextures.Layer> cached = LAYERS.get(key);
        if (cached != null) return cached;
        Object[][] casings = Textures.BlockIcons.MACHINE_CASINGS;
        if (casings == null || tier >= casings.length || casings[tier] == null || casings[tier].length != 17
            || casings[tier][color + 1] == null) throw gap("原等级/染色机壳底纹缺失");
        List<GregTechMachineTextures.Layer> layers = new ArrayList<>(GregTechMachineTextures.layers(new Object[] {casings[tier][color + 1]}, side));
        if (layers.isEmpty()) throw gap("数字储液柜机壳底纹不可见");
        if (selection == TOP) {
            layers.addAll(GregTechMachineTextures.iconLayers(Textures.BlockIcons.OVERLAY_QTANK, side, 0xFFFFFF, false));
            layers.addAll(GregTechMachineTextures.iconLayers(Textures.BlockIcons.OVERLAY_QTANK_GLOW, side, 0xFFFFFF, true));
        } else if (selection == PIPE) layers.addAll(GregTechMachineTextures.iconLayers(Textures.BlockIcons.OVERLAY_PIPE, side, 0xFFFFFF, false));
        if (revision != GregTechMachineResources.revision()) throw gap("数字储液柜材质准备期间图集或选项变化");
        List<GregTechMachineTextures.Layer> result = Collections.unmodifiableList(layers); LAYERS.put(key, result); return result;
    }
    private static Field verify(Class<?> type) throws ReflectiveOperationException {
        if (type.getSuperclass() == null || !BASE.equals(type.getSuperclass().getName())
            || type.getSuperclass().getSuperclass() == null || !BASIC.equals(type.getSuperclass().getSuperclass().getName()))
            throw gap("数字储液柜精确持久继承闭包已变化");
        if (hasType(type, "gregtech.common.render.IMTERenderer") || hasType(type, "com.gtnewhorizon.structurelib.alignment.IAlignmentProvider"))
            throw gap("数字储液柜声明额外几何或对齐能力");
        Field tier = type.getField("mTier");
        if (!TIERED.equals(tier.getDeclaringClass().getName()) || tier.getType() != byte.class || !Modifier.isFinal(tier.getModifiers()))
            throw gap("数字储液柜等级不属固定final byte能力");
        Class<?> texture = Class.forName("gregtech.api.interfaces.ITexture", false, type.getClassLoader()), array = Array.newInstance(texture, 0).getClass();
        require(type, "getTexture", BASE, array, IGregTechTileEntity.class, ForgeDirection.class, ForgeDirection.class, int.class, boolean.class, boolean.class);
        require(type, "getTextureSet", BASE, Array.newInstance(texture, 0, 0, 0).getClass(), array);
        require(type, "isFacingValid", BASE, boolean.class, ForgeDirection.class);
        require(type, "renderInWorld", COMMON, boolean.class, ISBRWorldContext.class);
        require(type, "getCollisionBoundingBoxFromPool", COMMON, AxisAlignedBB.class, World.class, int.class, int.class, int.class);
        return tier;
    }
    private static void require(Class<?> type, String name, String owner, Class<?> result, Class<?>... parameters) throws ReflectiveOperationException {
        Method method = type.getMethod(name, parameters);
        if (!owner.equals(method.getDeclaringClass().getName()) || method.getReturnType() != result) throw gap("数字储液柜材质声明变化：" + name);
    }
    private static boolean hasType(Class<?> type, String name) {
        if (type == null) return false;
        if (type.getName().equals(name) || hasType(type.getSuperclass(), name)) return true;
        for (Class<?> contract : type.getInterfaces()) if (hasType(contract, name)) return true;
        return false;
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason) { return new VanillaBlockAppearance.Unavailable("GT数字储液柜外观：" + reason); }
}
