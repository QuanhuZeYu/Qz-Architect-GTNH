package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 凝固仓模具是原生选择器的单件模板；真实容器与单槽流体仍由既有 owner 计费。 */
public final class GregTechSolidifierProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:solidifier";
    public static final GregTechSolidifierProfile INSTANCE = new GregTechSolidifierProfile();
    public static final int MOLD_SLOT = 2, CIRCUIT_SLOT = 3;
    private GregTechSolidifierProfile() {}

    public static int tier(String machine) {
        for (int tier = 5; tier <= 8; tier++) if (machine(tier).equals(machine)) return tier;
        return -1;
    }
    public static String machine(int tier) { return tier >= 5 && tier <= 8 ? "hatch.solidifier.tier.0" + tier : null; }
    public static int nativeId(int tier) { return tier >= 5 && tier <= 8 ? 31781 + tier - 5 : -1; }
    public static int slots(int tier) { return tier >= 5 && tier <= 8 ? (tier + 1) * (tier + 1) : -1; }
    public static SemanticValue values(SemanticValue mold) {
        return SemanticValue.properties(SemanticValue.property("mold", mold));
    }
    // 模具全部参数保留 typed 资料；动态注册的完整模板由宿主固定快照核实，不裁剪 NBT。
    @Override public long maximumInterpretationBytes() { return -1; }
    @Override public Set<String> sourceFields() { return Collections.emptySet(); }
    @Override public String sourceProblem(SemanticValue source) {
        return source == null || source.type == SemanticValue.Type.PROPERTIES ? "" : "凝固仓来源须为 compound";
    }
    @Override public String validate(SemanticValue value) {
        if (value == null || value.type != SemanticValue.Type.PROPERTIES || value.propertyValues().size() != 1
            || !value.propertyValues().containsKey("mold")) return "凝固仓配置须包含唯一 mold 模板";
        return moldProblem(SemanticFields.get(value, "mold"));
    }
    public static String moldProblem(SemanticValue mold) {
        if (mold == null || mold.type != SemanticValue.Type.PROPERTIES) return "凝固仓 mold 须为完整物品或空 compound";
        if (mold.propertyValues().isEmpty()) return "";
        if (mold.propertyValues().size() != 5 || !mold.propertyValues().keySet().containsAll(
            Arrays.asList("identity", "count", "damage", "has_nbt", "properties"))) return "凝固仓模板缺少完整 typed 物品键";
        String identity = SemanticFields.text(mold, "identity");
        SemanticValue count = SemanticFields.get(mold, "count"), damage = SemanticFields.get(mold, "damage");
        SemanticValue properties = SemanticFields.get(mold, "properties"), hasNbt = SemanticFields.get(mold, "has_nbt");
        if (identity == null || !identity.matches("[a-z0-9_.-]+:[A-Za-z0-9_./-]+")) return "凝固仓模板缺少命名物品身份";
        if (count == null || count.type != SemanticValue.Type.INT || count.bits() != 1) return "凝固仓模板须为原生选择器单件值";
        if (damage == null || damage.type != SemanticValue.Type.INT || damage.bits() < 0 || damage.bits() > Short.MAX_VALUE) return "凝固仓模板 damage 须为非负 SHORT 域 INT";
        if (properties == null || properties.type != SemanticValue.Type.PROPERTIES) return "凝固仓模板 properties 须为 compound";
        for (String key : Arrays.asList("id", "Count", "Damage", "IntSlot"))
            if (properties.propertyValues().containsKey(key)) return "凝固仓模板属性重复声明原生身份或槽号：" + key;
        if (hasNbt == null || hasNbt.type != SemanticValue.Type.BOOLEAN
            || (hasNbt.bits() != 0) != properties.propertyValues().containsKey("tag")) return "凝固仓模板标签存在性不符";
        return "";
    }
    public static String inventoryProblem(SemanticValue inventory, int slots) {
        if (inventory == null) return "";
        SemanticValue items = SemanticFields.get(inventory, "items");
        if (inventory.type != SemanticValue.Type.PROPERTIES || SemanticFields.integer(inventory, "slots", -1) != slots
            || items == null || items.type != SemanticValue.Type.LIST) return "凝固仓库存须保持正常放置 backing 槽数";
        Set<Integer> seen = new HashSet<>();
        for (SemanticValue entry : items.list()) {
            int slot = SemanticFields.integer(entry, "slot", -1);
            if (slot < 0 || slot > 1 || !seen.add(slot)) return "凝固仓真实物品仅由容器槽 0、1 承载；模具与电路归配置";
        }
        return "";
    }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return validate(value).isEmpty() ? value : null; }
}
