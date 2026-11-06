package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 玩家数值提示是持久配置；矩阵、选择、模式和结果只认领运行根。 */
public final class GregTechUncertaintyProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:uncertainty";
    public static final GregTechUncertaintyProfile INSTANCE = new GregTechUncertaintyProfile();
    private static final Set<String> SOURCE = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("mSel", "mMode", "mStatus", "mMat", "mShowValues")));
    private GregTechUncertaintyProfile() {}
    public static String canonical(int id) {
        return id == 15430 ? "hatch.certain.tier.05" : id == 15431 ? "hatch.certain.tier.07" : id == 15510 ? "debug.tt.certain" : null;
    }
    public static int id(String canonical) {
        for (int id : new int[] {15430, 15431, 15510}) if (canonical(id).equals(canonical)) return id;
        return -1;
    }
    public static int tier(int id) { return id == 15430 ? 5 : id == 15431 ? 7 : id == 15510 ? 11 : -1; }
    public static SemanticValue values(boolean show) { return SemanticValue.properties(SemanticValue.property("show_values", SemanticValue.bool(show))); }
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return SOURCE; }
    @Override public String sourceProblem(SemanticValue source) {
        SemanticValue show = SemanticFields.get(source, "mShowValues");
        if (show != null && (show.type != SemanticValue.Type.BYTE || show.bits() < 0 || show.bits() > 1)) return "Uncertainty数值提示来源须为0/1 BYTE";
        // mSel/mMode/mStatus/mMat属于谜题和controller运行过程，不解析其内容或据其数值设门禁。
        return "";
    }
    @Override public String validate(SemanticValue value) {
        SemanticValue show = SemanticFields.get(value, "show_values");
        return value != null && value.type == SemanticValue.Type.PROPERTIES && value.propertyValues().size() == 1
            && show != null && show.type == SemanticValue.Type.BOOLEAN ? "" : "Uncertainty配置须只有show_values BOOLEAN";
    }
    @Override public String validate(SemanticValue value, SemanticValue state) {
        String invalid = validate(value); if (!invalid.isEmpty()) return invalid;
        if (id(SemanticFields.text(state, "machine")) < 0) return "Uncertainty配置不属于已核三个成品";
        SemanticValue inventory = SemanticFields.get(state, "inventory"); if (inventory == null) return "";
        SemanticValue items = SemanticFields.get(inventory, "items");
        return inventory.type == SemanticValue.Type.PROPERTIES && SemanticFields.integer(inventory, "slots", -1) == 0
            && items != null && items.type == SemanticValue.Type.LIST && items.list().isEmpty() ? "" : "Uncertainty没有可初装的真实物品槽";
    }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return validate(value).isEmpty() ? value : null; }
}
