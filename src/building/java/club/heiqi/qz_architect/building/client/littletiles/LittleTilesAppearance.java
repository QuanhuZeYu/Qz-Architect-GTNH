package club.heiqi.qz_architect.building.client.littletiles;

import java.util.Arrays;

import net.minecraft.block.Block;
import net.minecraft.util.IIcon;
import net.minecraftforge.common.util.ForgeDirection;

import club.heiqi.qz_architect.building.littletiles.LittleTilesBlocks;
import club.heiqi.qz_architect.building.littletiles.LittleTilesSemantics;
import club.heiqi.qz_architect.building.littletiles.LittleTilesState;
import club.heiqi.qz_architect.building.littletiles.LittleTilesState.Box;
import club.heiqi.qz_architect.client.PreviewPart;
import club.heiqi.qz_architect.client.appearance.AppearanceMesh;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance.BudgetUnavailable;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance.Unavailable;
import club.heiqi.qz_architect.client.appearance.VanillaGhostGeometry;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;

/** 只消费变换后的微块箱体，不构造原生方块实体。 */
public final class LittleTilesAppearance implements VanillaBlockAppearance.Renderer {
    private static final int GRID = 16;
    private static final int WHITE = 0xFFFFFF;

    public static void install(VanillaBlockAppearance models) {
        models.registry().register(LittleTilesSemantics.BLOCK, LittleTilesSemantics.PROVIDER, null,
            new LittleTilesAppearance());
    }

    @Override
    public AppearanceMesh compile(PreviewPart part, PreviewPart.Cell cell, boolean terrain) {
        return compile(part, cell, terrain, Integer.MAX_VALUE);
    }

    @Override
    public AppearanceMesh compile(PreviewPart part, PreviewPart.Cell cell, boolean terrain, int maximumFaces) {
        if (maximumFaces < 1) {
            throw new BudgetUnavailable("微方块暂无可用面额度");
        }
        LittleTilesState state = at(part, cell, ForgeDirection.UNKNOWN);
        if (state == null || LittleTilesBlocks.block() == null) {
            throw new Unavailable("微方块宿主或箱体解释不可用");
        }
        AppearanceMesh.Builder output = AppearanceMesh.builder().limitQuads(maximumFaces);
        int[] rows = new int[GRID];
        for (ForgeDirection direction : ForgeDirection.VALID_DIRECTIONS) {
            int side = direction.ordinal();
            boolean queryNeighbor = terrain;
            LittleTilesState neighbor = null;
            for (Box box : state.boxes) {
                Block block = LittleTilesBlocks.material(box.block);
                if (block == null) {
                    throw new Unavailable("微方块基材不可用：" + box.block);
                }
                int plane = boundary(box, side);
                boolean border = plane == 0 || plane == GRID;
                int start = side < 2 ? box.minZ : box.minY;
                int end = side < 2 ? box.maxZ : box.maxY;
                Arrays.fill(rows, start, end, columns(box, side));
                // 原生专用接缝只处理同材、同元数据、同染色的非不透明箱体。
                if (!block.isOpaqueCube()) {
                    if (border && queryNeighbor) {
                        neighbor = at(part, cell, direction);
                        queryNeighbor = false;
                    }
                    clip(rows, box, side, border ? GRID - plane : plane, border ? neighbor : state);
                }
                emit(output, rows, start, end, side, plane, block, box);
            }
        }
        return output.build();
    }

