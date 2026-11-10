package club.heiqi.qz_architect.gtnh.client.appearance;

import java.io.IOException;
import java.util.List;
import java.util.function.IntFunction;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.enums.Textures;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechElectrodeProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechElectrodeBinding;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechMetaInputBusBinding;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 电极舱沿普通InputBus图层，所属最小来源与资源代次由现有自有网格路径消费。 */
@SideOnly(Side.CLIENT)
public final class GregTechElectrodeTextures {
    private static final GregTechResourceModels<Model> MODELS = new GregTechResourceModels<>(GregTechElectrodeTextures::gap);
    private static final GregTechCubeAbi ABI = new GregTechCubeAbi(GregTechElectrodeTextures::gap);
    private static final String ROOT = "gregtech.api.metatileentity.";
    private GregTechElectrodeTextures() {}
    public static boolean matches(ForgeGregTechMachines.Definition definition) { return GregTechElectrodeBinding.matchesAppearance(definition); }
    public static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition,
        SemanticValue state, int color, int facing, ForgeBlockContent source) {
        if (!matches(definition)) throw gap("缺少所属固定Binding");
        String invalid = GregTechElectrodeProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechElectrodeProfile.ID), state);
        if (!invalid.isEmpty()) throw gap(invalid);
        GregTechStandardHatchTextures.requireProfile(definition, state, GregTechMetaProfiles.INPUT_BUS);
        Model fixed = MODELS.get(definition, revision -> model(definition, revision));
        return GregTechHatchTextures.preparePort(definition, state, fixed.tier, color, facing,
            GregTechStandardHatchTextures.inputIcons(color, GregTechStandardHatchTextures.indicators(), Textures.BlockIcons.ITEM_IN_SIGN),
            source, fixed.revision, "电极输入舱");
    }
    private static Model model(ForgeGregTechMachines.Definition definition, long revision) {
        try {
            GregTechElectrodeBinding.Source source = GregTechElectrodeBinding.requireAppearance(definition);
            Class<?> type = definition.prototype().getClass();
            if (type != Class.forName(GregTechElectrodeBinding.TYPE, false, Textures.BlockIcons.class.getClassLoader())) throw gap("精确classSpace不符");
            ABI.parents(type, GregTechMetaInputBusBinding.TYPE, ROOT + "implementations.MTEHatch", ROOT + "implementations.MTEBasicTank",
                ROOT + "implementations.MTETieredMachineBlock", ROOT + "MetaTileEntity", ROOT + "CommonMetaTileEntity");
            GregTechHatchTextures.requirePortAbi(type, GregTechMetaInputBusBinding.TYPE, false);
            GregTechHatchTextures.requireEmptyTextures(definition.prototype());
            return new Model(source.tier, revision);
        } catch (ReflectiveOperationException | IOException | LinkageError unavailable) {
            throw new VanillaBlockAppearance.Unavailable("电极输入舱固定外观不可用", GregTechAbi.expectedFailure(unavailable));
        }
    }
    private static final class Model {
        final int tier; final long revision;
        Model(int tier, long revision) { this.tier = tier; this.revision = revision; }
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason) { return new VanillaBlockAppearance.Unavailable("电极输入舱外观：" + reason); }
}
