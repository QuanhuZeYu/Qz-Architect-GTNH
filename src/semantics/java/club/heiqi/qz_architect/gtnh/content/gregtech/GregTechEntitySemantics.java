package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.ContentSemantics;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.EntityPose;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 点燃后的消耗品与控制器派生实体共用姿态语义，生命周期和安装资格分别解释。 */
public final class GregTechEntitySemantics implements ContentSemantics.Capability {
    private static final java.util.regex.Pattern IGNITER_PATTERN =
        java.util.regex.Pattern.compile("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");
    public static final String POWDER = "gregtech:powder_barrel_primed", DRONE = "gregtech:drone";
    public static final String PROVIDER = "qz:gregtech-entity";
    public static final int MAX_WAYPOINTS = 4096;
    private GregTechEntitySemantics() {}

    public static void install() {
        GregTechEntitySemantics capability = new GregTechEntitySemantics();
        ContentSemantics.register(POWDER, PROVIDER, null, capability);
        ContentSemantics.register(DRONE, PROVIDER, null, capability);
    }

    @Override public long maximumInterpretationBytes() { return 4L * 1024 * 1024; }

    /**
     * 完整调用只操作自身树：每个航点读/写三个DOUBLE、三个double[3]和一个三值列表；
     * 航点集合与根字段均浅拷贝，输入、输出及中间容器随资料线性增长，归 Core 的8P包络。
     * 固定部分至多为记录姿态、目标姿态和盘旋姿态，单姿态四个三值向量；
     * 另有速度、四个控制器向量及校验数组，沿 Core 既有64KiB固定项，无按最大航点数预分配。
     * 原4MiB maximum继续用于未细化的跨能力路径。
     */
    @Override public long interpretationWorkspaceBytes(ContentSemantics context, ContentRecord record) {
        return ContentSemantics.Capability.super.maximumInterpretationBytes();
    }

    @Override public Interpretation interpret(ContentRecord record) throws IOException {
        SemanticValue state = SemanticFields.get(record.value, "data");
        if (state == null) state = record.value;
        if (state.type != SemanticValue.Type.PROPERTIES) throw new IOException("GT实体正式状态需要properties");
        state = SemanticFields.with(SemanticFields.without(state, "source"), "pose", EntityPose.fromRecord(record.value));
        String problem = problem(record.contract, state);
        // 单项拒绝随本次解释状态传给变换，避免坏字段再次解析后升级为来源故障。
        if (!problem.isEmpty()) state = SemanticFields.with(state, "semantic_gap", SemanticValue.text(problem));
        List<Material> materials = POWDER.equals(record.contract)
            ? Collections.singletonList(new Material("gregtech:gt.blockreinforced", 5, 1)) : Collections.emptyList();
        // 派生Drone不消耗独立实体物品；维护材料和控制器安装由其原有内容记录承担。
        // controller只在正式state保留一份，随实体变换更新；relations不复制空间关系。
        return new Interpretation(record.contract, state, false, materials, Collections.emptyList(), DRONE.equals(record.contract) ? "controller_derived" : "", null,
            false, problem, state, new int[] { 1, 2, 3 }, Collections.emptyList(), SemanticValue.properties(), problem.isEmpty());
    }

