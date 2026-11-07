package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 挤压总线 shape 是原生选择器的单件模板；普通库存沿父 InputBus，电路沿既有 CIRCUIT，shape 不计材料。 */
public final class GregTechExtrusionProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:extrusion";
    public static final GregTechExtrusionProfile INSTANCE = new GregTechExtrusionProfile();
    private GregTechExtrusionProfile() {}

    public static int tier(String machine) {
        for (int tier = 5; tier <= 8; tier++) if (machine(tier).equals(machine)) return tier;
        return -1;
    }
    public static String machine(int tier) { return tier >= 5 && tier <= 8 ? "hatch.extrusion.tier.0" + tier : null; }
    public static int nativeId(int tier) { return tier >= 5 && tier <= 8 ? 31785 + tier - 5 : -1; }
    public static int ordinarySlots(int tier) { return tier >= 5 && tier <= 8 ? (tier + 1) * (tier + 1) : -1; }
    public static int shapeSlot(int tier) { return ordinarySlots(tier); }
    public static int circuitSlot(int tier) { return tier >= 5 && tier <= 8 ? ordinarySlots(tier) + 1 : -1; }
    public static int slots(int tier) { return tier >= 5 && tier <= 8 ? ordinarySlots(tier) + 2 : -1; }
    public static SemanticValue values(SemanticValue shape) {
        return SemanticValue.properties(SemanticValue.property("shape", shape));
    }
    // 模具全部参数保留 typed 资料；动态注册的完整模板由宿主固定快照核实，不裁剪 NBT。
    @Override public long maximumInterpretationBytes() { return -1; }
    @Override public Set<String> sourceFields() { return Collections.emptySet(); }
    @Override public String validate(SemanticValue value) {
        if (value == null || value.type != SemanticValue.Type.PROPERTIES || value.propertyValues().size() != 1
            || !value.propertyValues().containsKey("shape")) return "挤压总线配置须包含唯一 shape 模板";
        return shapeProblem(SemanticFields.get(value, "shape"));
    }
    public static String shapeProblem(SemanticValue shape) {
        if (shape == null || shape.type != SemanticValue.Type.PROPERTIES) return "挤压总线 shape 须为完整物品或空 compound";
        if (shape.propertyValues().isEmpty()) return "";
        if (shape.propertyValues().size() != 5 || !shape.propertyValues().keySet().containsAll(
            Arrays.asList("identity", "count", "damage", "has_nbt", "properties"))) return "挤压总线模板缺少完整 typed 物品键";
        String identity = SemanticFields.text(shape, "identity");
        SemanticValue count = SemanticFields.get(shape, "count"), damage = SemanticFields.get(shape, "damage");
        SemanticValue properties = SemanticFields.get(shape, "properties"), hasNbt = SemanticFields.get(shape, "has_nbt");
        if (identity == null || !identity.matches("[a-z0-9_.-]+:[A-Za-z0-9_./-]+")) return "挤压总线模板缺少命名物品身份";
        if (count == null || count.type != SemanticValue.Type.INT || count.bits() != 1) return "挤压总线模板须为原生选择器单件值";
        if (damage == null || damage.type != SemanticValue.Type.INT || damage.bits() < 0 || damage.bits() > Short.MAX_VALUE) return "挤压总线模板 damage 须为非负 SHORT 域 INT";
        if (properties == null || properties.type != SemanticValue.Type.PROPERTIES) return "挤压总线模板 properties 须为 compound";
        for (String key : Arrays.asList("id", "Count", "Damage", "IntSlot"))
            if (properties.propertyValues().containsKey(key)) return "挤压总线模板属性重复声明原生身份或槽号：" + key;
        if (hasNbt == null || hasNbt.type != SemanticValue.Type.BOOLEAN
            || (hasNbt.bits() != 0) != properties.propertyValues().containsKey("tag")) return "挤压总线模板标签存在性不符";
        return "";
    }
    @Override public String validate(SemanticValue value, SemanticValue state) {
        String problem = validate(value); if (!problem.isEmpty()) return problem;
        int tier = tier(SemanticFields.text(state, "machine"));
        if (tier < 0) return "挤压总线只属于已核四款成品";
        return inventoryProblem(SemanticFields.get(state, "inventory"), tier);
    }
    public static String inventoryProblem(SemanticValue inventory, int tier) {
        int slots = slots(tier), physical = ordinarySlots(tier);
        if (inventory == null) return "";
        SemanticValue items = SemanticFields.get(inventory, "items");
        if (inventory.type != SemanticValue.Type.PROPERTIES || SemanticFields.integer(inventory, "slots", -1) != slots
            || items == null || items.type != SemanticValue.Type.LIST) return "挤压总线库存须保持正常放置 backing 槽数";
        Set<Integer> seen = new HashSet<>();
        for (SemanticValue entry : items.list()) {
            int slot = SemanticFields.integer(entry, "slot", -1);
            if (slot < 0 || slot >= physical || !seen.add(slot)) return "挤压总线真实物品仅由普通格承载；shape 与电路归配置";
        }
        return "";
    }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return validate(value).isEmpty() ? value : null; }
}
