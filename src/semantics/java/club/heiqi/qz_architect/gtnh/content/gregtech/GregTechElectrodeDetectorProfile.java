package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 电极检测舱仅表达GUI配置；样本和输出归属原raw，原机负责后续回算。 */
public final class GregTechElectrodeDetectorProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:electrode_detector";
    public static final GregTechElectrodeDetectorProfile INSTANCE = new GregTechElectrodeDetectorProfile();
    public static final String DURABILITY = "durability", PERCENTAGE = "percentage";
    public static final int MAX_THRESHOLD = 10000, MAX_PERCENTAGE = 100;
    private static final Set<String> FIELDS = fields("threshold", "inverted", "threshold_type");
    private static final Set<String> SOURCE = fields("mThreshold", "mInverted", "mThresholdType", "mIsOn",
        "mLastDurability", "mLastMaxDurability", "mHasDurabilitySample", "mActive");
    private GregTechElectrodeDetectorProfile() {}

    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return SOURCE; }
    @Override public String validate(SemanticValue value) {
        if (value == null || value.type != SemanticValue.Type.PROPERTIES || !value.propertyValues().keySet().equals(FIELDS))
            return "电极检测舱配置只含threshold/inverted/threshold_type";
        String type = SemanticFields.text(value, "threshold_type");
        if (!DURABILITY.equals(type) && !PERCENTAGE.equals(type)) return "电极检测舱模式须为命名durability/percentage";
        SemanticValue threshold = SemanticFields.get(value, "threshold"), inverted = SemanticFields.get(value, "inverted");
        int maximum = DURABILITY.equals(type) ? MAX_THRESHOLD : MAX_PERCENTAGE;
        if (threshold.type != SemanticValue.Type.INT || threshold.bits() < 0 || threshold.bits() > maximum)
            return "电极检测舱阈值须为模式范围内的非负INT";
        return inverted.type == SemanticValue.Type.BOOLEAN ? "" : "电极检测舱反转须为BOOLEAN";
    }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) {
        return validate(value).isEmpty() ? value : null;
    }
    public static SemanticValue value(int threshold, boolean inverted, String type) {
        return SemanticValue.properties(SemanticValue.property("threshold", SemanticValue.intValue(threshold)),
            SemanticValue.property("inverted", SemanticValue.bool(inverted)), SemanticValue.property("threshold_type", SemanticValue.text(type)));
    }
    public static int threshold(SemanticValue value) { return (int) SemanticFields.get(value, "threshold").bits(); }
    private static Set<String> fields(String... names) { return Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(names))); }
}
