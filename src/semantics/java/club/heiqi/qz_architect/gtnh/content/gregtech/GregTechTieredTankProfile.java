package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Collections;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 四个TieredTank的固有等级；mFluid沿共用单罐资源与contents.fluids，容器沿Host库存。 */
public final class GregTechTieredTankProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:tiered_tank";
    public static final GregTechTieredTankProfile INSTANCE = new GregTechTieredTankProfile();
    private GregTechTieredTankProfile() {}
    public static int tier(int id) { return id >= 817 && id <= 820 ? id - 817 : -1; }
    public static int capacity(int id) { int tier = tier(id); return tier < 0 ? -1 : 32000 << tier; }
    public static String machine(int id) { int tier = tier(id); return tier < 0 ? null : "fluidtank.tier.0" + tier; }
    public static int nativeId(String machine) { for (int id = 817; id <= 820; id++) if (machine(id).equals(machine)) return id; return -1; }
    public static SemanticValue values(int id) { return SemanticValue.properties(SemanticValue.property("tier", SemanticValue.intValue(tier(id)))); }
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return Collections.singleton("mFluid"); }
    @Override public Set<String> resourceSourceFields() { return Collections.singleton("mFluid"); }
    @Override public String sourceProblem(SemanticValue source) {
        if (source == null) return ""; if (source.type != SemanticValue.Type.PROPERTIES) return "TieredTank来源须为compound";
        SemanticValue fluid = SemanticFields.get(source, "mFluid"); return fluid == null ? "" : GregTechMetaResources.legacyFluidProblem(fluid);
    }
    @Override public String validate(SemanticValue value) {
        SemanticValue tier = SemanticFields.get(value, "tier");
        return value != null && value.type == SemanticValue.Type.PROPERTIES && value.propertyValues().keySet().equals(Collections.singleton("tier")) && tier != null && tier.type == SemanticValue.Type.INT && tier.bits() >= 0 && tier.bits() <= 3 ? "" : "TieredTank需要tier=0..3的INT固有等级";
    }
    @Override public String validate(SemanticValue value, SemanticValue state) {
        String invalid = validate(value); if (!invalid.isEmpty()) return invalid;
        int id = nativeId(SemanticFields.text(state, "machine")); if (id < 0 || !values(id).equals(value)) return "TieredTank等级与machine身份不符";
        SemanticValue inventory = SemanticFields.get(state, "inventory"); if (inventory == null) return "";
        if (SemanticFields.integer(inventory, "slots", -1) != 3) return "TieredTank容器库存须为三个原生槽位";
        SemanticValue items = SemanticFields.get(inventory, "items"); if (items == null || items.type != SemanticValue.Type.LIST) return "TieredTank库存缺少items";
        for (SemanticValue entry : items.list()) { int slot = SemanticFields.integer(entry, "slot", -1); if (slot < 0 || slot > 1) return "TieredTank显示位2不属于真实容器库存"; }
        return "";
    }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return validate(value).isEmpty() ? value : null; }
}
