package club.heiqi.qz_architect.building.carpenter;

import java.util.Arrays;
import java.util.List;

import club.heiqi.qz_architect.building.carpenter.CarpenterState.Part;
import club.heiqi.qz_architect.core.space.SpatialState;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 将原生形状号分解为几何族和朝向面集合。形状与装饰槽共用同一张世界面映射。 */
final class CarpenterOrientation {
    private static final List<String> FACES = Arrays.asList("down", "up", "north", "south", "west", "east");
    private static final int D = 1 << 0;
    private static final int U = 1 << 1;
    private static final int N = 1 << 2;
    private static final int S = 1 << 3;
    private static final int W = 1 << 4;
    private static final int E = 1 << 5;

    // 半砖按占据的方向编号；直坡和楼梯按缺口方向编号，侧立形式也属于同一族。
    private static final int[] BLOCK = { 0, W, E, D, U, N, S };
    private static final int[] STRAIGHT = {
        S | E, N | W, N | E, S | W,
        D | N, D | S, D | W, D | E,
        U | N, U | S, U | W, U | E
    };
    private static final int[] CORNER = {
        D | S | E, D | N | W, D | N | E, D | S | W,
        U | S | E, U | N | W, U | N | E, U | S | W
    };
    private static final int[] PRISM = {
        D, U, U | N, U | S, U | W, U | E, U | N | S, U | W | E,
        U | S | E, U | N | W, U | N | E, U | S | W,
        U | N | W | E, U | S | W | E, U | N | S | W, U | N | S | E, U | N | S | W | E
    };
    private static final int[] PRISM_WEDGE = { U | N, U | S, U | W, U | E };

    private CarpenterOrientation() {}

    static boolean supports(String contract, int shape) {
        if (shape < 0) {
            return false;
        }
        if (CarpenterSemantics.BLOCK.equals(contract)) {
            return shape < BLOCK.length;
        }
        return CarpenterSemantics.STAIRS.equals(contract) && shape < 28
            || CarpenterSemantics.SLOPE.equals(contract) && shape < 65;
    }

    private static int[] faceMap(SpatialTransform transform) {
        int[] faces = new int[7];
        for (int side = 0; side < CarpenterState.BODY; side++) {
            faces[side] = FACES.indexOf(SpatialState.direction(FACES.get(side), transform));
        }
        faces[CarpenterState.BODY] = CarpenterState.BODY;
        return faces;
    }

    static CarpenterState transform(CarpenterState source, SpatialTransform transform) {
        return orient(source, faceMap(transform), null);
    }

    static CarpenterState fit(CarpenterState source, SpatialTransform transform) {
        return orient(source, faceMap(transform), faceMap(transform.uprightOrientation()));
    }

    private static CarpenterState orient(CarpenterState source, int[] faces, int[] upright) {
        int shape = targetShape(source, faces);
        // 仅当主体无对应编号时，形状和全部槽位才一起改用直立姿态。
        if (shape < 0 && upright != null) {
            faces = upright;
            shape = targetShape(source, faces);
        }
        if (shape < 0) {
            return null;
        }
        Part[] covers = new Part[7];
        Part[] dyes = new Part[7];
        Part[] overlays = new Part[7];
        String[] designs = new String[7];
        for (int side = 0; side < faces.length; side++) {
            int target = faces[side];
            Part cover = source.cover(side);
            if (cover != null) {
                covers[target] = CarpenterCover.transform(cover, faces, upright);
                if (covers[target] == null) {
                    return null;
                }
            }
            dyes[target] = source.dye(side);
            overlays[target] = source.overlay(side);
            designs[target] = source.design(side);
        }
        return new CarpenterState(source.contract, shape, covers, dyes, overlays, source.illuminator, designs);
    }

    private static int[] family(CarpenterState source) {
        int shape = source.shape;
        if (CarpenterSemantics.BLOCK.equals(source.contract)) {
            return BLOCK;
        }
        if (shape < STRAIGHT.length) {
            return STRAIGHT;
        }
        if (shape < 44) {
            return CORNER;
        }
        return shape < 61 ? PRISM : PRISM_WEDGE;
    }

    private static int first(int[] family, int shape) {
        if (family == CORNER) {
            return shape - (shape - STRAIGHT.length) % CORNER.length;
        }
        if (family == PRISM) {
            return 44;
        }
        return family == PRISM_WEDGE ? 61 : 0;
    }

    static boolean faces(CarpenterState state, int side) {
        int[] family = family(state);
        int mask = family[state.shape - first(family, state.shape)];
        return (mask & (1 << side)) != 0;
    }

    // 仅坡检查完整面。木匠方块（包括半砖）和楼梯的侧盖准入与碰撞面不同。
    static boolean fullSlopeFace(CarpenterState state, int side) {
        int shape = state.shape;
        if (shape >= 36 && shape < 44) {
            return false;
        }
        if (side >= 2 && (shape >= 20 && shape < 28 || shape >= 44 && shape < 61)) {
            return false;
        }
        return faces(state, side ^ 1);
    }

    private static int targetShape(CarpenterState source, int[] faces) {
        int shape = source.shape;
        int[] family = family(source);
        if (family == BLOCK || family == STRAIGHT) {
            return remap(family, 0, shape, faces);
        }
        // 折角的折线和棱锥的底面要求竖轴保持竖直；斜切角由单个顶点决定。
        if (faces[1] > 1 && (shape < 28 || shape >= 44)) {
            return -1;
        }
        return remap(family, first(family, shape), shape, faces);
    }

    private static int remap(int[] family, int first, int shape, int[] faces) {
        int source = family[shape - first];
        int target = 0;
        for (int side = 0; side < CarpenterState.BODY; side++) {
            if ((source & (1 << side)) != 0) {
                target |= 1 << faces[side];
            }
        }
        for (int index = 0; index < family.length; index++) {
            if (family[index] == target) {
                return first + index;
            }
        }
        // 例如带侧枝的棱锥无倒置编号，交由核心保留 local_basis。
        return -1;
    }
}
