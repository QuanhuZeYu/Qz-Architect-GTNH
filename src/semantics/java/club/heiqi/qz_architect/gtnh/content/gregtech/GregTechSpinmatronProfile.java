package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** GUI三档模式、T2流体选择与正常工具动画配置。 */
public final class GregTechSpinmatronProfile implements GregTechInvariantProfile {
    public static final String ID = "gregtech:spinmatron";
    public static final GregTechSpinmatronProfile INSTANCE = new GregTechSpinmatronProfile();
    private static final Set<String> FIELDS = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("multiMode", "tier2FluidOn", "turbineAnimationsStatic")));
    private GregTechSpinmatronProfile() {}
    @Override public Set<String> sourceFields() { return FIELDS; }
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public String validate(SemanticValue value) {
        if (value == null || value.type != SemanticValue.Type.PROPERTIES || !value.propertyValues().keySet().equals(FIELDS)) return "Spinmatron配置需要完整三项GUI配置";
        SemanticValue mode = SemanticFields.get(value, "multiMode"), fluid = SemanticFields.get(value, "tier2FluidOn"), animation = SemanticFields.get(value, "turbineAnimationsStatic");
        if (mode == null || mode.type != SemanticValue.Type.DOUBLE) return "Spinmatron multiMode需要DOUBLE";
        double number = Double.longBitsToDouble(mode.bits());
        if (number != 0D && number != 1D && number != 2D) return "Spinmatron模式只支持GUI三档0/1/2";
        return fluid != null && fluid.type == SemanticValue.Type.BOOLEAN && animation != null && animation.type == SemanticValue.Type.BOOLEAN ? "" : "Spinmatron两个开关需要BOOLEAN";
    }
    public static SemanticValue values(double mode, boolean fluid, boolean animation) {
        return SemanticValue.properties(SemanticValue.property("multiMode", SemanticValue.doubleBits(Double.doubleToRawLongBits(mode))),
            SemanticValue.property("tier2FluidOn", SemanticValue.bool(fluid)), SemanticValue.property("turbineAnimationsStatic", SemanticValue.bool(animation)));
    }
}
