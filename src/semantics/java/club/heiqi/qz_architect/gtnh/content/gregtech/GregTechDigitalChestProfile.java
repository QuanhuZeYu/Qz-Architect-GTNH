package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.ArrayList;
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
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 整个数字箱tick搬运图为单一资源owner；布局只存一份，总量由小collector派生。 */
public final class GregTechDigitalChestProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:digital_chest", RESOURCE = "digital_items";
    private static final int MAX_RESOURCE_BYTES = 262144, MAX_ITEM_BYTES = 65536;
    private static final Set<String> SOURCE = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("mVoidOverflow", "mDisableFilter", "mItemCount", "mItemStack")));
    @Override public Set<String> sourceFields() { return SOURCE; }
    @Override public Set<String> resourceKeys() { return Collections.singleton(RESOURCE); }
    @Override public Set<String> resourceSourceFields() { return new java.util.LinkedHashSet<>(java.util.Arrays.asList("mItemCount", "mItemStack", "Inventory")); }
    @Override public boolean initialResource(String key, club.heiqi.qz_architect.core.construction.ConstructionConfig.InitialContents contents) { return contents.inventory; }
    // 本地校验、复用输出与临时字节复制随记录线性，已由Core 8P覆盖；无独立额外工作区。
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public String validate(SemanticValue values) {
        if (!only(values, "void_overflow", "filter_enabled")) return "数字箱需要完整溢出与过滤开关";
        for (String key : Arrays.asList("void_overflow", "filter_enabled")) {
            SemanticValue flag = SemanticFields.get(values, key);
            if (flag == null || flag.type != SemanticValue.Type.BOOLEAN) return "数字箱配置不是BOOLEAN：" + key;
        }
        return "";
    }
    @Override public SemanticValue transform(SemanticValue values, SpatialTransform transform) { return validate(values).isEmpty() ? values : null; }
    @Override public String sourceProblem(SemanticValue source) {
        if (source == null) return "";
        if (source.type != SemanticValue.Type.PROPERTIES) return "数字箱来源不是compound";
        for (String key : Arrays.asList("mVoidOverflow", "mDisableFilter")) {
            SemanticValue value = SemanticFields.get(source, key);
            if (value != null && (value.type != SemanticValue.Type.BYTE || value.bits() < 0 || value.bits() > 1)) return "数字箱来源开关不是0/1 BYTE：" + key;
        }
        SemanticValue count = SemanticFields.get(source, "mItemCount"), template = SemanticFields.get(source, "mItemStack");
        if (count != null && (count.type != SemanticValue.Type.INT || count.bits() < 0)) return "数字箱原生bulk不是非负INT";
        return template == null || template.type == SemanticValue.Type.PROPERTIES ? "" : "数字箱原生模板不是compound";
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
            previous = Math.toIntExact(index.bits()); item(SemanticFields.get(slot,"item"));
            int amount = count(SemanticFields.get(slot,"count"),true); if (amount > 0) add(result,SemanticFields.get(slot,"item"),amount);
        }
        return Collections.unmodifiableMap(result);
    }
    public static List<Material> materials(Map<SemanticValue,Long> totals) {
        List<Material> result = new ArrayList<>();
        for (Map.Entry<SemanticValue,Long> entry : totals.entrySet()) if (entry.getValue() > 0) {
            SemanticValue item = entry.getKey(); item(item);
            result.add(new Material(SemanticFields.text(item,"identity"),SemanticFields.integer(item,"damage",-1),entry.getValue(),SemanticFields.get(item,"data")==null?null:SemanticFields.get(item,"data").bytes()));
        }
        return Collections.unmodifiableList(result);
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
        item(SemanticFields.get(value,"item")); count(SemanticFields.get(value,"count"),true);
    }
    public static void validateItem(SemanticValue value) { item(value); }
    private static void item(SemanticValue value) {
        if (value==null || value.type!=SemanticValue.Type.PROPERTIES || !(only(value,"identity","damage") || only(value,"identity","damage","data"))) throw bad("数字箱物品缺少完整普通材料键");
        String name=SemanticFields.text(value,"identity"); SemanticValue damage=SemanticFields.get(value,"damage"),data=SemanticFields.get(value,"data");
        if (name==null || !name.contains(":") || name.length()>4096 || damage==null || damage.type!=SemanticValue.Type.INT || damage.bits()<0
            || data!=null && (data.type!=SemanticValue.Type.BYTES || data.bytes().length>MAX_ITEM_BYTES)) throw bad("数字箱物品identity/damage/完整data无效或超预算");
    }
    private static int count(SemanticValue value,boolean byteSlot) {
        if(value==null || value.type!=SemanticValue.Type.INT || value.bits()<0 || byteSlot && value.bits()>127) throw bad("数字箱原生数量超出非负INT/槽BYTE边界");
        return Math.toIntExact(value.bits());
    }
    private static void add(Map<SemanticValue,Long> totals,SemanticValue item,long amount) { totals.put(item,Math.addExact(totals.getOrDefault(item,0L),amount)); }
    private static boolean only(SemanticValue value,String... keys) { return value!=null && value.type==SemanticValue.Type.PROPERTIES && value.propertyValues().keySet().equals(new LinkedHashSet<>(Arrays.asList(keys))); }
    private static IllegalArgumentException bad(String reason) { return new IllegalArgumentException(reason); }
}
