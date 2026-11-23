package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** TT三台的完整开关配置；合法非默认值保留语义，由宿主报告正常写入口缺口。 */
public final class GregTechTtFuelControllerProfile implements GregTechInvariantProfile {
    public static final String ID = "gregtech:tt_fuel_controller";
    public static final GregTechTtFuelControllerProfile INSTANCE = new GregTechTtFuelControllerProfile();
    public static final Set<String> ROOTS = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("ePass", "ePowerPassCover", "eVoid", "eParam")));
    private GregTechTtFuelControllerProfile() {}
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return ROOTS; }
    @Override public String validate(SemanticValue value) {
        if (value == null || value.type != SemanticValue.Type.PROPERTIES || !value.propertyValues().keySet().equals(ROOTS)) return "TT配置需要完整四开关";
        for (String key : ROOTS) { SemanticValue v = SemanticFields.get(value, key); if (v == null || v.type != SemanticValue.Type.BOOLEAN) return "TT开关需要BOOLEAN：" + key; }
        return "";
    }
    public static SemanticValue values(boolean pass, boolean cover, boolean safeVoid, boolean parameters) {
        return SemanticValue.properties(SemanticValue.property("ePass", SemanticValue.bool(pass)), SemanticValue.property("ePowerPassCover", SemanticValue.bool(cover)), SemanticValue.property("eVoid", SemanticValue.bool(safeVoid)), SemanticValue.property("eParam", SemanticValue.bool(parameters)));
    }
    public static SemanticValue defaults() { return values(false, false, false, true); }
}
