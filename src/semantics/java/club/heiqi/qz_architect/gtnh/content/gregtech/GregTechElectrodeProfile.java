package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Collections;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 电极舱标记固定唯一真实槽；电极及完整损耗标签由Host库存付款和回执持有。 */
public final class GregTechElectrodeProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:electrode_hatch", CANONICAL = "electrodehatch";
    public static final int NATIVE_ID = 14203, TIER = 5, SLOTS = 1;
    public static final GregTechElectrodeProfile INSTANCE = new GregTechElectrodeProfile();
    private static final SemanticValue VALUE = SemanticValue.properties();
    private GregTechElectrodeProfile() {}
    public static SemanticValue values() { return VALUE; }
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return Collections.emptySet(); }
    // 电极是正常配置实物；关闭普通初装库存时仍复用Host的库存供给与完整NBT回证。
    @Override public boolean configurationInventory() { return true; }
    @Override public String validate(SemanticValue value) { return VALUE.equals(value) ? "" : "电极舱所属标记须为空配置"; }
    @Override public String validate(SemanticValue value, SemanticValue state) {
        String invalid = validate(value); if (!invalid.isEmpty()) return invalid;
        if (!CANONICAL.equals(SemanticFields.text(state, "machine"))) return "电极舱标记不属于已核成品";
        invalid = inventoryProblem(SemanticFields.get(state, "inventory"));
        return invalid.isEmpty() ? resourcesProblem(state) : invalid;
    }
    public static String inventoryProblem(SemanticValue inventory) {
        if (inventory == null) return "";
        SemanticValue items = SemanticFields.get(inventory, "items");
        if (inventory.type != SemanticValue.Type.PROPERTIES || SemanticFields.integer(inventory, "slots", -1) != SLOTS
            || items == null || items.type != SemanticValue.Type.LIST) return "电极舱库存须声明唯一逻辑槽";
        if (items.list().size() > 1) return "电极舱真实槽不可重复";
        for (SemanticValue entry : items.list())
            if (SemanticFields.integer(entry, "slot", -1) != 0 || SemanticFields.integer(SemanticFields.get(entry, "item"), "count", -1) != 1)
                return "电极舱只有真实槽0且电极保持原物品单件上限";
        return "";
    }
    public static String resourcesProblem(SemanticValue state) {
        SemanticValue resources = SemanticFields.get(state, "resources"); if (resources == null) return "";
        if (resources.type != SemanticValue.Type.PROPERTIES) return "电极舱资源须为compound";
        for (String key : new String[] {"stored_energy", "stored_steam"}) {
            SemanticValue amount = SemanticFields.get(resources, key);
            if (amount != null && (amount.type != SemanticValue.Type.LONG || amount.bits() != 0)) return "电极舱没有能源或蒸汽存储：" + key;
        }
        SemanticValue fluids = SemanticFields.get(resources, "fluids");
        return fluids != null && (fluids.type != SemanticValue.Type.PROPERTIES || !fluids.propertyValues().isEmpty()) ? "电极舱没有本地流体槽" : "";
    }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return validate(value).isEmpty() ? value : null; }
}
