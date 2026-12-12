package club.heiqi.qz_architect.building.client.shape;

import club.heiqi.qz_architect.building.client.shape.ShapeMesh.Point;
import club.heiqi.qz_architect.building.shape.ShapeState;
import club.heiqi.qz_architect.client.PreviewPart;

/** 原生平窗位于局部 XY 面，转角窗以 Y 为棱，向西和向南各伸出一翼。 */
final class ShapeWindows {
    private static final double FRAME = 2.0 / 16;
    private static final double FRONT = 0.5 - 1.5 / 16;
    private static final double BACK = 1 - FRONT;
    private static final double PANE = 0.5 / 16;

    private ShapeWindows() {}

    static void draw(ShapeMesh mesh, ShapeState state, PreviewPart part, PreviewPart.Cell cell) {
        boolean corner = state.shape == 31;
        double start = joined(part, cell, state, 0) ? 0 : FRAME;
        double end = joined(part, cell, state, 1) ? 1 : 1 - FRAME;
        double left = joined(part, cell, state, 4) ? 0 : FRAME;
        double right = joined(part, cell, state, corner ? 3 : 5) ? 0 : FRAME;
        if (start > 0) {
            rail(mesh, corner, 0, start);
        }
        if (end < 1) {
            rail(mesh, corner, end, 1);
        }
        if (left > 0) {
            box(mesh, false, 0, left, start, end, FRONT, BACK);
        }
        if (right > 0) {
            if (corner) {
                box(mesh, false, FRONT, BACK, start, end, 1 - right, 1);
            } else {
                box(mesh, false, 1 - right, 1, start, end, FRONT, BACK);
            }
        }
        if (corner) {
            box(mesh, false, FRONT, BACK, start, end, FRONT, BACK);
        } else if (state.shape == 32) {
            box(mesh, false, 0.5 - FRAME, 0.5 + FRAME, start, end, FRONT, BACK);
        }
        if (state.secondary != null) {
            box(mesh, true, left, corner ? FRONT : 1 - right, start, end, 0.5 - PANE, 0.5 + PANE);
            if (corner) {
                box(mesh, true, 0.5 - PANE, 0.5 + PANE, start, end, BACK, 1 - right);
            }
        }
    }

    private static void rail(ShapeMesh mesh, boolean corner, double start, double end) {
        box(mesh, false, 0, corner ? BACK : 1, start, end, FRONT, BACK);
        if (corner) {
            box(mesh, false, FRONT, BACK, start, end, BACK, 1);
        }
    }

    private static boolean joined(PreviewPart part, PreviewPart.Cell cell, ShapeState state, int face) {
        ShapeState other = ShapeAppearance.neighbor(part, cell, state, face);
        if (other == null || !other.window()) {
            return false;
        }
        int opposite = other.localFace(state.globalFace(face) ^ 1);
        int normal = normal(state, face);
        if (normal >= 0) {
            return normal == normal(other, opposite);
        }
        // 转角窗沿棱拼接必须同时接上两翼，允许两翼对换。
        return normal == -1 && normal(other, opposite) == -1 && arms(state) == arms(other);
    }

    private static int arms(ShapeState state) {
        return (1 << state.globalFace(4)) | (1 << state.globalFace(3));
    }

    private static int normal(ShapeState state, int face) {
        if (state.shape != 31) {
            return face == 2 || face == 3 ? -2 : state.globalFace(3) / 2;
        }
        if (face == 0 || face == 1) {
            return -1;
        }
        if (face == 3 || face == 4) {
            return state.globalFace(face == 3 ? 5 : 3) / 2;
        }
        return -2;
    }

    private static void box(ShapeMesh mesh, boolean glass, double x0, double x1, double y0, double y1,
        double z0, double z1) {
        Point a = new Point(x0, y0, z0);
        Point b = new Point(x0, y0, z1);
        Point c = new Point(x1, y0, z1);
        Point d = new Point(x1, y0, z0);
        Point e = new Point(x0, y1, z0);
        Point f = new Point(x0, y1, z1);
        Point g = new Point(x1, y1, z1);
        Point h = new Point(x1, y1, z0);
        mesh.quad(0, glass, a, d, c, b);
        mesh.quad(1, glass, e, f, g, h);
        mesh.quad(2, glass, d, a, e, h);
        mesh.quad(3, glass, b, c, g, f);
        mesh.quad(4, glass, a, b, f, e);
        mesh.quad(5, glass, d, h, g, c);
    }
}
