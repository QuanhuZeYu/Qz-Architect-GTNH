package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.content.gregtech.GregTechTargetEndpointProfile.*;
import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;

import net.minecraft.block.Block;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.ChunkPosition;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

import club.heiqi.qz_architect.core.capture.CaptureJob;
import club.heiqi.qz_architect.core.capture.CaptureRequest;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** GT265 传送器和微波发射器的目标配置，消费经验证的本地格位。 */
public final class GregTechTargetEndpointBinding implements GregTechMetaBindings.Binding {
    static final String OBSERVATION = "gregtech:target_endpoint_facts";
    private static final String BASIC = "gregtech.common.tileentities.machines.basic.";
    private static final String TELEPORTER = BASIC + "MTETeleporter", MICROWAVE = BASIC + "MTEMicrowaveEnergyTransmitter";
    private static final String BASE = "gregtech.api.metatileentity.BaseMetaTileEntity";
    private static final String META = "gregtech.api.metatileentity.MetaTileEntity";
    private static final String[] AXES = {"X", "Y", "Z", "D"};
    private static final GregTechConfiguration.Declaration CONFIGURATION = new GregTechConfiguration.Declaration(
        Collections.singleton(ID), Collections.emptySet(), true, EnumSet.allOf(GregTechConfiguration.Role.class));

    // 固定类ABI没有动态注册事实。用途固定时绑定原型，快照观察复用同一原生读形状。
    private static final ClassValue<NativeTarget> NATIVE_TARGETS = new ClassValue<NativeTarget>() {
        @Override protected NativeTarget computeValue(Class<?> type) {
            try { return new NativeTarget(type); }
            catch (ReflectiveOperationException | IOException | LinkageError unavailable) {
                expectedFailure(unavailable);
                return null;
            }
        }
    };
    private static final ClassValue<NativeCarrier> NATIVE_CARRIERS = new ClassValue<NativeCarrier>() {
        @Override protected NativeCarrier computeValue(Class<?> type) {
            try { return new NativeCarrier(type); }
            catch (ReflectiveOperationException | IOException | LinkageError unavailable) {
                expectedFailure(unavailable);
                return null;
            }
        }
    };

    private final Object prototype;
    private final NativeTarget nativeTarget;
    private final String problem;

    public GregTechTargetEndpointBinding() { this(null, null, "GT目标端点尚未固定原型"); }

    private GregTechTargetEndpointBinding(Object prototype, NativeTarget nativeTarget, String problem) {
        this.prototype = prototype;
        this.nativeTarget = nativeTarget;
        this.problem = problem;
    }

    private static boolean supported(Object meta) {
        if (meta == null) return false;
        String type = meta.getClass().getName();
        return TELEPORTER.equals(type) || MICROWAVE.equals(type);
    }

    private static boolean microwave(Object meta) { return MICROWAVE.equals(meta.getClass().getName()); }

    private static boolean supported(int id, Object meta) {
        return supported(meta) && (microwave(meta) ? id >= 1161 && id <= 1166 : id == 1145);
    }

