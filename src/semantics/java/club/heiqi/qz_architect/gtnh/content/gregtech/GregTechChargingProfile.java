package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Collections;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 电池充放设备只声明固定成品与真实库存资格；模式和计数由tick派生，EU归共同Store。 */
public final class GregTechChargingProfile implements GregTechInvariantProfile {
    public static final String ID = "gregtech:charging";
    // 既有Charger/Turbo的canonical保留.16命名；265根类与MR17注册均传4，保留此常量兼容旧消费。
    public static final int INVENTORY_SLOTS = 4;
    public static final GregTechChargingProfile INSTANCE = new GregTechChargingProfile();
    private GregTechChargingProfile() {}

    private static final int[] BUFFER_SLOTS = {1, 4, 9, 16};
    private static final int[] BUFFER_HIGH_IDS = {11270, 11260, 11250, 11240};

    private static int bufferGroup(int id) {
        if (id >= 160 && id <= 199) return (id - 160) / 10;
        for (int group = 0; group < BUFFER_HIGH_IDS.length; group++) {
            int offset = id - BUFFER_HIGH_IDS[group];
            // 原生MAX占尾号5；尾号4未注册，不属于这个固定成品集合。
            if ((offset >= 0 && offset <= 3) || offset == 5) return group;
        }
        return -1;
    }
    public static boolean buffer(int id) { return bufferGroup(id) >= 0; }
    public static boolean batteryHatch(int id) { return id >= 886 && id <= 889; }
    public static boolean inputBattery(int id) { return id == 886 || id == 887; }
    public static int tier(int id) {
        if (batteryHatch(id)) return id == 886 || id == 888 ? 2 : 4;
        if (id >= 690 && id <= 699) return id - 690;
        if (id >= 11280 && id <= 11283) return id - 11270;
        if (id >= 12040 && id <= 12049) return id - 12040;
        int group = bufferGroup(id);
        if (group < 0) return -1;
        if (id >= 160 && id <= 199) return (id - 160) % 10;
        int offset = id - BUFFER_HIGH_IDS[group];
        return offset == 5 ? 14 : 10 + offset;
    }
    public static int slots(int id) {
        if (batteryHatch(id)) return id == 886 ? 4 : id == 888 ? 9 : 16;
        int group = bufferGroup(id);
        return group >= 0 ? BUFFER_SLOTS[group] : tier(id) >= 0 ? INVENTORY_SLOTS : -1;
    }
    /** 原型按Hatch.getSlots构造；newMetaEntity的String构造器使用不同的现场布局。 */
    public static int prototypeSlots(int id) { return batteryHatch(id) ? (tier(id) + 1) * (tier(id) + 1) : slots(id); }
    public static boolean turbo(int id) { return id >= 12040 && id <= 12049; }
    public static String machine(int id) {
        int tier = tier(id);
        if (tier < 0) return null;
        if (batteryHatch(id)) return "hatch." + (inputBattery(id) ? "input" : "output") + "_battery.tier." + (tier == 2 ? "00" : "01");
        String prefix = buffer(id) ? "batterybuffer." + (slots(id) < 10 ? "0" : "") + slots(id) + ".tier."
            : turbo(id) ? "batteryturbocharger.16.tier." : "batterycharger.16.tier.";
        return prefix + (tier < 10 ? "0" : "") + tier;
    }
    public static int nativeId(String machine) {
        for (int id = 886; id <= 889; id++) if (machine(id).equals(machine)) return id;
        for (int tier = 0; tier <= 13; tier++) {
            int id = tier < 10 ? 690 + tier : 11270 + tier;
            if (machine(id).equals(machine)) return id;
            if (tier < 10 && machine(12040 + tier).equals(machine)) return 12040 + tier;
        }
        for (int group = 0; group < BUFFER_SLOTS.length; group++) {
            for (int tier = 0; tier <= 14; tier++) {
                int id = tier < 10 ? 160 + group * 10 + tier : BUFFER_HIGH_IDS[group] + (tier == 14 ? 5 : tier - 10);
                if (machine(id).equals(machine)) return id;
            }
        }
        return -1;
    }
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return Collections.emptySet(); }
    @Override public String validate(SemanticValue values) {
        return values != null && values.type == SemanticValue.Type.PROPERTIES && values.propertyValues().isEmpty()
            ? "" : "电池充放设备资格marker须为空compound";
    }
    @Override public String validate(SemanticValue values, SemanticValue state) {
        String invalid = validate(values); if (!invalid.isEmpty()) return invalid;
        int expectedSlots = slots(nativeId(SemanticFields.text(state, "machine")));
        if (expectedSlots < 0) return "电池充放设备marker只属于固定充电器、电池箱及四个充放电舱成品";
        SemanticValue inventory = SemanticFields.get(state, "inventory");
        if (inventory != null) {
            SemanticValue slots = SemanticFields.get(inventory, "slots"), items = SemanticFields.get(inventory, "items");
            if (inventory.type != SemanticValue.Type.PROPERTIES || !integer(slots) || slots.bits() != expectedSlots
                || items == null || items.type != SemanticValue.Type.LIST) return "电池充放设备须声明成品真实库存槽数";
            // 使用完整INT/LONG值判定槽界，避免收窄后把越界值误认成合法槽位。
            for (SemanticValue entry : items.list()) {
                SemanticValue slot = SemanticFields.get(entry, "slot");
                if (entry.type != SemanticValue.Type.PROPERTIES || !integer(slot) || slot.bits() < 0 || slot.bits() >= expectedSlots)
                    return "电池充放设备真实物品槽位越界";
            }
        }
        SemanticValue resources = SemanticFields.get(state, "resources");
        if (resources == null) return "";
        if (resources.type != SemanticValue.Type.PROPERTIES) return "电池充放设备资源须为compound";
        SemanticValue steam = SemanticFields.get(resources, "stored_steam"), fluids = SemanticFields.get(resources, "fluids");
        if (steam != null && (steam.type != SemanticValue.Type.LONG || steam.bits() != 0)) return "电池充放设备不承担蒸汽资源";
        return fluids == null || fluids.type == SemanticValue.Type.PROPERTIES && fluids.propertyValues().isEmpty()
            ? "" : "电池充放设备不承担流体身份";
    }
    private static boolean integer(SemanticValue value) {
        return value != null && (value.type == SemanticValue.Type.INT || value.type == SemanticValue.Type.LONG);
    }
}
