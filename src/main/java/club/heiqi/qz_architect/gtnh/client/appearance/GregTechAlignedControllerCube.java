package club.heiqi.qz_architect.gtnh.client.appearance;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.IntFunction;
import java.util.function.IntPredicate;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.util.IIcon;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.IIconContainer;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAlignmentProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaState;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMultiblockProfile;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;

/** 标准控制器共享姿态UV和只读图层组装；身份、底纹和正面容器仍由所属族声明。 */
@SideOnly(Side.CLIENT)
final class GregTechAlignedControllerCube {
    private GregTechAlignedControllerCube() {}
    static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition,
        SemanticValue state, int page, int index, IIconContainer front, IIconContainer light) {
        Object[][] pages = Textures.BlockIcons.casingTexturePages;
        if (pages == null || page < 0 || page >= pages.length || pages[page] == null || index < 0
            || index >= pages[page].length || pages[page][index] == null) throw gap("声明页与索引的实际机壳底纹缺失");
        return prepare(definition, state, pages[page][index], front, light);
    }
    static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition,
        SemanticValue state, Object background, IIconContainer front, IIconContainer light) {
        return prepare(definition, state, background, front, light, null, true);
    }
    /** 调用方只选择叠加图标的世界面；普通图标的UV保持世界稳定，不随控制器姿态旋转或镜像。 */
    static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition,
        SemanticValue state, Object background, IIconContainer front, IIconContainer light, IntPredicate overlayFaces) {
        if (overlayFaces == null) throw gap("固定世界面图层选择缺失");
        return prepare(definition, state, background, front, light, overlayFaces, false);
    }
    private static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition,
        SemanticValue state, Object background, IIconContainer front, IIconContainer light, IntPredicate overlayFaces,
        boolean alignedOverlayUv) {
        club.heiqi.qz_architect.gtnh.forge.content.GregTechStandardControllerType type =
            club.heiqi.qz_architect.gtnh.forge.content.GregTechStandardControllerType.find(definition.prototype());
        boolean baseFacing = type != null && type.baseFacingFamily();
        String poseId = baseFacing ? club.heiqi.qz_architect.gtnh.content.gregtech.GregTechBaseFacingProfile.ID : GregTechAlignmentProfile.ID;
        if (!definition.profiles.has(poseId) || !definition.profiles.has(GregTechMultiblockProfile.ID))
            throw gap("固定Definition缺少所属姿态或标准配置绑定");
        if (baseFacing && (alignedOverlayUv || overlayFaces == null)) throw gap("普通front本体须使用固定世界面与世界UV");
        SemanticValue pose = GregTechMetaProfiles.values(state, poseId),
            mode = GregTechMetaProfiles.values(state, GregTechMultiblockProfile.ID);
        String problem = baseFacing ? club.heiqi.qz_architect.gtnh.content.gregtech.GregTechBaseFacingProfile.INSTANCE.validate(pose, state)
            : new GregTechAlignmentProfile().validate(pose);
        if (!problem.isEmpty()) throw gap(problem);
        problem = new GregTechMultiblockProfile().validate(mode);
        if (!problem.isEmpty()) throw gap(problem);
        int forward = GregTechMetaState.SIDES.indexOf(SemanticFields.text(pose, "forward")),
            up = baseFacing ? -1 : GregTechMetaState.SIDES.indexOf(SemanticFields.text(pose, "up"));
        boolean mirrored = !baseFacing && SemanticFields.flag(pose, "mirrored");
        int rotation = baseFacing ? 0 : GregTechVacuumTextures.rotation(forward, up, mirrored);
        long revision = GregTechMachineResources.revision();
        boolean fixedBottom = GregTechMachineResources.fixedBottom(), glow = GregTechMachineResources.glowEnabled();
        if (background == null) throw gap("原生机壳底纹缺失");
        @SuppressWarnings("unchecked")
        List<GregTechMachineTextures.Layer>[] faces = (List<GregTechMachineTextures.Layer>[]) new List<?>[6];
        // 面选择仅决定图层是否存在；UV策略独立决定图标如何取样。既有入口仍只选择正式forward。
        IntPredicate selectedFaces = overlayFaces == null ? side -> side == forward : overlayFaces;
        for (int side = 0; side < faces.length; side++) {
            List<GregTechMachineTextures.Layer> layers = new ArrayList<>(GregTechMachineTextures.layers(new Object[] {background}, side));
            if (layers.isEmpty()) throw gap("机壳底纹不可见");
            if (selectedFaces.test(side)) {
                if (alignedOverlayUv) {
                    GregTechMachineTextures.Uv uv = GregTechMachineTextures.Uv.extended(side, rotation, mirrored, fixedBottom);
                    add(layers, front, uv, false);
                    if (glow && light != null) add(layers, light, uv, true);
                } else {
                    // 普通静态图标沿既有解释器处理底面U、overlay、图集和pass检查。
                    layers.addAll(GregTechMachineTextures.iconLayers(front, side, 0xFFFFFF, false));
                    if (glow && light != null) layers.addAll(GregTechMachineTextures.iconLayers(light, side, 0xFFFFFF, true));
                }
            }
            faces[side] = Collections.unmodifiableList(layers);
        }
        return GregTechResourceModels.faces(revision, GregTechAlignedControllerCube::gap, side -> faces[side]);
    }
    private static void add(List<GregTechMachineTextures.Layer> layers, IIconContainer container,
        GregTechMachineTextures.Uv uv, boolean emissive) {
        if (container == null) throw gap("正面图标容器缺失");
        if (!TextureMap.locationBlocksTexture.equals(container.getTextureFile()) || container.getIconPasses() != 1
            || container.getRenderIconPass() != 0 || !container.canRenderInPass(0) || container.canRenderInPass(1))
            throw gap("正面图标要求非方块图集或额外pass");
        icon(layers, container.getIcon(), uv, emissive);
        IIcon overlay = container.getOverlayIcon();
        if (overlay != null) icon(layers, overlay, uv, emissive);
    }
    private static void icon(List<GregTechMachineTextures.Layer> layers, IIcon icon,
        GregTechMachineTextures.Uv uv, boolean emissive) {
        if (icon == Textures.InvisibleIcon.INVISIBLE_ICON) return;
        layers.add(new GregTechMachineTextures.Layer(GregTechMachineResources.icon(icon, "标准控制器正面"), 0xFFFFFF, emissive, uv));
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason) {
        return new VanillaBlockAppearance.Unavailable("GT标准控制器cube：" + reason);
    }
}
