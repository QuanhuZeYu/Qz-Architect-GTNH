package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 样板供应仓只有真实编码物品；父InputBus字段不是本族玩家开关。 */
public final class GregTechPatternProviderProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:crafting_pattern_provider";
    public static final GregTechPatternProviderProfile INSTANCE = new GregTechPatternProviderProfile();
    private static final String[] MACHINES = {"hatch.pattern_provider.crafting.tier.05", "hatch.pattern_provider.crafting.tier.06",
        "hatch.pattern_provider.crafting.tier.07", "hatch.pattern_provider.crafting.tier.08", "hatch.pattern_provider.crafting.tier.09"};
    private static final int[] SLOTS = {36, 45, 63, 81, 99};
    private static final Set<String> SOURCE = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(
        "disableSort", "disableFilter", "disableLimited", "recipeMap", "migrationCircuitSlot")));
    private GregTechPatternProviderProfile() {}

    public static int tier(String machine) {
        for (int index = 0; index < MACHINES.length; index++) if (MACHINES[index].equals(machine)) return index + 5;
        return -1;
    }
    public static String machine(int tier) { return tier >= 5 && tier <= 9 ? MACHINES[tier - 5] : null; }
    public static int slots(int tier) { return tier >= 5 && tier <= 9 ? SLOTS[tier - 5] : -1; }
    public static int nativeId(int tier) { return tier >= 5 && tier <= 9 ? 2719 + tier - 5 : -1; }
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return SOURCE; }
    @Override public String validate(SemanticValue value) {
        return value != null && value.type == SemanticValue.Type.PROPERTIES && value.propertyValues().isEmpty()
            ? "" : "样板供应仓配置为空，真实编码样板归共同库存";
    }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return validate(value).isEmpty() ? value : null; }
    @Override public String sourceProblem(SemanticValue source) {
        if (source == null) return "";
        if (source.type != SemanticValue.Type.PROPERTIES) return "样板供应仓来源不是compound";
        SemanticValue sort = SemanticFields.get(source, "disableSort");
        // GUI只有PatternSlot；螺丝刀为空实现。recipeMap与迁移标记只认来源归属。
        return sort != null && sort.type == SemanticValue.Type.BYTE && sort.bits() == 1
            ? "" : "样板供应仓必须保持原生固定disableSort=true";
    }
    public static String inventoryProblem(SemanticValue inventory, int slots) {
        if (inventory == null) return "";
        SemanticValue items = SemanticFields.get(inventory, "items");
        if (inventory.type != SemanticValue.Type.PROPERTIES || SemanticFields.integer(inventory, "slots", -1) != slots
            || items == null || items.type != SemanticValue.Type.LIST) return "样板供应仓库存须保持所属型号全部真实槽";
        Set<Integer> seen = new java.util.HashSet<>();
        for (SemanticValue entry : items.list()) {
            int slot = SemanticFields.integer(entry, "slot", -1);
            if (slot < 0 || slot >= slots || !seen.add(slot)) return "样板供应仓真实槽越界或重复";
            SemanticValue count = SemanticFields.get(SemanticFields.get(entry, "item"), "count");
            if (count == null || count.type != SemanticValue.Type.INT || count.bits() != 1) return "每个样板供应仓真实槽仅接受一件编码样板";
        }
        return "";
    }
}
