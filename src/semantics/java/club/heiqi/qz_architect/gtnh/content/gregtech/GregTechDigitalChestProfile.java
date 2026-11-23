package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 整个数字箱tick搬运图为单一资源owner；布局只存一份，总量由小collector派生。 */
public final class GregTechDigitalChestProfile implements GregTechInvariantProfile, RecordWorkspaceProfile {
    public static final String ID = "gregtech:digital_chest", RESOURCE = "digital_items";
    private static final int MAX_RESOURCE_BYTES = 262144;
    private static final Set<String> SOURCE = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("mVoidOverflow", "mDisableFilter")));
    @Override public Set<String> sourceFields() { return SOURCE; }
    @Override public Set<String> resourceKeys() { return Collections.singleton(RESOURCE); }
    @Override public Set<String> resourceSourceFields() { return new java.util.LinkedHashSet<>(java.util.Arrays.asList("mItemCount", "mItemStack", "Inventory")); }
    @Override public boolean initialResource(String key, club.heiqi.qz_architect.core.construction.ConstructionConfig.InitialContents contents) { return contents.inventory; }
    @Override public long maximumInterpretationBytes() { return -1; }
    @Override public long interpretationWorkspaceBytes(SemanticValue state) {
        SemanticValue value = SemanticFields.get(SemanticFields.get(state, "resources"), RESOURCE);
        if (value == null) return 0;
        // 最多模板与两个物理槽；小collector、Material及列表引用按共享16384加每位置1024保守包络。
        long nodes = 16384 + 3 * 1024;
        if (value.type != SemanticValue.Type.PROPERTIES || value.memoryBytes() > MAX_RESOURCE_BYTES) return nodes;
        long total = dataBytes(SemanticFields.get(value, "template")), largest = total;
        SemanticValue slots = SemanticFields.get(value, "slots");
        // totals先校验模板再拒绝超长槽表，因此坏槽表也必须保留模板的副本费用。
        if (slots != null && slots.type == SemanticValue.Type.LIST && slots.list().size() <= 2)
            for (SemanticValue slot : slots.list()) {
                long bytes = dataBytes(slot);
                total = Math.addExact(total, bytes); largest = Math.max(largest, bytes);
            }
        // 保留输出数据总和，加当前Material构造时并存的bytes()临时副本；零量也可能先校验复制。
        // 只读原字段与memoryBytes，不正规化、不复制负载；资源整体超限在totals复制之前拒绝。
        return Math.addExact(nodes, Math.addExact(total, largest));
    }
    private static long dataBytes(SemanticValue stack) {
        SemanticValue data = SemanticFields.get(SemanticFields.get(stack, "item"), "data");
        return data != null && data.type == SemanticValue.Type.BYTES ? data.memoryBytes() : 0;
    }
    @Override public String validate(SemanticValue values) {
        if (!only(values, "void_overflow", "filter_enabled")) return "数字箱需要完整溢出与过滤开关";
        for (String key : Arrays.asList("void_overflow", "filter_enabled")) {
            SemanticValue flag = SemanticFields.get(values, key);
            if (flag == null || flag.type != SemanticValue.Type.BOOLEAN) return "数字箱配置不是BOOLEAN：" + key;
        }
        return "";
    }
    @Override public String resourceProblem(SemanticValue resources) {
        SemanticValue value = SemanticFields.get(resources, RESOURCE);
        if (value == null) return "数字箱缺少完整布局资源";
        try { totals(value); return ""; } catch (IllegalArgumentException | ArithmeticException invalid) { return invalid.getMessage(); }
    }
    @Override public List<Material> resourceMaterials(SemanticValue resources) {
        SemanticValue value = SemanticFields.get(resources, RESOURCE);
        if (value == null) return Collections.emptyList();
        try { return materials(totals(value)); } catch (IllegalArgumentException | ArithmeticException invalid) { return Collections.emptyList(); }
    }
    public static SemanticValue resource(SemanticValue state) { return GregTechMetaResources.resource(state, RESOURCE); }
    public static SemanticValue empty() { return SemanticValue.properties(SemanticValue.property("bulk",SemanticValue.intValue(0)),
        SemanticValue.property("template",SemanticValue.properties()), SemanticValue.property("slots",SemanticValue.list(Collections.emptyList()))); }
    public static Map<SemanticValue, Long> totals(SemanticValue value) {
        if (!only(value,"bulk","template","slots") || value.memoryBytes() > MAX_RESOURCE_BYTES) throw bad("数字箱布局超预算或字段不完整");
        int bulk = count(SemanticFields.get(value,"bulk"),false);
        SemanticValue template = SemanticFields.get(value,"template"), slots = SemanticFields.get(value,"slots");
        if (template == null || template.type != SemanticValue.Type.PROPERTIES) throw bad("数字箱模板存在性未明确声明");
        if (!template.propertyValues().isEmpty()) stack(template);
        else if (bulk != 0) throw bad("数字箱有bulk数量却没有模板");
        if (slots == null || slots.type != SemanticValue.Type.LIST || slots.list().size() > 2) throw bad("数字箱必须保留原0/1槽布局");
        Map<SemanticValue,Long> result = new LinkedHashMap<>();
        if (bulk > 0) add(result,SemanticFields.get(template,"item"),bulk);
        int previous = -1;
        for (SemanticValue slot : slots.list()) {
            if (!only(slot,"slot","item","count")) throw bad("数字箱物理槽字段无效");
            SemanticValue index = SemanticFields.get(slot,"slot");
            if (index == null || index.type != SemanticValue.Type.INT || index.bits() < 0 || index.bits() > 1 || index.bits() <= previous) throw bad("数字箱槽下标重复、乱序或超出0/1");
            previous = Math.toIntExact(index.bits()); GregTechItemResources.validateItem(SemanticFields.get(slot,"item"));
            int amount = count(SemanticFields.get(slot,"count"),true); if (amount > 0) add(result,SemanticFields.get(slot,"item"),amount);
        }
        return Collections.unmodifiableMap(result);
    }
    /** 原tick可搬运正量；只比较正量之外独立存在的零身份。 */
    public static boolean sameOwnedState(SemanticValue first, SemanticValue second) {
        Map<SemanticValue,Long> firstTotals = totals(first), secondTotals = totals(second);
        return firstTotals.equals(secondTotals)
            && zeroIdentities(first, firstTotals).equals(zeroIdentities(second, secondTotals));
    }
    /** 保留既有零身份，允许同位置同键随所属总量的正差额补为正量。 */
    public static boolean retainsZeroIdentities(SemanticValue target, SemanticValue before) {
        Map<SemanticValue,Long> wantedTotals = totals(target), heldTotals = totals(before);
        Map<Integer,SemanticValue> wantedZeros = zeroIdentities(target, wantedTotals);
        Map<Integer,SemanticValue> heldZeros = zeroIdentities(before, heldTotals);
        if (!heldZeros.entrySet().containsAll(wantedZeros.entrySet())) return false;
        for (Map.Entry<Integer,SemanticValue> entry : heldZeros.entrySet()) {
            int location = entry.getKey();
            if (wantedZeros.containsKey(location)) continue;
            SemanticValue item = entry.getValue();
            if (!item.equals(itemAt(target, location))
                || wantedTotals.getOrDefault(item, 0L) <= heldTotals.getOrDefault(item, 0L)) return false;
        }
        return true;
    }
    private static final int BULK_LOCATION = -1;
    private static Map<Integer,SemanticValue> zeroIdentities(SemanticValue value, Map<SemanticValue,Long> positive) {
        Map<Integer,SemanticValue> identities = new LinkedHashMap<>();
        SemanticValue key = itemAt(value, BULK_LOCATION);
        // bulk归零后模板可暂留到下一tick；同key的正量已承载该身份。
        if (key != null && !positive.containsKey(key)) identities.put(BULK_LOCATION, key);
        for (SemanticValue slot : SemanticFields.get(value, "slots").list()) {
            if (SemanticFields.integer(slot, "count", -1) == 0)
                identities.put(SemanticFields.integer(slot, "slot", -1), SemanticFields.get(slot, "item"));
        }
        return identities;
    }
    private static SemanticValue itemAt(SemanticValue value, int location) {
        if (location == BULK_LOCATION) return SemanticFields.get(SemanticFields.get(value, "template"), "item");
        for (SemanticValue slot : SemanticFields.get(value, "slots").list()) {
            if (SemanticFields.integer(slot, "slot", -1) == location) return SemanticFields.get(slot, "item");
        }
        return null;
    }
    public static List<Material> materials(Map<SemanticValue,Long> totals) {
        return GregTechItemResources.positiveMaterials(totals);
    }
    public static Map<SemanticValue,Long> delta(SemanticValue desired, SemanticValue actual) {
        Map<SemanticValue,Long> wanted = totals(desired), held = totals(actual), result = new LinkedHashMap<>();
        for (Map.Entry<SemanticValue,Long> entry : held.entrySet()) if (!wanted.containsKey(entry.getKey()) && entry.getValue() > 0) throw bad("数字箱生存目标不得删除完整物品key");
        for (Map.Entry<SemanticValue,Long> entry : wanted.entrySet()) {
            long amount = Math.subtractExact(entry.getValue(),held.getOrDefault(entry.getKey(),0L));
            if (amount < 0) throw bad("数字箱生存目标不得减少任一完整物品key");
            if (amount > 0) result.put(entry.getKey(),amount);
        }
        return Collections.unmodifiableMap(result);
    }
    private static void stack(SemanticValue value) {
        if (!only(value,"item","count")) throw bad("数字箱模板字段无效");
        GregTechItemResources.validateItem(SemanticFields.get(value,"item")); count(SemanticFields.get(value,"count"),true);
    }
    public static void validateItem(SemanticValue value) { GregTechItemResources.validateItem(value); }
    private static int count(SemanticValue value,boolean byteSlot) {
        if(value==null || value.type!=SemanticValue.Type.INT || value.bits()<0 || byteSlot && value.bits()>127) throw bad("数字箱原生数量超出非负INT/槽BYTE边界");
        return Math.toIntExact(value.bits());
    }
    private static void add(Map<SemanticValue,Long> totals,SemanticValue item,long amount) { totals.put(item,Math.addExact(totals.getOrDefault(item,0L),amount)); }
    private static boolean only(SemanticValue value,String... keys) { return value!=null && value.type==SemanticValue.Type.PROPERTIES && value.propertyValues().keySet().equals(new LinkedHashSet<>(Arrays.asList(keys))); }
    private static IllegalArgumentException bad(String reason) { return new IllegalArgumentException(reason); }
}
