package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.util.Collections;
import java.util.Set;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAlignmentProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHatchProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMaintenanceProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;

/** marker独占本族来源和物理槽；姿态沿既有alignment ID，不复制维修工具或耗材事务。 */
public final class GregTechMaintenanceBinding implements GregTechMetaBindings.Binding {
    private final Object prototype; private final GregTechMaintenanceCodec.SourceFacts source; private final GregTechMaintenanceCodec.OperationFacts operations;
    private final String sourceProblem, operationProblem;
    public GregTechMaintenanceBinding() { prototype = null; source = null; operations = null; sourceProblem = operationProblem = "维护尚未绑定固定成品"; }
    private GregTechMaintenanceBinding(Object prototype) {
        this.prototype = prototype; GregTechMaintenanceCodec.SourceFacts captured = null; String captureProblem = "";
        try { captured = new GregTechMaintenanceCodec.SourceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError failure) { captureProblem = "维护来源事实不可用：" + String.valueOf(GregTechAbi.expectedFailure(failure)); }
        source = captured; sourceProblem = captureProblem; GregTechMaintenanceCodec.OperationFacts normal = null; String normalProblem = captureProblem;
        if (captured != null) try { normal = new GregTechMaintenanceCodec.OperationFacts(captured); normalProblem = ""; }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError failure) { normalProblem = "维护正常操作事实不可用：" + String.valueOf(GregTechAbi.expectedFailure(failure)); }
        operations = normal; operationProblem = normalProblem;
    }
    public static boolean supported(Object prototype) {
        if (prototype == null) return false; String name = prototype.getClass().getName();
        return GregTechMaintenanceCodec.MAINTENANCE.equals(name) || GregTechMaintenanceCodec.MAGIC.equals(name) || GregTechMaintenanceCodec.CREATIVE.equals(name);
    }
    @Override public boolean probe(Object prototype) { return supported(prototype); }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return supported(prototype) ? new GregTechMaintenanceBinding(prototype) : null; }
    /** 由中央alignment工厂按精确来源委托；不扩大旧Enhanced控制器的能力域。 */
    public static GregTechMetaBindings.Binding alignment(Object prototype) { return supported(prototype) ? new Alignment(prototype) : null; }
    private GregTechMaintenanceCodec.SourceFacts source(ForgeGregTechMachines.Definition definition) throws IOException {
        if (source == null) throw GregTechMaintenanceCodec.gap(sourceProblem); source.definition(definition);
        if (definition.profiles.binding(GregTechMaintenanceProfile.ID) != this) throw GregTechMaintenanceCodec.gap("维护来源不属于当前固定marker binding"); return source;
    }
    private GregTechMaintenanceCodec.OperationFacts require(ForgeGregTechMachines.Definition definition) throws IOException {
        source(definition); if (operations == null) throw GregTechMaintenanceCodec.gap(operationProblem); operations.definition(definition); operations.shape(prototype, true); return operations;
    }
    public static int requireAppearance(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechMetaBindings.Binding binding = definition.profiles.binding(GregTechMaintenanceProfile.ID);
        if (!(binding instanceof GregTechMaintenanceBinding)) throw GregTechMaintenanceCodec.gap("维护背景缺少固定所属marker");
        GregTechMaintenanceCodec.SourceFacts fixed = ((GregTechMaintenanceBinding) binding).source(definition); fixed.layout(definition.prototype()); return fixed.tierValue;
    }
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) { return definition != null && definition.prototype() == prototype && definition.profiles.binding(GregTechMaintenanceProfile.ID) == this; }
    @Override public boolean permitsLocalDefaultModes(ForgeGregTechMachines.Definition definition, String owner) { return supportsLocalConfiguration(definition) && GregTechMaintenanceCodec.MAINTENANCE.equals(owner); }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try {
            require(definition); String invalid = GregTechMaintenanceProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechMaintenanceProfile.ID), state);
            if (!invalid.isEmpty()) return invalid;
            if (!(definition.profiles.binding(GregTechAlignmentProfile.ID) instanceof Alignment)) return "维护缺少本族正常alignment适配";
            if (!definition.profiles.has(GregTechHatchProfiles.APPEARANCE_ID)) return "维护缺少固定Hatch背景观察";
            return GregTechHatchBindings.requiredAppearance(definition, state);
        } catch (IOException unavailable) { return unavailable.getMessage(); }
    }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException { GregTechMaintenanceCodec.SourceFacts fixed = source(definition); if (meta != null) fixed.layout(meta); return fixed.slots; }
    @Override public Set<Integer> hiddenInventorySlots(ForgeGregTechMachines.Definition definition) { return GregTechMaintenanceProfile.automatic(definition.id) ? Collections.emptySet() : Collections.singleton(0); }
    @Override public boolean localFluidSource(ForgeGregTechMachines.Definition definition, String root) { return false; }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) throws IOException {
        if (slots != source(definition).slots) throw GregTechMaintenanceCodec.gap("维护来源backing槽数不符"); return SemanticValue.properties();
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        String invalid = GregTechMaintenanceProfile.INSTANCE.validate(values); if (!invalid.isEmpty()) throw GregTechMaintenanceCodec.gap(invalid);
        GregTechMaintenanceCodec.OperationFacts fixed = require(definition); if (meta != null) fixed.shape(meta, false);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException { preflight(definition, values, meta); }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) { /* alignment独自编码mRotation；运行根保fresh，marker没有可写配置。 */ }
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException { preflight(definition, values, null); }
    @Override public ForgeInventoryConstruction.Access localInventory(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta) throws IOException {
        final GregTechMaintenanceCodec.OperationFacts fixed = require(definition); fixed.inventory(meta, tile);
        return new ForgeInventoryConstruction.Access() {
            private ItemStack[] slots() { try { fixed.definition(definition); return fixed.inventory(meta, tile); } catch (IOException unavailable) { throw new IllegalStateException("维护固定本地库存不可用", unavailable); } }
            private void index(int slot) { if (slot < 0 || slot >= fixed.source.slots) throw new IndexOutOfBoundsException("维护backing槽号越界"); }
            private void physical(int slot) { index(slot); if (!GregTechMaintenanceProfile.automatic(fixed.source.id)) throw new IllegalArgumentException("维护工具phantom不可写作实物"); }
            public int size() { return slots().length; }
            public ItemStack get(int slot) { index(slot); ItemStack item = slots()[slot]; return item == null ? null : item.copy(); }
            public boolean accepts(int slot, ItemStack item) {
                physical(slot); slots();
                // 仅正差插入走原GUI item谓词；已满足目标和缺席库存不受当前交互开关影响。
                return item == null || item.stackSize > 0 && ((IInventory) meta).isItemValidForSlot(slot, item.copy());
            }
            public int limit(int slot, ItemStack item) {
                physical(slot); slots(); try { return fixed.limit(meta, slot, item); } catch (IOException unavailable) { throw new IllegalStateException("维护正常限堆不可用", unavailable); }
            }
            public void set(int slot, ItemStack item) {
                physical(slot); slots(); if (!accepts(slot, item) || item != null && item.stackSize > limit(slot, item)) throw new IllegalArgumentException("维护耗材不满足正常GUI物品与限堆规则");
                ItemStack expected = item == null ? null : item.copy(); slots();
                ((IInventory) meta).setInventorySlotContents(slot, expected == null ? null : expected.copy());
                if (!ItemStack.areItemStacksEqual(expected, slots()[slot])) throw new IllegalStateException("维护普通setter完整物品回证不符"); tile.markDirty();
            }
        };
    }
    private static final class Alignment implements GregTechMetaBindings.Binding {
        final GregTechMaintenanceBinding facts;
        Alignment(Object prototype) { facts = new GregTechMaintenanceBinding(prototype); }
        @Override public boolean probe(Object prototype) { return supported(prototype); }
        private GregTechMaintenanceCodec.SourceFacts source(ForgeGregTechMachines.Definition definition) throws IOException {
            if (facts.source == null) throw GregTechMaintenanceCodec.gap(facts.sourceProblem); facts.source.definition(definition);
            if (definition.profiles.binding(GregTechAlignmentProfile.ID) != this || !(definition.profiles.binding(GregTechMaintenanceProfile.ID) instanceof GregTechMaintenanceBinding)) throw GregTechMaintenanceCodec.gap("维护姿态缺少同用途所属绑定");
            return facts.source;
        }
        private GregTechMaintenanceCodec.OperationFacts require(ForgeGregTechMachines.Definition definition) throws IOException {
            source(definition); if (facts.operations == null) throw GregTechMaintenanceCodec.gap(facts.operationProblem);
            facts.operations.definition(definition); facts.operations.shape(facts.prototype, true); return facts.operations;
        }
        @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) throws IOException { source(definition); return GregTechMaintenanceCodec.sourcePose(raw); }
        @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException { require(definition).preflightPose(values, meta); }
        @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException { require(definition).applyPose(values, meta); }
        @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) { /* 本族不用Enhanced的eRotation/eFlip；只由write写正式维护编码。 */ }
        @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException {
            GregTechMaintenanceCodec.NativePose wanted = require(definition).desired(values);
            tag.setShort("mFacing", (short) wanted.forward.ordinal()); tag.setByte("mRotation", (byte) wanted.rotation);
        }
    }
}
