package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Collections;
import java.util.Set;
import club.heiqi.qz_architect.core.content.ContentRegistry;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 改装台没有独立玩家配置；资格固定单件装甲布局，部件与电量随完整物品单计。 */
public final class GregTechModificationTableProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:modification_table";
    public static final String MACHINE = "modificationtable";
    public static final int NATIVE_ID = 12071, SLOTS = 1;
    public static final GregTechModificationTableProfile INSTANCE = new GregTechModificationTableProfile();
    private GregTechModificationTableProfile() {}
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return Collections.singleton("armor"); }
    @Override public String validate(SemanticValue values) {
        return values != null && values.type == SemanticValue.Type.PROPERTIES && values.propertyValues().isEmpty()
            ? "" : "改装台资格须为空compound，装甲归普通库存";
    }
    /** 原生没有可调正面；只由本用途默认资格移除无意义维度，来源properties保持原文。 */
    public static SemanticValue normalizeFacing(SemanticValue state, ContentRegistry<GregTechMetaProfiles.Profile> snapshot) {
        if (snapshot == null || snapshot.find(ID) != INSTANCE || !MACHINE.equals(SemanticFields.text(state, "machine"))
            || !INSTANCE.validate(GregTechMetaProfiles.values(state, ID)).isEmpty()) return state;
        return SemanticFields.without(state, "facing");
    }
    public static String inventoryProblem(SemanticValue inventory) {
        String invalid = GregTechInventoryLayout.problem(inventory, SLOTS, slot -> slot == 0,
            "改装台库存须为单件装甲的一槽布局", "改装台只接受唯一的装甲槽零");
        if (!invalid.isEmpty() || inventory == null) return invalid;
        for (SemanticValue entry : SemanticFields.get(inventory, "items").list())
            if (SemanticFields.integer(SemanticFields.get(entry, "item"), "count", -1) != 1) return "改装台装甲槽须为单件实物";
        return "";
    }
    @Override public String validate(SemanticValue values, SemanticValue state) {
        String invalid = validate(values); if (!invalid.isEmpty()) return invalid;
        if (!MACHINE.equals(SemanticFields.text(state, "machine"))) return "改装台资格只属于固定成品";
        invalid = inventoryProblem(SemanticFields.get(state, "inventory")); if (!invalid.isEmpty()) return invalid;
        SemanticValue resources = SemanticFields.get(state, "resources");
        if (resources == null) return "";
        if (resources.type != SemanticValue.Type.PROPERTIES) return "改装台资源须为compound";
        for (String key : resources.propertyValues().keySet()) {
            SemanticValue value = SemanticFields.get(resources, key);
            if (("stored_energy".equals(key) || "stored_steam".equals(key)) && value.type == SemanticValue.Type.LONG && value.bits() == 0) continue;
            if ("fluids".equals(key) && value.type == SemanticValue.Type.PROPERTIES && value.propertyValues().isEmpty()) continue;
            return "改装台没有独立能源或流体，装甲内部资源随物品持有";
        }
        return "";
    }
    @Override public SemanticValue transform(SemanticValue values, SpatialTransform transform) { return validate(values).isEmpty() ? values : null; }
}
