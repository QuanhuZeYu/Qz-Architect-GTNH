package club.heiqi.qz_architect.building.client.carpenter;

import club.heiqi.qz_architect.building.carpenter.CarpenterBlocks;
import club.heiqi.qz_architect.building.carpenter.CarpenterSemantics;
import club.heiqi.qz_architect.building.carpenter.CarpenterState;
import club.heiqi.qz_architect.client.PreviewPart;
import club.heiqi.qz_architect.client.appearance.AppearanceMesh;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance.BudgetUnavailable;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance.Unavailable;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;

/** 只读取已完成空间变换的解释，不创建临时世界或原生方块实体。 */
public final class CarpenterAppearance implements VanillaBlockAppearance.Renderer {
    private final CarpenterTextures textures;

    private CarpenterAppearance(CarpenterTextures textures) {
        this.textures = textures;
    }

    public static void install(VanillaBlockAppearance models) {
        VanillaBlockAppearance.Renderer renderer = bind();
        models.registry().register(CarpenterSemantics.BLOCK, CarpenterSemantics.PROVIDER, null, renderer);
        models.registry().register(CarpenterSemantics.SLOPE, CarpenterSemantics.PROVIDER, null, renderer);
        models.registry().register(CarpenterSemantics.STAIRS, CarpenterSemantics.PROVIDER, null, renderer);
    }

    private static VanillaBlockAppearance.Renderer bind() {
        try {
            return new CarpenterAppearance(new CarpenterTextures());
        } catch (ReflectiveOperationException | LinkageError failure) {
            return (part, cell, terrain) -> {
                throw new Unavailable("木匠材质接口不可用", failure);
            };
        }
    }

    @Override
    public AppearanceMesh compile(PreviewPart part, PreviewPart.Cell cell, boolean terrain) {
        return compile(part, cell, terrain, Integer.MAX_VALUE);
    }

    @Override
    public AppearanceMesh compile(PreviewPart part, PreviewPart.Cell cell, boolean terrain, int maximumFaces) {
        if (maximumFaces < 1) {
            throw new BudgetUnavailable("木匠方块暂无可用面额度");
        }
        Interpretation value = part.contentStates.get(new PreviewPart.Key(cell.x, cell.y, cell.z));
        if (value == null || !value.semanticComplete || !value.problem.isEmpty()) {
            throw new Unavailable("缺少木匠方块解释");
        }
        CarpenterState state = CarpenterState.decode(value.identity, value.state);
        if (state == null || CarpenterBlocks.block(value.identity) == null) {
            throw new Unavailable("木匠方块或形状不可用：" + value.identity);
        }
        CarpenterMesh mesh = new CarpenterMesh(state, textures, maximumFaces);
        CarpenterGeometry.draw(mesh, state);
        return mesh.build();
    }
}
