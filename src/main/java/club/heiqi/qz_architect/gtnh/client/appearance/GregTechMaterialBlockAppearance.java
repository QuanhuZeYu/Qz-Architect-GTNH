package club.heiqi.qz_architect.gtnh.client.appearance;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import club.heiqi.qz_architect.client.PreviewPart;
import club.heiqi.qz_architect.client.appearance.AppearanceMesh;
import club.heiqi.qz_architect.client.appearance.AppearanceTransforms;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.space.SpatialTransform;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMaterialBlockSemantics;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechMaterialBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/**
 * MIT；材料块只读取265的ITexture数据，六面立方体由既有AppearanceMesh和自有backend绘制。
 * BW装饰框架的孔洞来自原生图集透明像素，不套用现代FrameBox的几何、盖板或脚手架行为。
 */
@SideOnly(Side.CLIENT)
public final class GregTechMaterialBlockAppearance {
    private static boolean transformsInstalled;
    private GregTechMaterialBlockAppearance() {}

    public static void install(VanillaBlockAppearance models) {
        GregTechMachineResources.install();
        VanillaBlockAppearance.Renderer renderer = new VanillaBlockAppearance.Renderer() {
            public AppearanceMesh compile(PreviewPart part, PreviewPart.Cell cell, boolean terrain) {
                return GregTechMaterialBlockAppearance.compile(part, cell, Integer.MAX_VALUE);
            }
            public AppearanceMesh compile(PreviewPart part, PreviewPart.Cell cell, boolean terrain, int maximumFaces) {
                return GregTechMaterialBlockAppearance.compile(part, cell, maximumFaces);
            }
            public String problem(PreviewPart part, PreviewPart.Cell cell) {
                return GregTechMaterialBlockAppearance.problem(part, cell);
            }
        };
        for (String identity : GregTechMaterialBlockSemantics.identities())
            models.registry().register(identity, GregTechMaterialBlockSemantics.PROVIDER, null, renderer);
        installTransforms();
    }

    private static synchronized void installTransforms() {
        if (transformsInstalled) return;
        for (String identity : GregTechMaterialBlockSemantics.identities())
            AppearanceTransforms.registry().register(identity, GregTechMaterialBlockSemantics.PROVIDER, AppearanceTransforms.registry().find(identity) == null ? null : "qz:vanilla",
                GregTechMaterialBlockAppearance::transform);
        transformsInstalled = true;
    }

    private static AppearanceTransforms.Result transform(PreviewPart part, PreviewPart.Key key, ContentRecord record,
        SpatialTransform transform) {
        Interpretation before = part.contentStates.get(key);
        if (before == null) return new AppearanceTransforms.Result(record, null, "GT材料块缺少正式外观状态");
        try {
            Interpretation after = part.semantics.transform(before, transform);
            return new AppearanceTransforms.Result(record, part.appearanceData.get(key),
                after.semanticComplete ? null : after.problem, after);
        } catch (IOException failure) { throw new IllegalArgumentException("GT材料块共同旋镜失败", failure); }
    }

    /** 共用MachineResources的stitch与配置代次；本适配器不持有第二套图标或网格缓存。 */
    public static long revision() { return GregTechMachineResources.revision(); }

    public static String problem(PreviewPart part, PreviewPart.Cell cell) {
        try {
            prepare(part, cell);
            // 当前backend保留sprite alpha并混合绘制，但没有按原生opaque/alpha两pass分流和排序。
            // RenderOverlay由客户端机组拥有，服务器或预览BlockAccess返回null不构成缺席证据。
            return "GT材料块外观尚未表达原生不透明/透明双pass与透明面排序；" + GregTechMachineResources.contextProblem();
        } catch (VanillaBlockAppearance.Unavailable gap) { return gap.getMessage(); }
    }

    private static AppearanceMesh compile(PreviewPart part, PreviewPart.Cell cell, int maximumFaces) {
        Prepared prepared = prepare(part, cell);
        if (prepared.faces > maximumFaces)
            throw new VanillaBlockAppearance.BudgetUnavailable("GT材料块面层超过当前共享面预算");
        AppearanceMesh.Builder output = AppearanceMesh.builder();
        for (int side = 0; side < prepared.layers.size(); side++)
            for (GregTechMachineTextures.Layer layer : prepared.layers.get(side)) layer.append(output, side);
        return output.build();
    }

    private static Prepared prepare(PreviewPart part, PreviewPart.Cell cell) {
        Interpretation value = part.contentStates.get(new PreviewPart.Key(cell.x, cell.y, cell.z));
        if (value == null || !value.semanticComplete || !GregTechMaterialBlockSemantics.identities().contains(value.identity))
            throw new VanillaBlockAppearance.Unavailable("GT材料块缺少完整正式外观状态");
        Object adapter = part.blockContent.adapter(value.identity);
        if (!(adapter instanceof GregTechMaterialBlockContent))
            throw new VanillaBlockAppearance.Unavailable("GT材料块缺少当前宿主命名快照");
        GregTechMaterialBlockContent host = (GregTechMaterialBlockContent) adapter;
        String problem = host.problem(value.state);
        if (!problem.isEmpty()) throw new VanillaBlockAppearance.Unavailable(problem);
        Object[][] textures;
        try { textures = host.textures(value.state); }
        catch (ForgeBlockContent.HostEncodingGap gap) { throw new VanillaBlockAppearance.Unavailable(gap.getMessage()); }
        catch (IOException failure) { throw new IllegalStateException("GT材料块已发布纹理读取失败", failure); }
        if (textures == null || textures.length != 6)
            throw new VanillaBlockAppearance.Unavailable("GT材料块缺少六面原生ITexture数据");
        List<List<GregTechMachineTextures.Layer>> layers = new ArrayList<>();
        int faces = 0;
        for (int side = 0; side < textures.length; side++) {
            List<GregTechMachineTextures.Layer> face = GregTechMachineTextures.layers(textures[side], side);
            layers.add(face);
            faces = Math.addExact(faces, face.size());
        }
        if (faces == 0) throw new VanillaBlockAppearance.Unavailable("GT材料块没有有效原生图集面层");
        return new Prepared(layers, faces);
    }

    private static final class Prepared {
        final List<List<GregTechMachineTextures.Layer>> layers;
        final int faces;
        Prepared(List<List<GregTechMachineTextures.Layer>> layers, int faces) { this.layers = layers; this.faces = faces; }
    }
}
