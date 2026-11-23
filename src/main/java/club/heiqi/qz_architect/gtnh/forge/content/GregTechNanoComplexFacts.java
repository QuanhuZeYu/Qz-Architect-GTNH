package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Queue;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechNanoComplexProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;

/** Complex 是独立主控，不继承模块的 currentEU/connected 合同。 */
final class GregTechNanoComplexFacts {
    static final String TYPE = "gregtech.common.tileentities.machines.multi.nanochip.MTENanochipAssemblyComplex",
        NAME = "multimachine.nanochipassemblycomplex";
    static final int NATIVE_ID = 9500;
    private static final String MAP = "gregtech.common.tileentities.machines.multi.nanochip.util.VacuumConveyorHatchMap",
        MULTI = "gregtech.api.metatileentity.implementations.MTEMultiBlockBase";
    private GregTechNanoComplexFacts() {}
    // 原生 ABI 缺席不妨碍保留来源里的已付 typed 根；此投影不读取任何原型事实。
    static SemanticValue rawResources(NBTTagCompound raw) throws IOException {
        NBTTagCompound selected = new NBTTagCompound();
        for (String key : GregTechNanoComplexProfile.Resources.ROOTS) if (raw.hasKey(key)) selected.setTag(key, raw.getTag(key).copy());
        return GregTechNanoComplexProfile.Resources.resources(ForgeSemanticNbt.project(selected));
    }
    static boolean matches(Object prototype) { return prototype != null && TYPE.equals(prototype.getClass().getName()); }
    static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap("Nano 主控：" + message); }
    static final class SourceFacts {
        final Class<?> type;
        final GregTechMetaFacts.Registry registry;
        final GregTechMetaFacts.Carrier carrier;
        final Method save, matrix, toggle, allHatches, modulesGetter;
        final Field history, current, energy, maximum, modules, conveyors;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            if (!matches(prototype)) throw gap("未声明的精确叶"); type = prototype.getClass();
            if (!"gregtech.api.metatileentity.implementations.MTEExtendedPowerMultiBlockBase".equals(type.getSuperclass().getName())) throw gap("直接父类变化");
            registry = GregTechMetaFacts.registry(prototype, TYPE, NATIVE_ID, NAME, "Nano 主控"); carrier = GregTechMetaFacts.carrier(type);
            save = method(type, "saveNBTData", TYPE, void.class, NBTTagCompound.class);
            matrix = method(type, "getMatrixPowerPortion", TYPE, int.class); toggle = method(type, "getAllModuleToggle", TYPE, boolean.class);
            modulesGetter = method(type, "getModules", TYPE, List.class);
            history = declared(type, "circuitHistory", TYPE, Queue.class);
            current = declared(type, "currentBlock", TYPE, nativeClass("gregtech.common.tileentities.machines.multi.nanochip.util.CircuitBatch", type.getClassLoader()));
            energy = declared(type, "euBuffer", TYPE, long.class); maximum = declared(type, "euBufferMax", TYPE, long.class);
            modules = declared(type, "modules", TYPE, ArrayList.class);
            Class<?> map = nativeClass(MAP, type.getClassLoader()); conveyors = declared(type, "vacuumConveyors", TYPE, map);
            allHatches = method(map, "allHatches", MAP, Collection.class);
            // 原生 maxEUStore 动态消费能量舱，禁止用原型 0 代替全部实例容量。
            method(type, "maxEUStore", TYPE, long.class);
            if (!GregTechNanoComplexProfile.values(25, true).equals(configuration(prototype))) throw gap("Nano 主控构造默认变化");
        }
        void require(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
            registry.published("Nano 主控");
            if (definition == null || definition.prototype() != registry.prototype || definition.id != NATIVE_ID) throw gap("固定用途身份变化");
            Object actual = meta == null ? registry.prototype : meta;
            if (actual.getClass() != type || !NAME.equals(call(registry.name, actual))) throw gap("精确运行类或命名变化");
            carrier.present(actual, NATIVE_ID, definition.baseType, true, "Nano 主控");
        }
        SemanticValue capture(NBTTagCompound raw) throws IOException {
            if (!raw.hasKey("matrixPortion", 3) || !raw.hasKey("allModuleToggle", 1)) throw gap("来源缺少完整 matrixPortion/allModuleToggle");
            return GregTechNanoComplexProfile.values(raw.getInteger("matrixPortion"), raw.getBoolean("allModuleToggle"));
        }
        NBTTagCompound saved(Object meta) throws IOException {
            if (meta == null || meta.getClass() != type) throw gap("读取需要精确运行叶");
            NBTTagCompound raw = new NBTTagCompound(); call(save, meta, raw); return raw;
        }
        SemanticValue configuration(Object meta) throws IOException {
            SemanticValue value = capture(saved(meta));
            if (!value.equals(GregTechNanoComplexProfile.values((Integer) call(matrix, meta), (Boolean) call(toggle, meta)))) throw gap("正常 getter 与保存配置不符");
            return value;
        }
        SemanticValue resource(NBTTagCompound raw) throws IOException { return rawResources(raw); }
        void requireEmpty(NBTTagCompound raw) throws IOException {
            if (!raw.hasKey("history", 9) || !raw.hasKey("euBuffer", 4)) throw gap("来源缺少完整 history/euBuffer 资源");
            NBTTagList list = (NBTTagList) raw.getTag("history");
            if (list.tagCount() != 0 || raw.hasKey("currentBlock") || raw.getLong("euBuffer") != 0L)
                throw gap("非空线路在制品或独立能源尚无迁移合同，完整保留资源");
        }
        void requireTarget(SemanticValue state) throws IOException {
            SemanticValue buffer = SemanticFields.get(SemanticFields.get(state, "resources"), GregTechNanoComplexProfile.Resources.KEY);
            if (buffer == null) throw gap("目标缺少完整主控缓冲资源");
            NBTTagCompound raw = ForgeSemanticNbt.compound(buffer);
            for (Object key : raw.func_150296_c()) if (!GregTechNanoComplexProfile.Resources.ROOTS.contains(key)) throw gap("目标含未获空态恢复资格的缓冲字段：" + key);
            requireEmpty(raw);
            // 正式空资源不能掩盖保留原根中的已付权益；缺根/错型沿原生必写合同拒绝。
            SemanticValue properties = SemanticFields.get(state, "properties");
            if (properties == null || properties.type != SemanticValue.Type.PROPERTIES) throw gap("目标缺少完整的保留来源 properties");
            NBTTagCompound retained = ForgeSemanticNbt.compound(properties);
            requireEmpty(retained);
        }
        void connectionsEmpty(Object meta) throws IOException {
            Object list = read(modules, meta);
            if (!(list instanceof List) || list != call(modulesGetter, meta) || !((List<?>) list).isEmpty())
                throw gap("仍连接模块，现阶段不执行 link/unlink 生命周期");
            Object map = read(conveyors, meta);
            if (map == null) throw gap("真空传送带映射缺失");
            Object buckets = call(allHatches, map);
            if (!(buckets instanceof Collection)) throw gap("真空传送带桶形状变化");
            for (Object bucket : (Collection<?>) buckets)
                if (!(bucket instanceof List) || !((List<?>) bucket).isEmpty()) throw gap("仍挂接真空传送带，保留现场连接");
        }
        void emptyLive(Object meta) throws IOException {
            requireEmpty(saved(meta)); connectionsEmpty(meta);
            Object queue = read(history, meta);
            if (!(queue instanceof Queue) || !((Queue<?>) queue).isEmpty() || read(current, meta) != null || !Long.valueOf(0).equals(read(energy, meta)))
                throw gap("现场仍有已付线路或独立能源");
        }
        Object[] snapshot(Object meta) throws IOException { return new Object[] { read(history, meta), read(current, meta), read(energy, meta), read(maximum, meta), read(modules, meta), read(conveyors, meta), resource(saved(meta)) }; }
        void verify(Object meta, Object[] before) throws IOException {
            Object[] after = snapshot(meta);
            for (int index = 0; index < before.length; index++) {
                boolean scalar = index == 2 || index == 3 || index == 6;
                if (scalar ? !java.util.Objects.equals(before[index], after[index]) : before[index] != after[index]) throw new IOException("Nano 主控正常配置改变了资源或连接引用");
            }
        }
    }
    static final class Operations {
        final SourceFacts source; final Method setMatrix, setToggle;
        Operations(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source;
            setMatrix = method(source.type, "setMatrixPowerPortion", TYPE, void.class, int.class);
            setToggle = method(source.type, "toggleAllModules", TYPE, void.class, boolean.class);
        }
        void preflight(Object meta, SemanticValue value) throws IOException {
            targetValues(value);
            if (meta == null) return;
            SemanticValue current = source.configuration(meta);
            if (SemanticFields.integer(current, "matrixPortion", 0) != SemanticFields.integer(value, "matrixPortion", 0))
                throw gap("空模块的正常 matrix setter 不生效，不能声称已恢复目标");
            if (!value.equals(current)) source.connectionsEmpty(meta);
        }
        void apply(Object meta, SemanticValue value, EntityPlayer actor, int metadata) throws IOException {
            preflight(meta, value); if (value.equals(source.configuration(meta))) return;
            TileEntity tile = source.carrier.live(meta, NATIVE_ID, metadata, false, "Nano 主控配置"); GregTechActors.require(tile.getWorldObj(), actor);
            Object[] before = source.snapshot(meta);
            // 首阶段 matrix 25 已由构造/目标门禁证明；不私写，也不调用必然无效的空模块 setter。
            call(setToggle, meta, SemanticFields.flag(value, "allModuleToggle")); source.verify(meta, before);
            if (!value.equals(source.configuration(meta))) throw new IOException("Nano 主控正常配置读回不符");
        }
    }
    static final class ResourceOperations {
        final SourceFacts source; final Field progress, maximum, running;
        ResourceOperations(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source;
            progress = declared(source.type, "mProgresstime", MULTI, int.class);
            maximum = declared(source.type, "mMaxProgresstime", MULTI, int.class);
            running = declared(source.type, "mRunningOnLoad", MULTI, boolean.class);
            empty(source.registry.prototype);
        }
        void empty(Object meta) throws IOException {
            source.emptyLive(meta);
            if (!Integer.valueOf(0).equals(read(progress, meta)) || !Integer.valueOf(0).equals(read(maximum, meta)) || Boolean.TRUE.equals(read(running, meta))) throw gap("现场处理尚未空闲");
        }
    }
    static void values(SemanticValue value) throws IOException {
        String problem = GregTechNanoComplexProfile.INSTANCE.validate(value); if (!problem.isEmpty()) throw gap(problem);
    }
    static void targetValues(SemanticValue value) throws IOException {
        values(value);
        // 原生空机 setter 不更新 matrix；完整来源值仍保留，首阶段恢复仅承诺构造默认 25。
        if (SemanticFields.integer(value, "matrixPortion", 0) != 25) throw gap("matrixPortion 非 25 的目标尚无正常空机恢复入口");
    }
    private static Field declared(Class<?> type, String name, String owner, Class<?> valueType) throws ReflectiveOperationException, IOException {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) try {
            Field field = current.getDeclaredField(name);
            if (!owner.equals(current.getName()) || field.getType() != valueType || Modifier.isStatic(field.getModifiers())) throw gap("字段声明变化：" + name);
            field.setAccessible(true); return field;
        } catch (NoSuchFieldException absent) { /* 继续查最近声明。 */ }
        throw new NoSuchFieldException(name);
    }
    static Object meta(TileEntity tile) throws IOException {
        if (tile == null) throw gap("载体缺席");
        try { return tile.getClass().getMethod("getMetaTileEntity").invoke(tile); }
        catch (ReflectiveOperationException failure) { throw new IOException("Nano 主控载体读取失败", ForgeGregTechMachines.cause(failure)); }
    }
}
