package club.heiqi.qz_architect.gtnh.content.enderio.machine;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.ContentSemantics;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 单格机器只声明成品及可设置的控制量；库存、升级、耗材和运行进度不是机器配置。 */
public enum MachineSemantics implements ContentSemantics.Capability {
    ALLOY("EnderIO:blockAlloySmelter", "alloy_mode"),
    SAG("EnderIO:blockSagMill"),
    PAINTER("EnderIO:blockPainter"),
    VAT("EnderIO:blockVat"),
    SLICE("EnderIO:blockSliceAndSplice"),
    SOUL("EnderIO:blockSoulBinder"),
    CRAFTER("EnderIO:blockCrafter", "buffer_stacks"),
    FARM("EnderIO:blockFarmStation", "supply_locks"),
    STIRLING("EnderIO:blockStirlingGenerator"),
    COMBUSTION("EnderIO:blockCombustionGenerator"),
    ZOMBIE("EnderIO:blockZombieGenerator"),
    FRANKENZOMBIE("EnderIO:blockFrankenzombieGenerator"),
    ENDER("EnderIO:blockEnderGenerator"),
    MONITOR("EnderIO:blockPowerMonitor", "engine_control", "start_level", "stop_level"),
    TANK("EnderIO:blockTank", "variant", "void_mode"),
    BUFFER("EnderIO:blockBuffer", "variant", "max_input", "max_output"),
    JOE("EnderIO:blockKillerJoe"),
    ATTRACTOR("EnderIO:blockAttractor"),
    AVERSION("EnderIO:blockSpawnGuard"),
    EXPERIENCE("EnderIO:blockExperienceObelisk"),
    WEATHER("EnderIO:blockWeatherObelisk", "launch_on_redstone"),
    INHIBITOR("EnderIO:blockInhibitorObelisk");

    public static final String PROVIDER = "qz:enderio";
    public static final List<String> QUADRANTS = Collections.unmodifiableList(
        Arrays.asList("south_west", "south_east", "north_west", "north_east"));
    private static final Map<String, MachineSemantics> BY_IDENTITY;

    static {
        Map<String, MachineSemantics> names = new LinkedHashMap<>();
        for (MachineSemantics machine : values()) {
            names.put(machine.identity, machine);
        }
        BY_IDENTITY = Collections.unmodifiableMap(names);
    }

    public final String identity;
    private final Set<String> fields;

    MachineSemantics(String identity, String... settings) {
        this.identity = identity;
        Set<String> keys = new LinkedHashSet<>(Arrays.asList(
            "block_entity", "semantic_complete", "up", "facing", "io", "redstone"));
        Collections.addAll(keys, settings);
        fields = Collections.unmodifiableSet(keys);
    }

    public static Set<String> identities() {
        return BY_IDENTITY.keySet();
    }

    public static void install() {
        for (MachineSemantics machine : values()) {
            ContentSemantics.register(machine.identity, PROVIDER, null, machine);
        }
    }

    public static String problem(String identity, SemanticValue state) {
        MachineSemantics machine = BY_IDENTITY.get(identity);
        if (machine == null) {
            return "未知的 Ender IO 机型";
        }
        String gap = SemanticFields.text(state, "semantic_gap");
        if (gap != null && !gap.isEmpty()) {
            return gap;
        }
        if (!SemanticFields.flag(state, "block_entity") || !SemanticFields.flag(state, "semantic_complete")
            || !machine.fields.equals(state.propertyValues().keySet())) {
            return "Ender IO 机器配置缺失或包含未声明字段：" + identity;
        }
        String problem = MachineControls.problem(state);
        if (!problem.isEmpty()) {
            return problem;
        }
        SemanticValue io = SemanticFields.get(state, "io");
        for (String face : MachineControls.FACES) {
            if (!machine.accepts(SemanticFields.text(io, face))) {
                return "Ender IO 机型不支持该面模式：" + identity + " / " + face;
            }
        }
        return machine.validSettings(state) ? "" : "Ender IO 机型专用配置无效：" + identity;
    }

    private boolean accepts(String mode) {
        switch (this) {
            case MONITOR:
                return "NONE".equals(mode);
            case COMBUSTION:
            case ZOMBIE:
            case FRANKENZOMBIE:
            case ENDER:
                return !"PUSH".equals(mode) && !"PUSH_PULL".equals(mode);
            default:
                return true;
        }
    }

