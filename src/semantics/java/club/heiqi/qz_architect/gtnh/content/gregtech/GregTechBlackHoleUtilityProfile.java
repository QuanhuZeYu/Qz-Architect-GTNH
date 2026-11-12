package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 黑洞工具舱只表达玩家选择的静态/脉冲模式；输出与激活属于来源观察。 */
public final class GregTechBlackHoleUtilityProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:black_hole_utility";
    public static final GregTechBlackHoleUtilityProfile INSTANCE = new GregTechBlackHoleUtilityProfile();
    public static final String STATIC = "static", PULSE = "pulse";
    public static final String MACHINE = "hatch.blackholeutility";
    public static final int NATIVE_ID = 3012, TIER = 11, METADATA = 3;
    private static final Set<String> FIELDS = Collections.singleton("mode");
    private static final Set<String> SOURCE = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("mode", "isOn", "mActive")));
    private GregTechBlackHoleUtilityProfile() {}

    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return SOURCE; }
    @Override public String validate(SemanticValue value) {
        if (value == null || value.type != SemanticValue.Type.PROPERTIES || !value.propertyValues().keySet().equals(FIELDS))
            return "黑洞工具舱配置只含mode";
        String mode = SemanticFields.text(value, "mode");
        return STATIC.equals(mode) || PULSE.equals(mode) ? "" : "黑洞工具舱模式须为命名static/pulse";
    }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) {
        return validate(value).isEmpty() ? value : null;
    }
    public static SemanticValue value(String mode) {
        return SemanticValue.properties(SemanticValue.property("mode", SemanticValue.text(mode)));
    }
}
