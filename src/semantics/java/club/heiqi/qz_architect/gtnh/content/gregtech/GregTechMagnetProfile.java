package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Collections;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 磁体舱标记只固定所属单件实物槽；磁体及完整物品标签归 Host 库存，背景归父观察。 */
public final class GregTechMagnetProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:magnet_hatch", CANONICAL = "hatch.mag_hatch";
    public static final int NATIVE_ID = 359, TIER = 5, SLOTS = 1;
    public static final GregTechMagnetProfile INSTANCE = new GregTechMagnetProfile();
    private static final SemanticValue VALUE = SemanticValue.properties();
    private GregTechMagnetProfile() {}
    public static SemanticValue values() { return VALUE; }
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return Collections.emptySet(); }
    // 磁体是配置附件；关闭普通初装库存时仍沿 Host 材料需求、付款和回执保存完整实物。
    @Override public boolean configurationInventory() { return true; }
    @Override public String validate(SemanticValue value) { return VALUE.equals(value) ? "" : "磁体舱所属标记须为空配置"; }
    @Override public String validate(SemanticValue value, SemanticValue state) {
        String invalid = validate(value); if (!invalid.isEmpty()) return invalid;
        if (!CANONICAL.equals(SemanticFields.text(state, "machine"))) return "磁体舱标记不属于已核成品";
        invalid = inventoryProblem(SemanticFields.get(state, "inventory"));
        return invalid.isEmpty() ? resourcesProblem(state) : invalid;
    }
    public static String inventoryProblem(SemanticValue inventory) {
        if (inventory == null) return "";
        SemanticValue items = SemanticFields.get(inventory, "items");
        if (inventory.type != SemanticValue.Type.PROPERTIES || SemanticFields.integer(inventory, "slots", -1) != SLOTS
            || items == null || items.type != SemanticValue.Type.LIST) return "磁体舱库存须声明真实单槽布局";
        if (items.list().size() > 1) return "磁体舱真实槽不可重复";
        for (SemanticValue entry : items.list())
            if (SemanticFields.integer(entry, "slot", -1) != 0 || SemanticFields.integer(SemanticFields.get(entry, "item"), "count", -1) != 1)
                return "磁体舱只有槽0且仅接受单件实物";
        return "";
    }
    public static String resourcesProblem(SemanticValue state) {
        SemanticValue resources = SemanticFields.get(state, "resources"); if (resources == null) return "";
        if (resources.type != SemanticValue.Type.PROPERTIES) return "磁体舱资源须为compound";
        for (String key : new String[] {"stored_energy", "stored_steam"}) {
            SemanticValue amount = SemanticFields.get(resources, key);
            if (amount != null && (amount.type != SemanticValue.Type.LONG || amount.bits() != 0)) return "磁体舱没有能源或蒸汽存储：" + key;
        }
        SemanticValue fluids = SemanticFields.get(resources, "fluids");
        return fluids != null && (fluids.type != SemanticValue.Type.PROPERTIES || !fluids.propertyValues().isEmpty()) ? "磁体舱没有本地流体槽" : "";
    }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return validate(value).isEmpty() ? value : null; }
}
