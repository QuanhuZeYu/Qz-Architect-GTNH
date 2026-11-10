package club.heiqi.qz_architect.gtnh.client.appearance;

import java.io.IOException;
import java.lang.reflect.Field;
import java.util.List;
import java.util.function.IntFunction;
import net.minecraftforge.common.util.ForgeDirection;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechDiodeBinding;

/** 265二极管继承Hull六行材质；原型资源经自有cube网格消费。 */
@SideOnly(Side.CLIENT)
final class GregTechDiodeTextures {
    private static final GregTechCubeAbi ABI = new GregTechCubeAbi(GregTechDiodeTextures::gap);
    private static final String TYPE = GregTechDiodeBinding.TYPE,
        HULL = "gregtech.api.metatileentity.implementations.MTEBasicHull",
        TANK = "gregtech.api.metatileentity.implementations.MTEBasicTank",
        TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock";
    private static final GregTechResourceModels<Model> MODELS = new GregTechResourceModels<>(GregTechDiodeTextures::gap);

    private GregTechDiodeTextures() {}

    static boolean matches(ForgeGregTechMachines.Definition definition) {
        return definition != null && !definition.pipe && GregTechDiodeBinding.supported(definition.prototype());
    }

    static synchronized IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition,
        int color, int facing) {
        if (!matches(definition) || color < -1 || color > 15 || facing < 0 || facing > 5)
            throw gap("缺少精确二极管身份、正式染色或六侧front");
        final int tier;
        try { tier = GregTechDiodeBinding.requireAppearance(definition); }
        catch (IOException unavailable) { club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.expectedFailure(unavailable); throw gap(unavailable.getMessage(), unavailable); }
        Model fixed = MODELS.get(definition, revision -> new Model(definition.prototype(), tier, revision));
        return side -> fixed.layers(Math.min(2, side) + (side == facing ? 3 : 0), color + 1, side);
    }

    private static final class Model {
        final Object[][][] textures;
        final GregTechMachineTextures.LayerMatrix layers;

        Model(Object prototype, int tier, long revision) {
            try {
                Class<?> type = prototype.getClass();
                Field field = verify(type);
                if (type.getField("mTier").getByte(prototype) != tier) throw gap("所属Binding与原型等级不符");
                Object[][][] source = (Object[][][]) field.get(prototype);
                textures = ABI.matrix(source, 6, row -> row < 3 ? 1 : 2);
            } catch (ReflectiveOperationException | SecurityException | LinkageError unavailable) {
                throw gap("原型材质ABI不可用：" + unavailable.getClass().getSimpleName());
            }
            layers = new GregTechMachineTextures.LayerMatrix(textures, revision, GregTechDiodeTextures::gap);
        }

        synchronized List<GregTechMachineTextures.Layer> layers(int row, int color, int side) {
            if (row < 0 || row > 5 || color < 0 || color > 16 || side < 0 || side > 5) throw gap("材质行、染色或面越界");
            return layers.layers(row, color, side);
        }
    }

    private static Field verify(Class<?> type) throws ReflectiveOperationException {
        String name = type.getName();
        if (!TYPE.equals(name)) throw gap("原型不在精确二极管类内");
        String[] chain = {HULL, TANK, TIERED};
        ABI.parents(type, chain);
        ABI.geometry(type, false);
        Field tier = type.getField("mTier"), textures = type.getField("mTextures");
        if (!TIERED.equals(tier.getDeclaringClass().getName()) || tier.getType() != byte.class || !GregTechCubeAbi.immutableInstance(tier)
            || !TIERED.equals(textures.getDeclaringClass().getName()) || textures.getType() != ITexture[][][].class || !GregTechCubeAbi.immutableInstance(textures))
            throw gap("原型等级或材质不属Tiered final实例字段");
        ABI.method(type, "getTexture", HULL, ITexture[].class, IGregTechTileEntity.class, ForgeDirection.class, ForgeDirection.class, int.class, boolean.class, boolean.class);
        ABI.method(type, "getTextureSet", HULL, ITexture[][][].class, ITexture[].class);
        return textures;
    }

    private static VanillaBlockAppearance.Unavailable gap(String reason, Throwable cause) {
        return new VanillaBlockAppearance.Unavailable("GT二极管外观：" + reason, cause);
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason) {
        return new VanillaBlockAppearance.Unavailable("GT二极管外观：" + reason);
    }
}
