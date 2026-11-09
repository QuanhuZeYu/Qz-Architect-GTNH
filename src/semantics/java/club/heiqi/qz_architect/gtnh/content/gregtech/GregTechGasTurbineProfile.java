package club.heiqi.qz_architect.gtnh.content.gregtech;

import static club.heiqi.qz_architect.gtnh.content.gregtech.GregTechInventoryLayout.Role.*;

import java.util.Collections;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 五档燃气轮机资格；库存、EU与唯一燃料罐各沿所属资源合同。 */
public final class GregTechGasTurbineProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:gas_turbine";
    public static final GregTechInventoryLayout LAYOUT = new GregTechInventoryLayout(false, REAL, REAL, DISPLAY);
    public static final int SLOTS = LAYOUT.backingSlots(), CAPACITY = 16000;
    public static final GregTechGasTurbineProfile INSTANCE = new GregTechGasTurbineProfile();
    private GregTechGasTurbineProfile() {}
    public static int tier(int id) { return id >= 1115 && id <= 1119 ? id - 1114 : -1; }
    public static String machine(int id) { int tier = tier(id); return tier < 0 ? null : "basicgenerator.gasturbine.tier.0" + tier; }
    public static int nativeId(String name) {
        for (int id = 1115; id <= 1119; id++) if (machine(id).equals(name)) return id;
        return -1;
    }
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return Collections.emptySet(); }
    @Override public String validate(SemanticValue values) {
        return values != null && values.type == SemanticValue.Type.PROPERTIES && values.propertyValues().isEmpty()
            ? "" : "燃气轮机资格须为空compound";
    }
    @Override public String validate(SemanticValue values, SemanticValue state) {
        String problem = validate(values); if (!problem.isEmpty()) return problem;
        if (nativeId(SemanticFields.text(state, "machine")) < 0) return "燃气轮机资格只属于1115至1119五个固定成品";
        problem = LAYOUT.problem(SemanticFields.get(state, "inventory"),
            "燃气轮机须保持三槽原下标", "燃气轮机只允许0和1为实物槽，2为显示槽且实物槽不能重复", "");
        if (!problem.isEmpty()) return problem;
        SemanticValue resources = SemanticFields.get(state, "resources");
        if (resources != null && resources.type != SemanticValue.Type.PROPERTIES) return "燃气轮机资源须为compound";
        SemanticValue energy = SemanticFields.get(resources, "stored_energy"), steam = SemanticFields.get(resources, "stored_steam");
        if (energy != null && (energy.type != SemanticValue.Type.LONG || energy.bits() < 0)) return "燃气轮机EU须为非负LONG";
        if (steam != null && (steam.type != SemanticValue.Type.LONG || steam.bits() != 0)) return "燃气轮机不承担蒸汽";
        return resourceProblem(resources);
    }
    @Override public String resourceProblem(SemanticValue resources) {
        SemanticValue fluids = SemanticFields.get(resources, "fluids");
        String problem = GregTechMetaResources.fluidsProblem(fluids); if (!problem.isEmpty()) return problem;
        if (fluids != null) for (String key : fluids.propertyValues().keySet()) {
            if (!key.equals("input")) return "燃气轮机只声明input燃料罐";
            if (SemanticFields.integer(SemanticFields.get(fluids, key), "amount", -1) > CAPACITY) return "燃气轮机目标燃料超过16000容量";
        }
        return "";
    }
    @Override public SemanticValue transform(SemanticValue values, SpatialTransform transform) { return validate(values).isEmpty() ? values : null; }
}
