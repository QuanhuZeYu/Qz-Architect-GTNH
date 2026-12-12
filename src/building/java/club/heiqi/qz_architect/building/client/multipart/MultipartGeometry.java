package club.heiqi.qz_architect.building.client.multipart;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import club.heiqi.qz_architect.building.client.multipart.MultipartAppearance.Surface;
import club.heiqi.qz_architect.building.multipart.MultipartState;
import club.heiqi.qz_architect.building.multipart.MultipartState.Part;
import club.heiqi.qz_architect.client.appearance.AppearanceMesh;

/** 按原生槽位轴序 Y、Z、X 划分八分格。柱宽为偶数，半格孔和柱边界均落在格线上。 */
final class MultipartGeometry {
    private static final int N = 8;
    private static final int[] STRIDE = { 1, N, N * N };
    private final Surface[] volume = new Surface[N * N * N];
    private final Surface[] plane = new Surface[N * N];
    private final double[] low = new double[3];
    private final double[] high = new double[3];

    MultipartGeometry(MultipartState state) {
        Map<String, Surface> materials = new HashMap<>();
        Part[] parts = state.parts.toArray(new Part[0]);
        for (Part part : parts) {
            materials.computeIfAbsent(part.material, Surface::new);
        }
        // 后写入者占据交叠体积。面板先比遮光性，角、棱和交叉柱先比尺寸。
        Arrays.sort(parts, (a, b) -> Integer.compare(priority(a, materials.get(a.material)),
            priority(b, materials.get(b.material))));
        for (Part part : parts) {
            fill(part, materials.get(part.material));
        }
    }

    private static int priority(Part part, Surface material) {
        int opaque = material.opaque ? 1 : 0;
        int order = part.size * 2 + opaque;
        switch (part.kind) {
            case "post":
                return order * 16 - part.slot;
            case "edge":
                return (16 + order) * 16 + part.slot;
            case "corner":
                return (32 + order) * 16 + part.slot;
            default:
                return (48 + opaque * 8 + part.size) * 16 + part.slot;
        }
    }

    private void fill(Part part, Surface surface) {
        int[] min = new int[3];
        int[] max = { N, N, N };
        int axis = 0;
        boolean post = "post".equals(part.kind);
        for (int i = 0; i < 3; i++) {
            int direction = part.direction((i + 1) % 3);
            if (post && direction == 0) {
                min[i] = (N - part.size) / 2;
                max[i] = (N + part.size) / 2;
            } else if (!post && direction != 0) {
                axis = i;
                if (direction < 0) {
                    max[i] = part.size;
                } else {
                    min[i] = N - part.size;
                }
            }
        }
        boolean hollow = "hollow".equals(part.kind);
        for (int x = min[2]; x < max[2]; x++) {
            for (int z = min[1]; z < max[1]; z++) {
                for (int y = min[0]; y < max[0]; y++) {
                    if (hollow && (axis == 0 || center(y)) && (axis == 1 || center(z))
                        && (axis == 2 || center(x))) {
                        continue;
                    }
                    volume[(x * N + z) * N + y] = surface;
                }
            }
        }
    }

    private static boolean center(int coordinate) {
        return coordinate >= N / 4 && coordinate < 3 * N / 4;
    }


    void draw(AppearanceMesh.Builder output) {
        for (int side = 0; side < 6; side++) {
            int axis = side / 2;
            int u = (axis + 1) % 3;
            int v = (axis + 2) % 3;
            int step = (side & 1) == 0 ? -1 : 1;
            for (int depth = 0; depth < N; depth++) {
                boolean outside = depth + step < 0 || depth + step >= N;
                for (int i = 0; i < plane.length; i++) {
                    int index = depth * STRIDE[axis] + i % N * STRIDE[u] + i / N * STRIDE[v];
                    Surface current = volume[index];
                    Surface next = outside ? null : volume[index + step * STRIDE[axis]];
                    plane[i] = next == null || (!next.opaque && next != current) ? current : null;
                }
                low[axis] = (double) depth / N;
                high[axis] = (double) (depth + 1) / N;
                merge(output, side, u, v);
            }
        }
    }

    // 同材质且共面的连续区域只交一次面预算。
    private void merge(AppearanceMesh.Builder output, int side, int u, int v) {
        for (int i = 0; i < plane.length; i++) {
            Surface surface = plane[i];
            if (surface == null) {
                continue;
            }
            int width = 1;
            while (i % N + width < N && plane[i + width] == surface) {
                width++;
            }
            int end = i;
            while (end < plane.length && matches(end, width, surface)) {
                Arrays.fill(plane, end, end + width, null);
                end += N;
            }
            low[u] = (double) (i % N) / N;
            high[u] = (double) (i % N + width) / N;
            low[v] = (double) (i / N) / N;
            high[v] = (double) (end / N) / N;
            surface.face(output, side, low, high);
        }
    }

    private boolean matches(int offset, int width, Surface surface) {
        for (int i = offset; i < offset + width; i++) {
            if (plane[i] != surface) {
                return false;
            }
        }
        return true;
    }
}
