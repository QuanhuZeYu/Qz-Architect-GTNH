package club.heiqi.qz_architect.gtnh.content.enderio.machine;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialState;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 机器和收发器共用的配置。六面键指向世界方向，不是相对正面的槽号。 */
public final class MachineControls {

    public static final List<String> FACES = Collections.unmodifiableList(
        Arrays.asList("down", "up", "north", "south", "west", "east"));
    public static final List<String> IO_MODES = Collections.unmodifiableList(
        Arrays.asList("NONE", "PULL", "PUSH", "PUSH_PULL", "DISABLED"));
    public static final List<String> REDSTONE_MODES = Collections.unmodifiableList(
        Arrays.asList("IGNORE", "ON", "OFF", "NEVER"));

    private MachineControls() {}

    public static String problem(SemanticValue state) {
        int front = FACES.indexOf(SemanticFields.text(state, "facing"));
        int up = FACES.indexOf(SemanticFields.text(state, "up"));
        // 每对相反方向属于同一根轴。翻转后的姿态仍可解释，由宿主另行判定能否安装。
        if (front < 0 || up < 0 || front / 2 == up / 2) {
            return "Ender IO 机器正面和上方必须是互相垂直的方向";
        }
        if (!REDSTONE_MODES.contains(SemanticFields.text(state, "redstone"))) {
            return "Ender IO 机器红石控制模式无效";
        }
        SemanticValue io = SemanticFields.get(state, "io");
        if (io == null || io.type != SemanticValue.Type.PROPERTIES || io.propertyValues().size() != FACES.size()) {
            return "Ender IO 机器必须声明全部六面的 I/O";
        }
        for (String face : FACES) {
            if (!IO_MODES.contains(SemanticFields.text(io, face))) {
                return "Ender IO 机器的 I/O 模式无效：" + face;
            }
        }
        return "";
    }

    public static String placementProblem(SemanticValue state) {
        String problem = problem(state);
        if (!problem.isEmpty()) {
            return problem;
        }
        return "up".equals(SemanticFields.text(state, "up")) ? "" : "Ender IO 机器仅支持直立安装";
    }

    public static SemanticValue transform(SemanticValue state, SpatialTransform transform) {
        if (!problem(state).isEmpty()) {
            return null;
        }
        SemanticValue oriented = SpatialState.transform(state, transform);
        if (oriented == null || transform.isTranslation()) {
            return oriented;
        }
        return rotateIo(state, oriented, transform);
    }

    /** 调用方已验证整机配置。机身保持直立，世界六面仍按完整姿态映射。 */
    public static SemanticValue fitUpright(SemanticValue source, SpatialTransform transform, SemanticValue exact) {
        if (!"up".equals(SemanticFields.text(source, "up"))
            || "up".equals(SpatialState.direction("up", transform))) {
            return null;
        }
        SemanticValue upright = SpatialState.transform(source, transform.uprightOrientation());
        if (upright == null) {
            return null;
        }
        return exact == null ? rotateIo(source, upright, transform)
            : SemanticFields.with(upright, "io", SemanticFields.get(exact, "io"));
    }

    private static SemanticValue rotateIo(SemanticValue state, SemanticValue oriented, SpatialTransform transform) {
        SemanticValue io = SemanticFields.get(state, "io");
        Map<String, SemanticValue> rotated = new TreeMap<>();
        for (String face : FACES) {
            rotated.put(SpatialState.direction(face, transform), SemanticFields.get(io, face));
        }
        return SemanticFields.with(oriented, "io", SemanticFields.value(rotated));
    }
}
