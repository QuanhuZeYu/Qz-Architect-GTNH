package club.heiqi.qz_architect.building.client.carpenter;

import net.minecraft.util.IIcon;
import net.minecraftforge.common.util.ForgeDirection;

import club.heiqi.qz_architect.building.carpenter.CarpenterState;
import club.heiqi.qz_architect.building.client.carpenter.CarpenterTextures.Surface;
import club.heiqi.qz_architect.client.appearance.AppearanceMesh;
import club.heiqi.qz_architect.client.appearance.VanillaGhostGeometry;

/** 按世界面投影 UV，楼梯各半格共用整张贴图；斜面始终使用主体槽。 */
final class CarpenterMesh {
    private static final float LAYER = 1F / 1024;
    private static final float[] WHITE = { 1, 1, 1 };
    private final AppearanceMesh.Builder output;
    private final CarpenterState state;
    private final CarpenterTextures textures;
    private final Surface[] slopes = new Surface[6];
    private final Surface[] faces = new Surface[6];

    CarpenterMesh(CarpenterState state, CarpenterTextures textures, int maximumFaces) {
        this.state = state;
        this.textures = textures;
        output = AppearanceMesh.builder().limitQuads(maximumFaces);
    }

    AppearanceMesh build() {
        return output.build();
    }

    static final class Point {
        final float x;
        final float y;
        final float z;

        Point(float x, float y, float z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }

        float axis(int side) {
            return side < 2 ? y : side < 4 ? z : x;
        }
    }

    void triangle(int side, Point a, Point b, Point c) {
        cut(side, a, b, c, c);
    }

    // 斜切与镜像会反转顶点次序，以投影面的朝向重新定向。
    void cut(int side, Point a, Point b, Point c, Point d) {
        float nx = (b.y - a.y) * (c.z - a.z) - (b.z - a.z) * (c.y - a.y);
        float ny = (b.z - a.z) * (c.x - a.x) - (b.x - a.x) * (c.z - a.z);
        float nz = (b.x - a.x) * (c.y - a.y) - (b.y - a.y) * (c.x - a.x);
        ForgeDirection normal = ForgeDirection.getOrientation(side);
        if (nx * normal.offsetX + ny * normal.offsetY + nz * normal.offsetZ < 0) {
            quad(side, c, b, a, d == c ? a : d);
        } else {
            quad(side, a, b, c, d);
        }
    }

    void quad(int side, Point a, Point b, Point c, Point d) {
        float plane = a.axis(side);
        boolean flat = plane == b.axis(side) && plane == c.axis(side) && plane == d.axis(side);
        Surface[] cache = flat ? faces : slopes;
        if (cache[side] == null) {
            boolean decorated = flat && (state.cover(side) != null || state.dye(side) != null
                || state.overlay(side) != null || !state.design(side).isEmpty());
            cache[side] = textures.surface(state, decorated ? side : CarpenterState.BODY, side, flat);
        }
        Surface surface = cache[side];
        float shade = state.illuminator == null ? VanillaGhostGeometry.shade(side) : 1F;
        if (surface.base != null) {
            layer(side, a, b, c, d, surface.base, surface.color, shade, 0);
        }
        if (surface.overlay != null) {
            layer(side, a, b, c, d, surface.overlay, surface.overlayColor, shade, LAYER);
        }
        if (surface.design != null) {
            layer(side, a, b, c, d, surface.design, WHITE, shade, 2 * LAYER);
        }
    }

    private void layer(int side, Point a, Point b, Point c, Point d, IIcon icon, float[] color, float shade,
        float offset) {
        vertex(side, a, icon, color, shade, offset);
        vertex(side, b, icon, color, shade, offset);
        vertex(side, c, icon, color, shade, offset);
        vertex(side, d, icon, color, shade, offset);
    }

    private void vertex(int side, Point point, IIcon icon, float[] color, float shade, float offset) {
        float u = side < 4 ? point.x : point.z;
        float v = side < 2 ? point.z : 1 - point.y;
        if (side == 2 || side == 5) {
            u = 1 - u;
        }
        ForgeDirection normal = ForgeDirection.getOrientation(side);
        output.vertex(point.x + normal.offsetX * offset, point.y + normal.offsetY * offset,
            point.z + normal.offsetZ * offset, icon.getInterpolatedU(16 * u), icon.getInterpolatedV(16 * v),
            color[0] * shade, color[1] * shade, color[2] * shade, 1F);
    }
}
