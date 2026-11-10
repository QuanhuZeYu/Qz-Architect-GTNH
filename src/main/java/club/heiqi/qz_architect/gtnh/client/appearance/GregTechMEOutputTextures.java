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
import club.heiqi.qz_architect.gtnh.forge.content.GregTechMEOutputBinding;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** ME输出仓静态类型标志；注册身份、等级及成品规格归本用途固定 Binding。 */
@SideOnly(Side.CLIENT)
final class GregTechMEOutputTextures {
    private static final GregTechResourceModels<Model> MODELS = new GregTechResourceModels<>(GregTechMEOutputTextures::gap);
    private static final GregTechCubeAbi ABI = new GregTechCubeAbi(GregTechMEOutputTextures::gap);
    private static final String ROOT = "gregtech.api.metatileentity.", HATCH = ROOT + "implementations.MTEHatch";
    private GregTechMEOutputTextures() {}

    static boolean matches(ForgeGregTechMachines.Definition definition) {
        return definition != null && !definition.pipe && GregTechMEOutputBinding.supported(definition.prototype());
    }

    static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition,
        SemanticValue state, int color, int facing, ForgeBlockContent source) {
        Model model = MODELS.get(definition, revision -> model(definition, revision));
        return GregTechHatchTextures.preparePort(definition, state, model.tier, color, facing, model.icon, source, model.revision, "ME输出仓");
    }

    private static Model model(ForgeGregTechMachines.Definition definition, long revision) {
        if (!matches(definition)) throw gap("原型不属于所属族");
        boolean item = GregTechMEOutputBinding.ITEM_TYPE.equals(definition.prototype().getClass().getName());
        final int tier;
        try {
            tier = GregTechMEOutputBinding.requireAppearance(definition, item);
            Class<?> type = definition.prototype().getClass();
            ABI.parents(type, HATCH + (item ? "OutputBus" : "Output"), HATCH, ROOT + "implementations.MTEBasicTank",
                ROOT + "implementations.MTETieredMachineBlock", ROOT + "MetaTileEntity", ROOT + "CommonMetaTileEntity");
            GregTechHatchTextures.requirePortAbi(type, type.getName(), false);
            GregTechHatchTextures.requireEmptyTextures(definition.prototype());
        } catch (ReflectiveOperationException | IOException | SecurityException unavailable) { throw gap(unavailable.getMessage()); }
        // 原 inactive 类型标志；AE 活动和真实库存不参与口层选择。
        IIconContainer icon = item ? Textures.BlockIcons.OVERLAY_ME_HATCH : Textures.BlockIcons.OVERLAY_ME_FLUID_HATCH;
        if (icon == null) throw gap("原静态前口图标未注册");
        return new Model(tier, icon, revision);
    }

    private static final class Model {
        final int tier; final IIconContainer icon; final long revision;
        Model(int tier, IIconContainer icon, long revision) { this.tier = tier; this.icon = icon; this.revision = revision; }
    }

    private static VanillaBlockAppearance.Unavailable gap(String reason) { return new VanillaBlockAppearance.Unavailable("ME输出仓外观：" + reason); }
}
