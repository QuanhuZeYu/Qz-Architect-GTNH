package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.reflect.Method;
import java.util.Set;
import java.util.HashSet;
import java.util.Collections;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHatchProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;

/** BW巨型输出仅补固定身份和真实本地布局；模式与流体锁完整委托既有输出配置。 */
final class GregTechGiantOutputBinding implements GregTechMetaBindings.Binding {
    static final String TYPE = "bartworks.common.tileentities.tiered.MTEGiantOutputHatch";
    private final Object prototype;
    private final GregTechHatchBindings output;
    private final GregTechMetaFacts.Registry registry;
    private final GregTechMetaFacts.Carrier carrier;
    private final Method inventory, metadata, stackDisplay, lockDisplay;
    private final Set<Integer> hidden;
    private final int slots, baseMetadata;
    private final String problem;
    GregTechGiantOutputBinding(Object prototype, GregTechHatchBindings output) {
        this.prototype = prototype; this.output = output;
        GregTechMetaFacts.Registry fixed = null; GregTechMetaFacts.Carrier linked = null; Method items = null, block = null, display = null, locked = null; Set<Integer> excluded = new HashSet<>(); int count = 0, base = 0; String failure = "";
        try {
            Class<?> type = prototype.getClass(); fixed = GregTechMetaFacts.registry(prototype, TYPE, 12737, "giantoutputhatch", "巨型输出仓"); linked = GregTechMetaFacts.carrier(type);
            items = method(type, "getRealInventory", GregTechMetaFacts.COMMON, ItemStack[].class);
            block = method(type, "getTileEntityBaseType", "gregtech.api.metatileentity.implementations.MTETieredMachineBlock", byte.class);
            ItemStack[] real = (ItemStack[]) call(items, prototype); if (real == null || !(prototype instanceof IInventory) || ((IInventory) prototype).getSizeInventory() != real.length) throw gap("巨型输出仓公开与真实库存布局不符");
            display = method(type, "getStackDisplaySlot", "gregtech.api.metatileentity.implementations.MTEBasicTank", int.class);
            locked = method(type, "getLockedDisplaySlot", GregTechHatchBindings.OUTPUT, int.class);
            int displaySlot = (Integer) call(display, prototype), lockSlot = (Integer) call(locked, prototype);
            if (displaySlot < 0 || displaySlot >= real.length || lockSlot < 0 || lockSlot >= real.length || displaySlot == lockSlot) throw gap("巨型输出仓原生显示槽无效");
            excluded.add(displaySlot); excluded.add(lockSlot);
            count = real.length; base = ((Number) call(block, prototype)).intValue();
        } catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError unavailable) { failure = "巨型输出仓本地事实不可用：" + ForgeGregTechMachines.cause(unavailable); }
        registry = fixed; carrier = linked; inventory = items; metadata = block; stackDisplay = display; lockDisplay = locked; hidden = Collections.unmodifiableSet(excluded); slots = count; baseMetadata = base; problem = failure;
    }
    static boolean supported(Object prototype) { return prototype != null && TYPE.equals(prototype.getClass().getName()); }
    public boolean probe(Object prototype) { return prototype == this.prototype; }
    private void definition(ForgeGregTechMachines.Definition definition) throws IOException {
        if (!problem.isEmpty()) throw gap(problem); registry.published("巨型输出仓");
        if (definition.prototype() != prototype || definition.id != registry.id || definition.profiles.binding(GregTechHatchProfiles.FLUID_OUTPUT_ID) != this) throw gap("巨型输出仓固定用途变化");
    }
    private ItemStack[] shape(Object meta) throws IOException {
        if (meta == null || meta.getClass() != prototype.getClass() || ((Number) call(metadata, meta)).intValue() != baseMetadata) throw gap("巨型输出仓本体变化");
        ItemStack[] result = (ItemStack[]) call(inventory, meta);
        if (result == null || result.length != slots || !(meta instanceof IInventory) || ((IInventory) meta).getSizeInventory() != slots) throw gap("巨型输出仓真实布局变化");
        if (!hidden.contains((Integer) call(stackDisplay, meta)) || !hidden.contains((Integer) call(lockDisplay, meta))) throw gap("巨型输出仓原生显示槽变化");
        return result;
    }
    public Set<Integer> hiddenInventorySlots(ForgeGregTechMachines.Definition definition) { return hidden; }
    public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) { /* 新机由父writer写配置；既有载体保留现场，随后走正常setter。 */ }
    public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) { return definition.prototype() == prototype; }
    public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException { definition(definition); Object source = meta == null ? prototype : meta; shape(source); carrier.present(source, registry.id, baseMetadata, source == prototype, "巨型输出仓"); return slots; }
    public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try {
            definition(definition); shape(prototype); carrier.present(prototype, registry.id, baseMetadata, true, "巨型输出仓"); if (definition.fluidTank == null) return "巨型输出仓缺少固定原生单槽Tank";
            String required = output.localConfigurationProblem(definition, state); if (!required.isEmpty()) return required;
            SemanticValue inventory = SemanticFields.get(state, "inventory"); if (inventory != null && SemanticFields.integer(inventory, "slots", -1) != slots) return "巨型输出仓目标槽数与固定原型不符";
            output.preflight(definition, GregTechMetaProfiles.values(state, GregTechHatchProfiles.FLUID_OUTPUT_ID), null); return "";
        } catch (IOException unavailable) { return unavailable.getMessage(); }
    }
    public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound source, NBTTagCompound physical, int count) throws IOException { definition(definition); if (count != slots) throw gap("巨型输出仓来源槽数变化"); return output.capture(definition, source, physical, count); }
    public SemanticValue read(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, Object meta) throws IOException { definition(definition); shape(meta); carrier.present(meta, registry.id, baseMetadata, meta == prototype, "巨型输出仓"); return output.readFluidOutput(definition, meta); }
    public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue values) throws IOException { return read(definition, null, meta); }
    // 族准入与父输出配置各自负责一次；父apply已经完整回证模式与流体锁。
    private void requireWritable(ForgeGregTechMachines.Definition definition, Object meta) throws IOException { definition(definition); if (meta != null) { shape(meta); carrier.live(meta, registry.id, baseMetadata, meta == prototype, "巨型输出仓"); } }
    public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException { requireWritable(definition, meta); output.preflight(definition, values, meta); }
    public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException { requireWritable(definition, meta); output.apply(definition, values, meta); }
    public void write(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException { requireWritable(definition, null); output.write(definition, values, tag); }
    public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException { preflight(definition, values, null); }
    public ForgeInventoryConstruction.Access localInventory(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta) throws IOException {
        definition(definition); shape(meta); carrier.live(meta, registry.id, baseMetadata, false, "巨型输出仓"); if (carrier.tile(meta) != tile) throw gap("巨型输出仓库存载体变化");
        return new ForgeInventoryConstruction.Access() {
            private IInventory current(int slot) { try { definition(definition); shape(meta); carrier.live(meta, registry.id, baseMetadata, false, "巨型输出仓"); if (carrier.tile(meta) != tile) throw gap("巨型输出仓库存载体变化"); if (slot < 0 || slot >= slots) throw new IndexOutOfBoundsException("巨型输出仓槽号越界"); return (IInventory) meta; } catch (IOException unavailable) { throw new IllegalStateException(unavailable); } }
            public int size() { return slots; }
            public ItemStack get(int slot) { IInventory inventory = current(slot); if (hidden.contains(slot)) return null; ItemStack held = inventory.getStackInSlot(slot); return held == null ? null : held.copy(); }
            public boolean accepts(int slot, ItemStack item) { IInventory inventory = current(slot); return !hidden.contains(slot) && (item == null || inventory.isItemValidForSlot(slot, item.copy())); }
            public int limit(int slot, ItemStack item) { return hidden.contains(slot) ? 0 : Math.min(current(slot).getInventoryStackLimit(), item == null ? 64 : item.getMaxStackSize()); }
            public void set(int slot, ItemStack item) { IInventory inventory = current(slot); if (hidden.contains(slot)) throw new IllegalArgumentException("巨型输出仓显示槽不是实物库存"); inventory.setInventorySlotContents(slot, item == null ? null : item.copy()); tile.markDirty(); }
        };
    }
    private static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
