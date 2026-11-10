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
import club.heiqi.qz_architect.gtnh.forge.content.GregTechMultiInputBinding;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMultiInputProfile;

/** 四液槽只表现原生 2×2 口与颜色层，槽序号不参与图层或空间变换。 */
@SideOnly(Side.CLIENT)
public final class GregTechMultiInputTextures {
    private static final GregTechCubeAbi ABI = new GregTechCubeAbi(GregTechMultiInputTextures::gap);
    private static final GregTechResourceModels<Model> MODELS = new GregTechResourceModels<>(GregTechMultiInputTextures::gap);
    private GregTechMultiInputTextures() {}
    public static boolean matches(ForgeGregTechMachines.Definition definition) { return definition != null && !definition.pipe && GregTechMultiInputBinding.supported(definition.prototype()); }
    public static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition, SemanticValue state, int color, int facing, ForgeBlockContent source) {
        if (!matches(definition)) throw gap("不属于四槽输入族");
        String invalid = GregTechMultiInputProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechMultiInputProfile.ID));
        if (!definition.profiles.has(GregTechMultiInputProfile.ID) || !invalid.isEmpty()) throw gap(invalid.isEmpty() ? "缺少固定四槽布局" : invalid);
        Model fixed = MODELS.get(definition, revision -> model(definition, revision)); IIconContainer[] colors = Textures.BlockIcons.OVERLAY_INPUT_HATCH_2x2_COLORS;
        if (color < -1 || color > 15 || colors == null || colors.length != 17 || colors[color + 1] == null || Textures.BlockIcons.OVERLAY_INPUT_HATCH_2x2 == null) throw gap("原 2×2 口或颜色表缺失");
        return GregTechHatchTextures.preparePort(definition, state, fixed.tier, color, facing,
            new IIconContainer[] {Textures.BlockIcons.OVERLAY_INPUT_HATCH_2x2, colors[color + 1]}, source, fixed.revision, "四槽输入仓");
    }
    private static Model model(ForgeGregTechMachines.Definition definition, long revision) {
        try {
            int tier = GregTechMultiInputBinding.requireAppearance(definition); Class<?> type = definition.prototype().getClass();
            String root = "gregtech.api.metatileentity.", hatch = root + "implementations.MTEHatch";
            if (GregTechMultiInputBinding.HUMONGOUS.equals(type.getName())) ABI.parents(type, GregTechMultiInputBinding.TYPE, hatch + "Input", hatch, root + "implementations.MTEBasicTank", root + "implementations.MTETieredMachineBlock");
            else ABI.parents(type, hatch + "Input", hatch, root + "implementations.MTEBasicTank", root + "implementations.MTETieredMachineBlock");
            GregTechHatchTextures.requirePortAbi(type, GregTechMultiInputBinding.TYPE, false); return new Model(tier, revision);
        } catch (ReflectiveOperationException | IOException failure) { throw new VanillaBlockAppearance.Unavailable("四槽输入固定材质不可用", GregTechAbi.expectedFailure(failure)); }
    }
    private static final class Model { final int tier; final long revision; Model(int tier, long revision) { this.tier = tier; this.revision = revision; } }
    private static VanillaBlockAppearance.Unavailable gap(String reason) { return new VanillaBlockAppearance.Unavailable("四槽输入外观：" + reason); }
}
