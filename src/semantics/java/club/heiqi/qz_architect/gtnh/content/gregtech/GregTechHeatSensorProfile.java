package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 温度传感器只配置GUI整数阈值与反转开关；heat是原生读数，保留raw且不解析。 */
public final class GregTechHeatSensorProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:heat_sensor";
    public static final GregTechHeatSensorProfile INSTANCE = new GregTechHeatSensorProfile();
    public static final int MIN_THRESHOLD = 0, MAX_THRESHOLD = 100;
    private static final Set<String> FIELDS = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("threshold", "inverted")));
    private static final Set<String> SOURCE = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("mThreshold", "mInverted", "heat")));
    private GregTechHeatSensorProfile() {}

    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return SOURCE; }
    @Override public String validate(SemanticValue value) {
        if (value == null || value.type != SemanticValue.Type.PROPERTIES || !value.propertyValues().keySet().equals(FIELDS))
            return "温度传感器配置只含threshold和inverted";
        SemanticValue threshold = SemanticFields.get(value, "threshold"), inverted = SemanticFields.get(value, "inverted");
        if (threshold.type != SemanticValue.Type.INT || threshold.bits() < MIN_THRESHOLD || threshold.bits() > MAX_THRESHOLD)
            return "温度传感器阈值须为GUI整数0..100";
        return inverted.type == SemanticValue.Type.BOOLEAN ? "" : "温度传感器反转开关须为BOOLEAN";
    }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) {
        return validate(value).isEmpty() ? value : null;
    }
    @Override public String sourceProblem(SemanticValue source) {
        if (source == null) return "";
        if (source.type != SemanticValue.Type.PROPERTIES) return "温度传感器来源不是compound";
        SemanticValue threshold = SemanticFields.get(source, "mThreshold"), inverted = SemanticFields.get(source, "mInverted");
        if (threshold != null) {
            if (threshold.type != SemanticValue.Type.DOUBLE) return "温度传感器原mThreshold须保持DOUBLE";
            if (!guiThreshold(Double.longBitsToDouble(threshold.bits()))) return "温度传感器原阈值超出GUI有限整数0..100";
        }
        if (inverted != null && (inverted.type != SemanticValue.Type.BYTE || inverted.bits() < 0 || inverted.bits() > 1))
            return "温度传感器原mInverted须为BYTE0/1";
        // 原load缺省DOUBLE0/BYTE0；heat及红石、被测对象、形成和运行历史均不构成配置。
        return "";
    }
    public static boolean guiThreshold(double threshold) {
        return Double.isFinite(threshold) && threshold >= MIN_THRESHOLD && threshold <= MAX_THRESHOLD && threshold == Math.rint(threshold);
    }
    public static SemanticValue value(int threshold, boolean inverted) {
        return SemanticValue.properties(SemanticValue.property("threshold", SemanticValue.intValue(threshold)),
            SemanticValue.property("inverted", SemanticValue.bool(inverted)));
    }
    public static int threshold(SemanticValue value) { return (int) SemanticFields.get(value, "threshold").bits(); }
}
