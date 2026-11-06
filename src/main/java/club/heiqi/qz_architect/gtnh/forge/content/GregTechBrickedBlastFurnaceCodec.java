package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import static club.heiqi.qz_architect.gtnh.forge.content.GregTechMetaFacts.META;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechBrickedBlastFurnaceProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 只固定原始140砖高炉；来源布局与库存操作ABI分别持有，不探测结构或运行阶段。 */
final class GregTechBrickedBlastFurnaceCodec {
    static final String TYPE = "gregtech.common.tileentities.machines.multi.MTEBrickedBlastFurnace", COMMON = GregTechMetaFacts.COMMON;
    private GregTechBrickedBlastFurnaceCodec() {}
    private static void constant(Class<?> type, String name, int expected) throws ReflectiveOperationException, IOException {
        Field field = type.getField(name); int flags = field.getModifiers();
        if (!TYPE.equals(field.getDeclaringClass().getName()) || field.getType() != int.class || !Modifier.isPublic(flags)
            || !Modifier.isStatic(flags) || !Modifier.isFinal(flags) || ((Integer) read(field, null)).intValue() != expected)
            throw gap("砖高炉原生槽声明变化：" + name);
    }
    static final class SourceFacts {
        final Object prototype; final Class<?> type; final GregTechMetaFacts.Registry registry;
        final Field inventory; final Method name, real, getter, size;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; type = prototype.getClass();
            registry = GregTechMetaFacts.registry(prototype, TYPE, GregTechBrickedBlastFurnaceProfile.NATIVE_ID,
                GregTechBrickedBlastFurnaceProfile.CANONICAL, "砖高炉");
            name = registry.name;
            constant(type, "INPUT_SLOTS", GregTechBrickedBlastFurnaceProfile.INPUT_SLOTS);
            constant(type, "OUTPUT_SLOTS", GregTechBrickedBlastFurnaceProfile.SLOTS - GregTechBrickedBlastFurnaceProfile.INPUT_SLOTS);
            inventory = type.getField("mInventory"); int flags = inventory.getModifiers();
            if (!COMMON.equals(inventory.getDeclaringClass().getName()) || inventory.getType() != ItemStack[].class
                || !Modifier.isPublic(flags) || Modifier.isStatic(flags) || !Modifier.isFinal(flags))
                throw gap("砖高炉真实backing声明变化");
            real = method(type, "getRealInventory", COMMON, ItemStack[].class);
            getter = GregTechInventoryAbi.get(type, COMMON); size = GregTechInventoryAbi.size(type, COMMON);
            layout(prototype);
        }
        void published() throws IOException { registry.published("砖高炉"); layout(prototype); }
        void definition(ForgeGregTechMachines.Definition definition, Object binding) throws IOException {
            published();
            if (definition == null || definition.prototype() != prototype || definition.id != GregTechBrickedBlastFurnaceProfile.NATIVE_ID
                || !GregTechBrickedBlastFurnaceProfile.CANONICAL.equals(definition.nativeCanonical) || definition.pipe
                || definition.circuitSlot != -1 || definition.profiles.binding(GregTechBrickedBlastFurnaceProfile.ID) != binding)
                throw gap("砖高炉不属于本用途固定Definition");
        }
        ItemStack[] layout(Object value) throws IOException {
            if (value == null || value.getClass() != type || !(value instanceof IInventory)
                || !GregTechBrickedBlastFurnaceProfile.CANONICAL.equals(call(name, value))
                || ((Integer) call(size, value)).intValue() != GregTechBrickedBlastFurnaceProfile.SLOTS)
                throw gap("砖高炉来源身份或六槽布局变化");
            Object array = read(inventory, value);
            if (!(array instanceof ItemStack[]) || ((ItemStack[]) array).length != GregTechBrickedBlastFurnaceProfile.SLOTS || call(real, value) != array)
                throw gap("砖高炉六槽真实backing变化");
            for (int slot = 0; slot < GregTechBrickedBlastFurnaceProfile.SLOTS; slot++)
                if (call(getter, value, slot) != ((ItemStack[]) array)[slot]) throw gap("砖高炉正常getter与真实backing不符");
            return (ItemStack[]) array;
        }
    }
    static final class OperationFacts {
        final SourceFacts source; final GregTechMetaFacts.Carrier carrier;
        final Method base, setter, predicate, limit, stack, baseType;
        final Item product; final String productName; final int productId, metadata;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source; Class<?> type = source.type;
            if (type.getSuperclass() != nativeClass(META) || nativeClass(META).getSuperclass() != nativeClass(COMMON))
                throw gap("砖高炉固定父链变化");
            carrier = GregTechMetaFacts.carrier(type); base = carrier.base;
            setter = GregTechInventoryAbi.set(type, META);
            Method resolved;
            try { resolved = method(type, "isItemValidForSlot", COMMON, boolean.class, int.class, ItemStack.class); }
            catch (NoSuchMethodException developmentNameUnavailable) { resolved = method(type, "func_94041_b", COMMON, boolean.class, int.class, ItemStack.class); }
            predicate = resolved;
            try { resolved = method(type, "getInventoryStackLimit", COMMON, int.class); }
            catch (NoSuchMethodException developmentNameUnavailable) { resolved = method(type, "func_70297_j_", COMMON, int.class); }
            limit = resolved;
            method(type, "onContentsChanged", META, void.class, int.class);
            method(type, "initDefaultModes", COMMON, void.class, NBTTagCompound.class);
            method(type, "newMetaEntity", TYPE, nativeClass(META), nativeClass(GregTechMetaFacts.TILE));
            method(type, "saveNBTData", TYPE, void.class, NBTTagCompound.class);
            method(type, "loadNBTData", TYPE, void.class, NBTTagCompound.class);
            stack = method(type, "getStackForm", META, ItemStack.class, long.class);
            baseType = method(type, "getTileEntityBaseType", TYPE, byte.class);
            ItemStack item = (ItemStack) call(stack, source.prototype, 1L);
            if (item == null || item.stackSize != 1 || item.getItemDamage() != GregTechBrickedBlastFurnaceProfile.NATIVE_ID
                || item.hasTagCompound() || item.getItem() == null
                || item.getItem().getClass() != nativeClass("gregtech.common.blocks.ItemMachines"))
                throw gap("砖高炉缺少原注册成品");
            product = item.getItem(); productName = (String) Item.itemRegistry.getNameForObject(product);
            productId = Item.getIdFromItem(product);
            metadata = ((Byte) call(baseType, source.prototype)).intValue();
            shape(source.prototype, true);
        }
        void shape(Object value, boolean detached) throws IOException {
            source.published(); source.layout(value);
            if (productName == null || Item.itemRegistry.getObject(productName) != product || Item.getItemById(productId) != product
                || ((Byte) call(baseType, value)).intValue() != metadata || ((Integer) call(limit, value)).intValue() != 64)
                throw gap("砖高炉成品注册、metadata或槽上限变化");
            carrier.live(value, GregTechBrickedBlastFurnaceProfile.NATIVE_ID, metadata, detached, "砖高炉");
            ItemStack item = (ItemStack) call(stack, value, 1L);
            if (item == null || item.getItem() != product || item.stackSize != 1
                || item.getItemDamage() != GregTechBrickedBlastFurnaceProfile.NATIVE_ID || item.hasTagCompound())
                throw gap("砖高炉原成品身份变化");
        }
        int limit(Object value, ItemStack item) throws IOException {
            return Math.min(((Integer) call(limit, value)).intValue(), item == null ? 64 : item.getMaxStackSize());
        }
        boolean accepts(Object value, int slot, ItemStack item) throws IOException {
            if (item == null) return true;
            if (slot >= GregTechBrickedBlastFurnaceProfile.INPUT_SLOTS || item.getItem() == null || item.stackSize <= 0
                || item.stackSize > limit(value, item)) return false;
            return (Boolean) call(predicate, value, slot, item.copy());
        }
    }
    static ForgeBlockContent.HostEncodingGap gap(String detail) { return new ForgeBlockContent.HostEncodingGap(detail); }
}
