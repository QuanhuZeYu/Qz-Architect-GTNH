package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** HIP已付能量形成的热态；结构coilTier不成为付费资源。 */
public final class GregTechHIPCompressorResources implements ResourceOnlyProfile {
    public static final String ID = "gregtech:hip_heat", HEAT = "hip_heat";
    public static final GregTechHIPCompressorResources INSTANCE = new GregTechHIPCompressorResources();
    private static final Set<String> ROOTS = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("heat", "cooling", "coolingTimer")));
    private GregTechHIPCompressorResources() {}
    @Override public Set<String> sourceFields() { return Collections.emptySet(); }
    @Override public Set<String> resourceSourceFields() { return ROOTS; }
    @Override public Set<String> resourceKeys() { return Collections.singleton(HEAT); }
    @Override public String validate(SemanticValue value) { return "HIP热态资源没有可写配置"; }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return value; }
    @Override public String resourceProblem(SemanticValue resources) { return ""; }
    public static SemanticValue resources(SemanticValue heat) { return SemanticValue.properties(SemanticValue.property(HEAT, heat)); }
}
