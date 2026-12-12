package club.heiqi.qz_architect.building.client.chisel;

import net.minecraft.util.IIcon;
import net.minecraftforge.common.util.ForgeDirection;

import club.heiqi.qz_architect.client.appearance.AppearanceMesh;
import club.heiqi.qz_architect.client.appearance.BlockAccess;
import club.heiqi.qz_architect.client.appearance.VanillaGhostGeometry;

/** CTMX 以面外观察者的右、下为正向。底面从下向上看，图像下方朝北。 */
final class ConnectedFace {

    private static final ForgeDirection[] RIGHT = { ForgeDirection.EAST, ForgeDirection.EAST, ForgeDirection.WEST,
        ForgeDirection.EAST, ForgeDirection.SOUTH, ForgeDirection.NORTH };

    private final ForgeDirection normal;
    private final ForgeDirection right;
    private final ForgeDirection down;
    private final AppearanceMesh.Builder output;
    private final float red;
    private final float green;
    private final float blue;

    ConnectedFace(ForgeDirection normal, AppearanceMesh.Builder output, float[] color) {
        this.normal = normal;
        this.output = output;
        right = RIGHT[normal.ordinal()];
        down = normal == ForgeDirection.UP ? ForgeDirection.SOUTH
            : normal == ForgeDirection.DOWN ? ForgeDirection.NORTH : ForgeDirection.DOWN;
        float shade = VanillaGhostGeometry.shade(normal.ordinal());
        red = color[0] * shade;
        green = color[1] * shade;
        blue = color[2] * shade;
    }

    void append(Neighborhood neighbors, IIcon base, IIcon atlas) {
        boolean left = neighbors.join(normal, right.getOpposite(), ForgeDirection.UNKNOWN);
        boolean rightEdge = neighbors.join(normal, right, ForgeDirection.UNKNOWN);
        boolean top = neighbors.join(normal, down.getOpposite(), ForgeDirection.UNKNOWN);
        boolean bottom = neighbors.join(normal, down, ForgeDirection.UNKNOWN);
        if (!left && !rightEdge && !top && !bottom) {
            patch(base, 0, 0, 1, 0, 0, 16);
            return;
        }
        for (int row = 0; row < 2; row++) {
            for (int col = 0; col < 2; col++) {
                boolean horizontal = col == 0 ? left : rightEdge;
                boolean vertical = row == 0 ? top : bottom;
                float x = col * .5F;
                float y = row * .5F;
                if (!horizontal && !vertical) {
                    patch(base, x, y, .5F, col * 8, row * 8, 8);
                    continue;
                }
                // 完整内角用左上组；缺角用右下组；单边按连接轴选另外两组。
                boolean filled = horizontal && vertical && neighbors.join(normal,
                    col == 0 ? right.getOpposite() : right, row == 0 ? down.getOpposite() : down);
                int u = col * 4 + (vertical && !filled ? 8 : 0);
                int v = row * 4 + (horizontal && !filled ? 8 : 0);
                patch(atlas, x, y, .5F, u, v, 4);
            }
        }
    }

    private void patch(IIcon icon, float x, float y, float size, int u, int v, int span) {
        float left = icon.getInterpolatedU(u);
        float rightU = icon.getInterpolatedU(u + span);
        float top = icon.getInterpolatedV(v);
        float bottom = icon.getInterpolatedV(v + span);
        vertex(x, y + size, left, bottom);
        vertex(x + size, y + size, rightU, bottom);
        vertex(x + size, y, rightU, top);
        vertex(x, y, left, top);
    }

    private void vertex(float x, float y, float u, float v) {
        float a = x - .5F;
        float b = y - .5F;
        output.vertex(
            .5F + .5F * normal.offsetX + a * right.offsetX + b * down.offsetX,
            .5F + .5F * normal.offsetY + a * right.offsetY + b * down.offsetY,
            .5F + .5F * normal.offsetZ + a * right.offsetZ + b * down.offsetZ,
            u, v, red, green, blue, 1F);
    }

    /** 同格六面共享一次邻域判定。仅查询预览已有的一格边带，包含对角及其前方。 */
    static final class Neighborhood {

        private final BlockAccess access;
        private final BlockAccess.State center;
        private final int x;
        private final int y;
        private final int z;
        private final boolean connectInside;
        private final byte[] matches = new byte[27];

        Neighborhood(BlockAccess access, BlockAccess.State center, int x, int y, int z, boolean connectInside) {
            this.access = access;
            this.center = center;
            this.x = x;
            this.y = y;
            this.z = z;
            this.connectInside = connectInside;
        }

        private boolean join(ForgeDirection face, ForgeDirection first, ForgeDirection second) {
            int dx = first.offsetX + second.offsetX;
            int dy = first.offsetY + second.offsetY;
            int dz = first.offsetZ + second.offsetZ;
            return matches(dx, dy, dz) && (connectInside
                || !matches(dx + face.offsetX, dy + face.offsetY, dz + face.offsetZ));
        }

        private boolean matches(int dx, int dy, int dz) {
            int index = (dx + 1) * 9 + (dy + 1) * 3 + dz + 1;
            if (matches[index] == 0) {
                boolean same = access.getBlock(x + dx, y + dy, z + dz) == center.block
                    && access.getBlockMetadata(x + dx, y + dy, z + dz) == center.metadata;
                matches[index] = (byte) (same ? 1 : -1);
            }
            return matches[index] > 0;
        }
    }
}
