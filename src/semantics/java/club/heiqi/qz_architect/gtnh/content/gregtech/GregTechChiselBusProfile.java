package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 独立幽灵目标按 GUI 索引保存完整物品资料；真实库存和 InputBus 开关各归原 owner。 */
public final class GregTechChiselBusProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:chisel_bus";
    public static final GregTechChiselBusProfile INSTANCE = new GregTechChiselBusProfile();
    // ModularUI2 2.3.94 的空槽 phantomScroll 直接恢复修饰步长，最大 4*16*64；递减可达全部正数量。
    public static final int MAX_TARGET_COUNT = 4096;
    private static final Set<String> SOURCE = Collections.singleton("ghostTargets");
    private static final String[] MACHINES = {"hatch.chisel.tier.01", "hatch.chisel.tier.02", "hatch.chisel.tier.03"};
    private GregTechChiselBusProfile() {}

    public static int tier(String machine) {
        for (int index = 0; index < MACHINES.length; index++) if (MACHINES[index].equals(machine)) return index + 1;
        return -1;
    }
    public static String machine(int tier) { return tier >= 1 && tier <= 3 ? MACHINES[tier - 1] : null; }
    public static int nativeId(int tier) { return tier >= 1 && tier <= 3 ? 31777 + tier : -1; }
    public static int inventorySlots(int tier) { return tier >= 1 && tier <= 3 ? (tier + 1) * 16 : -1; }
    public static int targetSlots(int tier) { return tier >= 1 && tier <= 3 ? tier * tier : -1; }
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return SOURCE; }

    public static String itemProblem(SemanticValue item) {
        if (item == null || item.type != SemanticValue.Type.PROPERTIES) return "ChiselBus 目标物品不是 compound";
        if (item.propertyValues().isEmpty()) return "";
        if (!only(item, "identity", "damage", "count", "has_nbt", "properties")) return "ChiselBus 目标需要完整命名物品与 typed tag";
        String identity = SemanticFields.text(item, "identity");
        SemanticValue damage = SemanticFields.get(item, "damage"), count = SemanticFields.get(item, "count");
        SemanticValue tagged = SemanticFields.get(item, "has_nbt"), properties = SemanticFields.get(item, "properties");
        if (identity == null || identity.indexOf(':') < 1 || damage == null || damage.type != SemanticValue.Type.INT
            || damage.bits() < 0 || damage.bits() > Short.MAX_VALUE) return "ChiselBus 目标命名身份或 damage 无效";
        if (count == null || count.type != SemanticValue.Type.INT || count.bits() < 1 || count.bits() > MAX_TARGET_COUNT)
            return "ChiselBus 非空目标数量须为正常 GUI 可达的 1..4096";
        if (tagged == null || tagged.type != SemanticValue.Type.BOOLEAN || properties == null || properties.type != SemanticValue.Type.PROPERTIES)
            return "ChiselBus 目标缺少明确 tag 存在性及完整 typed properties";
        for (String reserved : Arrays.asList("id", "Damage", "Count", "Slot"))
            if (SemanticFields.get(properties, reserved) != null) return "ChiselBus 目标 properties 重复声明身份、数量或槽位";
        SemanticValue tag = SemanticFields.get(properties, "tag");
        return SemanticFields.flag(item, "has_nbt") == (tag != null) && (tag == null || tag.type == SemanticValue.Type.PROPERTIES)
            ? "" : "ChiselBus 目标 tag 必须保持原 compound 及存在性";
    }
    @Override public String validate(SemanticValue value) {
        SemanticValue targets = SemanticFields.get(value, "targets");
        if (!only(value, "targets") || targets == null || targets.type != SemanticValue.Type.LIST
            || !normalSize(targets.list().size())) return "ChiselBus 配置须保存所属 1/4/9 个独立目标索引";
        for (SemanticValue item : targets.list()) {
            String problem = itemProblem(item); if (!problem.isEmpty()) return problem;
        }
        return "";
    }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) {
        // GUI 索引不是空间槽；任意物品 tag 由物品自身保留，目标次序不随总线朝向变化。
        return validate(value).isEmpty() ? value : null;
    }
    @Override public String sourceProblem(SemanticValue source) {
        if (source == null) return "";
        if (source.type != SemanticValue.Type.PROPERTIES) return "ChiselBus 来源不是 compound";
        SemanticValue ghosts = SemanticFields.get(source, "ghostTargets"), size = SemanticFields.get(ghosts, "Size");
        SemanticValue items = SemanticFields.get(ghosts, "Items"), element = SemanticFields.get(items, "element_type"), entries = SemanticFields.get(items, "values");
        if (!only(ghosts, "Size", "Items") || size == null || size.type != SemanticValue.Type.INT || !normalSize((int) size.bits())
            || !only(items, "qz:nbt_kind", "element_type", "values") || !"list".equals(SemanticFields.text(items, "qz:nbt_kind"))
            || element == null || element.type != SemanticValue.Type.INT || entries == null || entries.type != SemanticValue.Type.LIST
            || element.bits() != 10 && (element.bits() != 0 || !entries.list().isEmpty())) return "ChiselBus 来源须保持 handler 的 Size INT 与 Items compound-list";
        Set<Integer> seen = new HashSet<>();
        for (SemanticValue entry : entries.list()) {
            SemanticValue slot = SemanticFields.get(entry, "Slot"), count = SemanticFields.get(entry, "Count");
            SemanticValue item = SemanticFields.get(entry, "id"), damage = SemanticFields.get(entry, "Damage");
            if (entry.type != SemanticValue.Type.PROPERTIES || slot == null || slot.type != SemanticValue.Type.INT
                || slot.bits() < 0 || slot.bits() >= size.bits() || !seen.add((int) slot.bits())
                || count == null || count.type != SemanticValue.Type.INT || count.bits() < 1 || count.bits() > MAX_TARGET_COUNT
                || item == null || item.type != SemanticValue.Type.SHORT || damage == null || damage.type != SemanticValue.Type.SHORT
                || damage.bits() < 0) return "ChiselBus 来源目标槽重复、越界或物品数量编码无效";
        }
        return "";
    }
    private static boolean normalSize(int size) { return size == 1 || size == 4 || size == 9; }
    private static boolean only(SemanticValue value, String... keys) {
        return value != null && value.type == SemanticValue.Type.PROPERTIES
            && value.propertyValues().keySet().equals(new HashSet<>(Arrays.asList(keys)));
    }
}