    private boolean validSettings(SemanticValue state) {
        switch (this) {
            case ALLOY:
                return Arrays.asList("ALL", "ALLOY", "FURNACE").contains(SemanticFields.text(state, "alloy_mode"));
            case TANK:
                return Arrays.asList("STANDARD", "ENHANCED").contains(SemanticFields.text(state, "variant"))
                    && Arrays.asList("ALWAYS", "IF_NOT_CONTAINER", "NEVER").contains(SemanticFields.text(state, "void_mode"));
            case BUFFER:
                return Arrays.asList("ITEM", "POWER", "OMNI").contains(SemanticFields.text(state, "variant"))
                    && SemanticFields.integer(state, "max_input", -1) >= 0
                    && SemanticFields.integer(state, "max_output", -1) >= 0;
            case WEATHER:
                return isBoolean(state, "launch_on_redstone");
            case CRAFTER:
                return isBoolean(state, "buffer_stacks");
            case MONITOR:
                // 原生允许独立设置启停阈值；相等或反向也要无损保留。
                return isBoolean(state, "engine_control") && level(state, "start_level") && level(state, "stop_level");
            case FARM:
                SemanticValue locks = SemanticFields.get(state, "supply_locks");
                if (locks.type != SemanticValue.Type.PROPERTIES || locks.propertyValues().size() != QUADRANTS.size()) {
                    return false;
                }
                for (String quadrant : QUADRANTS) {
                    if (!isBoolean(locks, quadrant)) {
                        return false;
                    }
                }
                return true;
            default:
                return true;
        }
    }

    private static boolean isBoolean(SemanticValue state, String key) {
        SemanticValue value = SemanticFields.get(state, key);
        return value != null && value.type == SemanticValue.Type.BOOLEAN;
    }

    private static boolean level(SemanticValue state, String key) {
        SemanticValue value = SemanticFields.get(state, key);
        if (value.type != SemanticValue.Type.FLOAT) {
            return false;
        }
        float level = Float.intBitsToFloat((int) value.bits());
        return level >= 0 && level <= 1;
    }

    @Override
    public long interpretationWorkspaceBytes(ContentSemantics context, ContentRecord record) {
        return maximumInterpretationBytes();
    }

    @Override
    public Interpretation interpret(ContentRecord record) throws IOException {
        SemanticValue state = record.value;
        String problem = problem(record.contract, state);
        String variant = SemanticFields.text(state, "variant");
        String product = variant == null ? identity : identity + "/" + variant;
        List<Material> materials = problem.isEmpty()
            ? Collections.singletonList(new Material(product, 0, 1)) : Collections.emptyList();
        return new Interpretation(identity, state, true, materials, Collections.emptyList(), null, null, false,
            problem, state, new int[] { 1, 2, 3 }, ContentSemantics.components(record), SemanticValue.properties(),
            problem.isEmpty());
    }

    @Override
    public SemanticValue transform(String identity, SemanticValue state, SpatialTransform transform) {
        if (!problem(identity, state).isEmpty()) {
            return state;
        }
        SemanticValue oriented = MachineControls.transform(state, transform);
        if (this != FARM || oriented == null || transform.isTranslation()) {
            return oriented;
        }
        return rotateLocks(state, oriented, transform);
    }

    @Override
    public SemanticValue fitOrientation(ContentSemantics context, String identity, SemanticValue source,
        SpatialTransform transform, SemanticValue exact) {
        if (!problem(identity, source).isEmpty() || (exact == null && this != FARM)) {
            return null;
        }
        SemanticValue upright = MachineControls.fitUpright(source, transform, exact);
        if (this != FARM || upright == null) {
            return upright;
        }
        return rotateLocks(source, upright, transform.uprightOrientation());
    }

    private static SemanticValue rotateLocks(SemanticValue state, SemanticValue oriented, SpatialTransform transform) {
        // 农场按世界象限选供给槽；倾斜后无水平象限，交回核心保留局部基。
        SemanticValue locks = SemanticFields.get(state, "supply_locks");
        Map<String, SemanticValue> moved = new TreeMap<>();
        for (String quadrant : QUADRANTS) {
            double[] vector = transform.direction(quadrant.endsWith("west") ? -1 : 1, 0,
                quadrant.startsWith("north") ? -1 : 1);
            if (vector[1] != 0) {
                return null;
            }
            String target = (vector[2] < 0 ? "north_" : "south_") + (vector[0] < 0 ? "west" : "east");
            moved.put(target, SemanticFields.get(locks, quadrant));
        }
        return SemanticFields.with(oriented, "supply_locks", SemanticFields.value(moved));
    }
}
