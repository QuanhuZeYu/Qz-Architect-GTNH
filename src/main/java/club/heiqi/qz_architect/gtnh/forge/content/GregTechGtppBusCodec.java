package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechGtppBusProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** exact原型、来源布局与normal操作分别固定；原recipe/context不进入能力准入。 */
final class GregTechGtppBusCodec {
    static final String INPUT = "gregtech.api.metatileentity.implementations.MTEHatchInputBus";
    static final String HATCH = "gregtech.api.metatileentity.implementations.MTEHatch",
        TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock", META = "gregtech.api.metatileentity.MetaTileEntity", COMMON = "gregtech.api.metatileentity.CommonMetaTileEntity";

    private GregTechGtppBusCodec() {}
    static final class SourceFacts {
        final Object prototype; final Class<?> type; final int id, tierValue, slots, metadata; final GregTechMetaFacts.Registry registry; final Field tier;
        final Method name, size, real; final Item product; final String productName; final int productId;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; type = prototype.getClass(); ClassLoader loader = type.getClassLoader();
            if (!GregTechGtppBusBinding.supported(prototype)) throw gap("GT++总线不是四个已核exact类");
            name = method(type, "getMetaName", COMMON, String.class);
            id = GregTechGtppBusProfile.nativeId((String) call(name, prototype));
            if (id < 0 || !type.getName().equals(GregTechGtppBusBinding.type(id))) throw gap("GT++总线注册ID与exact类不符");
            registry = GregTechMetaFacts.registry(prototype, type.getName(), id, GregTechGtppBusProfile.machine(id), "GT++总线");
            tierValue = GregTechGtppBusProfile.tier(id); slots = GregTechGtppBusProfile.inventorySlots(id);
            tier = field(type, "mTier", TIERED, byte.class);
            size = GregTechInventoryAbi.size(type, COMMON); real = method(type, "getRealInventory", COMMON, ItemStack[].class);
            field(type, "mInventory", COMMON, ItemStack[].class);
            metadata = ((Byte) call(method(type, "getTileEntityBaseType", TIERED, byte.class), prototype)).intValue();
            ItemStack stack = (ItemStack) call(method(type, "getStackForm", META, ItemStack.class, long.class), prototype, 1L);
            if (stack == null || stack.stackSize != 1 || stack.getItemDamage() != id || stack.getTagCompound() != null || stack.getItem() == null
                || stack.getItem().getClass() != nativeClass("gregtech.common.blocks.ItemMachines", loader)) throw gap("GT++总线成品身份不符");
            product = stack.getItem(); productName = (String) Item.itemRegistry.getNameForObject(product); productId = Item.getIdFromItem(product);
            if (productName == null) throw gap("GT++总线成品没有命名身份"); shape(prototype);
        }
        void published() throws IOException {
            registry.published("GT++总线");
            if (Item.itemRegistry.getObject(productName) != product || Item.getItemById(productId) != product) throw gap("GT++总线固定注册代际变化");
        }
        void definition(ForgeGregTechMachines.Definition definition) throws IOException {
            published(); if (definition == null || definition.prototype() != prototype || definition.id != id || definition.baseType != metadata || definition.pipe
                || !GregTechGtppBusProfile.machine(id).equals(definition.nativeCanonical)) throw gap("GT++总线Definition与固定原型不符");
            ItemStack stack = definition.stack(); if (stack.getItem() != product || stack.getItemDamage() != id || stack.stackSize != 1 || stack.getTagCompound() != null) throw gap("GT++总线成品定义变化");
        }
        ItemStack[] shape(Object meta) throws IOException {
            published(); if (meta == null || meta.getClass() != type || !(meta instanceof IInventory) || !GregTechGtppBusProfile.machine(id).equals(call(name, meta)) || !Integer.valueOf(slots).equals(call(size, meta))) throw gap("GT++总线本地类型/槽数/命名变化");
            Object raw = call(real, meta);
            try { if (!(raw instanceof ItemStack[]) || ((ItemStack[]) raw).length != slots || tier.getByte(meta) != tierValue) throw gap("GT++总线backing或等级变化"); }
            catch (IllegalAccessException failure) { throw new IOException("GT++总线布局读取失败", failure); }
            return (ItemStack[]) raw;
        }
    }
    static final class OperationFacts {
        final SourceFacts source;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source; Class<?> type = source.type; boolean input = GregTechGtppBusProfile.input(source.id);

            if (input) {
                for (String key : new String[] {"disableSort", "disableFilter", "disableLimited"}) field(type, key, INPUT, boolean.class);

                if (!Boolean.TRUE.equals(call(method(type, "allowSelectCircuit", INPUT, boolean.class), source.prototype))
                    || !Integer.valueOf(GregTechGtppBusProfile.circuitSlot(source.id)).equals(call(method(type, "getCircuitSlot", type.getName(), int.class), source.prototype))) throw gap("GT++输入总线phantom布局变化");
            }
            for (String method : new String[] {"doesFillContainers", "doesEmptyContainers", "canTankBeFilled", "canTankBeEmptied"})
                if (!Boolean.FALSE.equals(call(method(type, method, HATCH, boolean.class), source.prototype))) throw gap("GT++总线出现未声明本地容器或罐能力");
        }
    }
    static ForgeBlockContent.HostEncodingGap gap(String reason) { return new ForgeBlockContent.HostEncodingGap(reason); }
}
