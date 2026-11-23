package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Collections;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 超越等离子混合机的玩家倍率；无线账户与运行中的费用计算不属于该配置。 */
public final class GregTechPlasmaMixerProfile implements GregTechInvariantProfile {
    public static final String ID = "gregtech:plasma_mixer";
    public static final GregTechPlasmaMixerProfile INSTANCE = new GregTechPlasmaMixerProfile();
    private GregTechPlasmaMixerProfile() {}
    @Override public long maximumInterpretationBytes() { return 128; }
    @Override public Set<String> sourceFields() { return Collections.singleton("eMultiplier"); }
    @Override public String validate(SemanticValue value) {
        if (value == null || value.type != SemanticValue.Type.PROPERTIES
            || !value.propertyValues().keySet().equals(Collections.singleton("multiplier"))) return "超越混合机配置须仅含multiplier";
        SemanticValue multiplier = SemanticFields.get(value, "multiplier");
        return multiplier != null && multiplier.type == SemanticValue.Type.INT && multiplier.bits() >= 1 && multiplier.bits() <= Integer.MAX_VALUE
            ? "" : "超越混合机multiplier须为INT 1..2147483647；历史非法值保留来源并报告能力缺口";
    }
    public static SemanticValue values(int multiplier) {
        return SemanticValue.properties(SemanticValue.property("multiplier", SemanticValue.intValue(multiplier)));
    }
    public static int multiplier(SemanticValue value) { return (int) SemanticFields.get(value, "multiplier").bits(); }
}
