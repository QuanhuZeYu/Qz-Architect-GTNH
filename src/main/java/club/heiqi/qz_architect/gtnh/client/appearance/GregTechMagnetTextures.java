package club.heiqi.qz_architect.gtnh.client.appearance;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.IntFunction;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.IIconContainer;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAlignmentProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMagnetProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaState;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechHatchContext;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechMagnetBinding;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 磁体舱只读取原图标资料；背景按世界面，前口与发光按正常facing的扩展UV解释。 */
@SideOnly(Side.CLIENT)
final class GregTechMagnetTextures {
    private static final GregTechResourceModels<Model> MODELS = new GregTechResourceModels<>(GregTechMagnetTextures::gap);
    private static final GregTechCubeAbi ABI = new GregTechCubeAbi(GregTechMagnetTextures::gap);
    private static final String ROOT = "gregtech.api.metatileentity.", HATCH = ROOT + "implementations.MTEHatch";
    private GregTechMagnetTextures() {}
    static boolean matches(ForgeGregTechMachines.Definition definition) { return GregTechMagnetBinding.matchesAppearance(definition); }
    static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition,
        SemanticValue state, int color, int facing, ForgeBlockContent source) {
        String invalid = GregTechMagnetProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechMagnetProfile.ID), state);
        if (!invalid.isEmpty()) throw gap(invalid);
        Model model = MODELS.get(definition, revision -> model(definition, revision));
        SemanticValue appearance = GregTechHatchTextures.appearance(definition, state, model.tier, color, facing, "磁体舱");
        if (!GregTechMetaState.SIDES.get(facing).equals(SemanticFields.text(state, "facing"))) throw gap("正式front与共同六侧不符");
        // exact本类没有IAlignmentProvider；原生标准facing采用NORMAL/NONE，不新增可写姿态配置。
        GregTechMachineTextures.Pose pose = new GregTechMachineTextures.Pose(GregTechAlignmentProfile.rotationPose(GregTechMetaState.SIDES.get(facing), 0, 0));
        GregTechHatchContext contexts = definition.profiles.hatchContext();
        final int texture;
        try { texture = contexts.textureId(appearance); }
        catch (IOException unavailable) { GregTechAbi.expectedFailure(unavailable); throw new VanillaBlockAppearance.Unavailable("磁体舱背景不可用", unavailable); }
        return GregTechResourceModels.faces(model.revision, GregTechMagnetTextures::gap, side -> {
            Object background = GregTechHatchTextures.background(contexts, appearance, texture, model.tier, color, source);
            List<GregTechMachineTextures.Layer> layers = new ArrayList<>(GregTechMachineTextures.layers(new Object[] {background}, side));
            if (layers.isEmpty()) throw gap("机壳背景不可见");
            if (side == facing) {
                layers.addAll(GregTechMachineTextures.extendedIcon(model.front, side, pose));
                // 265实测active/inactive均有同一glow层；开关沿既有资源版本固定策略。
                if (GregTechMachineResources.glowEnabled())
                    for (GregTechMachineTextures.Layer layer : GregTechMachineTextures.extendedIcon(model.glow, side, pose))
                        layers.add(new GregTechMachineTextures.Layer(layer.icon(), layer.rgb(), true, pose.uv(side)));
            }
            return Collections.unmodifiableList(layers);
        });
    }
    private static Model model(ForgeGregTechMachines.Definition definition, long revision) {
        if (!matches(definition)) throw gap("缺少所属固定Binding");
        try {
            int tier = GregTechMagnetBinding.requireAppearance(definition); Class<?> type = definition.prototype().getClass();
            if (type != Class.forName(GregTechMagnetBinding.TYPE, false, Textures.BlockIcons.class.getClassLoader())) throw gap("精确classSpace不符");
            ABI.parents(type, HATCH, ROOT + "implementations.MTEBasicTank", ROOT + "implementations.MTETieredMachineBlock",
                ROOT + "MetaTileEntity", ROOT + "CommonMetaTileEntity");
            GregTechHatchTextures.requirePortAbi(type, GregTechMagnetBinding.TYPE, false);
            GregTechHatchTextures.requireEmptyTextures(definition.prototype());
            IIconContainer front = Textures.BlockIcons.OVERLAY_EMS_HOUSING, glow = Textures.BlockIcons.OVERLAY_EMS_HOUSING_GLOW;
            if (front == null || glow == null) throw gap("原housing或glow图标缺席");
            return new Model(tier, front, glow, revision);
        } catch (ReflectiveOperationException | IOException | LinkageError unavailable) {
            GregTechAbi.expectedFailure(unavailable); throw new VanillaBlockAppearance.Unavailable("磁体舱外观ABI不可用", unavailable);
        }
    }
    private static final class Model {
        final int tier; final IIconContainer front, glow; final long revision;
        Model(int tier, IIconContainer front, IIconContainer glow, long revision) { this.tier = tier; this.front = front; this.glow = glow; this.revision = revision; }
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason) { return new VanillaBlockAppearance.Unavailable("磁体舱外观：" + reason); }
}
