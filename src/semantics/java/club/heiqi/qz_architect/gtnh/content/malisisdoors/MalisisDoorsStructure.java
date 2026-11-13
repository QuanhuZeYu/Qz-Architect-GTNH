package club.heiqi.qz_architect.gtnh.content.malisisdoors;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import club.heiqi.qz_architect.core.space.SpatialState;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 多格体积以格位局部空间的正式边界表示；规范材质基底与目标形状各自明确。 */
public final class MalisisDoorsStructure {

    private MalisisDoorsStructure() {}

    public static SemanticValue from(String facing, double[] low, double[] high, SemanticValue attributes)
        throws IOException {
        SemanticValue value = SemanticValue.properties(
            SemanticValue.property("facing", SemanticValue.text(facing)),
            SemanticValue.property("attributes", attributes));
        if (low != null) value = SemanticFields.with(value, "bounds", bounds(low, high, facing, false, null));
        return value;
    }

    public static SemanticValue transform(SemanticValue structure, SpatialTransform transform) throws IOException {
        String facing = SemanticFields.text(structure, "facing"),
            next = "none".equals(facing) ? facing : SpatialState.direction(facing, transform);
        if (next == null) throw new IOException("多格结构缺少命名方向");
        SemanticValue value = SemanticFields.with(structure, "facing", SemanticValue.text(next));
        SemanticValue box = SemanticFields.get(structure, "bounds");
        if (box != null) {
            double[][] pair = read(box);
            value = SemanticFields.with(value, "bounds", bounds(pair[0], pair[1], "none", false, transform));
        }
        return value;
    }

    public static double[][] canonicalBounds(SemanticValue structure) throws IOException {
        SemanticValue box = SemanticFields.get(structure, "bounds");
        if (box == null) return null;
        double[][] pair = read(box);
        return read(bounds(pair[0], pair[1], SemanticFields.text(structure, "facing"), true, null));
    }

    private static double[][] read(SemanticValue box) throws IOException {
        if (box.type != SemanticValue.Type.LIST || box.list()
            .size() != 6) throw new IOException("多格边界需要六个DOUBLE");
        double[][] pair = new double[2][3];
        for (int i = 0; i < 6; i++) {
            SemanticValue value = box.list()
                .get(i);
            if (value.type != SemanticValue.Type.DOUBLE) throw new IOException("多格边界类型错误");
            pair[i / 3][i % 3] = Double.longBitsToDouble(value.bits());
        }
        for (int i = 0; i < 3; i++)
            if (!Double.isFinite(pair[0][i]) || !Double.isFinite(pair[1][i]) || pair[0][i] > pair[1][i])
                throw new IOException("多格边界非法");
        return pair;
    }

    private static SemanticValue bounds(double[] low, double[] high, String facing, boolean inverse,
        SpatialTransform transform) {
        double[] min = { Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY },
            max = { Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY };
        // orient 与 Core 变换均为轴置换/翻转，两个对角端点已包含各轴的全部边界值。
        for (int endpoint = 0; endpoint < 2; endpoint++) {
            double[] bound = endpoint == 0 ? low : high;
            double[] point = { bound[0], bound[1], bound[2] };
            orient(point, facing, inverse);
            if (transform != null) {
                point = transform.direction(point[0] - .5, point[1] - .5, point[2] - .5);
                for (int i = 0; i < 3; i++) point[i] += .5;
            }
            for (int i = 0; i < 3; i++) {
                min[i] = Math.min(min[i], point[i]);
                max[i] = Math.max(max[i], point[i]);
            }
        }
        List<SemanticValue> values = new ArrayList<>();
        for (double value : min) values.add(SemanticValue.doubleBits(Double.doubleToRawLongBits(value)));
        for (double value : max) values.add(SemanticValue.doubleBits(Double.doubleToRawLongBits(value)));
        return SemanticValue.list(values);
    }

    private static void orient(double[] point, String facing, boolean inverse) {
        boolean side = "west".equals(facing) || "east".equals(facing);
        if (!inverse && side) swap(point);
        if ("south".equals(facing) || "west".equals(facing)) point[0] = 1 - point[0];
        if ("north".equals(facing) || "west".equals(facing)) point[2] = 1 - point[2];
        if (inverse && side) swap(point);
    }

    private static void swap(double[] point) {
        double x = point[0];
        point[0] = point[2];
        point[2] = x;
    }
}
