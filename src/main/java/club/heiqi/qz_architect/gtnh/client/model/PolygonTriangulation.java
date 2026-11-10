package club.heiqi.qz_architect.gtnh.client.model;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.function.BooleanSupplier;

/** 共享Malisis既有CPU耳切；前三分量为坐标，其余顶点资料由调用方保留，三角形重复末点供四边形backend消费。 */
public final class PolygonTriangulation {
    private PolygonTriangulation() {}
    public static List<float[]> triangles(float[][] polygon, BooleanSupplier active) throws IOException {
        double[] normal = new double[3];
        for (int i = 0; i < polygon.length; i++) {
            float[] a = polygon[i], b = polygon[(i + 1) % polygon.length];
            // 在第一步运算前提升精度，有限的极小或极大float坐标也应保留平面方向。
            normal[0] += ((double) a[1] - b[1]) * ((double) a[2] + b[2]);
            normal[1] += ((double) a[2] - b[2]) * ((double) a[0] + b[0]);
            normal[2] += ((double) a[0] - b[0]) * ((double) a[1] + b[1]);
        }
        int drop = Math.abs(normal[0]) > Math.abs(normal[1]) ? 0 : 1;
        if (Math.abs(normal[2]) > Math.abs(normal[drop])) drop = 2;
        int u = (drop + 1) % 3, v = (drop + 2) % 3;
        double sign = Math.signum(normal[drop]);
        if (sign == 0) throw new IOException("OBJ 多边形没有可解释的平面");
        List<Integer> ring = new ArrayList<>();
        for (int i = 0; i < polygon.length; i++) ring.add(i);
        List<float[]> result = new ArrayList<>();
        while (ring.size() > 3) {
            if (!active.getAsBoolean()) throw new CancellationException();
            boolean clipped = false;
            for (int i = 0; i < ring.size(); i++) {
                int a = ring.get((i + ring.size() - 1) % ring.size()), b = ring.get(i),
                    c = ring.get((i + 1) % ring.size());
                if (sign * cross(polygon[a], polygon[b], polygon[c], u, v) <= 0) continue;
                boolean contains = false;
                for (int p : ring) if (p != a && p != b
                    && p != c
                    && sign * cross(polygon[a], polygon[b], polygon[p], u, v) >= 0
                    && sign * cross(polygon[b], polygon[c], polygon[p], u, v) >= 0
                    && sign * cross(polygon[c], polygon[a], polygon[p], u, v) >= 0) {
                        contains = true;
                        break;
                    }
                if (contains) continue;
                result.add(polygon[a]);
                result.add(polygon[b]);
                result.add(polygon[c]);
                result.add(polygon[c]);
                ring.remove(i);
                clipped = true;
                break;
            }
            if (!clipped) throw new IOException("OBJ 多边形自交或退化，无法解释");
        }
        result.add(polygon[ring.get(0)]);
        result.add(polygon[ring.get(1)]);
        result.add(polygon[ring.get(2)]);
        result.add(polygon[ring.get(2)]);
        return result;
    }

    private static double cross(float[] a, float[] b, float[] c, int u, int v) {
        return ((double) b[u] - a[u]) * ((double) c[v] - a[v]) - ((double) b[v] - a[v]) * ((double) c[u] - a[u]);
    }

}
