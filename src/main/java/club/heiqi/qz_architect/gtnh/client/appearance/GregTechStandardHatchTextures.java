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
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHatchProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechHatchBindings;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechMetaInputBusBinding;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechBwFluidHatchBinding;

/** 四种标准口分别认领；模型只固定所属来源和 ABI，正式背景与指示开关在 Prepared 内解释。 */
@SideOnly(Side.CLIENT)
public final class GregTechStandardHatchTextures {
    private static final GregTechCubeAbi ABI = new GregTechCubeAbi(GregTechStandardHatchTextures::gap);
    private static final GregTechResourceModels<Model> MODELS = new GregTechResourceModels<>(GregTechStandardHatchTextures::gap);
    private static final String ROOT = "gregtech.api.metatileentity.", HATCH = ROOT + "implementations.MTEHatch",
        TANK = ROOT + "implementations.MTEBasicTank", TIERED = ROOT + "implementations.MTETieredMachineBlock";
    private GregTechStandardHatchTextures() {}

    public static boolean matchesItemInput(ForgeGregTechMachines.Definition definition) { return meta(definition) && GregTechMetaInputBusBinding.supported(definition.prototype()); }
    public static boolean matchesFluidInput(ForgeGregTechMachines.Definition definition) { return meta(definition) && GregTechHatchBindings.standardFluidInput(definition.prototype()); }
    public static boolean matchesItemOutput(ForgeGregTechMachines.Definition definition) { return meta(definition) && GregTechHatchBindings.standardItemOutput(definition.prototype()); }
    public static boolean matchesFluidOutput(ForgeGregTechMachines.Definition definition) { return meta(definition) && GregTechHatchBindings.standardFluidOutput(definition.prototype()); }
    private static boolean meta(ForgeGregTechMachines.Definition definition) { return definition != null && !definition.pipe; }

    public static IntFunction<List<GregTechMachineTextures.Layer>> prepareItemInput(ForgeGregTechMachines.Definition definition, SemanticValue state, int color, int facing, ForgeBlockContent source) {
        if (!matchesItemInput(definition)) throw gap("不是普通物品输入总线");
        requireProfile(definition, state, GregTechMetaProfiles.INPUT_BUS);
        Model fixed = MODELS.get(definition, revision -> model(definition, GregTechMetaProfiles.INPUT_BUS, revision));
        return GregTechHatchTextures.preparePort(definition, state, fixed.tier, color, facing, inputIcons(color, indicators(), Textures.BlockIcons.ITEM_IN_SIGN), source, fixed.revision, "普通物品输入总线");
    }
    public static IntFunction<List<GregTechMachineTextures.Layer>> prepareFluidInput(ForgeGregTechMachines.Definition definition, SemanticValue state, int color, int facing, ForgeBlockContent source) {
        if (!matchesFluidInput(definition)) throw gap("不是普通流体输入仓");
        requireProfile(definition, state, GregTechHatchProfiles.FLUID_INPUT_ID);
        Model fixed = MODELS.get(definition, revision -> model(definition, GregTechHatchProfiles.FLUID_INPUT_ID, revision));
        return GregTechHatchTextures.preparePort(definition, state, fixed.tier, color, facing, inputIcons(color, indicators(), Textures.BlockIcons.FLUID_IN_SIGN), source, fixed.revision, "普通流体输入仓");
    }
    public static IntFunction<List<GregTechMachineTextures.Layer>> prepareItemOutput(ForgeGregTechMachines.Definition definition, SemanticValue state, int color, int facing, ForgeBlockContent source) {
        if (!matchesItemOutput(definition)) throw gap("不是普通物品输出总线");
        requireProfile(definition, state, GregTechHatchProfiles.ITEM_OUTPUT_ID);
        Model fixed = MODELS.get(definition, revision -> model(definition, GregTechHatchProfiles.ITEM_OUTPUT_ID, revision));
        return GregTechHatchTextures.preparePort(definition, state, fixed.tier, color, facing, outputIcons(indicators(), Textures.BlockIcons.ITEM_OUT_SIGN), source, fixed.revision, "普通物品输出总线");
    }
    public static IntFunction<List<GregTechMachineTextures.Layer>> prepareFluidOutput(ForgeGregTechMachines.Definition definition, SemanticValue state, int color, int facing, ForgeBlockContent source) {
        if (!matchesFluidOutput(definition)) throw gap("不是普通流体输出仓");
        requireProfile(definition, state, GregTechHatchProfiles.FLUID_OUTPUT_ID);
        Model fixed = MODELS.get(definition, revision -> model(definition, GregTechHatchProfiles.FLUID_OUTPUT_ID, revision));
        return GregTechHatchTextures.preparePort(definition, state, fixed.tier, color, facing, outputIcons(indicators(), Textures.BlockIcons.FLUID_OUT_SIGN), source, fixed.revision, "普通流体输出仓");
    }

