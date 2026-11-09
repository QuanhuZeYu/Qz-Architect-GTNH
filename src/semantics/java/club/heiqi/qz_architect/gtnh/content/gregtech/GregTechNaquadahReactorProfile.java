package club.heiqi.qz_architect.gtnh.content.gregtech;

import static club.heiqi.qz_architect.gtnh.content.gregtech.GregTechInventoryLayout.Role.*;

import java.util.Collections;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 五型固体硅岩反应堆的完整主体资格；燃料、产物和EU分别沿已有库存与能源合同。 */
public final class GregTechNaquadahReactorProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:naquadah_reactor";
    public static final GregTechInventoryLayout LAYOUT = new GregTechInventoryLayout(false, REAL, REAL, DISPLAY);
    public static final int SLOTS = LAYOUT.backingSlots();
    public static final GregTechNaquadahReactorProfile INSTANCE = new GregTechNaquadahReactorProfile();
    private GregTechNaquadahReactorProfile() {}
    public static int tier(int id) {
        switch (id) {
            case 1190: return 4; case 1191: return 5; case 1192: return 6;
            case 1188: return 7; case 1189: return 8;
            default: return -1;
        }
    }
    public static String machine(int id) {
        int tier = tier(id); return tier < 0 ? null : "basicgenerator.naquadah.tier.0" + tier;
    }
    public static int nativeId(String machine) {
        for (int id = 1188; id <= 1192; id++) if (machine(id).equals(machine)) return id;
        return -1;
    }
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return Collections.emptySet(); }
    @Override public String validate(SemanticValue values) {
        return values != null && values.type == SemanticValue.Type.PROPERTIES && values.propertyValues().isEmpty()
            ? "" : "硅岩反应堆资格须为空compound";
    }
    @Override public String validate(SemanticValue values, SemanticValue state) {
        String problem = validate(values); if (!problem.isEmpty()) return problem;
        if (nativeId(SemanticFields.text(state, "machine")) < 0) return "硅岩反应堆资格只属于五个固定成品";
        problem = LAYOUT.problem(SemanticFields.get(state, "inventory"),
            "硅岩反应堆须保持三槽原下标", "硅岩反应堆只允许0和1为实物槽，2为显示槽且实物槽不能重复", "");
        if (!problem.isEmpty()) return problem;
        return GregTechMetaResources.pureElectricProblem(SemanticFields.get(state, "resources"),
            "硅岩反应堆资源须为compound", "固体硅岩反应堆不承担蒸汽", "固体硅岩反应堆不承担流体燃料");
    }
    @Override public SemanticValue transform(SemanticValue values, SpatialTransform transform) { return validate(values).isEmpty() ? values : null; }
}
