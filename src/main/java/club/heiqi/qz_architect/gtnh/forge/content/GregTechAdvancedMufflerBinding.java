package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAdvancedMufflerProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;

/** 每个固定 Entry 持有自己的事实；槽 0 的真实滤芯只经 Host commoninventory 计费和恢复。 */
public final class GregTechAdvancedMufflerBinding implements GregTechMetaBindings.Binding {
    public static final String TYPE = "gtPlusPlus.xmod.gregtech.api.metatileentity.implementations.MTEHatchMufflerAdvanced";
    private final Object prototype;
    private final GregTechAdvancedMufflerCodec.SourceFacts source;
    private final GregTechAdvancedMufflerCodec.Facts facts;
    private final IOException sourceProblem, problem;
    public GregTechAdvancedMufflerBinding() { prototype = null; source = null; facts = null; sourceProblem = problem = GregTechAdvancedMufflerCodec.gap("高级消声器尚未绑定固定原型"); }
    private GregTechAdvancedMufflerBinding(Object prototype) {
        this.prototype = prototype; GregTechAdvancedMufflerCodec.SourceFacts origin = null; IOException failure = null;
        try { origin = new GregTechAdvancedMufflerCodec.SourceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError unavailable) { failure = GregTechAbi.expectedGap("高级消声器来源事实不可用", unavailable); }
        source = origin; sourceProblem = failure; GregTechAdvancedMufflerCodec.Facts fixed = null;
        if (origin != null) try { fixed = new GregTechAdvancedMufflerCodec.Facts(origin); }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError unavailable) { failure = GregTechAbi.expectedGap("高级消声器固定操作事实不可用", unavailable); }
        facts = fixed; problem = failure;
    }
    public static boolean supported(Object prototype) { return prototype != null && TYPE.equals(prototype.getClass().getName()); }
    @Override public boolean probe(Object prototype) { return supported(prototype); }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) {
        if (!supported(prototype)) return null;
        return new GregTechAdvancedMufflerBinding(prototype);
    }
    private boolean bound(ForgeGregTechMachines.Definition definition) {
        return definition != null && definition.prototype() == prototype && definition.profiles.binding(GregTechAdvancedMufflerProfile.ID) == this;
    }
    private GregTechAdvancedMufflerCodec.SourceFacts source(ForgeGregTechMachines.Definition definition) throws IOException {
        if (!bound(definition)) throw GregTechAdvancedMufflerCodec.gap("高级消声器来源不属本次固定 Binding");
        if (source == null) throw sourceProblem;
        source.definition(definition); return source;
    }
    public static boolean matchesAppearance(ForgeGregTechMachines.Definition definition) {
        return definition != null && !definition.pipe && definition.profiles.binding(GregTechAdvancedMufflerProfile.ID) instanceof GregTechAdvancedMufflerBinding;
    }
    public static int requireAppearance(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechMetaBindings.Binding binding = definition == null ? null : definition.profiles.binding(GregTechAdvancedMufflerProfile.ID);
        if (!(binding instanceof GregTechAdvancedMufflerBinding)) throw GregTechAdvancedMufflerCodec.gap("高级消声器缺少所属固定 Binding");
        return ((GregTechAdvancedMufflerBinding) binding).source(definition).tierValue;
    }
    private GregTechAdvancedMufflerCodec.Facts facts(ForgeGregTechMachines.Definition definition) throws IOException {
        source(definition);
        if (facts == null) throw problem;
        facts.definition(definition); return facts;
    }
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) { return bound(definition); }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        String invalid = GregTechAdvancedMufflerProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechAdvancedMufflerProfile.ID));
        if (!invalid.isEmpty()) return invalid;
        invalid = GregTechHatchBindings.requiredAppearance(definition, state);
        if (!invalid.isEmpty()) return invalid;
        try { facts(definition).target(state); return ""; }
        catch (IOException failure) { return failure.getMessage(); }
    }
    private int sourceSlots(ForgeGregTechMachines.Definition definition) throws IOException {
        source(definition); return 1;
    }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        // 来源 shape 独立于 setter 等操作 Facts；旧 ABI 缺口仍保留完整滤芯材料与 raw。
        return sourceSlots(definition);
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound source, NBTTagCompound physical, int slots) throws IOException {
        if (slots != sourceSlots(definition)) throw GregTechAdvancedMufflerCodec.gap("高级消声器来源须采用原生单槽布局");
        return GregTechAdvancedMufflerProfile.values();
    }
    @Override public SemanticValue captureResources(ForgeGregTechMachines.Definition definition, NBTTagCompound source) throws IOException {
        GregTechAdvancedMufflerCodec.sourceResources(source); return SemanticValue.properties();
    }
    @Override public void preflightLocalInventory(ForgeGregTechMachines.Definition definition, SemanticValue state, World world) throws IOException {
        facts(definition).target(state);
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        String invalid = GregTechAdvancedMufflerProfile.INSTANCE.validate(value);
        if (!invalid.isEmpty()) throw GregTechAdvancedMufflerCodec.gap(invalid);
        GregTechAdvancedMufflerCodec.Facts fixed = facts(definition); Object target = meta == null ? prototype : meta;
        fixed.shape(target, meta == null); fixed.resources(target);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException { preflight(definition, value, meta); }
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException { preflight(definition, value, null); }
    @Override public ForgeInventoryConstruction.Access localInventory(final ForgeGregTechMachines.Definition definition, SemanticValue state,
        final TileEntity tile, final Object meta) throws IOException {
        final GregTechAdvancedMufflerCodec.Facts fixed = facts(definition); fixed.shape(meta, false); fixed.resources(meta);
        if (GregTechAbi.call(fixed.base, meta) != tile) throw GregTechAdvancedMufflerCodec.gap("高级消声器本地库存载体不是目标 TE");
        return new ForgeInventoryConstruction.Access() {
            private IInventory inventory() {
                try { fixed.definition(definition); fixed.shape(meta, false); fixed.resources(meta); return (IInventory) meta; }
                catch (IOException failure) { throw new IllegalStateException("高级消声器本地库存固定事实变化", failure); }
            }
            private void slot(int slot) { if (slot != 0) throw new IndexOutOfBoundsException("高级消声器只有滤芯槽 0"); }
            public int size() { inventory(); return 1; }
            public ItemStack get(int slot) { slot(slot); ItemStack stack = inventory().getStackInSlot(slot); return stack == null ? null : stack.copy(); }
            public boolean accepts(int slot, ItemStack stack) { slot(slot); inventory(); return fixed.accepts(meta, stack); }
            public int limit(int slot, ItemStack stack) {
                slot(slot); inventory();
                try { return fixed.limit(meta, stack); }
                catch (IOException failure) { throw new IllegalStateException("高级消声器原生槽上限读取失败", failure); }
            }
            public void set(int slot, ItemStack stack) {
                slot(slot); IInventory inventory = inventory();
                if (stack != null && (!fixed.accepts(meta, stack) || stack.stackSize < 1 || stack.stackSize > limit(slot, stack)))
                    throw new IllegalArgumentException("高级消声器槽拒绝目标滤芯或数量");
                ItemStack expected = stack == null ? null : stack.copy();
                // 原 setter 与 GUI handler 均调 MetaTileEntity.onContentsChanged，完整 tag 作为实物交给 Host 收费。
                inventory.setInventorySlotContents(slot, expected == null ? null : expected.copy());
                if (!ItemStack.areItemStacksEqual(expected, inventory().getStackInSlot(slot))) throw new IllegalStateException("高级消声器原 setter 未完整保留滤芯 tag、损耗或数量");
            }
            public void dirty() { inventory().markDirty(); }
        };
    }
}
