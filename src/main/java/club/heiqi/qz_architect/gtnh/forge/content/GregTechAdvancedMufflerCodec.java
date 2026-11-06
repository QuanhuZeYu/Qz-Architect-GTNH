package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Locale;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidStack;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeInventoryCodec;

/** 固定正常单槽布局和原生公开 ABI；滤芯损耗只作为完整物品 tag 传递。 */
final class GregTechAdvancedMufflerCodec {
    private static final String ROOT = "gregtech.api.metatileentity.", COMMON = ROOT + "CommonMetaTileEntity", META = ROOT + "MetaTileEntity";
    private static final String HATCH = ROOT + "implementations.MTEHatch", TANK = ROOT + "implementations.MTEBasicTank", TIERED = ROOT + "implementations.MTETieredMachineBlock";
    private static final String MUFFLER = ROOT + "implementations.MTEHatchMuffler", INTERFACE = "gregtech.api.interfaces.metatileentity.IMetaTileEntity";
    private GregTechAdvancedMufflerCodec() {}
    static String canonical(int id) { return String.format(Locale.ROOT, "hatch.muffler.adv.tier.%02d", id - 30000); }
    static void sourceResources(NBTTagCompound source) throws IOException {
        if (source.hasKey("mFluid")) throw gap("高级消声器原始持液缺少正常玩家恢复入口，保留来源资料与已知物资");
        for (String field : new String[] {"mStoredEnergy", "mStoredSteam"})
            if (source.hasKey(field) && (!source.hasKey(field, 4) || source.getLong(field) != 0)) throw gap("高级消声器原始能源须为 LONG0：" + field);
    }
    private static void targetResources(SemanticValue state) throws IOException {
        SemanticValue fluids = GregTechMetaResources.resource(state, "fluids");
        if (fluids != null && (fluids.type != SemanticValue.Type.PROPERTIES || !fluids.propertyValues().isEmpty())) throw gap("高级消声器没有正常本地流体恢复入口");
        for (String key : new String[] {"stored_energy", "stored_steam"}) {
            SemanticValue amount = GregTechMetaResources.resource(state, key);
            if (amount != null && (amount.type != SemanticValue.Type.LONG || amount.bits() != 0)) throw gap("高级消声器没有正常能源恢复入口：" + key);
        }
    }
    static final class Facts {
        final Object prototype;
        final Object[] registry;
        final int id, tierValue, metadata, productId, filterId;
        final String canonical, productName, filterName;
        final Item product, filter;
        final Class<?> type, baseType;
        final Field registryField, tier, fluid, backing;
        final Method name, size, real, get, base, baseMeta, baseId, energy, steam, capacity, euCapacity, steamCapacity, stackLimit, slotLimit;
        final Method[] containerModes;
        Facts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; type = prototype.getClass(); ClassLoader loader = type.getClassLoader(); Class<?> ancestor = type;
            for (String owner : new String[] {GregTechAdvancedMufflerBinding.TYPE, MUFFLER, HATCH, TANK, TIERED, META, COMMON}) {
                if (ancestor != Class.forName(owner, false, loader) || ancestor != Class.forName(owner, false, GregTechAdvancedMufflerCodec.class.getClassLoader()))
                    throw gap("高级消声器父链或 classSpace 变化：" + owner);
                ancestor = ancestor.getSuperclass();
            }
            if (!IInventory.class.isAssignableFrom(type)) throw gap("高级消声器缺少本地库存接口");
            Class<?> api = Class.forName("gregtech.api.GregTechAPI", false, loader); registryField = api.getField("METATILEENTITIES");
            int flags = registryField.getModifiers();
            if (registryField.getDeclaringClass() != api || !Modifier.isPublic(flags) || !Modifier.isStatic(flags) || !Modifier.isFinal(flags)
                || registryField.getType() != Class.forName("[L" + INTERFACE + ";", false, loader)) throw gap("高级消声器原注册表声明变化");
            registry = (Object[]) registryField.get(null);
            if (registry == null) throw gap("高级消声器原注册表尚未就绪");
            int found = -1;
            for (int candidate = 30001; candidate <= 30009; candidate++) if (registry.length > candidate && registry[candidate] == prototype) {
                if (found >= 0) throw gap("高级消声器原型重复注册"); found = candidate;
            }
            if (found < 0) throw gap("高级消声器原型不属已核 30001..30009 注册"); id = found; tierValue = id - 30000; canonical = canonical(id);
            tier = type.getField("mTier"); field(tier, TIERED, byte.class, true);
            fluid = type.getField("mFluid"); field(fluid, TANK, FluidStack.class, false);
            backing = type.getField("mInventory"); field(backing, COMMON, ItemStack[].class, true);
            name = owned(type, "getMetaName", COMMON, String.class); size = GregTechInventoryAbi.size(type, COMMON);
            real = owned(type, "getRealInventory", COMMON, ItemStack[].class); get = GregTechInventoryAbi.get(type, COMMON);
            GregTechInventoryAbi.set(type, META);
            inventoryMethod(type, "isItemValidForSlot", "func_94041_b", GregTechAdvancedMufflerBinding.TYPE, boolean.class, int.class, ItemStack.class);
            inventoryMethod(type, "getInventoryStackLimit", "func_70297_j_", COMMON, int.class);
            inventoryMethod(type, "markDirty", "func_70296_d", META, void.class);
            stackLimit = owned(type, "getStackSizeLimit", INTERFACE, int.class, int.class, ItemStack.class);
            slotLimit = owned(type, "getSlotLimit", INTERFACE, int.class, int.class);
            owned(type, "onContentsChanged", META, void.class, int.class);
            owned(type, "isAirFilter", GregTechAdvancedMufflerBinding.TYPE, boolean.class, ItemStack.class);
            owned(type, "saveNBTData", HATCH, void.class, NBTTagCompound.class); owned(type, "loadNBTData", HATCH, void.class, NBTTagCompound.class);
            owned(type, "initDefaultModes", COMMON, void.class, NBTTagCompound.class);
            Class<?> tile = Class.forName("gregtech.api.interfaces.tileentity.IGregTechTileEntity", false, loader);
            owned(type, "newMetaEntity", GregTechAdvancedMufflerBinding.TYPE, Class.forName(META, false, loader), tile);
            owned(type, "isValidSlot", GregTechAdvancedMufflerBinding.TYPE, boolean.class, int.class);
            owned(type, "isFacingValid", MUFFLER, boolean.class, ForgeDirection.class);
            owned(type, "allowPutStack", GregTechAdvancedMufflerBinding.TYPE, boolean.class, tile, int.class, ForgeDirection.class, ItemStack.class);
            owned(type, "allowPullStack", MUFFLER, boolean.class, tile, int.class, ForgeDirection.class, ItemStack.class);
            base = owned(type, "getBaseMetaTileEntity", META, tile); baseType = Class.forName(ROOT + "BaseMetaTileEntity", false, loader);
            baseMeta = owned(baseType, "getMetaTileEntity", baseType.getName(), Class.forName(INTERFACE, false, loader)); baseId = owned(baseType, "getMetaTileID", baseType.getName(), int.class);
            metadata = ((Byte) call(owned(type, "getTileEntityBaseType", TIERED, byte.class), prototype)).intValue();
            capacity = owned(type, "getCapacity", COMMON, int.class); euCapacity = owned(type, "maxEUStore", META, long.class); steamCapacity = owned(type, "maxSteamStore", META, long.class);
            energy = owned(type, "getEUVar", META, long.class); steam = owned(type, "getSteamVar", META, long.class);
            containerModes = new Method[] {owned(type, "doesFillContainers", HATCH, boolean.class), owned(type, "doesEmptyContainers", HATCH, boolean.class),
                owned(type, "canTankBeFilled", HATCH, boolean.class), owned(type, "canTankBeEmptied", HATCH, boolean.class)};
            ItemStack stack = (ItemStack) call(owned(type, "getStackForm", META, ItemStack.class, long.class), prototype, 1L);
            if (stack == null || stack.stackSize != 1 || stack.getItemDamage() != id || stack.getTagCompound() != null || stack.getItem() == null
                || stack.getItem().getClass() != Class.forName("gregtech.common.blocks.ItemMachines", false, loader)) throw gap("高级消声器成品身份变化");
            product = stack.getItem(); productName = (String) Item.itemRegistry.getNameForObject(product); productId = Item.getIdFromItem(product);
            if (productName == null) throw gap("高级消声器成品缺少注册名");
            Class<?> filterType = Class.forName("gtPlusPlus.core.item.general.ItemAirFilter", false, loader); Item foundFilter = null;
            for (Object entry : Item.itemRegistry) if (entry != null && entry.getClass() == filterType) {
                if (foundFilter != null && foundFilter != entry) throw gap("高级消声器原生滤芯注册身份不唯一");
                foundFilter = (Item) entry;
            }
            if (foundFilter == null) throw gap("高级消声器原生滤芯尚未注册");
            filter = foundFilter; filterName = (String) Item.itemRegistry.getNameForObject(filter); filterId = Item.getIdFromItem(filter);
            if (filterName == null) throw gap("高级消声器原生滤芯缺少注册名");
            if (limit(prototype, new ItemStack(filter, 1, 0)) != 1 || limit(prototype, new ItemStack(filter, 1, 1)) != 1)
                throw gap("高级消声器原生滤芯有效槽上限不再为 1");
            shape(prototype, true); resources(prototype);
        }
        void definition(ForgeGregTechMachines.Definition definition) throws IOException {
            if (definition.prototype() != prototype || definition.pipe || definition.id != id || definition.baseType != metadata || !canonical.equals(definition.nativeCanonical))
                throw gap("高级消声器 Definition 与固定原型事实不符");
            shape(prototype, true); ItemStack stack = definition.stack();
            if (stack.getItem() != product || stack.getItemDamage() != id || stack.stackSize != 1 || stack.getTagCompound() != null) throw gap("高级消声器固定成品引用变化");
        }
        ItemStack[] shape(Object meta, boolean detached) throws IOException {
            try {
                if (registryField.get(null) != registry || registry.length <= id || registry[id] != prototype || meta == null || meta.getClass() != type
                    || tier.getByte(meta) != tierValue || !canonical.equals(call(name, meta)) || Item.itemRegistry.getObject(productName) != product
                    || Item.getItemById(productId) != product || !productName.equals(Item.itemRegistry.getNameForObject(product))
                    || Item.itemRegistry.getObject(filterName) != filter || Item.getItemById(filterId) != filter || !filterName.equals(Item.itemRegistry.getNameForObject(filter)))
                    throw gap("高级消声器固定原型、成品、滤芯或现场身份变化");
                // 注册构造器与 newMetaEntity 均沿原生一槽构造；不扩为普通 Muffler 的零槽形状。
                ItemStack[] slots = (ItemStack[]) call(real, meta);
                if (slots == null || slots.length != 1 || backing.get(meta) != slots || (Integer) call(size, meta) != 1
                    || ((IInventory) meta).getInventoryStackLimit() != 64 || (Integer) call(slotLimit, meta, 0) != 64 || call(get, meta, 0) != slots[0])
                    throw gap("高级消声器本地库存 backing、单槽或原生上限变化");
                if (slots[0] != null && (!accepts(meta, slots[0]) || slots[0].stackSize < 1 || slots[0].stackSize > limit(meta, slots[0])))
                    throw gap("高级消声器现场滤芯不属于正常 GUI 可达物品或数量");
                if ((Integer) call(capacity, meta) != 0 || (Long) call(euCapacity, meta) != 0 || (Long) call(steamCapacity, meta) != 0) throw gap("高级消声器原生零资源容量变化");
                for (Method mode : containerModes) if (!Boolean.FALSE.equals(call(mode, meta))) throw gap("高级消声器原生容器或流体能力变化");
                Object carrier = call(base, meta);
                if (carrier == null || carrier.getClass() != baseType || call(baseMeta, carrier) != meta || (Integer) call(baseId, carrier) != id) throw gap("高级消声器原 MTE 与载体引用变化");
                TileEntity tile = (TileEntity) carrier;
                if (tile.getWorldObj() == null) { if (!detached) throw gap("高级消声器现场缺少服务端世界"); }
                else if (tile.getWorldObj().isRemote || tile.getWorldObj().getTileEntity(tile.xCoord, tile.yCoord, tile.zCoord) != tile
                    || tile.getWorldObj().getBlockMetadata(tile.xCoord, tile.yCoord, tile.zCoord) != metadata) throw gap("高级消声器世界或 metadata 引用变化");
                return slots;
            } catch (IllegalAccessException failure) { throw new IOException("高级消声器固定事实读取失败", failure); }
        }
        boolean accepts(Object meta, ItemStack stack) {
            // 原 ModItems 与 ItemAirFilter.getSubItems 只提供 0/1 两种实物；完整 tag 不在此展开。
            return stack != null && stack.getItem() == filter && stack.getItemDamage() >= 0 && stack.getItemDamage() <= 1
                && ((IInventory) meta).isItemValidForSlot(0, stack);
        }
        int limit(Object meta, ItemStack stack) throws IOException { return (Integer) call(stackLimit, meta, 0, stack); }
        void resources(Object meta) throws IOException {
            try { if (fluid.get(meta) != null) throw gap("高级消声器继承持液缺少正常玩家恢复入口"); }
            catch (IllegalAccessException failure) { throw new IOException("高级消声器继承持液读取失败", failure); }
            if ((Long) call(energy, meta) != 0 || (Long) call(steam, meta) != 0) throw gap("高级消声器原始能源缺少正常玩家恢复入口");
        }
        void target(SemanticValue state) throws IOException {
            targetResources(state); SemanticValue inventory = SemanticFields.get(state, "inventory");
            if (inventory == null) return;
            SemanticValue items = SemanticFields.get(inventory, "items");
            if (inventory.type != SemanticValue.Type.PROPERTIES || SemanticFields.integer(inventory, "slots", -1) != 1 || items == null || items.type != SemanticValue.Type.LIST || items.list().size() > 1)
                throw gap("高级消声器正式库存须采用正常单槽布局");
            for (SemanticValue entry : items.list()) {
                if (SemanticFields.integer(entry, "slot", -1) != 0) throw gap("高级消声器真实滤芯只在槽 0");
                ItemStack stack = ForgeInventoryCodec.stack(SemanticFields.get(entry, "item"));
                // 原生 isAirFilter 决定等级接受；不调用会初始化 NBT 的 getFilterDamage，也不解释运行过程。
                if (!accepts(prototype, stack) || stack.stackSize < 1 || stack.stackSize > limit(prototype, stack))
                    throw gap("高级消声器目标滤芯不被原 GUI 接受或数量超限");
            }
        }
    }
    private static void field(Field value, String owner, Class<?> type, boolean immutable) throws IOException {
        int flags = value.getModifiers();
        if (!value.getDeclaringClass().getName().equals(owner) || value.getType() != type || !Modifier.isPublic(flags) || Modifier.isStatic(flags)
            || Modifier.isFinal(flags) != immutable) throw gap("高级消声器原字段声明变化：" + value.getName());
    }
    private static Method inventoryMethod(Class<?> type, String mcp, String srg, String owner, Class<?> result, Class<?>... arguments) throws ReflectiveOperationException, IOException {
        try { return owned(type, mcp, owner, result, arguments); }
        catch (NoSuchMethodException unavailable) { return owned(type, srg, owner, result, arguments); }
    }
    private static Method owned(Class<?> type, String name, String owner, Class<?> result, Class<?>... arguments) throws ReflectiveOperationException, IOException {
        Method value = type.getMethod(name, arguments); int flags = value.getModifiers();
        if (!value.getDeclaringClass().getName().equals(owner) || value.getReturnType() != result || !Modifier.isPublic(flags) || Modifier.isStatic(flags))
            throw gap("高级消声器公开 ABI 最近声明变化：" + name);
        return value;
    }
    static Object call(Method method, Object target, Object... arguments) throws IOException {
        try { return method.invoke(target, arguments); }
        catch (ReflectiveOperationException | RuntimeException failure) { throw new IOException("高级消声器本地原生能力调用失败：" + method.getName(), ForgeGregTechMachines.cause(failure)); }
    }
    static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
