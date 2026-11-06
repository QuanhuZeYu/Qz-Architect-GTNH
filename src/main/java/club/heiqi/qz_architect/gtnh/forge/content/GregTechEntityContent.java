package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.item.EntityTNTPrimed;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagDouble;
import net.minecraft.nbt.NBTTagFloat;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import club.heiqi.qz_architect.content.vanilla.VanillaPlaceableEntities;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.construction.ConstructionData.Target;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.EntityPose;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechEntitySemantics;
import club.heiqi.qz_architect.platform.forge.ForgeCaptureSource;
import club.heiqi.qz_architect.platform.forge.construction.ForgeEntityConstruction;
import club.heiqi.qz_architect.platform.forge.construction.ForgeEntityHosts;
import club.heiqi.qz_architect.platform.forge.construction.ForgeVehicleHosts;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.NbtSnapshot;
import club.heiqi.qz_architect.platform.forge.content.VanillaEntityCapture;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.ModContainer;

/** GT实体复用宿主正常spawn及Outcome；耗材与派生生命周期分别裁决，现场UNKNOWN由宿主保留预扣。 */
public final class GregTechEntityContent {
    private static final String PROVIDER = GregTechEntitySemantics.PROVIDER;
    private static final Set<String> NATIVE = new LinkedHashSet<>(Arrays.asList("id", "Pos", "Motion", "Rotation", "FallDistance", "Fire", "Air", "OnGround",
        "Dimension", "Invulnerable", "PortalCooldown", "UUIDMost", "UUIDLeast", "ForgeData", GregTechEntityRuntime.TAG));
    private static boolean hostsInstalled;
    private GregTechEntityContent() {}

