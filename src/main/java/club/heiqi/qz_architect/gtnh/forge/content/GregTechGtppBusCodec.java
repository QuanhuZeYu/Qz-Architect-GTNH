package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechGtppBusProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** exact原型、来源布局与normal操作分别固定；原recipe/context不进入能力准入。 */
final class GregTechGtppBusCodec {
    static final String INPUT = "gregtech.api.metatileentity.implementations.MTEHatchInputBus", OUTPUT = "gregtech.api.metatileentity.implementations.MTEHatchOutputBus";
    static final String HATCH = "gregtech.api.metatileentity.implementations.MTEHatch", TANK = "gregtech.api.metatileentity.implementations.MTEBasicTank",
        TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock", META = "gregtech.api.metatileentity.MetaTileEntity", COMMON = "gregtech.api.metatileentity.CommonMetaTileEntity";
    private GregTechGtppBusCodec() {}
    static final class SourceFacts {
        final Object prototype; final Class<?> type; final int id, tierValue, slots, metadata; final Object[] registry; final Field registryField, tier;
        final Method name, size, real; final Item product; final String productName; final int productId;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; type = prototype.getClass(); ClassLoader loader = type.getClassLoader();
            if (!GregTechGtppBusBinding.supported(prototype)) throw gap("GT++总线不是四个已核exact类");
            boolean input = GregTechGtppBusBinding.inputType(type.getName()); Class<?> parent = type;
            for (String owner : new String[] {type.getName(), input ? INPUT : OUTPUT, HATCH, TANK, TIERED, META, COMMON}) {
                if (parent != nativeClass(owner, loader)) throw gap("GT++总线exact父链变化：" + owner); parent = parent.getSuperclass();
            }
            Class<?> api = nativeClass("gregtech.api.GregTechAPI", loader); registryField = api.getField("METATILEENTITIES");
            field(registryField, api.getName(), nativeClass("[Lgregtech.api.interfaces.metatileentity.IMetaTileEntity;", loader), true, true); registry = (Object[]) registryField.get(null);
            int found = -1; for (int candidate = 30022; candidate <= 31047; candidate++) {
                if (GregTechGtppBusProfile.tier(candidate) < 0 || registry.length <= candidate || registry[candidate] != prototype) continue;
                if (found >= 0) throw gap("GT++总线原型重复注册"); found = candidate;
            }
            if (found < 0 || !type.getName().equals(GregTechGtppBusBinding.type(found))) throw gap("GT++总线注册ID与exact类不符");
            id = found; tierValue = GregTechGtppBusProfile.tier(id); slots = GregTechGtppBusProfile.inventorySlots(id);
            tier = type.getField("mTier"); field(tier, TIERED, byte.class, false, true);
            name = owned(type, "getMetaName", COMMON, String.class); size = GregTechInventoryAbi.size(type, COMMON); real = owned(type, "getRealInventory", COMMON, ItemStack[].class);
            field(type.getField("mInventory"), COMMON, ItemStack[].class, false, true);
            metadata = ((Byte) call(owned(type, "getTileEntityBaseType", TIERED, byte.class), prototype)).intValue();
            ItemStack stack = (ItemStack) call(owned(type, "getStackForm", META, ItemStack.class, long.class), prototype, 1L);
            if (stack == null || stack.stackSize != 1 || stack.getItemDamage() != id || stack.getTagCompound() != null || stack.getItem() == null
                || stack.getItem().getClass() != nativeClass("gregtech.common.blocks.ItemMachines", loader)) throw gap("GT++总线成品身份不符");
            product = stack.getItem(); productName = (String) Item.itemRegistry.getNameForObject(product); productId = Item.getIdFromItem(product);
            if (productName == null) throw gap("GT++总线成品没有命名身份"); shape(prototype);
        }
        void published() throws IOException {
            try { if (registryField.get(null) != registry || registry[id] != prototype || Item.itemRegistry.getObject(productName) != product || Item.getItemById(productId) != product) throw gap("GT++总线固定注册代际变化"); }
            catch (IllegalAccessException failure) { throw new IOException("GT++总线注册读取失败", failure); }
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
            this.source = source; Class<?> type = source.type; boolean input = GregTechGtppBusProfile.input(source.id); String parent = input ? INPUT : OUTPUT;
            owned(type, "saveNBTData", parent, void.class, NBTTagCompound.class); owned(type, "loadNBTData", parent, void.class, NBTTagCompound.class);
            GregTechInventoryAbi.get(type, COMMON); GregTechInventoryAbi.set(type, META);
            if (input) {
                for (String key : new String[] {"disableSort", "disableFilter", "disableLimited"}) field(type.getField(key), INPUT, boolean.class, false, false);
                owned(type, "initDefaultModes", INPUT, void.class, NBTTagCompound.class);
                if (!Boolean.TRUE.equals(call(owned(type, "allowSelectCircuit", INPUT, boolean.class), source.prototype))
                    || !Integer.valueOf(GregTechGtppBusProfile.circuitSlot(source.id)).equals(call(owned(type, "getCircuitSlot", type.getName(), int.class), source.prototype))) throw gap("GT++输入总线phantom布局变化");
            } else {
                owned(type, "getLockedItem", OUTPUT, ItemStack.class); owned(type, "setLockedItem", OUTPUT, void.class, ItemStack.class); owned(type, "clearLock", OUTPUT, void.class);
            }
            for (String method : new String[] {"doesFillContainers", "doesEmptyContainers", "canTankBeFilled", "canTankBeEmptied"})
                if (!Boolean.FALSE.equals(call(owned(type, method, HATCH, boolean.class), source.prototype))) throw gap("GT++总线出现未声明本地容器或罐能力");
        }
    }
    static Class<?> nativeClass(String name, ClassLoader loader) throws ClassNotFoundException, IOException {
        Class<?> type = Class.forName(name, false, loader); if (type != Class.forName(name, false, GregTechGtppBusCodec.class.getClassLoader())) throw gap("GT++固定classSpace变化：" + name); return type;
    }
    static Method owned(Class<?> type, String name, String owner, Class<?> result, Class<?>... args) throws ReflectiveOperationException, IOException {
        Method method = type.getMethod(name, args); if (!owner.equals(method.getDeclaringClass().getName()) || method.getReturnType() != result || !Modifier.isPublic(method.getModifiers()) || Modifier.isStatic(method.getModifiers())) throw gap("GT++公开方法声明变化：" + name); return method;
    }
    static void field(Field field, String owner, Class<?> type, boolean isStatic, boolean isFinal) throws IOException {
        int flags = field.getModifiers(); if (!owner.equals(field.getDeclaringClass().getName()) || field.getType() != type || !Modifier.isPublic(flags) || Modifier.isStatic(flags) != isStatic || Modifier.isFinal(flags) != isFinal) throw gap("GT++公开字段声明变化：" + field.getName());
    }
    static Object call(Method method, Object owner, Object... args) throws IOException {
        try { return method.invoke(owner, args); } catch (ReflectiveOperationException | RuntimeException failure) { throw new IOException("GT++原生调用失败：" + method.getName(), ForgeGregTechMachines.cause(failure)); }
    }
    static ForgeBlockContent.HostEncodingGap gap(String reason) { return new ForgeBlockContent.HostEncodingGap(reason); }
}
