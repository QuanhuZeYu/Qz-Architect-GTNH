package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Collections;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 812控制器后背端口的玩家输入/输出选择；结构电池与EU余额不属于配置。 */
public final class GregTechPowerSubstationProfile implements GregTechInvariantProfile {
    public static final String ID = "gregtech:power_substation";
    public static final GregTechPowerSubstationProfile INSTANCE = new GregTechPowerSubstationProfile();
    private GregTechPowerSubstationProfile() {}
    @Override public Set<String> sourceFields() { return Collections.singleton("mIsOutputtingPower"); }
    @Override public long maximumInterpretationBytes() { return 128; }
    @Override public String validate(SemanticValue value) {
        SemanticValue flag = SemanticFields.get(value, "outputting");
        return value != null && value.type == SemanticValue.Type.PROPERTIES && value.propertyValues().keySet().equals(Collections.singleton("outputting"))
            && flag != null && flag.type == SemanticValue.Type.BOOLEAN ? "" : "储能站配置须仅含outputting BOOL";
    }
    public static SemanticValue values(boolean outputting) { return SemanticValue.properties(SemanticValue.property("outputting", SemanticValue.bool(outputting))); }
    public static boolean outputting(SemanticValue value) { return SemanticFields.get(value, "outputting").bits() != 0; }
}
