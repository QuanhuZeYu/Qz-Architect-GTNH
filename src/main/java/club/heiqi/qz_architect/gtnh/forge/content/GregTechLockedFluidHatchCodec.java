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
    /** 外观与固有流体身份先固定，真实库存和容器操作随后分别准入。 */
    static class AppearanceFacts extends GregTechHatchBindings.AppearanceFacts {
        final Field locked, fluidCapacity; final Fluid fluid; final String fluidName;
        AppearanceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            super(prototype);
            if (!HATCH.equals(type.getSuperclass().getName())) throw gap("锁定流体仓直接父类变化");
            if (id != GregTechLockedFluidHatchProfile.nativeId(canonical) || id < 0 || tierValue != GregTechLockedFluidHatchProfile.tier(id)) throw gap("锁定流体仓不属于固定三型");
            locked = fixed(type, "mLockedFluid", type.getName(), Fluid.class);
            fluidCapacity = fixed(type, "mFluidCapacity", type.getName(), int.class);
            fluid = (Fluid) read(locked, prototype); fluidName = fluid == null ? "" : fluid.getName();
            if (!GregTechLockedFluidHatchProfile.fluid(id).equals(fluidName)
                || !Integer.valueOf(GregTechLockedFluidHatchProfile.capacity(id)).equals(read(fluidCapacity, prototype))) throw gap("锁定流体仓固有流体或容量变化");
        }
        AppearanceFacts(AppearanceFacts fixed) { super(fixed); locked = fixed.locked; fluidCapacity = fixed.fluidCapacity; fluid = fixed.fluid; fluidName = fixed.fluidName; }
    }
    static final class SourceFacts extends AppearanceFacts {
        final Method size, real;
        SourceFacts(AppearanceFacts fixed) throws ReflectiveOperationException, IOException {
            super(fixed); size = GregTechInventoryAbi.size(type, COMMON); real = method(type, "getRealInventory", COMMON, ItemStack[].class);
            field(type, "mInventory", COMMON, ItemStack[].class); shape(prototype);
        }
        ItemStack[] shape(Object meta) throws IOException {
            published();
            if (meta == null || meta.getClass() != type || !(meta instanceof IInventory) || !canonical.equals(call(name, meta))
                || !Integer.valueOf(3).equals(call(size, meta))) throw gap("锁定流体仓现场类/命名/三槽布局变化");
            Object backing = call(real, meta);
            if (!(backing instanceof ItemStack[]) || ((ItemStack[]) backing).length != 3 || !Byte.valueOf((byte) tierValue).equals(read(tier, meta))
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
