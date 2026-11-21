package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 补给周期属于本仓，父控制器及其转子不属于补给仓库存。 */
public final class GregTechTurbineHousingProfile implements GregTechInvariantProfile {
    public static final String ID = "gregtech:turbine_housing", MACHINE = "hatch.turbine.input.tier.00";
    public static final int NATIVE_ID = 31025, TIER = 8, REAL_SLOTS = 81, BACKING_SLOTS = 82, DEFAULT_TICKS = 1200;
    public static final GregTechTurbineHousingProfile INSTANCE = new GregTechTurbineHousingProfile();
    private static final Set<String> FIELDS = fields("refresh_ticks", "descending");
    private static final Set<String> ROOTS = fields("mRefreshTime", "mDescending", "disableSort", "disableFilter", "disableLimited", "migrationCircuitSlot", "recipeMap");
    private GregTechTurbineHousingProfile() {}

    public static SemanticValue defaults() { return values(DEFAULT_TICKS, true); }
    public static boolean safePeriod(long ticks) { return ticks > 0 && ticks <= DEFAULT_TICKS; }
    public static SemanticValue values(int ticks, boolean descending) {
        return SemanticValue.properties(SemanticValue.property("refresh_ticks", SemanticValue.intValue(ticks)),
            SemanticValue.property("descending", SemanticValue.bool(descending)));
    }

    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return ROOTS; }
    @Override public String validate(SemanticValue values) {
        if (values == null || values.type != SemanticValue.Type.PROPERTIES || !FIELDS.equals(values.propertyValues().keySet()))
            return "涡轮补给配置需要 refresh_ticks 和 descending";
        SemanticValue ticks = SemanticFields.get(values, "refresh_ticks");
        if (ticks.type != SemanticValue.Type.INT || !safePeriod(ticks.bits())) return "补给刷新周期须为 1 至 1200 tick";
        return SemanticFields.get(values, "descending").type == SemanticValue.Type.BOOLEAN ? "" : "补给周期递减方向须为 BOOLEAN";
    }
    @Override public String validate(SemanticValue values, SemanticValue state) {
        String invalid = validate(values);
        if (!invalid.isEmpty()) return invalid;
        if (!MACHINE.equals(SemanticFields.text(state, "machine"))) return "补给配置只属于精确涡轮补给仓";
        invalid = inventoryProblem(SemanticFields.get(state, "inventory"));
        if (!invalid.isEmpty()) return invalid;
        SemanticValue resources = SemanticFields.get(state, "resources");
        invalid = GregTechMetaResources.pureElectricProblem(resources, "补给仓资源须为 compound", "补给仓不存蒸汽", "补给仓不存流体");
        if (!invalid.isEmpty()) return invalid;
        SemanticValue energy = SemanticFields.get(resources, "stored_energy");
        return energy == null || energy.type == SemanticValue.Type.LONG && energy.bits() == 0 ? "" : "补给仓不存 EU";
    }

    public static String inventoryProblem(SemanticValue inventory) {
        String invalid = GregTechInventoryLayout.problem(inventory, BACKING_SLOTS, slot -> slot >= 0 && slot < REAL_SLOTS,
            "涡轮补给仓库存须保持 82 个原生槽位", "涡轮补给仓只允许不重复的 0–80 实物位，禁用电路位不收料");
        if (!invalid.isEmpty() || inventory == null) return invalid;
        // 原生排序会填补空洞，工具转子不可堆叠。稳定槽目标必须按顺序占用从槽0开始的连续前缀。
        int expected = 0;
        for (SemanticValue entry : SemanticFields.get(inventory, "items").list()) {
            if (SemanticFields.integer(entry, "slot", -1) != expected++) return "涡轮补给仓库存须按顺序从槽 0 连续排列";
            if (SemanticFields.integer(SemanticFields.get(entry, "item"), "count", 0) != 1) return "每个涡轮补给实物位只接受一件原生转子";
        }
        return "";
    }
    private static Set<String> fields(String... names) {
        return Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(names)));
    }
}
