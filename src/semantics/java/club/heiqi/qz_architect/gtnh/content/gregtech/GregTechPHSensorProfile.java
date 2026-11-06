package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** pH Sensor GUI的阈值和反相；pH读数及红石输出由正常运行派生。 */
public final class GregTechPHSensorProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:ph_sensor";
    public static final GregTechPHSensorProfile INSTANCE = new GregTechPHSensorProfile();
    private static final Set<String> KEYS = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("threshold", "inverted")));
    private static final Set<String> SOURCE = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("mThreshold", "mInverted")));
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return SOURCE; }
    @Override public String validate(SemanticValue value) {
        if (value == null || value.type != SemanticValue.Type.PROPERTIES || !value.propertyValues().keySet().equals(KEYS))
            return "pH Sensor配置需要阈值与反相两个字段";
        String problem = thresholdProblem(SemanticFields.get(value, "threshold"));
        if (!problem.isEmpty()) return problem;
        SemanticValue inverted = SemanticFields.get(value, "inverted");
        return inverted != null && inverted.type == SemanticValue.Type.BOOLEAN ? "" : "pH Sensor反相需要BOOLEAN";
    }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return validate(value).isEmpty() ? value : null; }
    @Override public String sourceProblem(SemanticValue source) {
        if (source == null) return "";
        if (source.type != SemanticValue.Type.PROPERTIES) return "pH Sensor来源不是compound";
        SemanticValue threshold = SemanticFields.get(source, "mThreshold"), inverted = SemanticFields.get(source, "mInverted");
        if (threshold != null) { String problem = thresholdProblem(threshold); if (!problem.isEmpty()) return problem; }
        if (inverted != null && (inverted.type != SemanticValue.Type.BYTE || inverted.bits() < 0 || inverted.bits() > 1))
            return "pH Sensor来源反相需要BYTE0或1";
        // 缺根沿原load的0/false；超界资料保留并反馈缺口，不夹取成玩家可达配置。
        return "";
    }
    public static SemanticValue values(double threshold, boolean inverted) {
        return SemanticValue.properties(SemanticValue.property("threshold", SemanticValue.doubleBits(Double.doubleToRawLongBits(threshold))),
            SemanticValue.property("inverted", SemanticValue.bool(inverted)));
    }
    public static double threshold(SemanticValue value) { return Double.longBitsToDouble(SemanticFields.get(value, "threshold").bits()); }
    private static String thresholdProblem(SemanticValue value) {
        if (value == null || value.type != SemanticValue.Type.DOUBLE) return "pH Sensor阈值需要DOUBLE";
        double threshold = Double.longBitsToDouble(value.bits());
        // 原GUI numbersDouble使用min(14,max(0,val))；仅承诺正常输入形成的有限区间。
        return Double.isFinite(threshold) && threshold >= 0 && threshold <= 14 ? "" : "pH Sensor阈值超出GUI有限0..14范围";
    }
}
