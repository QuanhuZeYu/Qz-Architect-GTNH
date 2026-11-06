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
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechRackProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 机架固定来源与真实库存操作分离；运行缓存不读取、不恢复、不作资格门槛。 */
final class GregTechRackCodec {
    static final String TYPE = "tectech.thing.metaTileEntity.hatch.MTEHatchRack", HATCH = "gregtech.api.metatileentity.implementations.MTEHatch",
        TANK = "gregtech.api.metatileentity.implementations.MTEBasicTank", TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock",
        META = GregTechMetaFacts.META, COMMON = GregTechMetaFacts.COMMON;
    private GregTechRackCodec() {}
    static Field field(Class<?> type, String name, String owner, Class<?> result) throws ReflectiveOperationException, IOException {
        Field field = type.getField(name); int flags = field.getModifiers();
        if (!owner.equals(field.getDeclaringClass().getName()) || field.getType() != result || !Modifier.isPublic(flags) || Modifier.isStatic(flags))
            throw gap("机架字段声明变化：" + name);
        return field;
    }
    static final class SourceFacts {
        final Object prototype; final Class<?> type; final GregTechMetaFacts.Registry registry;
        final Field tier, inventory; final Method name, real, getter, size;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; type = prototype.getClass();
            registry = GregTechMetaFacts.registry(prototype, TYPE, GregTechRackProfile.NATIVE_ID, GregTechRackProfile.CANONICAL, "机架");
            name = registry.name;
            tier = field(type, "mTier", TIERED, byte.class); inventory = field(type, "mInventory", COMMON, ItemStack[].class);
            if (!Modifier.isFinal(tier.getModifiers()) || !Modifier.isFinal(inventory.getModifiers())) throw gap("机架固定tier或backing声明变化");
            real = method(type, "getRealInventory", COMMON, ItemStack[].class);
            getter = GregTechInventoryAbi.get(type, COMMON); size = GregTechInventoryAbi.size(type, TYPE);
            layout(prototype);
        }
        void published() throws IOException { registry.published("机架"); layout(prototype); }
        void definition(ForgeGregTechMachines.Definition definition, Object binding) throws IOException {
            published();
            if (definition == null || definition.prototype() != prototype || definition.id != GregTechRackProfile.NATIVE_ID
                || !GregTechRackProfile.CANONICAL.equals(definition.nativeCanonical) || definition.pipe || definition.circuitSlot != -1
                || definition.profiles.binding(GregTechRackProfile.ID) != binding) throw gap("机架不属于本用途固定Definition");
        }
        ItemStack[] layout(Object value) throws IOException {
            if (value == null || value.getClass() != type || !(value instanceof IInventory)
                || !GregTechRackProfile.CANONICAL.equals(call(name, value)) || ((Byte) read(tier, value)).intValue() != GregTechRackProfile.TIER)
                throw gap("机架来源身份或tier变化");
            Object array = read(inventory, value);
            if (!(array instanceof ItemStack[]) || ((ItemStack[]) array).length != GregTechRackProfile.SLOTS || call(real, value) != array)
                throw gap("机架真实backing布局变化");
            // 原size会为防掉落在热/工作态返回0；这里只核固定声明，真实四槽从backing与getter取得。
            for (int slot = 0; slot < GregTechRackProfile.SLOTS; slot++)
                if (call(getter, value, slot) != ((ItemStack[]) array)[slot]) throw gap("机架正常getter与真实backing不符");
            return (ItemStack[]) array;
        }
    }
    static final class OperationFacts {
        final SourceFacts source; final GregTechMetaFacts.Carrier carrier;
        final Method base, setter, limit, stack, baseType, valid;
        final Item product; final String productName; final int productId, metadata;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source; Class<?> type = source.type;
            if (type.getSuperclass() != nativeClass(HATCH) || nativeClass(HATCH).getSuperclass() != nativeClass(TANK)
                || nativeClass(TANK).getSuperclass() != nativeClass(TIERED) || nativeClass(TIERED).getSuperclass() != nativeClass(META)
                || nativeClass(META).getSuperclass() != nativeClass(COMMON)) throw gap("机架固定父链变化");
            carrier = GregTechMetaFacts.carrier(type); base = carrier.base;
            setter = GregTechInventoryAbi.set(type, META);
            Method resolved;
            try { resolved = method(type, "getInventoryStackLimit", TYPE, int.class); }
            catch (NoSuchMethodException developmentNameUnavailable) { resolved = method(type, "func_70297_j_", TYPE, int.class); }
            limit = resolved;
            method(type, "onContentsChanged", META, void.class, int.class);
            method(type, "initDefaultModes", COMMON, void.class, NBTTagCompound.class);
            method(type, "newMetaEntity", TYPE, nativeClass(META), nativeClass(GregTechMetaFacts.TILE));
            method(type, "saveNBTData", TYPE, void.class, NBTTagCompound.class);
            method(type, "loadNBTData", TYPE, void.class, NBTTagCompound.class);
            valid = method(type, "isValidItem", TYPE, boolean.class, ItemStack.class);
            method(type, "getCapacity", COMMON, int.class);
            method(type, "canTankBeFilled", HATCH, boolean.class); method(type, "canTankBeEmptied", HATCH, boolean.class);
            stack = method(type, "getStackForm", META, ItemStack.class, long.class);
            baseType = method(type, "getTileEntityBaseType", TIERED, byte.class);
            ItemStack item = (ItemStack) call(stack, source.prototype, 1L);
            if (item == null || item.stackSize != 1 || item.getItemDamage() != GregTechRackProfile.NATIVE_ID || item.hasTagCompound()
                || item.getItem() == null || item.getItem().getClass() != nativeClass("gregtech.common.blocks.ItemMachines"))
                throw gap("机架缺少原注册成品");
            product = item.getItem(); productName = (String) Item.itemRegistry.getNameForObject(product);
            productId = Item.getIdFromItem(product);
            metadata = ((Byte) call(baseType, source.prototype)).intValue();
            shape(source.prototype, true);
        }
        void shape(Object value, boolean detached) throws IOException {
            source.published(); source.layout(value);
            if (productName == null || Item.itemRegistry.getObject(productName) != product || Item.getItemById(productId) != product
                || ((Byte) call(baseType, value)).intValue() != metadata || ((Integer) call(limit, value)).intValue() != 1)
                throw gap("机架成品注册、metadata或单件上限变化");
            carrier.live(value, GregTechRackProfile.NATIVE_ID, metadata, detached, "机架");
            ItemStack item = (ItemStack) call(stack, value, 1L);
            if (item == null || item.getItem() != product || item.stackSize != 1
                || item.getItemDamage() != GregTechRackProfile.NATIVE_ID || item.hasTagCompound()) throw gap("机架原成品身份变化");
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
