package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 毒性残留传感器只表达GUI阈值、反转及命名模式；isOn仅归属raw，不解析运行读数或输出。 */
public final class GregTechToxicSensorProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:toxic_residue_sensor";
    public static final GregTechToxicSensorProfile INSTANCE = new GregTechToxicSensorProfile();
    public static final String FLAT = "flat", PERCENTAGE = "percentage";
    public static final int MAX_THRESHOLD = Integer.MAX_VALUE;
    private static final Set<String> FIELDS = fields("threshold", "inverted", "threshold_type");
    private static final Set<String> SOURCE = fields("mThreshold", "mInverted", "thresholdType", "isOn");
    private GregTechToxicSensorProfile() {}

    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return SOURCE; }
    @Override public String validate(SemanticValue value) {
        if (value == null || value.type != SemanticValue.Type.PROPERTIES || !value.propertyValues().keySet().equals(FIELDS))
            return "毒性残留传感器配置只含threshold/inverted/threshold_type";
        SemanticValue threshold = SemanticFields.get(value, "threshold"), inverted = SemanticFields.get(value, "inverted");
        if (threshold.type != SemanticValue.Type.INT || threshold.bits() < 0 || threshold.bits() > MAX_THRESHOLD) return "毒性残留传感器阈值须为非负INT";
        if (inverted.type != SemanticValue.Type.BOOLEAN) return "毒性残留传感器反转须为BOOLEAN";
        String type = SemanticFields.text(value, "threshold_type");
        return FLAT.equals(type) || PERCENTAGE.equals(type) ? "" : "毒性残留传感器模式须为命名flat/percentage";
    }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) {
        return validate(value).isEmpty() ? value : null;
    }
    @Override public String sourceProblem(SemanticValue source) {
        if (source == null) return "";
        if (source.type != SemanticValue.Type.PROPERTIES) return "毒性残留传感器来源不是compound";
        SemanticValue threshold = SemanticFields.get(source, "mThreshold"), inverted = SemanticFields.get(source, "mInverted");
        SemanticValue type = SemanticFields.get(source, "thresholdType");
        if (threshold != null && (threshold.type != SemanticValue.Type.INT || threshold.bits() < 0 || threshold.bits() > MAX_THRESHOLD)) return "原mThreshold须为非负INT";
        if (inverted != null && (inverted.type != SemanticValue.Type.BYTE || inverted.bits() < 0 || inverted.bits() > 1)) return "原mInverted须为BYTE0/1";
        if (type != null && (type.type != SemanticValue.Type.INT || type.bits() < 0 || type.bits() > 1)) return "原thresholdType须为已核INT枚举0/1";
        // 原GUI在建界面时固定数字上限；FLAT打开后切PERCENTAGE仍可输入至INT_MAX。
        // setThresholdType仅夹切换瞬间的旧阈值，随后setThreshold无夹值；两模式均保完整非负INT域。
        // 三配置根缺省沿原load为0/false/FLAT；isOn完全不读值，原生继续维护输出。
        return "";
    }
    public static SemanticValue value(int threshold, boolean inverted, String type) {
        return SemanticValue.properties(SemanticValue.property("threshold", SemanticValue.intValue(threshold)),
            SemanticValue.property("inverted", SemanticValue.bool(inverted)), SemanticValue.property("threshold_type", SemanticValue.text(type)));
    }
    public static int threshold(SemanticValue value) { return (int) SemanticFields.get(value, "threshold").bits(); }
    private static Set<String> fields(String... names) { return Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(names))); }
}
