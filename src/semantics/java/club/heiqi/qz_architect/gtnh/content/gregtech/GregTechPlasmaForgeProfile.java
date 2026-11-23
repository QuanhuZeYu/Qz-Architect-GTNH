package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 等离子锻炉的玩家收敛与催化剂选择；连续运行优惠独立归资源。 */
public final class GregTechPlasmaForgeProfile implements GregTechInvariantProfile {
    public static final String ID = "gregtech:plasma_forge";
    public static final GregTechPlasmaForgeProfile INSTANCE = new GregTechPlasmaForgeProfile();
    private static final Set<String> KEYS = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("convergence", "catalyst_type")));
    private static final Set<String> ROOTS = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("convergence", "catalystType")));
    private GregTechPlasmaForgeProfile() {}
    @Override public long maximumInterpretationBytes() { return 256; }
    @Override public Set<String> sourceFields() { return ROOTS; }
    @Override public String validate(SemanticValue value) {
        if (value == null || value.type != SemanticValue.Type.PROPERTIES || !value.propertyValues().keySet().equals(KEYS)) return "锻炉配置须仅含convergence与catalyst_type";
        SemanticValue convergence = SemanticFields.get(value, "convergence"), catalyst = SemanticFields.get(value, "catalyst_type");
        if (convergence == null || convergence.type != SemanticValue.Type.BOOLEAN) return "锻炉convergence须为BOOL";
        return catalyst != null && catalyst.type == SemanticValue.Type.INT && catalyst.bits() >= 1 && catalyst.bits() <= 5 ? "" : "锻炉catalyst_type须为INT 1..5";
    }
    public static SemanticValue values(boolean convergence, int catalyst) {
        return SemanticValue.properties(SemanticValue.property("convergence", SemanticValue.bool(convergence)), SemanticValue.property("catalyst_type", SemanticValue.intValue(catalyst)));
    }
    public static boolean convergence(SemanticValue value) { return SemanticFields.get(value, "convergence").bits() != 0; }
    public static int catalyst(SemanticValue value) { return (int) SemanticFields.get(value, "catalyst_type").bits(); }
}
