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
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidStack;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 三款 Data Access 的原型、ABI 与本地布局事实；不读取配方、active 或 timeout。 */
final class GregTechDataAccessCodec {
    private static final String ROOT = "gregtech.api.metatileentity.", COMMON = ROOT + "CommonMetaTileEntity", META = ROOT + "MetaTileEntity";
    private static final String HATCH = ROOT + "implementations.MTEHatch", TANK = ROOT + "implementations.MTEBasicTank", TIERED = ROOT + "implementations.MTETieredMachineBlock";
    private static final String INTERFACE = "gregtech.api.interfaces.metatileentity.IMetaTileEntity";
    private GregTechDataAccessCodec() {}

    static void sourceResources(NBTTagCompound source) throws IOException {
        if (source.hasKey("mFluid")) throw gap("Data Access 继承持液缺少正常玩家恢复入口");
        for (String field : new String[] {"mStoredEnergy", "mStoredSteam"})
            if (source.hasKey(field) && (!source.hasKey(field, 4) || source.getLong(field) != 0)) throw gap("Data Access 原始能源须为 LONG0：" + field);
    }
    static String targetResources(SemanticValue state) {
        SemanticValue fluids = GregTechMetaResources.resource(state, "fluids");
        if (fluids != null && (fluids.type != SemanticValue.Type.PROPERTIES || !fluids.propertyValues().isEmpty())) return "Data Access 没有正常本地流体恢复入口";
        for (String key : new String[] {"stored_energy", "stored_steam"}) {
            SemanticValue amount = GregTechMetaResources.resource(state, key);
            if (amount != null && (amount.type != SemanticValue.Type.LONG || amount.bits() != 0)) return "Data Access 没有正常能源恢复入口：" + key;
        }
        return "";
    }
    static final class Facts {
        final Object prototype;
        final Object[] registry;
        final int id, tierValue, metadata, placedSlots, productId;
        final String canonical, productName;
        final Item product;
        final Class<?> type, baseType;
        final Field registryField, tier, fluid;
        final Method name, size, real, get, base, baseMeta, baseId, energy, steam;

