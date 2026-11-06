package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** Neutron Sensor的GUI整数阈值与反转；读数、输出与运行对象由原机派生。 */
public final class GregTechNeutronSensorProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:neutron_sensor";
    public static final GregTechNeutronSensorProfile INSTANCE = new GregTechNeutronSensorProfile();
    public static final int MIN_THRESHOLD = 0, MAX_THRESHOLD = 1_200_000_000;
    private static final Set<String> FIELDS = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("threshold", "inverted")));
    private static final Set<String> SOURCE = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("mThreshold", "mInverted", "mBoxContext")));
    private GregTechNeutronSensorProfile() {}

    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return SOURCE; }
    @Override public String validate(SemanticValue value) {
        if (value == null || value.type != SemanticValue.Type.PROPERTIES || !value.propertyValues().keySet().equals(FIELDS))
            return "中子传感器配置只含threshold与inverted";
        SemanticValue threshold = SemanticFields.get(value, "threshold"), inverted = SemanticFields.get(value, "inverted");
        if (threshold.type != SemanticValue.Type.INT || threshold.bits() < MIN_THRESHOLD || threshold.bits() > MAX_THRESHOLD)
            return "中子传感器阈值须为GUI整数0..1200000000";
        return inverted.type == SemanticValue.Type.BOOLEAN ? "" : "中子传感器反转开关须为BOOLEAN";
    }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return validate(value).isEmpty() ? value : null; }
    public static SemanticValue value(int threshold, boolean inverted) {
        return SemanticValue.properties(SemanticValue.property("threshold", SemanticValue.intValue(threshold)),
            SemanticValue.property("inverted", SemanticValue.bool(inverted)));
    }
    public static int threshold(SemanticValue value) { return (int) SemanticFields.get(value, "threshold").bits(); }
}
