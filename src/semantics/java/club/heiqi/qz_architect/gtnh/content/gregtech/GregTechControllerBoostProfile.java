package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 冷暖控制器的流体增益许可；预热、运行进度和附属仓流体不属于该配置。 */
public final class GregTechControllerBoostProfile implements GregTechInvariantProfile {
    public static final String ID = "gregtech:controller_boost";
    public static final GregTechControllerBoostProfile INSTANCE = new GregTechControllerBoostProfile();
    private static final Set<String> SOURCE = Collections.unmodifiableSet(new LinkedHashSet<>(
        Arrays.asList("fluidDraining", "pyro")));
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return SOURCE; }
    @Override public String validate(SemanticValue value) {
        if (value == null || value.type != SemanticValue.Type.PROPERTIES
            || !value.propertyValues().keySet().equals(Collections.singleton("enabled"))) return "GT控制器增益配置需要单一enabled开关";
        SemanticValue enabled = SemanticFields.get(value, "enabled");
        return enabled != null && enabled.type == SemanticValue.Type.BOOLEAN ? "" : "GT控制器增益enabled需要BOOLEAN";
    }
    @Override public String validate(SemanticValue value, SemanticValue state) {
        String problem = validate(value);
        if (!problem.isEmpty()) return problem;
        String machine = SemanticFields.text(state, "machine");
        return "multimachine.endothermichfridge".equals(machine) || "multimachine.exothermichearth".equals(machine)
            ? "" : "GT控制器增益配置只属于冷冻机或炉膛的精确型号";
    }
    public static SemanticValue values(boolean enabled) {
        return SemanticValue.properties(SemanticValue.property("enabled", SemanticValue.bool(enabled)));
    }
}
