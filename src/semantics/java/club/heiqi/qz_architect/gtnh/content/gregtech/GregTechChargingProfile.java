package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Collections;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 充电器只声明固定成品与真实4槽资格；充放电模式和计数由tick派生，EU归共同Store。 */
public final class GregTechChargingProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:charging";
    // 原生canonical保留.16命名；5.09.54.265的根类与MR17注册均传4，真实库存就是4槽。
    public static final int INVENTORY_SLOTS = 4;
    public static final GregTechChargingProfile INSTANCE = new GregTechChargingProfile();
    private GregTechChargingProfile() {}

    public static int tier(int id) {
        if (id >= 690 && id <= 699) return id - 690;
        if (id >= 11280 && id <= 11283) return id - 11270;
        if (id >= 12040 && id <= 12049) return id - 12040;
        return -1;
    }
    public static boolean turbo(int id) { return id >= 12040 && id <= 12049; }
    public static String machine(int id) {
        int tier = tier(id);
        return tier < 0 ? null : (turbo(id) ? "batteryturbocharger.16.tier." : "batterycharger.16.tier.") + (tier < 10 ? "0" : "") + tier;
    }
    public static int nativeId(String machine) {
        for (int tier = 0; tier <= 13; tier++) {
            int id = tier < 10 ? 690 + tier : 11270 + tier;
            if (machine(id).equals(machine)) return id;
            if (tier < 10 && machine(12040 + tier).equals(machine)) return 12040 + tier;
        }
        return -1;
    }
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return Collections.emptySet(); }
    @Override public String validate(SemanticValue values) {
        return values != null && values.type == SemanticValue.Type.PROPERTIES && values.propertyValues().isEmpty()
            ? "" : "充电器资格marker须为空compound";
    }
    @Override public String validate(SemanticValue values, SemanticValue state) {
        String invalid = validate(values); if (!invalid.isEmpty()) return invalid;
        if (nativeId(SemanticFields.text(state, "machine")) < 0) return "充电器marker只属于固定24个成品";
        SemanticValue inventory = SemanticFields.get(state, "inventory");
        if (inventory != null) {
            SemanticValue slots = SemanticFields.get(inventory, "slots"), items = SemanticFields.get(inventory, "items");
            if (inventory.type != SemanticValue.Type.PROPERTIES || !integer(slots) || slots.bits() != INVENTORY_SLOTS
                || items == null || items.type != SemanticValue.Type.LIST) return "充电器须声明真实4槽库存";
            // 使用完整INT/LONG值判定槽界，避免收窄后把越界值误认成合法槽位。
            for (SemanticValue entry : items.list()) {
                SemanticValue slot = SemanticFields.get(entry, "slot");
                if (entry.type != SemanticValue.Type.PROPERTIES || !integer(slot) || slot.bits() < 0 || slot.bits() >= INVENTORY_SLOTS)
                    return "充电器真实物品槽位须在0..3";
            }
        }
        SemanticValue resources = SemanticFields.get(state, "resources");
        if (resources == null) return "";
        if (resources.type != SemanticValue.Type.PROPERTIES) return "充电器资源须为compound";
        SemanticValue steam = SemanticFields.get(resources, "stored_steam"), fluids = SemanticFields.get(resources, "fluids");
        if (steam != null && (steam.type != SemanticValue.Type.LONG || steam.bits() != 0)) return "充电器不承担蒸汽资源";
        return fluids == null || fluids.type == SemanticValue.Type.PROPERTIES && fluids.propertyValues().isEmpty()
            ? "" : "充电器不承担流体身份";
    }
    private static boolean integer(SemanticValue value) {
        return value != null && (value.type == SemanticValue.Type.INT || value.type == SemanticValue.Type.LONG);
    }
    @Override public SemanticValue transform(SemanticValue values, SpatialTransform transform) { return validate(values).isEmpty() ? values : null; }
}
