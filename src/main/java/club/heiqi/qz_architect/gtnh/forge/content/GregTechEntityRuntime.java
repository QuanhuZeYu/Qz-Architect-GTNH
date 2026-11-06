package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityTNTPrimed;
import net.minecraft.nbt.NBTTagCompound;

import club.heiqi.qz_architect.core.capture.CaptureRequest;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.EntityPose;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechEntitySemantics;
import club.heiqi.qz_architect.platform.forge.construction.ForgeEntityConstruction;
import club.heiqi.qz_architect.storage.binary.ValueCodec;

/** GT265运行资料只在宿主线程读；序列化后与原NBT共同进入现有有界捕获流水线。 */
public final class GregTechEntityRuntime {
    public static final String TAG = "qz_architect_gtnh:entity_runtime";
    public static final String POWDER_CLASS = "gregtech.common.entity.EntityPowderBarrelPrimed";
    public static final String DRONE_CLASS = "gregtech.common.entity.EntityDrone";
    private static final int MAX_RUNTIME_BYTES = 1024 * 1024;
    private GregTechEntityRuntime() {}

    public static Object field(Object owner, String name) throws IOException {
        try {
            Field field = owner.getClass().getDeclaredField(name); field.setAccessible(true);
            return field.get(owner);
        } catch (ReflectiveOperationException error) { throw new IOException("GT265实体运行字段不可读：" + name, error); }
    }
    public static Object invoke(Object owner, String name) throws IOException {
        try { return owner.getClass().getMethod(name).invoke(owner); }
        catch (ReflectiveOperationException error) { throw new IOException("GT265实体运行方法不可读：" + name, error); }
    }
    private static SemanticValue.Property property(String key, SemanticValue value) { return SemanticValue.property(key, value); }
    private static SemanticValue text(String value) { return SemanticValue.text(value); }
    private static SemanticValue number(double value) { return SemanticValue.doubleBits(Double.doubleToRawLongBits(value)); }
    private static SemanticValue point(CaptureRequest request, double x, double y, double z) {
        return GregTechEntitySemantics.vector(x - request.minX, y - request.minY, z - request.minZ);
    }
    public static void snapshot(Entity entity, CaptureRequest request, NBTTagCompound tag) throws IOException {
        SemanticValue state;
        if (entity.getClass().getName().equals(POWDER_CLASS)) {
            EntityTNTPrimed powder = (EntityTNTPrimed) entity;
            state = SemanticValue.properties(property("fuse", SemanticValue.intValue(powder.fuse)));
            // 引燃者不进入原版NBT。它决定爆炸归属，必须明确保留关系，输出端分别判断可否安装。
            if (powder.getTntPlacedBy() != null) state = SemanticFields.with(state, "igniter", text(powder.getTntPlacedBy().getUniqueID().toString()));
        } else if (entity.getClass().getName().equals(DRONE_CLASS)) state = drone(entity, request);
        else throw new IOException("GT实体快照收到非目标实现");
        if (!ForgeEntityConstruction.normalBehavior(entity) || entity.ridingEntity != null || entity.riddenByEntity != null)
            state = SemanticFields.with(state, "semantic_gap", text("GT实体携带来源扩展行为、持久无敌或骑乘关系"));
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ValueCodec.write(new DataOutputStream(bytes), state);
        if (bytes.size() > MAX_RUNTIME_BYTES) throw new IOException("GT实体运行快照超过1MiB");
        tag.setByteArray(TAG, bytes.toByteArray());
    }
    public static SemanticValue decode(NBTTagCompound tag) throws IOException {
        if (!tag.hasKey(TAG, 7)) throw new IOException("GT实体来源缺少宿主线程运行快照");
        byte[] bytes = tag.getByteArray(TAG);
        if (bytes.length > MAX_RUNTIME_BYTES) throw new IOException("GT实体运行快照超过1MiB");
        ValueCodec.MemorySize memory = ValueCodec.scanMemory(new DataInputStream(new ByteArrayInputStream(bytes)));
        if (memory.retainedBytes > 2L * 1024 * 1024) throw new IOException("GT实体运行语义超过2MiB内存额度");
        DataInputStream input = new DataInputStream(new ByteArrayInputStream(bytes));
        SemanticValue value = ValueCodec.read(input);
        if (input.available() != 0) throw new IOException("GT实体运行快照有尾随资料");
        return value;
    }
    private static SemanticValue drone(Entity entity, CaptureRequest request) throws IOException {
        int level = ((Number) invoke(entity, "getDroneLevel")).intValue();
        boolean auto = (Boolean) invoke(entity, "isAutoMode");
        SemanticValue state = SemanticValue.properties(property("level", SemanticValue.intValue(level)), property("auto_mode", SemanticValue.bool(auto)),
            property("lifecycle", text(auto ? "maintenance_flight" : "observation_session")),
            property("model_frame", modelFrame(entity, auto)), property("appearance_tick", SemanticValue.longValue(entity.worldObj.getTotalWorldTime())));
        if (!auto) return SemanticFields.with(state, "controller", session(entity, request));
        Object raw = field(entity, "waypoints");
        if (!(raw instanceof List)) throw new IOException("GT265 Drone waypoint字段类型不符");
        List<?> waypoints = (List<?>) raw;
        if (waypoints.isEmpty() || waypoints.size() > GregTechEntitySemantics.MAX_WAYPOINTS) throw new IOException("GT265 Drone路径缺失或超过4096节点");
        List<SemanticValue> points = new ArrayList<>();
        for (Object waypoint : waypoints) {
            if (!(waypoint instanceof double[]) || ((double[]) waypoint).length != 3) throw new IOException("GT265 Drone waypoint不是三轴");
            double[] point = (double[]) waypoint; points.add(point(request, point[0], point[1], point[2]));
        }
        double x = ((Number) field(entity, "orbitCenterX")).doubleValue(), y = ((Number) field(entity, "orbitCenterY")).doubleValue(),
            z = ((Number) field(entity, "orbitCenterZ")).doubleValue(), angle = ((Number) field(entity, "orbitStartAngle")).doubleValue();
        // right=(cos a,0,sin a)，forward=(-sin a,0,cos a)；三轴随镜像保留盘旋手性。
        SemanticValue orbit = SemanticValue.properties(property("position", point(request, x, y, z)),
            property("right", GregTechEntitySemantics.vector(Math.cos(angle), 0, Math.sin(angle))),
            property("up", GregTechEntitySemantics.vector(0, 1, 0)),
            property("forward", GregTechEntitySemantics.vector(-Math.sin(angle), 0, Math.cos(angle))));
        SemanticValue flight = SemanticValue.properties(
            property("waypoints", SemanticValue.list(points)), property("waypoint_index", SemanticValue.intValue(((Number) field(entity, "currentWaypointIndex")).intValue())),
            property("orbit_after", SemanticValue.intValue(((Number) field(entity, "orbitAfterWaypointIndex")).intValue())),
            property("orbiting", SemanticValue.bool((Boolean) field(entity, "orbiting"))), property("orbit_ticks", SemanticValue.intValue(((Number) field(entity, "orbitTicks")).intValue())),
            property("orbit_pose", orbit), property("orbit_radius", number(((Number) field(entity, "orbitRadius")).doubleValue())),
            property("flight_done", SemanticValue.bool((Boolean) field(entity, "flightDone"))), property("age_ticks", SemanticValue.intValue(((Number) field(entity, "totalTicksAlive")).intValue())),
            property("maximum_ticks", SemanticValue.intValue(6000)), property("orbit_total_ticks", SemanticValue.intValue(200)), property("speed", number(0.1)));
        // 265没有保存原controllerY；findSafeOrbit会改写orbitY，不能反推一个虚构controller坐标。
        SemanticValue controller = SemanticValue.properties(property("kind", text("maintenance_downlink")), property("binding", text("target_coordinate_not_retained")),
            property("launch", points.get(points.size() - 1)), property("orbit", point(request, x, y, z)));
        return SemanticFields.with(SemanticFields.with(state, "flight", flight), "controller", controller);
    }
    private static SemanticValue modelFrame(Entity entity, boolean auto) throws IOException {
        SemanticValue pose = EntityPose.from(0, 0, 0, entity.rotationYaw, entity.rotationPitch);
        double[][] basis = { EntityPose.right(pose), EntityPose.up(pose), EntityPose.forward(pose) };
        double yaw = Math.toRadians(180 - entity.rotationYaw), pitch = Math.toRadians(auto ? entity.rotationPitch : 0);
        double sy = Math.sin(yaw), cy = Math.cos(yaw), sp = Math.sin(pitch), cp = Math.cos(pitch);
        double[][] nativeAxes = { { cy, 0, -sy }, { sy * sp, cp, cy * sp }, { sy * cp, -sp, cy * cp } };
        SemanticValue[] axes = new SemanticValue[3];
        for (int axis = 0; axis < 3; axis++) {
            double[] local = new double[3];
            for (int row = 0; row < 3; row++) for (int col = 0; col < 3; col++) local[row] += basis[row][col] * nativeAxes[axis][col];
            axes[axis] = GregTechEntitySemantics.vector(local);
        }
        return SemanticValue.properties(property("position", GregTechEntitySemantics.vector(0, 0, 0)),
            property("right", axes[0]), property("up", axes[1]), property("forward", axes[2]));
    }
    private static SemanticValue session(Entity entity, CaptureRequest request) throws IOException {
        try {
            Class<?> manager = Class.forName("gregtech.common.data.drone.CameraViewportManager");
            Map<?, ?> sessions = (Map<?, ?>) manager.getField("sessions").get(null);
            if (sessions.size() > 1024) throw new IOException("Drone观察会话超过1024项局部核对额度");
            for (Object session : sessions.values()) if (field(session, "cameraEntity") == entity) {
                if (!Boolean.TRUE.equals(field(session, "active")) || ((Number) field(session, "dim")).intValue() != entity.dimension) continue;
                return SemanticValue.properties(property("kind", text("observation_session")),
                    property("centre", packed(request, ((Number) field(session, "centreCoord")).longValue())),
                    property("machine", packed(request, ((Number) field(session, "machineCoord")).longValue())));
            }
            return SemanticValue.properties(property("kind", text("unbound_observation_session")));
        } catch (ReflectiveOperationException error) { throw new IOException("GT265观察会话ABI不可用", error); }
    }
    private static SemanticValue packed(CaptureRequest request, long packed) throws ReflectiveOperationException {
        Class<?> packer = Class.forName("com.gtnewhorizon.gtnhlib.util.CoordinatePacker");
        double x = ((Number) packer.getMethod("unpackX", long.class).invoke(null, packed)).doubleValue();
        double y = ((Number) packer.getMethod("unpackY", long.class).invoke(null, packed)).doubleValue();
        double z = ((Number) packer.getMethod("unpackZ", long.class).invoke(null, packed)).doubleValue();
        return point(request, x + 0.5, y + 0.5, z + 0.5);
    }
}
