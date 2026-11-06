package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAutoChiselProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeInventoryCodec;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;
import club.heiqi.qz_architect.platform.forge.content.InventoryCapture;

/** 来源模板 decoder 独立于操作 Facts；Inventory 的其余真实槽交 Host。 */
final class GregTechAutoChiselCodec {
    static final String ROOT = "gregtech.api.metatileentity.", BASIC = ROOT + "implementations.MTEBasicMachine";
    private static final String COMMON = ROOT + "CommonMetaTileEntity", META = ROOT + "MetaTileEntity";
    private static final String TANK = ROOT + "implementations.MTEBasicTank", TIERED = ROOT + "implementations.MTETieredMachineBlock";
    private static final String HANDLER = "com.cleanroommc.modularui.utils.item.ItemStackHandler";
    private static final String GUI_HANDLER = "gregtech.common.gui.modularui.util.MTEItemStackHandler";
    private static final String INTERFACE = "gregtech.api.interfaces.metatileentity.IMetaTileEntity";
    private GregTechAutoChiselCodec() {}

    static int sourceSlots(ForgeGregTechMachines.Definition definition, Object prototype, GregTechMetaBindings.Binding binding) throws IOException {
        if (definition == null || definition.prototype() != prototype || !GregTechAutoChiselBinding.supported(prototype)
            || definition.profiles.binding(GregTechAutoChiselProfile.ID) != binding || definition.pipe) throw gap("AutoChisel 来源不属本次固定 Binding");
        int tier = GregTechAutoChiselProfile.tier(definition.nativeCanonical);
        if (tier < 0 || definition.id != GregTechAutoChiselProfile.nativeId(tier)) throw gap("AutoChisel 来源缺少已核三款 exact 注册身份");
        return GregTechAutoChiselProfile.INVENTORY_SLOTS;
    }
    static SemanticValue capture(NBTTagCompound source) throws IOException {
        String problem = GregTechAutoChiselProfile.INSTANCE.sourceProblem(ForgeSemanticNbt.project(source));
        if (!problem.isEmpty()) throw gap(problem);
        SemanticValue template = SemanticValue.properties();
        NBTTagList inventory = source.getTagList("Inventory", 10);
        for (int at = 0; at < inventory.tagCount(); at++) {
            NBTTagCompound entry = inventory.getCompoundTagAt(at);
            if (entry.getInteger("IntSlot") != GregTechAutoChiselProfile.SPECIAL_SLOT) continue;
            NBTTagCompound item = (NBTTagCompound) entry.copy(); item.removeTag("IntSlot"); template = item(item);
        }
        return GregTechAutoChiselProfile.values(template);
    }
    static SemanticValue item(NBTTagCompound source) throws IOException {
        SemanticValue item = InventoryCapture.item(source, true);
        if (item == null) throw gap("AutoChisel 模板缺少完整命名物品");
        item = SemanticFields.without(item, "source");
        String problem = GregTechAutoChiselProfile.templateProblem(item); if (!problem.isEmpty()) throw gap(problem);
        if (!source.equals(tag(ForgeInventoryCodec.stack(item)))) throw gap("AutoChisel 模板 typed 物品资料不能完整往返");
        return item;
    }
    static NBTTagCompound tag(ItemStack stack) {
        NBTTagCompound tag = stack.writeToNBT(new NBTTagCompound());
        // CommonBaseMetaTileEntity.saveMetaTileNBT 的原生扩展数量编码。
        if (stack.stackSize > Byte.MAX_VALUE) tag.setInteger("Count", stack.stackSize);
        return tag;
    }
    static void write(SemanticValue template, NBTTagCompound source) throws IOException {
        NBTTagList original = source.getTagList("Inventory", 10), result = new NBTTagList();
        for (int at = 0; at < original.tagCount(); at++) {
            NBTTagCompound entry = original.getCompoundTagAt(at);
            if (!entry.hasKey("IntSlot", 3)) throw gap("AutoChisel 目标库存项缺少 INT 槽号");
            if (entry.getInteger("IntSlot") != GregTechAutoChiselProfile.SPECIAL_SLOT) result.appendTag(entry.copy());
        }
        if (!template.propertyValues().isEmpty()) {
            NBTTagCompound item = ForgeInventoryCodec.itemTag(template, true);
            item.setInteger("IntSlot", GregTechAutoChiselProfile.SPECIAL_SLOT); result.appendTag(item);
        }
        source.setTag("Inventory", result);
    }