    private static Model model(ForgeGregTechMachines.Definition definition, String profile, long revision) {
        try {
            Class<?> type = definition.prototype().getClass(); String name = type.getName();
            int tier = GregTechMetaProfiles.INPUT_BUS.equals(profile) ? GregTechMetaInputBusBinding.requireAppearance(definition) : GregTechHatchBindings.requireAppearance(definition, profile);
            boolean derivedInput = GregTechHatchBindings.HUMONGOUS.equals(name) || GregTechBwFluidHatchBinding.INPUT.equals(name);
            String owner = derivedInput ? GregTechHatchBindings.INPUT : GregTechBwFluidHatchBinding.OUTPUT.equals(name) ? GregTechHatchBindings.OUTPUT : name;
            if (derivedInput || GregTechBwFluidHatchBinding.OUTPUT.equals(name)) ABI.parents(type, owner, HATCH, TANK, TIERED, ROOT + "MetaTileEntity", ROOT + "CommonMetaTileEntity");
            else ABI.parents(type, HATCH, TANK, TIERED, ROOT + "MetaTileEntity", ROOT + "CommonMetaTileEntity");
            GregTechHatchTextures.requirePortAbi(type, owner, false);
            return new Model(tier, revision);
        } catch (ReflectiveOperationException | IOException failure) { throw new VanillaBlockAppearance.Unavailable("标准仓固定材质不可用", GregTechAbi.expectedFailure(failure)); }
    }
    static void requireProfile(ForgeGregTechMachines.Definition definition, SemanticValue state, String profile) {
        if (!definition.profiles.has(profile) || GregTechMetaProfiles.values(state, profile) == null) throw gap("缺少固定正式配置：" + profile);
    }
    static boolean indicators() { return GregTechMachineResources.hatchIndicators(); }
    static IIconContainer[] inputIcons(int color, boolean indicators, IIconContainer sign) {
        IIconContainer[] colors = Textures.BlockIcons.OVERLAY_PIPE_COLORS;
        if (color < -1 || color > 15 || colors == null || colors.length != 17 || colors[color + 1] == null || Textures.BlockIcons.OVERLAY_PIPE_IN == null || indicators && sign == null)
            throw gap("原输入口、颜色表或指示图标缺失");
        return indicators ? new IIconContainer[] {Textures.BlockIcons.OVERLAY_PIPE_IN, colors[color + 1], sign}
            : new IIconContainer[] {Textures.BlockIcons.OVERLAY_PIPE_IN, colors[color + 1]};
    }
    static IIconContainer[] outputIcons(boolean indicators, IIconContainer sign) {
        if (Textures.BlockIcons.OVERLAY_PIPE_OUT == null || indicators && sign == null) throw gap("原输出口或指示图标缺失");
        return indicators ? new IIconContainer[] {Textures.BlockIcons.OVERLAY_PIPE_OUT, sign} : new IIconContainer[] {Textures.BlockIcons.OVERLAY_PIPE_OUT};
    }
    private static final class Model {
        final int tier; final long revision;
        Model(int tier, long revision) { this.tier = tier; this.revision = revision; }
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason) { return new VanillaBlockAppearance.Unavailable("标准仓外观：" + reason); }
}
