package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 研究配方成本与已吸收aspect的完整资源证据；普通两槽库存归原 owner。 */
public final class GregTechResearchAspectProfile implements ResourceOnlyProfile {
    public static final String ID = "gregtech:research_aspect_resources", ASPECTS = "research_aspects";
    public static final String COST = "recipeAspectCost", ABSORBED = "aspectsAbsorbed";
    public static final GregTechResearchAspectProfile INSTANCE = new GregTechResearchAspectProfile();
    private static final Set<String> ROOTS = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(COST, ABSORBED)));
    private GregTechResearchAspectProfile() {}
    // 纯语义保留原资源引用，无负载复制或派生材料；宿主保存与恢复另行计费。
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return Collections.emptySet(); }
    @Override public Set<String> resourceSourceFields() { return ROOTS; }
    @Override public Set<String> resourceKeys() { return Collections.singleton(ASPECTS); }
    @Override public String validate(SemanticValue value) { return "研究aspect资源没有可写的配置 profile"; }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return value; }
    // 已吸收值在原生节点取aspect调用后累计，不能免费重放；非零及坏类型完整保留并由 Binding 报恢复缺口。
    // 返回资源错误会使共同捕获丢弃 resources，因此资源保存与恢复资格分开。
    @Override public String resourceProblem(SemanticValue resources) { return ""; }
    public static SemanticValue resources(SemanticValue aspects) {
        return SemanticValue.properties(SemanticValue.property(ASPECTS, aspects));
    }
}
