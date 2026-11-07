package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidStack;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechLockedFluidHatchProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 来源认识独立于操作ABI；锁由原型与fresh构造固有，description缓存不参与配置。 */
final class GregTechLockedFluidHatchCodec {
    static final String TANK = "gregtech.api.metatileentity.implementations.MTEBasicTank",
        HATCH = "gregtech.api.metatileentity.implementations.MTEHatch",
        TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock",
        META = "gregtech.api.metatileentity.MetaTileEntity", COMMON = "gregtech.api.metatileentity.CommonMetaTileEntity";
    private GregTechLockedFluidHatchCodec() {}
    static final class SourceFacts {
        final Object prototype; final Class<?> type; final Field tier, locked, fluidCapacity;
        final Fluid fluid; final String fluidName; final int id, metadata, itemId; final Item product; final String itemName;
        final GregTechMetaFacts.Registry registry; final Method name, size, real;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; type = prototype.getClass();
            if (!HATCH.equals(type.getSuperclass().getName())) throw gap("锁定流体仓直接父类变化");
            tier = fixed(type, "mTier", TIERED, byte.class);
            locked = fixed(type, "mLockedFluid", type.getName(), Fluid.class);
            fluidCapacity = fixed(type, "mFluidCapacity", type.getName(), int.class);
            name = method(type, "getMetaName", COMMON, String.class);
            id = GregTechLockedFluidHatchProfile.nativeId((String) call(name, prototype));
            if (id < 0) throw gap("锁定流体仓不属于固定三型");
            fluid = (Fluid) read(locked, prototype); fluidName = fluid == null ? "" : fluid.getName();
            if (!GregTechLockedFluidHatchProfile.fluid(id).equals(fluidName)) throw gap("锁定流体仓原型锁身份变化");
            registry = GregTechMetaFacts.registry(prototype, GregTechLockedFluidHatchBinding.TYPE, id, GregTechLockedFluidHatchProfile.machine(id), "锁定流体仓");
            size = GregTechInventoryAbi.size(type, COMMON); real = method(type, "getRealInventory", COMMON, ItemStack[].class);
            field(type, "mInventory", COMMON, ItemStack[].class);
            metadata = ((Byte) call(method(type, "getTileEntityBaseType", TIERED, byte.class), prototype)).intValue();
            ItemStack stack = (ItemStack) call(method(type, "getStackForm", META, ItemStack.class, long.class), prototype, 1L);
            if (stack == null || stack.stackSize != 1 || stack.getItemDamage() != id || stack.getTagCompound() != null || stack.getItem() == null
                || stack.getItem().getClass() != nativeClass("gregtech.common.blocks.ItemMachines", type.getClassLoader())) throw gap("锁定流体仓空机成品身份不符");
            product = stack.getItem(); itemName = (String) Item.itemRegistry.getNameForObject(product); itemId = Item.getIdFromItem(product);
            if (itemName == null) throw gap("锁定流体仓成品缺少命名身份"); shape(prototype);
        }
        void published() throws IOException {
            registry.published("锁定流体仓");
            if (Item.itemRegistry.getObject(itemName) != product || Item.getItemById(itemId) != product) throw gap("锁定流体仓固定成品注册代际变化");
        }
        void definition(ForgeGregTechMachines.Definition definition) throws IOException {
            published();
            if (definition == null || definition.prototype() != prototype || definition.id != id || definition.baseType != metadata || definition.pipe
                || !GregTechLockedFluidHatchProfile.machine(id).equals(definition.nativeCanonical)) throw gap("锁定流体仓固定Definition不符");
            ItemStack stack = definition.stack();
            if (stack == null || stack.getItem() != product || stack.getItemDamage() != id || stack.stackSize != 1 || stack.getTagCompound() != null) throw gap("锁定流体仓固定成品变化");
        }
        ItemStack[] shape(Object meta) throws IOException {
            published();
            if (meta == null || meta.getClass() != type || !(meta instanceof IInventory) || !GregTechLockedFluidHatchProfile.machine(id).equals(call(name, meta))
                || !Integer.valueOf(3).equals(call(size, meta))) throw gap("锁定流体仓现场类/命名/三槽布局变化");
            Object backing = call(real, meta);
            if (!(backing instanceof ItemStack[]) || ((ItemStack[]) backing).length != 3 || !Byte.valueOf((byte) GregTechLockedFluidHatchProfile.tier(id)).equals(read(tier, meta))
                || read(locked, meta) != fluid || !fluidName.equals(fluid.getName()) || !Integer.valueOf(GregTechLockedFluidHatchProfile.capacity(id)).equals(read(fluidCapacity, meta))) throw gap("锁定流体仓backing或固有facts变化");
            return (ItemStack[]) backing;
        }
    }
    static final class OperationFacts {
        final SourceFacts source; final Method capacity, put, base, front;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source; Class<?> type = source.type; Class<?> tile = nativeClass(GregTechMetaFacts.TILE);
            capacity = method(type, "getCapacity", type.getName(), int.class);
            field(type, "mFluid", TANK, FluidStack.class);
            method(type, "saveNBTData", HATCH, void.class, NBTTagCompound.class);
            method(type, "loadNBTData", HATCH, void.class, NBTTagCompound.class);
            method(type, "initDefaultModes", COMMON, void.class, NBTTagCompound.class);
            GregTechInventoryAbi.get(type, COMMON);
            // Meta中间层覆写库存setter；不能沿只读库存方法误认Common为最近声明者。
            GregTechInventoryAbi.set(type, META);
            mapped(type, "getInventoryStackLimit", "func_70297_j_", COMMON, int.class);
            put = method(type, "allowPutStack", type.getName(), boolean.class, tile, int.class, ForgeDirection.class, ItemStack.class);
            method(type, "allowPullStack", type.getName(), boolean.class, tile, int.class, ForgeDirection.class, ItemStack.class);
            method(type, "isFluidInputAllowed", type.getName(), boolean.class, FluidStack.class);
            base = method(type, "getBaseMetaTileEntity", META, tile);
            front = method(nativeClass(GregTechMetaFacts.BASE), "getFrontFacing", GregTechMetaFacts.BASE, ForgeDirection.class);
            if (!Integer.valueOf(0).equals(call(method(type, "getInputSlot", TANK, int.class), source.prototype))
                || !Integer.valueOf(1).equals(call(method(type, "getOutputSlot", TANK, int.class), source.prototype))
                || !Integer.valueOf(2).equals(call(method(type, "getStackDisplaySlot", TANK, int.class), source.prototype))) throw gap("锁定流体仓容器槽位变化");
            for (String name : new String[] {"doesEmptyContainers", "canTankBeFilled", "canTankBeEmptied"}) if (!Boolean.TRUE.equals(call(method(type, name, type.getName(), boolean.class), source.prototype))) throw gap("锁定流体仓单罐操作变化");
            if (!Boolean.FALSE.equals(call(method(type, "doesFillContainers", type.getName(), boolean.class), source.prototype))) throw gap("锁定流体仓容器填充声明变化");
            shape(source.prototype);
        }
        ItemStack[] shape(Object meta) throws IOException {
            ItemStack[] slots = source.shape(meta);
            if (!Integer.valueOf(GregTechLockedFluidHatchProfile.capacity(source.id)).equals(call(capacity, meta))) throw gap("锁定流体仓现场容量变化");
            return slots;
        }
        boolean accepts(Object meta, ItemStack stack) throws IOException {
            shape(meta); Object tile = call(base, meta);
            if (tile == null) throw gap("锁定流体仓容器操作缺少原生载体");
            return Boolean.TRUE.equals(call(put, meta, tile, 0, call(front, tile), stack.copy()));
        }
    }
    private static Field fixed(Class<?> type, String name, String owner, Class<?> value) throws ReflectiveOperationException, IOException {
        Field field = field(type, name, owner, value);
        if (!Modifier.isFinal(field.getModifiers())) throw gap("锁定流体仓固有字段失去final：" + name); return field;
    }
    static ForgeBlockContent.HostEncodingGap gap(String reason) { return new ForgeBlockContent.HostEncodingGap(reason); }
}
