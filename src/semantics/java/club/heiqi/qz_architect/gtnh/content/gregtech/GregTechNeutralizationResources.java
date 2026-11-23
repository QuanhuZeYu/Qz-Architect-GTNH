package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 增益剩余及有害副产余额的完整typed证据；不是玩家配置，也不冒认结构扫描缓存为资源。 */
public final class GregTechNeutralizationResources implements ResourceOnlyProfile {
    public static final String ID = "gregtech:neutralization_resources", CYCLE = "neutralization_cycle";
    public static final GregTechNeutralizationResources INSTANCE = new GregTechNeutralizationResources();
    private static final Set<String> ROOTS = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("boosterEUBoost", "boosterBoostTicks", "toxicResidue")));
    private GregTechNeutralizationResources() {}
    // 纯语义保留原资源引用，无负载复制或派生材料；宿主保存与恢复另行计费。
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return Collections.emptySet(); }
    @Override public Set<String> resourceSourceFields() { return ROOTS; }
    @Override public Set<String> resourceKeys() { return Collections.singleton(CYCLE); }
    @Override public String validate(SemanticValue value) { return "中和引擎已付周期没有配置writer"; }
    @Override public SemanticValue transform(SemanticValue value, club.heiqi.qz_architect.core.space.SpatialTransform transform) { return value; }
    @Override public String resourceProblem(SemanticValue resources) { return ""; }
    public static SemanticValue resources(SemanticValue cycle) { return SemanticValue.properties(SemanticValue.property(CYCLE, cycle)); }
}
