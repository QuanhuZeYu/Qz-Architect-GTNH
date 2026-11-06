package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** GT265 基础矿机与泵只持有工具配置；矿管及产物归普通库存，采掘进度归原生命周期。 */
public final class GregTechMiningProfile implements GregTechMetaProfiles.Profile {
    public static final String MINER_ID = "gregtech:miner", PUMP_ID = "gregtech:pump";
    public static final int INVENTORY_SLOTS = 10;
    public static final GregTechMiningProfile MINER = new GregTechMiningProfile(false), PUMP = new GregTechMiningProfile(true);
    private final boolean pump;
    private final Set<String> source, keys;
    private GregTechMiningProfile(boolean pump) {
        this.pump = pump;
        source = Collections.unmodifiableSet(new LinkedHashSet<>(pump ? Arrays.asList("radiusConfig", "mDisallowRetract", "mPumpedBlock1", "mPumpedBlock2", "wasPumping", "mRetractDone") : Collections.singletonList("radiusConfig")));
        keys = Collections.unmodifiableSet(new LinkedHashSet<>(pump ? Arrays.asList("radius", "disallow_retract") : Collections.singletonList("radius")));
    }
    public String id() { return pump ? PUMP_ID : MINER_ID; }
    public static String machine(boolean pump, int tier) { return tier >= 1 && tier <= 3 ? "basicmachine." + (pump ? "pump" : "miner") + ".tier.0" + tier : null; }
    public static int tier(boolean pump, String machine) {
        for (int tier = 1; tier <= 3; tier++) if (machine(pump, tier).equals(machine)) return tier;
        return -1;
    }
    public static int nativeId(boolean pump, int tier) { return tier >= 1 && tier <= 3 ? (pump ? 1139 : 678) + tier : -1; }
    public static int maximumRadius(boolean pump, int tier) {
        if (tier < 1 || tier > 3) return -1;
        return pump ? tier == 1 ? 10 : tier == 2 ? 20 : 40 : tier * 8;
    }
    public static SemanticValue values(boolean pump, int radius, boolean disallowRetract) {
        SemanticValue value = SemanticValue.properties(SemanticValue.property("radius", SemanticValue.intValue(radius)));
        return pump ? SemanticFields.with(value, "disallow_retract", SemanticValue.bool(disallowRetract)) : value;
    }
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return source; }
    @Override public String validate(SemanticValue value) { return validate(value, 3); }
    @Override public String validate(SemanticValue value, SemanticValue state) {
        int tier = tier(pump, SemanticFields.text(state, "machine"));
        return tier < 0 ? "采掘配置不属于已核三等级机器身份" : validate(value, tier);
    }
    public String validate(SemanticValue value, int tier) {
        if (value == null || value.type != SemanticValue.Type.PROPERTIES || !value.propertyValues().keySet().equals(keys)) return "基础采掘机配置形状不完整";
        SemanticValue radius = SemanticFields.get(value, "radius");
        if (radius == null || radius.type != SemanticValue.Type.INT || radius.bits() < 0 || radius.bits() > maximumRadius(pump, tier)) return "采掘半径须为本等级工具闭区间内 INT";
        SemanticValue retract = SemanticFields.get(value, "disallow_retract");
        return pump && (retract == null || retract.type != SemanticValue.Type.BOOLEAN) ? "泵自动回缩配置须为 BOOLEAN" : "";
    }
    @Override public String sourceProblem(SemanticValue source) {
        if (source == null) return "";
        if (source.type != SemanticValue.Type.PROPERTIES) return "基础采掘机来源须为 compound";
        SemanticValue radius = SemanticFields.get(source, "radiusConfig"), retract = SemanticFields.get(source, "mDisallowRetract");
        if (radius != null && (radius.type != SemanticValue.Type.INT || radius.bits() < 0 || radius.bits() > maximumRadius(pump, 3))) return "采掘来源半径不是正常非负 INT";
        return pump && retract != null && (retract.type != SemanticValue.Type.BYTE || retract.bits() < 0 || retract.bits() > 1) ? "泵来源回缩开关须为 0/1 BYTE" : "";
    }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return validate(value).isEmpty() ? value : null; }
    public static boolean realSlot(int slot) { return slot == 1 || slot >= 5 && slot <= 8; }
    public static String inventoryProblem(SemanticValue inventory) {
        if (inventory == null) return "";
        SemanticValue items = SemanticFields.get(inventory, "items");
        if (inventory.type != SemanticValue.Type.PROPERTIES || SemanticFields.integer(inventory, "slots", -1) != INVENTORY_SLOTS || items == null || items.type != SemanticValue.Type.LIST)
            return "基础采掘机须保持十槽普通库存布局";
        Set<Integer> seen = new java.util.HashSet<>();
        for (SemanticValue item : items.list()) {
            int slot = SemanticFields.integer(item, "slot", -1);
            if (!realSlot(slot) || !seen.add(slot)) return "基础采掘机仅正常真实槽1、5、6、7、8可装料；其它资料保 raw";
        }
        return "";
    }
}
