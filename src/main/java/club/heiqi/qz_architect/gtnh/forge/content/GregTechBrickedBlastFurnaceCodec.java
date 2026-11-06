package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechBrickedBlastFurnaceProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 只固定原始140砖高炉；来源布局与库存操作ABI分别持有，不探测结构或运行阶段。 */
final class GregTechBrickedBlastFurnaceCodec {
    static final String TYPE = "gregtech.common.tileentities.machines.multi.MTEBrickedBlastFurnace",
        META = "gregtech.api.metatileentity.MetaTileEntity", COMMON = "gregtech.api.metatileentity.CommonMetaTileEntity",
        BASE = "gregtech.api.metatileentity.BaseMetaTileEntity", TILE = "gregtech.api.interfaces.tileentity.IGregTechTileEntity",
        MTE = "gregtech.api.interfaces.metatileentity.IMetaTileEntity", GT = "gregtech.api.GregTechAPI";
    private GregTechBrickedBlastFurnaceCodec() {}
    static Class<?> nativeClass(String name) throws ClassNotFoundException { return Class.forName(name, false, GregTechBrickedBlastFurnaceCodec.class.getClassLoader()); }
    static Method method(Class<?> type, String name, String owner, Class<?> result, Class<?>... arguments) throws ReflectiveOperationException, IOException {
        Method method = type.getMethod(name, arguments); int flags = method.getModifiers();
        if (!owner.equals(method.getDeclaringClass().getName()) || method.getReturnType() != result || !Modifier.isPublic(flags) || Modifier.isStatic(flags)) throw gap("砖高炉最近方法声明变化：" + name);
        return method;
    }
    static Object call(Method method, Object target, Object... args) throws IOException {
        try { return method.invoke(target, args); }
        catch (ReflectiveOperationException invalid) { throw new IOException("砖高炉正常调用失败：" + method.getName(), ForgeGregTechMachines.cause(invalid)); }
    }
    static Object read(Field field, Object target) throws IOException {
        try { return field.get(target); } catch (IllegalAccessException invalid) { throw gap("砖高炉固定事实不可读：" + field.getName()); }
    }
    private static void constant(Class<?> type, String name, int expected) throws ReflectiveOperationException, IOException {
        Field field = type.getField(name); int flags = field.getModifiers();
        if (!TYPE.equals(field.getDeclaringClass().getName()) || field.getType() != int.class || !Modifier.isPublic(flags) || !Modifier.isStatic(flags) || !Modifier.isFinal(flags) || ((Integer) read(field, null)).intValue() != expected) throw gap("砖高炉原生槽声明变化：" + name);
    }
    static final class SourceFacts {
        final Object prototype; final Class<?> type; final Object[] table; final Field registry, inventory;
        final Method name, real, getter, size;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; type = prototype.getClass();
            if (type != nativeClass(TYPE)) throw gap("砖高炉来源classSpace不符");
            name = method(type, "getMetaName", COMMON, String.class);
            registry = nativeClass(GT).getField("METATILEENTITIES"); int flags = registry.getModifiers(); Object registered = read(registry, null);
            if (!GT.equals(registry.getDeclaringClass().getName()) || !Modifier.isPublic(flags) || !Modifier.isStatic(flags) || !Modifier.isFinal(flags) || registry.getType() != nativeClass("[Lgregtech.api.interfaces.metatileentity.IMetaTileEntity;") || !(registered instanceof Object[])) throw gap("砖高炉注册表声明变化");
            table = (Object[]) registered; int found = -1;
            for (int index = 0; index < table.length; index++) if (table[index] == prototype) { if (found >= 0) throw gap("砖高炉注册原型不唯一"); found = index; }
            if (found != GregTechBrickedBlastFurnaceProfile.NATIVE_ID || !GregTechBrickedBlastFurnaceProfile.CANONICAL.equals(call(name, prototype))) throw gap("砖高炉不属于已核140注册成品");
            constant(type, "INPUT_SLOTS", GregTechBrickedBlastFurnaceProfile.INPUT_SLOTS); constant(type, "OUTPUT_SLOTS", GregTechBrickedBlastFurnaceProfile.SLOTS - GregTechBrickedBlastFurnaceProfile.INPUT_SLOTS);
            inventory = type.getField("mInventory"); flags = inventory.getModifiers();
            if (!COMMON.equals(inventory.getDeclaringClass().getName()) || inventory.getType() != ItemStack[].class || !Modifier.isPublic(flags) || Modifier.isStatic(flags) || !Modifier.isFinal(flags)) throw gap("砖高炉真实backing声明变化");
            real = method(type, "getRealInventory", COMMON, ItemStack[].class); getter = GregTechInventoryAbi.get(type, COMMON); size = GregTechInventoryAbi.size(type, COMMON); layout(prototype);
        }
        void published() throws IOException {
            if (read(registry, null) != table || table[GregTechBrickedBlastFurnaceProfile.NATIVE_ID] != prototype) throw gap("砖高炉固定注册代次变化");
            layout(prototype);
        }
        void definition(ForgeGregTechMachines.Definition definition, Object binding) throws IOException {
            published();
            if (definition == null || definition.prototype() != prototype || definition.id != GregTechBrickedBlastFurnaceProfile.NATIVE_ID || !GregTechBrickedBlastFurnaceProfile.CANONICAL.equals(definition.nativeCanonical) || definition.pipe || definition.circuitSlot != -1 || definition.profiles.binding(GregTechBrickedBlastFurnaceProfile.ID) != binding) throw gap("砖高炉不属于本用途固定Definition");
        }
        ItemStack[] layout(Object value) throws IOException {
            if (value == null || value.getClass() != type || !(value instanceof IInventory) || !GregTechBrickedBlastFurnaceProfile.CANONICAL.equals(call(name, value)) || ((Integer) call(size, value)).intValue() != GregTechBrickedBlastFurnaceProfile.SLOTS) throw gap("砖高炉来源身份或六槽布局变化");
            Object array = read(inventory, value);
            if (!(array instanceof ItemStack[]) || ((ItemStack[]) array).length != GregTechBrickedBlastFurnaceProfile.SLOTS || call(real, value) != array) throw gap("砖高炉六槽真实backing变化");
            for (int slot = 0; slot < GregTechBrickedBlastFurnaceProfile.SLOTS; slot++) if (call(getter, value, slot) != ((ItemStack[]) array)[slot]) throw gap("砖高炉正常getter与真实backing不符");
            return (ItemStack[]) array;
        }
    }
    static final class OperationFacts {
        final SourceFacts source; final Class<?> carrier; final Method base, baseMeta, baseId, setter, predicate, limit, stack, baseType;
        final Item product; final String productName; final int productId, metadata;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source; Class<?> type = source.type;
            if (type.getSuperclass() != nativeClass(META) || nativeClass(META).getSuperclass() != nativeClass(COMMON)) throw gap("砖高炉固定父链变化");
            base = method(type, "getBaseMetaTileEntity", META, nativeClass(TILE)); carrier = nativeClass(BASE);
            baseMeta = method(carrier, "getMetaTileEntity", BASE, nativeClass(MTE)); baseId = method(carrier, "getMetaTileID", BASE, int.class);
            setter = GregTechInventoryAbi.set(type, META);
            Method resolved;
            try { resolved = method(type, "isItemValidForSlot", COMMON, boolean.class, int.class, ItemStack.class); }
            catch (NoSuchMethodException developmentNameUnavailable) { resolved = method(type, "func_94041_b", COMMON, boolean.class, int.class, ItemStack.class); }
            predicate = resolved;
            try { resolved = method(type, "getInventoryStackLimit", COMMON, int.class); }
            catch (NoSuchMethodException developmentNameUnavailable) { resolved = method(type, "func_70297_j_", COMMON, int.class); }
            limit = resolved;
            method(type, "onContentsChanged", META, void.class, int.class); method(type, "initDefaultModes", COMMON, void.class, NBTTagCompound.class);
            method(type, "newMetaEntity", TYPE, nativeClass(META), nativeClass(TILE));
            method(type, "saveNBTData", TYPE, void.class, NBTTagCompound.class); method(type, "loadNBTData", TYPE, void.class, NBTTagCompound.class);
            stack = method(type, "getStackForm", META, ItemStack.class, long.class); baseType = method(type, "getTileEntityBaseType", TYPE, byte.class);
            ItemStack item = (ItemStack) call(stack, source.prototype, 1L);
            if (item == null || item.stackSize != 1 || item.getItemDamage() != GregTechBrickedBlastFurnaceProfile.NATIVE_ID || item.hasTagCompound() || item.getItem() == null || item.getItem().getClass() != nativeClass("gregtech.common.blocks.ItemMachines")) throw gap("砖高炉缺少原注册成品");
            product = item.getItem(); productName = (String) Item.itemRegistry.getNameForObject(product); productId = Item.getIdFromItem(product);
            metadata = ((Byte) call(baseType, source.prototype)).intValue(); shape(source.prototype, true);
        }
        void shape(Object value, boolean detached) throws IOException {
            source.published(); source.layout(value);
            if (productName == null || Item.itemRegistry.getObject(productName) != product || Item.getItemById(productId) != product || ((Byte) call(baseType, value)).intValue() != metadata || ((Integer) call(limit, value)).intValue() != 64) throw gap("砖高炉成品注册、metadata或槽上限变化");
            Object linked = call(base, value);
            if (linked == null || linked.getClass() != carrier || !(linked instanceof TileEntity) || call(baseMeta, linked) != value || ((Number) call(baseId, linked)).intValue() != GregTechBrickedBlastFurnaceProfile.NATIVE_ID) throw gap("砖高炉载体身份变化");
            TileEntity tile = (TileEntity) linked; World world = tile.getWorldObj();
            if (world == null) { if (!detached) throw gap("砖高炉现场缺少世界"); }
            else if (world.isRemote || tile.isInvalid() || world.getTileEntity(tile.xCoord, tile.yCoord, tile.zCoord) != tile || world.getBlockMetadata(tile.xCoord, tile.yCoord, tile.zCoord) != metadata) throw gap("砖高炉现场或metadata变化");
            ItemStack item = (ItemStack) call(stack, value, 1L);
            if (item == null || item.getItem() != product || item.stackSize != 1 || item.getItemDamage() != GregTechBrickedBlastFurnaceProfile.NATIVE_ID || item.hasTagCompound()) throw gap("砖高炉原成品身份变化");
        }
        int limit(Object value, ItemStack item) throws IOException { return Math.min(((Integer) call(limit, value)).intValue(), item == null ? 64 : item.getMaxStackSize()); }
        boolean accepts(Object value, int slot, ItemStack item) throws IOException {
            if (item == null) return true;
            if (slot >= GregTechBrickedBlastFurnaceProfile.INPUT_SLOTS || item.getItem() == null || item.stackSize <= 0 || item.stackSize > limit(value, item)) return false;
            return (Boolean) call(predicate, value, slot, item.copy());
        }
    }
    static ForgeBlockContent.HostEncodingGap gap(String detail) { return new ForgeBlockContent.HostEncodingGap(detail); }
}
