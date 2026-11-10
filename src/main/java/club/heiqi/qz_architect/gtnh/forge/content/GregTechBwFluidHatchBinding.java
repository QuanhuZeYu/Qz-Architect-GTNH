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

/** BW两种单槽仓共享固定身份和真实本地布局；过滤/模式配置委托既有输入输出Profile。 */
public final class GregTechBwFluidHatchBinding implements GregTechMetaBindings.Binding {
    public static final String OUTPUT = "bartworks.common.tileentities.tiered.MTEGiantOutputHatch", INPUT = "bartworks.common.tileentities.tiered.MTECompressedFluidHatch";
    private final boolean input;
    private final String profile;
    private final Method inputAllowed;
    private final Object prototype;
    private final GregTechHatchBindings configuration;
    private final AppearanceFacts appearance;
    private final GregTechMetaFacts.Registry registry;
    private final GregTechMetaFacts.Carrier carrier;
    private final Method inventory, metadata, stackDisplay, lockDisplay;
    private final Set<Integer> hidden;
    private final int slots, prototypeSlots, baseMetadata;
    private final Throwable sourceFailure, operationFailure;
    GregTechBwFluidHatchBinding(Object prototype, GregTechHatchBindings configuration) {
        this.prototype = prototype; this.configuration = configuration; input = INPUT.equals(prototype.getClass().getName());
        profile = input ? GregTechHatchProfiles.FLUID_INPUT_ID : GregTechHatchProfiles.FLUID_OUTPUT_ID;
        AppearanceFacts captured = null; Throwable sourceProblem = null;
        try { captured = new AppearanceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | LinkageError failure) { sourceProblem = GregTechAbi.expectedFailure(failure); }
        appearance = captured; sourceFailure = sourceProblem;
        GregTechMetaFacts.Registry fixed = null; GregTechMetaFacts.Carrier linked = null; Method items = null, block = null, display = null, locked = null, allowed = null; Set<Integer> excluded = new HashSet<>(); int count = 0, originalCount = 0, base = 0; Throwable failure = sourceProblem;
        if (captured != null) try {
            Class<?> type = prototype.getClass(); fixed = captured.registered; linked = GregTechMetaFacts.carrier(type);
            items = method(type, "getRealInventory", GregTechMetaFacts.COMMON, ItemStack[].class);
            block = method(type, "getTileEntityBaseType", "gregtech.api.metatileentity.implementations.MTETieredMachineBlock", byte.class);
            ItemStack[] real = (ItemStack[]) call(items, prototype); if (real == null || !(prototype instanceof IInventory) || ((IInventory) prototype).getSizeInventory() != real.length) throw gap("BW流体仓公开与真实库存布局不符");
            display = method(type, "getStackDisplaySlot", "gregtech.api.metatileentity.implementations.MTEBasicTank", int.class);
            locked = input ? null : method(type, "getLockedDisplaySlot", GregTechHatchBindings.OUTPUT, int.class);
            allowed = input ? method(type, "isFluidInputAllowed", INPUT, boolean.class, net.minecraftforge.fluids.FluidStack.class) : null;
            // 已核两型newMetaEntity只new与构造，不访问载体/世界；以该入口取得实际安装槽形状。
            Method create = method(type, "newMetaEntity", type.getName(), nativeClass(GregTechMetaFacts.META), nativeClass(GregTechMetaFacts.TILE));
            Object fresh = call(create, prototype, (Object) null);
            if (fresh == null || fresh.getClass() != type || !(fresh instanceof IInventory)) throw gap("BW流体仓原生构造未返回精确本体");
            ItemStack[] placed = (ItemStack[]) call(items, fresh);
            if (placed == null || ((IInventory) fresh).getSizeInventory() != placed.length) throw gap("BW流体仓原生安装槽数不符");
            int displaySlot = (Integer) call(display, prototype), lockSlot = input ? -1 : (Integer) call(locked, prototype);
            if (displaySlot < 0 || displaySlot >= placed.length || !input && (lockSlot < 0 || lockSlot >= placed.length || displaySlot == lockSlot)) throw gap("BW流体仓原生显示槽无效");
            excluded.add(displaySlot); if (!input) excluded.add(lockSlot);
            count = placed.length; originalCount = real.length; base = captured.metadata;
        } catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError unavailable) { failure = GregTechAbi.expectedFailure(unavailable); }
        registry = fixed; carrier = linked; inventory = items; metadata = block; stackDisplay = display; lockDisplay = locked; inputAllowed = allowed; hidden = Collections.unmodifiableSet(excluded); slots = count; prototypeSlots = originalCount; baseMetadata = base; operationFailure = failure;
    }
    private static final class AppearanceFacts extends GregTechHatchBindings.AppearanceFacts {
        AppearanceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            super(prototype); boolean input = INPUT.equals(type.getName());
            if (id != (input ? 12736 : 12737) || !(input ? "compressedfluidhatch" : "giantoutputhatch").equals(canonical)) throw gap("BW流体仓来源不属已核双型");
        }
    }
    GregTechHatchBindings.AppearanceFacts appearance() throws IOException {
        if (appearance == null) throw GregTechAbi.expectedGap("BW流体仓外观来源不可用", sourceFailure); return appearance;
    }
    static boolean supported(Object prototype) { return prototype != null && (INPUT.equals(prototype.getClass().getName()) || OUTPUT.equals(prototype.getClass().getName())); }
    GregTechHatchBindings delegate() { return configuration; }
    boolean targetAllowed(Object meta, net.minecraftforge.fluids.FluidStack fluid) throws IOException {
        if (!input || inputAllowed == null || meta == null || meta.getClass() != prototype.getClass()) throw gap("压缩输入仓缺少固定原生流体资格");
        return Boolean.TRUE.equals(call(inputAllowed, meta, fluid));
    }
    public boolean probe(Object prototype) { return prototype == this.prototype; }
    private void definition(ForgeGregTechMachines.Definition definition) throws IOException {
        if (operationFailure != null) throw GregTechAbi.expectedGap("BW流体仓本地事实不可用", operationFailure); registry.published("BW流体仓");
        if (definition.prototype() != prototype || definition.id != registry.id || definition.profiles.binding(profile) != this) throw gap("BW流体仓固定用途变化");
    }
    private ItemStack[] shape(Object meta) throws IOException {
        if (meta == null || meta.getClass() != prototype.getClass() || ((Number) call(metadata, meta)).intValue() != baseMetadata) throw gap("BW流体仓本体变化");
        ItemStack[] result = (ItemStack[]) call(inventory, meta);
        if (result == null || result.length != (meta == prototype ? prototypeSlots : slots) || !(meta instanceof IInventory) || ((IInventory) meta).getSizeInventory() != result.length) throw gap("BW流体仓真实布局变化");
        if (!hidden.contains((Integer) call(stackDisplay, meta)) || !input && !hidden.contains((Integer) call(lockDisplay, meta))) throw gap("BW流体仓原生显示槽变化");
        return result;
    }
    public Set<Integer> hiddenInventorySlots(ForgeGregTechMachines.Definition definition) { return hidden; }
    public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) { /* 新机由父writer写配置；既有载体保留现场，随后走正常setter。 */ }
    public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) { return definition.prototype() == prototype; }
    public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException { definition(definition); Object source = meta == null ? prototype : meta; shape(source); carrier.present(source, registry.id, baseMetadata, source == prototype, "BW流体仓"); return slots; }
    public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try {
            definition(definition); shape(prototype); carrier.present(prototype, registry.id, baseMetadata, true, "BW流体仓"); if (definition.fluidTank == null) return "BW流体仓缺少固定原生单槽Tank";
            String required = configuration.localConfigurationProblem(definition, state); if (!required.isEmpty()) return required;
            SemanticValue inventory = SemanticFields.get(state, "inventory"); if (inventory != null && SemanticFields.integer(inventory, "slots", -1) != slots) return "BW流体仓目标槽数与固定原型不符";
            configuration.preflight(definition, GregTechMetaProfiles.values(state, profile), null); return "";
        } catch (IOException unavailable) { return unavailable.getMessage(); }
    }
    public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound source, NBTTagCompound physical, int count) throws IOException { definition(definition); if (count != slots) throw gap("BW流体仓来源槽数变化"); return configuration.capture(definition, source, physical, count); }
    public SemanticValue read(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, Object meta) throws IOException { definition(definition); shape(meta); carrier.present(meta, registry.id, baseMetadata, meta == prototype, "BW流体仓"); return input ? configuration.readFluidInput(definition, meta) : configuration.readFluidOutput(definition, meta); }
    public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue values) throws IOException { return read(definition, null, meta); }
    // 族准入与父配置各自负责一次；父apply已经回证输入开关或输出模式与流体锁。
    private void requireWritable(ForgeGregTechMachines.Definition definition, Object meta) throws IOException { definition(definition); if (meta != null) { shape(meta); carrier.live(meta, registry.id, baseMetadata, meta == prototype, "BW流体仓"); } }
    public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException { requireWritable(definition, meta); configuration.preflight(definition, values, meta); }
    public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException { requireWritable(definition, meta); configuration.apply(definition, values, meta); }
    public void write(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException { requireWritable(definition, null); configuration.write(definition, values, tag); }
    public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException { preflight(definition, values, null); }
    public ForgeInventoryConstruction.Access localInventory(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta) throws IOException {
        definition(definition); shape(meta); if (carrier.live(meta, registry.id, baseMetadata, false, "BW流体仓") != tile) throw gap("BW流体仓库存载体变化");
        return new ForgeInventoryConstruction.Access() {
            private IInventory current(int slot) { try { definition(definition); shape(meta); if (carrier.live(meta, registry.id, baseMetadata, false, "BW流体仓") != tile) throw gap("BW流体仓库存载体变化"); if (slot < 0 || slot >= slots) throw new IndexOutOfBoundsException("BW流体仓槽号越界"); return (IInventory) meta; } catch (IOException unavailable) { throw new IllegalStateException(unavailable); } }
            public int size() { return slots; }
            public ItemStack get(int slot) { IInventory inventory = current(slot); if (hidden.contains(slot)) return null; ItemStack held = inventory.getStackInSlot(slot); return held == null ? null : held.copy(); }
            public boolean accepts(int slot, ItemStack item) { IInventory inventory = current(slot); return !hidden.contains(slot) && (item == null || inventory.isItemValidForSlot(slot, item.copy())); }
            public int limit(int slot, ItemStack item) { return hidden.contains(slot) ? 0 : Math.min(current(slot).getInventoryStackLimit(), item == null ? 64 : item.getMaxStackSize()); }
            public void set(int slot, ItemStack item) { IInventory inventory = current(slot); if (hidden.contains(slot)) throw new IllegalArgumentException("BW流体仓显示槽不是实物库存"); inventory.setInventorySlotContents(slot, item == null ? null : item.copy()); tile.markDirty(); }
        };
    }
    private static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
