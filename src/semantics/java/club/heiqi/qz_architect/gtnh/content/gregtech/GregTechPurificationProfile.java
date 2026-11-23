package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 净水玩家配置：主控调试开关，单元并行及数据棒选定的主控坐标意图。 */
public final class GregTechPurificationProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:purification";
    public static final GregTechPurificationProfile INSTANCE = new GregTechPurificationProfile();
    private static final Set<String> SOURCE = keys("debugMode", "configuredParallel", "controller");
    private GregTechPurificationProfile() {}
    @Override public Set<String> sourceFields() { return SOURCE; }
    // 只读固定字段并复用原值，父固定工作区覆盖临时集合；typed 来源由 Core 线性包络持有。
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public String validate(SemanticValue value) {
        String kind = SemanticFields.text(value, "kind");
        if ("plant".equals(kind)) {
            SemanticValue debug = SemanticFields.get(value, "debug");
            return only(value, keys("kind", "debug")) && debug != null && debug.type == SemanticValue.Type.BOOLEAN ? "" : "净水主控需要debug BOOLEAN";
        }
        if (!"unit".equals(kind) || !only(value, keys("kind", "parallel", "plantIntent"))) return "净水配置需要明确plant/unit种类";
        SemanticValue parallel = SemanticFields.get(value, "parallel"), intent = SemanticFields.get(value, "plantIntent");
        if (parallel == null || parallel.type != SemanticValue.Type.INT || parallel.bits() < 1 || parallel.bits() > Integer.MAX_VALUE) return "净水单元parallel需要1..Integer.MAX_VALUE";
        String state = SemanticFields.text(intent, "state");
        if ("unbound".equals(state)) return only(intent, keys("state")) ? "" : "未绑定意图含未知字段";
        if (!"bound".equals(state) || !only(intent, keys("state", "x", "y", "z", "source"))) return "净水单元需要完整绑定坐标意图";
        for (String axis : Arrays.asList("x", "y", "z")) {
            SemanticValue coordinate = SemanticFields.get(intent, axis);
            if (coordinate == null || coordinate.type != SemanticValue.Type.INT) return "净水绑定坐标需要原生INT";
        }
        SemanticValue raw = SemanticFields.get(intent, "source");
        return raw != null && raw.type == SemanticValue.Type.PROPERTIES ? "" : "净水绑定意图缺完整typed坐标来源";
    }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) {
        // 数据棒坐标关系没有所属重定位合同，绝不把绝对坐标当成本地不变量搬运。
        return validate(value).isEmpty() && !bound(value) ? value : null;
    }
    public static boolean bound(SemanticValue value) { return "bound".equals(SemanticFields.text(SemanticFields.get(value, "plantIntent"), "state")); }
    public static SemanticValue plant(boolean debug) { return SemanticValue.properties(SemanticValue.property("kind", SemanticValue.text("plant")), SemanticValue.property("debug", SemanticValue.bool(debug))); }
    public static SemanticValue unit(int parallel, SemanticValue intent) { return SemanticValue.properties(SemanticValue.property("kind", SemanticValue.text("unit")), SemanticValue.property("parallel", SemanticValue.intValue(parallel)), SemanticValue.property("plantIntent", intent)); }
    public static SemanticValue unbound() { return SemanticValue.properties(SemanticValue.property("state", SemanticValue.text("unbound"))); }
    public static SemanticValue bound(int x, int y, int z, SemanticValue source) {
        return SemanticValue.properties(SemanticValue.property("state", SemanticValue.text("bound")), SemanticValue.property("x", SemanticValue.intValue(x)), SemanticValue.property("y", SemanticValue.intValue(y)), SemanticValue.property("z", SemanticValue.intValue(z)), SemanticValue.property("source", source));
    }
    private static Set<String> keys(String... names) { return Collections.unmodifiableSet(new HashSet<>(Arrays.asList(names))); }
    private static boolean only(SemanticValue value, Set<String> keys) { return value != null && value.type == SemanticValue.Type.PROPERTIES && value.propertyValues().keySet().equals(keys); }
}