    static final class Facts {
        final Object prototype; final Class<?> type, handlerType, carrierType; final Object[] registry;
        final Field registryField, tier, inputCount, outputItems, handler;
        final Method name, size, real, get, set, base, baseMeta, baseId, metadata, special, input, output, select, phantom, valid;
        final Method handlerSize, handlerGet, handlerSet, handlerLimit, handlerValid;
        final int id, tierValue, baseMetadata, productId; final String canonical, productName; final Item product;
        final Map<String, Item> items;
        Facts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; type = prototype.getClass(); ClassLoader loader = type.getClassLoader(); Class<?> ancestor = type;
            for (String owner : new String[] {GregTechAutoChiselBinding.TYPE, BASIC, TANK, TIERED, META, COMMON}) {
                if (ancestor != nativeClass(owner, loader)) throw gap("AutoChisel exact 父链变化：" + owner);
                ancestor = ancestor.getSuperclass();
            }
            if (!IInventory.class.isAssignableFrom(type)) throw gap("AutoChisel 缺少普通本地 IInventory");
            Class<?> api = nativeClass("gregtech.api.GregTechAPI", loader); registryField = api.getField("METATILEENTITIES");
            field(registryField, api.getName(), nativeClass("[L" + INTERFACE + ";", loader), true, true);
            registry = (Object[]) registryField.get(null); int found = -1;
            for (int candidate = 31066; candidate <= 31068; candidate++) if (registry.length > candidate && registry[candidate] == prototype) {
                if (found >= 0) throw gap("AutoChisel 原型重复注册"); found = candidate;
            }
            if (found < 0) throw gap("AutoChisel 原型不属已核 LV/MV/HV 三款注册");
            id = found; tierValue = id - 31065; canonical = GregTechAutoChiselProfile.machine(tierValue);
            tier = type.getField("mTier"); field(tier, TIERED, byte.class, false, true);
            inputCount = type.getField("mInputSlotCount"); field(inputCount, BASIC, int.class, false, true);
            outputItems = type.getField("mOutputItems"); field(outputItems, BASIC, ItemStack[].class, false, true);
            name = owned(type, "getMetaName", COMMON, String.class); size = GregTechInventoryAbi.size(type, COMMON);
            real = owned(type, "getRealInventory", COMMON, ItemStack[].class); get = GregTechInventoryAbi.get(type, COMMON);
            set = GregTechInventoryAbi.set(type, META);
            special = owned(type, "getSpecialSlotIndex", BASIC, int.class); input = owned(type, "getInputSlot", BASIC, int.class);
            output = owned(type, "getOutputSlot", BASIC, int.class); select = owned(type, "allowSelectCircuit", BASIC, boolean.class);
            phantom = owned(type, "isItemValidForPhantomSlot", GregTechAutoChiselBinding.TYPE, boolean.class, int.class, ItemStack.class);
            valid = owned(type, "isValidSlot", GregTechAutoChiselBinding.TYPE, boolean.class, int.class);
            owned(type, "getSlotLimit", GregTechAutoChiselBinding.TYPE, int.class, int.class);
            inventoryMethod(type, "isItemValidForSlot", "func_94041_b", COMMON, boolean.class, int.class, ItemStack.class);
            inventoryMethod(type, "getInventoryStackLimit", "func_70297_j_", COMMON, int.class);
            inventoryMethod(type, "markDirty", "func_70296_d", META, void.class);
            owned(type, "onContentsChanged", META, void.class, int.class);
            owned(type, "saveNBTData", BASIC, void.class, NBTTagCompound.class); owned(type, "loadNBTData", BASIC, void.class, NBTTagCompound.class);
            owned(type, "initDefaultModes", BASIC, void.class, NBTTagCompound.class);
            Class<?> tile = nativeClass("gregtech.api.interfaces.tileentity.IGregTechTileEntity", loader);
            owned(type, "newMetaEntity", GregTechAutoChiselBinding.TYPE, nativeClass(META, loader), tile);
            base = owned(type, "getBaseMetaTileEntity", META, tile); carrierType = nativeClass(ROOT + "BaseMetaTileEntity", loader);
            baseMeta = owned(carrierType, "getMetaTileEntity", carrierType.getName(), nativeClass(INTERFACE, loader));
            baseId = owned(carrierType, "getMetaTileID", carrierType.getName(), int.class);
            metadata = owned(type, "getTileEntityBaseType", TIERED, byte.class); baseMetadata = (Byte) call(metadata, prototype);
            Class<?> declared = nativeClass(HANDLER, loader); handlerType = nativeClass(GUI_HANDLER, loader);
            if (handlerType.getSuperclass() != declared) throw gap("AutoChisel GUI handler 父链变化");
            handler = type.getField("inventoryHandler"); field(handler, META, declared, false, true);
            handlerSize = owned(handlerType, "getSlots", HANDLER, int.class); handlerGet = owned(handlerType, "getStackInSlot", HANDLER, ItemStack.class, int.class);
            handlerSet = owned(handlerType, "setStackInSlot", HANDLER, void.class, int.class, ItemStack.class);
            handlerLimit = owned(handlerType, "getSlotLimit", GUI_HANDLER, int.class, int.class);
            handlerValid = owned(handlerType, "isItemValid", GUI_HANDLER, boolean.class, int.class, ItemStack.class);
            ItemStack form = (ItemStack) call(owned(type, "getStackForm", META, ItemStack.class, long.class), prototype, 1L);
            if (form == null || form.stackSize != 1 || form.getItemDamage() != id || form.getTagCompound() != null
                || form.getItem() == null || form.getItem().getClass() != nativeClass("gregtech.common.blocks.ItemMachines", loader)) throw gap("AutoChisel 成品身份变化");
            product = form.getItem(); productId = Item.getIdFromItem(product); productName = (String) Item.itemRegistry.getNameForObject(product);
            Map<String, Item> frozen = new HashMap<>();
            for (Object raw : Item.itemRegistry) if (raw instanceof Item) {
                Item item = (Item) raw; String key = (String) Item.itemRegistry.getNameForObject(item);
                if (key == null || frozen.put(key, item) != null) throw gap("AutoChisel 模板物品注册名不唯一");
            }
            items = Collections.unmodifiableMap(frozen); shape(prototype, true);
        }
        void published() throws IOException {
            try {
                if (registryField.get(null) != registry || registry.length <= id || registry[id] != prototype || tier.getByte(prototype) != tierValue
                    || !canonical.equals(call(name, prototype)) || productName == null || Item.itemRegistry.getObject(productName) != product
                    || Item.getItemById(productId) != product) throw gap("AutoChisel 固定注册原型或成品引用变化");
            } catch (IllegalAccessException failure) { throw new IOException("AutoChisel 固定事实读取失败", failure); }
        }
        void definition(ForgeGregTechMachines.Definition definition) throws IOException {
            published();
            if (definition.prototype() != prototype || definition.id != id || !canonical.equals(definition.nativeCanonical)
                || definition.baseType != baseMetadata || definition.pipe || definition.circuitSlot != -1 || definition.stack().getItem() != product)
                throw gap("AutoChisel Definition 与固定原型不符");
        }
        ItemStack[] shape(Object meta, boolean detached) throws IOException {
            published();
            try {
                if (meta == null || meta.getClass() != type) throw gap("AutoChisel 现场 exact 类型与固定原型不符");
                ItemStack[] slots = (ItemStack[]) call(real, meta), pendingShape = (ItemStack[]) outputItems.get(meta);
                if (tier.getByte(meta) != tierValue || !canonical.equals(call(name, meta))
                    || slots == null || slots.length != GregTechAutoChiselProfile.INVENTORY_SLOTS || (Integer) call(size, meta) != slots.length
                    || inputCount.getInt(meta) != 1 || pendingShape == null || pendingShape.length != 1
                    || (Integer) call(special, meta) != 3 || (Integer) call(input, meta) != 5 || (Integer) call(output, meta) != 6
                    || !Boolean.FALSE.equals(call(select, meta)) || (Byte) call(metadata, meta) != baseMetadata) throw gap("AutoChisel 现场 exact 类型、八槽或单输入输出规格变化");
                Object view = handler.get(meta);
                if (view == null || view.getClass() != handlerType || (Integer) call(handlerSize, view) != slots.length
                    || (Integer) call(handlerLimit, view, 3) != 1 || !Boolean.FALSE.equals(call(valid, meta, 3))) throw gap("AutoChisel 原 GUI special 槽形状变化");
                for (int slot = 0; slot < slots.length; slot++) if (call(get, meta, slot) != slots[slot] || call(handlerGet, view, slot) != slots[slot])
                    throw gap("AutoChisel 公开库存、GUI handler 与 backing 引用不一致");
                Object carrier = call(base, meta);
                if (carrier == null || carrier.getClass() != carrierType || call(baseMeta, carrier) != meta || (Integer) call(baseId, carrier) != id)
                    throw gap("AutoChisel 本地载体与 MTE 引用不符");
                TileEntity tile = (TileEntity) carrier;
                if (tile.getWorldObj() == null) { if (!detached) throw gap("AutoChisel 现场缺少服务端世界"); }
                else if (tile.getWorldObj().isRemote || tile.getWorldObj().getTileEntity(tile.xCoord, tile.yCoord, tile.zCoord) != tile
                    || tile.getWorldObj().getBlockMetadata(tile.xCoord, tile.yCoord, tile.zCoord) != baseMetadata) throw gap("AutoChisel 现场世界或 metadata 引用变化");
                return slots;
            } catch (IllegalAccessException failure) { throw new IOException("AutoChisel 现场形状读取失败", failure); }
        }
        Object handler(Object meta) throws IOException {
            try { return handler.get(meta); } catch (IllegalAccessException failure) { throw new IOException("AutoChisel GUI handler 读取失败", failure); }
        }
        ItemStack template(SemanticValue value) throws IOException {
            String problem = GregTechAutoChiselProfile.templateProblem(value); if (!problem.isEmpty()) throw gap(problem);
            published(); if (value.propertyValues().isEmpty()) return null;
            String identity = SemanticFields.text(value, "identity"); Item reference = items.get(identity); ItemStack restored = ForgeInventoryCodec.stack(value);
            if (reference == null || restored.getItem() != reference || Item.itemRegistry.getObject(identity) != reference
                || Item.getItemById(Item.getIdFromItem(reference)) != reference || !value.equals(item(tag(restored)))) throw gap("AutoChisel 模板完整物品或固定注册引用不能往返");
            return restored;
        }
        void accepts(Object meta, ItemStack template) throws IOException {
            if (template != null && (!Boolean.TRUE.equals(call(phantom, meta, 3, template.copy()))
                || !Boolean.TRUE.equals(call(handlerValid, handler(meta), 3, template.copy())))) throw gap("AutoChisel 原 phantom 槽拒绝模板");
        }
        SemanticValue configuration(Object meta) throws IOException {
            ItemStack stack = shape(meta, false)[GregTechAutoChiselProfile.SPECIAL_SLOT];
            return GregTechAutoChiselProfile.values(stack == null ? SemanticValue.properties() : item(tag(stack)));
        }
        void apply(Object meta, SemanticValue value) throws IOException {
            ItemStack desired = template(SemanticFields.get(value, "template")); ItemStack[] before = shape(meta, false); accepts(meta, desired);
            ItemStack[] retained = new ItemStack[before.length];
            for (int slot = 0; slot < before.length; slot++) retained[slot] = before[slot] == null ? null : before[slot].copy();
            // 与 PhantomItemSlot 相同的公开 handler setter；原 MTEItemStackHandler 回调 onContentsChanged/markDirty。
            call(handlerSet, handler(meta), 3, desired == null ? null : desired.copy());
            if (!value.equals(configuration(meta))) throw new IOException("AutoChisel 模板 setter 后完整 typed 配置读回不符");
            ItemStack[] after = shape(meta, false);
            for (int slot = 0; slot < after.length; slot++) if (slot != 3 && !ItemStack.areItemStacksEqual(retained[slot], after[slot]))
                throw new IOException("AutoChisel 模板 setter 改变其它真实槽");
        }
    }
    private static Class<?> nativeClass(String name, ClassLoader loader) throws ClassNotFoundException, IOException {
        Class<?> type = Class.forName(name, false, loader);
        if (type != Class.forName(name, false, GregTechAutoChiselCodec.class.getClassLoader())) throw gap("AutoChisel classSpace 变化：" + name);
        return type;
    }
    private static void field(Field field, String owner, Class<?> type, boolean global, boolean immutable) throws IOException {
        int flags = field.getModifiers();
        if (!field.getDeclaringClass().getName().equals(owner) || field.getType() != type || !Modifier.isPublic(flags)
            || Modifier.isStatic(flags) != global || Modifier.isFinal(flags) != immutable) throw gap("AutoChisel 字段最近声明变化：" + field.getName());
    }
    private static Method inventoryMethod(Class<?> type, String mcp, String srg, String owner, Class<?> result, Class<?>... arguments) throws ReflectiveOperationException, IOException {
        try { return owned(type, mcp, owner, result, arguments); }
        catch (NoSuchMethodException missing) { return owned(type, srg, owner, result, arguments); }
    }
    private static Method owned(Class<?> type, String name, String owner, Class<?> result, Class<?>... arguments) throws ReflectiveOperationException, IOException {
        Method method = type.getMethod(name, arguments); int flags = method.getModifiers();
        if (!method.getDeclaringClass().getName().equals(owner) || method.getReturnType() != result || !Modifier.isPublic(flags) || Modifier.isStatic(flags))
            throw gap("AutoChisel 公开 ABI 最近声明变化：" + name);
        return method;
    }
    static Object call(Method method, Object target, Object... arguments) throws IOException {
        try { return method.invoke(target, arguments); }
        catch (ReflectiveOperationException | RuntimeException failure) { throw new IOException("AutoChisel 原生调用失败：" + method.getName(), ForgeGregTechMachines.cause(failure)); }
    }
    static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
