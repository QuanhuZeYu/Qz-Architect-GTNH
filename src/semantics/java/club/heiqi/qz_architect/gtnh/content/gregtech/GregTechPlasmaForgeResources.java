package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 连续运行取得的燃料折扣完整typed证据；不能作为玩家配置克隆优惠。 */
public final class GregTechPlasmaForgeResources implements ResourceOnlyProfile {
    public static final String ID = "gregtech:plasma_forge_continuity", CONTINUITY = "plasma_forge_continuity";
    public static final String RUNNING = "eRunningTime", DISCOUNT = "eLongDiscountValue";
    public static final GregTechPlasmaForgeResources INSTANCE = new GregTechPlasmaForgeResources();
    private static final Set<String> ROOTS = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(RUNNING, DISCOUNT)));
    private GregTechPlasmaForgeResources() {}
    // 纯语义保留原资源引用，无负载复制或派生材料；宿主保存与恢复另行计费。
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return Collections.emptySet(); }
    @Override public Set<String> resourceSourceFields() { return ROOTS; }
    @Override public Set<String> resourceKeys() { return Collections.singleton(CONTINUITY); }
    @Override public String validate(SemanticValue value) { return "锻炉连续运行资源没有可写配置"; }
    @Override public SemanticValue transform(SemanticValue value, club.heiqi.qz_architect.core.space.SpatialTransform transform) { return value; }
    // 完整原值保留与可恢复资格分开；非空、错型或缺根由宿主报告gap。
    @Override public String resourceProblem(SemanticValue resources) { return ""; }
    public static SemanticValue resources(SemanticValue continuity) { return SemanticValue.properties(SemanticValue.property(CONTINUITY, continuity)); }
}