    private static LittleTilesState at(PreviewPart part, PreviewPart.Cell cell, ForgeDirection direction) {
        PreviewPart.Key key = new PreviewPart.Key(cell.x + direction.offsetX, cell.y + direction.offsetY,
            cell.z + direction.offsetZ);
        Interpretation value = part.contentStates.get(key);
        if (!readable(value)) return null;
        LittleTilesState target = LittleTilesState.decode(value.state);
        if (target == null || target.link == null) return target;
        // 只在已经读取的相邻记录中查找。目标格差随姿态变化，原生查找键与双方来源最小角核对。
        PreviewPart.Key other = new PreviewPart.Key(key.x + target.link.offset(1), key.y + target.link.offset(2),
            key.z + target.link.offset(3));
        Interpretation peer = part.contentStates.get(other);
        if (!readable(peer) || !LittleTilesSemantics.FIXED_PREVIEW.equals(peer.problem)
            || !Arrays.equals(value.localBasis(), peer.localBasis())) return null;
        LittleTilesState source = LittleTilesState.decode(value.localState);
        LittleTilesState neighbor = LittleTilesState.decode(peer.localState);
        if (source == null || source.link == null || !source.link.pointsTo(neighbor)
            || !neighbor.link.pointsTo(source)) return null;
        return target;
    }

    private static boolean readable(Interpretation value) {
        return value != null && value.semanticComplete && LittleTilesSemantics.BLOCK.equals(value.identity)
            && (value.problem.isEmpty() || LittleTilesSemantics.FIXED_PREVIEW.equals(value.problem));
    }

    private static int boundary(Box box, int side) {
        switch (side) {
            case 0:
                return box.minY;
            case 1:
                return box.maxY;
            case 2:
                return box.minZ;
            case 3:
                return box.maxZ;
            case 4:
                return box.minX;
            default:
                return box.maxX;
        }
    }

    private static int columns(Box box, int side) {
        int low = side < 4 ? box.minX : box.minZ;
        int high = side < 4 ? box.maxX : box.maxZ;
        return (1 << high) - (1 << low);
    }

    private static int tint(Box box) {
        return box.color == null ? WHITE : box.color;
    }

    private static void clip(int[] rows, Box box, int side, int plane, LittleTilesState adjacent) {
        if (adjacent == null) {
            return;
        }
        for (Box other : adjacent.boxes) {
            if (boundary(other, side ^ 1) != plane || box.meta != other.meta || tint(box) != tint(other)
                || !box.block.equals(other.block)) {
                continue;
            }
            int keep = ~columns(other, side);
            int start = side < 2 ? other.minZ : other.minY;
            int end = side < 2 ? other.maxZ : other.maxY;
            for (int row = start; row < end; row++) {
                rows[row] &= keep;
            }
        }
    }

    // 逐行取连续可见区间，再沿下一行延伸；裁出的矩形仍按整格位置取样。
    private static void emit(AppearanceMesh.Builder output, int[] rows, int start, int end, int side, int plane,
        Block block, Box box) {
        IIcon icon = null;
        float[] color = null;
        float shade = VanillaGhostGeometry.shade(side);
        double depth = (double) plane / GRID;
        for (int row = start; row < end; row++) {
            while (rows[row] != 0) {
                if (icon == null) {
                    icon = block.getIcon(side, box.meta);
                    if (icon == null) {
                        throw new Unavailable("微方块纹理不可用：" + box.block);
                    }
                    int rgb = tint(box);
                    color = VanillaGhostGeometry.color(rgb == WHITE ? block.getRenderColor(box.meta) : rgb);
                }
                int left = Integer.numberOfTrailingZeros(rows[row]);
                int right = left + Integer.numberOfTrailingZeros(~(rows[row] >>> left));
                int strip = (1 << right) - (1 << left);
                int bottom = row;
                while (bottom < end && (rows[bottom] & strip) == strip) {
                    rows[bottom] &= ~strip;
                    bottom++;
                }
                double u0 = (double) left / GRID;
                double u1 = (double) right / GRID;
                double v0 = (double) row / GRID;
                double v1 = (double) bottom / GRID;
                VanillaGhostGeometry.blockFace(output, side, icon, 0, 0, 0,
                    side < 4 ? u0 : depth, side < 2 ? depth : v0, side < 2 ? v0 : side < 4 ? depth : u0,
                    side < 4 ? u1 : depth, side < 2 ? depth : v1, side < 2 ? v1 : side < 4 ? depth : u1,
                    0, false, color[0] * shade, color[1] * shade, color[2] * shade);
            }
        }
    }
}
