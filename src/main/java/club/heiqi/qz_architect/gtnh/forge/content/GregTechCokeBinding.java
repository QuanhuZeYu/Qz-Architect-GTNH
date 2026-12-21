package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.util.Collections;
import java.util.Set;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.ISidedInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCokeProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMultiblockProfile;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;

/** 标准焦炉两真槽与仓零本地槽；来源、正常操作及可选资源各按原职责进入共同宿主。 */
public final class GregTechCokeBinding implements GregTechMetaBindings.Binding {
    final Object prototype; final GregTechCokeCodec.SourceFacts source; final GregTechCokeCodec.OperationFacts normal;
    private final String sourceProblem, operationProblem;
    public GregTechCokeBinding() { prototype = null; source = null; normal = null; sourceProblem = operationProblem = "焦炉尚未绑定固定原型"; }
    private GregTechCokeBinding(Object prototype) {
        this.prototype = prototype; GregTechCokeCodec.SourceFacts captured = null; String problem = "";
        try { captured = new GregTechCokeCodec.SourceFacts(prototype); } catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError failure) { problem = "焦炉来源事实不可用：" + GregTechAbi.expectedFailure(failure); }
        source = captured; sourceProblem = problem; GregTechCokeCodec.OperationFacts operations = null;
        if (captured != null) try { operations = new GregTechCokeCodec.OperationFacts(captured); } catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError failure) { problem = "焦炉正常操作事实不可用：" + GregTechAbi.expectedFailure(failure); }
        normal = operations; operationProblem = problem;
    }
    public static boolean hatch(Object prototype) { return prototype != null && GregTechCokeCodec.HATCH.equals(prototype.getClass().getName()); }
    public static boolean supported(Object prototype) { return hatch(prototype) || prototype != null && GregTechCokeCodec.COKE.equals(prototype.getClass().getName()); }
    @Override public boolean probe(Object prototype) { return supported(prototype); }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return supported(prototype) ? new GregTechCokeBinding(prototype) : null; }
    static GregTechCokeBinding from(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechMetaBindings.Binding binding = definition.profiles.binding(GregTechCokeProfile.ID);
        if (!(binding instanceof GregTechCokeBinding) || ((GregTechCokeBinding) binding).prototype != definition.prototype()) throw GregTechCokeCodec.gap("焦炉缺少固定所属binding"); return (GregTechCokeBinding) binding;
    }
    GregTechCokeCodec.SourceFacts source(ForgeGregTechMachines.Definition definition) throws IOException {
        if (source == null) throw GregTechCokeCodec.gap(sourceProblem); source.definition(definition); if (from(definition) != this) throw GregTechCokeCodec.gap("焦炉binding代际不符"); return source;
    }
    GregTechCokeCodec.OperationFacts require(ForgeGregTechMachines.Definition definition) throws IOException {
        source(definition); if (normal == null) throw GregTechCokeCodec.gap(operationProblem); normal.definition(definition); normal.shape(prototype, true); return normal;
    }
    public static void requireHatchShape(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        if (definition == null || !hatch(definition.prototype())) throw GregTechCokeCodec.gap("焦炉Hatch观察仅受理237"); GregTechCokeBinding own = from(definition); own.source(definition).shape(meta == null ? definition.prototype() : meta);
    }
    public static void requireAppearance(ForgeGregTechMachines.Definition definition) throws IOException { GregTechCokeBinding own = from(definition); own.source(definition).shape(definition.prototype()); }
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) { return definition != null && definition.prototype() == prototype && definition.profiles.binding(GregTechCokeProfile.ID) == this; }
    @Override public boolean permitsLocalDefaultModes(ForgeGregTechMachines.Definition definition, String owner) { return supportsLocalConfiguration(definition) && GregTechCokeCodec.COMMON.equals(owner); }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try {
            require(definition); String invalid = GregTechCokeProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechCokeProfile.ID), state); if (!invalid.isEmpty()) return invalid;
            if (source.controller && (!definition.profiles.has(GregTechMultiblockProfile.ID) || !definition.profiles.has("gregtech:alignment"))) return "焦炉控制器缺少所属Multi/Alignment正常角色"; return "";
        } catch (IOException unavailable) { return unavailable.getMessage(); }
    }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException { GregTechCokeCodec.SourceFacts fixed = source(definition); if (meta != null) fixed.shape(meta); return fixed.slots; }
    @Override public Set<Integer> hiddenInventorySlots(ForgeGregTechMachines.Definition definition) { return Collections.emptySet(); }
    @Override public boolean localFluidSource(ForgeGregTechMachines.Definition definition, String root) { return !"fluid".equals(root) && !"mFluid".equals(root); }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) throws IOException {
        GregTechCokeCodec.SourceFacts fixed = source(definition); fixed.source(raw, physical, slots); return fixed.controller ? SemanticValue.properties() : GregTechCokeProfile.values(fixed.mode(raw));
    }
    @Override public SemanticValue captureResources(ForgeGregTechMachines.Definition definition, NBTTagCompound raw) throws IOException { return SemanticValue.properties(SemanticValue.property(GregTechCokeProfile.RESOURCE, source(definition).capture(definition, raw))); }
    @Override public SemanticValue captureLiveResources(ForgeGregTechMachines.Definition definition, Object meta) throws IOException { return SemanticValue.properties(SemanticValue.property(GregTechCokeProfile.RESOURCE, source(definition).observe(definition, meta))); }
    @Override public void preflightResources(ForgeGregTechMachines.Definition definition, SemanticValue resources) throws IOException { source(definition); String invalid = GregTechCokeProfile.INSTANCE.resourceProblem(resources); if (!invalid.isEmpty()) throw GregTechCokeCodec.gap(invalid); }
    @Override public void writeResources(ForgeGregTechMachines.Definition definition, SemanticValue resources, NBTTagCompound tag) throws IOException {
        preflightResources(definition, resources); SemanticValue wanted = SemanticFields.get(resources, GregTechCokeProfile.RESOURCE); if (wanted == null) return;
        SemanticValue held = source.capture(definition, tag), merged;
        try { merged = GregTechCokeCodec.merged(wanted, held); } catch (IllegalArgumentException conflict) { throw GregTechCokeCodec.gap(conflict.getMessage()); }
        if (merged.propertyValues().isEmpty()) tag.removeTag(source.root); else tag.setTag(source.root, definition.fluidFacts().stack(merged, GregTechCokeProfile.amount(merged)).writeToNBT(new NBTTagCompound()));
    }
    @Override public GregTechResourceOperations resourceOperations(ForgeGregTechMachines.Definition definition) throws IOException { source(definition); return new GregTechCokeResources(this, definition); }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        String invalid = GregTechCokeProfile.INSTANCE.validate(values); if (!invalid.isEmpty()) throw GregTechCokeCodec.gap(invalid);
        if (source(definition).controller ? !values.propertyValues().isEmpty() : GregTechCokeProfile.mode(values) < 0) {
            throw GregTechCokeCodec.gap("焦炉marker与成品角色不符");
        }
        GregTechCokeCodec.OperationFacts fixed = require(definition);
        if (meta != null) {
            fixed.shape(meta, meta == prototype);
            if (!source.controller && source.needsSwitch(meta, GregTechCokeProfile.mode(values))) {
                fixed.switchSide(meta);
            }
        }
    }
    @Override public void preflightActor(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta, EntityPlayer actor) throws IOException {
        preflight(definition, values, meta);
        if (source.controller) return;
        int before = meta == null ? 0 : source.mode(source.saved(meta));
        if (before == GregTechCokeProfile.mode(values)) return;
        if (actor == null || actor.isDead || meta != null && actor.worldObj != ((TileEntity) GregTechAbi.call(normal.base, meta)).getWorldObj()) throw GregTechCokeCodec.gap("焦炉仓模式变更需要本次服务端真实玩家");
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException { apply(definition, values, meta, null); }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta, EntityPlayer actor) throws IOException { preflight(definition, values, meta); if (!source.controller) normal.applyMode(meta, GregTechCokeProfile.mode(values), actor); }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) { /* fresh资源不删；existing模式留给正常工具回调，新机由write编码合法模式。 */ }
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException { preflight(definition, values, null); if (!source.controller) tag.setByte("inputMode", (byte) GregTechCokeProfile.mode(values)); }
    @Override public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException { preflight(definition, values, null); }
    @Override public ForgeInventoryConstruction.Access localInventory(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta) throws IOException {
        final GregTechCokeCodec.OperationFacts fixed = require(definition); fixed.shape(meta, false); if (GregTechAbi.call(fixed.base, meta) != tile) throw GregTechCokeCodec.gap("焦炉库存载体变化");
        return new ForgeInventoryConstruction.Access() {
            private ItemStack[] slots() { try { fixed.definition(definition); fixed.shape(meta, false); if (GregTechAbi.call(fixed.base, meta) != tile) throw GregTechCokeCodec.gap("焦炉库存载体变化"); return source.shape(meta); } catch (IOException unavailable) { throw new IllegalStateException("焦炉本地库存不可用", unavailable); } }
            private void index(int slot) { if (slot < 0 || slot >= source.slots) throw new IndexOutOfBoundsException("焦炉本地槽号越界，不能触及代理库存"); }
            public int size() { return slots().length; }
            public ItemStack get(int slot) { index(slot); ItemStack held = slots()[slot]; return held == null ? null : held.copy(); }
            public boolean accepts(int slot, ItemStack item) { index(slot); slots(); return item == null || item.stackSize > 0 && ((ISidedInventory) meta).canInsertItem(slot, item.copy(), ForgeDirection.UNKNOWN.ordinal()); }
            public int limit(int slot, ItemStack item) { index(slot); slots(); int limit = ((IInventory) meta).getInventoryStackLimit(); return Math.min(limit, item == null ? 64 : item.getMaxStackSize()); }
            public void set(int slot, ItemStack item) {
                index(slot); slots(); if (!accepts(slot, item) || item != null && item.stackSize > limit(slot, item)) throw new IllegalArgumentException("焦炉normal canInsertItem或限堆拒绝正差");
                ItemStack expected = item == null ? null : item.copy(); ((IInventory) meta).setInventorySlotContents(slot, expected == null ? null : expected.copy()); if (!ItemStack.areItemStacksEqual(expected, slots()[slot])) throw new IllegalStateException("焦炉normal setter完整物品未回证"); tile.markDirty();
            }
        };
    }
}
