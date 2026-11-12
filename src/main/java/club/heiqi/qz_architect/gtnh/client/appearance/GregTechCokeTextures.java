package club.heiqi.qz_architect.gtnh.client.appearance;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.IntFunction;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.IIconContainer;
import gregtech.api.util.GTUtility;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAlignmentProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCokeProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaState;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechCokeBinding;

/** 原casing12:0与初装inactive口层；控制器UV消费正式Alignment，仓管口沿普通世界面。 */
@SideOnly(Side.CLIENT)
public final class GregTechCokeTextures {
    private GregTechCokeTextures() {}
    public static boolean matches(ForgeGregTechMachines.Definition definition) { return definition != null && !definition.pipe && GregTechCokeBinding.supported(definition.prototype()); }
    public static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition, SemanticValue state, int color) {
        if (!matches(definition) || color < -1 || color > 15) throw gap("焦炉成品或正式染色不符");
        SemanticValue values = GregTechMetaProfiles.values(state, GregTechCokeProfile.ID); String invalid = GregTechCokeProfile.INSTANCE.validate(values, state); if (!invalid.isEmpty()) throw gap(invalid);
        try { GregTechCokeBinding.requireAppearance(definition); } catch (IOException unavailable) { club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.expectedFailure(unavailable); throw gap(unavailable.getMessage(), unavailable); }
        boolean controller = definition.id == 236; final int front; final GregTechMachineTextures.Pose pose; final int mode;
        if (controller) {
            SemanticValue alignment = GregTechMetaProfiles.values(state, GregTechAlignmentProfile.ID); invalid = new GregTechAlignmentProfile().validate(alignment); if (!invalid.isEmpty()) throw gap(invalid);
            pose = new GregTechMachineTextures.Pose(alignment); front = GregTechMetaState.SIDES.indexOf(SemanticFields.text(alignment, "forward")); mode = -1;
        } else { pose = null; front = GregTechMetaState.SIDES.indexOf(SemanticFields.text(state, "facing")); mode = GregTechCokeProfile.mode(values); }
        if (front < 0 || front > 5 || !controller && mode < 0) throw gap("焦炉缺少正式前面或仓模式");
        long revision = GregTechMachineResources.revision(); boolean indicators = !controller && GregTechMachineResources.hatchIndicators();
        Object background = Textures.BlockIcons.getCasingTextureForId(GTUtility.getCasingTextureIndex(GregTechAPI.sBlockCasings12, 0)); if (background == null) throw gap("焦炉casing12:0背景未注册");
        @SuppressWarnings("unchecked") List<GregTechMachineTextures.Layer>[] faces = (List<GregTechMachineTextures.Layer>[]) new List<?>[6];
        for (int side = 0; side < 6; side++) {
            List<GregTechMachineTextures.Layer> layers = new ArrayList<>(GregTechMachineTextures.layers(new Object[] {background}, side)); if (layers.isEmpty()) throw gap("焦炉背景不可见");
            if (side == front) {
                if (controller) {
                    appendControllerFront(layers, side, pose);
                } else {
                    appendHatchFront(layers, side, mode, indicators);
                }
            }
            faces[side] = Collections.unmodifiableList(layers);
        }

        return GregTechResourceModels.faces(revision, GregTechCokeTextures::gap, side -> {  return faces[side]; });
    }
    private static void appendControllerFront(List<GregTechMachineTextures.Layer> layers, int side, GregTechMachineTextures.Pose pose) {
        layers.addAll(GregTechMachineTextures.extendedIcon(Textures.BlockIcons.COKE_OVEN_OVERLAY_INACTIVE, side, pose));
        if (GregTechMachineResources.glowEnabled()) {
            for (GregTechMachineTextures.Layer layer : GregTechMachineTextures.extendedIcon(
                Textures.BlockIcons.COKE_OVEN_OVERLAY_INACTIVE_GLOW, side, pose)) {
                layers.add(new GregTechMachineTextures.Layer(layer.icon(), layer.rgb(), true, pose.uv(side)));
            }
        }
    }

    private static void appendHatchFront(List<GregTechMachineTextures.Layer> layers, int side, int mode, boolean indicators) {
        IIconContainer pipe = mode == 0 ? Textures.BlockIcons.OVERLAY_PIPE_IN : Textures.BlockIcons.OVERLAY_PIPE_OUT;
        layers.addAll(GregTechMachineTextures.iconLayers(pipe, side, 0xFFFFFF, false));
        if (indicators) {
            layers.addAll(GregTechMachineTextures.iconLayers(
                mode == 0 ? Textures.BlockIcons.ITEM_IN_SIGN
                    : mode == 1 ? Textures.BlockIcons.ITEM_OUT_SIGN : Textures.BlockIcons.FLUID_OUT_SIGN,
                side, 0xFFFFFF, false));
        }
    }

    private static VanillaBlockAppearance.Unavailable gap(String reason, Throwable cause) {
        return new VanillaBlockAppearance.Unavailable("焦炉外观：" + reason, cause);
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason) { return new VanillaBlockAppearance.Unavailable("焦炉外观：" + reason); }
}
