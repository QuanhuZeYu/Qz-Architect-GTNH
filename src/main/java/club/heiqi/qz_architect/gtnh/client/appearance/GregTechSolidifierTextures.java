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
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechSolidifierBinding;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 凝固仓静态输入口；型号来自本用途 Binding，模板和库存操作不参与图层选择。 */
@SideOnly(Side.CLIENT)
final class GregTechSolidifierTextures {
    private static final GregTechResourceModels<Model> MODELS = new GregTechResourceModels<>(GregTechSolidifierTextures::gap);
    private static final GregTechCubeAbi ABI = new GregTechCubeAbi(GregTechSolidifierTextures::gap);
    private static final String ROOT = "gregtech.api.metatileentity.", HATCH = ROOT + "implementations.MTEHatch";
    private GregTechSolidifierTextures() {}

    static boolean matches(ForgeGregTechMachines.Definition definition) {
        return GregTechSolidifierBinding.matchesAppearance(definition);
    }

    static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition,
        SemanticValue state, int color, int facing, ForgeBlockContent source) {
        Model model = MODELS.get(definition, revision -> model(definition, revision));
        GregTechHatchTextures.appearance(definition, state, model.tier, color, facing, "凝固仓");
        boolean indicators = GregTechMachineResources.hatchIndicators();
        if (model.colors[color + 1] == null || indicators && model.indicator == null) throw gap("原输入口染色或指示图标缺席");
        IIconContainer[] fronts = indicators ? new IIconContainer[] {model.port, model.colors[color + 1], model.indicator}
            : new IIconContainer[] {model.port, model.colors[color + 1]};
        return GregTechHatchTextures.preparePort(definition, state, model.tier, color, facing, fronts, source, model.revision, "凝固仓");
    }

    private static Model model(ForgeGregTechMachines.Definition definition, long revision) {
        if (!matches(definition)) throw gap("缺少所属固定 Binding");
        final int tier;
        try {
            tier = GregTechSolidifierBinding.requireAppearance(definition);
            Class<?> type = definition.prototype().getClass();
            if (type != Class.forName(type.getName(), false, Textures.BlockIcons.class.getClassLoader())) throw gap("精确 classSpace 不符");
            ABI.parents(type, HATCH + "Input", HATCH, ROOT + "implementations.MTEBasicTank",
                ROOT + "implementations.MTETieredMachineBlock", ROOT + "MetaTileEntity", ROOT + "CommonMetaTileEntity");
            GregTechHatchTextures.requirePortAbi(type, HATCH + "Input", false);
            GregTechHatchTextures.requireEmptyTextures(definition.prototype());
        } catch (ReflectiveOperationException | IOException | SecurityException | LinkageError unavailable) {
            GregTechAbi.expectedFailure(unavailable); throw new VanillaBlockAppearance.Unavailable("凝固仓外观 ABI 不可用", unavailable);
        }
        IIconContainer port = Textures.BlockIcons.OVERLAY_PIPE_IN, indicator = Textures.BlockIcons.FLUID_IN_SIGN;
        IIconContainer[] colors = Textures.BlockIcons.OVERLAY_PIPE_COLORS;
        if (port == null || colors == null || colors.length != 17)
            throw gap("原输入口、染色或指示图标缺席");
        return new Model(tier, port, colors.clone(), indicator, revision);
    }

    private static final class Model {
        final int tier; final IIconContainer port, indicator; final IIconContainer[] colors; final long revision;
        Model(int tier, IIconContainer port, IIconContainer[] colors, IIconContainer indicator, long revision) {
            this.tier = tier; this.port = port; this.colors = colors; this.indicator = indicator; this.revision = revision;
        }
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason) { return new VanillaBlockAppearance.Unavailable("凝固仓外观：" + reason); }
}
