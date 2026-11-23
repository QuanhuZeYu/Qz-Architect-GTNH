package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.minecraft.nbt.NBTTagCompound;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechNanoModuleProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 精确叶的只读来源与现场移除事实分别冻结；这里从不改能源、连接或调用处理 tick。 */
final class GregTechNanoModuleFacts {
    static final String BASE = "gregtech.common.tileentities.machines.multi.nanochip.MTENanochipAssemblyModuleBase";
    private static final String MODULES = "gregtech.common.tileentities.machines.multi.nanochip.modules.",
        MULTI = "gregtech.api.metatileentity.implementations.MTEMultiBlockBase",
        MAP = "gregtech.common.tileentities.machines.multi.nanochip.util.VacuumConveyorHatchMap";
    static final class Descriptor {
        final String type, canonical; final int id;
        Descriptor(int id, String leaf, String name) { this.id = id; type = MODULES + leaf; canonical = "multimachine.nanochipmodule." + name; }
    }
    private static final Descriptor[] TYPES = {
        new Descriptor(9504, "MTEAssemblyMatrixModule", "assemblymatrix"),
        new Descriptor(9505, "MTEPartProcessorModule", "smdprocessor"),
        new Descriptor(9506, "MTEBoardProcessorModule", "boadprocessor"),
        new Descriptor(9507, "MTEEtchingArrayModule", "etchingarray"),
        new Descriptor(9508, "MTECuttingChamberModule", "cuttingchamber"),
        new Descriptor(9509, "MTEWireTracerModule", "wiretracer"),
        new Descriptor(9510, "MTESplitterModule", "splitter"),
        new Descriptor(9511, "MTESuperconductorSplitterModule", "superconductorsplitter"),
        new Descriptor(9512, "MTEOpticalOrganizerModule", "opticalorganizer"),
        new Descriptor(9513, "MTEEncasementWrapperModule", "encasementwrapper"),
        new Descriptor(9514, "MTEBiologicalCoordinationModule", "biologicalcoordinator")
    };
    static Descriptor descriptor(Object prototype) {
        if (prototype != null) for (Descriptor type : TYPES) if (type.type.equals(prototype.getClass().getName())) return type;
        return null;
    }
    static ForgeBlockContent.HostEncodingGap gap(String problem) { return new ForgeBlockContent.HostEncodingGap("Nano 模块：" + problem); }
    private GregTechNanoModuleFacts() {}

