package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Collections;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 驱怪器只声明零槽电气主体资格；范围和powered由原生tick派生，储能归既有EU Store。 */
public final class GregTechMonsterRepellentProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:monster_repellent";
    public static final GregTechMonsterRepellentProfile INSTANCE = new GregTechMonsterRepellentProfile();
    private GregTechMonsterRepellentProfile() {}
    public static int tier(int id) {
        switch (id) {
            case 1146: return 1; case 1147: return 2; case 1148: return 3; case 1149: return 4;
            case 1150: return 5; case 1135: return 6; case 1136: return 7; case 1137: return 8;
            default: return -1;
        }
    }
    public static String machine(int id) { int tier = tier(id); return tier < 0 ? null : "basicmachine.mobrep.tier.0" + tier; }
    public static int nativeId(String machine) {
        for (int id : new int[] {1146, 1147, 1148, 1149, 1150, 1135, 1136, 1137}) if (machine(id).equals(machine)) return id;
        return -1;
    }
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return Collections.emptySet(); }
    @Override public String validate(SemanticValue values) {
        return values != null && values.type == SemanticValue.Type.PROPERTIES && values.propertyValues().isEmpty() ? "" : "驱怪器资格marker须为空compound";
    }
    @Override public String validate(SemanticValue values, SemanticValue state) {
        String invalid = validate(values); if (!invalid.isEmpty()) return invalid;
        if (nativeId(SemanticFields.text(state, "machine")) < 0) return "驱怪器marker只属于八个固定成品";
        SemanticValue inventory = SemanticFields.get(state, "inventory");
        if (inventory != null) {
            if (inventory.type != SemanticValue.Type.PROPERTIES || SemanticFields.integer(inventory, "slots", -1) != 0) return "驱怪器只能声明零槽库存";
            SemanticValue items = SemanticFields.get(inventory, "items");
            if (items == null || items.type != SemanticValue.Type.LIST || !items.list().isEmpty()) return "驱怪器零槽不能承担真实物品";
        }
        SemanticValue resources = SemanticFields.get(state, "resources");
        if (resources == null) return "";
        if (resources.type != SemanticValue.Type.PROPERTIES) return "驱怪器资源须为compound";
        SemanticValue steam = SemanticFields.get(resources, "stored_steam");
        if (steam != null && (steam.type != SemanticValue.Type.LONG || steam.bits() != 0)) return "驱怪器不承担蒸汽资源";
        SemanticValue fluids = SemanticFields.get(resources, "fluids");
        return fluids == null || fluids.type == SemanticValue.Type.PROPERTIES && fluids.propertyValues().isEmpty() ? "" : "驱怪器不承担流体身份";
    }
    @Override public SemanticValue transform(SemanticValue values, SpatialTransform transform) { return validate(values).isEmpty() ? values : null; }
}
