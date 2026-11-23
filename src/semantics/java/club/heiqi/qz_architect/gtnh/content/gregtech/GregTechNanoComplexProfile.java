package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 玩家配置和已付缓冲资源分别声明；连接、容量与加工缓存不成为配置。 */
public final class GregTechNanoComplexProfile implements GregTechInvariantProfile {
    public static final String ID = "gregtech:nano_complex";
    public static final GregTechNanoComplexProfile INSTANCE = new GregTechNanoComplexProfile();
    private static final Set<String> FIELDS = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("matrixPortion", "allModuleToggle")));
    private GregTechNanoComplexProfile() {}
    @Override public Set<String> sourceFields() { return FIELDS; }
    // 标量校验和变换复用原值，父固定工作区覆盖临时量；宿主保存另行计费。
    @Override public long maximumInterpretationBytes() { return 0; }
    public static SemanticValue values(int portion, boolean toggle) { return SemanticValue.properties(SemanticValue.property("matrixPortion", SemanticValue.intValue(portion)), SemanticValue.property("allModuleToggle", SemanticValue.bool(toggle))); }
    @Override public String validate(SemanticValue value) {
        if (value == null || value.type != SemanticValue.Type.PROPERTIES || !value.propertyValues().keySet().equals(FIELDS)) return "Nano 配置字段不完整";
        if (SemanticFields.get(value, "matrixPortion").type != SemanticValue.Type.INT || SemanticFields.get(value, "allModuleToggle").type != SemanticValue.Type.BOOLEAN) return "Nano 主控需要完整 INT 分配和 BOOLEAN 模块开关";
        return "";
    }
    /** 首批只恢复空缓冲；非空和错型仍完整保留 typed 原根，恢复能力由宿主单独反馈。 */
    public static final class Resources implements ResourceOnlyProfile {
        public static final String ID = "gregtech:nano_complex_resources", KEY = "nano_complex_buffers";
        public static final Resources INSTANCE = new Resources();
        public static final Set<String> ROOTS = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("history", "currentBlock", "euBuffer")));
        private Resources() {}
        @Override public Set<String> sourceFields() { return Collections.emptySet(); }
        @Override public Set<String> resourceSourceFields() { return ROOTS; }
        @Override public Set<String> resourceKeys() { return Collections.singleton(KEY); }
        // 原始资源树按引用保留且无派生材料；输入持有量由 Core 线性包络计账。
        @Override public long maximumInterpretationBytes() { return 0; }
        @Override public String validate(SemanticValue value) { return "缓冲资源没有配置 writer"; }
        @Override public SemanticValue transform(SemanticValue value, club.heiqi.qz_architect.core.space.SpatialTransform transform) { return value; }
        @Override public String resourceProblem(SemanticValue resources) { return ""; }
        public static SemanticValue resources(SemanticValue raw) { return SemanticValue.properties(SemanticValue.property(KEY, raw)); }
    }
}
