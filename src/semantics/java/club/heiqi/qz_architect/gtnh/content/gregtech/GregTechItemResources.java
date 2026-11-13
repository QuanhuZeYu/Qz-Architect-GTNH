package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 共同完整物品键、材料投影与按槽正差；槽表合法域与诊断由所属 profile 声明。 */
final class GregTechItemResources {
    private static final int MAX_ITEM_BYTES = 65536;
    private static final Set<String> ENTRY_FIELDS = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("slot", "item", "count")));
    private GregTechItemResources() {}

    /** 省略资源交付新的可变槽图；原条目完整保留，物品键沿用既有校验。 */
    static Map<Integer, SemanticValue> entries(SemanticValue value, int firstSlot, int lastSlot, int minimumCount, int maximumCount,
        int maximumEntries, String resourceProblem, String listProblem, String entryProblem) {
        Map<Integer, SemanticValue> result = new TreeMap<>();
        if (value == null) return result;
        if (value.type != SemanticValue.Type.PROPERTIES || !value.propertyValues().keySet().equals(Collections.singleton("items"))) throw new IllegalArgumentException(resourceProblem);
        SemanticValue items = SemanticFields.get(value, "items");
        if (items == null || items.type != SemanticValue.Type.LIST || items.list().size() > maximumEntries) throw new IllegalArgumentException(listProblem);
        int previous = -1;
        for (SemanticValue entry : items.list()) {
            int slot = SemanticFields.integer(entry, "slot", -1), count = SemanticFields.integer(entry, "count", -1);
            if (entry.type != SemanticValue.Type.PROPERTIES || !entry.propertyValues().keySet().equals(ENTRY_FIELDS)
                || slot < firstSlot || slot > lastSlot || slot <= previous || count < minimumCount || count > maximumCount) throw new IllegalArgumentException(entryProblem);
            validateItem(SemanticFields.get(entry, "item"));
            result.put(slot, entry);
            previous = slot;
        }
        return result;
    }

    /** 只消费已校验槽图：省略或减少不返料，同槽完整 key 冲突先于正差计算。 */
    static Map<SemanticValue, Long> slotDelta(Map<Integer, SemanticValue> wanted, Map<Integer, SemanticValue> held, String conflict) {
        Map<SemanticValue, Long> result = new LinkedHashMap<>();
        for (Map.Entry<Integer, SemanticValue> old : held.entrySet()) {
            SemanticValue target = wanted.get(old.getKey());
            if (target != null && !SemanticFields.get(target, "item").equals(SemanticFields.get(old.getValue(), "item"))) throw new IllegalArgumentException(conflict);
        }
        for (Map.Entry<Integer, SemanticValue> entry : wanted.entrySet()) {
            SemanticValue item = SemanticFields.get(entry.getValue(), "item");
            long missing = (long) SemanticFields.integer(entry.getValue(), "count", 0) - SemanticFields.integer(held.get(entry.getKey()), "count", 0);
            if (missing > 0) result.put(item, Math.addExact(result.getOrDefault(item, 0L), missing));
        }
        return result;
    }

    /** 完整普通物品键；保留数字箱历史公开入口的诊断与合法域。 */
    static void validateItem(SemanticValue value) {
        if (value==null || value.type!=SemanticValue.Type.PROPERTIES || !(only(value,"identity","damage") || only(value,"identity","damage","data"))) throw new IllegalArgumentException("数字箱物品缺少完整普通材料键");
        String name=SemanticFields.text(value,"identity"); SemanticValue damage=SemanticFields.get(value,"damage"),data=SemanticFields.get(value,"data");
        if (name==null || !name.contains(":") || name.length()>4096 || damage==null || damage.type!=SemanticValue.Type.INT || damage.bits()<0
            || data!=null && (data.type!=SemanticValue.Type.BYTES || data.bytes().length>MAX_ITEM_BYTES)) throw new IllegalArgumentException("数字箱物品identity/damage/完整data无效或超预算");
    }

    /** 只校验并消费正量条目，结果不可变；零与负量的键保持未消费。 */
    static List<Material> positiveMaterials(Map<SemanticValue, Long> totals) {
        List<Material> result = new ArrayList<>();
        for (Map.Entry<SemanticValue, Long> entry : totals.entrySet()) if (entry.getValue() > 0) {
            SemanticValue item = entry.getKey(); validateItem(item);
            result.add(material(item, entry.getValue()));
        }
        return Collections.unmodifiableList(result);
    }

    private static boolean only(SemanticValue value,String... keys) { return value!=null && value.type==SemanticValue.Type.PROPERTIES && value.propertyValues().keySet().equals(new LinkedHashSet<>(Arrays.asList(keys))); }

    /** 全部条目直接投影，数量交由 Material 校验，交付可变列表。 */
    static List<Material> materials(Map<SemanticValue, Long> amounts) {
        List<Material> result = new ArrayList<>();
        for (Map.Entry<SemanticValue, Long> entry : amounts.entrySet()) result.add(material(entry.getKey(), entry.getValue()));
        return result;
    }

    /** 保留完整 data；调用者分别维持自身的校验、数量过滤与列表可变性。 */
    static Material material(SemanticValue item, long amount) {
        SemanticValue data = SemanticFields.get(item, "data");
        return new Material(SemanticFields.text(item, "identity"), SemanticFields.integer(item, "damage", -1), amount, data == null ? null : data.bytes());
    }
}
