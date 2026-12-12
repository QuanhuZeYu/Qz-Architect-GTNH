package club.heiqi.qz_architect.building.client.carpenter;

import club.heiqi.qz_architect.building.carpenter.CarpenterSemantics;
import club.heiqi.qz_architect.building.carpenter.CarpenterState;
import club.heiqi.qz_architect.building.client.carpenter.CarpenterMesh.Point;

/** 角号的低三位分别表示 X、Y、Z 的正端；同一组角既描述坡的轮廓，也描述楼梯的半格占用。 */
final class CarpenterGeometry {
    private static final int X = 1;
    private static final int Y = 2;
    private static final int Z = 4;
    private static final int[] AXIS = { Y, Y, Z, Z, X, X };
    private static final int[][] RINGS = {
        { 0, 1, 5, 4 }, { 2, 6, 7, 3 }, { 0, 2, 3, 1 },
        { 4, 5, 7, 6 }, { 0, 4, 6, 2 }, { 1, 3, 7, 5 }
    };
    private static final Point[] CUBE = corners(0, 0, 0, 1, 1, 1);

    private CarpenterGeometry() {}

    static void draw(CarpenterMesh mesh, CarpenterState state) {
        if (CarpenterSemantics.BLOCK.equals(state.contract)) {
            Point[] box = corners(state.faces(5) ? 0.5F : 0, state.faces(1) ? 0.5F : 0, state.faces(3) ? 0.5F : 0,
                state.faces(4) ? 0.5F : 1, state.faces(0) ? 0.5F : 1, state.faces(2) ? 0.5F : 1);
            for (int side = 0; side < 6; side++) {
                face(mesh, side, box);
            }
        } else if (CarpenterSemantics.STAIRS.equals(state.contract)) {
            stairs(mesh, state);
        } else if (state.shape >= 44) {
            prism(mesh, state);
        } else {
            wedge(mesh, state);
        }
    }

    private static Point[] corners(float x, float y, float z, float endX, float endY, float endZ) {
        Point[] points = new Point[8];
        for (int i = 0; i < points.length; i++) {
            points[i] = new Point((i & X) == 0 ? x : endX, (i & Y) == 0 ? y : endY, (i & Z) == 0 ? z : endZ);
        }
        return points;
    }

    private static void face(CarpenterMesh mesh, int side, Point[] box) {
        int[] ring = RINGS[side];
        mesh.quad(side, box[ring[0]], box[ring[1]], box[ring[2]], box[ring[3]]);
    }

    private static boolean positive(int corner, int side) {
        return (corner & AXIS[side]) != 0;
    }

    private static boolean occupied(CarpenterState state, int corner) {
        boolean x = state.faces(positive(corner, 4) ? 5 : 4);
        boolean y = state.faces(positive(corner, 0) ? 1 : 0);
        boolean z = state.faces(positive(corner, 2) ? 3 : 2);
        if (state.shape < 4) {
            return !(x && z);
        }
        if (state.shape >= 36) {
            // 斜切外角连底面也只留三角形。
            return !(x && y || y && z || z && x);
        }
        boolean inside = state.shape >= 12 && state.shape < 20 || state.shape >= 28;
        return !y || !(inside ? x && z : x || z);
    }

    private static void stairs(CarpenterMesh mesh, CarpenterState state) {
        for (int i = 0; i < 8; i++) {
            if (!occupied(state, i)) {
                continue;
            }
            float x = CUBE[i].x / 2;
            float y = CUBE[i].y / 2;
            float z = CUBE[i].z / 2;
            Point[] box = corners(x, y, z, x + 0.5F, y + 0.5F, z + 0.5F);
            for (int side = 0; side < 6; side++) {
                boolean outside = positive(i, side) == ((side & 1) != 0);
                if (outside || !occupied(state, i ^ AXIS[side])) {
                    face(mesh, side, box);
                }
            }
        }
    }

    private static void wedge(CarpenterMesh mesh, CarpenterState state) {
        Point[] polygon = new Point[4];
        for (int side = 0; side < 6; side++) {
            // 内折角的三个高点由两张坡面相连，不再补一片水平三角形。
            if (state.shape >= 12 && state.shape < 20 && side < 2 && state.faces(side)) {
                continue;
            }
            int count = 0;
            for (int i : RINGS[side]) {
                if (occupied(state, i)) {
                    polygon[count++] = CUBE[i];
                }
            }
            if (count >= 3) {
                mesh.quad(side, polygon[0], polygon[1], polygon[2], polygon[count - 1]);
            }
        }
        // 从缺角沿三个轴退一步得到斜切边界。折角另取对角作为两张斜面的公共端点。
        int tip = (state.faces(5) ? X : 0) | (state.faces(1) ? Y : 0) | (state.faces(3) ? Z : 0);
        int top = state.faces(1) ? 1 : 0;
        if (state.shape < 12) {
            int a = state.shape < 4 || state.faces(4) || state.faces(5) ? X : Z;
            int b = state.shape < 4 ? Z : Y;
            int edge = X ^ Y ^ Z ^ a ^ b;
            int projection = state.shape < 4 ? (state.faces(3) ? 3 : 2) : top;
            mesh.cut(projection, CUBE[tip ^ a], CUBE[tip ^ b], CUBE[tip ^ b ^ edge], CUBE[tip ^ a ^ edge]);
        } else if (state.shape < 28) {
            int ridge = state.shape < 20 ? tip : tip ^ Y;
            Point low = CUBE[tip ^ Y];
            Point high = CUBE[tip ^ X ^ Z];
            mesh.triangle(top, low, high, CUBE[ridge ^ X]);
            mesh.triangle(top, low, high, CUBE[ridge ^ Z]);
        } else {
            int apex = state.shape < 36 ? tip : tip ^ X ^ Y ^ Z;
            mesh.triangle(top, CUBE[apex ^ X], CUBE[apex ^ Y], CUBE[apex ^ Z]);
        }
    }

    private static void prism(CarpenterMesh mesh, CarpenterState state) {
        int top = state.faces(1) ? 1 : 0;
        int base = top ^ 1;
        Point center = new Point(0.5F, 0.5F, 0.5F);
        face(mesh, base, CUBE);
        for (int side = 2; side < 6; side++) {
            int a = RINGS[side][0] | (base * Y);
            int b = a ^ (side < 4 ? X : Z);
            Point left = CUBE[a];
            Point right = CUBE[b];
            if (state.faces(side)) {
                Point peak = new Point((left.x + right.x) / 2, 0.5F, (left.z + right.z) / 2);
                mesh.triangle(side, left, right, peak);
                mesh.triangle(top, left, center, peak);
                mesh.triangle(top, right, center, peak);
            } else if (state.shape >= 61) {
                // 楔背是满面，两翼从背部高边下降到带棱的前缘。
                if (state.faces(side ^ 1)) {
                    face(mesh, side, CUBE);
                    mesh.triangle(top, CUBE[a ^ Y], CUBE[b ^ Y], center);
                } else {
                    int back = occupiedBack(state, a) ? a : b;
                    mesh.triangle(side, left, right, CUBE[back ^ Y]);
                    mesh.triangle(top, CUBE[back ^ Y], CUBE[back == a ? b : a], center);
                }
            } else {
                mesh.triangle(top, left, right, center);
            }
        }
    }

    private static boolean occupiedBack(CarpenterState state, int corner) {
        return state.faces(positive(corner, 4) ? 4 : 5) || state.faces(positive(corner, 2) ? 2 : 3);
    }
}
