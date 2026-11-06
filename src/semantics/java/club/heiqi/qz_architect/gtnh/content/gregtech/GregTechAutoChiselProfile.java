package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 自动凿刻机只拥有 special 幽灵模板；真实库存、父配置与资源沿既有 owner。 */
public final class GregTechAutoChiselProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:auto_chisel";
    public static final GregTechAutoChiselProfile INSTANCE = new GregTechAutoChiselProfile();
    public static final int SPECIAL_SLOT = 3, INVENTORY_SLOTS = 8;
    private GregTechAutoChiselProfile() {}
    public static int tier(String machine) {
        for (int tier = 1; tier <= 3; tier++) if (machine(tier).equals(machine)) return tier;
        return -1;
    }
    public static String machine(int tier) { return tier >= 1 && tier <= 3 ? "chisel.tier.0" + tier : null; }
    public static int nativeId(int tier) { return tier >= 1 && tier <= 3 ? 31065 + tier : -1; }
    public static boolean realSlot(int slot) { return slot == 1 || slot == 5 || slot == 6; }
    public static SemanticValue values(SemanticValue template) {
        return SemanticValue.properties(SemanticValue.property("template", template));
    }
    // 任意 typed tag 使用共同保守报价；模板数量沿已核 MUI2 phantomScroll 的 1..4096 域。
    @Override public long maximumInterpretationBytes() { return -1; }
    @Override public Set<String> sourceFields() { return Collections.emptySet(); }
    @Override public String validate(SemanticValue value) {
        if (value == null || value.type != SemanticValue.Type.PROPERTIES || value.propertyValues().size() != 1
            || !value.propertyValues().containsKey("template")) return "AutoChisel 配置须包含唯一 template";
        return templateProblem(SemanticFields.get(value, "template"));
    }
    public static String templateProblem(SemanticValue template) {
        String problem = GregTechChiselBusProfile.itemProblem(template);
        if (!problem.isEmpty()) return "AutoChisel 模板：" + problem;
        SemanticValue properties = SemanticFields.get(template, "properties");
        return SemanticFields.get(properties, "IntSlot") == null ? "" : "AutoChisel 模板属性重复声明 IntSlot";
    }
    public static String inventoryProblem(SemanticValue inventory) {
        if (inventory == null) return "";
        SemanticValue items = SemanticFields.get(inventory, "items");
        if (inventory.type != SemanticValue.Type.PROPERTIES || SemanticFields.integer(inventory, "slots", -1) != INVENTORY_SLOTS
            || items == null || items.type != SemanticValue.Type.LIST) return "AutoChisel 真实库存须保持八槽 backing 投影";
        Set<Integer> seen = new HashSet<>();
        for (SemanticValue item : items.list()) {
            int slot = SemanticFields.integer(item, "slot", -1);
            if (!realSlot(slot) || !seen.add(slot)) return "AutoChisel 真实物品仅在充电槽1、输入5、输出6；special3 归零材料配置";
        }
        return "";
    }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) {
        // special 是 GUI 索引；完整物品 tag 随模板原样保留。
        return validate(value).isEmpty() ? value : null;
    }
}
