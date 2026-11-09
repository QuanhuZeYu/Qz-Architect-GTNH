package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Collections;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 魔法吸能器的用户范围等级；水晶订阅、可用源与发电显示由原生生命周期重建。 */
public final class GregTechMagicalAbsorberProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:magical_absorber";
    public static final int SLOTS = 3;
    public static final GregTechMagicalAbsorberProfile INSTANCE = new GregTechMagicalAbsorberProfile();
    private GregTechMagicalAbsorberProfile() {}
    public static int tier(int id) { return id >= 1127 && id <= 1130 ? id - 1126 : -1; }
    public static String machine(int id) {
        int tier = tier(id);
        return tier < 0 ? null : "basicgenerator.magicenergyabsorber.tier.0" + tier;
    }
    public static int nativeId(String machine) {
        for (int id = 1127; id <= 1130; id++) if (machine(id).equals(machine)) return id;
        return -1;
    }
    public static SemanticValue values(int tier) { return SemanticValue.properties(SemanticValue.property("range_tier", SemanticValue.intValue(tier))); }
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return Collections.singleton("mMagicalEnergyBBTier"); }
    @Override public String validate(SemanticValue values) {
        if (values == null || values.type != SemanticValue.Type.PROPERTIES || values.propertyValues().size() != 1)
            return "魔法吸能器须且仅须声明range_tier";
        SemanticValue tier = SemanticFields.get(values, "range_tier");
        return tier != null && tier.type == SemanticValue.Type.INT && tier.bits() >= 0 && tier.bits() <= 6
            ? "" : "魔法吸能器范围等级须为0至6的INT";
    }
    @Override public String validate(SemanticValue values, SemanticValue state) {
        String problem = validate(values); if (!problem.isEmpty()) return problem;
        int tier = tier(nativeId(SemanticFields.text(state, "machine")));
        if (tier < 0 || SemanticFields.integer(values, "range_tier", -1) > tier + 2)
            return "魔法吸能器范围等级超出所属固定成品上限";
        SemanticValue inventory = SemanticFields.get(state, "inventory");
        if (inventory != null) {
            SemanticValue slots = SemanticFields.get(inventory, "slots"), items = SemanticFields.get(inventory, "items");
            if (inventory.type != SemanticValue.Type.PROPERTIES || slots == null || slots.type != SemanticValue.Type.INT
                || slots.bits() != SLOTS || items == null || items.type != SemanticValue.Type.LIST)
                return "魔法吸能器须保留三槽原下标";
            for (SemanticValue entry : items.list()) {
                SemanticValue slot = SemanticFields.get(entry, "slot");
                if (slot == null || slot.type != SemanticValue.Type.INT || slot.bits() < 0 || slot.bits() >= 2)
                    return "魔法吸能器仅0和1为实物槽；2为发电显示";
            }
        }
        return GregTechMetaResources.pureElectricProblem(SemanticFields.get(state, "resources"),
            "魔法吸能器资源须为compound", "魔法吸能器不承担蒸汽", "魔法吸能器没有可接纳的流体燃料");
    }
    @Override public SemanticValue transform(SemanticValue values, SpatialTransform transform) { return validate(values).isEmpty() ? values : null; }
}