    public static String problem(String identity, SemanticValue state) {
        try {
            if (state == null || state.type != SemanticValue.Type.PROPERTIES) return "GT实体缺少正式状态";
            SemanticValue gap = SemanticFields.get(state, "semantic_gap");
            if (gap != null && gap.type != SemanticValue.Type.TEXT) return "GT实体semantic_gap需要TEXT";
            if (gap != null && !gap.text().isEmpty()) return gap.text();
            EntityPose.position(SemanticFields.get(state, "pose"));
            vector(SemanticFields.get(state, "velocity"));
            if (POWDER.equals(identity)) {
                only(state, "pose", "velocity", "lifecycle", "fuse", "physics", "igniter", "semantic_gap");
                String igniter = SemanticFields.text(state, "igniter");
                if (SemanticFields.get(state, "igniter") != null) {
                    if (igniter == null || !IGNITER_PATTERN.matcher(igniter).matches()) return "火药桶引燃者关系不是UUID";
                }
                if (!"primed_explosive".equals(SemanticFields.text(state, "lifecycle"))) return "火药桶缺少已点燃生命周期";
                integer(state, "fuse", -128, 127);
                SemanticValue physics = required(state, "physics", SemanticValue.Type.PROPERTIES);
                only(physics, "on_ground", "fall_distance", "fire_ticks", "air_ticks", "portal_cooldown");
                required(physics, "on_ground", SemanticValue.Type.BOOLEAN);
                number(required(physics, "fall_distance", SemanticValue.Type.DOUBLE));
                integer(physics, "fire_ticks", Short.MIN_VALUE, Short.MAX_VALUE);
                integer(physics, "air_ticks", Short.MIN_VALUE, Short.MAX_VALUE);
                integer(physics, "portal_cooldown", 0, Integer.MAX_VALUE);
            } else if (DRONE.equals(identity)) {
                only(state, "pose", "velocity", "lifecycle", "level", "auto_mode", "flight", "controller", "model_frame", "appearance_tick", "semantic_gap");
                validatePose(required(state, "model_frame", SemanticValue.Type.PROPERTIES));
                required(state, "appearance_tick", SemanticValue.Type.LONG);
                integer(state, "level", 1, Integer.MAX_VALUE);
                required(state, "auto_mode", SemanticValue.Type.BOOLEAN);
                SemanticValue controller = required(state, "controller", SemanticValue.Type.PROPERTIES);
                boolean auto = SemanticFields.flag(state, "auto_mode");
                if (auto) {
                    if (!"maintenance_flight".equals(SemanticFields.text(state, "lifecycle"))) return "自动Drone缺少维护飞行生命周期";
                    only(controller, "kind", "binding", "launch", "orbit");
                    if (!"maintenance_downlink".equals(SemanticFields.text(controller, "kind"))
                        || !"target_coordinate_not_retained".equals(SemanticFields.text(controller, "binding"))) return "维护Drone来源关系不完整";
                    vector(SemanticFields.get(controller, "launch")); vector(SemanticFields.get(controller, "orbit"));
                    validateFlight(required(state, "flight", SemanticValue.Type.PROPERTIES));
                } else {
                    if (!"observation_session".equals(SemanticFields.text(state, "lifecycle"))) return "观察Drone缺少会话生命周期";
                    only(controller, "kind", "centre", "machine");
                    if (!"observation_session".equals(SemanticFields.text(controller, "kind"))) return "观察Drone缺少来源会话关系";
                    vector(SemanticFields.get(controller, "centre")); vector(SemanticFields.get(controller, "machine"));
                    if (SemanticFields.get(state, "flight") != null) return "观察Drone不能携带自动飞行状态";
                }
            } else return "未声明的GT实体合同";
            return "";
        } catch (IOException invalid) { return invalid.getMessage(); }
    }

    private static void validateFlight(SemanticValue flight) throws IOException {
        only(flight, "waypoints", "waypoint_index", "orbit_after", "orbiting", "orbit_ticks", "orbit_pose", "orbit_radius", "flight_done", "age_ticks", "maximum_ticks", "orbit_total_ticks", "speed");
        SemanticValue waypoints = required(flight, "waypoints", SemanticValue.Type.LIST);
        if (waypoints.list().isEmpty() || waypoints.list().size() > MAX_WAYPOINTS) throw new IOException("Drone路径缺少起终点或超过捕获额度");
        for (SemanticValue point : waypoints.list()) vector(point);
        integer(flight, "waypoint_index", 0, waypoints.list().size());
        integer(flight, "orbit_after", 0, waypoints.list().size() - 1);
        required(flight, "orbiting", SemanticValue.Type.BOOLEAN); required(flight, "flight_done", SemanticValue.Type.BOOLEAN);
        integer(flight, "orbit_ticks", 0, 200); integer(flight, "age_ticks", 0, 6000);
        integer(flight, "maximum_ticks", 6000, 6000); integer(flight, "orbit_total_ticks", 200, 200);
        if (number(required(flight, "speed", SemanticValue.Type.DOUBLE)) != 0.1) throw new IOException("Drone飞行速度不符合265生命周期");
        if (number(required(flight, "orbit_radius", SemanticValue.Type.DOUBLE)) <= 0) throw new IOException("Drone盘旋半径无效");
        validatePose(required(flight, "orbit_pose", SemanticValue.Type.PROPERTIES));
    }