    private static boolean targetVersion() {
        ModContainer mod = Loader.instance().getIndexedModList().get("gregtech");
        return mod != null && "5.09.54.265".equals(mod.getVersion());
    }
    public static synchronized void install() {
        // 运行字段来自265精确ABI；同名class不能代替版本准入。
        if (!targetVersion() || hostsInstalled) return;
        // 先发布默认附加行为，再注册读取normalBehavior的运行快照。
        ForgeVehicleHosts.behavior(new GregTechDroneSource());
        register(null, GregTechEntityRuntime.POWDER_CLASS, GregTechEntitySemantics.POWDER, true);
        register(null, GregTechEntityRuntime.DRONE_CLASS, GregTechEntitySemantics.DRONE, true);
        ForgeEntityHosts.register(GregTechEntitySemantics.POWDER, PROVIDER, null, new Powder());
        ForgeEntityHosts.register(GregTechEntitySemantics.DRONE, PROVIDER, null, new DerivedDrone());
        hostsInstalled = true;
    }
    public static synchronized void install(VanillaEntityCapture capture) {
        if (!targetVersion()) return;
        install();
        register(capture, GregTechEntityRuntime.POWDER_CLASS, GregTechEntitySemantics.POWDER, false);
        register(capture, GregTechEntityRuntime.DRONE_CLASS, GregTechEntitySemantics.DRONE, false);
    }
    private static void register(VanillaEntityCapture capture, String implementation, String identity, boolean runtime) {
        for (Object raw : EntityList.stringToClassMapping.keySet()) {
            String source = (String) raw;
            Class<?> type = (Class<?>) EntityList.stringToClassMapping.get(source);
            if (type == null || !type.getName().equals(implementation)) continue;
            if (runtime) ForgeEntityHosts.registerSnapshot(source, implementation, PROVIDER, null, GregTechEntityRuntime::snapshot);
            if (capture != null) capture.registry().register(source, PROVIDER, null, (entity, builder) -> capture(identity, implementation, entity, builder));
        }
    }
    private static boolean capture(String identity, String implementation, ForgeCaptureSource.EntityCell entity,
        club.heiqi.qz_architect.core.capture.ContentAssembler builder) throws IOException {
        if (!implementation.equals(entity.sourceClass)) return false;
        NBTTagCompound nbt = NbtSnapshot.decode(entity.nbt);
        SemanticValue state;
        try { state = GregTechEntityRuntime.decode(nbt); }
        catch (IOException missing) { state = SemanticValue.properties(SemanticValue.property("semantic_gap", SemanticValue.text(missing.getMessage()))); }
        if (GregTechEntitySemantics.POWDER.equals(identity)) {
            if (!nbt.hasKey("Fuse", 1)) state = gap(state, "火药桶来源缺少原版BYTE引信");
            else if (SemanticFields.integer(state, "fuse", Integer.MIN_VALUE) != nbt.getByte("Fuse"))
                state = gap(state, "运行引信与原版有符号BYTE保存语义不符");
            state = SemanticFields.with(state, "lifecycle", SemanticValue.text("primed_explosive"));
            state = SemanticFields.with(state, "physics", physics(nbt));
        }
        boolean drone = GregTechEntitySemantics.DRONE.equals(identity);
        for (Object raw : nbt.func_150296_c()) {
            String key = (String) raw;
            if (!NATIVE.contains(key) && !(GregTechEntitySemantics.POWDER.equals(identity) && key.equals("Fuse"))
                && !(drone && GregTechDroneSource.isDefaultField(key, nbt.getTag(key))))
                state = gap(state, "GT实体来源包含未声明行为字段：" + key);
        }
        state = SemanticFields.with(state, "pose", EntityPose.from(entity.x, entity.y, entity.z, entity.yaw, entity.pitch));
        state = SemanticFields.with(state, "velocity", velocity(nbt));
        state = SemanticFields.with(state, "source", VanillaEntityCapture.source(entity, entity.nbt));
        builder.entity(entity.source, entity.sequence, entity.x, entity.y, entity.z, entity.yaw, entity.pitch, identity, state);
        return true;
    }
    private static SemanticValue gap(SemanticValue state, String message) { return SemanticFields.with(state, "semantic_gap", SemanticValue.text(message)); }
    private static SemanticValue velocity(NBTTagCompound nbt) throws IOException {
        NBTTagList motion = nbt.getTagList("Motion", 6);
        if (motion.tagCount() != 3) throw new IOException("GT实体来源Motion缺少三轴DOUBLE");
        return GregTechEntitySemantics.vector(motion.func_150309_d(0), motion.func_150309_d(1), motion.func_150309_d(2));
    }
    private static SemanticValue physics(NBTTagCompound nbt) throws IOException {
        for (String key : Arrays.asList("FallDistance", "Fire", "Air", "OnGround", "PortalCooldown"))
            if (!nbt.hasKey(key)) throw new IOException("火药桶来源物理字段缺失：" + key);
        return SemanticValue.properties(SemanticValue.property("on_ground", SemanticValue.bool(nbt.getBoolean("OnGround"))),
            SemanticValue.property("fall_distance", number(nbt.getFloat("FallDistance"))), SemanticValue.property("fire_ticks", SemanticValue.intValue(nbt.getShort("Fire"))),
            SemanticValue.property("air_ticks", SemanticValue.intValue(nbt.getShort("Air"))), SemanticValue.property("portal_cooldown", SemanticValue.intValue(nbt.getInteger("PortalCooldown"))));
    }
    private static SemanticValue number(double value) { return SemanticValue.doubleBits(Double.doubleToRawLongBits(value)); }
    private static double number(SemanticValue state, String key) throws IOException {
        SemanticValue value = SemanticFields.get(state, key);
        if (value == null || value.type != SemanticValue.Type.DOUBLE) throw new IOException("GT实体正式DOUBLE缺失：" + key);
        return Double.longBitsToDouble(value.bits());
    }
    private static String source(String implementation) {
        for (Object key : EntityList.stringToClassMapping.keySet()) {
            Object type = EntityList.stringToClassMapping.get(key);
            if (type instanceof Class && ((Class<?>) type).getName().equals(implementation)) return (String) key;
        }
        return null;
    }
    public static ItemStack powderItem() throws IOException {
        try {
            Class<?> items = Class.forName("gregtech.api.enums.ItemList");
            Object entry = items.getField("Block_Powderbarrel").get(null);
            ItemStack stack = (ItemStack) items.getMethod("get", long.class, Object[].class).invoke(entry, 1L, new Object[0]);
            if (stack == null || stack.getItem() == null || stack.stackSize != 1) throw new ForgeBlockContent.HostEncodingGap("GT火药桶物品形式当前不可用");
            return stack;
        } catch (ReflectiveOperationException absent) { throw new ForgeBlockContent.HostEncodingGap("GT265火药桶物品ABI当前不可用：" + absent.getClass().getSimpleName()); }
    }
    private static final class Powder implements ForgeEntityHosts.Adapter {
        @Override public String installationProblem(Interpretation target) throws IOException {
            if (!target.semanticComplete) return target.problem;
            if (source(GregTechEntityRuntime.POWDER_CLASS) == null) return "GT265已点燃火药桶实体当前缺席";
            double[] velocity = GregTechEntitySemantics.vector(SemanticFields.get(target.state, "velocity"));
            for (double axis : velocity) if (Math.abs(axis) > 10) return "原版实体NBT会裁剪绝对值大于10的速度，保留目标语义";
            double fallDistance = number(SemanticFields.get(target.state, "physics"), "fall_distance");
            float encodedFallDistance = (float) fallDistance;
            if (!Float.isFinite(encodedFallDistance) || (double) encodedFallDistance != fallDistance)
                return "火药桶落距不能由原生FLOAT有限精确表示，保留目标语义";
            if (EntityPose.yawPitch(SemanticFields.get(target.state, "pose")) == null) return "宿主火药桶只表达yaw/pitch，目标包含roll或镜像手性";
            return "";
        }
        @Override public List<Material> materials(Interpretation target) throws IOException {
            ItemStack item = powderItem();
            String identity = (String) Item.itemRegistry.getNameForObject(item.getItem());
            if (identity == null || item.stackTagCompound != null) throw new ForgeBlockContent.HostEncodingGap("GT火药桶物品形式携带未声明资料");
            return Collections.singletonList(new Material(identity, item.getItemDamage(), 1));
        }
        @Override public Entity create(WorldServer world, Target target) throws IOException {
            return create(world, target, ForgeVehicleHosts.snapshot());
        }
        @Override public Entity create(WorldServer world, Target target, ForgeVehicleHosts.Snapshot hosts) throws IOException {
            String problem = installationProblem(target.interpretation);
            if (!problem.isEmpty()) throw new ForgeBlockContent.HostEncodingGap(problem);
            String source = source(GregTechEntityRuntime.POWDER_CLASS);
            try {
                Class<?> type = (Class<?>) EntityList.stringToClassMapping.get(source);
                EntityTNTPrimed entity = (EntityTNTPrimed) type.getConstructor(World.class).newInstance(world);
                if (!ForgeEntityConstruction.normalBehavior(entity, false, hosts)) throw new ForgeBlockContent.HostEncodingGap("GT火药桶构造器附加了未声明扩展行为");
                entity.readFromNBT(tag(target.interpretation, source));
                entity.dimension = world.provider.dimensionId;
                double[] point = EntityPose.position(SemanticFields.get(target.interpretation.state, "pose"));
                entity.setPosition(point[0], point[1], point[2]);
                String igniter = SemanticFields.text(target.interpretation.state, "igniter");
                if (igniter != null) {
                    Entity owner = world.func_152378_a(UUID.fromString(igniter));
                    if (owner == null) throw new ForgeBlockContent.HostEncodingGap("火药桶原引燃者不是当前世界可解析的玩家关系");
                    Field field = nativeField(EntityTNTPrimed.class, "tntPlacedBy", "field_94084_b"); field.set(entity, owner);
                }
                return entity;
            } catch (ReflectiveOperationException invalid) { throw new IOException("GT265火药桶候选构造失败", invalid); }
        }
        @Override public boolean matches(Entity raw, Interpretation target) throws IOException {
            return matches(raw, target, ForgeVehicleHosts.snapshot());
        }
        @Override public boolean matches(Entity raw, Interpretation target, ForgeVehicleHosts.Snapshot hosts) throws IOException {
            if (!raw.getClass().getName().equals(GregTechEntityRuntime.POWDER_CLASS) || raw.isDead || raw.ridingEntity != null
                || raw.riddenByEntity != null || !ForgeEntityConstruction.normalBehavior(raw, false, hosts)) return false;
            EntityTNTPrimed entity = (EntityTNTPrimed) raw;
            double[] point = EntityPose.position(SemanticFields.get(target.state, "pose")), velocity = GregTechEntitySemantics.vector(SemanticFields.get(target.state, "velocity"));
            if (entity.posX != point[0] || entity.posY != point[1] || entity.posZ != point[2] || entity.motionX != velocity[0]
                || entity.motionY != velocity[1] || entity.motionZ != velocity[2] || entity.fuse != SemanticFields.integer(target.state, "fuse", Integer.MIN_VALUE)
                || !VanillaPlaceableEntities.sameOrientation(SemanticFields.get(target.state, "pose"), EntityPose.from(entity.posX, entity.posY, entity.posZ, entity.rotationYaw, entity.rotationPitch))) return false;
            String igniter = SemanticFields.text(target.state, "igniter");
            UUID expectedIgniter = igniter == null ? null : UUID.fromString(igniter);
            UUID actualIgniter = entity.getTntPlacedBy() == null ? null : entity.getTntPlacedBy().getUniqueID();
            if (!java.util.Objects.equals(actualIgniter, expectedIgniter)) return false;
            SemanticValue physics = SemanticFields.get(target.state, "physics");
            try {
                return entity.onGround == SemanticFields.flag(physics, "on_ground") && entity.fallDistance == number(physics, "fall_distance")
                    && ((Number) nativeField(Entity.class, "fire", "field_70151_c").get(entity)).intValue() == SemanticFields.integer(physics, "fire_ticks", Integer.MIN_VALUE)
                    && entity.getAir() == SemanticFields.integer(physics, "air_ticks", Integer.MIN_VALUE)
                    && entity.timeUntilPortal == SemanticFields.integer(physics, "portal_cooldown", Integer.MIN_VALUE);
            } catch (ReflectiveOperationException invalid) { throw new IOException("火药桶现场物理状态不可读", invalid); }
        }
        @Override public NBTTagCompound encode(Interpretation target) throws IOException {
            String problem = installationProblem(target);
            if (!problem.isEmpty()) throw new ForgeBlockContent.HostEncodingGap(problem);
            if (SemanticFields.get(target.state, "igniter") != null) throw new ForgeBlockContent.HostEncodingGap("原版实体NBT不能保存火药桶引燃者关系；使用正式实体安装保持归属");
            return tag(target, source(GregTechEntityRuntime.POWDER_CLASS));
        }
    }
    private static NBTTagCompound tag(Interpretation target, String source) throws IOException {
        NBTTagCompound tag = new NBTTagCompound(); tag.setString("id", source);
        double[] point = EntityPose.position(SemanticFields.get(target.state, "pose")), velocity = GregTechEntitySemantics.vector(SemanticFields.get(target.state, "velocity"));
        float[] angles = EntityPose.yawPitch(SemanticFields.get(target.state, "pose"));
        if (angles == null) throw new ForgeBlockContent.HostEncodingGap("火药桶pose不能由宿主yaw/pitch编码");
        NBTTagList pos = new NBTTagList(), motion = new NBTTagList(), rotation = new NBTTagList();
        for (double axis : point) pos.appendTag(new NBTTagDouble(axis));
        for (double axis : velocity) motion.appendTag(new NBTTagDouble(axis));
        for (float angle : angles) rotation.appendTag(new NBTTagFloat(angle));
        tag.setTag("Pos", pos); tag.setTag("Motion", motion); tag.setTag("Rotation", rotation);
        tag.setByte("Fuse", (byte) SemanticFields.integer(target.state, "fuse", 0));
        SemanticValue physics = SemanticFields.get(target.state, "physics");
        tag.setBoolean("OnGround", SemanticFields.flag(physics, "on_ground")); tag.setFloat("FallDistance", (float) number(physics, "fall_distance"));
        tag.setShort("Fire", (short) SemanticFields.integer(physics, "fire_ticks", 0)); tag.setShort("Air", (short) SemanticFields.integer(physics, "air_ticks", 0));
        tag.setInteger("PortalCooldown", SemanticFields.integer(physics, "portal_cooldown", 0));
        return tag;
    }
    private static Field nativeField(Class<?> type, String... names) throws NoSuchFieldException {
        for (String name : names) try { Field field = type.getDeclaredField(name); field.setAccessible(true); return field; }
        catch (NoSuchFieldException missing) { /* 兼容开发名与SRG名。 */ }
        throw new NoSuchFieldException(Arrays.toString(names));
    }
    private static final class DerivedDrone implements ForgeEntityHosts.Adapter {
        @Override public String installationProblem(Interpretation target) {
            return SemanticFields.flag(target.state, "auto_mode")
                ? "Drone由Downlink维护事件按控制器、路线和时限生成；独立实体安装不重复触发控制器生命周期"
                : "Drone归观察会话cameraEntity所有，独立实体安装不能创建观察会话";
        }
        @Override public Entity create(WorldServer world, Target target) throws IOException { throw new ForgeBlockContent.HostEncodingGap(installationProblem(target.interpretation)); }
        @Override public boolean matches(Entity entity, Interpretation target) { return false; }
        @Override public List<Material> materials(Interpretation target) { return Collections.emptyList(); }
        @Override public NBTTagCompound encode(Interpretation target) throws IOException { throw new ForgeBlockContent.HostEncodingGap(installationProblem(target)); }
    }
}
