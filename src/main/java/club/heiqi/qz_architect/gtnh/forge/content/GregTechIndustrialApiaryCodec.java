package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechIndustrialApiaryProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;

/** 来源三根独立解码；normal 配置和升级操作分别冻结在所属原型 Facts。 */
final class GregTechIndustrialApiaryCodec {
    static final String BASIC = "gregtech.api.metatileentity.implementations.MTEBasicMachine";
    private static final String ROOT = "gregtech.api.metatileentity.", COMMON = ROOT + "CommonMetaTileEntity", META = ROOT + "MetaTileEntity",
        TIERED = ROOT + "implementations.MTETieredMachineBlock", TANK = ROOT + "implementations.MTEBasicTank",
        UPGRADE = "gregtech.api.util.GTApiaryUpgrade", MODIFIER = "gregtech.api.util.GTApiaryModifier";
    private GregTechIndustrialApiaryCodec() {}
    static int sourceSlots(ForgeGregTechMachines.Definition definition, Object prototype, GregTechMetaBindings.Binding binding) throws IOException {
        if (definition == null || definition.prototype() != prototype || !GregTechIndustrialApiaryBinding.supported(prototype)
            || definition.profiles.binding(GregTechIndustrialApiaryProfile.ID) != binding || definition.pipe
            || definition.id != GregTechIndustrialApiaryProfile.META_ID || !GregTechIndustrialApiaryProfile.MACHINE.equals(definition.nativeCanonical))
            throw gap("工业蜂房来源不属当前固定9399原型");
        return GregTechIndustrialApiaryProfile.INVENTORY_SLOTS;
    }
    static SemanticValue capture(NBTTagCompound source) throws IOException {
        NBTTagCompound owned = new NBTTagCompound();
        for (String key : new String[] {"mSpeed", "mLockedSpeed", "mAutoQueen"}) if (source.hasKey(key)) owned.setTag(key, source.getTag(key).copy());
        String invalid = GregTechIndustrialApiaryProfile.INSTANCE.sourceProblem(ForgeSemanticNbt.project(owned));
        if (!invalid.isEmpty()) throw gap(invalid);
        // 原 load 的速度/锁缺省是0/false，autoQueen缺省保构造true。
        return GregTechIndustrialApiaryProfile.values(source.getInteger("mSpeed"), source.getBoolean("mLockedSpeed"),
            !source.hasKey("mAutoQueen") || source.getBoolean("mAutoQueen"));
    }
    static final class SourceFacts {
        final Object prototype; final Class<?> type, baseType; final Object[] registry;
        final Field registryField, tier, inputCount, outputs; final Method name, size, real, base, baseMeta, baseId, speed, locked, autoQueen;
        final Item item; final int itemId, metadata; final String itemName;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; type = prototype.getClass(); ClassLoader loader = type.getClassLoader(); Class<?> current = type;
            for (String owner : new String[] {GregTechIndustrialApiaryBinding.TYPE, BASIC, TANK, TIERED, META, COMMON}) {
                if (current == null || current != Class.forName(owner, false, loader)
                    || current != Class.forName(owner, false, GregTechIndustrialApiaryCodec.class.getClassLoader())) throw gap("工业蜂房父链或classSpace变化：" + owner);
                current = current.getSuperclass();
            }
            if (!IInventory.class.isAssignableFrom(type)) throw gap("工业蜂房缺少真实IInventory");
            Class<?> api = Class.forName("gregtech.api.GregTechAPI", false, loader), contract = Class.forName("gregtech.api.interfaces.metatileentity.IMetaTileEntity", false, loader);
            registryField = api.getField("METATILEENTITIES"); field(registryField, api.getName(), java.lang.reflect.Array.newInstance(contract, 0).getClass(), true, true);
            registry = (Object[]) registryField.get(null);
            tier = type.getField("mTier"); field(tier, TIERED, byte.class, false, true);
            inputCount = type.getField("mInputSlotCount"); field(inputCount, BASIC, int.class, false, true);
            outputs = type.getField("mOutputItems"); field(outputs, BASIC, ItemStack[].class, false, true);
            field(type.getField("mInventory"), COMMON, ItemStack[].class, false, true);
            name = owned(type, "getMetaName", COMMON, String.class, false); size = GregTechInventoryAbi.size(type, COMMON);
            real = owned(type, "getRealInventory", COMMON, ItemStack[].class, false); GregTechInventoryAbi.get(type, COMMON);
            Class<?> tile = Class.forName("gregtech.api.interfaces.tileentity.IGregTechTileEntity", false, loader);
            base = owned(type, "getBaseMetaTileEntity", META, tile, false);
            baseType = Class.forName(ROOT + "BaseMetaTileEntity", false, loader);
            baseMeta = owned(baseType, "getMetaTileEntity", baseType.getName(), contract, false);
            baseId = owned(baseType, "getMetaTileID", baseType.getName(), int.class, false);
            owned(type, "saveNBTData", GregTechIndustrialApiaryBinding.TYPE, void.class, false, NBTTagCompound.class);
            metadata = ((Byte) call(owned(type, "getTileEntityBaseType", TIERED, byte.class, false), prototype)).intValue();
            ItemStack body = (ItemStack) call(owned(type, "getStackForm", META, ItemStack.class, false, long.class), prototype, 1L);
            if (body == null || body.stackSize != 1 || body.getItemDamage() != GregTechIndustrialApiaryProfile.META_ID || body.getTagCompound() != null
                || body.getItem() == null || body.getItem().getClass() != Class.forName("gregtech.common.blocks.ItemMachines", false, loader)) throw gap("工业蜂房成品身份变化");
            item = body.getItem(); itemId = Item.getIdFromItem(item); itemName = (String) Item.itemRegistry.getNameForObject(item);
            if (itemName == null) throw gap("工业蜂房成品缺少命名身份");
            speed = owned(type, "getSpeed", GregTechIndustrialApiaryBinding.TYPE, int.class, false);
            locked = owned(type, "isLockedSpeed", GregTechIndustrialApiaryBinding.TYPE, boolean.class, false);
            autoQueen = owned(type, "isAutoQueen", GregTechIndustrialApiaryBinding.TYPE, boolean.class, false);
            shape(prototype); registered();
        }
        void registered() throws IOException {
            try {
                if (registryField.get(null) != registry || registry.length <= GregTechIndustrialApiaryProfile.META_ID
                    || registry[GregTechIndustrialApiaryProfile.META_ID] != prototype || Item.itemRegistry.getObject(itemName) != item
                    || Item.getItemById(itemId) != item) throw gap("工业蜂房固定注册代际变化");
            } catch (IllegalAccessException unavailable) { throw new IOException("工业蜂房注册读取失败", unavailable); }
        }
        void definition(ForgeGregTechMachines.Definition definition) throws IOException {
            if (definition == null || definition.prototype() != prototype || definition.id != GregTechIndustrialApiaryProfile.META_ID
                || definition.baseType != metadata || !GregTechIndustrialApiaryProfile.MACHINE.equals(definition.nativeCanonical)) throw gap("工业蜂房Definition与固定事实不符");
            registered(); ItemStack body = definition.stack();
            if (body.getItem() != item || body.getItemDamage() != GregTechIndustrialApiaryProfile.META_ID || body.stackSize != 1 || body.getTagCompound() != null)
                throw gap("工业蜂房Definition成品变化");
        }
        ItemStack[] shape(Object meta) throws IOException {
            if (meta == null || meta.getClass() != type || !GregTechIndustrialApiaryProfile.MACHINE.equals(call(name, meta))
                || !Integer.valueOf(GregTechIndustrialApiaryProfile.INVENTORY_SLOTS).equals(call(size, meta))) throw gap("工业蜂房类型、命名或21槽布局变化");
            Object inventory = call(real, meta);
            try {
                Object pending = outputs.get(meta);
                if (!(inventory instanceof ItemStack[]) || ((ItemStack[]) inventory).length != GregTechIndustrialApiaryProfile.INVENTORY_SLOTS
                    || tier.getByte(meta) != GregTechIndustrialApiaryProfile.TIER || inputCount.getInt(meta) != 6
                    || !(pending instanceof ItemStack[]) || ((ItemStack[]) pending).length != 9) throw gap("工业蜂房固定6输入/9输出布局变化");
            } catch (IllegalAccessException unavailable) { throw new IOException("工业蜂房布局读取失败", unavailable); }
            return (ItemStack[]) inventory;
        }
        TileEntity live(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
            definition(definition); shape(meta); Object host = call(base, meta);
            if (!baseType.isInstance(host) || !(host instanceof TileEntity) || call(baseMeta, host) != meta
                || !Integer.valueOf(GregTechIndustrialApiaryProfile.META_ID).equals(call(baseId, host))) throw gap("工业蜂房当前载体/MTE不符");
            TileEntity tile = (TileEntity) host;
            if (tile.isInvalid() || tile.getWorldObj() == null || tile.getWorldObj().isRemote
                || tile.getWorldObj().getTileEntity(tile.xCoord, tile.yCoord, tile.zCoord) != tile) throw gap("工业蜂房需要当前服务端真实现场");
            return tile;
        }
        SemanticValue configuration(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
            live(definition, meta);
            SemanticValue value = GregTechIndustrialApiaryProfile.values((Integer) call(speed, meta), (Boolean) call(locked, meta), (Boolean) call(autoQueen, meta));
            String invalid = GregTechIndustrialApiaryProfile.INSTANCE.validate(value); if (!invalid.isEmpty()) throw gap(invalid); return value;
        }
    }
    static final class Facts {
        final Method speed, locked, autoQueen, update, maxSpeed, automated, limit, isUpgrade, upgrade, compatible, applyModifiers;
        final Constructor<?> modifier; final Field derivedMax, derivedAutomation; final Object nativeUpgradeItem; final Field upgradeItem;
        Facts(Class<?> type) throws ReflectiveOperationException, IOException {
            ClassLoader loader = type.getClassLoader();
            GregTechInventoryAbi.set(type, GregTechIndustrialApiaryBinding.TYPE);
            ownedAlias(type, "isItemValidForSlot", "func_94041_b", GregTechIndustrialApiaryBinding.TYPE, boolean.class, int.class, ItemStack.class);
            owned(type, "initDefaultModes", BASIC, void.class, false, NBTTagCompound.class);
            owned(type, "loadNBTData", GregTechIndustrialApiaryBinding.TYPE, void.class, false, NBTTagCompound.class);
            speed = owned(type, "setSpeed", GregTechIndustrialApiaryBinding.TYPE, void.class, false, int.class);
            locked = owned(type, "setLockedSpeed", GregTechIndustrialApiaryBinding.TYPE, void.class, false, boolean.class);
            autoQueen = owned(type, "setAutoQueen", GregTechIndustrialApiaryBinding.TYPE, void.class, false, boolean.class);
            update = owned(type, "updateModifiers", GregTechIndustrialApiaryBinding.TYPE, void.class, false);
            maxSpeed = owned(type, "getMaxSpeed", GregTechIndustrialApiaryBinding.TYPE, int.class, false);
            automated = owned(type, "isAutomated", GregTechIndustrialApiaryBinding.TYPE, boolean.class, false);
            limit = owned(type, "getStackSizeLimit", GregTechIndustrialApiaryBinding.TYPE, int.class, false, int.class, ItemStack.class);
            Class<?> upgrades = Class.forName(UPGRADE, false, loader), mods = Class.forName(MODIFIER, false, loader);
            if (!upgrades.isEnum()) throw gap("工业蜂房升级不属已核enum");
            Class<?> itemType = Class.forName("gregtech.common.items.MetaGeneratedItem03", false, loader);
            upgradeItem = itemType.getField("INSTANCE"); field(upgradeItem, itemType.getName(), itemType, true, false);
            nativeUpgradeItem = upgradeItem.get(null);
            isUpgrade = owned(upgrades, "isUpgrade", UPGRADE, boolean.class, true, ItemStack.class);
            upgrade = owned(upgrades, "getUpgrade", UPGRADE, upgrades, true, ItemStack.class);
            compatible = owned(upgrades, "isAllowedToWorkWith", UPGRADE, boolean.class, false, ItemStack.class);
            applyModifiers = owned(upgrades, "applyModifiers", UPGRADE, void.class, false, mods, ItemStack.class);
            modifier = mods.getConstructor(); derivedMax = mods.getField("maxSpeed"); field(derivedMax, MODIFIER, int.class, false, false);
            derivedAutomation = mods.getField("isAutomated"); field(derivedAutomation, MODIFIER, boolean.class, false, false);
        }
        int normalMaximum(SourceFacts source, Object meta) throws IOException {
            ItemStack[] inventory = source.shape(meta); Object mods;
            try { mods = modifier.newInstance(); }
            catch (ReflectiveOperationException unavailable) { throw new IOException("工业蜂房modifier构造失败", unavailable); }
            for (int slot = GregTechIndustrialApiaryProfile.UPGRADE_FIRST; slot <= GregTechIndustrialApiaryProfile.UPGRADE_LAST; slot++) {
                ItemStack stack = inventory[slot]; if (stack == null) continue;
                Object value = upgrade(stack); int capacity = (Integer) call(limit, meta, slot, stack);
                if (stack.stackSize < 1 || stack.stackSize > capacity || !((IInventory) meta).isItemValidForSlot(slot, stack)) throw gap("工业蜂房现有升级不在正常GUI槽域：" + slot);
                call(applyModifiers, value, mods, stack);
            }
            try {
                int maximum = derivedMax.getInt(mods);
                if (maximum < 0 || maximum > 8) throw gap("工业蜂房升级导出的速度超出0..8");
                return maximum;
            } catch (IllegalAccessException unavailable) { throw new IOException("工业蜂房正常速度读取失败", unavailable); }
        }
        boolean currentAutomated(SourceFacts source, Object meta) throws IOException {
            Object mods;
            try { mods = modifier.newInstance(); }
            catch (ReflectiveOperationException unavailable) { throw new IOException("工业蜂房只读modifier构造失败", unavailable); }
            ItemStack[] slots = source.shape(meta);
            for (int slot = 7; slot <= 10; slot++) if (slots[slot] != null) call(applyModifiers, upgrade(slots[slot]), mods, slots[slot]);
            try { return derivedAutomation.getBoolean(mods); }
            catch (IllegalAccessException unavailable) { throw new IOException("工业蜂房实际自动化升级读取失败", unavailable); }
        }
        Object upgrade(ItemStack stack) throws IOException {
            try { if (upgradeItem.get(null) != nativeUpgradeItem || stack == null || stack.getItem() != nativeUpgradeItem) throw gap("工业蜂房升级原生物品代际变化"); }
            catch (IllegalAccessException unavailable) { throw new IOException("工业蜂房升级物品读取失败", unavailable); }
            if (stack == null || !Boolean.TRUE.equals(call(isUpgrade, null, stack))) throw gap("工业蜂房配置槽只接受真实apiaryUpgrade");
            Object value = call(upgrade, null, stack); if (value == null) throw gap("工业蜂房升级没有265原生处理器"); return value;
        }
        void reachable(SourceFacts source, Object meta, SemanticValue value) throws IOException {
            int maximum = normalMaximum(source, meta), desired = SemanticFields.integer(value, "speed", -1);
            if (desired > maximum) throw gap("工业蜂房当前升级只能达到速度" + maximum + "，配置需要" + desired + "；先完成真实升级付料安装");
            if (SemanticFields.flag(value, "locked_speed") && desired != maximum) throw gap("工业蜂房锁速配置须等于当前升级最大速度" + maximum);
            if (Boolean.TRUE.equals(call(automated, meta)) && !call(source.autoQueen, meta).equals(SemanticFields.flag(value, "auto_queen")))
                throw gap("工业蜂房自动化升级启用时原GUI锁定自动蜂后开关");
        }
        void apply(SourceFacts source, ForgeGregTechMachines.Definition definition, Object meta, SemanticValue value) throws IOException {
            TileEntity tile = source.live(definition, meta); reachable(source, meta, value);
            if (!Integer.valueOf(normalMaximum(source, meta)).equals(call(maxSpeed, meta))) throw gap("工业蜂房配置前尚未完成正常updateModifiers");
            call(locked, meta, SemanticFields.flag(value, "locked_speed"));
            call(speed, meta, SemanticFields.integer(value, "speed", 0));
            if (!Boolean.TRUE.equals(call(automated, meta))) call(autoQueen, meta, SemanticFields.flag(value, "auto_queen"));
            tile.markDirty();
            if (!value.equals(source.configuration(definition, meta))) throw gap("工业蜂房正常配置完整读回不符");
        }
    }
    private static Method ownedAlias(Class<?> type, String mcp, String srg, String owner, Class<?> result, Class<?>... arguments)
        throws ReflectiveOperationException, IOException {
        try { return owned(type, mcp, owner, result, false, arguments); }
        catch (NoSuchMethodException unavailable) { return owned(type, srg, owner, result, false, arguments); }
    }
    private static Method owned(Class<?> type, String name, String owner, Class<?> returns, boolean isStatic, Class<?>... arguments)
        throws ReflectiveOperationException, IOException {
        Method method = type.getMethod(name, arguments); int modifiers = method.getModifiers();
        if (!owner.equals(method.getDeclaringClass().getName()) || method.getReturnType() != returns || !Modifier.isPublic(modifiers)
            || Modifier.isStatic(modifiers) != isStatic) throw gap("工业蜂房公开方法ABI不符：" + name); return method;
    }
    private static void field(Field field, String owner, Class<?> type, boolean isStatic, boolean isFinal) throws IOException {
        int modifiers = field.getModifiers();
        if (!owner.equals(field.getDeclaringClass().getName()) || field.getType() != type || !Modifier.isPublic(modifiers)
            || Modifier.isStatic(modifiers) != isStatic || Modifier.isFinal(modifiers) != isFinal) throw gap("工业蜂房公开字段ABI不符：" + field.getName());
    }
    static Object call(Method method, Object owner, Object... arguments) throws IOException {
        try { return method.invoke(owner, arguments); }
        catch (ReflectiveOperationException | RuntimeException failure) { throw new IOException("工业蜂房公开入口失败：" + method.getName(), ForgeGregTechMachines.cause(failure)); }
    }
    static ForgeBlockContent.HostEncodingGap gap(String reason) { return new ForgeBlockContent.HostEncodingGap(reason); }
}
