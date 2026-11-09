package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 大气净化器只配置转子保护；传送带、转子与滤芯归普通实物库存。 */
public final class GregTechAtmosphericReconditionerProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gtpp:atmospheric_reconditioner";
    public static final int FIRST_ID = 758, LAST_ID = 766, SLOTS = 9;
    public static final GregTechAtmosphericReconditionerProfile INSTANCE = new GregTechAtmosphericReconditionerProfile();
    private static final Set<String> SOURCE = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("mSaveRotor", "mOptimalAirFlow")));
    private GregTechAtmosphericReconditionerProfile() {}
    public static int tier(int id) { return id >= FIRST_ID && id <= LAST_ID ? id - FIRST_ID + 1 : -1; }
    public static String machine(int id) {
        int tier = tier(id); return tier < 0 ? "" : "pollutioncleaner." + (tier < 9 ? "0" : "") + (tier + 1) + ".tier.single";
    }
    public static int nativeId(String machine) {
        for (int id = FIRST_ID; id <= LAST_ID; id++) if (machine(id).equals(machine)) return id;
        return -1;
    }
    public static int metadata(int id) { int tier = tier(id); return tier < 0 ? -1 : 1 + (tier - 1) / 4; }
    @Override public Set<String> sourceFields() { return SOURCE; }
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public String validate(SemanticValue values) {
        if (values == null || values.type != SemanticValue.Type.PROPERTIES || values.propertyValues().size() != 1)
            return "大气净化器配置须仅含save_rotor";
        SemanticValue value = SemanticFields.get(values, "save_rotor");
        return value != null && value.type == SemanticValue.Type.BYTE && (value.bits() == 0 || value.bits() == 1)
            ? "" : "大气净化器save_rotor须为布尔BYTE";
    }
    @Override public String validate(SemanticValue values, SemanticValue state) {
        String problem = validate(values); if (!problem.isEmpty()) return problem;
        if (nativeId(SemanticFields.text(state, "machine")) < 0) return "大气净化器资格只属于固定九种成品";
        problem = GregTechInventoryLayout.problem(SemanticFields.get(state, "inventory"), SLOTS,
            slot -> slot > 0 && slot < SLOTS && slot != 2 && slot != 4 && slot != 8,
            "大气净化器须保持九槽原下标", "大气净化器显示、电路与保留槽不属于实物库存");
        if (!problem.isEmpty()) return problem;
        SemanticValue inventory = SemanticFields.get(state, "inventory");
        if (inventory != null) for (SemanticValue entry : SemanticFields.get(inventory, "items").list()) {
            if (SemanticFields.integer(SemanticFields.get(entry, "item"), "count", -1) != 1)
                return "大气净化器所有实物槽均须为单件物品";
        }
        return GregTechMetaResources.pureElectricProblem(SemanticFields.get(state, "resources"),
            "大气净化器资源须为compound", "大气净化器不接纳蒸汽", "大气净化器没有流体库存");
    }
    @Override public SemanticValue transform(SemanticValue values, SpatialTransform transform) { return validate(values).isEmpty() ? values : null; }
}
