package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.nbt.NBTTagCompound;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHIPCompressorResources;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;

/** 冷态资格与来源证据分离；私字段仅核读，不调整热量或触发加工。 */
final class GregTechHIPCompressorFacts {
    static final String TYPE = "gregtech.common.tileentities.machines.multi.compressor.MTEHIPCompressor";
    static final String[] ROOTS = {"heat", "cooling", "coolingTimer"};
    private GregTechHIPCompressorFacts() {}
    static boolean matches(Object prototype) { return prototype != null && TYPE.equals(prototype.getClass().getName()); }
    static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap("HIP热态：" + message); }
    static NBTTagCompound defaults() { NBTTagCompound tag = new NBTTagCompound(); tag.setFloat("heat", 0F); tag.setBoolean("cooling", false); tag.setInteger("coolingTimer", 0); return tag; }
    private static NBTTagCompound thermal(NBTTagCompound raw) throws IOException {
        if (raw == null) throw gap("来源热态缺席");
        NBTTagCompound thermal = defaults();
        for (String root : ROOTS) if (raw.hasKey(root)) thermal.setTag(root, raw.getTag(root).copy());
        return thermal;
    }
    private static boolean cold(NBTTagCompound thermal) {
        if (!thermal.hasKey("heat", 5) || !thermal.hasKey("cooling", 1) || !thermal.hasKey("coolingTimer", 3)) return false;
        float heat = thermal.getFloat("heat");
        return !Float.isNaN(heat) && !Float.isInfinite(heat) && heat == 0F
            && !thermal.getBoolean("cooling") && thermal.getInteger("coolingTimer") >= 0;
    }
    static SemanticValue resource(NBTTagCompound raw) throws IOException {
        NBTTagCompound thermal = thermal(raw);
        // 原生每秒idle时timer+=2、heat钳至0；加工分支会先清timer。
        // cooling=true时该计数才参与付费冷却过程；零热未冷却时它只是非迁移意图的idle时钟。
        // 资源统一投影为0，原INT仍由retainsSourceEvidence留在properties；绝不重置现场时钟。
        // 极大正数未来溢出属于原生时钟行为，不承诺恢复tick未来等价；负值仍保原态并拒绝。
        if (cold(thermal)) thermal.setInteger("coolingTimer", 0);
        return GregTechHIPCompressorResources.resources(ForgeSemanticNbt.project(thermal));
    }
    static void requireCold(NBTTagCompound raw) throws IOException {
        if (!cold(thermal(raw))) throw gap("已付热量、冷却过程或异常typed热态尚无迁移能力，完整原态保留");
    }
    static final class SourceFacts {
        final Class<?> type; final GregTechMetaFacts.Registry registry; final GregTechMetaFacts.Carrier carrier;
        final Field heat, cooling, timer, coil; final Method save, slots, capacity; final Set<Integer> coilTiers;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            if (!matches(prototype)) throw gap("不是精确HIP叶"); type = prototype.getClass();
            if (!"gregtech.api.metatileentity.implementations.MTEExtendedPowerMultiBlockBase".equals(type.getSuperclass().getName())) throw gap("精确父链变化");
            registry = GregTechMetaFacts.registry(prototype, TYPE, 3006, "multimachine.hipcompressor", "HIP热态");
            carrier = GregTechMetaFacts.carrier(type); save = method(type, "saveNBTData", TYPE, void.class, NBTTagCompound.class);
            slots = GregTechInventoryAbi.size(type, GregTechMetaFacts.COMMON);
            capacity = method(type, "maxEUStore", "gregtech.api.metatileentity.MetaTileEntity", long.class);
            heat = field(type, "heat", float.class); cooling = field(type, "overheated", boolean.class); timer = field(type, "coolingTimer", int.class); coil = field(type, "coilTier", int.class);
            Class<?> coils = Class.forName("gregtech.api.enums.HeatingCoilLevel", false, type.getClassLoader());
            Method tier = method(coils, "getTier", coils.getName(), byte.class); coilTiers = new HashSet<>(); coilTiers.add(0);
            Object[] constants = coils.getEnumConstants(); if (constants == null) throw gap("线圈等级不是枚举");
            for (Object value : constants) coilTiers.add(((Number) call(tier, value)).intValue());
            requireZeroLive(prototype);
        }
        void shape(Object meta) throws IOException {
            if (meta == null || meta.getClass() != type || !Integer.valueOf(2).equals(call(slots, meta)) || !Long.valueOf(0L).equals(call(capacity, meta))) throw gap("运行类型、两槽或独立零能源容量变化");
        }
        void require(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
            registry.published("HIP热态");
            if (definition == null || definition.prototype() != registry.prototype || definition.id != registry.id) throw gap("固定原型身份变化");
            Object actual = meta == null ? registry.prototype : meta; shape(actual);
            if (!registry.canonical.equals(call(registry.name, actual))) throw gap("canonical变化");
            carrier.present(actual, registry.id, definition.baseType, true, "HIP热态");
        }
        void sourceCoil(NBTTagCompound raw) throws IOException {
            if (raw.hasKey("coilTier") && !raw.hasKey("coilTier", 99)) throw gap("线圈结构等级原根不是数值");
            if (!coilTiers.contains(raw.getInteger("coilTier"))) throw gap("来源结构等级不在独立原生线圈等级集合");
        }
        NBTTagCompound snapshot(Object meta) throws IOException {
            shape(meta); NBTTagCompound raw = new NBTTagCompound(); call(save, meta, raw);
            if (Float.floatToRawIntBits(raw.getFloat("heat")) != Float.floatToRawIntBits((Float) read(heat, meta))
                || raw.getBoolean("cooling") != (Boolean) read(cooling, meta) || raw.getInteger("coolingTimer") != (Integer) read(timer, meta)
                || raw.getInteger("coilTier") != (Integer) read(coil, meta)) throw gap("热态保存与只读字段不符");
            sourceCoil(raw); return raw;
        }
        void requireZeroLive(Object meta) throws IOException { requireCold(snapshot(meta)); }
        void requireTarget(SemanticValue state) throws IOException {
            SemanticValue thermal = SemanticFields.get(SemanticFields.get(state, "resources"), GregTechHIPCompressorResources.HEAT);
            if (thermal == null) throw gap("目标缺少完整热态资源"); NBTTagCompound tag = ForgeSemanticNbt.compound(thermal);
            if (!thermal.equals(ForgeSemanticNbt.project(tag)) || tag.func_150296_c().size() != ROOTS.length) throw gap("热态typed资源无法完整往返");
            for (String root : ROOTS) if (!tag.hasKey(root)) throw gap("目标热态缺根：" + root);
            requireCold(tag);
            SemanticValue props = SemanticFields.get(state, "properties"); NBTTagCompound evidence = new NBTTagCompound();
            for (String root : new String[] {"heat", "cooling", "coolingTimer", "coilTier"}) {
                SemanticValue value = SemanticFields.get(props, root);
                if (value != null) evidence.setTag(root, ForgeSemanticNbt.compound(SemanticValue.properties(SemanticValue.property(root, value))).getTag(root));
            }
            sourceCoil(evidence); requireCold(evidence);
        }
    }
    /** 叶并行值以公开实际输入电压和独立冻结的电压等级表计算，不以原生并行返回值自证。 */
    static final class IndependentParallelFacts {
        final Method voltage, parallel; final Field cooling; final long[] voltages;
        IndependentParallelFacts(Class<?> type) throws ReflectiveOperationException, IOException {
            voltage = method(type, "getMaxInputVoltage", "gregtech.api.metatileentity.implementations.MTEExtendedPowerMultiBlockBase", long.class);
            parallel = method(type, "getMaxParallelRecipes", TYPE, int.class); cooling = field(type, "overheated", boolean.class);
            Class<?> values = Class.forName("gregtech.api.enums.GTValues", false, type.getClassLoader());
            Field table = values.getField("V");
            if (table.getType() != long[].class || !Modifier.isStatic(table.getModifiers())) throw gap("电压等级表形状变化");
            voltages = ((long[]) read(table, null)).clone();
            if (voltages.length == 0) throw gap("电压等级表为空");
            for (int i = 1; i < voltages.length; i++) if (voltages[i] <= voltages[i - 1]) throw gap("电压等级表不递增");
        }
        int maximum(Object meta) throws IOException {
            long input = (Long) call(voltage, meta); if (input < 0) throw gap("实际输入电压为负");
            int tier = 0; while (tier < voltages.length - 1 && input > voltages[tier]) tier++;
            int expected = ((Boolean) read(cooling, meta) ? 1 : 4) * tier;
            if (!Integer.valueOf(expected).equals(call(parallel, meta))) throw gap("独立输入等级并行公式回证不符");
            return expected;
        }
    }
    static final class OperationFacts {
        final SourceFacts source;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException { this.source = source; method(source.type, "loadNBTData", TYPE, void.class, NBTTagCompound.class); source.requireZeroLive(source.registry.prototype); }
        void requireZero(Object meta) throws IOException { source.requireZeroLive(meta); }
    }
    private static Field field(Class<?> type, String name, Class<?> expected) throws ReflectiveOperationException, IOException {
        Field field = type.getDeclaredField(name);
        if (field.getType() != expected || !Modifier.isPrivate(field.getModifiers()) || Modifier.isStatic(field.getModifiers())) throw gap("私有只读字段形状变化：" + name);
        field.setAccessible(true); return field;
    }
}
