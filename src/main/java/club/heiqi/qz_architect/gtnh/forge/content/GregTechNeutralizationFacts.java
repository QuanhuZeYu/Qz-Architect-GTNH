package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechNeutralizationProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechNeutralizationResources;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;

/** 配置、来源与已付周期共用精确身份；正常setter与移除资格分别固定。 */
final class GregTechNeutralizationFacts {
    static final String TYPE = "gregtech.common.tileentities.machines.multi.MTELargeNeutralizationEngine";
    static final String CANONICAL = "multimachine.large-neutralization-engine";
    private static final String ENHANCED = "gregtech.api.metatileentity.implementations.MTEEnhancedMultiBlockBase";
    private static final String MULTI = "gregtech.api.metatileentity.implementations.MTEMultiBlockBase";
    private GregTechNeutralizationFacts() {}
    static boolean supported(Object prototype) { return prototype != null && TYPE.equals(prototype.getClass().getName()); }
    static final class SourceFacts {
        final Class<?> type; final GregTechMetaFacts.Registry registry; final GregTechMetaFacts.Carrier carrier;
        final Method save, getter, slots, active; final Field backing, ticks, boost, residue, progress, maximum, runningOnLoad, outputItems, outputFluids;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            if (!supported(prototype)) throw gap("未声明的精确原型"); type = prototype.getClass();
            if (!ENHANCED.equals(type.getSuperclass().getName())) throw gap("精确Enhanced父链变化");
            registry = GregTechMetaFacts.registry(prototype, TYPE, 31088, CANONICAL, "中和引擎"); carrier = GregTechMetaFacts.carrier(type);
            slots = GregTechInventoryAbi.size(type, GregTechMetaFacts.COMMON); backing = field(type, "mInventory", GregTechMetaFacts.COMMON, ItemStack[].class);
            save = method(type, "saveNBTData", TYPE, void.class, NBTTagCompound.class); getter = method(type, "getMaxFluidUse", TYPE, int.class);
            active = method(carrier.carrierType, "isActive", GregTechMetaFacts.BASE, boolean.class);
            ticks = readonly(type, "boosterBoostTicks", int.class); boost = readonly(type, "boosterEUBoost", float.class);
            residue = field(type, "toxicResidue", TYPE, int.class);
            progress = field(type, "mProgresstime", MULTI, int.class); maximum = field(type, "mMaxProgresstime", MULTI, int.class);
            runningOnLoad = field(type, "mRunningOnLoad", MULTI, boolean.class);
            outputItems = field(type, "mOutputItems", MULTI, ItemStack[].class);
            outputFluids = field(type, "mOutputFluids", MULTI, nativeClass("[Lnet.minecraftforge.fluids.FluidStack;", type.getClassLoader()));
            if (!Integer.valueOf(200).equals(call(getter, prototype)) || Float.floatToRawIntBits(((Float) read(boost, prototype)).floatValue()) != Float.floatToRawIntBits(1F))
                throw gap("构造配置或冷态倍率缺省变化");
            idle(prototype);
        }
        void shape(Object meta) throws IOException {
            if (meta == null || meta.getClass() != type || !Integer.valueOf(2).equals(call(slots, meta))) throw gap("精确类或两槽布局变化");
            Object array = read(backing, meta); if (!(array instanceof ItemStack[]) || ((ItemStack[]) array).length != 2) throw gap("普通两槽backing变化");
        }
        void require(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
            registry.published("中和引擎");
            if (definition == null || definition.prototype() != registry.prototype || definition.id != registry.id) throw gap("固定Definition身份变化");
            Object value = meta == null ? registry.prototype : meta; shape(value);
            if (!registry.canonical.equals(call(registry.name, value))) throw gap("canonical变化");
            carrier.present(value, registry.id, definition.baseType, true, "中和引擎");
        }
        NBTTagCompound saved(Object meta) throws IOException { shape(meta); NBTTagCompound raw = new NBTTagCompound(); call(save, meta, raw); return raw; }
        SemanticValue source(NBTTagCompound raw) throws IOException {
            if (raw.hasKey("maxFluidUse") && !raw.hasKey("maxFluidUse", 99)) throw gap("maxFluidUse不是原生数值根，完整证据须保留");
            // 两构造为200；load无hasKey而直接getInteger，缺席来源严格为0。
            return GregTechNeutralizationProfile.configuration(raw.getInteger("maxFluidUse"));
        }
        SemanticValue checked(SemanticValue value) throws IOException {
            String problem = GregTechNeutralizationProfile.INSTANCE.validate(value); if (!problem.isEmpty()) throw gap(problem); return value;
        }
        SemanticValue configuration(Object meta) throws IOException {
            SemanticValue value = source(saved(meta));
            if (((Integer) call(getter, meta)).intValue() != SemanticFields.get(value, "max_fluid_use").bits()) throw gap("正常getter与保存来源不符");
            return value;
        }
        void idle(Object meta) throws IOException {
            shape(meta); cold(saved(meta));
            if (((Integer) read(ticks, meta)).intValue() != 0 || ((Integer) read(residue, meta)).intValue() != 0) throw gap("中和引擎仍持有已付增益或毒渣余额");
            if (((Integer) read(progress, meta)).intValue() != 0 || ((Integer) read(maximum, meta)).intValue() != 0 || Boolean.TRUE.equals(read(runningOnLoad, meta))) throw gap("中和引擎仍有已付燃料运行周期");
            for (Field field : new Field[] {outputItems, outputFluids}) {
                Object pending = read(field, meta); if (pending != null) for (Object value : (Object[]) pending) if (value != null) throw gap("中和引擎仍有已付待产物");
            }
            Object tile = call(carrier.base, meta); if (tile != null && Boolean.TRUE.equals(call(active, tile))) throw gap("中和引擎仍在活动");
            // fuelValue/fuelConsumption停机不清零；扫描tier/robotArm/capacity与randomWalk也不是余额。
            // sensorHatches只观察本体毒渣，不持有反向关系；原生checkMachine清空并重建该扫描列表。
        }
        void target(SemanticValue state) throws IOException {
            SemanticValue cycle = SemanticFields.get(SemanticFields.get(state, "resources"), GregTechNeutralizationResources.CYCLE);
            if (cycle == null) throw gap("目标缺少已付周期完整typed证据");
            NBTTagCompound raw = ForgeSemanticNbt.compound(cycle);
            if (!cycle.equals(ForgeSemanticNbt.project(raw))) throw gap("已付周期typed资料无法完整往返");
            for (Object key : raw.func_150296_c()) if (!GregTechNeutralizationResources.INSTANCE.resourceSourceFields().contains((String) key)) throw gap("周期含未声明原根");
            cold(raw);
            for (String root : GregTechNeutralizationResources.INSTANCE.resourceSourceFields())
                if (!raw.hasKey(root, "boosterEUBoost".equals(root) ? 5 : 3)) throw gap("目标缺少原生保存格式的显式冷态根：" + root);
            SemanticValue properties = SemanticFields.get(state, "properties"); if (properties != null) cold(ForgeSemanticNbt.compound(properties));
        }
        void writeNew(SemanticValue state, NBTTagCompound tag) throws IOException {
            target(state);
            NBTTagCompound empty = ForgeSemanticNbt.compound(SemanticFields.get(SemanticFields.get(state, "resources"), GregTechNeutralizationResources.CYCLE));
            // 仅编码已证明无余额的冷态：保存loader的0与构造的1之别，不把0擅自改成1。
            for (String root : GregTechNeutralizationResources.INSTANCE.resourceSourceFields()) tag.setTag(root, empty.getTag(root).copy());
        }
    }
    static final class OperationFacts {
        final SourceFacts source; final Method setter;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source; setter = method(source.type, "setMaxFluidUse", TYPE, void.class, int.class);
            method(source.type, "loadNBTData", TYPE, void.class, NBTTagCompound.class);
            method(source.type, "onRemoval", MULTI, void.class); method(source.type, "onBlockDestroyed", GregTechMetaFacts.META, void.class);
            method(source.type, "onFirstTick", GregTechMetaFacts.COMMON, void.class, nativeClass(GregTechMetaFacts.TILE, source.type.getClassLoader()));
        }
        void empty(Object meta) throws IOException { source.idle(meta); }
        void preflight(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue value) throws IOException {
            source.checked(value); source.require(definition, meta); if (meta != null) source.idle(meta);
        }
        void apply(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue value) throws IOException {
            preflight(definition, meta, value); if (value.equals(source.configuration(meta))) return;
            TileEntity tile = source.carrier.live(meta, source.registry.id, definition.baseType, false, "中和配置");
            NBTTagCompound before = full(tile); ItemStack[] backing = (ItemStack[]) read(source.backing, meta); ItemStack[] items = backing.clone();
            // 公开setter无active门禁；GUI输入0..300000不是setter合法int域的钳位合同。
            call(setter, meta, (int) SemanticFields.get(value, "max_fluid_use").bits());
            NBTTagCompound after = full(tile); before.removeTag("maxFluidUse"); after.removeTag("maxFluidUse");
            if (!value.equals(source.configuration(meta)) || !before.equals(after) || read(source.backing, meta) != backing
                || source.carrier.live(meta, source.registry.id, definition.baseType, false, "中和配置回证") != tile) throw gap("正常setter改变所属配置以外的完整载体");
            for (int slot = 0; slot < items.length; slot++) if (items[slot] != backing[slot]) throw gap("正常setter替换库存实物引用");
            source.idle(meta); tile.markDirty();
        }
    }
    static NBTTagCompound roots(NBTTagCompound raw) {
        NBTTagCompound result = new NBTTagCompound();
        for (String root : GregTechNeutralizationResources.INSTANCE.resourceSourceFields()) if (raw.hasKey(root)) result.setTag(root, raw.getTag(root).copy());
        return result;
    }
    static SemanticValue resources(NBTTagCompound raw) throws IOException { return GregTechNeutralizationResources.resources(ForgeSemanticNbt.project(roots(raw))); }
    static void cold(NBTTagCompound raw) throws IOException {
        for (String root : GregTechNeutralizationResources.INSTANCE.resourceSourceFields()) if (raw.hasKey(root) && !raw.hasKey(root, 99)) throw gap("周期原根不是原生数值：" + root);
        if (raw.getInteger("boosterBoostTicks") != 0) throw gap("剩余booster时长须保留typed资源，当前没有正常恢复合同");
        if (raw.getInteger("toxicResidue") != 0) throw gap("毒渣余额须保留typed资源，不能通过重建清除副产");
        float boost = raw.getFloat("boosterEUBoost");
        // loader缺根为0，构造为1；ticks耗尽仍保旧倍率，非1不冒认剩余额度，但无正常回放入口须明确gap。
        if (Float.floatToRawIntBits(boost) != Float.floatToRawIntBits(0F) && Float.floatToRawIntBits(boost) != Float.floatToRawIntBits(1F))
            throw gap("已耗尽倍率上下文已完整保留，当前不以配置或余额重放该历史");
    }
    private static Field readonly(Class<?> type, String name, Class<?> expected) throws ReflectiveOperationException, IOException {
        Field field = type.getDeclaredField(name);
        if (field.getType() != expected || java.lang.reflect.Modifier.isStatic(field.getModifiers())) throw gap("周期只读字段类型变化：" + name);
        field.setAccessible(true); return field;
    }
    static NBTTagCompound full(TileEntity tile) { NBTTagCompound raw = new NBTTagCompound(); tile.writeToNBT(raw); return raw; }
    static Object meta(TileEntity tile) throws IOException {
        if (tile == null) throw gap("载体缺席");
        try { return tile.getClass().getMethod("getMetaTileEntity").invoke(tile); }
        catch (ReflectiveOperationException failure) { throw new IOException("中和载体读取失败", ForgeGregTechMachines.cause(failure)); }
    }
    static ForgeBlockContent.HostEncodingGap gap(String problem) { return new ForgeBlockContent.HostEncodingGap("中和引擎：" + problem); }
}