    static final class SourceFacts {
        final Class<?> type;
        final GregTechMetaFacts.Registry registry;
        final GregTechMetaFacts.Carrier carrier;
        final Method current, buffer, save;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            Descriptor descriptor = descriptor(prototype);
            if (descriptor == null) throw gap("未声明的精确叶");
            type = prototype.getClass();
            if (!BASE.equals(type.getSuperclass().getName())) throw gap("精确直接父类变化");
            registry = GregTechMetaFacts.registry(prototype, descriptor.type, descriptor.id, descriptor.canonical, "Nano 模块");
            carrier = GregTechMetaFacts.carrier(type);
            current = method(type, "getCurrentEUStored", BASE, BigInteger.class);
            buffer = method(type, "getBufferSize", BASE, BigInteger.class);
            String owner = descriptor.id == 9504 || descriptor.id == 9506 || descriptor.id == 9510 ? descriptor.type : BASE;
            save = method(type, "saveNBTData", owner, void.class, NBTTagCompound.class);
            method(type, "loadNBTData", owner, void.class, NBTTagCompound.class);
            live(prototype);
        }
        void require(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
            registry.published("Nano 模块");
            if (definition == null || definition.prototype() != registry.prototype || definition.id != registry.id)
                throw gap("固定用途身份变化");
            Object actual = meta == null ? registry.prototype : meta;
            live(actual);
            if (!registry.canonical.equals(call(registry.name, actual))) throw gap("运行 canonical 变化");
            carrier.present(actual, registry.id, definition.baseType, true, "Nano 模块");
        }
        BigInteger live(Object meta) throws IOException {
            if (meta == null || meta.getClass() != type) throw gap("精确运行类变化");
            BigInteger energy = nonnegative(call(current, meta), "currentEU");
            nonnegative(call(buffer, meta), "bufferSize");
            return energy;
        }
        byte[] sourceEnergy(NBTTagCompound source) throws IOException { return integerBytes(source, "currentEU"); }
        void requireSourceShape(NBTTagCompound source) throws IOException {
            integerBytes(source, "bufferSize"); integerBytes(source, "currentEU");
            if (source.hasKey("connected") && !source.hasKey("connected", 99)) throw gap("connected 不是原生数值类型");
        }
        void requireSource(NBTTagCompound source) throws IOException {
            requireSourceShape(source);
            if (new BigInteger(source.getByteArray("currentEU")).signum() != 0)
                throw gap("私有 currentEU 非零，尚无能源迁移能力，保留原能源资料");
        }
        void requireTarget(SemanticValue state) throws IOException {
            SemanticValue energy = SemanticFields.get(SemanticFields.get(state, "resources"), GregTechNanoModuleProfile.ENERGY);
            String problem = GregTechNanoModuleProfile.energyProblem(energy);
            if (!problem.isEmpty()) throw gap(problem);
            if (new BigInteger(energy.bytes()).signum() != 0) throw gap("目标私有能源非零，尚无能源供给与迁移能力");
            SemanticValue raw = SemanticFields.get(state, "properties");
            semanticInteger(raw, "bufferSize");
            BigInteger sourceEnergy = semanticInteger(raw, "currentEU");
            if (sourceEnergy.signum() != 0) throw gap("目标保留的来源 currentEU 非零，不能清空或克隆");
        }
        void requireDetachedTarget(SemanticValue state) throws IOException {
            requireTarget(state);
            SemanticValue raw = SemanticFields.get(state, "properties");
            SemanticValue connected = SemanticFields.get(raw, "connected");
            if (connected != null && numericBoolean(connected))
                throw gap("目标保留活跃联网来源，尚无完整解绑与恢复能力");
            if (raw != null && raw.type == SemanticValue.Type.PROPERTIES) for (String key : raw.propertyValues().keySet())
                if (!key.equals("mOutputItemsLength") && !key.equals("mOutputFluidsLength")
                    && (key.startsWith("mOutputItem") || key.startsWith("mOutputFluid")))
                    throw gap("目标保留现场待产物资料，尚无迁移与返还能力：" + key);
        }
    }

    static final class OperationFacts {
        final SourceFacts source;
        final Method connected, base, allHatches;
        final Field inputs, outputs, redstone, progress, maximum, running;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source;
            Class<?> type = source.type, map = nativeClass(MAP, type.getClassLoader());
            connected = method(type, "isConnected", BASE, boolean.class);
            base = method(type, "getBaseMulti", BASE, nativeClass("gregtech.common.tileentities.machines.multi.nanochip.MTENanochipAssemblyComplex", type.getClassLoader()));
            inputs = declared(type, "vacuumConveyorInputs", BASE, map);
            outputs = declared(type, "vacuumConveyorOutputs", BASE, map);
            redstone = field(type, "redstoneHatches", BASE, ArrayList.class);
            allHatches = method(map, "allHatches", MAP, Collection.class);
            progress = field(type, "mProgresstime", MULTI, int.class);
            maximum = field(type, "mMaxProgresstime", MULTI, int.class);
            running = field(type, "mRunningOnLoad", MULTI, boolean.class);
            requireDetached(source.registry.prototype);
        }
        void requireDetached(Object meta) throws IOException {
            if (source.live(meta).signum() != 0) throw gap("移除或恢复需 currentEU 为空；现场能源保持原样");
            // 原生 onRemoval 不注销 Complex.modules 或真空舱 watcher；活动联网替换须等待独立生命周期合同。
            if (Boolean.TRUE.equals(call(connected, meta)) || call(base, meta) != null)
                throw gap("活动联网或仍归属主机，尚无完整解绑生命周期，保留现场");
            requireEmptyMap(read(inputs, meta)); requireEmptyMap(read(outputs, meta));
            Object hatches = read(redstone, meta);
            if (!(hatches instanceof List) || !((List<?>) hatches).isEmpty()) throw gap("仍挂接红石舱或挂接形状异常");
            if (((Integer) read(progress, meta)) != 0 || ((Integer) read(maximum, meta)) != 0 || Boolean.TRUE.equals(read(running, meta)))
                throw gap("现场配方尚未空闲，保留进度与待产物");
        }
        private void requireEmptyMap(Object map) throws IOException {
            if (map == null) throw gap("真空舱映射缺席");
            Object values = call(allHatches, map);
            if (!(values instanceof Collection)) throw gap("真空舱映射形状变化");
            for (Object bucket : (Collection<?>) values)
                if (!(bucket instanceof List) || !((List<?>) bucket).isEmpty()) throw gap("仍挂接真空舱或桶形状异常");
        }
    }
    private static Field declared(Class<?> type, String name, String owner, Class<?> valueType) throws ReflectiveOperationException, IOException {
        Class<?> declaring = type;
        while (declaring != null) {
            try {
                Field field = declaring.getDeclaredField(name);
                if (!owner.equals(declaring.getName()) || field.getType() != valueType || Modifier.isStatic(field.getModifiers())) throw gap("字段声明变化：" + name);
                field.setAccessible(true); return field;
            } catch (NoSuchFieldException missing) { declaring = declaring.getSuperclass(); }
        }
        throw new NoSuchFieldException(name);
    }
    private static BigInteger nonnegative(Object value, String key) throws IOException {
        if (!(value instanceof BigInteger) || ((BigInteger) value).signum() < 0) throw gap(key + " 不是非负 BigInteger");
        return (BigInteger) value;
    }
    private static byte[] integerBytes(NBTTagCompound source, String key) throws IOException {
        if (source == null || !source.hasKey(key, 7) || source.getByteArray(key).length == 0) throw gap("来源缺少完整 " + key + " BYTE_ARRAY");
        byte[] bytes = source.getByteArray(key);
        if (new BigInteger(bytes).signum() < 0) throw gap("来源 " + key + " 不能为负");
        return bytes;
    }
    private static BigInteger semanticInteger(SemanticValue source, String key) throws IOException {
        SemanticValue value = SemanticFields.get(source, key);
        String problem = GregTechNanoModuleProfile.energyProblem(value);
        if (!problem.isEmpty()) throw gap("目标来源 " + key + "：" + problem);
        return new BigInteger(value.bytes());
    }
    private static boolean numericBoolean(SemanticValue value) throws IOException {
        switch (value.type) {
            case BYTE: case SHORT: case INT: case LONG: return (byte) value.bits() != 0;
            case FLOAT: {
                NBTTagCompound tag = new NBTTagCompound(); tag.setFloat("connected", Float.intBitsToFloat((int) value.bits()));
                return tag.getBoolean("connected");
            }
            case DOUBLE: {
                NBTTagCompound tag = new NBTTagCompound(); tag.setDouble("connected", Double.longBitsToDouble(value.bits()));
                return tag.getBoolean("connected");
            }
            default: throw gap("目标来源 connected 不是原生数值类型");
        }
    }
}
