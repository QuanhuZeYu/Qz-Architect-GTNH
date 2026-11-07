package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Collections;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 透镜仓的固定本地布局；输入总线开关由既有INPUT_BUS持有，指示输出仅属运行状态。 */
public final class GregTechLensProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:lens_hatch";
    public static final GregTechLensProfile INSTANCE = new GregTechLensProfile();
    private GregTechLensProfile() {}
    public static String machine(int id) { return id == 9410 ? "hatch.lenshousing" : id == 9411 ? "hatch.lensindicator" : null; }
    public static int nativeId(String machine) { return "hatch.lenshousing".equals(machine) ? 9410 : "hatch.lensindicator".equals(machine) ? 9411 : -1; }
    public static int tier(int id) { return machine(id) == null ? -1 : 8; }
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return Collections.emptySet(); }
    @Override public String validate(SemanticValue values) {
        return values != null && values.type == SemanticValue.Type.PROPERTIES && values.propertyValues().isEmpty() ? "" : "透镜仓marker须为空配置";
    }
    @Override public String validate(SemanticValue values, SemanticValue state) {
        String invalid = validate(values); if (!invalid.isEmpty()) return invalid;
        int id = nativeId(SemanticFields.text(state, "machine")); if (id < 0) return "透镜仓marker只属于固定透镜成品";
        SemanticValue inventory = SemanticFields.get(state, "inventory"); if (inventory == null) return "";
        int slots = SemanticFields.integer(inventory, "slots", -1);
        if (id == 9411 ? slots != 0 : slots < 1) return "透镜仓目标库存布局不符";
        SemanticValue items = SemanticFields.get(inventory, "items");
        if (items == null || items.type != SemanticValue.Type.LIST) return "透镜仓库存缺少items";
        for (SemanticValue item : items.list()) if (id == 9411 || SemanticFields.integer(item, "slot", -1) != 0) return "透镜仓只有透镜槽0属于真实材料";
        return "";
    }
    @Override public SemanticValue transform(SemanticValue values, SpatialTransform transform) { return validate(values).isEmpty() ? values : null; }
}
