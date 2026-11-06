package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Collections;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 机架仅声明正常真实库存；运行根保持来源解释，不提升为配置或资源。 */
public final class GregTechRackProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:rack", CANONICAL = "hatch.rack.tier.08";
    public static final int NATIVE_ID = 15450, SLOTS = 4, TIER = 8;
    public static final GregTechRackProfile INSTANCE = new GregTechRackProfile();
    private static final Set<String> SOURCE = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("eHeat", "eOverClock", "eOverVolt", "mFluid")));
    private GregTechRackProfile() {}
    public static SemanticValue values() { return SemanticValue.properties(); }
    public static String inventoryProblem(SemanticValue inventory) {
        if (inventory == null) return "";
        SemanticValue items = SemanticFields.get(inventory, "items");
        if (inventory.type != SemanticValue.Type.PROPERTIES || SemanticFields.integer(inventory, "slots", -1) != SLOTS || items == null || items.type != SemanticValue.Type.LIST) return "机架库存须声明固定真实槽";
        int seen = 0;
        for (SemanticValue entry : items.list()) {
            int slot = SemanticFields.integer(entry, "slot", -1);
            if (slot < 0 || slot >= SLOTS || (seen & (1 << slot)) != 0 || SemanticFields.integer(SemanticFields.get(entry, "item"), "count", -1) != 1) return "机架真实槽须唯一且每槽单件";
            seen |= 1 << slot;
        }
        return "";
    }
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return SOURCE; }
    @Override public String sourceProblem(SemanticValue source) { return ""; }
    @Override public String validate(SemanticValue value) {
        return value != null && value.type == SemanticValue.Type.PROPERTIES && value.propertyValues().isEmpty() ? "" : "机架没有专属玩家配置";
    }
    @Override public String validate(SemanticValue value, SemanticValue state) {
        String invalid = validate(value); if (!invalid.isEmpty()) return invalid;
        return CANONICAL.equals(SemanticFields.text(state, "machine")) ? inventoryProblem(SemanticFields.get(state, "inventory")) : "机架配置不属于已核成品";
    }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return validate(value).isEmpty() ? value : null; }
}
