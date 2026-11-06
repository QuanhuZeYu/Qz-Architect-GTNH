package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechChiselBusProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeInventoryCodec;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;
import club.heiqi.qz_architect.platform.forge.content.InventoryCapture;

/** 来源 handler 形状与操作 ABI 分开；目标物品复用 Host 完整 typed item 编码。 */
final class GregTechChiselBusCodec {
    static final String INPUT = "gregtech.api.metatileentity.implementations.MTEHatchInputBus";
    private static final String ROOT = "gregtech.api.metatileentity.", COMMON = ROOT + "CommonMetaTileEntity", META = ROOT + "MetaTileEntity";
    private static final String HATCH = ROOT + "implementations.MTEHatch", TANK = ROOT + "implementations.MTEBasicTank", TIERED = ROOT + "implementations.MTETieredMachineBlock";
    private static final String HANDLER = "com.cleanroommc.modularui.utils.item.ItemStackHandler", LIMITED = "com.cleanroommc.modularui.utils.item.LimitingItemStackHandler";
    private GregTechChiselBusCodec() {}

    static SemanticValue capture(NBTTagCompound source, int slots) throws IOException {
        String problem = GregTechChiselBusProfile.INSTANCE.sourceProblem(ForgeSemanticNbt.project(source));
        if (!problem.isEmpty()) throw gap(problem);
        NBTTagCompound ghosts = source.getCompoundTag("ghostTargets");
        if (ghosts.getInteger("Size") != slots) throw gap("ChiselBus 来源目标数与已核型号不符");
        List<SemanticValue> targets = new ArrayList<>(Collections.nCopies(slots, SemanticValue.properties()));
        NBTTagList items = ghosts.getTagList("Items", 10);
        for (int index = 0; index < items.tagCount(); index++) {
            NBTTagCompound raw = (NBTTagCompound) items.getCompoundTagAt(index).copy(); int slot = raw.getInteger("Slot");
            raw.removeTag("Slot"); targets.set(slot, captureItem(raw));
        }
        return value(targets);
    }
    private static SemanticValue captureItem(NBTTagCompound raw) throws IOException {
        SemanticValue item = InventoryCapture.item(raw, true);
        if (item == null) throw gap("ChiselBus 目标缺少完整命名物品");
        item = SemanticFields.without(item, "source");
        String problem = GregTechChiselBusProfile.itemProblem(item); if (!problem.isEmpty()) throw gap(problem);
        ItemStack restored = ForgeInventoryCodec.stack(item);
        if (!raw.equals(itemTag(restored))) throw gap("ChiselBus 目标原始物品资料不能完整往返");
        return item;
    }
    private static NBTTagCompound itemTag(ItemStack item) {
        NBTTagCompound raw = item.writeToNBT(new NBTTagCompound()); raw.setInteger("Count", item.stackSize); return raw;
    }
    private static SemanticValue value(List<SemanticValue> targets) {
        return SemanticValue.properties(SemanticValue.property("targets", SemanticValue.list(targets)));
    }
    static NBTTagCompound encode(ItemStack[] targets) {
        NBTTagCompound ghosts = new NBTTagCompound(); NBTTagList items = new NBTTagList();
        for (int slot = 0; slot < targets.length; slot++) if (targets[slot] != null) {
            NBTTagCompound item = itemTag(targets[slot]); item.setInteger("Slot", slot); items.appendTag(item);
        }
        ghosts.setInteger("Size", targets.length); ghosts.setTag("Items", items); return ghosts;
    }

    static final class Facts {
        final Object prototype;
        final Object[] registry;
        final Class<?> type, handlerType, carrierType;
        final Field registryField, tier, ghosts;
        final Method name, size, real, select, base, baseMeta, baseId, metadata;
        final Method ghostSize, ghostGet, ghostSet, ghostLimit, ghostValid, serialize;
        final int id, tierValue, placedSlots, prototypeSlots, targetSlots, baseMetadata, productId;
        final String canonical, productName;
        final Item product;
        final Map<String, Item> items;

