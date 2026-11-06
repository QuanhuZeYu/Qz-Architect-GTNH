package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Collections;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 盔甲柜的完整工具循环配置；四个真实物品槽仍由普通库存角色单计。 */
public final class GregTechLockerProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:locker";
    public static final GregTechLockerProfile INSTANCE = new GregTechLockerProfile();
    public static final int SLOTS = 4;
    private GregTechLockerProfile() {}
    public static String canonical(int id) { return id >= 150 && id <= 159 ? "locker.tier.0" + (id - 150) : null; }
    public static SemanticValue values(byte style) { return SemanticValue.properties(SemanticValue.property("style", SemanticValue.byteValue(style))); }
    public static String inventoryProblem(SemanticValue inventory) {
        if (inventory == null) return "";
        SemanticValue items = SemanticFields.get(inventory, "items");
        if (inventory.type != SemanticValue.Type.PROPERTIES || SemanticFields.integer(inventory, "slots", -1) != SLOTS || items == null || items.type != SemanticValue.Type.LIST) return "盔甲柜库存须声明四个真实槽";
        int seen = 0;
        for (SemanticValue entry : items.list()) {
            int slot = SemanticFields.integer(entry, "slot", -1);
            if (slot < 0 || slot >= SLOTS || (seen & (1 << slot)) != 0 || SemanticFields.integer(SemanticFields.get(entry, "item"), "count", -1) != 1) return "盔甲柜库存槽须唯一且每槽单件";
            seen |= 1 << slot;
        }
        return "";
    }
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return Collections.singleton("mType"); }
    @Override public String sourceProblem(SemanticValue source) {
        SemanticValue value = SemanticFields.get(source, "mType");
        return value == null || value.type == SemanticValue.Type.BYTE ? "" : "盔甲柜mType来源须为BYTE";
    }
    @Override public String validate(SemanticValue value) {
        SemanticValue style = SemanticFields.get(value, "style");
        return value != null && value.type == SemanticValue.Type.PROPERTIES && value.propertyValues().size() == 1 && style != null && style.type == SemanticValue.Type.BYTE ? "" : "盔甲柜style须保留完整signed BYTE";
    }
    @Override public String validate(SemanticValue value, SemanticValue state) {
        String invalid = validate(value); if (!invalid.isEmpty()) return invalid;
        String machine = SemanticFields.text(state, "machine"); boolean known = false;
        for (int id = 150; id <= 159; id++) if (canonical(id).equals(machine)) known = true;
        return known ? inventoryProblem(SemanticFields.get(state, "inventory")) : "盔甲柜配置不属于已核成品";
    }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return validate(value).isEmpty() ? value : null; }
}
