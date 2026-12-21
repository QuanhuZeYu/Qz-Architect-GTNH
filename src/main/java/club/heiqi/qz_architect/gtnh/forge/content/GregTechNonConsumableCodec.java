package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechNonConsumableProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 9415/9416的来源与正常AE写入事实；资源只经原注入，配置只沿原UI字段。 */
final class GregTechNonConsumableCodec {
    static final String BASE = "gregtech.api.metatileentity.implementations.MTEHatchNonConsumableBase",
        NANITE = "gregtech.api.metatileentity.implementations.MTEHatchNanite",
        CATALYST = "gregtech.api.metatileentity.implementations.MTEHatchBulkCatalystHousing",
        HATCH = "gregtech.api.metatileentity.implementations.MTEHatch", TANK = "gregtech.api.metatileentity.implementations.MTEBasicTank",
        TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock", COMMON = GregTechMetaFacts.COMMON, META = GregTechMetaFacts.META;
    final Object prototype; final Class<?> type; final int id, tierValue, metadata;
    final GregTechMetaFacts.Registry registry; final GregTechMetaFacts.Carrier carrier;
    final Field inventory, tier, outputLocked;
    final Method name, size, real, count, template, capacity, validItem, saveItem, loadItem, save;
    GregTechNonConsumableCodec(Object prototype) throws ReflectiveOperationException, IOException {
        this.prototype = prototype; type = prototype.getClass();
        name = method(type, "getMetaName", COMMON, String.class);
        id = GregTechNonConsumableProfile.nativeId((String) call(name, prototype)); tierValue = GregTechNonConsumableProfile.tier(id);
        String exact = id == 9415 ? NANITE : id == 9416 ? CATALYST : "";
        registry = GregTechMetaFacts.registry(prototype, exact, id, GregTechNonConsumableProfile.machine(id), "非消耗舱");
        Class<?> parent = type.getSuperclass();
        for (String expected : new String[] {BASE, HATCH, TANK, TIERED, META, COMMON}) {
            if (parent != nativeClass(expected, type.getClassLoader())) throw gap("非消耗舱精确父链变化"); parent = parent.getSuperclass();
        }
        tier = field(type, "mTier", TIERED, byte.class); inventory = field(type, "mInventory", COMMON, ItemStack[].class);
        outputLocked = privateField(nativeClass(BASE, type.getClassLoader()), "isOutputSlotLocked", boolean.class, Modifier.PRIVATE);
        size = GregTechInventoryAbi.size(type, COMMON); real = method(type, "getRealInventory", COMMON, ItemStack[].class);
        count = method(type, "getItemCount", BASE, int.class); template = method(type, "getItemStack", BASE, ItemStack.class);
        capacity = method(type, "getItemCapacity", exact, int.class); validItem = method(type, "isValidItem", exact, boolean.class, ItemStack.class);
        save = method(type, "saveNBTData", BASE, void.class, NBTTagCompound.class);
        method(type, "loadNBTData", BASE, void.class, NBTTagCompound.class); method(type, "setItemNBT", BASE, void.class, NBTTagCompound.class);
        method(type, "isFacingValid", BASE, boolean.class, ForgeDirection.class);
        Class<?> utility = nativeClass("gregtech.api.util.GTUtility", type.getClassLoader());
        saveItem = staticMethod(utility, "saveItem", utility.getName(), NBTTagCompound.class, ItemStack.class);
        loadItem = staticMethod(utility, "loadItem", utility.getName(), ItemStack.class, NBTTagCompound.class);
        carrier = GregTechMetaFacts.carrier(type);
        metadata = ((Byte) call(method(type, "getTileEntityBaseType", TIERED, byte.class), prototype)).intValue();
        shape(prototype);
    }
    void publication(ForgeGregTechMachines.Definition definition) throws IOException {
        registry.published("非消耗舱");
        if (definition == null || definition.prototype() != prototype || definition.id != id || definition.pipe || definition.circuitSlot != -1
            || !GregTechNonConsumableProfile.machine(id).equals(definition.nativeCanonical)) throw gap("非消耗舱不属于本次固定Definition");
    }
    ItemStack[] shape(Object meta) throws IOException {
        registry.published("非消耗舱");
        if (meta == null || meta.getClass() != type || !GregTechNonConsumableProfile.machine(id).equals(call(name, meta))
            || ((Byte) read(tier, meta)).intValue() != tierValue || !Integer.valueOf(3).equals(call(size, meta))
            || !Integer.valueOf(Integer.MAX_VALUE).equals(call(capacity, meta))) throw gap("非消耗舱现场身份、三槽或INT容量变化");
        Object array = read(inventory, meta);
        if (!(array instanceof ItemStack[]) || ((ItemStack[]) array).length != 3 || call(real, meta) != array) throw gap("非消耗舱真实backing发生变化");
        return (ItemStack[]) array;
    }
    SemanticValue configuration(Object meta) throws IOException { shape(meta); return configurationValue(((Boolean) read(outputLocked, meta)).booleanValue()); }
    // 纯值编码与现场读取分名；Boolean向Object宽化优先于拆箱，不能使用同名重载。
    private static SemanticValue configurationValue(boolean locked) { return SemanticValue.properties(SemanticValue.property("output_locked", SemanticValue.bool(locked))); }
    SemanticValue readConfiguration(NBTTagCompound raw) throws IOException {
        if (raw.hasKey("outputLocked") && !raw.hasKey("outputLocked", 1)) throw gap("非消耗舱输出锁不是原生BYTE");
        return configurationValue(!raw.hasKey("outputLocked") || raw.getBoolean("outputLocked"));
    }
    void configure(Object meta, SemanticValue values) throws IOException {
        String invalid = GregTechNonConsumableProfile.INSTANCE.validate(values); if (!invalid.isEmpty()) throw gap(invalid);
        shape(meta); SemanticValue before = observe(meta); boolean requested = SemanticFields.flag(values, "output_locked");
        try { outputLocked.setBoolean(meta, requested); } catch (IllegalAccessException failure) { throw new IOException("非消耗舱输出锁UI字段不可写", failure); }
        if (!before.equals(observe(meta)) || !values.equals(configuration(meta))) throw gap("非消耗舱配置写入改变物品或未回证");
    }
    SemanticValue capture(NBTTagCompound raw, GregTechItemNames items) throws IOException {
        if (raw == null || !raw.hasKey("itemCount", 3) || raw.getInteger("itemCount") < 0) throw gap("非消耗舱缺少非负INT itemCount");
        SemanticValue template = SemanticValue.properties();
        if (raw.hasKey("itemStack")) {
            if (!raw.hasKey("itemStack", 10)) throw gap("非消耗舱模板不是compound");
            NBTTagCompound encoded = raw.getCompoundTag("itemStack"); ItemStack loaded = (ItemStack) call(loadItem, null, encoded.copy());
            if (loaded == null || !encoded.equals(call(saveItem, null, loaded))) throw gap("非消耗舱模板不能由原saveItem/loadItem完整往返");
            template = stack(loaded, items);
        }
        List<SemanticValue> slots = new ArrayList<>(); boolean[] seen = new boolean[3];
        if (!raw.hasKey("Inventory", 9)) throw gap("非消耗舱来源缺少完整Inventory列表");
        NBTTagList list = (NBTTagList) raw.getTag("Inventory");
        if (list.tagCount() > 3 || list.tagCount() > 0 && list.func_150303_d() != 10) throw gap("非消耗舱Inventory槽数或compound类型无效");
        ItemStack[] physical = new ItemStack[3];
        for (int at = 0; at < list.tagCount(); at++) {
            NBTTagCompound encoded = (NBTTagCompound) list.getCompoundTagAt(at).copy();
            if (!encoded.hasKey("IntSlot", 3)) throw gap("非消耗舱库存缺少INT槽号");
            int slot = encoded.getInteger("IntSlot"); encoded.removeTag("IntSlot");
            if (slot < 0 || slot > 2 || seen[slot]) throw gap("非消耗舱槽号重复或越界"); seen[slot] = true;
            ItemStack loaded = (ItemStack) call(loadItem, null, encoded.copy());
            if (loaded == null || !encoded.equals(call(saveItem, null, loaded))) throw gap("非消耗舱槽物品完整根不能原生往返");
            physical[slot] = loaded;
        }
        for (int slot = 0; slot < 2; slot++) if (physical[slot] != null) slots.add(SemanticFields.with(stack(physical[slot], items), "slot", SemanticValue.intValue(slot)));
        // 2由工作tick派生；停机或AE刚换模板时可以仍是旧显示，绝不把其数量计成材料。
        if (physical[2] != null) stack(physical[2], items);
        SemanticValue result = layout(raw.getInteger("itemCount"), template, slots); require(result, items); return result;
    }
    SemanticValue observe(Object meta) throws IOException {
        ItemStack[] physical = shape(meta); int bulk = (Integer) call(count, meta);
        List<SemanticValue> slots = new ArrayList<>();
        for (int slot = 0; slot < 2; slot++) if (physical[slot] != null) slots.add(SemanticFields.with(stack(physical[slot], null), "slot", SemanticValue.intValue(slot)));
        SemanticValue result = layout(bulk, stack((ItemStack) call(template, meta), null), slots); require(result, null); return result;
    }
    private static SemanticValue layout(int bulk, SemanticValue template, List<SemanticValue> slots) {
        return SemanticValue.properties(SemanticValue.property("bulk", SemanticValue.intValue(bulk)), SemanticValue.property("template", template), SemanticValue.property("slots", SemanticValue.list(slots)));
    }
    private SemanticValue stack(ItemStack stack, GregTechItemNames items) throws IOException {
        if (stack == null) return SemanticValue.properties(); if (stack.stackSize < 0) throw gap("非消耗舱物品数量不是非负INT");
        SemanticValue item = GregTechTemplateItems.materialTemplate(stack); if (items != null) items.require(SemanticFields.text(item, "identity"));
        return SemanticValue.properties(SemanticValue.property("item", item), SemanticValue.property("count", SemanticValue.intValue(stack.stackSize)));
    }
    void require(SemanticValue value, GregTechItemNames items) throws IOException {
        try { GregTechNonConsumableProfile.totals(value); } catch (IllegalArgumentException | ArithmeticException invalid) { throw gap(invalid.getMessage()); }
        List<SemanticValue> stacks = new ArrayList<>(SemanticFields.get(value, "slots").list());
        SemanticValue template = GregTechNonConsumableProfile.template(value); if (!template.propertyValues().isEmpty()) stacks.add(template);
        for (SemanticValue stack : stacks) {
            SemanticValue key = GregTechNonConsumableProfile.item(stack); if (items != null) items.require(SemanticFields.text(key, "identity"));
            GregTechTemplateItems.restoreMaterialTemplate(key);
        }
    }
    private static Field privateField(Class<?> owner, String name, Class<?> value, int modifiers) throws ReflectiveOperationException, IOException {
        Field field = owner.getDeclaredField(name); if (field.getType() != value || field.getModifiers() != modifiers) throw gap("非消耗舱私有字段声明变化：" + name);
        field.setAccessible(true); return field;
    }
    static final class Normal {
        final GregTechNonConsumableCodec source;
        final Method create, setSize, aeSize, inject, extract, allowedWork, equal;
        final Method hasListeners, hasPendingChanges;
        final Object simulate, modulate; final Field handler, listeners; final Class<?> aeType;
        Normal(GregTechNonConsumableCodec source) throws ReflectiveOperationException, IOException {
            this.source = source; ClassLoader loader = source.type.getClassLoader();
            aeType = nativeClass("appeng.util.item.AEItemStack", loader); Class<?> iae = nativeClass("appeng.api.storage.data.IAEItemStack", loader), aeStack = nativeClass("appeng.util.item.AEStack", loader), stack = nativeClass("appeng.api.storage.data.IAEStack", loader);
            Class<?> action = nativeClass("appeng.api.config.Actionable", loader), actor = nativeClass("appeng.api.networking.security.BaseActionSource", loader);
            create = staticMethod(aeType, "create", aeType.getName(), aeType, ItemStack.class);
            setSize = method(aeType, "setStackSize", aeStack.getName(), stack, long.class); aeSize = method(aeType, "getStackSize", aeStack.getName(), long.class);
            simulate = read(staticField(action, "SIMULATE", action.getName(), action), null); modulate = read(staticField(action, "MODULATE", action.getName(), action), null);
            inject = method(source.type, "injectItems", BASE, iae, iae, action, actor); extract = method(source.type, "extractItems", BASE, iae, iae, action, actor);
            Class<?> nativeHandler = nativeClass("gregtech.crossmod.ae2.MEItemInventoryHandler", loader);
            handler = privateField(nativeClass(BASE, loader), "meInventoryHandler", nativeHandler, Modifier.PRIVATE | Modifier.FINAL);
            Method observer;
            try {
                observer = method(nativeHandler, "hasListeners", nativeHandler.getName(), boolean.class);
            } catch (NoSuchMethodException legacy) {
                observer = null;
            }
            hasListeners = observer;
            if (observer == null) {
                listeners = privateField(nativeHandler, "listeners", java.util.Map.class, Modifier.PRIVATE | Modifier.FINAL);
                hasPendingChanges = null;
            } else {
                listeners = null;
                hasPendingChanges = method(nativeHandler, "hasPendingChanges", nativeHandler.getName(), boolean.class);
            }
            allowedWork = method(source.carrier.carrierType, "isAllowedToWork", GregTechMetaFacts.BASE, boolean.class);
            Class<?> utility = nativeClass("gregtech.api.util.GTUtility", loader); equal = staticMethod(utility, "areStacksEqual", utility.getName(), boolean.class, ItemStack.class, ItemStack.class);
        }
        void safe(Object meta) throws IOException {
            source.shape(meta); source.carrier.live(meta, source.id, source.metadata, meta == source.prototype, "非消耗舱");
            // hasActiveMEConnection 会清理监听。旧版只读监听表，新版还须排除等待分发的变更。
            Object inventory = read(handler, meta);
            if (inventory == null) throw gap("非消耗舱缺少 ME 库存");
            if (hasListeners != null) {
                if (Boolean.TRUE.equals(call(hasListeners, inventory)) || Boolean.TRUE.equals(call(hasPendingChanges, inventory))) {
                    throw gap("非消耗舱存在 ME 监听或待分发的库存变更");
                }
            } else {
                Object attached = read(listeners, inventory);
                if (!(attached instanceof java.util.Map) || !((java.util.Map<?, ?>) attached).isEmpty()) {
                    throw gap("非消耗舱存在 ME 监听，暂不能安全变更资源");
                }
            }
            if (Boolean.TRUE.equals(call(allowedWork, source.carrier.tile(meta)))) throw gap("非消耗舱资源写入需要先停用原生搬运tick");
        }
        void safeLayout(Object meta, SemanticValue value, boolean work) throws IOException {
            source.require(value, null); SemanticValue template = GregTechNonConsumableProfile.template(value);
            ItemStack seed = template.propertyValues().isEmpty() ? null : GregTechTemplateItems.restoreMaterialTemplate(GregTechNonConsumableProfile.item(template));
            long bulk = GregTechNonConsumableProfile.bulk(value);
            for (SemanticValue slot : SemanticFields.get(value, "slots").list()) {
                ItemStack item = GregTechTemplateItems.restoreMaterialTemplate(GregTechNonConsumableProfile.item(slot));
                int count = GregTechNonConsumableProfile.count(SemanticFields.get(slot, "count"));
                if (count > Math.min(64, item.getMaxStackSize())) throw gap("非消耗舱物理缓冲超出正常限堆");
                if (work && seed != null && Boolean.TRUE.equals(call(equal, null, seed, item))) {
                    if (!GregTechNonConsumableProfile.item(template).equals(GregTechNonConsumableProfile.item(slot))) throw gap("非消耗舱原生弱等价会吞掉完整物品资料");
                    if (SemanticFields.integer(slot, "slot", -1) == 0 && Math.addExact(bulk, (long) count) > Integer.MAX_VALUE) throw gap("非消耗舱输入搬运将溢出原生INT");
                }
            }
        }
        void inject(Object meta, SemanticValue target, GregTechItemNames items, GregTechResourceOperations.WriteBoundary boundary) throws IOException {
            safe(meta); source.require(target, items); SemanticValue before = source.observe(meta);
            GregTechNonConsumableResources.validateTransition(target, before);
            int delta = GregTechNonConsumableProfile.bulk(target) - GregTechNonConsumableProfile.bulk(before); if (delta == 0) return;
            SemanticValue key = GregTechNonConsumableProfile.item(GregTechNonConsumableProfile.template(target));
            ItemStack seed = GregTechTemplateItems.restoreMaterialTemplate(key);
            if (!Boolean.TRUE.equals(call(source.validItem, meta, seed))) throw gap("非消耗舱不接受目标物品种类");
            // 空模板先交目标模板的原数量seed；仅0<seed<=bulk可正常达到，余量沿同模板追加。
            if (GregTechNonConsumableProfile.template(before).propertyValues().isEmpty()) {
                int amount = GregTechNonConsumableProfile.count(SemanticFields.get(GregTechNonConsumableProfile.template(target), "count"));
                transfer(meta, key, amount, boundary); delta = Math.subtractExact(delta, amount);
            }
            if (delta > 0) transfer(meta, key, delta, boundary);
            if (!target.equals(source.observe(meta))) throw new GregTechResourceOperations.Uncertain("非消耗舱注入后完整布局未回证");
        }
        private void transfer(Object meta, SemanticValue key, int amount, GregTechResourceOperations.WriteBoundary boundary) throws IOException {
            SemanticValue before = source.observe(meta), config = source.configuration(meta);
            ItemStack display = source.shape(meta)[2]; NBTTagCompound displayRaw = display == null ? null : (NBTTagCompound) call(source.saveItem, null, display);
            Object request = request(key, amount), remainder = call(inject, meta, request, simulate, null);
            if (!before.equals(source.observe(meta)) || !config.equals(source.configuration(meta)) || !java.util.Objects.equals(displayRaw, source.shape(meta)[2] == null ? null : call(source.saveItem, null, source.shape(meta)[2]))) throw new GregTechResourceOperations.Uncertain("非消耗舱模拟污染原始完整状态");
            if (remainder != null) throw gap("非消耗舱原生模拟未完整接受正差");
            safe(meta); boundary.begin(); Object returned = call(inject, meta, request(key, amount), modulate, null);
            if (returned != null || GregTechNonConsumableProfile.bulk(source.observe(meta)) != Math.addExact(GregTechNonConsumableProfile.bulk(before), amount)) throw new GregTechResourceOperations.Uncertain("非消耗舱真实注入数量未回证");
            if (!config.equals(source.configuration(meta))) throw new GregTechResourceOperations.Uncertain("非消耗舱真实注入改变玩家配置");
        }
        private Object request(SemanticValue key, int amount) throws IOException {
            Object request = call(create, null, GregTechTemplateItems.restoreMaterialTemplate(key));
            if (request == null || request.getClass() != aeType) throw gap("非消耗舱AE请求工厂类型变化");
            call(setSize, request, (long) amount); if (!Long.valueOf(amount).equals(call(aeSize, request))) throw gap("非消耗舱AE请求数量变化"); return request;
        }
    }
    static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
