package club.heiqi.qz_architect.building.client.shape;

import club.heiqi.qz_architect.building.shape.ShapeState;
import club.heiqi.qz_architect.building.client.shape.ShapeMesh.Point;
import club.heiqi.qz_architect.client.PreviewPart;

/** 分段斜瓦与受邻接影响的屋面由形状和接缝共同生成。 */
final class ShapeProfiles {
    private ShapeProfiles() {}

    static void roof(ShapeMesh mesh, int id) {
        // 普通和发光各一组，依次为二分、三分、四分，编号从坡顶向下。
        int index = (id - 94) % 9;
        int count = index < 2 ? 2 : index < 5 ? 3 : 4;
        int first = count == 2 ? 0 : count == 3 ? 2 : 5;
        double high = (double) (count + first - index) / count;
        double low = (double) (count + first - index - 1) / count;
        Point a = new Point(0, 0, 0);
        Point b = new Point(0, 0, 1);
        Point c = new Point(1, 0, 1);
        Point d = new Point(1, 0, 0);
        Point e = new Point(0, low, 0);
        Point f = new Point(0, high, 1);
        Point g = new Point(1, high, 1);
        Point h = new Point(1, low, 0);
        mesh.quad(0, false, a, d, c, b);
        mesh.quad(1, true, e, f, g, h);
        mesh.quad(4, false, a, b, f, e);
        mesh.quad(5, false, d, h, g, c);
        if (low > 0) {
            mesh.quad(2, false, d, a, e, h);
        }
        mesh.quad(3, false, b, c, g, f);
    }

    // 依次沿西、南、东、北取边。邻接只改变边中点，不改变角高和中心高度。
    private static final int[] EDGES = { 4, 3, 5, 2 };

    static void junction(ShapeMesh mesh, ShapeState state, PreviewPart part, PreviewPart.Cell cell) {
        int id = state.shape;
        Point[] floor = { new Point(0, 0, 0), new Point(0, 0, 1), new Point(1, 0, 1), new Point(1, 0, 0) };
        mesh.quad(0, false, floor[0], floor[3], floor[2], floor[1]);
        Point center = new Point(0.5, 0.5, 0.5);
        for (int i = 0; i < EDGES.length; i++) {
            int face = EDGES[i];
            Point a = floor[i];
            Point b = floor[(i + 1) % EDGES.length];
            Point p = summit(a, id);
            Point q = summit(b, id);
            if (p.y == q.y && connects(part, cell, state, face, p.y == 1)) {
                Point mid = new Point((a.x + b.x) / 2, 0.5, (a.z + b.z) / 2);
                mesh.quad(1, true, p, mid, center, center);
                mesh.quad(1, true, mid, q, center, center);
                if (p.y == 0) {
                    mesh.quad(face, false, b, a, mid, mid);
                } else {
                    Point foot = new Point(mid.x, 0, mid.z);
                    mesh.quad(face, false, foot, a, p, mid);
                    mesh.quad(face, false, b, foot, mid, q);
                }
            } else {
                mesh.quad(1, true, p, q, center, center);
                if (p.y + q.y > 0) {
                    mesh.quad(face, false, b, a, p, q);
                }
            }
        }
    }

    private static Point summit(Point p, int id) {
        double height;
        if (id == 0 || id == 112) {
            height = p.z;
        } else if (id == 1) {
            height = Math.min(1 - p.x, p.z);
        } else if (id == 2) {
            height = Math.max(1 - p.x, p.z);
        } else {
            height = id >= 5 ? 1 : 0;
        }
        return new Point(p.x, height, p.z);
    }

    private static boolean connects(PreviewPart part, PreviewPart.Cell cell, ShapeState state, int face,
        boolean valley) {
        if ((state.shape == 3 || state.shape == 5) && face >= 4) {
            return true;
        }
        ShapeState other = ShapeAppearance.neighbor(part, cell, state, face);
        if (other == null) {
            return false;
        }
        int id = other.shape;
        if (valley ? id == 5 || id == 6 : id == 3 || id == 4) {
            return true;
        }
        return state.shape >= 3 && state.shape <= 6 && (id == 0 || id == 2 || !valley && id == 1);
    }
}