    @Override public SemanticValue transform(ContentSemantics context, String identity, SemanticValue state, SpatialTransform transform) throws IOException {
        String problem = SemanticFields.text(state, "semantic_gap");
        if (problem != null && !problem.isEmpty()) return state;
        SemanticValue next = SemanticFields.with(state, "pose", EntityPose.transform(SemanticFields.get(state, "pose"), transform));
        SemanticValue velocity = SemanticFields.get(state, "velocity");
        if (velocity != null) next = SemanticFields.with(next, "velocity", map(velocity, transform, false));
        SemanticValue controller = SemanticFields.get(state, "controller");
        if (controller != null) {
            for (String field : Arrays.asList("launch", "orbit", "centre", "machine")) {
                SemanticValue point = SemanticFields.get(controller, field);
                if (point != null) controller = SemanticFields.with(controller, field, map(point, transform, true));
            }
            next = SemanticFields.with(next, "controller", controller);
        }
        SemanticValue flight = SemanticFields.get(state, "flight");
        if (flight != null) {
            List<SemanticValue> points = new ArrayList<>();
            for (SemanticValue point : required(flight, "waypoints", SemanticValue.Type.LIST).list()) points.add(map(point, transform, true));
            flight = SemanticFields.with(flight, "waypoints", SemanticValue.list(points));
            flight = SemanticFields.with(flight, "orbit_pose", EntityPose.transform(SemanticFields.get(flight, "orbit_pose"), transform));
            next = SemanticFields.with(next, "flight", flight);
        }
        return next;
    }

    public static SemanticValue vector(double... axes) {
        List<SemanticValue> result = new ArrayList<>();
        for (double axis : axes) {
            if (!Double.isFinite(axis)) throw new IllegalArgumentException("GT实体向量包含非有限值");
            result.add(SemanticValue.doubleBits(Double.doubleToRawLongBits(axis)));
        }
        return SemanticValue.list(result);
    }
    public static double[] vector(SemanticValue value) throws IOException {
        if (value == null || value.type != SemanticValue.Type.LIST || value.list().size() != 3) throw new IOException("GT实体缺少三轴向量");
        double[] result = new double[3];
        for (int axis = 0; axis < 3; axis++) result[axis] = number(value.list().get(axis));
        return result;
    }
    private static SemanticValue map(SemanticValue value, SpatialTransform transform, boolean point) throws IOException {
        double[] axes = vector(value);
        return vector(point ? transform.point(axes[0], axes[1], axes[2]) : transform.direction(axes[0], axes[1], axes[2]));
    }
    private static void validatePose(SemanticValue pose) throws IOException {
        EntityPose.fromRecord(SemanticValue.properties(SemanticValue.property("pose", pose)));
    }
    private static double number(SemanticValue value) throws IOException {
        if (value == null || value.type != SemanticValue.Type.DOUBLE) throw new IOException("GT实体向量或数值需要DOUBLE");
        double result = Double.longBitsToDouble(value.bits());
        if (!Double.isFinite(result)) throw new IOException("GT实体数值不是有限值");
        return result;
    }
    private static SemanticValue required(SemanticValue state, String field, SemanticValue.Type type) throws IOException {
        SemanticValue value = SemanticFields.get(state, field);
        if (value == null || value.type != type) throw new IOException("GT实体正式字段缺失或类型不符：" + field);
        return value;
    }
    private static void integer(SemanticValue state, String field, int low, int high) throws IOException {
        long value = required(state, field, SemanticValue.Type.INT).bits();
        if (value < low || value > high) throw new IOException("GT实体正式字段超出生命周期范围：" + field);
    }
    private static void only(SemanticValue state, String... fields) throws IOException {
        for (String key : state.propertyValues().keySet()) if (!Arrays.asList(fields).contains(key)) throw new IOException("GT实体尚未声明正式字段：" + key);
    }
}
