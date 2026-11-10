package club.heiqi.qz_architect.gtnh.client.appearance;

import java.io.IOException;
import java.util.List;
import java.util.function.IntFunction;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.IIconContainer;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechLockedFluidHatchBinding;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechLockedFluidHatchProfile;

/** 固有流体仓只读固定型号，前口保留原普通输入口与可选 steam 指示。 */
@SideOnly(Side.CLIENT)
public final class GregTechLockedFluidHatchTextures {
    private static final GregTechCubeAbi ABI = new GregTechCubeAbi(GregTechLockedFluidHatchTextures::gap);
    private static final GregTechResourceModels<Model> MODELS = new GregTechResourceModels<>(GregTechLockedFluidHatchTextures::gap);
    private GregTechLockedFluidHatchTextures() {}
    public static boolean matches(ForgeGregTechMachines.Definition definition) { return definition != null && !definition.pipe && GregTechLockedFluidHatchBinding.supported(definition.prototype()); }
    public static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition, SemanticValue state, int color, int facing, ForgeBlockContent source) {
        if (!matches(definition)) throw gap("不属于固有流体仓族");
        String invalid = GregTechLockedFluidHatchProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechLockedFluidHatchProfile.ID));
        if (!definition.profiles.has(GregTechLockedFluidHatchProfile.ID) || !invalid.isEmpty()) throw gap(invalid.isEmpty() ? "缺少固定正式配置" : invalid);
        Model fixed = MODELS.get(definition, revision -> model(definition, revision));
        boolean indicators = GregTechMachineResources.hatchIndicators();
        if (Textures.BlockIcons.OVERLAY_PIPE_IN == null || indicators && Textures.BlockIcons.FLUID_STEAM_IN_SIGN == null) throw gap("原输入口或 steam 指示未注册");
        IIconContainer[] fronts = indicators ? new IIconContainer[] {Textures.BlockIcons.OVERLAY_PIPE_IN, Textures.BlockIcons.FLUID_STEAM_IN_SIGN} : new IIconContainer[] {Textures.BlockIcons.OVERLAY_PIPE_IN};
        return GregTechHatchTextures.preparePort(definition, state, fixed.tier, color, facing, fronts, source, fixed.revision, "固有流体仓");
    }
    private static Model model(ForgeGregTechMachines.Definition definition, long revision) {
        try {
            int tier = GregTechLockedFluidHatchBinding.requireAppearance(definition); Class<?> type = definition.prototype().getClass();
            String root = "gregtech.api.metatileentity.", hatch = root + "implementations.MTEHatch";
            ABI.parents(type, hatch, root + "implementations.MTEBasicTank", root + "implementations.MTETieredMachineBlock", root + "MetaTileEntity", root + "CommonMetaTileEntity");
            GregTechHatchTextures.requirePortAbi(type, type.getName(), false); return new Model(tier, revision);
        } catch (ReflectiveOperationException | IOException failure) { throw new VanillaBlockAppearance.Unavailable("固有流体仓固定材质不可用", GregTechAbi.expectedFailure(failure)); }
    }
    private static final class Model { final int tier; final long revision; Model(int tier, long revision) { this.tier = tier; this.revision = revision; } }
    private static VanillaBlockAppearance.Unavailable gap(String reason) { return new VanillaBlockAppearance.Unavailable("固有流体仓外观：" + reason); }
}
