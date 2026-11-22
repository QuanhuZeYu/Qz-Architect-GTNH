package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 转子组件只承担空机的局部构型。专用承载位不属于通用库存或可消费材料。 */
public final class GregTechRotorAssemblyProfile implements GregTechInvariantProfile {
    public static final String ID = "gregtech:rotor_assembly", MACHINE = "hatch.turbine";
    public static final int NATIVE_ID = 30010, TIER = 8;
    public static final GregTechRotorAssemblyProfile INSTANCE = new GregTechRotorAssemblyProfile();
    private static final Set<String> ROOTS = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("mUsingAnimation", "mHasController")));

    private GregTechRotorAssemblyProfile() {}

    public static SemanticValue values(boolean animated) {
        return SemanticValue.properties(SemanticValue.property("animation_enabled", SemanticValue.bool(animated)));
    }
    public static SemanticValue defaults() { return values(true); }
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return ROOTS; }
    @Override public String validate(SemanticValue values) {
        SemanticValue animated = SemanticFields.get(values, "animation_enabled");
        return values != null && values.type == SemanticValue.Type.PROPERTIES && values.propertyValues().size() == 1
            && animated != null && animated.type == SemanticValue.Type.BOOLEAN ? "" : "转子组件配置须为唯一的 BOOLEAN animation_enabled";
    }
    @Override public String validate(SemanticValue values, SemanticValue state) {
        String invalid = validate(values);
        if (!invalid.isEmpty()) return invalid;
        if (!MACHINE.equals(SemanticFields.text(state, "machine"))) return "转子组件配置只属于精确成品";
        if (!Arrays.asList("north", "south", "west", "east").contains(SemanticFields.text(state, "facing")))
            return "转子组件的前向只允许水平四向";
        invalid = inventoryProblem(SemanticFields.get(state, "inventory"));
        if (!invalid.isEmpty()) return invalid;
        SemanticValue resources = SemanticFields.get(state, "resources");
        invalid = GregTechMetaResources.pureElectricProblem(resources, "转子组件资源须为 compound", "转子组件不存蒸汽", "转子组件不存流体");
        if (!invalid.isEmpty()) return invalid;
        SemanticValue energy = SemanticFields.get(resources, "stored_energy");
        return energy == null || energy.type == SemanticValue.Type.LONG && energy.bits() == 0 ? "" : "转子组件不存 EU";
    }
    public static String inventoryProblem(SemanticValue inventory) {
        return GregTechInventoryLayout.emptyProblem(inventory, "转子组件没有普通物品槽；请先用原生扳手取出转子");
    }
}
