package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Collections;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 锁定流体是成品固有身份；真实持液归资源，容器归宿主库存。 */
public final class GregTechLockedFluidHatchProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:locked_fluid_hatch";
    public static final GregTechLockedFluidHatchProfile INSTANCE = new GregTechLockedFluidHatchProfile();
    private GregTechLockedFluidHatchProfile() {}
    public static String fluid(int id) { return id == 967 ? "cryotheum" : id == 968 ? "pyrotheum" : id == 31040 ? "steam" : null; }
    public static int tier(int id) { return id == 967 || id == 968 ? 5 : id == 31040 ? 0 : -1; }
    public static int capacity(int id) { return id == 967 || id == 968 ? 128000 : id == 31040 ? 64000 : -1; }
    public static String machine(int id) { String fluid = fluid(id); return fluid == null ? null : "hatch." + fluid + ".input.tier.00"; }
    public static int nativeId(String machine) { for (int id : new int[] {967, 968, 31040}) if (machine(id).equals(machine)) return id; return -1; }
    public static SemanticValue values(int id) {
        if (fluid(id) == null) throw new IllegalArgumentException("锁定流体仓ID不属于固定三型");
        return SemanticValue.properties(SemanticValue.property("locked_fluid", SemanticValue.text(fluid(id))),
            SemanticValue.property("capacity", SemanticValue.intValue(capacity(id))), SemanticValue.property("tier", SemanticValue.intValue(tier(id))));
    }
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return Collections.emptySet(); }
    @Override public Set<String> resourceSourceFields() { return Collections.singleton("mFluid"); }
    @Override public String validate(SemanticValue value) {
        for (int id : new int[] {967, 968, 31040}) if (values(id).equals(value)) return "";
        return "锁定流体仓需要固定三型的locked_fluid、capacity与tier固有身份";
    }
    @Override public String validate(SemanticValue value, SemanticValue state) {
        String invalid = validate(value); if (!invalid.isEmpty()) return invalid;
        int id = nativeId(SemanticFields.text(state, "machine"));
        if (id < 0 || !values(id).equals(value)) return "锁定流体仓固有身份与machine不符";
        SemanticValue inventory = SemanticFields.get(state, "inventory"); if (inventory == null) return "";
        if (SemanticFields.integer(inventory, "slots", -1) != 3) return "锁定流体仓容器库存须为三个原生槽位";
        SemanticValue items = SemanticFields.get(inventory, "items");
        if (items == null || items.type != SemanticValue.Type.LIST) return "锁定流体仓库存缺少items";
        for (SemanticValue entry : items.list()) { int slot = SemanticFields.integer(entry, "slot", -1); if (slot < 0 || slot > 1) return "锁定流体仓显示位2不属于实物库存"; }
        return "";
    }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return validate(value).isEmpty() ? value : null; }
}
