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
    @Override public String sourceProblem(SemanticValue source) {
        if (source == null) return "";
        if (source.type != SemanticValue.Type.PROPERTIES) return "中子传感器来源不是compound";
        // 原load优先读取旧mBoxContext并绕过新根；让原机完成迁移后重捕获，不自造解析或把新根当旧值。
        if (SemanticFields.get(source, "mBoxContext") != null) return "中子传感器旧mBoxContext配置须经原机正常加载后重新捕获";
        SemanticValue threshold = SemanticFields.get(source, "mThreshold"), inverted = SemanticFields.get(source, "mInverted");
        if (threshold != null && (threshold.type != SemanticValue.Type.INT || threshold.bits() < MIN_THRESHOLD || threshold.bits() > MAX_THRESHOLD))
            return "中子传感器原mThreshold须为GUI整数INT0..1200000000";
        if (inverted != null && (inverted.type != SemanticValue.Type.BYTE || inverted.bits() < 0 || inverted.bits() > 1))
            return "中子传感器原mInverted须为BYTE0/1";
        // 缺新根沿原load的0/false；本类不保存读数/isOn，已有共同运行根留其原owner。
        return "";
    }
    public static SemanticValue value(int threshold, boolean inverted) {
        return SemanticValue.properties(SemanticValue.property("threshold", SemanticValue.intValue(threshold)),
            SemanticValue.property("inverted", SemanticValue.bool(inverted)));
    }
    public static int threshold(SemanticValue value) { return (int) SemanticFields.get(value, "threshold").bits(); }
}
