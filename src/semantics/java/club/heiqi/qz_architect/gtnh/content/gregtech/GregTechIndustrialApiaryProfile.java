package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 265 工业蜂房玩家配置；升级是配置实物，蜂与产物沿同一 Host 稀疏库存付料。 */
public final class GregTechIndustrialApiaryProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:industrial_apiary", MACHINE = "basicmachine.industrialapiary", RESOURCE = "apiary_upgrades";
    public static final int META_ID = 9399, TIER = 8, INVENTORY_SLOTS = 21, UPGRADE_FIRST = 7, UPGRADE_LAST = 10;
    public static final GregTechIndustrialApiaryProfile INSTANCE = new GregTechIndustrialApiaryProfile();
    private static final Set<String> KEYS = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("speed", "locked_speed", "auto_queen")));
    private static final Set<String> SOURCE = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("mSpeed", "mLockedSpeed", "mAutoQueen", "usedQueen", "retrievingPollenInThisOperation", "pollinationDelay", "usedBeeLife", "mOutputQueue")));
    private GregTechIndustrialApiaryProfile() {}
    public static boolean upgradeSlot(int slot) { return slot >= UPGRADE_FIRST && slot <= UPGRADE_LAST; }
    @Override public Set<String> resourceKeys() { return Collections.singleton(RESOURCE); }
    @Override public Set<String> resourceSourceFields() { return Collections.singleton("Inventory"); }
    @Override public String validate(SemanticValue value, SemanticValue state) {
        String problem = validate(value); if (!problem.isEmpty()) return problem;
        if (!MACHINE.equals(SemanticFields.text(state, "machine"))) return "工业蜂房配置只属于9399的正式machine身份";
        if (resource(state) == null) return "工业蜂房正式配置必须显式声明apiary_upgrades；无升级也须声明空items";
        return resourceProblem(SemanticFields.get(state, "resources"));
    }
    @Override public String resourceProblem(SemanticValue resources) {
        try { entries(SemanticFields.get(resources, RESOURCE)); return ""; }
        catch (IllegalArgumentException invalid) { return invalid.getMessage(); }
    }
    @Override public java.util.List<club.heiqi.qz_architect.core.construction.ConstructionData.Material> resourceMaterials(SemanticValue resources) {
        return materials(delta(SemanticFields.get(resources, RESOURCE), null));
    }
    public static SemanticValue resource(SemanticValue state) { return GregTechMetaResources.resource(state, RESOURCE); }
    public static java.util.Map<Integer, SemanticValue> entries(SemanticValue value) {
        java.util.Map<Integer, SemanticValue> result = new java.util.TreeMap<>(); if (value == null) return result;
        if (value.type != SemanticValue.Type.PROPERTIES || !value.propertyValues().keySet().equals(Collections.singleton("items"))) throw new IllegalArgumentException("蜂房升级资源须只有items");
        SemanticValue items = SemanticFields.get(value, "items");
        if (items == null || items.type != SemanticValue.Type.LIST || items.list().size() > 4) throw new IllegalArgumentException("蜂房升级至多四个真实槽");
        int previous = -1;
        for (SemanticValue entry : items.list()) {
            int slot = SemanticFields.integer(entry, "slot", -1), count = SemanticFields.integer(entry, "count", -1);
            if (entry.type != SemanticValue.Type.PROPERTIES || !entry.propertyValues().keySet().equals(new LinkedHashSet<>(Arrays.asList("slot", "item", "count")))
                || !upgradeSlot(slot) || slot <= previous || count < 1 || count > 64 || result.put(slot, entry) != null) throw new IllegalArgumentException("蜂房升级槽、数量或字段无效");
            GregTechDigitalChestProfile.validateItem(SemanticFields.get(entry, "item")); previous = slot;
        }
        return result;
    }
    public static java.util.Map<SemanticValue, Long> delta(SemanticValue desired, SemanticValue before) {
        java.util.Map<Integer, SemanticValue> wanted = entries(desired), held = entries(before);
        java.util.Map<SemanticValue, Long> result = new java.util.LinkedHashMap<>();
        for (java.util.Map.Entry<Integer, SemanticValue> old : held.entrySet()) {
            SemanticValue target = wanted.get(old.getKey());
            if (target != null && !SemanticFields.get(target, "item").equals(SemanticFields.get(old.getValue(), "item"))) throw new IllegalArgumentException("蜂房目标升级槽含其它完整物品，保留现场");
        }
        for (java.util.Map.Entry<Integer, SemanticValue> entry : wanted.entrySet()) {
            SemanticValue item = SemanticFields.get(entry.getValue(), "item");
            long missing = (long) SemanticFields.integer(entry.getValue(), "count", 0) - SemanticFields.integer(held.get(entry.getKey()), "count", 0);
            if (missing > 0) result.put(item, Math.addExact(result.getOrDefault(item, 0L), missing));
        }
        return result;
    }
    public static java.util.List<club.heiqi.qz_architect.core.construction.ConstructionData.Material> materials(java.util.Map<SemanticValue, Long> amounts) {
        java.util.List<club.heiqi.qz_architect.core.construction.ConstructionData.Material> result = new java.util.ArrayList<>();
        for (java.util.Map.Entry<SemanticValue, Long> entry : amounts.entrySet()) {
            SemanticValue data = SemanticFields.get(entry.getKey(), "data");
            result.add(new club.heiqi.qz_architect.core.construction.ConstructionData.Material(SemanticFields.text(entry.getKey(), "identity"),
                SemanticFields.integer(entry.getKey(), "damage", -1), entry.getValue(), data == null ? null : data.bytes()));
        }
        return result;
    }
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return SOURCE; }
    public static SemanticValue values(int speed, boolean locked, boolean autoQueen) {
        return SemanticValue.properties(SemanticValue.property("speed", SemanticValue.intValue(speed)),
            SemanticValue.property("locked_speed", SemanticValue.bool(locked)), SemanticValue.property("auto_queen", SemanticValue.bool(autoQueen)));
    }
    @Override public String validate(SemanticValue value) {
        if (value == null || value.type != SemanticValue.Type.PROPERTIES || !value.propertyValues().keySet().equals(KEYS)) return "工业蜂房配置须为速度、速度锁与自动蜂后";
        SemanticValue speed = SemanticFields.get(value, "speed");
        if (speed == null || speed.type != SemanticValue.Type.INT || speed.bits() < 0 || speed.bits() > 8) return "工业蜂房速度须为 0..8 INT";
        for (String key : Arrays.asList("locked_speed", "auto_queen")) {
            SemanticValue flag = SemanticFields.get(value, key);
            if (flag == null || flag.type != SemanticValue.Type.BOOLEAN) return "工业蜂房开关须为 BOOLEAN：" + key;
        }
        return "";
    }
    @Override public String sourceProblem(SemanticValue source) {
        if (source == null) return "";
        if (source.type != SemanticValue.Type.PROPERTIES) return "工业蜂房来源须为 compound";
        SemanticValue speed = SemanticFields.get(source, "mSpeed");
        if (speed != null && (speed.type != SemanticValue.Type.INT || speed.bits() < 0 || speed.bits() > 8)) return "工业蜂房来源速度须为 0..8 INT";
        for (String key : Arrays.asList("mLockedSpeed", "mAutoQueen")) {
            SemanticValue flag = SemanticFields.get(source, key);
            if (flag != null && (flag.type != SemanticValue.Type.BYTE || flag.bits() != 0 && flag.bits() != 1)) return "工业蜂房来源开关须为 0/1 BYTE：" + key;
        }
        return "";
    }
    public static String inventoryProblem(SemanticValue inventory) {
        if (inventory == null) return "";
        if (inventory.type != SemanticValue.Type.PROPERTIES || SemanticFields.integer(inventory, "slots", -1) != INVENTORY_SLOTS) return "工业蜂房真实库存须保持原21槽坐标";
        SemanticValue items = SemanticFields.get(inventory, "items");
        if (items == null || items.type != SemanticValue.Type.LIST || items.list().size() > INVENTORY_SLOTS) return "工业蜂房库存items无效";
        Set<Integer> used = new LinkedHashSet<>();
        for (SemanticValue entry : items.list()) {
            int slot = SemanticFields.integer(entry, "slot", -1);
            if (entry.type != SemanticValue.Type.PROPERTIES || slot < 0 || slot >= INVENTORY_SLOTS || !used.add(slot)
                || SemanticFields.get(entry, "item") == null) return "工业蜂房库存槽条目无效";
        }
        return "";
    }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return validate(value).isEmpty() ? value : null; }
}
