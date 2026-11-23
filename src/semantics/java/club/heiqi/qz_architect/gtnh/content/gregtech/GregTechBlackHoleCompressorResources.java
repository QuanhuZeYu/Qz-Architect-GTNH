package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 黑洞已付催化权益，完整typed来源独立于render配置。 */
public final class GregTechBlackHoleCompressorResources implements ResourceOnlyProfile {
    public static final String ID = "gregtech:black_hole_catalysis", CATALYSIS = "black_hole_catalysis";
    public static final GregTechBlackHoleCompressorResources INSTANCE = new GregTechBlackHoleCompressorResources();
    private static final Set<String> ROOTS = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("blackHoleStatus", "blackHoleStability", "catalyzingCounter", "catalyzingCostModifier")));
    private GregTechBlackHoleCompressorResources() {}
    @Override public Set<String> sourceFields() { return Collections.emptySet(); }
    @Override public Set<String> resourceSourceFields() { return ROOTS; }
    @Override public Set<String> resourceKeys() { return Collections.singleton(CATALYSIS); }
    @Override public String validate(SemanticValue value) { return "黑洞催化资源没有可写配置"; }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return value; }
    @Override public String resourceProblem(SemanticValue resources) { return ""; }
    public static SemanticValue resources(SemanticValue heat) { return SemanticValue.properties(SemanticValue.property(CATALYSIS, heat)); }
}
