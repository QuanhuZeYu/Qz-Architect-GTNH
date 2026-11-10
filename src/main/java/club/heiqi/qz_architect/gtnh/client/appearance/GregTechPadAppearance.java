package club.heiqi.qz_architect.gtnh.client.appearance;

import java.io.IOException;

import net.minecraft.block.Block;
import net.minecraft.util.IIcon;

import club.heiqi.qz_architect.client.PreviewPart;
import club.heiqi.qz_architect.client.appearance.AppearanceMesh;
import club.heiqi.qz_architect.client.appearance.AppearanceTransforms;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.client.appearance.VanillaGhostGeometry;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.space.SpatialTransform;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechPadSemantics;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechPadContent;

/** 薄垫按真实1/16高度和当前六面图标生成网格；碰撞包围盒的加倍高度不属于显示模型。 */
public final class GregTechPadAppearance {
    private static final double HEIGHT = 1.0/16.0;
    private GregTechPadAppearance() {}
    public static void install(VanillaBlockAppearance models) {
        // 共享GT方块图集代次使每轮stitch重编UV，不保存旧icon或另建资源缓存。
        GregTechBlockResources.install();
        models.registry().register(GregTechPadSemantics.IDENTITY, GregTechPadSemantics.PROVIDER, null, new VanillaBlockAppearance.Renderer() {
            public AppearanceMesh compile(PreviewPart part, PreviewPart.Cell cell, boolean terrain) {
                return GregTechPadAppearance.compile(part, cell, 6);
            }
            public AppearanceMesh compile(PreviewPart part, PreviewPart.Cell cell, boolean terrain, int maximumFaces) {
                return GregTechPadAppearance.compile(part, cell, maximumFaces);
            }
        });
        AppearanceTransforms.registry().register(GregTechPadSemantics.IDENTITY, GregTechPadSemantics.PROVIDER, AppearanceTransforms.registry().find(GregTechPadSemantics.IDENTITY) == null ? null : "qz:vanilla",
            GregTechPadAppearance::transform);
    }
    private static AppearanceTransforms.Result transform(PreviewPart part, PreviewPart.Key key, ContentRecord record,
        SpatialTransform transform) {
        Interpretation before = part.contentStates.get(key);
        if (before == null) return new AppearanceTransforms.Result(record, null, "GT薄垫缺少正式外观状态");
        try {
            Interpretation after = part.semantics.transform(before, transform);
            String problem = GregTechPadSemantics.problem(after.identity, after.state);
            return new AppearanceTransforms.Result(record, part.appearanceData.get(key), problem.isEmpty() ? null : problem, after);
        } catch (IOException failure) { throw new IllegalArgumentException("GT薄垫共同姿态变换失败", failure); }
    }
    private static AppearanceMesh compile(PreviewPart part, PreviewPart.Cell cell, int maximumFaces) {
        Interpretation value = part.contentStates.get(new PreviewPart.Key(cell.x, cell.y, cell.z));
        if (value == null || !value.semanticComplete) throw new VanillaBlockAppearance.Unavailable("GT薄垫缺少完整正式外观状态");
        Object adapter = part.blockContent.adapter(value.identity);
        if (!(adapter instanceof GregTechPadContent)) throw new VanillaBlockAppearance.Unavailable("GT薄垫缺少当前宿主编码快照");
        GregTechPadContent host = (GregTechPadContent) adapter;
        String problem = host.appearanceProblem(value.state);
        if (!problem.isEmpty()) throw new VanillaBlockAppearance.Unavailable(problem);
        if (maximumFaces < 6) throw new VanillaBlockAppearance.BudgetUnavailable("GT薄垫六面网格超过当前共享面预算");
        int[] basis = GregTechEffectGeometry.basis(SemanticFields.text(GregTechPadSemantics.defaults(value.state), "up"));
        int metadata = host.appearanceMetadata(value.state);
        Block block = host.block();
        AppearanceMesh.Builder output = AppearanceMesh.builder();
        for (int side = 0; side < 6; side++) {
            IIcon icon = block.getIcon(side, metadata);
            if (icon == null) throw new VanillaBlockAppearance.Unavailable("GT薄垫缺少当前图集中的面纹理");
            float shade = VanillaGhostGeometry.shade(GregTechEffectGeometry.side(basis, side));
            AppearanceMesh.Builder face = AppearanceMesh.builder();
            VanillaGhostGeometry.boundedFace(face, side, icon, 0, 0, 0, 0, 0, 0, 1, HEIGHT, 1, shade, shade, shade);
            AppearanceMesh source = face.build();
            GregTechEffectGeometry.append(output, source, basis);
        }
        return output.build();
    }
}
