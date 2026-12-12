package club.heiqi.qz_architect.building.client.catwalks;

import net.minecraft.block.Block;
import net.minecraft.util.IIcon;
import net.minecraftforge.common.util.ForgeDirection;

import club.heiqi.qz_architect.building.catwalks.CatwalkState;
import club.heiqi.qz_architect.client.appearance.AppearanceMesh;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance.Unavailable;
import club.heiqi.qz_architect.client.appearance.VanillaGhostGeometry;

/** 支柱的交叉纹理按整格取样：中心用中方格，伸臂用相邻的边带。 */
final class SupportMesh {

    private static final double LOW = (1 - 0.5625) / 2;
    private static final double HIGH = 1 - LOW;

    private SupportMesh() {}

    static void draw(AppearanceMesh.Builder output, Block block, CatwalkState state,
        CatwalkAppearance.Neighborhood area, boolean terrain) {
        IIcon icon = block.getIcon(0, state.metadata);
        if (icon == null) {
            throw new Unavailable("缺少 Catwalks 支柱材质");
        }
        for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
            CatwalkState neighbor = area.at(side, 0);
            boolean joined = neighbor != null && neighbor.column;
            boolean arm = joined || side.ordinal() / 2 == state.metadata;
            if (!arm) {
                panel(output, icon, side, LOW, LOW, LOW, HIGH, HIGH, HIGH);
                continue;
            }
            double x0 = start(side.offsetX);
            double y0 = start(side.offsetY);
            double z0 = start(side.offsetZ);
            double x1 = 1 - start(-side.offsetX);
            double y1 = 1 - start(-side.offsetY);
            double z1 = 1 - start(-side.offsetZ);
            for (ForgeDirection face : ForgeDirection.VALID_DIRECTIONS) {
                if (face != side && face != side.getOpposite()) {
                    panel(output, icon, face, x0, y0, z0, x1, y1, z1);
                }
            }
            if (!joined && (!terrain || !area.solid(side, 0, side.getOpposite()))) {
                panel(output, icon, side, x0, y0, z0, x1, y1, z1);
            }
        }
    }

    private static double start(int offset) {
        if (offset == 0) {
            return LOW;
        }
        return offset < 0 ? 0 : HIGH;
    }

    private static void panel(AppearanceMesh.Builder output, IIcon icon, ForgeDirection face, double x0, double y0,
        double z0, double x1, double y1, double z1) {
        int side = face.ordinal();
        float shade = VanillaGhostGeometry.shade(side);
        VanillaGhostGeometry.blockFace(output, side, icon, 0, 0, 0, x0, y0, z0, x1, y1, z1, 0, false, shade, shade,
            shade);
        // 镂空桁架的背面仍需按整格取样，避免将非对称边带的斜撑翻到另一侧。
        VanillaGhostGeometry.blockFace(output, side ^ 1, icon, face.offsetX * (x1 - x0), face.offsetY * (y1 - y0),
            face.offsetZ * (z1 - z0), x0, y0, z0, x1, y1, z1, 0, true, shade, shade, shade);
    }
}
