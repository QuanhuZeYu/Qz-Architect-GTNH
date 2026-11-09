package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Collections;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** MagLev 只声明零槽主体资格；玩家连接和覆盖范围由原生 tick 重建，储能归既有 EU Store。 */
public final class GregTechMagLevPylonProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:maglev_pylon";
    public static final GregTechMagLevPylonProfile INSTANCE = new GregTechMagLevPylonProfile();
    private GregTechMagLevPylonProfile() {}

    public static int tier(int id) {
        switch (id) {
            case 29990: return 2; case 29991: return 3; case 29992: return 4;
            default: return -1;
        }
    }
    public static String machine(int id) {
        int tier = tier(id); return tier < 0 ? null : "basicmachine.maglev.tier.0" + tier;
    }
    public static int nativeId(String machine) {
        for (int id = 29990; id <= 29992; id++) if (machine(id).equals(machine)) return id;
        return -1;
    }
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return Collections.emptySet(); }
    @Override public String validate(SemanticValue values) {
        return values != null && values.type == SemanticValue.Type.PROPERTIES && values.propertyValues().isEmpty()
            ? "" : "MagLev 资格 marker 须为空 compound";
    }
    @Override public String validate(SemanticValue values, SemanticValue state) {
        String invalid = validate(values); if (!invalid.isEmpty()) return invalid;
        if (nativeId(SemanticFields.text(state, "machine")) < 0) return "MagLev marker 只属于三个固定成品";
        invalid = GregTechInventoryLayout.emptyProblem(SemanticFields.get(state, "inventory"), "MagLev 只能声明零槽空库存，零槽不能承担真实物品");
        if (!invalid.isEmpty()) return invalid;
        return GregTechMetaResources.pureElectricProblem(SemanticFields.get(state, "resources"),
            "MagLev 资源须为 compound", "MagLev 不承担蒸汽资源", "MagLev 不承担流体身份");
    }
    @Override public SemanticValue transform(SemanticValue values, SpatialTransform transform) { return validate(values).isEmpty() ? values : null; }
}
