package club.heiqi.qz_architect.gtnh.client.appearance;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.List;
import java.util.function.IntFunction;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.render.ISBRWorldContext;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechOwnerDetectorProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechOwnerDetectorBinding;

/** 六面共用原生在线/离线数据图层；按资源revision失效后交自有cube网格。 */
@SideOnly(Side.CLIENT)
final class GregTechOwnerDetectorTextures {
    private static final GregTechResourceModels<Model> MODELS = new GregTechResourceModels<>(GregTechOwnerDetectorTextures::gap);
    private GregTechOwnerDetectorTextures() {}
    static boolean matches(ForgeGregTechMachines.Definition definition) { return definition != null && !definition.pipe && GregTechOwnerDetectorBinding.supported(definition.prototype()); }
    static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition, SemanticValue state, int color) {
        if (!matches(definition) || color < -1 || color > 15) throw gap("身份或染色不符");
        String invalid = GregTechOwnerDetectorProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechOwnerDetectorProfile.ID), state);
        if (!invalid.isEmpty()) throw gap(invalid);
        final int tier;
        try { tier = GregTechOwnerDetectorBinding.requireAppearance(definition); }
        catch (IOException unavailable) { throw gap(unavailable.getMessage()); }
        SemanticValue online = GregTechOwnerDetectorProfile.observedOnline(state);
        if (online == null || online.type != SemanticValue.Type.BOOLEAN) throw gap("缺少命名在线观察");
        int row = online.bits() != 0 ? 1 : 0;
        Model model = MODELS.get(definition, revision -> new Model(definition.prototype(), tier, revision));
        return side -> model.layers.layers(row, color + 1, side);
    }
    private static final class Model {
        final GregTechMachineTextures.LayerMatrix layers;
        Model(Object prototype, int tier, long revision) {
            Object[][][] textures = new Object[2][17][];
            try {
                Class<?> type = prototype.getClass(); String owner = GregTechOwnerDetectorBinding.TYPE;
                require(type, "getTexture", owner, ITexture[].class, IGregTechTileEntity.class, ForgeDirection.class, ForgeDirection.class, int.class, boolean.class, boolean.class);
                require(type, "getTextureSet", owner, ITexture[][][].class, ITexture[].class);
                require(type, "renderInWorld", "gregtech.api.metatileentity.CommonMetaTileEntity", boolean.class, ISBRWorldContext.class);
                require(type, "getCollisionBoundingBoxFromPool", "gregtech.api.metatileentity.CommonMetaTileEntity", AxisAlignedBB.class, World.class, int.class, int.class, int.class);
                if (hasType(type, "gregtech.common.render.IMTERenderer") || hasType(type, "com.gtnewhorizon.structurelib.alignment.IAlignmentProvider")) throw gap("存在额外原生几何能力");
                if (type.getField("mTextures").get(prototype) != null) throw gap("原生空材质矩阵变化");
                Class<?> icons = Class.forName("gregtech.api.enums.Textures$BlockIcons", false, type.getClassLoader());
                Object[][] casings = (Object[][]) icons.getField("MACHINE_CASINGS").get(null);
                if (casings == null || tier >= casings.length || casings[tier] == null || casings[tier].length != 17) throw gap("等级机壳未就绪");
                Object[] overlays = {overlay(type, "OWNER_OFFLINE"), overlay(type, "OWNER_ONLINE")};
                for (int row = 0; row < 2; row++) for (int color = 0; color < 17; color++) {
                    if (casings[tier][color] == null || overlays[row] == null) throw gap("原生图层未注册");
                    textures[row][color] = new Object[] {casings[tier][color], overlays[row]};
                }
            } catch (ReflectiveOperationException | SecurityException | LinkageError unavailable) { throw gap("只读图层ABI不可用：" + unavailable.getClass().getSimpleName()); }
            layers = new GregTechMachineTextures.LayerMatrix(textures, revision, GregTechOwnerDetectorTextures::gap,
                result -> { if (result.isEmpty()) throw gap("可见图层失效"); });
        }
    }
    private static Object overlay(Class<?> type, String name) throws ReflectiveOperationException {
        Field field = type.getDeclaredField(name); int flags = field.getModifiers();
        if (field.getType() != ITexture.class || !Modifier.isPrivate(flags) || !Modifier.isStatic(flags)) throw gap("静态图层声明变化：" + name);
        field.setAccessible(true); return field.get(null);
    }
    private static void require(Class<?> type, String name, String owner, Class<?> result, Class<?>... parameters) throws ReflectiveOperationException {
        Method method = type.getMethod(name, parameters);
        if (!owner.equals(method.getDeclaringClass().getName()) || method.getReturnType() != result || Modifier.isStatic(method.getModifiers())) throw gap("材质声明变化：" + name);
    }
    private static boolean hasType(Class<?> type, String name) {
        if (type == null) return false;
        if (type.getName().equals(name) || hasType(type.getSuperclass(), name)) return true;
        for (Class<?> contract : type.getInterfaces()) if (hasType(contract, name)) return true;
        return false;
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason) { return new VanillaBlockAppearance.Unavailable("GT玩家检测器外观：" + reason); }
}
