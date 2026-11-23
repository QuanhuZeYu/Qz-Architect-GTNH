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

    /** 坏结构属于单项语义问题；变换与解释共用同一边界合同。 */
    public static String problem(SemanticValue structure) {
        if (structure == null) return "";
        if (structure.type != SemanticValue.Type.PROPERTIES) return "多格结构需要属性容器";
        SemanticValue facing = SemanticFields.get(structure, "facing");
        if (facing == null) return "多格结构缺少命名方向";
        if (facing.type != SemanticValue.Type.TEXT || !("none".equals(facing.text())
            || "down".equals(facing.text()) || "up".equals(facing.text()) || "north".equals(facing.text())
            || "south".equals(facing.text()) || "west".equals(facing.text()) || "east".equals(facing.text())))
            return "多格结构含未知方向";
        return boundsProblem(SemanticFields.get(structure, "bounds"));
    }

    private static String boundsProblem(SemanticValue box) {
        if (box == null) return "";
        if (box.type != SemanticValue.Type.LIST || box.list().size() != 6) return "多格边界需要六个DOUBLE";
        for (SemanticValue value : box.list())
            if (value.type != SemanticValue.Type.DOUBLE) return "多格边界类型错误";
        for (int i = 0; i < 3; i++) {
            double low = Double.longBitsToDouble(box.list().get(i).bits());
            double high = Double.longBitsToDouble(box.list().get(i + 3).bits());
            if (!Double.isFinite(low) || !Double.isFinite(high) || low > high) return "多格边界非法";
        }
        return "";
    }

    private static double[][] read(SemanticValue box) throws IOException {
        String problem = boundsProblem(box);
        if (!problem.isEmpty()) throw new IOException(problem);
        double[][] pair = new double[2][3];
        for (int i = 0; i < 6; i++) pair[i / 3][i % 3] = Double.longBitsToDouble(box.list().get(i).bits());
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
