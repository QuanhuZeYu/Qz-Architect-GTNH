package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Collections;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 衰变仓的正常处理/导出策略；模式不拥有分数余额、模板或 FIFO。 */
public final class GregTechDecayModeProfile implements GregTechInvariantProfile {
    public static final String ID = "gregtech:decay_mode";
    public static final String NORMAL = "decay-warehouse.mode.0", EXPORTING = "decay-warehouse.mode.1";
    public static final GregTechDecayModeProfile INSTANCE = new GregTechDecayModeProfile();
    private GregTechDecayModeProfile() {}
    @Override public Set<String> sourceFields() { return Collections.singleton("machineMode"); }
    // 纯语义只读并复用原值，固定临时由父工作区覆盖；宿主保存费用由恢复工作区另计。
    @Override public long maximumInterpretationBytes() { return 0; }
    public static SemanticValue values(String mode) { return SemanticValue.properties(SemanticValue.property("mode", SemanticValue.text(mode))); }
    @Override public String validate(SemanticValue value) {
        if (value == null || value.type != SemanticValue.Type.PROPERTIES || !value.propertyValues().keySet().equals(Collections.singleton("mode"))) return "衰变仓模式需要唯一 mode";
        String mode = SemanticFields.text(value, "mode");
        return NORMAL.equals(mode) || EXPORTING.equals(mode) ? "" : "衰变仓模式须为已声明的正常处理或导出策略";
    }
}
