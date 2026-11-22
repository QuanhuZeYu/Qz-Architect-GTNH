package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Collections;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 涡轮松紧是控制器配置；转子及其完整磨损NBT沿既有Inventory资源保存。 */
public final class GregTechTurbineFittingProfile implements GregTechInvariantProfile {
    public static final String ID = "gregtech:turbine_fitting";
    public static final GregTechTurbineFittingProfile INSTANCE = new GregTechTurbineFittingProfile();
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return Collections.singleton("turbineFitting"); }
    @Override public String validate(SemanticValue value) {
        if (value == null || value.type != SemanticValue.Type.PROPERTIES
            || !value.propertyValues().keySet().equals(Collections.singleton("loose"))) return "GT涡轮松紧配置需要单一loose开关";
        SemanticValue loose = SemanticFields.get(value, "loose");
        return loose != null && loose.type == SemanticValue.Type.BOOLEAN ? "" : "GT涡轮松紧loose需要BOOLEAN";
    }
    public static SemanticValue values(boolean loose) {
        return SemanticValue.properties(SemanticValue.property("loose", SemanticValue.bool(loose)));
    }
}
