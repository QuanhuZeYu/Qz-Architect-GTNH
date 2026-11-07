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
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechTieredTankProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;

/** 四型容器普通库存与单罐能力的固定所属；没有额外玩家开关与自建流体owner。 */
public final class GregTechTieredTankBinding implements GregTechMetaBindings.Binding, GregTechFluidContent.SingleTank {
    public static final String TYPE = "gtPlusPlus.xmod.gregtech.common.tileentities.storage.MTETieredTank";
    private final Object prototype; private final GregTechTieredTankCodec.SourceFacts source; private final GregTechTieredTankCodec.OperationFacts operations;
    private final String sourceProblem, operationProblem;
    public GregTechTieredTankBinding() { prototype = null; source = null; operations = null; sourceProblem = operationProblem = "TieredTank尚未绑定固定原型"; }
    private GregTechTieredTankBinding(Object prototype) {
        this.prototype = prototype; GregTechTieredTankCodec.SourceFacts captured = null; String captureProblem = "";
        try { captured = new GregTechTieredTankCodec.SourceFacts(prototype); } catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError failure) { captureProblem = "TieredTank来源ABI不可用：" + ForgeGregTechMachines.cause(failure); }
        source = captured; sourceProblem = captureProblem; GregTechTieredTankCodec.OperationFacts normal = null; String normalProblem = captureProblem;
        if (captured != null) try { normal = new GregTechTieredTankCodec.OperationFacts(captured); normalProblem = ""; } catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError failure) { normalProblem = "TieredTanknormal操作ABI不可用：" + ForgeGregTechMachines.cause(failure); }
        operations = normal; operationProblem = normalProblem;
    }
    public static boolean supported(Object prototype) { return prototype != null && TYPE.equals(prototype.getClass().getName()); }
    @Override public boolean probe(Object prototype) { return supported(prototype); }
    @Override public GregTechFluidContent.SingleTank singleTank() { return prototype == null ? null : this; }
    @Override public String profileId() { return GregTechTieredTankProfile.ID; }
    @Override public String capacityOwner() { return TYPE; }
    @Override public void require(SemanticValue state) throws IOException {
        if (source == null) throw GregTechTieredTankCodec.gap(sourceProblem);
        String invalid = GregTechTieredTankProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechTieredTankProfile.ID), state);
        if (!invalid.isEmpty()) throw GregTechTieredTankCodec.gap(invalid);
        if (!GregTechTieredTankProfile.values(source.id).equals(GregTechMetaProfiles.values(state, GregTechTieredTankProfile.ID))) throw GregTechTieredTankCodec.gap("TieredTank固有配置与固定原型不符");
    }
    @Override public void nativeAvailable(Object meta) throws IOException {
        if (operations == null) throw GregTechTieredTankCodec.gap(operationProblem);
        operations.shape(meta);
    }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return probe(prototype) ? new GregTechTieredTankBinding(prototype) : null; }
    private int sourceId(ForgeGregTechMachines.Definition definition) throws IOException {
        if (definition == null || definition.prototype() != prototype || !supported(prototype) || definition.pipe || GregTechTieredTankProfile.tier(definition.id) < 0
            || !GregTechTieredTankProfile.machine(definition.id).equals(definition.nativeCanonical) || definition.profiles.binding(GregTechTieredTankProfile.ID) != this) throw GregTechTieredTankCodec.gap("TieredTank来源不属于固定817..820"); return definition.id;
    }
    private GregTechTieredTankCodec.SourceFacts source(ForgeGregTechMachines.Definition definition) throws IOException { sourceId(definition); if (source == null) throw GregTechTieredTankCodec.gap(sourceProblem); source.definition(definition); return source; }
    private GregTechTieredTankCodec.OperationFacts normal(ForgeGregTechMachines.Definition definition) throws IOException { source(definition); if (operations == null) throw GregTechTieredTankCodec.gap(operationProblem); return operations; }
    static void nativeAvailable(GregTechMetaBindings.Snapshot profiles, Object prototype, Object meta) throws IOException {
        GregTechMetaBindings.Binding binding = profiles.binding(GregTechTieredTankProfile.ID); if (!(binding instanceof GregTechTieredTankBinding)) throw GregTechTieredTankCodec.gap("TieredTank缺少固定所属binding");
        GregTechTieredTankBinding own = (GregTechTieredTankBinding) binding; if (own.prototype != prototype || own.operations == null) throw GregTechTieredTankCodec.gap(own.operationProblem); own.operations.shape(meta);
    }
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) { return definition != null && definition.prototype() == prototype && definition.profiles.binding(GregTechTieredTankProfile.ID) == this; }
    @Override public boolean permitsLocalDefaultModes(ForgeGregTechMachines.Definition definition, String owner) { return supportsLocalConfiguration(definition) && GregTechTieredTankCodec.COMMON.equals(owner); }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try { normal(definition); String invalid = GregTechTieredTankProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechTieredTankProfile.ID), state); if (!invalid.isEmpty()) return invalid; return definition.fluidTank == null ? "TieredTank缺固定单罐资源能力" : ""; }
        catch (IOException unavailable) { return unavailable.getMessage(); }
    }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException { sourceId(definition); if (meta != null) source(definition).shape(meta); return 3; }
    @Override public Set<Integer> hiddenInventorySlots(ForgeGregTechMachines.Definition definition) { return Collections.singleton(2); }
    @Override public boolean localFluidSource(ForgeGregTechMachines.Definition definition, String root) { return "mFluid".equals(root); }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) throws IOException { int id = sourceId(definition); if (slots != 3) throw GregTechTieredTankCodec.gap("TieredTank来源槽数不符"); return GregTechTieredTankProfile.values(id); }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException { normal(definition); if (!GregTechTieredTankProfile.values(definition.id).equals(values)) throw GregTechTieredTankCodec.gap("TieredTank固有等级与固定成品不符"); if (meta != null) operations.shape(meta); }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException { preflight(definition, values, meta); }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) { /* mFluid由资源目标独占；缺席时保fresh原根。 */ }
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException { preflight(definition, values, null); }
    @Override public ForgeInventoryConstruction.Access localInventory(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta) throws IOException {
        GregTechTieredTankCodec.OperationFacts fixed = normal(definition); fixed.shape(meta);
        return new ForgeInventoryConstruction.Access() {
            private ItemStack[] slots() { try { return fixed.shape(meta); } catch (IOException failure) { throw new IllegalStateException("TieredTank本地容器布局变化", failure); } }
            private void index(int slot) { if (slot < 0 || slot > 1) throw new IndexOutOfBoundsException("TieredTank显示位2不是实物槽"); }
            public int size() { slots(); return 3; }
            public ItemStack get(int slot) { index(slot); ItemStack stack = slots()[slot]; return stack == null ? null : stack.copy(); }
            public boolean accepts(int slot, ItemStack stack) { index(slot); slots(); return stack != null && stack.stackSize > 0 && ((IInventory) meta).isItemValidForSlot(slot, stack.copy()); }
            public int limit(int slot, ItemStack stack) { index(slot); slots(); return Math.min(((IInventory) meta).getInventoryStackLimit(), stack.getMaxStackSize()); }
            public void set(int slot, ItemStack stack) { if (!accepts(slot, stack) || stack.stackSize > limit(slot, stack)) throw new IllegalArgumentException("TieredTank容器槽拒绝非法实物或数量"); ((IInventory) meta).setInventorySlotContents(slot, stack.copy()); if (!ItemStack.areItemStacksEqual(stack, slots()[slot])) throw new IllegalStateException("TieredTank完整容器物品写后回证不符"); tile.markDirty(); }
        };
    }
}
