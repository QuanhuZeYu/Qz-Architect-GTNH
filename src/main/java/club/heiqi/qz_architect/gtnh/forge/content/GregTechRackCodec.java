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
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechRackProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 机架固定来源与真实库存操作分离；运行缓存不读取、不恢复、不作资格门槛。 */
final class GregTechRackCodec {
    static final String TYPE = "tectech.thing.metaTileEntity.hatch.MTEHatchRack", HATCH = "gregtech.api.metatileentity.implementations.MTEHatch",
        TANK = "gregtech.api.metatileentity.implementations.MTEBasicTank", TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock",
        META = "gregtech.api.metatileentity.MetaTileEntity", COMMON = "gregtech.api.metatileentity.CommonMetaTileEntity",
        BASE = "gregtech.api.metatileentity.BaseMetaTileEntity", TILE = "gregtech.api.interfaces.tileentity.IGregTechTileEntity",
        MTE = "gregtech.api.interfaces.metatileentity.IMetaTileEntity", GT = "gregtech.api.GregTechAPI";
    private GregTechRackCodec() {}
    static Class<?> nativeClass(String name) throws ClassNotFoundException { return Class.forName(name, false, GregTechRackCodec.class.getClassLoader()); }
    static Method method(Class<?> type, String name, String owner, Class<?> result, Class<?>... arguments) throws ReflectiveOperationException, IOException {
        Method method = type.getMethod(name, arguments); int flags = method.getModifiers();
        if (!owner.equals(method.getDeclaringClass().getName()) || method.getReturnType() != result || !Modifier.isPublic(flags) || Modifier.isStatic(flags)) throw gap("机架最近方法声明变化：" + name);
        return method;
    }
    static Field field(Class<?> type, String name, String owner, Class<?> result) throws ReflectiveOperationException, IOException {
        Field field = type.getField(name); int flags = field.getModifiers();
        if (!owner.equals(field.getDeclaringClass().getName()) || field.getType() != result || !Modifier.isPublic(flags) || Modifier.isStatic(flags)) throw gap("机架字段声明变化：" + name);
        return field;
    }
    static Object call(Method method, Object target, Object... args) throws IOException {
        try { return method.invoke(target, args); }
        catch (ReflectiveOperationException invalid) { throw new IOException("机架正常调用失败：" + method.getName(), ForgeGregTechMachines.cause(invalid)); }
    }
    static Object read(Field field, Object target) throws IOException {
        try { return field.get(target); } catch (IllegalAccessException invalid) { throw gap("机架固定事实不可读：" + field.getName()); }
    }
    static final class SourceFacts {
        final Object prototype; final Class<?> type; final Object[] table;
        final Field registry, tier, inventory; final Method name, real, getter, size;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; type = prototype.getClass();
            if (type != nativeClass(TYPE)) throw gap("机架来源classSpace不符");
            name = method(type, "getMetaName", COMMON, String.class);
            registry = nativeClass(GT).getField("METATILEENTITIES"); int flags = registry.getModifiers(); Object registered = registry.get(null);
            if (!GT.equals(registry.getDeclaringClass().getName()) || !Modifier.isPublic(flags) || !Modifier.isStatic(flags) || !Modifier.isFinal(flags) || registry.getType() != nativeClass("[Lgregtech.api.interfaces.metatileentity.IMetaTileEntity;") || !(registered instanceof Object[])) throw gap("机架注册表声明变化");
            table = (Object[]) registered; int found = -1;
            for (int index = 0; index < table.length; index++) if (table[index] == prototype) { if (found >= 0) throw gap("机架注册原型不唯一"); found = index; }
            if (found != GregTechRackProfile.NATIVE_ID || !GregTechRackProfile.CANONICAL.equals(call(name, prototype))) throw gap("机架不属于已核注册成品");
            tier = field(type, "mTier", TIERED, byte.class); inventory = field(type, "mInventory", COMMON, ItemStack[].class);
            if (!Modifier.isFinal(tier.getModifiers()) || !Modifier.isFinal(inventory.getModifiers())) throw gap("机架固定tier或backing声明变化");
            real = method(type, "getRealInventory", COMMON, ItemStack[].class); getter = GregTechInventoryAbi.get(type, COMMON);
            size = GregTechInventoryAbi.size(type, TYPE); layout(prototype);
        }
        void published() throws IOException {
            if (read(registry, null) != table || table[GregTechRackProfile.NATIVE_ID] != prototype) throw gap("机架固定注册代次变化");
            layout(prototype);
        }
        void definition(ForgeGregTechMachines.Definition definition, Object binding) throws IOException {
            published();
            if (definition == null || definition.prototype() != prototype || definition.id != GregTechRackProfile.NATIVE_ID || !GregTechRackProfile.CANONICAL.equals(definition.nativeCanonical) || definition.pipe || definition.circuitSlot != -1 || definition.profiles.binding(GregTechRackProfile.ID) != binding) throw gap("机架不属于本用途固定Definition");
        }
        ItemStack[] layout(Object value) throws IOException {
            if (value == null || value.getClass() != type || !(value instanceof IInventory) || !GregTechRackProfile.CANONICAL.equals(call(name, value)) || ((Byte) read(tier, value)).intValue() != GregTechRackProfile.TIER) throw gap("机架来源身份或tier变化");
            Object array = read(inventory, value);
            if (!(array instanceof ItemStack[]) || ((ItemStack[]) array).length != GregTechRackProfile.SLOTS || call(real, value) != array) throw gap("机架真实backing布局变化");
            // 原size会为防掉落在热/工作态返回0；这里只核固定声明，真实四槽从backing与getter取得。
            for (int slot = 0; slot < GregTechRackProfile.SLOTS; slot++) if (call(getter, value, slot) != ((ItemStack[]) array)[slot]) throw gap("机架正常getter与真实backing不符");
            return (ItemStack[]) array;
        }
    }
    static final class OperationFacts {
        final SourceFacts source; final Class<?> carrier; final Method base, baseMeta, baseId, setter, limit, stack, baseType, valid;
        final Item product; final String productName; final int productId, metadata;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source; Class<?> type = source.type;
            if (type.getSuperclass() != nativeClass(HATCH) || nativeClass(HATCH).getSuperclass() != nativeClass(TANK) || nativeClass(TANK).getSuperclass() != nativeClass(TIERED) || nativeClass(TIERED).getSuperclass() != nativeClass(META) || nativeClass(META).getSuperclass() != nativeClass(COMMON)) throw gap("机架固定父链变化");
            base = method(type, "getBaseMetaTileEntity", META, nativeClass(TILE)); carrier = nativeClass(BASE);
            baseMeta = method(carrier, "getMetaTileEntity", BASE, nativeClass(MTE)); baseId = method(carrier, "getMetaTileID", BASE, int.class);
            setter = GregTechInventoryAbi.set(type, META);
            Method resolved;
            try { resolved = method(type, "getInventoryStackLimit", TYPE, int.class); }
            catch (NoSuchMethodException developmentNameUnavailable) { resolved = method(type, "func_70297_j_", TYPE, int.class); }
            limit = resolved;
            method(type, "onContentsChanged", META, void.class, int.class);
            method(type, "initDefaultModes", COMMON, void.class, NBTTagCompound.class);
            method(type, "newMetaEntity", TYPE, nativeClass(META), nativeClass(TILE));
            method(type, "saveNBTData", TYPE, void.class, NBTTagCompound.class); method(type, "loadNBTData", TYPE, void.class, NBTTagCompound.class);
            valid = method(type, "isValidItem", TYPE, boolean.class, ItemStack.class);
            method(type, "getCapacity", COMMON, int.class); method(type, "canTankBeFilled", HATCH, boolean.class); method(type, "canTankBeEmptied", HATCH, boolean.class);
            stack = method(type, "getStackForm", META, ItemStack.class, long.class); baseType = method(type, "getTileEntityBaseType", TIERED, byte.class);
            ItemStack item = (ItemStack) call(stack, source.prototype, 1L);
            if (item == null || item.stackSize != 1 || item.getItemDamage() != GregTechRackProfile.NATIVE_ID || item.hasTagCompound() || item.getItem() == null || item.getItem().getClass() != nativeClass("gregtech.common.blocks.ItemMachines")) throw gap("机架缺少原注册成品");
            product = item.getItem(); productName = (String) Item.itemRegistry.getNameForObject(product); productId = Item.getIdFromItem(product);
            metadata = ((Byte) call(baseType, source.prototype)).intValue(); shape(source.prototype, true);
        }
        void shape(Object value, boolean detached) throws IOException {
            source.published(); source.layout(value);
            if (productName == null || Item.itemRegistry.getObject(productName) != product || Item.getItemById(productId) != product || ((Byte) call(baseType, value)).intValue() != metadata || ((Integer) call(limit, value)).intValue() != 1) throw gap("机架成品注册、metadata或单件上限变化");
            Object linked = call(base, value);
            if (linked == null || linked.getClass() != carrier || !(linked instanceof TileEntity) || call(baseMeta, linked) != value || ((Number) call(baseId, linked)).intValue() != GregTechRackProfile.NATIVE_ID) throw gap("机架载体身份变化");
            TileEntity tile = (TileEntity) linked; World world = tile.getWorldObj();
            if (world == null) { if (!detached) throw gap("机架现场缺少世界"); }
            else if (world.isRemote || tile.isInvalid() || world.getTileEntity(tile.xCoord, tile.yCoord, tile.zCoord) != tile || world.getBlockMetadata(tile.xCoord, tile.yCoord, tile.zCoord) != metadata) throw gap("机架现场或metadata变化");
            ItemStack item = (ItemStack) call(stack, value, 1L);
            if (item == null || item.getItem() != product || item.stackSize != 1 || item.getItemDamage() != GregTechRackProfile.NATIVE_ID || item.hasTagCompound()) throw gap("机架原成品身份变化");
        }
        boolean accepts(Object value, ItemStack item) throws IOException {
            if (item == null) return true;
            if (item.getItem() == null || item.stackSize != 1 || item.getMaxStackSize() < 1) return false;
            // 仅正差写入调用原GUI的动态硬件准入；不复制计算表，也不枚举既有物品。
            return (Boolean) call(valid, value, item.copy());
        }
    }
    static ForgeBlockContent.HostEncodingGap gap(String detail) { return new ForgeBlockContent.HostEncodingGap(detail); }
}