    @Override public boolean probe(Object prototype) { return supported(prototype); }
    @Override public boolean requiresConfiguration() { return true; }
    @Override public GregTechConfiguration.Declaration configurationDeclaration() { return CONFIGURATION; }

    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) {
        if (!supported(prototype)) return null;
        if (this.prototype == prototype) return this;
        NativeTarget facts = NATIVE_TARGETS.get(prototype.getClass());
        return new GregTechTargetEndpointBinding(prototype, facts, facts == null ? "GT265目标端点原生ABI不可用" : "");
    }

    private NativeTarget require(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        if (definition.prototype() != prototype || !supported(definition.id, prototype) || definition.profiles.binding(ID) != this)
            throw gap("GT目标端点与固定定义不符");
        if (nativeTarget == null) throw gap(problem);
        if (meta != null && meta.getClass() != prototype.getClass()) throw gap("GT目标端点现场类型不符");
        return nativeTarget;
    }

    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        return UNMAPPED.equals(GregTechMetaProfiles.values(state, ID)) ? "GT目标端点缺少可验证的本地映射" : "";
    }

    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound source,
        NBTTagCompound physical, int slots) throws IOException {
        require(definition, null);
        return isSentinel(fromTag(source), microwave(prototype)) ? SELF : UNMAPPED;
    }

    /** 宿主线程只读取已经持有的区块，不创建方块实体，不访问远端维度。 */
    static SemanticValue captureObservation(Chunk chunk, int x, int y, int z, CaptureRequest request, long maximumBytes) throws IOException {
        TileEntity tile = tileAt(chunk, x, y, z);
        NativeCarrier carrier = carrierFacts(tile, chunk.worldObj);
        if (carrier == null || tile.xCoord != x || tile.yCoord != y || tile.zCoord != z) return null;
        Object meta = carrier.meta(tile);
        if (!supported(carrier.id(tile), meta)) return null;
        NativeTarget fixed = NATIVE_TARGETS.get(meta.getClass());
        if (fixed == null || fixed.carrier(meta) != tile) return null;
        int[] target = fixed.read(meta);
        int dim = chunk.worldObj.provider.dimensionId;
        boolean microwave = microwave(meta);
        SemanticValue value;
        if (isSentinel(target, microwave) || Arrays.equals(target, new int[] {x, y, z, dim})) value = SELF;
        else if (target[3] == dim && target[0] >> 4 == chunk.xPosition && target[2] >> 4 == chunk.zPosition
            && target[0] >= request.minX && target[0] <= request.maxX && target[1] >= request.minY && target[1] <= request.maxY
            && target[2] >= request.minZ && target[2] <= request.maxZ && legal(chunk.worldObj, target)) {
            value = fingerprint(chunk, target, target[0] - x, target[1] - y, target[2] - z, microwave);
        } else return null;
        if (UNMAPPED.equals(value)) return null;
        SemanticValue facts = SemanticValue.properties(SemanticValue.property("value", value),
            SemanticValue.property("source_dimension", SemanticValue.intValue(dim)));
        if (SemanticValue.properties(SemanticValue.property(OBSERVATION, facts)).memoryBytes() > maximumBytes)
            throw new CaptureJob.SnapshotSpaceException("GT目标端点观察超过本格字节预算");
        return facts;
    }

    /** 固定语义捕获已检查原生字段类型；附近目标需另外与同一次快照的原生地址相符。 */
    static SemanticValue captureState(SemanticValue state, NBTTagCompound source, SemanticValue observations) throws IOException {
        SemanticValue original = GregTechMetaProfiles.values(state, ID);
        if (!UNMAPPED.equals(original)) return state;
        SemanticValue facts = SemanticFields.get(observations, OBSERVATION), value = SemanticFields.get(facts, "value");
        SemanticValue dimension = SemanticFields.get(facts, "source_dimension");
        if (dimension != null && dimension.type == SemanticValue.Type.INT && INSTANCE.validate(value).isEmpty()
            && !UNMAPPED.equals(value) && source.hasKey("x", 3) && source.hasKey("y", 3) && source.hasKey("z", 3)) {
            int[] offset = offset(value), target = fromTag(source);
            if (target[3] == dimension.bits() && target[0] == (long) source.getInteger("x") + offset[0]
                && target[1] == (long) source.getInteger("y") + offset[1] && target[2] == (long) source.getInteger("z") + offset[2])
                return withTarget(state, value);
        }
        SemanticValue prior = SemanticFields.get(state, "semantic_gap");
        return prior != null ? state : SemanticFields.with(state, "semantic_gap", SemanticValue.text("GT目标端点缺少可验证的选区内同维映射"));
    }

    private static SemanticValue withTarget(SemanticValue state, SemanticValue value) {
        return SemanticFields.with(state, "profiles", SemanticFields.with(SemanticFields.get(state, "profiles"), ID, value));
    }

    static SemanticValue restorationState(ForgeGregTechMachines.Definition definition, SemanticValue state, int phase) {
        return phase == 0 && supported(definition.id, definition.prototype()) && linked(GregTechMetaProfiles.values(state, ID))
            ? withTarget(state, SELF) : state;
    }

    static void preflightRestore(ForgeGregTechMachines.Definition definition, ForgeBlockContent.RestoreContext context) throws IOException {
        if (context.phase == 1) preflightPlacement(definition, context.target.state, context.world, context.x, context.y, context.z);
    }

    public static void preflightPlacement(ForgeGregTechMachines.Definition definition, SemanticValue state, World world, int x, int y, int z)
        throws IOException {
        if (!supported(definition.id, definition.prototype())) return;
        GregTechMetaBindings.Binding binding = definition.profiles.binding(ID);
        if (!(binding instanceof GregTechTargetEndpointBinding)) return;
        GregTechTargetEndpointBinding fixed = (GregTechTargetEndpointBinding) binding;
        fixed.require(definition, null);
        fixed.resolve(GregTechMetaProfiles.values(state, ID), world, x, y, z);
    }

    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue ignored) throws IOException {
        NativeTarget fixed = require(definition, meta);
        TileEntity tile = fixed.carrier(meta);
        if (tile == null || tile.getWorldObj() == null) return UNMAPPED;
        World world = tile.getWorldObj();
        int[] target = fixed.read(meta);
        if (isSentinel(target, fixed.microwave) || Arrays.equals(target, new int[] {tile.xCoord, tile.yCoord, tile.zCoord, world.provider.dimensionId}))
            return SELF;
        if (target[3] != world.provider.dimensionId || !legal(world, target)) return UNMAPPED;
        Chunk chunk = loaded(world, target);
        return chunk == null ? UNMAPPED : fingerprint(chunk, target, target[0] - tile.xCoord, target[1] - tile.yCoord,
            target[2] - tile.zCoord, fixed.microwave);
    }

    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        NativeTarget fixed = require(definition, meta);
        checkValue(value);
        TileEntity tile = fixed.carrier(meta);
        if (tile != null && tile.getWorldObj() != null) resolve(value, tile.getWorldObj(), tile.xCoord, tile.yCoord, tile.zCoord);
    }

    @Override public void preflightReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile,
        Object meta, GregTechConfiguration.Role role) throws IOException {
        require(definition, meta);
        SemanticValue value = GregTechMetaProfiles.values(state, ID);
        if (role == GregTechConfiguration.Role.RESTORE_PLACEMENT && linked(value)) value = SELF;
        checkValue(value);
        if (role == GregTechConfiguration.Role.EXISTING_LOAD && tile != null && tile.getWorldObj() != null)
            resolve(value, tile.getWorldObj(), tile.xCoord, tile.yCoord, tile.zCoord);
    }

    @Override public void verifyReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile,
        Object meta, GregTechConfiguration.Role role) throws IOException {
        NativeTarget fixed = require(definition, meta);
        SemanticValue value = GregTechMetaProfiles.values(state, ID);
        if (role == GregTechConfiguration.Role.RESTORE_PLACEMENT && linked(value)) value = SELF;
        int[] expected = resolve(value, tile.getWorldObj(), tile.xCoord, tile.yCoord, tile.zCoord);
        if (!Arrays.equals(expected, fixed.read(meta))) throw new IOException("GT目标端点原生重载后的目标读回不符");
    }

    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        NativeTarget fixed = require(definition, meta);
        TileEntity tile = fixed.carrier(meta);
        if (tile == null || tile.getWorldObj() == null || tile.isInvalid()) throw gap("GT目标端点缺少有效现场主体");
        int[] coordinates = resolve(value, tile.getWorldObj(), tile.xCoord, tile.yCoord, tile.zCoord);
        if (Arrays.equals(coordinates, fixed.read(meta))) return;
        try {
            fixed.write(meta, coordinates);
            if (!Arrays.equals(coordinates, fixed.read(meta))) throw new IOException("GT目标端点正常写入后的读回不符");
        } finally { tile.markDirty(); }
    }

    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        NativeTarget fixed = require(definition, null);
        checkValue(value);
        // 两个创造阶段载体先加载各自原生哨兵，安装现场取得实际维度后由共同apply写入。
        for (int i = 0; i < AXES.length; i++) tag.setInteger("mTarget" + AXES[i], i == 3 && !fixed.microwave ? Integer.MIN_VALUE : 0);
        tag.removeTag("mDebug");
    }

    @Override public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        checkValue(value);
        // fresh 是本次实际载体资料，保留其原生值，apply 在重载后完成目标设置。
        if (!tag.hasKey("mTargetD")) write(definition, value, tag);
        else fromTag(tag);
    }

    private void checkValue(SemanticValue value) throws IOException {
        String invalid = INSTANCE.validate(value);
        if (!invalid.isEmpty()) throw gap(invalid);
        if (UNMAPPED.equals(value)) throw gap("GT目标端点缺少可验证的本地映射");
        if (linked(value) && microwave(prototype) && SemanticFields.get(value, "machine") == null)
            throw gap("GT微波目标缺少经过确认的GT接收机器");
    }

    private int[] resolve(SemanticValue value, World world, int x, int y, int z) throws IOException {
        checkValue(value);
        if (world == null || world.isRemote || world.provider == null) throw gap("GT目标端点缺少服务端安装维度");
        int dim = world.provider.dimensionId;
        if (SELF.equals(value)) return new int[] {x, y, z, dim};
        int[] delta = offset(value), target;
        try { target = new int[] {Math.addExact(x, delta[0]), Math.addExact(y, delta[1]), Math.addExact(z, delta[2]), dim}; }
        catch (ArithmeticException overflow) { throw gap("GT目标端点变换超出宿主坐标域"); }
        boolean microwave = microwave(prototype);
        if (!legal(world, target) || isSentinel(target, microwave)) throw gap("GT目标端点变换超出坐标域或撞上原生哨兵");
        Chunk chunk = loaded(world, target);
        if (chunk == null || !value.equals(fingerprint(chunk, target, delta[0], delta[1], delta[2], microwave)))
            throw gap("GT目标端点安装格位尚未就绪或身份与选区目标不符");
        return target;
    }

    private static int[] fromTag(NBTTagCompound tag) throws IOException {
        int[] target = new int[AXES.length];
        for (int i = 0; i < AXES.length; i++) {
            String key = "mTarget" + AXES[i];
            if (!tag.hasKey(key, 3)) throw gap("GT目标端点来源缺少原生INT字段 " + key);
            target[i] = tag.getInteger(key);
        }
        return target;
    }

    private static NativeCarrier carrierFacts(TileEntity tile, World world) {
        return tile != null && !tile.isInvalid() && tile.getWorldObj() == world
            && ForgeGregTechMachines.inherits(tile.getClass(), BASE) ? NATIVE_CARRIERS.get(tile.getClass()) : null;
    }

    private static boolean isSentinel(int[] point, boolean microwave) {
        return point[0] == 0 && point[1] == 0 && point[2] == 0 && point[3] == (microwave ? 0 : Integer.MIN_VALUE);
    }

    private static boolean legal(World world, int[] point) {
        return point[0] >= -30000000 && point[0] < 30000000 && point[2] >= -30000000 && point[2] < 30000000
            && point[1] >= 0 && point[1] < world.getHeight();
    }

    private static Chunk loaded(World world, int[] point) {
        int cx = point[0] >> 4, cz = point[2] >> 4;
        return world.getChunkProvider().chunkExists(cx, cz) ? world.getChunkFromChunkCoords(cx, cz) : null;
    }

    private static TileEntity tileAt(Chunk chunk, int x, int y, int z) {
        return chunk.chunkTileEntityMap.get(new ChunkPosition(x & 15, y, z & 15));
    }

    private static SemanticValue fingerprint(Chunk chunk, int[] point, int dx, int dy, int dz, boolean microwave) throws IOException {
        String block = (String) Block.blockRegistry.getNameForObject(chunk.getBlock(point[0] & 15, point[1], point[2] & 15));
        if (block == null) return UNMAPPED;
        int machine = -1;
        if (ForgeGregTechMachines.HOST.equals(block)) {
            TileEntity tile = tileAt(chunk, point[0], point[1], point[2]);
            NativeCarrier carrier = carrierFacts(tile, chunk.worldObj);
            if (carrier != null && tile.xCoord == point[0] && tile.yCoord == point[1] && tile.zCoord == point[2]
                && carrier.meta(tile) != null) machine = carrier.id(tile);
            if (machine <= 0) return UNMAPPED;
        }
        return microwave && machine < 0 ? UNMAPPED : local(dx, dy, dz, block, machine);
    }

    private static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }

    private static final class NativeCarrier {
        private final Method meta, id;

        NativeCarrier(Class<?> type) throws ReflectiveOperationException, IOException {
            Class<?> metaType = nativeClass("gregtech.api.interfaces.metatileentity.IMetaTileEntity", type.getClassLoader());
            meta = method(type, "getMetaTileEntity", BASE, metaType);
            id = method(type, "getMetaTileID", BASE, int.class);
        }

        Object meta(TileEntity tile) throws IOException { return call(meta, tile); }
        int id(TileEntity tile) throws IOException { return (Integer) call(id, tile); }
    }

    private static final class NativeTarget {
        final boolean microwave;
        final Method base;
        final Method[] getters = new Method[AXES.length], setters = new Method[AXES.length];
        final Field[] fields = new Field[AXES.length];
        final Field cacheTile, cacheX;

        NativeTarget(Class<?> type) throws ReflectiveOperationException, IOException {
            microwave = MICROWAVE.equals(type.getName());
            Class<?> baseType = nativeClass("gregtech.api.interfaces.tileentity.IGregTechTileEntity", type.getClassLoader());
            base = method(type, "getBaseMetaTileEntity", META, baseType);
            for (int i = 0; i < AXES.length; i++) {
                String name = "Target" + AXES[i];
                if (microwave) fields[i] = field(type, "m" + name, MICROWAVE, int.class);
                else {
                    getters[i] = method(type, "get" + name, TELEPORTER, int.class);
                    setters[i] = method(type, "set" + name, TELEPORTER, void.class, int.class);
                }
            }
            cacheTile = microwave ? field(type, "tTile", MICROWAVE, TileEntity.class) : null;
            cacheX = microwave ? field(type, "tTargetX", MICROWAVE, int.class) : null;
        }

        TileEntity carrier(Object meta) throws IOException {
            if (meta == null) return null;
            Object tile = call(base, meta);
            return tile instanceof TileEntity ? (TileEntity) tile : null;
        }

        int[] read(Object meta) throws IOException {
            int[] target = new int[AXES.length];
            for (int i = 0; i < AXES.length; i++)
                target[i] = (Integer) (microwave ? GregTechAbi.read(fields[i], meta) : call(getters[i], meta));
            return target;
        }

        void write(Object meta, int[] target) throws IOException {
            if (!microwave) {
                for (int i = 0; i < AXES.length; i++) call(setters[i], meta, target[i]);
                return;
            }
            try {
                // 原生工作分支只在四元组变化时重取tTile，清旧引用并保证比较失配。
                cacheTile.set(meta, null);
                cacheX.setInt(meta, target[0] ^ 1);
                for (int i = 0; i < AXES.length; i++) fields[i].setInt(meta, target[i]);
                if (cacheTile.get(meta) != null || cacheX.getInt(meta) == target[0])
                    throw new IOException("GT微波目标缓存未失效");
            } catch (IllegalAccessException unavailable) { throw new IOException("GT微波目标字段写入失败", unavailable); }
        }
    }
}
