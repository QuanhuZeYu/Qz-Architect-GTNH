package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fluids.FluidStack;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechTieredTankProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 四个单罐固定事实：来源认识独立于normal填充ABI，真实mFluid由既有单Tank处理。 */
final class GregTechTieredTankCodec {
    static final String TANK = "gregtech.api.metatileentity.implementations.MTEBasicTank", TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock",
        META = "gregtech.api.metatileentity.MetaTileEntity", COMMON = "gregtech.api.metatileentity.CommonMetaTileEntity";
    private GregTechTieredTankCodec() {}
    static final class SourceFacts {
        final Object prototype; final Class<?> type; final Field tier, registryField; final Object[] registry; final Method name, size, real;
        final int id, metadata, itemId; final Item product; final String itemName;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; type = prototype.getClass(); ClassLoader loader = type.getClassLoader(); Class<?> ancestor = type;
            for (String owner : new String[] {GregTechTieredTankBinding.TYPE, TANK, TIERED, META, COMMON}) { if (ancestor != nativeClass(owner, loader)) throw gap("TieredTank exact父链变化：" + owner); ancestor = ancestor.getSuperclass(); }
            Class<?> api = nativeClass("gregtech.api.GregTechAPI", loader); registryField = api.getField("METATILEENTITIES");
            field(registryField, api.getName(), nativeClass("[Lgregtech.api.interfaces.metatileentity.IMetaTileEntity;", loader), true, true); registry = (Object[]) registryField.get(null);
            int found = -1; for (int candidate = 817; candidate <= 820; candidate++) if (registry.length > candidate && registry[candidate] == prototype) { if (found >= 0) throw gap("TieredTank原型重复注册"); found = candidate; }
            if (found < 0) throw gap("TieredTank不属于817..820"); id = found;
            tier = type.getField("mTier"); field(tier, TIERED, byte.class, false, true);
            name = owned(type, "getMetaName", COMMON, String.class); size = GregTechInventoryAbi.size(type, COMMON); real = owned(type, "getRealInventory", COMMON, ItemStack[].class);
            field(type.getField("mInventory"), COMMON, ItemStack[].class, false, true);
            metadata = ((Byte) call(owned(type, "getTileEntityBaseType", TIERED, byte.class), prototype)).intValue();
            ItemStack stack = (ItemStack) call(owned(type, "getStackForm", META, ItemStack.class, long.class), prototype, 1L);
            if (stack == null || stack.stackSize != 1 || stack.getItemDamage() != id || stack.getTagCompound() != null || stack.getItem() == null || stack.getItem().getClass() != nativeClass("gregtech.common.blocks.ItemMachines", loader)) throw gap("TieredTank空机成品身份不符");
            product = stack.getItem(); itemName = (String) Item.itemRegistry.getNameForObject(product); itemId = Item.getIdFromItem(product); if (itemName == null) throw gap("TieredTank成品缺少命名身份"); shape(prototype);
        }
        void published() throws IOException {
            try { if (registryField.get(null) != registry || registry[id] != prototype || Item.itemRegistry.getObject(itemName) != product || Item.getItemById(itemId) != product) throw gap("TieredTank固定注册代际变化"); }
            catch (IllegalAccessException failure) { throw new IOException("TieredTank注册读取失败", failure); }
        }
        void definition(ForgeGregTechMachines.Definition definition) throws IOException {
            published(); if (definition == null || definition.prototype() != prototype || definition.id != id || definition.baseType != metadata || definition.pipe || !GregTechTieredTankProfile.machine(id).equals(definition.nativeCanonical)) throw gap("TieredTank固定Definition不符");
            ItemStack stack = definition.stack(); if (stack.getItem() != product || stack.getItemDamage() != id || stack.stackSize != 1 || stack.getTagCompound() != null) throw gap("TieredTank固定成品变化");
        }
        ItemStack[] shape(Object meta) throws IOException {
            published(); if (meta == null || meta.getClass() != type || !(meta instanceof IInventory) || !GregTechTieredTankProfile.machine(id).equals(call(name, meta)) || !Integer.valueOf(3).equals(call(size, meta))) throw gap("TieredTank现场类/命名/三槽布局变化");
            Object value = call(real, meta); try { if (!(value instanceof ItemStack[]) || ((ItemStack[]) value).length != 3 || tier.getByte(meta) != GregTechTieredTankProfile.tier(id)) throw gap("TieredTankbacking或固有等级变化"); }
            catch (IllegalAccessException failure) { throw new IOException("TieredTank布局读取失败", failure); } return (ItemStack[]) value;
        }
    }
    static final class OperationFacts {
        final SourceFacts source; final Method capacity;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source; Class<?> type = source.type; capacity = owned(type, "getCapacity", type.getName(), int.class);
            owned(type, "saveNBTData", TANK, void.class, NBTTagCompound.class); owned(type, "loadNBTData", TANK, void.class, NBTTagCompound.class);
            owned(type, "initDefaultModes", COMMON, void.class, NBTTagCompound.class); GregTechInventoryAbi.get(type, COMMON); GregTechInventoryAbi.set(type, META);
            field(type.getField("mFluid"), TANK, FluidStack.class, false, false);
            owned(type, "setFillableStack", TANK, FluidStack.class, FluidStack.class); owned(type, "setDrainableStack", TANK, FluidStack.class, FluidStack.class);
            owned(type, "fill", TANK, int.class, FluidStack.class, boolean.class); owned(type, "drain", TANK, FluidStack.class, int.class, boolean.class);
            if (!Integer.valueOf(2).equals(call(owned(type, "getStackDisplaySlot", TANK, int.class), source.prototype)) || !Integer.valueOf(0).equals(call(owned(type, "getInputSlot", TANK, int.class), source.prototype)) || !Integer.valueOf(1).equals(call(owned(type, "getOutputSlot", TANK, int.class), source.prototype))) throw gap("TieredTank容器与显示槽声明变化");
            for (String method : new String[] {"doesFillContainers", "doesEmptyContainers", "canTankBeFilled", "canTankBeEmptied"}) if (!Boolean.TRUE.equals(call(owned(type, method, type.getName(), boolean.class), source.prototype))) throw gap("TieredTank原生容器/单罐能力变化");
            shape(source.prototype);
        }
        void shape(Object meta) throws IOException { source.shape(meta); if (!Integer.valueOf(GregTechTieredTankProfile.capacity(source.id)).equals(call(capacity, meta))) throw gap("TieredTank当前容量与固定四型规格不符"); }
    }
    private static Class<?> nativeClass(String name, ClassLoader loader) throws ClassNotFoundException, IOException { Class<?> type = Class.forName(name, false, loader); if (type != Class.forName(name, false, GregTechTieredTankCodec.class.getClassLoader())) throw gap("TieredTank固定classSpace变化：" + name); return type; }
    private static Method owned(Class<?> type, String name, String owner, Class<?> result, Class<?>... args) throws ReflectiveOperationException, IOException {
        Method method = type.getMethod(name, args); if (!owner.equals(method.getDeclaringClass().getName()) || method.getReturnType() != result || !Modifier.isPublic(method.getModifiers()) || Modifier.isStatic(method.getModifiers())) throw gap("TieredTank公开方法声明变化：" + name); return method;
    }
    private static void field(Field field, String owner, Class<?> type, boolean isStatic, boolean isFinal) throws IOException {
        int flags = field.getModifiers(); if (!owner.equals(field.getDeclaringClass().getName()) || field.getType() != type || !Modifier.isPublic(flags) || Modifier.isStatic(flags) != isStatic || Modifier.isFinal(flags) != isFinal) throw gap("TieredTank公开字段声明变化：" + field.getName());
    }
    private static Object call(Method method, Object owner, Object... args) throws IOException { try { return method.invoke(owner, args); } catch (ReflectiveOperationException | RuntimeException failure) { throw new IOException("TieredTank原生调用失败：" + method.getName(), ForgeGregTechMachines.cause(failure)); } }
    static ForgeBlockContent.HostEncodingGap gap(String reason) { return new ForgeBlockContent.HostEncodingGap(reason); }
}
