package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import java.util.function.IntPredicate;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 不可变物理布局；来源显示资料策略、原生身份与现场物品准入由所属机族决定。 */
public final class GregTechInventoryLayout {
    public enum Role { REAL, DISPLAY, RESERVED }

    private final int backingSlots;
    private final Set<Integer> realSlots, displaySlots, reservedSlots, hiddenSlots, singleItemSlots;

    /** 每个原下标恰有一个归属；单件约束只作用于实物槽。 */
    public GregTechInventoryLayout(boolean singleRealItems, Role... roles) {
        Objects.requireNonNull(roles, "roles");
        backingSlots = roles.length;
        Set<Integer> real = new LinkedHashSet<>(), display = new LinkedHashSet<>(), reserved = new LinkedHashSet<>();
        for (int slot = 0; slot < roles.length; slot++) {
            switch (Objects.requireNonNull(roles[slot], "role")) {
                case REAL: real.add(slot); break;
                case DISPLAY: display.add(slot); break;
                case RESERVED: reserved.add(slot); break;
                default: throw new IllegalArgumentException("未知库存槽归属");
            }
        }
        realSlots = Collections.unmodifiableSet(real);
        displaySlots = Collections.unmodifiableSet(display);
        reservedSlots = Collections.unmodifiableSet(reserved);
        Set<Integer> hidden = new LinkedHashSet<>(display);
        hidden.addAll(reserved);
        hiddenSlots = Collections.unmodifiableSet(hidden);
        singleItemSlots = singleRealItems ? realSlots : Collections.emptySet();
    }

    public int backingSlots() { return backingSlots; }
    public Set<Integer> realSlots() { return realSlots; }
    public Set<Integer> displaySlots() { return displaySlots; }
    public Set<Integer> reservedSlots() { return reservedSlots; }
    public Set<Integer> hiddenSlots() { return hiddenSlots; }
    public Set<Integer> singleItemSlots() { return singleItemSlots; }
    public boolean realSlot(int slot) { return realSlots.contains(slot); }
    public boolean displaySlot(int slot) { return displaySlots.contains(slot); }
    public boolean reservedSlot(int slot) { return reservedSlots.contains(slot); }
    public boolean contains(int slot) { return slot >= 0 && slot < backingSlots; }
    public boolean acceptsCount(int slot, int count) { return !singleItemSlots.contains(slot) || count == 1; }

    /** 正式库存只承担唯一实物槽；原始来源资料由宿主映射单独检查。 */
    public String problem(SemanticValue inventory, String layoutProblem, String slotProblem, String countProblem) {
        String invalid = problem(inventory, backingSlots, this::realSlot, layoutProblem, slotProblem);
        if (!invalid.isEmpty() || inventory == null || singleItemSlots.isEmpty()) return invalid;
        for (SemanticValue entry : SemanticFields.get(inventory, "items").list()) {
            int slot = SemanticFields.integer(entry, "slot", -1);
            if (!acceptsCount(slot, SemanticFields.integer(SemanticFields.get(entry, "item"), "count", -1))) return countProblem;
        }
        return "";
    }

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
