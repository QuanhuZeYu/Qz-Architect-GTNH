package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechPowerSubstationProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 812固定来源、结构容量与正常公开模式钩子；真实EU沿共同stored_energy唯一owner。 */
final class GregTechPowerSubstationFacts {
    static final String TYPE = "gtPlusPlus.xmod.gregtech.common.tileentities.machines.multi.storage.MTEPowerSubStation";
    static final String PARENT = "gtPlusPlus.xmod.gregtech.api.metatileentity.implementations.base.GTPPMultiBlockBase";
    static final String CANONICAL = "substation.01.input.single";
    private GregTechPowerSubstationFacts() {}
    static boolean matches(Object prototype) { return prototype != null && TYPE.equals(prototype.getClass().getName()); }
    static ForgeBlockContent.HostEncodingGap gap(String detail) { return new ForgeBlockContent.HostEncodingGap("GT储能站：" + detail); }
    static SemanticValue checked(SemanticValue value) throws IOException { String problem = GregTechPowerSubstationProfile.INSTANCE.validate(value); if (!problem.isEmpty()) throw gap(problem); return value; }
    static SemanticValue decode(NBTTagCompound raw) throws IOException {
        if (raw == null || raw.hasKey("mIsOutputtingPower") && !raw.hasKey("mIsOutputtingPower", 99)) throw gap("输出开关来源缺席或不是原生数值类型");
        return GregTechPowerSubstationProfile.values(raw.getBoolean("mIsOutputtingPower"));
    }
    private static Field declared(Class<?> type, String name, Class<?> valueType, boolean privateField, boolean immutable) throws ReflectiveOperationException, IOException {
        Field field = type.getDeclaredField(name); int flags = field.getModifiers();
        if (!TYPE.equals(type.getName()) || field.getType() != valueType || Modifier.isStatic(flags) || Modifier.isFinal(flags) != immutable
            || (privateField ? !Modifier.isPrivate(flags) : !Modifier.isProtected(flags))) throw gap(name + "只读字段ABI变化");
        field.setAccessible(true); return field;
    }
    /** 与Profile及paid余额独立的结构扫描容量；永不写字段或回放持久缓存。 */
    static final class Capacity {
        final Class<?> type; final Field capacity, cells; final Method getter, perCell;
        Capacity(Class<?> type) throws ReflectiveOperationException, IOException {
            this.type = type;
            if (!TYPE.equals(type.getName()) || !PARENT.equals(type.getSuperclass().getName())) throw gap("容量精确类或直接父链变化");
            capacity = declared(type, "mBatteryCapacity", long.class, false, false);
            cells = declared(type, "cellCount", int[].class, true, true);
            getter = method(type, "maxEUStore", TYPE, long.class);
            perCell = staticMethod(type, "getCapacityFromCellTier", TYPE, long.class, int.class);
            if (!Modifier.isStatic(perCell.getModifiers())) throw gap("每格容量方法不再为static");
        }
        long expected(Object meta) throws IOException {
            if (meta == null || meta.getClass() != type) throw gap("容量现场精确类变化");
            long actual = (Long) read(capacity, meta); int[] counts = (int[]) read(cells, meta);
            if (actual < 0 || counts == null || counts.length != 6 || !Long.valueOf(actual).equals(call(getter, meta))) throw gap("结构容量布局或字段/getter不符");
            int nonempty = 0; long expected = 0;
            for (int i = 0; i < counts.length; i++) {
                if (counts[i] < 0) throw gap("结构电池计数为负");
                long unit = 100000000L << (2 * i);
                if (!Long.valueOf(unit).equals(call(perCell, null, i + 4))) throw gap("原生电池等级容量公式变化");
                if (counts[i] != 0) {
                    nonempty++;
                    try { expected = Math.addExact(expected, Math.multiplyExact(unit, (long) counts[i])); }
                    catch (ArithmeticException overflow) { throw gap("结构容量计数超出原生LONG合法范围"); }
                }
            }
            // 有扫描证据时只支持原生合法单档结构。空数组也可能是刚加载的持久缓存，不凭缓存重建实物。
            if (nonempty > 1 || nonempty == 1 && expected != actual) throw gap("实际电池扫描计数与结构容量不一致");
            return actual;
        }
    }
    static void requireTargetBalance(SemanticValue state) throws IOException {
        zero(SemanticFields.get(SemanticFields.get(state, "resources"), "stored_energy"), "目标stored_energy");
        zero(SemanticFields.get(SemanticFields.get(state, "properties"), "mStoredEnergy"), "保留来源mStoredEnergy");
    }
    private static void zero(SemanticValue value, String label) throws IOException {
        if (value != null && (value.type != SemanticValue.Type.LONG || value.bits() != 0L)) throw gap(label + "仅支持raw LONG0；实际余额完整保留并报告能力缺口");
    }
    static final class Source {
        final Class<?> type; final GregTechMetaFacts.Registry registry; final GregTechMetaFacts.Carrier carrier;
        final Capacity capacity; final Field output, rawEnergy;
        final Method getter, input, save, slots, eu, baseSave, active;
        Source(Object prototype) throws ReflectiveOperationException, IOException {
            type = prototype.getClass(); capacity = new Capacity(type);
            registry = GregTechMetaFacts.registry(prototype, TYPE, 812, CANONICAL, "储能站"); carrier = GregTechMetaFacts.carrier(type);
            output = declared(type, "mIsOutputtingPower", boolean.class, false, false);
            rawEnergy = carrier.carrierType.getDeclaredField("mStoredEnergy");
            if (!GregTechMetaFacts.BASE.equals(rawEnergy.getDeclaringClass().getName()) || rawEnergy.getType() != long.class
                || !Modifier.isProtected(rawEnergy.getModifiers()) || Modifier.isStatic(rawEnergy.getModifiers()) || Modifier.isFinal(rawEnergy.getModifiers())) throw gap("原始余额字段ABI变化");
            rawEnergy.setAccessible(true);
            getter = method(type, "isEnetOutput", TYPE, boolean.class); input = method(type, "isEnetInput", TYPE, boolean.class);
            save = method(type, "saveNBTData", TYPE, void.class, NBTTagCompound.class);
            slots = GregTechInventoryAbi.size(type, GregTechMetaFacts.COMMON);
            eu = method(type, "getEUVar", "gregtech.api.metatileentity.MetaTileEntity", long.class);
            baseSave = mapped(carrier.carrierType, "writeToNBT", "func_145841_b", GregTechMetaFacts.BASE, void.class, NBTTagCompound.class);
            active = method(carrier.carrierType, "isActive", GregTechMetaFacts.BASE, boolean.class);
            if (!GregTechPowerSubstationProfile.values(false).equals(configuration(prototype))) throw gap("原型输出开关不再缺省false");
        }
        void require(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
            registry.published("储能站");
            if (definition == null || definition.prototype() != registry.prototype || definition.id != 812) throw gap("固定Definition身份变化");
            Object actual = meta == null ? registry.prototype : meta; shape(actual);
            if (!CANONICAL.equals(call(registry.name, actual))) throw gap("现场canonical变化");
            carrier.present(actual, 812, definition.baseType, true, "储能站");
        }
        void shape(Object meta) throws IOException { capacity.expected(meta); if (!Integer.valueOf(2).equals(call(slots, meta))) throw gap("两槽布局变化"); }
        NBTTagCompound saved(Object meta) throws IOException { NBTTagCompound tag = new NBTTagCompound(); call(save, meta, tag); return tag; }
        SemanticValue configuration(Object meta) throws IOException {
            shape(meta); boolean value = (Boolean) call(getter, meta);
            if (!Boolean.valueOf(value).equals(read(output, meta)) || !Boolean.valueOf(!value).equals(call(input, meta))) throw gap("公开输入/输出getter与只读字段不符");
            SemanticValue result = GregTechPowerSubstationProfile.values(value); NBTTagCompound raw = saved(meta);
            if (!raw.hasKey("mIsOutputtingPower", 1) || !result.equals(decode(raw))) throw gap("输出getter与原生保存不符");
            return result;
        }
        /** 固有paid余额guard接点：三方读取未截断值，不能使用getStoredEU的min裁剪结果。 */
        void requireEmptyLive(Object meta) throws IOException {
            shape(meta); TileEntity tile = (TileEntity) carrier.tile(meta);
            NBTTagCompound raw = new NBTTagCompound(); call(baseSave, tile, raw);
            long field = (Long) read(rawEnergy, tile), getterValue = (Long) call(eu, meta);
            if (!raw.hasKey("mStoredEnergy", 4) || field != getterValue || field != raw.getLong("mStoredEnergy")) throw gap("rawEU字段/getEUVar/base保存三方不一致");
            if (field != 0L) throw gap("实际rawEU余额非零，保持原载体与唯一stored_energy证据");
        }
    }
    static final class Operations {
        final Source source; final Method toggle, inventory, owner, privateAccess;
        Operations(Source source) throws ReflectiveOperationException, IOException {
            this.source = source;
            toggle = method(source.type, "onModeChangeByScrewdriver", TYPE, void.class, ForgeDirection.class, EntityPlayer.class, float.class, float.class, float.class);
            inventory = method(source.type, "getRealInventory", GregTechMetaFacts.COMMON, ItemStack[].class);
            owner = method(source.carrier.carrierType, "getOwnerUuid", GregTechMetaFacts.BASE, UUID.class);
            privateAccess = method(source.carrier.carrierType, "privateAccess", GregTechMetaFacts.BASE, boolean.class);
            method(source.type, "loadNBTData", TYPE, void.class, NBTTagCompound.class);
        }
        void preflight(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue wanted, EntityPlayer actor) throws IOException {
            checked(wanted); source.require(definition, meta);
            if (meta == null) { GregTechActors.require(actor == null ? null : actor.worldObj, actor); return; }
            TileEntity tile = source.carrier.live(meta, 812, definition.baseType, true, "储能站正常配置");
            source.configuration(meta); source.requireEmptyLive(meta);
            if (Boolean.TRUE.equals(call(source.active, tile))) throw gap("储能站正常配置要求冷机");
            GregTechActors.require(tile.getWorldObj(), actor);
            if (Boolean.TRUE.equals(call(privateAccess, tile)) && !actor.getUniqueID().equals(call(owner, tile))) throw gap("储能站真实操作者归属变化");
        }
        void apply(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue wanted, EntityPlayer actor) throws IOException {
            preflight(definition, meta, wanted, actor); if (meta == null) throw gap("正常配置缺少MTE");
            if (wanted.equals(source.configuration(meta))) return;
            TileEntity tile = (TileEntity) source.carrier.tile(meta); Object previousOwner = call(owner, tile);
            ItemStack[] backing = (ItemStack[]) call(inventory, meta);
            if (backing == null || backing.length != 2) throw gap("真实库存布局变化");
            ItemStack[] references = backing.clone(), copies = new ItemStack[backing.length];
            for (int i = 0; i < copies.length; i++) copies[i] = backing[i] == null ? null : backing[i].copy();
            NBTTagCompound before = source.saved(meta); before.removeTag("mIsOutputtingPower");
            // 叶公开模式钩子就是正常螺丝语义，只改开关并向真实玩家反馈；不调用会清仓配方cache的GTPP final工具入口。
            call(toggle, meta, ForgeDirection.NORTH, actor, 0.5F, 0.5F, 0.5F);
            if (source.carrier.live(meta, 812, definition.baseType, true, "储能站配置回证") != tile || !java.util.Objects.equals(previousOwner, call(owner, tile)) || call(inventory, meta) != backing) throw gap("模式钩子改变载体、owner或库存backing");
            for (int i = 0; i < copies.length; i++) if (backing[i] != references[i] || !ItemStack.areItemStacksEqual(copies[i], backing[i])) throw gap("模式钩子改变槽引用或完整实物");
            source.requireEmptyLive(meta); NBTTagCompound after = source.saved(meta); after.removeTag("mIsOutputtingPower");
            if (!before.equals(after) || !wanted.equals(source.configuration(meta))) throw gap("模式钩子改变非输出存档或目标回证不符");
        }
    }
}
