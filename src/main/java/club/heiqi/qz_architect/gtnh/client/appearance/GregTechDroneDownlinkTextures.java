package club.heiqi.qz_architect.gtnh.client.appearance;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.IntFunction;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.interfaces.IIconContainer;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAlignmentProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDroneProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaState;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechHatchContext;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 下行仓背景保持世界面编码，只有所属口层消费正式 rotation/facing。 */
@SideOnly(Side.CLIENT)
final class GregTechDroneDownlinkTextures {
    private static final GregTechCubeAbi ABI = new GregTechCubeAbi(GregTechDroneDownlinkTextures::gap);
    private static final GregTechResourceModels<Model> MODELS = new GregTechResourceModels<>(GregTechDroneDownlinkTextures::gap);
    private static final String TYPE = "gregtech.common.tileentities.machines.multi.drone.MTEHatchDroneDownLink",
        HATCH = "gregtech.api.metatileentity.implementations.MTEHatch", TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock";
    private GregTechDroneDownlinkTextures() {}

    static boolean matches(ForgeGregTechMachines.Definition definition) {
        return definition != null && !definition.pipe && TYPE.equals(definition.prototype().getClass().getName());
    }

    static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition,
        SemanticValue state, int color, int facing, ForgeBlockContent source) {
        Model model = MODELS.get(definition, revision -> model(definition, revision));
        SemanticValue appearance = GregTechHatchTextures.appearance(definition, state, model.tier, color, facing, "Downlink");
        SemanticValue config = GregTechMetaProfiles.values(state, GregTechDroneProfiles.DOWNLINK_ID);
        if (!definition.profiles.has(GregTechDroneProfiles.DOWNLINK_ID) || !GregTechDroneProfiles.DOWNLINK.validate(config).isEmpty())
            throw gap("缺少固定 key/rotation 配置");
        if (!GregTechMetaState.SIDES.get(facing).equals(SemanticFields.text(state, "facing"))) throw gap("正式 front 与共同六侧不符");
        GregTechMachineTextures.Pose pose = new GregTechMachineTextures.Pose(GregTechAlignmentProfile.rotationPose(GregTechMetaState.SIDES.get(facing),
            GregTechDroneProfiles.ROTATIONS.indexOf(SemanticFields.text(config, "rotation")), 0));
        GregTechHatchContext contexts = definition.profiles.hatchContext();
        final int texture; try { texture = contexts.textureId(appearance); } catch (IOException unavailable) { throw gap(unavailable.getMessage()); }
        return GregTechResourceModels.faces(model.revision, GregTechDroneDownlinkTextures::gap, side -> {
            Object background = GregTechHatchTextures.background(contexts, appearance, texture, model.tier, color, source);
            List<GregTechMachineTextures.Layer> layers = new ArrayList<>(GregTechMachineTextures.layers(new Object[] {background}, side));
            if (layers.isEmpty()) throw gap("机壳背景不可见");
            if (side == facing) layers.addAll(GregTechMachineTextures.extendedIcon(model.front, side, pose));
            return Collections.unmodifiableList(layers);
        });
    }

    private static Model model(ForgeGregTechMachines.Definition definition, long revision) {
        if (!matches(definition)) throw gap("原型不属于所属族");
        try {
            Object prototype = definition.prototype(); Class<?> type = prototype.getClass();
            ABI.parents(type, HATCH + "Maintenance", HATCH);
            if (!GregTechCubeAbi.hasType(type, "com.gtnewhorizon.structurelib.alignment.IAlignment")) throw gap("精确 Maintenance 对齐继承闭包已变化");
            int tier = ABI.immutableField(type, "mTier", TIERED, byte.class).getByte(prototype);
            GregTechHatchTextures.requirePortAbi(type, TYPE, true);
            Field field = type.getDeclaredField("moduleActive");
            if (field.getType() != IIconContainer.class || !Modifier.isStatic(field.getModifiers()) || !Modifier.isFinal(field.getModifiers()))
                throw gap("原静态 moduleActive 图标声明已变化");
            field.setAccessible(true); IIconContainer front = (IIconContainer) field.get(null);
            if (front == null) throw gap("原 moduleActive 图标尚未注册");
            return new Model(tier, front, revision);
        } catch (ReflectiveOperationException | SecurityException unavailable) { throw gap(unavailable.getMessage()); }
    }

    private static final class Model {
        final int tier; final IIconContainer front; final long revision;
        Model(int tier, IIconContainer front, long revision) { this.tier = tier; this.front = front; this.revision = revision; }
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason) { return new VanillaBlockAppearance.Unavailable("Downlink外观：" + reason); }
}
