package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCraftingInputProfile;
import club.heiqi.qz_architect.gtnh.forge.construction.GregTechPaidConfigurationConstruction;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 36真实样板唯一owner；加载后沿normal setter构造合法PatternSlot，任务原根不解释、不收费。 */
public final class GregTechCraftingInputResources implements GregTechResourceOperations.PaidConfiguration {
    private final GregTechCraftingInputBinding binding; private final ForgeGregTechMachines.Definition definition;
    private final GregTechCraftingInputCodec.SourceFacts source; private final GregTechCraftingInputCodec.OperationFacts operations;
    GregTechCraftingInputResources(GregTechCraftingInputBinding binding, ForgeGregTechMachines.Definition definition, GregTechCraftingInputCodec.SourceFacts source, GregTechCraftingInputCodec.OperationFacts operations) {
        this.binding = binding; this.definition = definition; this.source = source; this.operations = operations;
    }
    public static GregTechCraftingInputResources from(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechMetaBindings.Binding binding = definition.profiles.binding(GregTechCraftingInputProfile.MASTER_ID);
        return binding instanceof GregTechCraftingInputBinding ? ((GregTechCraftingInputBinding) binding).resources(definition) : null;
    }
    static SemanticValue capture(NBTTagCompound tag) throws IOException {
        if (tag.hasKey("Inventory") && !tag.hasKey("Inventory", 9)) throw GregTechCraftingInputCodec.gap("ME合成输入Inventory须为LIST");
        List<SemanticValue> entries = new ArrayList<>(); NBTTagList inventory = tag.getTagList("Inventory", 10);
        for (int index = 0; index < inventory.tagCount(); index++) {
            NBTTagCompound entry = inventory.getCompoundTagAt(index); if (!entry.hasKey("IntSlot", 3)) throw GregTechCraftingInputCodec.gap("ME合成输入IntSlot须为INT");
            int slot = entry.getInteger("IntSlot"); if (!GregTechCraftingInputProfile.patternSlot(slot)) continue;
            NBTTagCompound item = (NBTTagCompound) entry.copy(); item.removeTag("IntSlot"); ItemStack stack = ItemStack.loadItemStackFromNBT(item);
            if (stack == null || stack.stackSize != 1 || !item.equals(stack.writeToNBT(new NBTTagCompound()))) throw GregTechCraftingInputCodec.gap("ME样板完整实物无法往返"); entries.add(entry(slot, stack));
        }
        entries.sort((a,b) -> Integer.compare(SemanticFields.integer(a, "slot", -1), SemanticFields.integer(b, "slot", -1)));
        SemanticValue result = items(entries); try { GregTechCraftingInputProfile.entries(result); } catch (IllegalArgumentException invalid) { throw GregTechCraftingInputCodec.gap(invalid.getMessage()); } return result;
    }
    private static SemanticValue items(List<SemanticValue> entries) { return SemanticValue.properties(SemanticValue.property("items", SemanticValue.list(entries))); }
    private static SemanticValue entry(int slot, ItemStack stack) throws IOException { return SemanticValue.properties(SemanticValue.property("slot", SemanticValue.intValue(slot)), SemanticValue.property("item", GregTechDigitalChestStore.template(stack)), SemanticValue.property("count", SemanticValue.intValue(stack.stackSize))); }
    public SemanticValue observe(Object meta) throws IOException {
        source.definition(definition); ItemStack[] slots = source.shape(meta); List<SemanticValue> entries = new ArrayList<>();
        for (int slot = 0; slot < 36; slot++) if (slots[slot] != null) entries.add(entry(slot, slots[slot])); return items(entries);
    }
    static ItemStack restore(SemanticValue entry) throws IOException { ItemStack stack = GregTechDigitalChestStore.restoreTemplate(SemanticFields.get(entry, "item")); stack.stackSize = SemanticFields.integer(entry, "count", -1); return stack; }
    public void require(SemanticValue value) throws IOException {
        source.definition(definition); if (operations == null) throw GregTechCraftingInputCodec.gap("ME样板normal操作固定ABI不可用");
        try { for (SemanticValue entry : GregTechCraftingInputProfile.entries(value).values()) if (!operations.patternType.isInstance(restore(entry).getItem())) throw GregTechCraftingInputCodec.gap("ME样板须实现原GUI的ICraftingPatternItem"); }
        catch (IllegalArgumentException invalid) { throw GregTechCraftingInputCodec.gap(invalid.getMessage()); }
    }
    public void targetWorld(SemanticValue target, World world) throws IOException {
        SemanticValue value = GregTechCraftingInputProfile.resource(target); require(value);
        for (SemanticValue entry : GregTechCraftingInputProfile.entries(value).values()) { ItemStack stack = restore(entry); GregTechAbi.call(operations.pattern, stack.getItem(), stack.copy(), world); }
    }
    public void validateMergedTarget(SemanticValue target, SemanticValue held) throws IOException {
        require(GregTechCraftingInputProfile.resource(target)); try { GregTechCraftingInputProfile.delta(GregTechCraftingInputProfile.resource(target), held); }
        catch (IllegalArgumentException invalid) { throw GregTechCraftingInputCodec.gap(invalid.getMessage()); }
    }
    public void prepare(Object meta, SemanticValue target, SemanticValue held) throws IOException {
        TileEntity tile = source.live(definition, meta); validateMergedTarget(target, held); if (!held.equals(observe(meta))) throw GregTechCraftingInputCodec.gap("ME样板写前36真实槽变化"); targetWorld(target, tile.getWorldObj());
    }
    public void writePaid(Object meta, SemanticValue target) throws IOException { writePaid(meta, target, null); }
    @Override public void writePaid(Object meta, SemanticValue target, WriteBoundary boundary) throws IOException {
        SemanticValue value = GregTechCraftingInputProfile.resource(target); if (value == null) return; prepare(meta, target, observe(meta));
        for (Map.Entry<Integer, SemanticValue> entry : GregTechCraftingInputProfile.entries(value).entrySet()) {
            ItemStack desired = restore(entry.getValue()), current = source.shape(meta)[entry.getKey()];
            if (ItemStack.areItemStacksEqual(current, desired)) continue;
            if (current != null) throw GregTechCraftingInputCodec.gap("ME样板目标槽有其它真实物品；保留现场与关联任务");
            // 只在真实空槽添加，不替换旧样板，避免onPatternChange退款已有任务料。
            if (boundary != null) boundary.begin();
            ((IInventory) meta).setInventorySlotContents(entry.getKey(), desired.copy());
            if (!ItemStack.areItemStacksEqual(desired, source.shape(meta)[entry.getKey()])) throw GregTechCraftingInputCodec.gap("ME样板完整物品normal写后读回不符");
        }
        source.live(definition, meta).markDirty();
    }
    /** 265没有新版库存版本位：32/33无internal时会被误迁移；只剥physical投影，opaque原根原样保留。 */
    static void stripPatterns(NBTTagCompound tag) {
        NBTTagList previous = tag.getTagList("Inventory", 10), result = new NBTTagList();
        for (int at = 0; at < previous.tagCount(); at++) { NBTTagCompound item = previous.getCompoundTagAt(at); if (!GregTechCraftingInputProfile.patternSlot(item.getInteger("IntSlot"))) result.appendTag(item.copy()); }
        tag.setTag("Inventory", result);
    }
    void writeTag(SemanticValue value, NBTTagCompound tag) throws IOException { require(value); if (value != null) stripPatterns(tag); }
    private static final GregTechPaidConfigurationConstruction CONSTRUCTION = new GregTechPaidConfigurationConstruction(
        GregTechCraftingInputProfile.RESOURCE, GregTechCraftingInputProfile.MASTER_ID, "ME合成输入", "样板",
        "ME合成输入配置与36样板槽已满足", "补齐付料样板后应用正常合成输入仓配置");
    @Override public GregTechPaidConfigurationConstruction paidConfiguration() { return CONSTRUCTION; }
    @Override public boolean acceptsMachine(SemanticValue state) { return java.util.Arrays.asList(2714, 2715).contains(GregTechCraftingInputProfile.nativeId(SemanticFields.text(state, "machine"))); }
    @Override public boolean available(ForgeGregTechMachines.Definition definition) throws IOException { return from(definition) != null; }
    @Override public List<Material> additions(SemanticValue targetResource, SemanticValue beforeResource) { return GregTechCraftingInputProfile.materials(GregTechCraftingInputProfile.delta(targetResource, beforeResource)); }
    @Override public boolean covers(SemanticValue targetResource, SemanticValue heldResource) { return GregTechCraftingInputProfile.delta(targetResource, heldResource).isEmpty(); }
    @Override public void preflightRewrite(Object meta, SemanticValue target) throws IOException { source.shape(meta); validateMergedTarget(target, observe(meta)); }
    @Override public void preflightNew(SemanticValue target) throws IOException { require(GregTechCraftingInputProfile.resource(target)); }
    private static final class Token {
        final GregTechCraftingInputBinding owner; final SemanticValue held; final NBTTagCompound[] ordinary;
        Token(GregTechCraftingInputBinding owner, SemanticValue held, NBTTagCompound[] ordinary) { this.owner = owner; this.held = held; this.ordinary = ordinary; }
    }
    private Object retain(Object meta, SemanticValue target, boolean newMachine) throws IOException {
        ItemStack[] slots = source.shape(meta); NBTTagCompound[] ordinary = null;
        if (!newMachine && SemanticFields.get(target, "inventory") == null) {
            ordinary = new NBTTagCompound[46]; for (int slot = 37; slot <= 45; slot++) if (slots[slot] != null) ordinary[slot] = slots[slot].writeToNBT(new NBTTagCompound());
        }
        return new Token(binding, observe(meta), ordinary);
    }
    @Override public Object prepareRestore(Object meta, SemanticValue target, boolean newMachine) throws IOException { if (newMachine) preflightNew(target); else validateMergedTarget(target, observe(meta)); return retain(meta, target, newMachine); }
    private void retained(TileEntity tile, ForgeGregTechMachines.Definition definition, Object raw) throws IOException {
        if (this.definition != definition || !(raw instanceof Token) || ((Token) raw).owner != binding) throw GregTechCraftingInputCodec.gap("ME样板恢复token不属当前固定owner");
        Token token = (Token) raw; Object meta = meta(tile); source.live(definition, meta); ItemStack[] slots = source.shape(meta);
        Map<Integer, SemanticValue> held = GregTechCraftingInputProfile.entries(token.held);
        // 先核所有原槽，任何不一致都不覆盖；只把本次持有而原生load遗漏的实物交回正常槽。
        for (int slot = 0; slot < 36; slot++) {
            ItemStack previous = held.containsKey(slot) ? restore(held.get(slot)) : null, current = slots[slot];
            if (current != null && !ItemStack.areItemStacksEqual(previous, current)) throw GregTechCraftingInputCodec.gap("ME样板native load后与原真实槽不一致，保留现场");
        }
        if (token.ordinary != null) for (int slot = 37; slot <= 45; slot++) {
            NBTTagCompound current = slots[slot] == null ? null : slots[slot].writeToNBT(new NBTTagCompound());
            if (current != null && !java.util.Objects.equals(token.ordinary[slot], current)) throw GregTechCraftingInputCodec.gap("ME未声明手动初装时native load改变原槽");
        }
        for (Map.Entry<Integer, SemanticValue> entry : held.entrySet()) if (source.shape(meta)[entry.getKey()] == null) ((IInventory) meta).setInventorySlotContents(entry.getKey(), restore(entry.getValue()));
        if (token.ordinary != null) for (int slot = 37; slot <= 45; slot++) if (token.ordinary[slot] != null && source.shape(meta)[slot] == null) ((IInventory) meta).setInventorySlotContents(slot, ItemStack.loadItemStackFromNBT(token.ordinary[slot]));
        if (!token.held.equals(observe(meta))) throw GregTechCraftingInputCodec.gap("ME样板现场实物转手后完整回证不符");
        if (token.ordinary != null) for (int slot = 37; slot <= 45; slot++) if (!java.util.Objects.equals(token.ordinary[slot], source.shape(meta)[slot] == null ? null : source.shape(meta)[slot].writeToNBT(new NBTTagCompound()))) throw GregTechCraftingInputCodec.gap("ME手动原槽保留回证不符");
    }
    @Override public void finishRestore(TileEntity tile, SemanticValue target, ForgeGregTechMachines.Definition definition, Object token) throws IOException { retained(tile, definition, token); writePaid(meta(tile), target); }
    @Override public void applyInstalledBeforeConfiguration(TileEntity tile, SemanticValue target, ForgeGregTechMachines.Definition definition) throws IOException {
        if (this.definition != definition || !GregTechCraftingInputProfile.entries(observe(meta(tile))).isEmpty()) throw GregTechCraftingInputCodec.gap("ME新机样板安装需要当前固定空仓"); writePaid(meta(tile), target);
    }
    @Override public void applyInstalled(TileEntity tile, SemanticValue target, ForgeGregTechMachines.Definition definition) throws IOException {
        if (this.definition != definition || !GregTechCraftingInputProfile.delta(GregTechCraftingInputProfile.resource(target), observe(meta(tile))).isEmpty()) throw GregTechCraftingInputCodec.gap("ME付料样板未完整安装");
    }
    public Object meta(TileEntity tile) throws IOException { return GregTechAbi.call(source.carrier.meta, tile); }
}
