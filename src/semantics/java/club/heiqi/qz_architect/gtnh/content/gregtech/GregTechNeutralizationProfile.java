package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Collections;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 中和引擎真实流量上限；公开原生setter接受完整int域，来源不按GUI范围钳位。 */
public final class GregTechNeutralizationProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:neutralization";
    public static final GregTechNeutralizationProfile INSTANCE = new GregTechNeutralizationProfile();
    public static SemanticValue configuration(int maximum) { return SemanticValue.properties(SemanticValue.property("max_fluid_use", SemanticValue.intValue(maximum))); }
    @Override public String validate(SemanticValue value) {
        SemanticValue maximum = SemanticFields.get(value, "max_fluid_use");
        return value != null && value.type == SemanticValue.Type.PROPERTIES && value.propertyValues().size() == 1
            && maximum != null && maximum.type == SemanticValue.Type.INT && maximum.bits() >= Integer.MIN_VALUE && maximum.bits() <= Integer.MAX_VALUE
            ? "" : "中和引擎max_fluid_use必须为完整INT";
    }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return validate(value).isEmpty() ? value : null; }
    @Override public Set<String> sourceFields() { return Collections.singleton("maxFluidUse"); }
    @Override public long maximumInterpretationBytes() { return 0; }
}
