package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Collections;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 大型强子对撞机的原生两种工作策略；模式不拥有在途粒子或缓冲。 */
public final class GregTechColliderModeProfile implements GregTechInvariantProfile {
    public static final String ID = "gregtech:collider_mode";
    public static final String MODE_ZERO = "GT5U.MULTI_LHC.mode.0", MODE_ONE = "GT5U.MULTI_LHC.mode.1";
    public static final GregTechColliderModeProfile INSTANCE = new GregTechColliderModeProfile();
    private GregTechColliderModeProfile() {}
    @Override public Set<String> sourceFields() { return Collections.singleton("machineMode"); }
    // 纯语义只读并复用原值，固定临时由父工作区覆盖；宿主保存费用由恢复工作区另计。
    @Override public long maximumInterpretationBytes() { return 0; }
    public static SemanticValue values(String mode) { return SemanticValue.properties(SemanticValue.property("mode", SemanticValue.text(mode))); }
    @Override public String validate(SemanticValue value) {
        if (value == null || value.type != SemanticValue.Type.PROPERTIES || !value.propertyValues().keySet().equals(Collections.singleton("mode"))) return "大型强子对撞机模式需要唯一 mode";
        String mode = SemanticFields.text(value, "mode");
        return MODE_ZERO.equals(mode) || MODE_ONE.equals(mode) ? "" : "大型强子对撞机模式须为已声明的原生模式0或模式1";
    }
}
