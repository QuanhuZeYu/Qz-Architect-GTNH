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
    private static final int[] NORMALS = {-2, 2, -3, 3, -1, 1};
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
        int[] basis = basis(SemanticFields.text(GregTechPadSemantics.defaults(value.state), "up"));
        int metadata = host.appearanceMetadata(value.state);
        Block block = host.block();
        AppearanceMesh.Builder output = AppearanceMesh.builder();
        boolean reflected = reflected(basis);
        for (int side = 0; side < 6; side++) {
            IIcon icon = block.getIcon(side, metadata);
            if (icon == null) throw new VanillaBlockAppearance.Unavailable("GT薄垫缺少当前图集中的面纹理");
            float shade = VanillaGhostGeometry.shade(side(basis, side));
            AppearanceMesh.Builder face = AppearanceMesh.builder();
            VanillaGhostGeometry.boundedFace(face, side, icon, 0, 0, 0, 0, 0, 0, 1, HEIGHT, 1, shade, shade, shade);
            AppearanceMesh source = face.build();
            for (int vertex = 0; vertex < 4; vertex++) {
                int i = reflected ? 3-vertex : vertex;
                output.vertex(coordinate(source, i, basis[0]), coordinate(source, i, basis[1]), coordinate(source, i, basis[2]),
                    source.get(i, 3), source.get(i, 4), source.get(i, 5), source.get(i, 6), source.get(i, 7), source.get(i, 8));
            }
        }
        return output.build();
    }
    private static float coordinate(AppearanceMesh source, int vertex, int axis) {
        return .5f+(axis < 0 ? -1 : 1)*(source.get(vertex, Math.abs(axis)-1)-.5f);
    }
    /** 语义只有固有上方；原生也没有面内朝向，保持up的旋镜仍使用同一世界对齐图标。 */
    private static int[] basis(String up) {
        switch (up) {
            case "up": return new int[] {1, 2, 3};
            case "down": return new int[] {1, -2, 3};
            case "north": return new int[] {1, 3, -2};
            case "south": return new int[] {1, -3, 2};
            case "west": return new int[] {-2, 1, 3};
            case "east": return new int[] {2, -1, 3};
            default: throw new VanillaBlockAppearance.Unavailable("GT薄垫固有上方不能映射真实模型");
        }
    }
    private static boolean reflected(int[] basis) {
        int parity = 1;
        for (int i = 0; i < 3; i++) {
            if (basis[i] < 0) parity = -parity;
            for (int j = i+1; j < 3; j++) if (Math.abs(basis[i]) > Math.abs(basis[j])) parity = -parity;
        }
        return parity < 0;
    }
    private static int side(int[] basis, int sourceSide) {
        int normal = NORMALS[sourceSide];
        for (int world = 0; world < 3; world++) if (Math.abs(basis[world]) == Math.abs(normal)) {
            int transformed = (basis[world] < 0 ? -1 : 1)*(normal < 0 ? -1 : 1)*(world+1);
            for (int side = 0; side < NORMALS.length; side++) if (NORMALS[side] == transformed) return side;
        }
        throw new IllegalStateException("GT薄垫模型基底未映射法线");
    }
}