        Facts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; type = prototype.getClass(); ClassLoader loader = type.getClassLoader();
            Class<?> ancestor = type;
            for (String owner : new String[] {GregTechChiselBusBinding.TYPE, INPUT, HATCH, TANK, TIERED, META, COMMON}) {
                if (ancestor != nativeClass(owner, loader)) throw gap("ChiselBus exact 父链变化：" + owner);
                ancestor = ancestor.getSuperclass();
            }
            tier = type.getField("mTier"); field(tier, TIERED, byte.class, true); tierValue = tier.getByte(prototype);
            canonical = GregTechChiselBusProfile.machine(tierValue); id = GregTechChiselBusProfile.nativeId(tierValue);
            placedSlots = GregTechChiselBusProfile.inventorySlots(tierValue); targetSlots = GregTechChiselBusProfile.targetSlots(tierValue);
            if (id < 0) throw gap("ChiselBus 只接受已核 LV/MV/HV 三型");
            // ID 构造调用父 getSlots+1；newMetaEntity 则显式传入 ChiselBus 的真实槽数。
            prototypeSlots = (tierValue + 1) * (tierValue + 1) + 1;
            Class<?> api = nativeClass("gregtech.api.GregTechAPI", loader); registryField = api.getField("METATILEENTITIES");
            if (registryField.getDeclaringClass() != api || !Modifier.isPublic(registryField.getModifiers())
                || !Modifier.isStatic(registryField.getModifiers()) || !Modifier.isFinal(registryField.getModifiers())
                || registryField.getType() != nativeClass("[Lgregtech.api.interfaces.metatileentity.IMetaTileEntity;", loader)) throw gap("ChiselBus 注册表声明变化");
            registry = (Object[]) registryField.get(null);
            name = owned(type, "getMetaName", COMMON, String.class); size = GregTechInventoryAbi.size(type, COMMON);
            real = owned(type, "getRealInventory", COMMON, ItemStack[].class);
            select = owned(type, "allowSelectCircuit", GregTechChiselBusBinding.TYPE, boolean.class);
            owned(type, "isValidSlot", GregTechChiselBusBinding.TYPE, boolean.class, int.class);
            owned(type, "saveNBTData", GregTechChiselBusBinding.TYPE, void.class, NBTTagCompound.class);
            owned(type, "loadNBTData", GregTechChiselBusBinding.TYPE, void.class, NBTTagCompound.class);
            owned(type, "initDefaultModes", INPUT, void.class, NBTTagCompound.class);
            for (String flag : new String[] {"disableSort", "disableFilter", "disableLimited"}) field(type.getField(flag), INPUT, boolean.class, false);
            Method nativeSlots = staticOwned(type, "getSlots", int.class, int.class);
            Method nativeGhosts = staticOwned(type, "getGhostTargetCount", int.class, int.class);
            if ((Integer) call(nativeSlots, null, tierValue) != placedSlots || (Integer) call(nativeGhosts, null, tierValue) != targetSlots)
                throw gap("ChiselBus 原生槽规格变化");
            Class<?> tile = nativeClass("gregtech.api.interfaces.tileentity.IGregTechTileEntity", loader);
            owned(type, "newMetaEntity", GregTechChiselBusBinding.TYPE, nativeClass(META, loader), tile);
            base = owned(type, "getBaseMetaTileEntity", META, tile); carrierType = nativeClass(ROOT + "BaseMetaTileEntity", loader);
            baseMeta = owned(carrierType, "getMetaTileEntity", carrierType.getName(), nativeClass("gregtech.api.interfaces.metatileentity.IMetaTileEntity", loader));
            baseId = owned(carrierType, "getMetaTileID", carrierType.getName(), int.class);
            metadata = owned(type, "getTileEntityBaseType", TIERED, byte.class); baseMetadata = (Byte) call(metadata, prototype);
            Class<?> declaredHandler = nativeClass(HANDLER, loader); handlerType = nativeClass(LIMITED, loader);
            if (handlerType.getSuperclass() != declaredHandler) throw gap("ChiselBus handler 父链变化");
            ghosts = type.getField("ghostTargets"); field(ghosts, GregTechChiselBusBinding.TYPE, declaredHandler, true);
            ghostSize = owned(handlerType, "getSlots", HANDLER, int.class);
            ghostGet = owned(handlerType, "getStackInSlot", HANDLER, ItemStack.class, int.class);
            ghostSet = owned(handlerType, "setStackInSlot", HANDLER, void.class, int.class, ItemStack.class);
            ghostLimit = owned(handlerType, "getSlotLimit", LIMITED, int.class, int.class);
            ghostValid = owned(handlerType, "isItemValid", HANDLER, boolean.class, int.class, ItemStack.class);
            serialize = owned(handlerType, "serializeNBT", HANDLER, NBTTagCompound.class);
            owned(handlerType, "deserializeNBT", HANDLER, void.class, NBTTagCompound.class);
            ItemStack form = (ItemStack) call(owned(type, "getStackForm", META, ItemStack.class, long.class), prototype, 1L);
            if (form == null || form.stackSize != 1 || form.getItemDamage() != id || form.getTagCompound() != null
                || form.getItem() == null || form.getItem().getClass() != nativeClass("gregtech.common.blocks.ItemMachines", loader)) throw gap("ChiselBus 成品身份变化");
            product = form.getItem(); productId = Item.getIdFromItem(product); productName = (String) Item.itemRegistry.getNameForObject(product);
            Map<String, Item> frozen = new HashMap<>();
            for (Object raw : Item.itemRegistry) if (raw instanceof Item) {
                Item item = (Item) raw; String key = (String) Item.itemRegistry.getNameForObject(item);
                if (key == null || frozen.put(key, item) != null) throw gap("ChiselBus 目标物品注册名不唯一");
            }
            items = Collections.unmodifiableMap(frozen); shape(prototype, true);
        }
        void published() throws IOException {
            try {
                if (registryField.get(null) != registry || registry.length <= id || registry[id] != prototype || tier.getByte(prototype) != tierValue
                    || !canonical.equals(call(name, prototype)) || productName == null || Item.itemRegistry.getObject(productName) != product
                    || Item.getItemById(productId) != product || !productName.equals(Item.itemRegistry.getNameForObject(product))) throw gap("ChiselBus 固定注册原型或成品引用变化");
            } catch (IllegalAccessException failure) { throw new IOException("ChiselBus 固定事实读取失败", failure); }
        }
        void definition(ForgeGregTechMachines.Definition definition) throws IOException {
            published();
            if (definition.prototype() != prototype || definition.id != id || !canonical.equals(definition.nativeCanonical)
                || definition.baseType != baseMetadata || definition.pipe || definition.circuitSlot != -1 || definition.stack().getItem() != product)
                throw gap("ChiselBus Definition 与固定原型不符");
        }
        Object shape(Object meta, boolean detached) throws IOException {
            published();
            try {
                if (meta == null || meta.getClass() != type || tier.getByte(meta) != tierValue || !canonical.equals(call(name, meta))
                    || (Integer) call(size, meta) != (meta == prototype ? prototypeSlots : placedSlots)
                    || !Boolean.FALSE.equals(call(select, meta)) || (Byte) call(metadata, meta) != baseMetadata) throw gap("ChiselBus 现场 exact 类型或槽规格变化");
                ItemStack[] inventory = (ItemStack[]) call(real, meta);
                if (inventory == null || inventory.length != (meta == prototype ? prototypeSlots : placedSlots)) throw gap("ChiselBus 真实数组与公开槽数不符");
                Object handler = ghosts.get(meta);
                if (handler == null || handler.getClass() != handlerType || (Integer) call(ghostSize, handler) != targetSlots) throw gap("ChiselBus 独立目标 handler 形状变化");
                for (int slot = 0; slot < targetSlots; slot++) if ((Integer) call(ghostLimit, handler, slot) != 1) throw gap("ChiselBus 原 handler 槽限变化");
                Object carrier = call(base, meta);
                if (carrier == null || carrier.getClass() != carrierType || call(baseMeta, carrier) != meta || (Integer) call(baseId, carrier) != id) throw gap("ChiselBus 本地载体与原型引用不符");
                TileEntity tile = (TileEntity) carrier;
                if (tile.getWorldObj() == null) { if (!detached) throw gap("ChiselBus 现场缺少世界"); }
                else if (tile.getWorldObj().isRemote || tile.getWorldObj().getTileEntity(tile.xCoord, tile.yCoord, tile.zCoord) != tile
                    || tile.getWorldObj().getBlockMetadata(tile.xCoord, tile.yCoord, tile.zCoord) != baseMetadata) throw gap("ChiselBus 现场世界或 metadata 引用变化");
                return handler;
            } catch (IllegalAccessException failure) { throw new IOException("ChiselBus 现场形状读取失败", failure); }
        }
        ItemStack[] targets(SemanticValue value) throws IOException {
            String problem = GregTechChiselBusProfile.INSTANCE.validate(value); if (!problem.isEmpty()) throw gap(problem);
            List<SemanticValue> values = SemanticFields.get(value, "targets").list();
            if (values.size() != targetSlots) throw gap("ChiselBus 目标数与固定型号不符");
            ItemStack[] result = new ItemStack[targetSlots];
            for (int slot = 0; slot < targetSlots; slot++) {
                SemanticValue item = values.get(slot); if (item.propertyValues().isEmpty()) continue;
                Item reference = items.get(SemanticFields.text(item, "identity")); ItemStack stack = ForgeInventoryCodec.stack(item);
                if (reference == null || stack.getItem() != reference || Item.itemRegistry.getObject(SemanticFields.text(item, "identity")) != reference
                    || Item.getItemById(Item.getIdFromItem(reference)) != reference || !item.equals(captureItem(itemTag(stack)))) throw gap("ChiselBus 目标完整物品或固定引用不能原样往返");
                result[slot] = stack;
            }
            return result;
        }
        SemanticValue configuration(Object meta) throws IOException {
            Object handler = shape(meta, false); List<SemanticValue> result = new ArrayList<>(targetSlots);
            for (int slot = 0; slot < targetSlots; slot++) {
                ItemStack item = (ItemStack) call(ghostGet, handler, slot);
                result.add(item == null ? SemanticValue.properties() : captureItem(itemTag(item)));
            }
            SemanticValue value = value(result); targets(value); return value;
        }
        void accepts(Object handler, ItemStack[] targets) throws IOException {
            for (int slot = 0; slot < targets.length; slot++) if (targets[slot] != null
                && !Boolean.TRUE.equals(call(ghostValid, handler, slot, targets[slot].copy()))) throw gap("ChiselBus 原 handler 拒绝目标物品");
        }
        void apply(Object meta, SemanticValue value) throws IOException {
            Object handler = shape(meta, false); ItemStack[] targets = targets(value); accepts(handler, targets);
            // public setStackInSlot 与正常 PhantomItemSlot 相同；合法数量由 Profile 的 GUI 域约束。
            for (int slot = 0; slot < targets.length; slot++) call(ghostSet, handler, slot, targets[slot] == null ? null : targets[slot].copy());
            if (!value.equals(configuration(meta)) || !encode(targets).equals(call(serialize, handler))) throw new IOException("ChiselBus 目标 setter 写后完整读回不符");
        }
    }
    private static Class<?> nativeClass(String name, ClassLoader loader) throws ClassNotFoundException, IOException {
        Class<?> type = Class.forName(name, false, loader);
        if (type != Class.forName(name, false, GregTechChiselBusCodec.class.getClassLoader())) throw gap("ChiselBus classSpace 不符：" + name);
        return type;
    }
    private static void field(Field field, String owner, Class<?> type, boolean immutable) throws IOException {
        int flags = field.getModifiers();
        if (!field.getDeclaringClass().getName().equals(owner) || field.getType() != type || !Modifier.isPublic(flags)
            || Modifier.isStatic(flags) || Modifier.isFinal(flags) != immutable) throw gap("ChiselBus public 字段最近声明变化：" + field.getName());
    }
    private static Method owned(Class<?> type, String name, String owner, Class<?> result, Class<?>... arguments) throws ReflectiveOperationException, IOException {
        Method method = type.getMethod(name, arguments); int flags = method.getModifiers();
        if (!method.getDeclaringClass().getName().equals(owner) || method.getReturnType() != result || !Modifier.isPublic(flags) || Modifier.isStatic(flags))
            throw gap("ChiselBus public 方法最近声明变化：" + name);
        return method;
    }
    private static Method staticOwned(Class<?> type, String name, Class<?> result, Class<?>... arguments) throws ReflectiveOperationException, IOException {
        Method method = type.getMethod(name, arguments);
        if (method.getDeclaringClass() != type || method.getReturnType() != result || !Modifier.isPublic(method.getModifiers()) || !Modifier.isStatic(method.getModifiers()))
            throw gap("ChiselBus static 方法最近声明变化：" + name);
        return method;
    }
    static Object call(Method method, Object target, Object... arguments) throws IOException {
        try { return method.invoke(target, arguments); }
        catch (ReflectiveOperationException failure) { throw new IOException("ChiselBus 原生调用失败：" + method.getName(), ForgeGregTechMachines.cause(failure)); }
    }
    static ForgeBlockContent.HostEncodingGap gap(String problem) { return new ForgeBlockContent.HostEncodingGap(problem); }
}
