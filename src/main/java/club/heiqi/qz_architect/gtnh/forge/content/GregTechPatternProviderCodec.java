package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechPatternProviderProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeInventoryCodec;
import club.heiqi.qz_architect.platform.forge.content.InventoryCapture;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;

/** exact五型的固定原生事实；库存、真实物品与配方合法性分别在各自边界核验。 */
final class GregTechPatternProviderCodec {
    private static final String COMMON = "gregtech.api.metatileentity.CommonMetaTileEntity", META = "gregtech.api.metatileentity.MetaTileEntity";
    private static final String TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock";
    static final String INPUT = "gregtech.api.metatileentity.implementations.MTEHatchInputBus";
    private GregTechPatternProviderCodec() {}

    static final class Facts {
        final Object prototype;
        final Object[] registry;
        final Class<?> type, carrierType, patternType;
        final Field registryField, tierField, sort;
        final Method name, real, size, get, set, limit, valid, circuit, select, base, baseMeta, baseId, baseMetadata, pattern, craftable;
        final int tier, slots, id, metadata, itemId;
        final String canonical, itemName;
        final Item machineItem;

        Facts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; type = prototype.getClass();
            ClassLoader loader = type.getClassLoader();
            Class<?> ancestor = type;
            for (String owner : new String[] {GregTechPatternProviderBinding.TYPE, INPUT, "gregtech.api.metatileentity.implementations.MTEHatch",
                "gregtech.api.metatileentity.implementations.MTEBasicTank", TIERED, META, COMMON}) {
                if (ancestor != Class.forName(owner, false, loader) || ancestor != Class.forName(owner, false, GregTechPatternProviderCodec.class.getClassLoader()))
                    throw gap("样板供应仓exact父链/classSpace不符：" + owner);
                ancestor = ancestor.getSuperclass();
            }
            tierField = type.getField("mTier");
            if (tierField.getType() != byte.class || !tierField.getDeclaringClass().getName().equals(TIERED)
                || !Modifier.isFinal(tierField.getModifiers()) || Modifier.isStatic(tierField.getModifiers())) throw gap("样板供应仓tier声明不符");
            tier = tierField.getByte(prototype); slots = GregTechPatternProviderProfile.slots(tier); id = GregTechPatternProviderProfile.nativeId(tier);
            canonical = GregTechPatternProviderProfile.machine(tier);
            if (slots < 0 || canonical == null) throw gap("样板供应仓只支持IV..UHV五型");
            Class<?> api = Class.forName("gregtech.api.GregTechAPI", false, loader); registryField = api.getField("METATILEENTITIES");
            if (registryField.getDeclaringClass() != api || !Modifier.isStatic(registryField.getModifiers()) || !Modifier.isFinal(registryField.getModifiers())
                || !registryField.getType().isArray() || !registryField.getType().getComponentType().getName().equals("gregtech.api.interfaces.metatileentity.IMetaTileEntity"))
                throw gap("样板供应仓注册表声明不符");
            registry = (Object[]) registryField.get(null);
            name = owned(type, "getMetaName", COMMON, String.class);
            real = owned(type, "getRealInventory", COMMON, ItemStack[].class);
            size = GregTechInventoryAbi.size(type, COMMON); get = GregTechInventoryAbi.get(type, COMMON); set = GregTechInventoryAbi.set(type, META);
            limit = mapped(type, "getInventoryStackLimit", "func_70297_j_", GregTechPatternProviderBinding.TYPE, int.class);
            valid = mapped(type, "isItemValidForSlot", "func_94041_b", GregTechPatternProviderBinding.TYPE, boolean.class, int.class, ItemStack.class);
            circuit = owned(type, "getCircuitSlot", GregTechPatternProviderBinding.TYPE, int.class);
            select = owned(type, "allowSelectCircuit", GregTechPatternProviderBinding.TYPE, boolean.class);
            owned(type, "isValidPattern", GregTechPatternProviderBinding.TYPE, boolean.class, ItemStack.class);
            owned(type, "isValidSlot", INPUT, boolean.class, int.class);
            owned(type, "initDefaultModes", INPUT, void.class, NBTTagCompound.class);
            owned(type, "saveNBTData", INPUT, void.class, NBTTagCompound.class);
            owned(type, "loadNBTData", INPUT, void.class, NBTTagCompound.class);
            owned(type, "onScrewdriverRightClick", GregTechPatternProviderBinding.TYPE, void.class, ForgeDirection.class,
                EntityPlayer.class, float.class, float.class, float.class, ItemStack.class);
            Method nativeSlots = type.getMethod("getSlots", int.class);
            if (nativeSlots.getDeclaringClass() != type || nativeSlots.getReturnType() != int.class || !Modifier.isStatic(nativeSlots.getModifiers())
                || (Integer) call(nativeSlots, null, tier) != slots) throw gap("样板供应仓原生getSlots规格变化");
            sort = type.getField("disableSort");
            if (sort.getType() != boolean.class || !sort.getDeclaringClass().getName().equals(INPUT) || Modifier.isStatic(sort.getModifiers())
                || Modifier.isFinal(sort.getModifiers())) throw gap("样板供应仓固定排序字段ABI不符");
            Class<?> tileInterface = Class.forName("gregtech.api.interfaces.tileentity.IGregTechTileEntity", false, loader);
            base = owned(type, "getBaseMetaTileEntity", META, tileInterface);
            carrierType = Class.forName("gregtech.api.metatileentity.BaseMetaTileEntity", false, loader);
            baseMeta = owned(carrierType, "getMetaTileEntity", carrierType.getName(), Class.forName("gregtech.api.interfaces.metatileentity.IMetaTileEntity", false, loader));
            baseId = owned(carrierType, "getMetaTileID", carrierType.getName(), int.class);
            baseMetadata = owned(type, "getTileEntityBaseType", TIERED, byte.class); metadata = (Byte) call(baseMetadata, prototype);
            patternType = Class.forName("appeng.items.misc.ItemEncodedPattern", false, loader);
            if (!Item.class.isAssignableFrom(patternType) || patternType != Class.forName(patternType.getName(), false, GregTechPatternProviderCodec.class.getClassLoader()))
                throw gap("样板供应仓编码样板classSpace不符");
            Class<?> details = Class.forName("appeng.api.networking.crafting.ICraftingPatternDetails", false, loader);
            pattern = owned(patternType, "getPatternForItem", patternType.getName(), details, ItemStack.class, World.class);
            craftable = owned(details, "isCraftable", details.getName(), boolean.class);
            ItemStack form = (ItemStack) call(owned(type, "getStackForm", META, ItemStack.class, long.class), prototype, 1L);
            if (form == null || form.stackSize != 1 || form.getItemDamage() != id || form.getItem().getClass() != Class.forName("gregtech.common.blocks.ItemMachines", false, loader))
                throw gap("样板供应仓成品引用与exact ID不符");
            machineItem = form.getItem(); itemId = Item.getIdFromItem(machineItem); itemName = (String) Item.itemRegistry.getNameForObject(machineItem);
            if (itemName == null) throw gap("样板供应仓成品没有命名身份");
            shape(prototype, true);
        }
        void published() throws IOException {
            try {
                if (registryField.get(null) != registry || registry.length <= id || registry[id] != prototype || prototype.getClass() != type
                    || !canonical.equals(call(name, prototype)) || tierField.getByte(prototype) != tier
                    || Item.itemRegistry.getObject(itemName) != machineItem || Item.getItemById(itemId) != machineItem
                    || !itemName.equals(Item.itemRegistry.getNameForObject(machineItem))) throw gap("样板供应仓固定原型、注册表或成品引用变化");
            } catch (IllegalAccessException failure) { throw new IOException("样板供应仓固定事实读取失败", failure); }
        }
        ItemStack[] shape(Object meta, boolean detached) throws IOException {
            published();
            try {
                if (meta == null || meta.getClass() != type || tierField.getByte(meta) != tier || !canonical.equals(call(name, meta))
                    || (Integer) call(size, meta) != slots || (Integer) call(limit, meta) != 1
                    || (Integer) call(circuit, meta) != -1 || !Boolean.FALSE.equals(call(select, meta)) || !sort.getBoolean(meta)
                    || (Byte) call(baseMetadata, meta) != metadata) throw gap("样板供应仓现场exact类型、规格或固定模式变化");
                ItemStack[] contents = (ItemStack[]) call(real, meta);
                if (contents == null || contents.length != slots) throw gap("样板供应仓真实数组与公开槽数不符");
                Object carrier = call(base, meta);
                if (carrier == null || carrier.getClass() != carrierType || call(baseMeta, carrier) != meta || (Integer) call(baseId, carrier) != id)
                    throw gap("样板供应仓载体与MTE引用不符");
                TileEntity tile = (TileEntity) carrier;
                if (tile.getWorldObj() == null) { if (!detached) throw gap("样板供应仓现场缺少世界"); }
                else if (tile.getWorldObj().isRemote || tile.getWorldObj().getTileEntity(tile.xCoord, tile.yCoord, tile.zCoord) != tile
                    || tile.getWorldObj().getBlockMetadata(tile.xCoord, tile.yCoord, tile.zCoord) != metadata) throw gap("样板供应仓现场世界或metadata引用变化");
                return contents;
            } catch (IllegalAccessException failure) { throw new IOException("样板供应仓现场形状读取失败", failure); }
        }
        ItemStack nativeGet(Object meta, int slot, ItemStack[] contents) throws IOException {
            ItemStack stack = (ItemStack) call(get, meta, slot);
            if (stack != contents[slot]) throw gap("样板供应仓native get与本地真实数组引用不符");
            return stack;
        }
        boolean encoded(ItemStack stack) { return stack != null && stack.stackSize == 1 && patternType.isInstance(stack.getItem()); }
        boolean craftable(ItemStack stack, World world) throws IOException {
            if (!encoded(stack) || world == null || world.isRemote) return false;
            // 原GUI仅接受此原生判定；完整tag保持物品身份，配方正文及缓存归AE解释。
            Object details = call(pattern, stack.getItem(), stack.copy(), world);
            return details != null && Boolean.TRUE.equals(call(craftable, details));
        }
        void captureLive(Object meta) throws IOException {
            ItemStack[] contents = shape(meta, false);
            for (int slot = 0; slot < slots; slot++) {
                ItemStack item = nativeGet(meta, slot, contents);
                if (item != null && (!encoded(item) || !Boolean.TRUE.equals(call(valid, meta, slot, item.copy()))))
                    throw gap("样板供应仓现场含非正常合成样板：" + slot);
            }
        }
        String targetProblem(SemanticValue state) throws IOException {
            published();
            if (!canonical.equals(SemanticFields.text(state, "machine"))) return "样板供应仓目标与固定型号不符";
            SemanticValue inventory = SemanticFields.get(state, "inventory");
            String problem = GregTechPatternProviderProfile.inventoryProblem(inventory, slots);
            if (!problem.isEmpty() || inventory == null) return problem;
            for (SemanticValue entry : SemanticFields.get(inventory, "items").list())
                if (!encoded(ForgeInventoryCodec.stack(SemanticFields.get(entry, "item")))) return "样板供应仓真实槽仅接受ItemEncodedPattern";
            return "";
        }
        void targetWorld(SemanticValue state, World world) throws IOException {
            String problem = targetProblem(state); if (!problem.isEmpty()) throw gap(problem);
            SemanticValue inventory = SemanticFields.get(state, "inventory");
            if (inventory == null) return;
            for (SemanticValue entry : SemanticFields.get(inventory, "items").list())
                if (!craftable(ForgeInventoryCodec.stack(SemanticFields.get(entry, "item")), world)) throw gap("样板供应仓目标不是当前世界可用的合成编码样板");
        }
        void source(NBTTagCompound source, int declaredSlots) throws IOException {
            published(); if (declaredSlots != slots) throw gap("样板供应仓来源槽数与固定型号不符");
            SemanticValue inventory = InventoryCapture.integerSlots(source, "Inventory", "IntSlot", slots);
            SemanticValue state = SemanticValue.properties(SemanticValue.property("machine", SemanticValue.text(canonical)),
                SemanticValue.property("inventory", inventory == null ? SemanticValue.properties() : inventory));
            String problem = targetProblem(state); if (!problem.isEmpty()) throw gap(problem);
        }
        ForgeInventoryConstruction.Access access(final Object meta, final TileEntity tile) throws IOException {
            shape(meta, false);
            return new ForgeInventoryConstruction.Access() {
                private ItemStack[] contents() { try { return shape(meta, false); } catch (IOException failure) { throw new IllegalStateException("样板供应仓本地库存事实变化", failure); } }
                private void index(int slot) { if (slot < 0 || slot >= slots) throw new IndexOutOfBoundsException("样板供应仓槽越界"); }
                public int size() { contents(); return slots; }
                public ItemStack get(int slot) { index(slot); try { ItemStack item = nativeGet(meta, slot, contents()); return item == null ? null : item.copy(); }
                    catch (IOException failure) { throw new IllegalStateException("样板供应仓原生读槽失败", failure); } }
                public boolean accepts(int slot, ItemStack item) { index(slot); contents(); try { return encoded(item) && Boolean.TRUE.equals(call(valid, meta, slot, item.copy())); }
                    catch (IOException failure) { throw new IllegalStateException("样板供应仓原生槽合法性检查失败", failure); } }
                public int limit(int slot, ItemStack item) { index(slot); contents(); return encoded(item) ? 1 : 0; }
                public void set(int slot, ItemStack item) {
                    if (!accepts(slot, item)) throw new IllegalArgumentException("样板供应仓拒绝非合成样板或数量");
                    try { call(set, meta, slot, item.copy()); ItemStack actual = nativeGet(meta, slot, contents());
                        if (actual == null || actual.stackSize != 1 || actual.getItem() != item.getItem() || actual.getItemDamage() != item.getItemDamage()
                            || !ItemStack.areItemStackTagsEqual(actual, item)) throw new IOException("样板供应仓完整实物写后读回不符");
                        tile.markDirty();
                    } catch (IOException failure) { throw new IllegalStateException("样板供应仓真实物品写入失败", failure); }
                }
            };
        }
    }
    private static Method mapped(Class<?> type, String mcp, String srg, String owner, Class<?> result, Class<?>... arguments) throws ReflectiveOperationException, IOException {
        try { return owned(type, mcp, owner, result, arguments); }
        catch (NoSuchMethodException unavailable) { return owned(type, srg, owner, result, arguments); }
    }
    private static Method owned(Class<?> type, String name, String owner, Class<?> result, Class<?>... arguments) throws ReflectiveOperationException, IOException {
        Method method = type.getMethod(name, arguments);
        if (!method.getDeclaringClass().getName().equals(owner) || method.getReturnType() != result || !Modifier.isPublic(method.getModifiers()) || Modifier.isStatic(method.getModifiers()))
            throw gap("样板供应仓原生ABI最近声明不符：" + name);
        return method;
    }
    private static Object call(Method method, Object target, Object... arguments) throws IOException {
        try { return method.invoke(target, arguments); }
        catch (ReflectiveOperationException failure) { throw new IOException("样板供应仓原生ABI调用失败：" + method.getName(), ForgeGregTechMachines.cause(failure)); }
    }
    static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
