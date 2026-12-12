package club.heiqi.qz_architect.building.client.materials;

import club.heiqi.qz_architect.building.material.DecorativeFamily;
import club.heiqi.qz_architect.building.materials.MaterialsBlocks;
import club.heiqi.qz_architect.building.materials.MaterialsSemantics;
import club.heiqi.qz_architect.client.PreviewPart;
import club.heiqi.qz_architect.client.appearance.AppearanceMesh;
import club.heiqi.qz_architect.client.appearance.BlockAccess;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.client.appearance.VanillaGhostGeometry;

/** 整格网格由宿主按已编码的花色取面纹理与方块染色。 */
public final class MaterialsAppearance {
    private MaterialsAppearance() {}

    public static void install(VanillaBlockAppearance models) {
        for (DecorativeFamily family : MaterialsBlocks.active()) {
            VanillaBlockAppearance.Renderer renderer = family == MaterialsSemantics.ELEVATOR
                ? new Elevator() : models::vanilla;
            models.registry().register(family.identity, family.provider, null, renderer);
        }
    }

    // OpenBlock 使用自定义 renderIdFull，普通电梯的几何仍是按元数据染色的整格。
    private static final class Elevator implements VanillaBlockAppearance.Renderer {
        @Override
        public AppearanceMesh compile(PreviewPart part, PreviewPart.Cell cell, boolean terrain) {
            return compile(part, cell, terrain, Integer.MAX_VALUE);
        }

        @Override
        public AppearanceMesh compile(PreviewPart part, PreviewPart.Cell cell, boolean terrain, int maximumFaces) {
            BlockAccess.State state = new BlockAccess(part, terrain).resolve(cell.record);
            if (state == null) return null;
            AppearanceMesh.Builder output = AppearanceMesh.builder().limitQuads(maximumFaces);
            float[] color = VanillaGhostGeometry.color(state.block.getRenderColor(state.metadata));
            for (int side = 0; side < 6; side++) {
                float shade = VanillaGhostGeometry.shade(side);
                VanillaGhostGeometry.boundedFace(output, side, state.block.getIcon(side, state.metadata),
                    0, 0, 0, 0, 0, 0, 1, 1, 1, color[0] * shade, color[1] * shade, color[2] * shade);
            }
            return output.build();
        }
    }
}
