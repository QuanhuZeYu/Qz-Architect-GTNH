package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 原生选择器的单件 typed 模板校验；所属入口保留各自诊断。 */
final class GregTechSingleItemTemplate {
    private static final java.util.regex.Pattern ITEM_ID_PATTERN =
        java.util.regex.Pattern.compile("[a-z0-9_.-]+:[A-Za-z0-9_./-]+");
    private GregTechSingleItemTemplate() {}

    static String problem(SemanticValue item, String owner, String field) {
        if (item == null || item.type != SemanticValue.Type.PROPERTIES) return owner + " " + field + " 须为完整物品或空 compound";
        if (item.propertyValues().isEmpty()) return "";
        if (item.propertyValues().size() != 5 || !item.propertyValues().keySet().containsAll(
            Arrays.asList("identity", "count", "damage", "has_nbt", "properties"))) return owner + "模板缺少完整 typed 物品键";
        String identity = SemanticFields.text(item, "identity");
        SemanticValue count = SemanticFields.get(item, "count"), damage = SemanticFields.get(item, "damage");
        SemanticValue properties = SemanticFields.get(item, "properties"), hasNbt = SemanticFields.get(item, "has_nbt");
        if (identity == null || !ITEM_ID_PATTERN.matcher(identity).matches()) return owner + "模板缺少命名物品身份";
        if (count == null || count.type != SemanticValue.Type.INT || count.bits() != 1) return owner + "模板须为原生选择器单件值";
        if (damage == null || damage.type != SemanticValue.Type.INT || damage.bits() < 0 || damage.bits() > Short.MAX_VALUE) return owner + "模板 damage 须为非负 SHORT 域 INT";
        if (properties == null || properties.type != SemanticValue.Type.PROPERTIES) return owner + "模板 properties 须为 compound";
        for (String key : Arrays.asList("id", "Count", "Damage", "IntSlot"))
            if (properties.propertyValues().containsKey(key)) return owner + "模板属性重复声明原生身份或槽号：" + key;
        if (hasNbt == null || hasNbt.type != SemanticValue.Type.BOOLEAN
            || (hasNbt.bits() != 0) != properties.propertyValues().containsKey("tag")) return owner + "模板标签存在性不符";
        return "";
    }
}
