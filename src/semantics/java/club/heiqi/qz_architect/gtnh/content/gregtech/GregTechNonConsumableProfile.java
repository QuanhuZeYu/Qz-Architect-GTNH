package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;

/** 非消耗舱的bulk与0/1实物共同计量；模板数量与显示2不产生第二份材料。 */
public final class GregTechNonConsumableProfile implements GregTechInvariantProfile {
    public static final String ID = "gregtech:non_consumable", RESOURCE = "non_consumable_items";
    public static final GregTechNonConsumableProfile INSTANCE = new GregTechNonConsumableProfile();
    private GregTechNonConsumableProfile() {}
    public static int nativeId(String machine) { return "hatch.nanite".equals(machine) ? 9415 : "hatch.catalystbulk".equals(machine) ? 9416 : -1; }
    public static String machine(int id) { return id == 9415 ? "hatch.nanite" : id == 9416 ? "hatch.catalystbulk" : null; }
    public static int tier(int id) { return id == 9415 ? 9 : id == 9416 ? 10 : -1; }
    @Override public Set<String> sourceFields() { return Collections.singleton("outputLocked"); }
    @Override public Set<String> resourceKeys() { return Collections.singleton(RESOURCE); }
    @Override public Set<String> resourceSourceFields() { return new LinkedHashSet<>(Arrays.asList("itemStack", "itemCount", "Inventory")); }
    @Override public boolean initialResource(String key, club.heiqi.qz_architect.core.construction.ConstructionConfig.InitialContents contents) { return contents.inventory; }
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public String validate(SemanticValue value) {
        SemanticValue lock = SemanticFields.get(value, "output_locked");
        return only(value, "output_locked") && lock != null && lock.type == SemanticValue.Type.BOOLEAN ? "" : "非消耗舱需要完整BOOLEAN输出锁";
    }
    @Override public String validate(SemanticValue value, SemanticValue state) {
        String problem = validate(value); if (!problem.isEmpty()) return problem;
        return nativeId(SemanticFields.text(state, "machine")) < 0 ? "非消耗舱配置不属于两个固定成品" : "";
    }
    @Override public String resourceProblem(SemanticValue resources) {
        try { totals(SemanticFields.get(resources, RESOURCE)); return ""; }
        catch (IllegalArgumentException | ArithmeticException invalid) { return invalid.getMessage(); }
    }
    @Override public List<Material> resourceMaterials(SemanticValue resources) {
        SemanticValue value = SemanticFields.get(resources, RESOURCE); if (value == null) return Collections.emptyList();
        try { return GregTechDigitalChestProfile.materials(totals(value)); }
        catch (IllegalArgumentException | ArithmeticException invalid) { return Collections.emptyList(); }
    }
    public static SemanticValue resource(SemanticValue state) { return GregTechMetaResources.resource(state, RESOURCE); }
    public static SemanticValue empty() { return GregTechDigitalChestProfile.empty(); }
    public static int count(SemanticValue value) {
        if (value == null || value.type != SemanticValue.Type.INT || value.bits() < 0) throw bad("非消耗舱数量必须为非负INT");
        return Math.toIntExact(value.bits());
    }
    public static SemanticValue template(SemanticValue value) { return SemanticFields.get(value, "template"); }
    public static SemanticValue item(SemanticValue stack) { return SemanticFields.get(stack, "item"); }
    public static int bulk(SemanticValue value) { return count(SemanticFields.get(value, "bulk")); }
    public static Map<SemanticValue, Long> totals(SemanticValue value) {
        if (!only(value, "bulk", "template", "slots") || value.memoryBytes() > 262144) throw bad("非消耗舱布局字段或预算无效");
        int bulk = bulk(value); SemanticValue template = template(value), slots = SemanticFields.get(value, "slots");
        if (template == null || template.type != SemanticValue.Type.PROPERTIES) throw bad("非消耗舱须明确模板存在性");
        if (!template.propertyValues().isEmpty()) stack(template); else if (bulk != 0) throw bad("非消耗舱有bulk但无模板");
        if (slots == null || slots.type != SemanticValue.Type.LIST || slots.list().size() > 2) throw bad("非消耗舱须保留0/1槽布局");
        Map<SemanticValue, Long> totals = new LinkedHashMap<>();
        if (bulk > 0) add(totals, item(template), bulk);
        int previous = -1;
        for (SemanticValue slot : slots.list()) {
            if (!only(slot, "slot", "item", "count")) throw bad("非消耗舱物理槽字段无效");
            SemanticValue index = SemanticFields.get(slot, "slot");
            if (index == null || index.type != SemanticValue.Type.INT || index.bits() < 0 || index.bits() > 1 || index.bits() <= previous) throw bad("非消耗舱槽号重复、乱序或越界");
            previous = Math.toIntExact(index.bits()); GregTechDigitalChestProfile.validateItem(item(slot));
            int amount = count(SemanticFields.get(slot, "count")); if (amount > 0) add(totals, item(slot), amount);
        }
        return Collections.unmodifiableMap(totals);
    }
    public static Map<SemanticValue, Long> delta(SemanticValue wanted, SemanticValue held) {
        Map<SemanticValue, Long> desired = totals(wanted), before = totals(held), delta = new LinkedHashMap<>();
        for (Map.Entry<SemanticValue, Long> entry : before.entrySet()) if (desired.getOrDefault(entry.getKey(), 0L) < entry.getValue()) throw bad("非消耗舱生存目标不能删除完整物品key");
        for (Map.Entry<SemanticValue, Long> entry : desired.entrySet()) {
            long amount = Math.subtractExact(entry.getValue(), before.getOrDefault(entry.getKey(), 0L));
            if (amount > 0) delta.put(entry.getKey(), amount);
        }
        return Collections.unmodifiableMap(delta);
    }
    /** 原生saveItem支持INT Count；模板的原数量保留为事实，不按普通槽BYTE截断。 */
    private static void stack(SemanticValue value) {
        if (!only(value, "item", "count")) throw bad("非消耗舱模板字段无效");
        GregTechDigitalChestProfile.validateItem(item(value)); count(SemanticFields.get(value, "count"));
    }
    private static void add(Map<SemanticValue, Long> totals, SemanticValue item, long count) { totals.put(item, Math.addExact(totals.getOrDefault(item, 0L), count)); }
    private static boolean only(SemanticValue value, String... keys) { return value != null && value.type == SemanticValue.Type.PROPERTIES && value.propertyValues().keySet().equals(new LinkedHashSet<>(Arrays.asList(keys))); }
    private static IllegalArgumentException bad(String message) { return new IllegalArgumentException(message); }
}
