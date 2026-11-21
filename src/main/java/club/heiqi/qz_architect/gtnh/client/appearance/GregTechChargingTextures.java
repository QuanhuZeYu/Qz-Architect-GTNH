package club.heiqi.qz_architect.gtnh.client.appearance;

import java.io.IOException;
import java.lang.reflect.Field;
import java.util.List;
import java.util.function.IntFunction;
import net.minecraftforge.common.util.ForgeDirection;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.interfaces.ITexture;
import gtPlusPlus.xmod.gregtech.common.blocks.textures.TexturesGtBlock;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechChargingBinding;

/** 265电池箱与充电器的两行原型材质由自有cube消费；槽数对应的输出口保留原型差异。 */
@SideOnly(Side.CLIENT)
final class GregTechChargingTextures {
    private static final GregTechCubeAbi ABI = new GregTechCubeAbi(GregTechChargingTextures::gap);
    private static final String CHARGER = "gregtech.common.tileentities.machines.basic.MTECharger",
        TURBO = "gregtech.common.tileentities.machines.basic.MTETurboCharger",
        BUFFER = GregTechChargingBinding.BUFFER,
        TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock",
        COMMON = "gregtech.api.metatileentity.CommonMetaTileEntity";
    private static final GregTechResourceModels<Model> MODELS = new GregTechResourceModels<>(GregTechChargingTextures::gap);

    private GregTechChargingTextures() {}

    static boolean matches(ForgeGregTechMachines.Definition definition) {
        return definition != null && !definition.pipe && GregTechChargingBinding.supported(definition.prototype());
    }

    static synchronized IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition,
        SemanticValue state, int color, int facing, ForgeBlockContent content) {
        if (!matches(definition) || color < -1 || color > 15 || facing < 0 || facing > 5)
            throw gap("缺少精确电池设备身份、正式染色或六侧front");
        final int tier;
        try { tier = GregTechChargingBinding.requireAppearance(definition); }
        catch (IOException unavailable) { club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.expectedFailure(unavailable); throw gap(unavailable.getMessage(), unavailable); }
        if (GregTechChargingBinding.batteryHatchType(definition.prototype().getClass().getName())) return prepareHatch(definition, state, tier, color, facing, content);
        Model fixed = MODELS.get(definition, revision -> new Model(definition.prototype(), tier, revision));
        return side -> fixed.layers(side == facing ? 1 : 0, color + 1, side);
    }

    private static IntFunction<List<GregTechMachineTextures.Layer>> prepareHatch(ForgeGregTechMachines.Definition definition,
        SemanticValue state, int tier, int color, int facing, ForgeBlockContent content) {
        try {
            Class<?> type = definition.prototype().getClass();
            ABI.parents(type, "gregtech.api.metatileentity.implementations.MTEHatch", "gregtech.api.metatileentity.implementations.MTEBasicTank", TIERED, "gregtech.api.metatileentity.MetaTileEntity", COMMON);
            GregTechHatchTextures.requirePortAbi(type, type.getName(), false);
            GregTechHatchTextures.requireEmptyTextures(definition.prototype());
            return GregTechHatchTextures.preparePort(definition, state, tier, color, facing,
                GregTechChargingBinding.INPUT_BATTERY.equals(type.getName()) ? TexturesGtBlock.Overlay_Hatch_Charger : TexturesGtBlock.Overlay_Hatch_Discharger,
                content, GregTechMachineResources.revision(), "充放电舱");
        } catch (ReflectiveOperationException | LinkageError failure) {
            throw gap("充放电舱原生纹理声明不可用", club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.expectedFailure(failure));
        }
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
                if (source == null || source.length != 2) throw gap("原型材质缺少两行");
                textures = new Object[2][17][];
                for (int row = 0; row < 2; row++) {
                    if (source[row] == null || source[row].length != 17) throw gap("原型材质缺少17种染色");
                    for (int color = 0; color < 17; color++) {
                        Object[] entries = source[row][color];
                        if (entries == null || entries.length != row + 1) throw gap("原型机壳或正面输出口层数变化");
                        for (Object entry : entries) if (entry == null) throw gap("原型机壳或输出口资源缺席");
                        textures[row][color] = entries.clone();
                    }
                }
            } catch (ReflectiveOperationException | SecurityException | LinkageError unavailable) {
                throw gap("原型材质ABI不可用：" + unavailable.getClass().getSimpleName());
            }
            layers = new GregTechMachineTextures.LayerMatrix(textures, revision, GregTechChargingTextures::gap);
        }

        synchronized List<GregTechMachineTextures.Layer> layers(int row, int color, int side) {
            if (row < 0 || row > 1 || color < 0 || color > 16 || side < 0 || side > 5) throw gap("材质行、染色或面越界");
            return layers.layers(row, color, side);
        }
    }

    private static Field verify(Class<?> type) throws ReflectiveOperationException {
        String name = type.getName();
        if (!BUFFER.equals(name) && !CHARGER.equals(name) && !TURBO.equals(name)) throw gap("原型不在精确电池设备类内");
        String[] chain = TURBO.equals(name) ? new String[] {CHARGER, BUFFER, TIERED}
            : CHARGER.equals(name) ? new String[] {BUFFER, TIERED} : new String[] {TIERED};
        ABI.parents(type, chain);
        Field tier = type.getField("mTier"), textures = type.getField("mTextures");
        if (!TIERED.equals(tier.getDeclaringClass().getName()) || tier.getType() != byte.class || !GregTechCubeAbi.immutableInstance(tier)
            || !TIERED.equals(textures.getDeclaringClass().getName()) || textures.getType() != ITexture[][][].class || !GregTechCubeAbi.immutableInstance(textures))
            throw gap("原型等级或材质不属Tiered final实例字段");
        ABI.method(type, "getTexture", BUFFER, ITexture[].class, IGregTechTileEntity.class, ForgeDirection.class, ForgeDirection.class, int.class, boolean.class, boolean.class);
        ABI.method(type, "getTextureSet", TURBO.equals(name) ? TURBO : BUFFER, ITexture[][][].class, ITexture[].class);
        ABI.geometry(type, false);
        return textures;
    }

    private static VanillaBlockAppearance.Unavailable gap(String reason, Throwable cause) {
        return new VanillaBlockAppearance.Unavailable("GT电池设备外观：" + reason, cause);
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason) {
        return new VanillaBlockAppearance.Unavailable("GT电池设备外观：" + reason);
    }
}
