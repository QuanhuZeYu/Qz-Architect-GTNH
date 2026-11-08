package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 完整物品资源的材料投影与按槽正差；合法域仍由所属 profile 校验。 */
final class GregTechItemResources {
    private GregTechItemResources() {}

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
