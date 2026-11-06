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
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechGtppBusProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHatchProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;

/** exact所属模块提供布局和normal资格；输入三开关、输出完整锁仍由原父能力写入与回证。 */
public final class GregTechGtppBusBinding implements GregTechMetaBindings.Binding {
    private static final String PREFIX = "gtPlusPlus.xmod.gregtech.api.metatileentity.implementations.";
    public static final String SUPER_INPUT = PREFIX + "MTEHatchSuperBusInput", SUPER_OUTPUT = PREFIX + "MTESuperBusOutput",
        STEAM_INPUT = PREFIX + "MTEHatchSteamBusInput", STEAM_OUTPUT = PREFIX + "MTEHatchSteamBusOutput";
    private final Object prototype; private final GregTechGtppBusCodec.SourceFacts source; private final GregTechGtppBusCodec.OperationFacts operations;
    private final String sourceProblem, operationProblem;
    public GregTechGtppBusBinding() { prototype = null; source = null; operations = null; sourceProblem = operationProblem = "GT++总线尚未绑定固定原型"; }
    private GregTechGtppBusBinding(Object prototype) {
        this.prototype = prototype; GregTechGtppBusCodec.SourceFacts captured = null; String captureProblem = "";
        try { captured = new GregTechGtppBusCodec.SourceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError failure) { captureProblem = "GT++总线来源ABI不可用：" + ForgeGregTechMachines.cause(failure); }
        source = captured; sourceProblem = captureProblem; GregTechGtppBusCodec.OperationFacts normal = null; String normalProblem = captureProblem;
        if (captured != null) try { normal = new GregTechGtppBusCodec.OperationFacts(captured); normalProblem = ""; }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError failure) { normalProblem = "GT++总线normal操作ABI不可用：" + ForgeGregTechMachines.cause(failure); }
        operations = normal; operationProblem = normalProblem;
    }
    public static boolean inputType(String type) { return SUPER_INPUT.equals(type) || STEAM_INPUT.equals(type); }
    public static boolean outputType(String type) { return SUPER_OUTPUT.equals(type) || STEAM_OUTPUT.equals(type); }
    public static boolean supported(Object prototype) { return prototype != null && (inputType(prototype.getClass().getName()) || outputType(prototype.getClass().getName())); }
    public static String type(int id) { return id == 31046 ? STEAM_INPUT : id == 31047 ? STEAM_OUTPUT : id >= 30022 && id <= 30030 ? SUPER_INPUT : id >= 30032 && id <= 30040 ? SUPER_OUTPUT : null; }
    @Override public boolean probe(Object prototype) { return supported(prototype); }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return probe(prototype) ? new GregTechGtppBusBinding(prototype) : null; }
    private int sourceId(ForgeGregTechMachines.Definition definition) throws IOException {
        if (definition == null || definition.prototype() != prototype || definition.pipe || !supported(prototype) || !prototype.getClass().getName().equals(type(definition.id))
            || !java.util.Objects.equals(GregTechGtppBusProfile.machine(definition.id), definition.nativeCanonical) || definition.profiles.binding(GregTechGtppBusProfile.ID) != this) throw GregTechGtppBusCodec.gap("GT++总线来源不属于当前固定二十型");
        return definition.id;
    }
    private GregTechGtppBusCodec.SourceFacts source(ForgeGregTechMachines.Definition definition) throws IOException { sourceId(definition); if (source == null) throw GregTechGtppBusCodec.gap(sourceProblem); source.definition(definition); return source; }
    private GregTechGtppBusCodec.OperationFacts normal(ForgeGregTechMachines.Definition definition) throws IOException { source(definition); if (operations == null) throw GregTechGtppBusCodec.gap(operationProblem); return operations; }
    public static void nativeAvailable(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        GregTechMetaBindings.Binding binding = definition.profiles.binding(GregTechGtppBusProfile.ID);
        if (!(binding instanceof GregTechGtppBusBinding)) throw GregTechGtppBusCodec.gap("GT++总线缺固定所属binding");
        GregTechGtppBusBinding own = (GregTechGtppBusBinding) binding; own.normal(definition).source.shape(meta);
    }
    public static boolean parentConfigurationAvailable(ForgeGregTechMachines.Definition definition) {
        if (definition == null || !supported(definition.prototype())) return false;
        try { nativeAvailable(definition, definition.prototype()); return true; } catch (IOException unavailable) { return false; }
    }
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) { return parentConfigurationAvailable(definition); }
    @Override public boolean permitsLocalDefaultModes(ForgeGregTechMachines.Definition definition, String owner) { return parentConfigurationAvailable(definition) && (GregTechGtppBusProfile.input(definition.id) ? GregTechGtppBusCodec.INPUT : GregTechGtppBusCodec.COMMON).equals(owner); }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try { normal(definition); String invalid = GregTechGtppBusProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechGtppBusProfile.ID), state); if (!invalid.isEmpty()) return invalid;
            String parent = GregTechGtppBusProfile.input(definition.id) ? GregTechMetaProfiles.INPUT_BUS : GregTechHatchProfiles.ITEM_OUTPUT_ID;
            if (!definition.profiles.has(parent) || GregTechMetaProfiles.values(state, parent) == null) return "GT++总线缺少固定父配置：" + parent;
            if (!definition.profiles.has(GregTechHatchProfiles.APPEARANCE_ID) || GregTechMetaProfiles.values(state, GregTechHatchProfiles.APPEARANCE_ID) == null) return "GT++总线缺少固定Hatch背景观察";
            return "";
        } catch (IOException unavailable) { return unavailable.getMessage(); }
    }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException { int id = sourceId(definition); if (meta != null) source(definition).shape(meta); return GregTechGtppBusProfile.inventorySlots(id); }
    @Override public Set<Integer> hiddenInventorySlots(ForgeGregTechMachines.Definition definition) { int slot = GregTechGtppBusProfile.circuitSlot(definition.id); return slot < 0 ? Collections.emptySet() : Collections.singleton(slot); }
    @Override public boolean localFluidSource(ForgeGregTechMachines.Definition definition, String root) { return false; }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) throws IOException {
        int id = sourceId(definition); if (slots != GregTechGtppBusProfile.inventorySlots(id)) throw GregTechGtppBusCodec.gap("GT++总线来源槽数不符"); return GregTechGtppBusProfile.values(id);
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        normal(definition); if (!GregTechGtppBusProfile.values(definition.id).equals(values)) throw GregTechGtppBusCodec.gap("GT++总线固有规格与固定成品不符"); if (meta != null) source.shape(meta);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException { preflight(definition, values, meta); }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) { /* 父mFluid只保fresh原根；本marker没有可写配置。 */ }
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException { preflight(definition, values, null); }
    @Override public ForgeInventoryConstruction.Access localInventory(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta) throws IOException {
        GregTechGtppBusCodec.SourceFacts fixed = normal(definition).source; fixed.shape(meta);
        return new ForgeInventoryConstruction.Access() {
            private ItemStack[] slots() { try { return fixed.shape(meta); } catch (IOException failure) { throw new IllegalStateException("GT++本地总线固定布局变化", failure); } }
            private void index(int slot) { if (slot < 0 || slot >= GregTechGtppBusProfile.ordinarySlots(fixed.id)) throw new IndexOutOfBoundsException("GT++普通库存不能使用phantom电路位"); }
            public int size() { slots(); return fixed.slots; }
            public ItemStack get(int slot) { index(slot); ItemStack item = slots()[slot]; return item == null ? null : item.copy(); }
            public boolean accepts(int slot, ItemStack item) { index(slot); slots(); return item != null && item.stackSize > 0 && ((IInventory) meta).isItemValidForSlot(slot, item.copy()); }
            public int limit(int slot, ItemStack item) { index(slot); slots(); return Math.min(((IInventory) meta).getInventoryStackLimit(), item.getMaxStackSize()); }
            public void set(int slot, ItemStack item) { if (!accepts(slot, item) || item.stackSize > limit(slot, item)) throw new IllegalArgumentException("GT++普通库存拒绝非法实物或数量"); ((IInventory) meta).setInventorySlotContents(slot, item.copy()); if (!ItemStack.areItemStacksEqual(item, slots()[slot])) throw new IllegalStateException("GT++总线完整实物写后回证不符"); tile.markDirty(); }
        };
    }
}
