package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 量子转换器两个玩家工具开关；付费运行许可由独立Resources声明持有。 */
public final class GregTechQuantumForceProfile implements GregTechInvariantProfile {
    public static final String ID = "gregtech:quantum_force_configuration";
    public static final GregTechQuantumForceProfile INSTANCE = new GregTechQuantumForceProfile();
    private static final Set<String> ROOTS = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("mFluidMode", "renderDisabled")));
    private GregTechQuantumForceProfile() {}
    // 固定字段校验和不变变换复用原值，临时量由父固定工作区覆盖。
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return ROOTS; }
    @Override public String validate(SemanticValue value) {
        if (value == null || value.type != SemanticValue.Type.PROPERTIES || !value.propertyValues().keySet().equals(ROOTS)) return "量子转换器需要完整双工具开关";
        for (String key : ROOTS) if (SemanticFields.get(value, key).type != SemanticValue.Type.BOOLEAN) return "量子转换器开关需要BOOLEAN";
        return "";
    }
    public static SemanticValue values(boolean fluid, boolean renderDisabled) {
        return SemanticValue.properties(SemanticValue.property("mFluidMode", SemanticValue.bool(fluid)), SemanticValue.property("renderDisabled", SemanticValue.bool(renderDisabled)));
    }
    /** 消耗流体后取得的增益许可，不是玩家配置；坏typed来源也须先保完整资产。 */
    public static final class Resources implements ResourceOnlyProfile {
        public static final String ID = "gregtech:quantum_force_runtime", KEY = "quantum_force_boosts";
        public static final Resources INSTANCE = new Resources();
        private static final Set<String> ROOTS = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("doFermium", "doNeptunium")));
        private Resources() {}
        // 纯语义保留原资源引用，无负载复制或派生材料；宿主保存与恢复另行计费。
        @Override public long maximumInterpretationBytes() { return 0; }
        @Override public Set<String> sourceFields() { return Collections.emptySet(); }
        @Override public Set<String> resourceSourceFields() { return ROOTS; }
        @Override public Set<String> resourceKeys() { return Collections.singleton(KEY); }
        @Override public String validate(SemanticValue value) { return "量子运行资源没有配置writer"; }
        @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return value; }
        @Override public String resourceProblem(SemanticValue resources) { return ""; }
        public static SemanticValue resources(SemanticValue raw) { return SemanticValue.properties(SemanticValue.property(KEY, raw)); }
    }
}
