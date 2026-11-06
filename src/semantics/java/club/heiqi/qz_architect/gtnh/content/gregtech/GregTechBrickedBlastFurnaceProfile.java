package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 原始砖高炉的真实六槽；进度与等待产物只认领来源，不成为初装目标。 */
public final class GregTechBrickedBlastFurnaceProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:bricked_blast_furnace", CANONICAL = "multimachine.brickedblastfurnace";
    public static final int NATIVE_ID = 140, INPUT_SLOTS = 3, SLOTS = 6;
    public static final GregTechBrickedBlastFurnaceProfile INSTANCE = new GregTechBrickedBlastFurnaceProfile();
    private static final Set<String> SOURCE = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(
        "mProgresstime", "mMaxProgresstime", "mOutputItem0", "mOutputItem1", "mOutputItem2")));
    private GregTechBrickedBlastFurnaceProfile() {}
    public static SemanticValue values() { return SemanticValue.properties(); }
    public static String inventoryProblem(SemanticValue inventory) {
        if (inventory == null) return "";
        SemanticValue items = SemanticFields.get(inventory, "items");
        if (inventory.type != SemanticValue.Type.PROPERTIES || SemanticFields.integer(inventory, "slots", -1) != SLOTS || items == null || items.type != SemanticValue.Type.LIST) return "砖高炉库存须声明六个真实槽";
        int seen = 0;
        for (SemanticValue entry : items.list()) {
            int slot = SemanticFields.integer(entry, "slot", -1);
            if (slot < 0 || slot >= SLOTS || (seen & (1 << slot)) != 0 || SemanticFields.integer(SemanticFields.get(entry, "item"), "count", 0) <= 0) return "砖高炉真实槽须唯一且物品数量为正";
            seen |= 1 << slot;
        }
        return "";
    }
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return SOURCE; }
    @Override public String sourceProblem(SemanticValue source) { return ""; }
    @Override public String validate(SemanticValue value) {
        return value != null && value.type == SemanticValue.Type.PROPERTIES && value.propertyValues().isEmpty() ? "" : "砖高炉没有专属玩家配置";
    }
    @Override public String validate(SemanticValue value, SemanticValue state) {
        String invalid = validate(value); if (!invalid.isEmpty()) return invalid;
        if (!CANONICAL.equals(SemanticFields.text(state, "machine"))) return "砖高炉配置不属于已核140成品";
        if (!Arrays.asList("north", "south", "west", "east").contains(SemanticFields.text(state, "facing"))) return "砖高炉正式front仅支持水平四向";
        return inventoryProblem(SemanticFields.get(state, "inventory"));
    }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return validate(value).isEmpty() ? value : null; }
}
