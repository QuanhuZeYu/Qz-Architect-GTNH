package club.heiqi.qz_architect.gtnh.client.appearance;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.List;
import java.util.function.IntFunction;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.render.ISBRWorldContext;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechMagicalAbsorberBinding;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechNaquadahReactorBinding;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechGasTurbineBinding;

/** 已核BasicGenerator十行材质按265面选择编译为自有层；所有家族共用资源重载与层解释。 */
@SideOnly(Side.CLIENT)
final class GregTechBasicGeneratorTextures {
    private static final String GENERATOR = "gregtech.api.metatileentity.implementations.MTEBasicGenerator",
        TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock", COMMON = "gregtech.api.metatileentity.CommonMetaTileEntity";
    private static final GregTechResourceModels<Model> MODELS = new GregTechResourceModels<>(GregTechBasicGeneratorTextures::gap);
    private GregTechBasicGeneratorTextures() {}
    static boolean matches(ForgeGregTechMachines.Definition definition) { return definition != null && !definition.pipe && (GregTechMagicalAbsorberBinding.supported(definition.prototype())
        || GregTechNaquadahReactorBinding.supported(definition.prototype()) || GregTechGasTurbineBinding.supported(definition.prototype())); }
    static synchronized IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition, int color, int facing) {
        if (!matches(definition) || color < -1 || color > 15 || facing < 0 || facing > 5) throw gap("缺固定身份、染色或六侧front");
        final int tier;
        try { tier = GregTechNaquadahReactorBinding.supported(definition.prototype())
            ? GregTechNaquadahReactorBinding.requireAppearance(definition) : GregTechGasTurbineBinding.supported(definition.prototype())
                ? GregTechGasTurbineBinding.requireAppearance(definition) : GregTechMagicalAbsorberBinding.requireAppearance(definition); }
        catch (IOException unavailable) { throw gap(unavailable.getMessage()); }
        Model model = MODELS.get(definition, revision -> new Model(definition.prototype(), definition.prototype().getClass().getName(), tier, revision));
        int back = ForgeDirection.getOrientation(facing).getOpposite().ordinal();
        return side -> model.layers.layers(side == facing ? 0 : side == back ? 1 : side == 0 ? 2 : side == 1 ? 3 : 4, color + 1, side);
    }
    private static final class Model {
        final GregTechMachineTextures.LayerMatrix layers;
        Model(Object prototype, String getterOwner, int tier, long revision) {
            try {
                Class<?> type = prototype.getClass();
                if ((!GregTechNaquadahReactorBinding.TYPE.equals(getterOwner) && !GregTechMagicalAbsorberBinding.TYPE.equals(getterOwner) && !GregTechGasTurbineBinding.TYPE.equals(getterOwner))
                    || type != Class.forName(getterOwner, false, type.getClassLoader())) throw gap("发电机确切classSpace变化");
                require(type, "getTexture", GENERATOR, ITexture[].class, IGregTechTileEntity.class, ForgeDirection.class, ForgeDirection.class, int.class, boolean.class, boolean.class);
                require(type, "getTextureSet", GENERATOR, ITexture[][][].class, ITexture[].class);
                require(type, "renderInWorld", COMMON, boolean.class, ISBRWorldContext.class);
                require(type, "getCollisionBoundingBoxFromPool", COMMON, AxisAlignedBB.class, World.class, int.class, int.class, int.class);
                for (String face : new String[] {"Front", "Back", "Bottom", "Top", "Sides"}) for (String active : new String[] {"", "Active"})
                    require(type, "get" + face + active, getterOwner, ITexture[].class, byte.class);
                Field field = type.getField("mTextures"), nativeTier = type.getField("mTier");
                if (!TIERED.equals(field.getDeclaringClass().getName()) || field.getType() != ITexture[][][].class
                    || !Modifier.isFinal(field.getModifiers()) || Modifier.isStatic(field.getModifiers())
                    || !TIERED.equals(nativeTier.getDeclaringClass().getName()) || nativeTier.getType() != byte.class || nativeTier.getByte(prototype) != tier)
                    throw gap("固定等级或材质原声明变化");
                Object[][][] source = (Object[][][]) field.get(prototype), textures = new Object[10][17][];
                if (source == null || source.length != 10) throw gap("发电机缺十行材质");
                for (int row = 0; row < 10; row++) {
                    if (source[row] == null || source[row].length != 17) throw gap("发电机缺17种染色");
                    for (int color = 0; color < 17; color++) {
                        if (source[row][color] == null || source[row][color].length == 0) throw gap("发电机面材质缺失");
                        for (Object layer : source[row][color]) if (layer == null) throw gap("发电机含空材质层");
                        textures[row][color] = source[row][color].clone();
                    }
                }
                layers = new GregTechMachineTextures.LayerMatrix(textures, revision, GregTechBasicGeneratorTextures::gap);
            } catch (ReflectiveOperationException | SecurityException | LinkageError unavailable) { throw gap("原生材质ABI不可用：" + unavailable.getClass().getSimpleName()); }
        }
    }
    private static void require(Class<?> type, String name, String owner, Class<?> result, Class<?>... parameters) throws ReflectiveOperationException {
        Method method = type.getMethod(name, parameters);
        if (!owner.equals(method.getDeclaringClass().getName()) || method.getReturnType() != result || Modifier.isStatic(method.getModifiers())) throw gap("材质或几何原声明变化：" + name);
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason) { return new VanillaBlockAppearance.Unavailable("GT燃料发电机外观：" + reason); }
}
