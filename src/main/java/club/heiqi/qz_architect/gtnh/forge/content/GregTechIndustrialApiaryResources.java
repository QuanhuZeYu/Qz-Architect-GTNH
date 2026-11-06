package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Action;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Outcome;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Plan;
import club.heiqi.qz_architect.core.construction.ConstructionData.Actual;
import club.heiqi.qz_architect.core.construction.ConstructionStatus.Mode;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechIndustrialApiaryProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.forge.construction.GregTechIndustrialApiaryConstruction;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 四个升级槽唯一资源owner；普通21槽视图隐去这些下标，付料由共同INSTALL预扣。 */
public final class GregTechIndustrialApiaryResources implements GregTechResourceOperations {
    private final GregTechIndustrialApiaryBinding binding;
    private final ForgeGregTechMachines.Definition definition;
    private final GregTechIndustrialApiaryCodec.SourceFacts source;
    private final GregTechIndustrialApiaryCodec.Facts operations;
    GregTechIndustrialApiaryResources(GregTechIndustrialApiaryBinding binding, ForgeGregTechMachines.Definition definition,
        GregTechIndustrialApiaryCodec.SourceFacts source, GregTechIndustrialApiaryCodec.Facts operations) {
        this.binding = binding; this.definition = definition; this.source = source; this.operations = operations;
    }
    public static GregTechIndustrialApiaryResources from(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechMetaBindings.Binding binding = definition.profiles.binding(GregTechIndustrialApiaryProfile.ID);
        return binding instanceof GregTechIndustrialApiaryBinding ? ((GregTechIndustrialApiaryBinding) binding).resources(definition) : null;
    }
    static SemanticValue empty() { return SemanticValue.properties(SemanticValue.property("items", SemanticValue.list(Collections.emptyList()))); }
    static SemanticValue capture(NBTTagCompound tag) throws IOException {
        if (tag.hasKey("Inventory") && !tag.hasKey("Inventory", 9)) throw GregTechIndustrialApiaryCodec.gap("工业蜂房Inventory不是LIST");
        List<SemanticValue> entries = new ArrayList<>(); NBTTagList inventory = tag.getTagList("Inventory", 10);
        for (int index = 0; index < inventory.tagCount(); index++) {
            NBTTagCompound entry = inventory.getCompoundTagAt(index);
            if (!entry.hasKey("IntSlot", 3)) throw GregTechIndustrialApiaryCodec.gap("工业蜂房原库存IntSlot须为INT");
            int slot = entry.getInteger("IntSlot"); if (!GregTechIndustrialApiaryProfile.upgradeSlot(slot)) continue;
            NBTTagCompound item = (NBTTagCompound) entry.copy(); item.removeTag("IntSlot");
            ItemStack stack = ItemStack.loadItemStackFromNBT(item);
            if (stack == null || stack.stackSize < 1 || !item.equals(stack.writeToNBT(new NBTTagCompound()))) throw GregTechIndustrialApiaryCodec.gap("工业蜂房升级完整物品根无法往返");
            entries.add(entry(slot, stack));
        }
        SemanticValue value = SemanticValue.properties(SemanticValue.property("items", SemanticValue.list(entries)));
        try { GregTechIndustrialApiaryProfile.entries(value); } catch (IllegalArgumentException invalid) { throw GregTechIndustrialApiaryCodec.gap(invalid.getMessage()); }
        return value;
    }
    public SemanticValue observe(Object meta) throws IOException {
        source.definition(definition); ItemStack[] inventory = source.shape(meta); List<SemanticValue> entries = new ArrayList<>();
        for (int slot = 7; slot <= 10; slot++) if (inventory[slot] != null) entries.add(entry(slot, inventory[slot]));
        return SemanticValue.properties(SemanticValue.property("items", SemanticValue.list(entries)));
    }
    private static SemanticValue entry(int slot, ItemStack stack) throws IOException {
        return SemanticValue.properties(SemanticValue.property("slot", SemanticValue.intValue(slot)),
            SemanticValue.property("item", GregTechDigitalChestStore.template(stack)), SemanticValue.property("count", SemanticValue.intValue(stack.stackSize)));
    }
    public void require(SemanticValue value) throws IOException {
        source.definition(definition);
        try {
            Map<Integer, SemanticValue> entries = GregTechIndustrialApiaryProfile.entries(value); List<ItemStack> placed = new ArrayList<>();
            for (Map.Entry<Integer, SemanticValue> entry : entries.entrySet()) {
                ItemStack item = restore(entry.getValue()); Object upgrade = operations.upgrade(item);
                int limit = (Integer) GregTechIndustrialApiaryCodec.call(operations.limit, source.prototype, entry.getKey(), item);
                if (item.stackSize > Math.min(limit, item.getMaxStackSize())) throw GregTechIndustrialApiaryCodec.gap("工业蜂房升级超出原生槽上限");
                for (ItemStack other : placed) if (operations.upgrade(other) == upgrade
                    || !Boolean.TRUE.equals(GregTechIndustrialApiaryCodec.call(operations.compatible, upgrade, other))
                    || !Boolean.TRUE.equals(GregTechIndustrialApiaryCodec.call(operations.compatible, operations.upgrade(other), item)))
                    throw GregTechIndustrialApiaryCodec.gap("工业蜂房升级不满足原GUI互斥/唯一性");
                placed.add(item);
            }
        } catch (IllegalArgumentException invalid) { throw GregTechIndustrialApiaryCodec.gap(invalid.getMessage()); }
    }
    /** 只读正常升级派生；不在原型里插目标物品或人工tick。 */
    public void validateTarget(SemanticValue target) throws IOException {
        SemanticValue value = GregTechIndustrialApiaryProfile.resource(target); require(value);
        String invalid = GregTechIndustrialApiaryProfile.INSTANCE.validate(GregTechMetaProfiles.values(target, GregTechIndustrialApiaryProfile.ID), target);
        if (!invalid.isEmpty()) throw GregTechIndustrialApiaryCodec.gap(invalid);
        if (value == null) return;
        Object mods;
        try { mods = operations.modifier.newInstance(); }
        catch (ReflectiveOperationException unavailable) { throw new IOException("工业蜂房目标modifier不可用", unavailable); }
        for (SemanticValue entry : GregTechIndustrialApiaryProfile.entries(value).values()) {
            ItemStack item = restore(entry); GregTechIndustrialApiaryCodec.call(operations.applyModifiers, operations.upgrade(item), mods, item);
        }
        try {
            int maximum = operations.derivedMax.getInt(mods), requested = SemanticFields.integer(GregTechMetaProfiles.values(target, GregTechIndustrialApiaryProfile.ID), "speed", -1);
            if (requested > maximum || SemanticFields.flag(GregTechMetaProfiles.values(target, GregTechIndustrialApiaryProfile.ID), "locked_speed") && requested != maximum)
                throw GregTechIndustrialApiaryCodec.gap("工业蜂房正式升级无法达到目标速度/锁速");
        } catch (IllegalAccessException unavailable) { throw new IOException("工业蜂房目标速度读取失败", unavailable); }
    }
    private static SemanticValue merged(SemanticValue desired, SemanticValue before) {
        GregTechIndustrialApiaryProfile.delta(desired, before);
        Map<Integer, SemanticValue> merged = new java.util.TreeMap<>(GregTechIndustrialApiaryProfile.entries(before));
        for (Map.Entry<Integer, SemanticValue> entry : GregTechIndustrialApiaryProfile.entries(desired).entrySet()) {
            SemanticValue held = merged.get(entry.getKey());
            if (held == null || SemanticFields.integer(held, "count", 0) < SemanticFields.integer(entry.getValue(), "count", 0)) merged.put(entry.getKey(), entry.getValue());
        }
        return SemanticValue.properties(SemanticValue.property("items", SemanticValue.list(new ArrayList<>(merged.values()))));
    }
    public void validateMergedTarget(SemanticValue target, SemanticValue before) throws IOException {
        try {
            SemanticValue value = merged(GregTechIndustrialApiaryProfile.resource(target), before);
            validateTarget(SemanticFields.with(target, "resources", SemanticFields.with(SemanticFields.get(target, "resources"), GregTechIndustrialApiaryProfile.RESOURCE, value)));
        } catch (IllegalArgumentException invalid) { throw GregTechIndustrialApiaryCodec.gap(invalid.getMessage()); }
    }
    public void prepare(Object meta, SemanticValue target, SemanticValue before) throws IOException {
        source.live(definition, meta); validateMergedTarget(target, before);
        if (!before.equals(observe(meta))) throw GregTechIndustrialApiaryCodec.gap("工业蜂房写前四升级槽已变化");
        if (operations.currentAutomated(source, meta) && !Boolean.valueOf(SemanticFields.flag(GregTechMetaProfiles.values(target, GregTechIndustrialApiaryProfile.ID), "auto_queen")).equals(GregTechIndustrialApiaryCodec.call(source.autoQueen, meta)))
            throw GregTechIndustrialApiaryCodec.gap("工业蜂房现有自动化升级锁定自动蜂后偏好；写前保留现场");
        try { GregTechIndustrialApiaryProfile.delta(GregTechIndustrialApiaryProfile.resource(target), before); }
        catch (IllegalArgumentException invalid) { throw GregTechIndustrialApiaryCodec.gap(invalid.getMessage()); }
        for (Map.Entry<Integer, SemanticValue> entry : GregTechIndustrialApiaryProfile.entries(GregTechIndustrialApiaryProfile.resource(target)).entrySet()) {
            ItemStack desired = restore(entry.getValue());
            if (!((IInventory) meta).isItemValidForSlot(entry.getKey(), desired)) throw GregTechIndustrialApiaryCodec.gap("工业蜂房当前升级互斥，保留已有配置物品");
        }
    }
    public void writePaid(Object meta, SemanticValue target) throws IOException {
        SemanticValue value = GregTechIndustrialApiaryProfile.resource(target); if (value == null) return;
        prepare(meta, target, observe(meta));
        // 自动化升级插入后GUI禁用自动蜂后按钮；可变偏好必须在仍可达时先沿原setter提交。
        GregTechIndustrialApiaryCodec.call(operations.update, meta);
        boolean autoQueen = SemanticFields.flag(GregTechMetaProfiles.values(target, GregTechIndustrialApiaryProfile.ID), "auto_queen");
        if (!Boolean.TRUE.equals(GregTechIndustrialApiaryCodec.call(operations.automated, meta))) GregTechIndustrialApiaryCodec.call(operations.autoQueen, meta, autoQueen);
        else if (!Boolean.valueOf(autoQueen).equals(GregTechIndustrialApiaryCodec.call(source.autoQueen, meta))) throw GregTechIndustrialApiaryCodec.gap("工业蜂房现有自动化升级锁定自动蜂后偏好");
        for (Map.Entry<Integer, SemanticValue> entry : GregTechIndustrialApiaryProfile.entries(value).entrySet()) {
            ItemStack desired = restore(entry.getValue()), current = source.shape(meta)[entry.getKey()];
            if (current != null && current.stackSize >= desired.stackSize) continue;
            if (!((IInventory) meta).isItemValidForSlot(entry.getKey(), desired)) throw GregTechIndustrialApiaryCodec.gap("工业蜂房写前原GUI升级资格变化");
            ((IInventory) meta).setInventorySlotContents(entry.getKey(), desired.copy());
            if (!ItemStack.areItemStacksEqual(desired, source.shape(meta)[entry.getKey()])) throw GregTechIndustrialApiaryCodec.gap("工业蜂房升级setter后完整读回不符");
        }
        GregTechIndustrialApiaryCodec.call(operations.update, meta); source.live(definition, meta).markDirty();
    }
    static ItemStack restore(SemanticValue entry) throws IOException {
        ItemStack item = GregTechDigitalChestStore.restoreTemplate(SemanticFields.get(entry, "item")); item.stackSize = SemanticFields.integer(entry, "count", -1); return item;
    }
    void writeTag(SemanticValue value, NBTTagCompound tag) throws IOException {
        if (value == null) return; require(value);
        try { value = merged(value, capture(tag)); } catch (IllegalArgumentException invalid) { throw GregTechIndustrialApiaryCodec.gap(invalid.getMessage()); }
        NBTTagList result = new NBTTagList(), previous = tag.getTagList("Inventory", 10);
        for (int index = 0; index < previous.tagCount(); index++) { NBTTagCompound item = previous.getCompoundTagAt(index); if (!GregTechIndustrialApiaryProfile.upgradeSlot(item.getInteger("IntSlot"))) result.appendTag(item.copy()); }
        for (Map.Entry<Integer, SemanticValue> entry : GregTechIndustrialApiaryProfile.entries(value).entrySet()) {
            NBTTagCompound item = restore(entry.getValue()).writeToNBT(new NBTTagCompound()); item.setInteger("IntSlot", entry.getKey()); result.appendTag(item);
        }
        tag.setTag("Inventory", result);
    }
    @Override public Plan plan(Actual actual, Mode mode, boolean force, ForgeBlockContent content) throws IOException { return GregTechIndustrialApiaryConstruction.plan(actual, mode, force, content, this); }
    @Override public Outcome execute(WorldServer world, int[] position, Action action, ForgeBlockContent content, UUID actor, BooleanSupplier live) throws IOException { return GregTechIndustrialApiaryConstruction.execute(world, position, action, content, actor, live, this); }
    @Override public SemanticValue configurationState(Object meta, SemanticValue target) throws IOException { return SemanticFields.with(target, "resources", SemanticFields.with(SemanticFields.get(target, "resources"), GregTechIndustrialApiaryProfile.RESOURCE, observe(meta))); }
    @Override public void preflightRewrite(Object meta, SemanticValue target) throws IOException { source.shape(meta); require(GregTechIndustrialApiaryProfile.resource(target)); }
    @Override public void preflightNew(SemanticValue target) throws IOException { validateTarget(target); }
    private static final class Token {
        final GregTechIndustrialApiaryBinding owner; final SemanticValue upgrades; final NBTTagCompound[] ordinary;
        Token(GregTechIndustrialApiaryBinding owner, SemanticValue upgrades, NBTTagCompound[] ordinary) { this.owner = owner; this.upgrades = upgrades; this.ordinary = ordinary; }
    }
    @Override public Object prepareRestore(Object meta, SemanticValue target, boolean newMachine) throws IOException {
        ItemStack[] slots = source.shape(meta); SemanticValue held = observe(meta);
        if (newMachine) validateTarget(target); else validateMergedTarget(target, held);
        NBTTagCompound[] ordinary = null;
        if (!newMachine && SemanticFields.get(target, "inventory") == null) {
            ordinary = new NBTTagCompound[slots.length];
            for (int slot = 0; slot < slots.length; slot++) if (!GregTechIndustrialApiaryProfile.upgradeSlot(slot) && slots[slot] != null) ordinary[slot] = slots[slot].writeToNBT(new NBTTagCompound());
        }
        SemanticValue desired = GregTechIndustrialApiaryProfile.resource(target);
        try { return new Token(binding, desired == null ? held : newMachine ? desired : merged(desired, held), ordinary); }
        catch (IllegalArgumentException invalid) { throw GregTechIndustrialApiaryCodec.gap(invalid.getMessage()); }
    }
    @Override public void finishRestore(TileEntity tile, SemanticValue target, ForgeGregTechMachines.Definition definition, Object raw) throws IOException {
        if (this.definition != definition || !(raw instanceof Token) || ((Token) raw).owner != binding) throw GregTechIndustrialApiaryCodec.gap("工业蜂房恢复token不属当前固定owner");
        Token token = (Token) raw; Object meta = meta(tile); source.live(definition, meta);
        if (!token.upgrades.equals(observe(meta))) throw GregTechIndustrialApiaryCodec.gap("工业蜂房四升级槽恢复未完整读回");
        if (token.ordinary != null) for (int slot = 0; slot < token.ordinary.length; slot++) if (!GregTechIndustrialApiaryProfile.upgradeSlot(slot)) {
            ItemStack current = source.shape(meta)[slot]; NBTTagCompound actual = current == null ? null : current.writeToNBT(new NBTTagCompound());
            if (!java.util.Objects.equals(token.ordinary[slot], actual)) throw GregTechIndustrialApiaryCodec.gap("工业蜂房未声明普通初装时真实槽被改变");
        }
    }
    @Override public void beforeConfiguration(TileEntity tile, SemanticValue target, ForgeGregTechMachines.Definition definition) throws IOException {
        if (this.definition != definition) throw GregTechIndustrialApiaryCodec.gap("工业蜂房配置刷新跨Definition"); Object meta = meta(tile); source.live(definition, meta);
        GregTechIndustrialApiaryCodec.call(operations.update, meta);
    }
    @Override public void applyInstalledBeforeConfiguration(TileEntity tile, SemanticValue target, ForgeGregTechMachines.Definition definition) throws IOException {
        if (this.definition != definition) throw GregTechIndustrialApiaryCodec.gap("工业蜂房付料安装跨Definition"); Object meta = meta(tile);
        if (!GregTechIndustrialApiaryProfile.entries(observe(meta)).isEmpty()) throw GregTechIndustrialApiaryCodec.gap("工业蜂房新机已出现未归属升级实物");
        writePaid(meta, target);
    }
    @Override public void applyInstalled(TileEntity tile, SemanticValue target, ForgeGregTechMachines.Definition definition) throws IOException {
        SemanticValue value = GregTechIndustrialApiaryProfile.resource(target);
        if (value != null && !value.equals(observe(meta(tile)))) throw GregTechIndustrialApiaryCodec.gap("工业蜂房新机付料升级未完整读回");
    }
    public Object meta(TileEntity tile) throws IOException {
        try { return tile.getClass().getMethod("getMetaTileEntity").invoke(tile); }
        catch (ReflectiveOperationException unavailable) { throw new IOException("工业蜂房载体读取失败", ForgeGregTechMachines.cause(unavailable)); }
    }
}
