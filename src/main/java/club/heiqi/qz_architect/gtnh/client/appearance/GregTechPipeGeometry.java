package club.heiqi.qz_architect.gtnh.client.appearance;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import club.heiqi.qz_architect.client.appearance.AppearanceMesh;
import club.heiqi.qz_architect.client.appearance.VanillaGhostGeometry;

/** MIT；管线连接体与盖板的不可变面描述，材质取样复用宿主自有几何。 */
final class GregTechPipeGeometry {
    private static final int[] AXIS = {1, 1, 2, 2, 0, 0};
    private static final int[][] TANGENTS = {{0, 2}, {0, 2}, {0, 1}, {0, 1}, {2, 1}, {2, 1}};
    private GregTechPipeGeometry() {}

    static List<Facet> describe(float thickness, int connections, int covers) {
        List<Facet> faces = new ArrayList<>();
        if (thickness == 1) {
            double[] cube = {0, 0, 0, 1, 1, 1};
            for (int side = 0; side < 6; side++) {
                add(faces, side, -1, cube);
                // 265完整直径使用getTextureCovered：主体后追加盖板，二者共用外表面。
                if ((covers & (1 << side)) != 0) add(faces, side, side, cube);
            }
            return Collections.unmodifiableList(faces);
        }
        float low = (1 - thickness) / 2, high = 1 - low;
        double[] core = {low, low, low, high, high, high};
        appendBody(faces, core, low, high, connections);
        appendCovers(faces, low, high, connections, covers);
        return Collections.unmodifiableList(faces);
    }

    private static void appendBody(List<Facet> faces, double[] core, float low, float high, int connections) {
        if (connections == 3 || connections == 12 || connections == 48) {
            // 原生把恰好两侧相反连接合成完整直段，避免额外切面和UV接缝。
            int axis = connections == 3 ? 1 : connections == 12 ? 2 : 0;
            double[] straight = core.clone();
            straight[axis] = 0;
            straight[axis + 3] = 1;
            for (int side = 0; side < 6; side++) add(faces, side, -1, straight);
        } else {
            for (int side = 0; side < 6; side++) {
                if ((connections & (1 << side)) == 0) {
                    add(faces, side, -1, core);
                    continue;
                }
                int axis = AXIS[side];
                double[] arm = core.clone();
                if ((side & 1) == 0) { arm[axis] = 0; arm[axis + 3] = low; }
                else { arm[axis] = high; arm[axis + 3] = 1; }
                // 连接臂只拥有四侧与远端；与核心接触处不产生内部面。
                for (int normal = 0; normal < 6; normal++)
                    if (AXIS[normal] != axis || normal == side) add(faces, normal, -1, arm);
            }
        }
    }

    private static void appendCovers(List<Facet> faces, float low, float high, int connections, int covers) {
        float panelThickness = Math.min(1F / 8, low);
        for (int side = 0; side < 6; side++) if ((covers & (1 << side)) != 0) {
            int axis = AXIS[side];
            double[] panel = {0, 0, 0, 1, 1, 1};
            if ((side & 1) == 0) panel[axis + 3] = panelThickness;
            else panel[axis] = 1 - panelThickness;
            // 每块板有完整内表面；相邻盖板覆盖的侧边按265定义省略。
            add(faces, side ^ 1, side, panel);
            for (int normal = 0; normal < 6; normal++)
                if (AXIS[normal] != axis && (covers & (1 << normal)) == 0) add(faces, normal, side, panel);
            if ((connections & (1 << side)) == 0) add(faces, side, side, panel);
            else appendOpeningStrips(faces, side, panel, low, high);
        }
    }

    private static void appendOpeningStrips(List<Facet> faces, int side, double[] panel, float low, float high) {
        // 只有外表面拆成四条矩形，以保留管道穿出的中心孔。
        int horizontal = TANGENTS[side][0], vertical = TANGENTS[side][1];
        double[] strip = panel.clone();
        strip[vertical + 3] = low;
        add(faces, side, side, strip);
        strip = panel.clone();
        strip[vertical] = high;
        add(faces, side, side, strip);
        strip = panel.clone();
        strip[vertical] = low; strip[vertical + 3] = high; strip[horizontal + 3] = low;
        add(faces, side, side, strip);
        strip = panel.clone();
        strip[vertical] = low; strip[vertical + 3] = high; strip[horizontal] = high;
        add(faces, side, side, strip);
    }

    private static void add(List<Facet> output, int normal, int coverSide, double[] bounds) {
        output.add(new Facet(normal, coverSide, bounds));
    }

    static final class Facet {
        final int normal, coverSide;
        private final double[] bounds;
        Facet(int normal, int coverSide, double[] bounds) {
            this.normal = normal;
            this.coverSide = coverSide;
            this.bounds = bounds.clone();
        }
        /** 仅完整格体面允许按邻格裁剪；薄臂和板件保留原生partial bounds的表面。 */
        boolean fullCubeFace() {
            for (int axis = 0; axis < 3; axis++) if (bounds[axis] != 0 || bounds[axis + 3] != 1) return false;
            return true;
        }
        void append(AppearanceMesh.Builder output, GregTechMachineTextures.Layer layer) {
            float[] rgb = VanillaGhostGeometry.color(layer.rgb());
            float shade = layer.shade(normal);
            // blockFace按整格坐标裁剪UV；西/东翻U后与265标准材质的z/1-z一致。
            // Layer的icon已带标准底面补偿，不能在本层再次补偿。
            VanillaGhostGeometry.blockFace(output, normal, layer.icon(), 0, 0, 0,
                bounds[0], bounds[1], bounds[2], bounds[3], bounds[4], bounds[5], 0, normal >= 4,
                rgb[0] * shade, rgb[1] * shade, rgb[2] * shade);
        }
    }
}
