package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.HashSet;
import java.util.Set;
import java.util.function.IntPredicate;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 核对 backing 形状与真实槽归属；内容合法域及额外规则留在所属 profile。 */
final class GregTechInventoryLayout {
    private GregTechInventoryLayout() {}

    /** 库存可省略；声明时保持零槽及空列表，额外属性沿原合同保留。 */
    static String emptyProblem(SemanticValue inventory, String problem) {
        if (inventory == null) return "";
        SemanticValue items = SemanticFields.get(inventory, "items");
        return inventory.type == SemanticValue.Type.PROPERTIES && SemanticFields.integer(inventory, "slots", -1) == 0
            && items != null && items.type == SemanticValue.Type.LIST && items.list().isEmpty() ? "" : problem;
    }

    static String problem(SemanticValue inventory, int backingSlots, IntPredicate realSlot, String layoutProblem, String slotProblem) {
        if (inventory == null) return "";
        SemanticValue items = SemanticFields.get(inventory, "items");
        if (inventory.type != SemanticValue.Type.PROPERTIES || SemanticFields.integer(inventory, "slots", -1) != backingSlots
            || items == null || items.type != SemanticValue.Type.LIST) return layoutProblem;
        Set<Integer> seen = new HashSet<>();
        for (SemanticValue entry : items.list()) {
            int slot = SemanticFields.integer(entry, "slot", -1);
            if (!realSlot.test(slot) || !seen.add(slot)) return slotProblem;
        }
        return "";
    }
}