        Facts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; type = prototype.getClass();
            ClassLoader loader = type.getClassLoader(); Class<?> ancestor = type;
            for (String owner : new String[] {GregTechDataAccessBinding.TYPE, HATCH, TANK, TIERED, META, COMMON}) {
                if (ancestor != Class.forName(owner, false, loader) || ancestor != Class.forName(owner, false, GregTechDataAccessCodec.class.getClassLoader()))
                    throw gap("Data Access 父链或 classSpace 变化：" + owner);
                ancestor = ancestor.getSuperclass();
            }
            if (!IInventory.class.isAssignableFrom(type)) throw gap("Data Access 缺少本地库存接口");
            Class<?> api = Class.forName("gregtech.api.GregTechAPI", false, loader); registryField = api.getField("METATILEENTITIES");
            int flags = registryField.getModifiers();
            if (registryField.getDeclaringClass() != api || !Modifier.isPublic(flags) || !Modifier.isStatic(flags) || !Modifier.isFinal(flags)
                || registryField.getType() != Class.forName("[L" + INTERFACE + ";", false, loader)) throw gap("Data Access 原注册表声明变化");
            registry = (Object[]) registryField.get(null); int found = -1;
            for (int candidate : new int[] {145, 146, 147}) if (registry.length > candidate && registry[candidate] == prototype) {
                if (found >= 0) throw gap("Data Access 原型重复注册"); found = candidate;
            }
            if (found < 0) throw gap("Data Access 原型不属已核三款注册"); id = found;
            tierValue = id == 145 ? 4 : id == 146 ? 6 : 8;
            canonical = id == 145 ? "hatch.dataaccess" : id == 146 ? "hatch.dataaccess.adv" : "hatch.dataaccess.auto";
            placedSlots = tierValue == 4 ? 4 : 16;
            tier = type.getField("mTier"); field(tier, TIERED, byte.class, true);
            fluid = type.getField("mFluid"); field(fluid, TANK, FluidStack.class, false);
            name = owned(type, "getMetaName", COMMON, String.class); size = GregTechInventoryAbi.size(type, COMMON);
            real = owned(type, "getRealInventory", COMMON, ItemStack[].class); get = GregTechInventoryAbi.get(type, COMMON);
            GregTechInventoryAbi.set(type, META);
            inventoryMethod(type, "isItemValidForSlot", "func_94041_b", GregTechDataAccessBinding.TYPE, boolean.class, int.class, ItemStack.class);
            inventoryMethod(type, "getInventoryStackLimit", "func_70297_j_", GregTechDataAccessBinding.TYPE, int.class);
            owned(type, "getStackSizeLimit", INTERFACE, int.class, int.class, ItemStack.class);
            owned(type, "getSlotLimit", INTERFACE, int.class, int.class);
            owned(type, "onContentsChanged", GregTechDataAccessBinding.TYPE, void.class, int.class);
            owned(type, "saveNBTData", HATCH, void.class, NBTTagCompound.class); owned(type, "loadNBTData", HATCH, void.class, NBTTagCompound.class);
            owned(type, "initDefaultModes", COMMON, void.class, NBTTagCompound.class);
            Class<?> tile = Class.forName("gregtech.api.interfaces.tileentity.IGregTechTileEntity", false, loader);
            owned(type, "newMetaEntity", GregTechDataAccessBinding.TYPE, Class.forName(META, false, loader), tile);
            owned(type, "isValidSlot", GregTechDataAccessBinding.TYPE, boolean.class, int.class);
            owned(type, "isFacingValid", GregTechDataAccessBinding.TYPE, boolean.class, ForgeDirection.class);
            // allowPut/Pull 属于自动化；合法 GUI acceptance 使用 isItemValidForSlot，不受 active 门禁。
            owned(type, "allowPutStack", GregTechDataAccessBinding.TYPE, boolean.class, tile, int.class, ForgeDirection.class, ItemStack.class);
            owned(type, "allowPullStack", GregTechDataAccessBinding.TYPE, boolean.class, tile, int.class, ForgeDirection.class, ItemStack.class);
            base = owned(type, "getBaseMetaTileEntity", META, tile); baseType = Class.forName(ROOT + "BaseMetaTileEntity", false, loader);
            baseMeta = owned(baseType, "getMetaTileEntity", baseType.getName(), Class.forName(INTERFACE, false, loader));
            baseId = owned(baseType, "getMetaTileID", baseType.getName(), int.class);
            metadata = ((Byte) call(owned(type, "getTileEntityBaseType", TIERED, byte.class), prototype)).intValue();
            energy = owned(type, "getEUVar", META, long.class); steam = owned(type, "getSteamVar", META, long.class);
            ItemStack stack = (ItemStack) call(owned(type, "getStackForm", META, ItemStack.class, long.class), prototype, 1L);
            if (stack == null || stack.stackSize != 1 || stack.getItemDamage() != id || stack.getTagCompound() != null || stack.getItem() == null
                || stack.getItem().getClass() != Class.forName("gregtech.common.blocks.ItemMachines", false, loader)) throw gap("Data Access 成品身份变化");
            product = stack.getItem(); productName = (String) Item.itemRegistry.getNameForObject(product); productId = Item.getIdFromItem(product);
            if (productName == null) throw gap("Data Access 成品缺少注册名");
            shape(prototype, true);
        }
        void definition(ForgeGregTechMachines.Definition definition) throws IOException {
            if (definition.prototype() != prototype || definition.pipe || definition.id != id || definition.baseType != metadata || !canonical.equals(definition.nativeCanonical))
                throw gap("Data Access Definition 与固定原型事实不符");
            shape(prototype, true);
            ItemStack stack = definition.stack();
            if (stack.getItem() != product || stack.getItemDamage() != id || stack.stackSize != 1 || stack.getTagCompound() != null) throw gap("Data Access 固定成品引用变化");
        }
        ItemStack[] shape(Object meta, boolean detached) throws IOException {
            try {
                if (registryField.get(null) != registry || registry.length <= id || registry[id] != prototype || meta == null || meta.getClass() != type
                    || tier.getByte(meta) != tierValue || !canonical.equals(call(name, meta)) || Item.itemRegistry.getObject(productName) != product
                    || Item.getItemById(productId) != product || !productName.equals(Item.itemRegistry.getNameForObject(product))) throw gap("Data Access 固定原型、成品或现场身份变化");
                // 注册构造器统一 16 槽；newMetaEntity 的 tier4 构造器才生成正常四槽。
                int expected = meta == prototype ? 16 : placedSlots;
                ItemStack[] slots = (ItemStack[]) call(real, meta);
                if (slots == null || slots.length != expected || (Integer) call(size, meta) != expected || ((IInventory) meta).getInventoryStackLimit() != 1)
                    throw gap("Data Access 本地库存布局或单槽上限变化");
                for (int slot = 0; slot < slots.length; slot++) if (call(get, meta, slot) != slots[slot]) throw gap("Data Access 公开槽与本地 backing 引用变化");
                Object carrier = call(base, meta);
                if (carrier == null || carrier.getClass() != baseType || call(baseMeta, carrier) != meta || (Integer) call(baseId, carrier) != id) throw gap("Data Access 原 MTE 与载体引用变化");
                TileEntity tile = (TileEntity) carrier;
                if (tile.getWorldObj() == null) { if (!detached) throw gap("Data Access 现场缺少服务端世界"); }
                else if (tile.getWorldObj().isRemote || tile.getWorldObj().getTileEntity(tile.xCoord, tile.yCoord, tile.zCoord) != tile
                    || tile.getWorldObj().getBlockMetadata(tile.xCoord, tile.yCoord, tile.zCoord) != metadata) throw gap("Data Access 世界或 metadata 引用变化");
                return slots;
            } catch (IllegalAccessException failure) { throw new IOException("Data Access 固定事实读取失败", failure); }
        }
        void resources(Object meta) throws IOException {
            try { if (fluid.get(meta) != null) throw gap("Data Access 继承持液缺少正常玩家恢复入口"); }
            catch (IllegalAccessException failure) { throw new IOException("Data Access 继承持液读取失败", failure); }
            if ((Long) call(energy, meta) != 0 || (Long) call(steam, meta) != 0) throw gap("Data Access 原始能源缺少正常玩家恢复入口");
        }
        String target(SemanticValue state) {
            SemanticValue inventory = SemanticFields.get(state, "inventory"), items = SemanticFields.get(inventory, "items");
            if (inventory != null && (SemanticFields.integer(inventory, "slots", -1) != placedSlots || items == null || items.type != SemanticValue.Type.LIST))
                return "Data Access 正式库存须采用 newMetaEntity 的本地槽布局";
            return targetResources(state);
        }
    }
    private static void field(Field value, String owner, Class<?> type, boolean immutable) throws IOException {
        int flags = value.getModifiers();
        if (!value.getDeclaringClass().getName().equals(owner) || value.getType() != type || !Modifier.isPublic(flags) || Modifier.isStatic(flags)
            || Modifier.isFinal(flags) != immutable) throw gap("Data Access 原字段声明变化：" + value.getName());
    }
    private static Method inventoryMethod(Class<?> type, String mcp, String srg, String owner, Class<?> result, Class<?>... arguments) throws ReflectiveOperationException, IOException {
        try { return owned(type, mcp, owner, result, arguments); }
        catch (NoSuchMethodException unavailable) { return owned(type, srg, owner, result, arguments); }
    }
    private static Method owned(Class<?> type, String name, String owner, Class<?> result, Class<?>... arguments) throws ReflectiveOperationException, IOException {
        Method value = type.getMethod(name, arguments); int flags = value.getModifiers();
        if (!value.getDeclaringClass().getName().equals(owner) || value.getReturnType() != result || !Modifier.isPublic(flags) || Modifier.isStatic(flags))
            throw gap("Data Access 公开 ABI 最近声明变化：" + name);
        return value;
    }
    static Object call(Method method, Object target, Object... arguments) throws IOException {
        try { return method.invoke(target, arguments); }
        catch (ReflectiveOperationException | RuntimeException failure) { throw new IOException("Data Access 本地原生能力调用失败：" + method.getName(), ForgeGregTechMachines.cause(failure)); }
    }
    static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
