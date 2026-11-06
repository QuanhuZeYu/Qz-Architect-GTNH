package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 二十个GT++本机总线的固有布局；玩家输入开关和输出锁由已有父profile唯一解释。 */
public final class GregTechGtppBusProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:gtpp_bus";
    public static final GregTechGtppBusProfile INSTANCE = new GregTechGtppBusProfile();
    private static final Set<String> KEYS = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("kind", "tier")));
    private GregTechGtppBusProfile() {}
    public static boolean input(int id) { return id >= 30022 && id <= 30030 || id == 31046; }
    public static int tier(int id) { return id >= 30022 && id <= 30030 ? id - 30021 : id >= 30032 && id <= 30040 ? id - 30031 : id == 31046 || id == 31047 ? 0 : -1; }
    public static String kind(int id) { return id >= 30022 && id <= 30030 ? "super_input" : id >= 30032 && id <= 30040 ? "super_output" : id == 31046 ? "steam_input" : id == 31047 ? "steam_output" : null; }
    public static String machine(int id) {
        int tier = tier(id); if (tier < 0) return null;
        return id == 31046 ? "hatch.input_bus.tier.steam" : id == 31047 ? "hatch.output_bus.tier.steam" : "hatch.superbus." + (input(id) ? "input" : "output") + ".tier.0" + tier;
    }
    public static int nativeId(String name) { for (int id = 30022; id <= 30040; id++) if (name != null && name.equals(machine(id))) return id; return machine(31046).equals(name) ? 31046 : machine(31047).equals(name) ? 31047 : -1; }
    public static int ordinarySlots(int id) { int tier = tier(id); return tier < 0 ? -1 : id == 31046 || id == 31047 ? 4 : (tier + 1) * 16; }
    public static int inventorySlots(int id) { int slots = ordinarySlots(id); return slots < 0 ? -1 : slots + (input(id) ? 1 : 0); }
    public static int circuitSlot(int id) { return input(id) ? ordinarySlots(id) : -1; }
    public static SemanticValue values(int id) { return SemanticValue.properties(SemanticValue.property("kind", SemanticValue.text(kind(id))), SemanticValue.property("tier", SemanticValue.intValue(tier(id)))); }
    @Override public long maximumInterpretationBytes() { return 0; }
    // Hatch父罐没有正常填/排入口；此继承根仅保raw，不充当流体目标或配置门槛。
    @Override public Set<String> sourceFields() { return Collections.singleton("mFluid"); }
    @Override public String sourceProblem(SemanticValue source) { return ""; }
    @Override public String validate(SemanticValue value) {
        if (value == null || value.type != SemanticValue.Type.PROPERTIES || !value.propertyValues().keySet().equals(KEYS)) return "GT++总线需要完整kind/tier固有规格";
        String kind = SemanticFields.text(value, "kind"); SemanticValue tier = SemanticFields.get(value, "tier");
        if (tier == null || tier.type != SemanticValue.Type.INT) return "GT++总线tier须为INT";
        return ("super_input".equals(kind) || "super_output".equals(kind)) && tier.bits() >= 1 && tier.bits() <= 9 || ("steam_input".equals(kind) || "steam_output".equals(kind)) && tier.bits() == 0 ? "" : "GT++总线规格超出二十个精确成品";
    }
    @Override public String validate(SemanticValue value, SemanticValue state) {
        String invalid = validate(value); if (!invalid.isEmpty()) return invalid;
        int id = nativeId(SemanticFields.text(state, "machine")); if (id < 0 || !values(id).equals(value)) return "GT++总线规格与machine身份不符";
        SemanticValue inventory = SemanticFields.get(state, "inventory"); if (inventory == null) return "";
        if (SemanticFields.integer(inventory, "slots", -1) != inventorySlots(id)) return "GT++总线库存须保持固定原生槽号";
        SemanticValue items = SemanticFields.get(inventory, "items"); if (items == null || items.type != SemanticValue.Type.LIST) return "GT++总线普通库存缺少items";
        for (SemanticValue entry : items.list()) { int slot = SemanticFields.integer(entry, "slot", -1); if (slot < 0 || slot >= ordinarySlots(id)) return "GT++总线普通库存不能占用phantom电路位"; }
        return "";
    }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return validate(value).isEmpty() ? value : null; }
}
