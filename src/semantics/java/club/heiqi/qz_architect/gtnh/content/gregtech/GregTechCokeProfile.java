package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.construction.ConstructionConfig.InitialContents;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 标准焦炉与本地零槽焦炉仓；公共多方块模式/姿态另有所属，coke_fluid是唯一私有存量。 */
public final class GregTechCokeProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:coke", RESOURCE = "coke_fluid", CONTROLLER = "multimachine.cokeoven", HATCH = "hatch.cokeoven";
    public static final GregTechCokeProfile INSTANCE = new GregTechCokeProfile();
    public static final List<String> MODES = Collections.unmodifiableList(Arrays.asList("input", "output_items", "output_fluids"));
    private static final Set<String> SOURCE = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("fluid", "mFluid", "inputMode")));
    private static final Set<String> FLUID_ROOTS = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("fluid", "mFluid")));
    private GregTechCokeProfile() {}
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return SOURCE; }
    @Override public Set<String> resourceKeys() { return Collections.singleton(RESOURCE); }
    @Override public Set<String> resourceSourceFields() { return FLUID_ROOTS; }
    @Override public boolean initialResource(String key, InitialContents contents) { return contents.fluids; }
    public static SemanticValue values(int mode) { return SemanticValue.properties(SemanticValue.property("input_mode", SemanticValue.text(MODES.get(mode)))); }
    public static int mode(SemanticValue value) { return MODES.indexOf(SemanticFields.text(value, "input_mode")); }
    @Override public String sourceProblem(SemanticValue source) {
        if (source == null) return ""; if (source.type != SemanticValue.Type.PROPERTIES) return "焦炉来源须为compound";
        SemanticValue mode = SemanticFields.get(source, "inputMode"); return mode == null || mode.type == SemanticValue.Type.BYTE && mode.bits() >= 0 && mode.bits() <= 2 ? "" : "焦炉仓inputMode须为BYTE0..2";
    }
    @Override public String validate(SemanticValue value) {
        if (value == null || value.type != SemanticValue.Type.PROPERTIES) return "焦炉marker须为compound";
        return value.propertyValues().isEmpty() || value.propertyValues().keySet().equals(Collections.singleton("input_mode")) && mode(value) >= 0 ? "" : "焦炉marker只能表达仓的命名input_mode";
    }
    @Override public String validate(SemanticValue value, SemanticValue state) {
        String invalid = validate(value); if (!invalid.isEmpty()) return invalid;
        String machine = SemanticFields.text(state, "machine"); boolean controller = CONTROLLER.equals(machine);
        if (!controller && !HATCH.equals(machine)) return "焦炉marker仅属于236/237";
        if (controller ? !value.propertyValues().isEmpty() : mode(value) < 0) return "焦炉控制器marker为空，仓须有input_mode";
        SemanticValue inventory = SemanticFields.get(state, "inventory");
        if (inventory != null) {
            if (SemanticFields.integer(inventory, "slots", -1) != (controller ? 2 : 0)) return "焦炉本地库存只接受控制器2槽/仓0槽";
            SemanticValue items = SemanticFields.get(inventory, "items"); if (items == null || items.type != SemanticValue.Type.LIST) return "焦炉库存缺少items";
            for (SemanticValue item : items.list()) { int slot = SemanticFields.integer(item, "slot", -1); if (!controller || slot < 0 || slot > 1) return "焦炉仓不计费远端代理物品"; }
        }
        if (controller && amount(resource(state)) > 64000) return "焦炉控制器正式流体目标超过64000容量";
        return resourceProblem(SemanticFields.get(state, "resources"));
    }
    public static SemanticValue resource(SemanticValue state) { return GregTechMetaResources.resource(state, RESOURCE); }
    public static int amount(SemanticValue value) { return value == null || value.type == SemanticValue.Type.PROPERTIES && value.propertyValues().isEmpty() ? 0 : SemanticFields.integer(value, "amount", -1); }
    public static String storeProblem(SemanticValue value) { return value == null || value.type == SemanticValue.Type.PROPERTIES && value.propertyValues().isEmpty() ? "" : GregTechMetaResources.fluidProblem(value); }
    @Override public String resourceProblem(SemanticValue resources) { return storeProblem(SemanticFields.get(resources, RESOURCE)); }
    public static long delta(SemanticValue target, SemanticValue held) {
        String invalid = storeProblem(target); if (!invalid.isEmpty()) throw new IllegalArgumentException(invalid); invalid = storeProblem(held); if (!invalid.isEmpty()) throw new IllegalArgumentException(invalid);
        int wanted = amount(target), before = amount(held); if (wanted == 0) return 0;
        if (before > 0 && !SemanticFields.without(target, "amount").equals(SemanticFields.without(held, "amount"))) throw new IllegalArgumentException("焦炉完整流体/tag不同，保留已有存量");
        return Math.max(0L, (long) wanted - before);
    }
    public static List<Material> materials(SemanticValue target, SemanticValue held) {
        long missing = delta(target, held); if (missing == 0) return Collections.emptyList();
        try { return Collections.singletonList(GregTechFluidMaterials.material(target, missing)); } catch (IOException invalid) { throw new IllegalArgumentException("焦炉流体材料无法完整编码", invalid); }
    }
    @Override public List<Material> resourceMaterials(SemanticValue resources) { return materials(SemanticFields.get(resources, RESOURCE), null); }
    @Override public SemanticValue transform(SemanticValue values, SpatialTransform transform) { return validate(values).isEmpty() ? values : null; }
}
