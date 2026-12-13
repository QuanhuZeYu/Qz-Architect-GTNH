package club.heiqi.qz_architect.gtnh.content.enderio.channel;

import java.util.Arrays;
import java.util.Map;

import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 收发器内置的高级过滤器。幽灵槽只有匹配条件，既非库存也不是需供应的升级件。 */
public final class TransceiverFilter {
    public static final int SLOTS = 10;
    public static final String SEND = "send_filter";
    public static final String RECEIVE = "receive_filter";

    private TransceiverFilter() {}

    static String problem(SemanticValue filter) {
        if (filter == null || filter.type != SemanticValue.Type.PROPERTIES || filter.propertyValues().size() != 7) {
            return "收发器过滤器缺少完整匹配条件";
        }
        for (String key : Arrays.asList("blacklist", "match_meta", "match_nbt", "ore_dictionary", "sticky")) {
            SemanticValue value = SemanticFields.get(filter, key);
            if (value == null || value.type != SemanticValue.Type.BOOLEAN) return "收发器过滤器缺少布尔开关：" + key;
        }
        if (!Arrays.asList("DISABLED", "FUZZY_25", "FUZZY_50", "FUZZY_75", "FUZZY_99")
            .contains(SemanticFields.text(filter, "fuzzy_mode"))) return "收发器模糊匹配模式无效";
        SemanticValue slots = SemanticFields.get(filter, "templates");
        if (slots == null || slots.type != SemanticValue.Type.PROPERTIES) return "收发器过滤模板缺失";
        for (Map.Entry<String, SemanticValue> entry : slots.propertyValues().entrySet()) {
            String slot = entry.getKey();
            if (slot.length() != 1 || slot.charAt(0) < '0' || slot.charAt(0) >= '0' + SLOTS) return "收发器过滤槽越界";
            SemanticValue item = entry.getValue();
            String identity = SemanticFields.text(item, "identity");
            int damage = SemanticFields.integer(item, "damage", -1);
            if (identity == null || identity.indexOf(':') <= 0 || identity.endsWith(":")
                || item.propertyValues().size() != 2 || damage < 0 || damage > Short.MAX_VALUE) {
                return "收发器过滤槽只接受命名物品和非负 SHORT 域的损伤值";
            }
        }
        return "";
    }
}
