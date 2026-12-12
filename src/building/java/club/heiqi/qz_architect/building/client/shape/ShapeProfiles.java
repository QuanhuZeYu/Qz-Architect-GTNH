package club.heiqi.qz_architect.building.client.shape;

import club.heiqi.qz_architect.building.shape.ShapeState;
import club.heiqi.qz_architect.building.client.shape.ShapeMesh.Point;
import club.heiqi.qz_architect.client.PreviewPart;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance.Unavailable;

/** 以局部 YZ 截面沿 X 拉伸，连续段共用边界，不生成内部隔板。 */
final class ShapeProfiles {
    private ShapeProfiles() {}

    static void roof(ShapeMesh mesh, int id) {
        double low;
        double high;
        if (id >= 94 && id <= 111) {
            // 普通和发光各一组，依次为二分、三分、四分，编号从坡顶向下。
            int index = (id - 94) % 9;
            int count = index < 2 ? 2 : index < 5 ? 3 : 4;
            int first = count == 2 ? 0 : count == 3 ? 2 : 5;
            high = (double) (count + first - index) / count;
            low = (double) (count + first - index - 1) / count;
        } else if (id == 90 || id == 114 || id == 113) {
            low = id == 113 ? 1 : 0.5;
            high = low;
        } else {
            throw new Unavailable("尚无建筑形状网格：" + id);
        }
        strip(mesh, 0, 1, 0, 0, low, high, true, true);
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

    private static void strip(ShapeMesh mesh, double z0, double z1, double floor0, double floor1,
        double top0, double top1, boolean front, boolean back) {
        Point a = new Point(0, floor0, z0);
        Point b = new Point(0, floor1, z1);
        Point c = new Point(1, floor1, z1);
        Point d = new Point(1, floor0, z0);
        Point e = new Point(0, top0, z0);
        Point f = new Point(0, top1, z1);
        Point g = new Point(1, top1, z1);
        Point h = new Point(1, top0, z0);
        mesh.quad(0, false, a, d, c, b);
        mesh.quad(1, true, e, f, g, h);
        mesh.quad(4, false, a, b, f, e);
        mesh.quad(5, false, d, h, g, c);
        if (front && top0 > floor0) {
            mesh.quad(2, false, d, a, e, h);
        }
        if (back && top1 > floor1) {
            mesh.quad(3, false, b, c, g, f);
        }
    }

    static void arch(ShapeMesh mesh, int id) {
        // 各段以所属整拱的圆心为原点，沿切片边界截取同一圆弧。
        double radius = id == 61 ? 0.5 : id == 62 ? 1 : id <= 65 ? 1.5 : 2;
        double centerZ = id == 61 || id == 65 ? 0.5 : id == 68 ? 0 : 1 - radius;
        double centerY = id == 64 || id == 65 || id == 67 || id == 68 ? -1 : 0;
        double start = Math.max(0, centerZ - radius);
        if (id == 63 || id == 66) {
            start = centerZ + Math.sqrt(radius * radius - 1);
        }
        double end = Math.min(1, centerZ + Math.sqrt(radius * radius - centerY * centerY));
        double first = Math.asin((start - centerZ) / radius);
        double last = Math.asin((end - centerZ) / radius);
        int steps = (int) Math.ceil((last - first) * 12 / Math.PI);
        double z = start;
        double y = id == 63 || id == 66 ? 1 : Math.max(0, centerY + radius * Math.cos(first));
        for (int i = 1; i <= steps; i++) {
            double angle = first + (last - first) * i / steps;
            double nextZ = i == steps ? end : centerZ + radius * Math.sin(angle);
            double nextY = i == steps && end < 1 ? 0 : Math.max(0, centerY + radius * Math.cos(angle));
            strip(mesh, z, nextZ, y, nextY, 1, 1, i == 1, i == steps && end == 1);
            z = nextZ;
            y = nextY;
        }
        if (end < 1) {
            strip(mesh, end, 1, 0, 0, 1, 1, false, true);
        }
    }

    static void column(ShapeMesh mesh, int id) {
        double radius = id == 10 ? 0.5 : (18 - id) / 8.0;
        Point bottom = new Point(0.5, 0, 0.5);
        Point top = new Point(0.5, 1, 0.5);
        Point a = new Point(0.5 + radius, 0, 0.5);
        Point b = new Point(a.x, 1, a.z);
        for (int i = 1; i <= 24; i++) {
            double angle = (i % 24) * Math.PI / 12;
            Point c = new Point(0.5 + radius * Math.cos(angle), 0, 0.5 + radius * Math.sin(angle));
            Point d = new Point(c.x, 1, c.z);
            int face = Math.abs(c.x - a.x) > Math.abs(c.z - a.z) ? (a.z < 0.5 ? 2 : 3) : (a.x < 0.5 ? 4 : 5);
            mesh.quad(face, false, a, b, d, c);
            mesh.quad(0, false, bottom, a, c, c);
            mesh.quad(1, false, top, d, b, b);
            a = c;
            b = d;
        }
    }
}
