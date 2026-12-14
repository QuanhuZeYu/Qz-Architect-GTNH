package club.heiqi.qz_architect.building.shape;

import java.util.Arrays;
import java.util.List;

import club.heiqi.qz_architect.core.space.SpatialState;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 将核心的带符号轴置换还原为安装面和绕局部上轴的四分之一转。 */
final class ShapeOrientation {
    private static final List<String> FACES = Arrays.asList("down", "up", "north", "south", "west", "east");

    // 每行以落脚面为索引，依次列出四个转角下的局部东向。局部南向滞后一格。
    private static final int[][] EAST = {
        { 5, 2, 4, 3 },
        { 5, 3, 4, 2 },
        { 5, 1, 4, 0 },
        { 4, 1, 5, 0 },
        { 2, 1, 3, 0 },
        { 3, 1, 2, 0 }
    };

    private ShapeOrientation() {}

    static int globalFace(int side, int turn, int face) {
        switch (face) {
            case 0:
                return side;
            case 1:
                return side ^ 1;
            case 2:
                return EAST[side][(turn + 1) & 3];
            case 3:
                return EAST[side][(turn + 3) & 3];
            case 4:
                return EAST[side][turn] ^ 1;
            case 5:
                return EAST[side][turn];
            default:
                throw new IllegalArgumentException("无效的局部面：" + face);
        }
    }

    private static int rotate(int face, SpatialTransform transform) {
        return FACES.indexOf(SpatialState.direction(FACES.get(face), transform));
    }

    private static int turn(int side, int east) {
        for (int i = 0; i < 4; i++) {
            if (EAST[side][i] == east) {
                return i;
            }
        }
        throw new IllegalStateException("安装面与局部横轴不正交");
    }

    // 精确镜像不可表达时保留落脚面和局部横轴，横移仍沿该轴；不换左右手成品。
    static ShapeState fit(ShapeState source, SpatialTransform transform) {
        int side = rotate(source.side, transform);
        int east = rotate(source.globalFace(5), transform);
        return target(source, transform, side, turn(side, east), source.offset);
    }

    static ShapeState transform(ShapeState source, SpatialTransform transform) {
        int side = rotate(source.side, transform);
        int east = rotate(source.globalFace(5), transform);
        int south = rotate(source.globalFace(3), transform);
        int turn = turn(side, east);
        int offset = source.offset;
        if (globalFace(side, turn, 3) != south) {
            // 左手基需要形状自身的镜面对称来恢复右手基。无法表达时由核心保留 local_basis。
            switch (mirror(source.shape)) {
                case X:
                    if (offset == Byte.MIN_VALUE) {
                        return null;
                    }
                    offset = -offset;
                    turn = turn(side, east ^ 1);
                    break;
                case DIAGONAL:
                    // x = -z 的对称面会把横移变成纵移，原生只有横向偏移。
                    if (offset != 0) {
                        return null;
                    }
                    turn = turn(side, south ^ 1);
                    break;
                case Z:
                    break;
                default:
                    return null;
            }
        }
        return target(source, transform, side, turn, offset);
    }

    private static ShapeState target(ShapeState source, SpatialTransform transform, int side, int turn, int offset) {
        int disabled = 0;
        for (int face = 0; face < 6; face++) {
            if ((source.disabledConnections & (1 << face)) != 0) {
                disabled |= 1 << rotate(face, transform);
            }
        }
        return new ShapeState(source.shape, source.base, source.baseMeta, source.secondary, source.secondaryMeta,
            side, turn, offset, disabled);
    }

    private enum Mirror { X, Z, DIAGONAL, UNSUPPORTED }

    // 放置时的自动吸附规则不是几何对称性；转角要同时交换两个相邻面。
    private static Mirror mirror(int shape) {
        if (shape >= 21 && shape <= 23 || shape == 116) {
            return Mirror.Z;
        }
        // 左右手成品需要换料，其他未确认对称的装饰件也不能直接沿用原姿态。
        if (shape >= 24 && shape <= 28 || shape >= 40 && shape <= 43
            || shape >= 50 && shape <= 53 || shape == 77 || shape == 78) {
            return Mirror.UNSUPPORTED;
        }
        if (shape == 1 || shape == 2 || shape == 8 || shape == 9
            || shape >= 12 && shape <= 14 || shape == 18 || shape == 19
            || shape == 31 || shape >= 36 && shape <= 38
            || shape == 74 || shape == 76 || shape == 81 || shape == 82 || shape == 88
            || shape == 92 || shape == 93 || shape == 115) {
            return Mirror.DIAGONAL;
        }
        return Mirror.X;
    }
}
