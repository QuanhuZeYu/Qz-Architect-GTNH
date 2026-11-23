package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 从外部总线已付费滤芯余量；控制器转子仍由普通库存持有。 */
public final class GregTechAirFilterResources implements ResourceOnlyProfile {
    public static final String ID = "gregtech:air_filter_resources", FILTER = "air_filter";
    public static final String LOADED = "isFilterLoaded", REMAINING = "filterUsageRemaining";
    public static final GregTechAirFilterResources INSTANCE = new GregTechAirFilterResources();
    private static final Set<String> ROOTS = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(LOADED, REMAINING)));
    private GregTechAirFilterResources() {}
    @Override public Set<String> sourceFields() { return Collections.emptySet(); }
    @Override public Set<String> resourceSourceFields() { return ROOTS; }
    @Override public Set<String> resourceKeys() { return Collections.singleton(FILTER); }
    @Override public String validate(SemanticValue value) { return "滤芯资源没有可写配置"; }
    @Override public SemanticValue transform(SemanticValue value, club.heiqi.qz_architect.core.space.SpatialTransform transform) { return value; }
    // 资源与可恢复资格分别裁决，非空或错型仍完整保留typed原根。
    @Override public String resourceProblem(SemanticValue resources) { return ""; }
    public static SemanticValue resources(SemanticValue filter) { return SemanticValue.properties(SemanticValue.property(FILTER, filter)); }
}
