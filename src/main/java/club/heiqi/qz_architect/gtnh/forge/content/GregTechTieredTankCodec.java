package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechTieredTankProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 四个单罐固定事实：来源认识独立于normal填充ABI，真实mFluid由既有单Tank处理。 */
final class GregTechTieredTankCodec {
    static final String TANK = "gregtech.api.metatileentity.implementations.MTEBasicTank", TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock",
        META = "gregtech.api.metatileentity.MetaTileEntity", COMMON = "gregtech.api.metatileentity.CommonMetaTileEntity";

    private GregTechTieredTankCodec() {}
    static final class SourceFacts {
        final Object prototype; final Class<?> type; final Field tier; final GregTechMetaFacts.Registry registry; final Method name, size, real;
        final int id, metadata, itemId; final Item product; final String itemName;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; type = prototype.getClass(); ClassLoader loader = type.getClassLoader();
            tier = field(type, "mTier", TIERED, byte.class);
            id = 817 + tier.getByte(prototype);
            if (GregTechTieredTankProfile.tier(id) < 0) throw gap("TieredTank不属于817..820");
            registry = GregTechMetaFacts.registry(prototype, GregTechTieredTankBinding.TYPE, id, GregTechTieredTankProfile.machine(id), "TieredTank");
            name = registry.name; size = GregTechInventoryAbi.size(type, COMMON); real = method(type, "getRealInventory", COMMON, ItemStack[].class);
            field(type, "mInventory", COMMON, ItemStack[].class);
            metadata = ((Byte) call(method(type, "getTileEntityBaseType", TIERED, byte.class), prototype)).intValue();
            ItemStack stack = (ItemStack) call(method(type, "getStackForm", META, ItemStack.class, long.class), prototype, 1L);
            if (stack == null || stack.stackSize != 1 || stack.getItemDamage() != id || stack.getTagCompound() != null || stack.getItem() == null || stack.getItem().getClass() != nativeClass("gregtech.common.blocks.ItemMachines", loader)) throw gap("TieredTank空机成品身份不符");
            product = stack.getItem(); itemName = (String) Item.itemRegistry.getNameForObject(product); itemId = Item.getIdFromItem(product); if (itemName == null) throw gap("TieredTank成品缺少命名身份"); shape(prototype);
        }
        void published() throws IOException {
            registry.published("TieredTank");
            if (Item.itemRegistry.getObject(itemName) != product || Item.getItemById(itemId) != product) throw gap("TieredTank固定注册代际变化");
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
            this.source = source; Class<?> type = source.type; capacity = method(type, "getCapacity", type.getName(), int.class);

            field(type, "mFluid", TANK, FluidStack.class);

            if (!Integer.valueOf(2).equals(call(method(type, "getStackDisplaySlot", TANK, int.class), source.prototype)) || !Integer.valueOf(0).equals(call(method(type, "getInputSlot", TANK, int.class), source.prototype)) || !Integer.valueOf(1).equals(call(method(type, "getOutputSlot", TANK, int.class), source.prototype))) throw gap("TieredTank容器与显示槽声明变化");
            for (String method : new String[] {"doesFillContainers", "doesEmptyContainers", "canTankBeFilled", "canTankBeEmptied"}) if (!Boolean.TRUE.equals(call(method(type, method, type.getName(), boolean.class), source.prototype))) throw gap("TieredTank原生容器/单罐能力变化");
            shape(source.prototype);
        }
        ItemStack[] shape(Object meta) throws IOException { ItemStack[] slots = source.shape(meta); if (!Integer.valueOf(GregTechTieredTankProfile.capacity(source.id)).equals(call(capacity, meta))) throw gap("TieredTank当前容量与固定四型规格不符"); return slots; }
    }
    static ForgeBlockContent.HostEncodingGap gap(String reason) { return new ForgeBlockContent.HostEncodingGap(reason); }
}
