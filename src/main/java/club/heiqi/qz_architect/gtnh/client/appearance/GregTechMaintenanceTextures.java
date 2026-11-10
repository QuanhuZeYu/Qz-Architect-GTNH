package club.heiqi.qz_architect.gtnh.client.appearance;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.IntFunction;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.IIconContainer;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAlignmentProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHatchAppearance;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMaintenanceProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaState;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechHatchContext;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechMaintenanceBinding;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 正常初装的维护前面；维修结果与vis不投射到目标。背景仍按世界面，extFacing只作用于原声明的口层。 */
public final class GregTechMaintenanceTextures {
    private static final GregTechCubeAbi ABI = new GregTechCubeAbi(GregTechMaintenanceTextures::gap);
    private static final String MAINTENANCE = "gregtech.api.metatileentity.implementations.MTEHatchMaintenance",
        HATCH = "gregtech.api.metatileentity.implementations.MTEHatch";
    private GregTechMaintenanceTextures() {}
    public static boolean matches(ForgeGregTechMachines.Definition definition) { return definition != null && !definition.pipe && GregTechMaintenanceProfile.tier(definition.id) >= 0 && GregTechMaintenanceBinding.supported(definition.prototype()); }
    public static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition, SemanticValue state, int color, int facing, ForgeBlockContent source) {
        final long revision = GregTechMachineResources.revision();
        if (!matches(definition) || color < -1 || color > 15 || !definition.profiles.has(GregTechMaintenanceProfile.ID) || !definition.profiles.has(GregTechAlignmentProfile.ID)) throw gap("固定成品、所属配置或染色不符");
        String invalid = GregTechMaintenanceProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechMaintenanceProfile.ID), state);
        if (!invalid.isEmpty()) throw gap(invalid);
        final int tier;
        try { tier = GregTechMaintenanceBinding.requireAppearance(definition); } catch (IOException unavailable) { club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.expectedFailure(unavailable); throw gap(unavailable.getMessage(), unavailable); }
        SemanticValue alignment = GregTechMetaProfiles.values(state, GregTechAlignmentProfile.ID);
        final GregTechMachineTextures.Pose pose = new GregTechMachineTextures.Pose(alignment);
        final int front = GregTechMetaState.SIDES.indexOf(SemanticFields.text(alignment, "forward"));
        if (front < 0 || SemanticFields.flag(alignment, "mirrored")) throw gap("维护原生无可表达镜像姿态");
        Class<?> type = definition.prototype().getClass();
        final boolean extended = definition.id == 90 || definition.id == 111;
        final IIconContainer overlay, glow;
        try {
            String layerOwner = extended ? MAINTENANCE : type.getName();
            ABI.method(type, "getTexture", HATCH, gregtech.api.interfaces.ITexture[].class,
                gregtech.api.interfaces.tileentity.IGregTechTileEntity.class, net.minecraftforge.common.util.ForgeDirection.class,
                net.minecraftforge.common.util.ForgeDirection.class, int.class, boolean.class, boolean.class);
            ABI.method(type, "getTexturesActive", layerOwner, gregtech.api.interfaces.ITexture[].class, gregtech.api.interfaces.ITexture.class);
            ABI.method(type, "getTexturesInactive", layerOwner, gregtech.api.interfaces.ITexture[].class, gregtech.api.interfaces.ITexture.class);
            if (extended) {
                overlay = definition.id == 111 ? Textures.BlockIcons.OVERLAY_AUTOMAINTENANCE_IDLE : Textures.BlockIcons.OVERLAY_MAINTENANCE;
                glow = definition.id == 111 ? Textures.BlockIcons.OVERLAY_AUTOMAINTENANCE_IDLE_GLOW : null;
            } else {
                Field face = type.getDeclaredField("face"); int flags = face.getModifiers();
                if (face.getDeclaringClass() != type || face.getType() != IIconContainer.class || !Modifier.isPrivate(flags) || !Modifier.isStatic(flags) || Modifier.isFinal(flags)) throw gap("特殊维护注册图标容器声明变化");
                face.setAccessible(true); overlay = (IIconContainer) face.get(null); glow = null;
            }
        } catch (ReflectiveOperationException | SecurityException unavailable) { throw gap("静止图层ABI不可用：" + unavailable.getClass().getSimpleName()); }
        if (overlay == null || definition.id == 111 && glow == null) throw gap("维护静止图标未注册");
        if (!definition.profiles.has(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHatchProfiles.APPEARANCE_ID)) throw gap("缺少固定Hatch背景观察");
        final GregTechHatchContext contexts = definition.profiles.hatchContext();
        final SemanticValue appearance = GregTechHatchAppearance.observed(state); final int texture;
        try { texture = contexts.textureId(appearance); } catch (IOException unavailable) { throw gap(unavailable.getMessage()); }
        final boolean luminous = glow != null && GregTechMachineResources.glowEnabled();
        return GregTechResourceModels.faces(revision, GregTechMaintenanceTextures::gap, side -> {
            if (side < 0 || side > 5) throw new IllegalArgumentException("维护材质面超出六侧");
            Object background = GregTechHatchTextures.background(contexts, appearance, texture, tier, color, source);
            List<GregTechMachineTextures.Layer> layers = new ArrayList<>(GregTechMachineTextures.layers(new Object[] {background}, side));
            if (layers.isEmpty()) throw gap("机壳背景不可见");
            if (side == front) {
                if (extended) {
                    layers.addAll(GregTechMachineTextures.extendedIcon(overlay, side, pose));
                    // 复用同一图标资料和UV，只将原glow口层标为自有Layer的emissive数据。
                    if (luminous) for (GregTechMachineTextures.Layer layer : GregTechMachineTextures.extendedIcon(glow, side, pose))
                        layers.add(new GregTechMachineTextures.Layer(layer.icon(), layer.rgb(), true, pose.uv(side)));
                } else layers.addAll(GregTechMachineTextures.iconLayers(overlay, side, 0xFFFFFF, false));
            }
            return Collections.unmodifiableList(layers);
        });
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason, Throwable cause) {
        return new VanillaBlockAppearance.Unavailable("维护仓外观：" + reason, cause);
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason) { return new VanillaBlockAppearance.Unavailable("维护仓外观：" + reason); }
}
