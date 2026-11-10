package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechExtrusionProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;

/** 父InputBus与CIRCUIT承接配置；shape为固定单件ghost，真实普通格沿Host库存施工。 */
public final class GregTechExtrusionBinding implements GregTechMetaBindings.Binding {
    public static final String TYPE = "gtPlusPlus.xmod.gregtech.api.metatileentity.implementations.MTEHatchExtrusion";
    private final Object prototype;
    private final GregTechExtrusionCodec.AppearanceFacts appearance;
    private final GregTechExtrusionCodec.SourceFacts source;
    private final GregTechExtrusionCodec.ShapeFacts shapes;
    private final GregTechExtrusionCodec.OperationFacts operations;
    private final IOException appearanceProblem, sourceProblem, shapeProblem, operationProblem;
    public GregTechExtrusionBinding() {
        prototype = null; appearance = null; source = null; shapes = null; operations = null; appearanceProblem = sourceProblem = shapeProblem = operationProblem = GregTechExtrusionCodec.gap("挤压总线尚未绑定固定原型");
    }
    private GregTechExtrusionBinding(Object prototype) {
        this.prototype = prototype; GregTechExtrusionCodec.AppearanceFacts origin = null; IOException originFailure = null;
        try { origin = new GregTechExtrusionCodec.AppearanceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError failure) { originFailure = GregTechAbi.expectedGap("挤压总线静态来源不可用", failure); }
        appearance = origin; appearanceProblem = originFailure;
        GregTechExtrusionCodec.SourceFacts fixed = null; IOException sourceFailure = originFailure;
        if (origin != null) try { fixed = new GregTechExtrusionCodec.SourceFacts(origin); }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError failure) { sourceFailure = GregTechAbi.expectedGap("挤压总线来源ABI不可用", failure); }
        source = fixed; sourceProblem = sourceFailure;
        GregTechExtrusionCodec.ShapeFacts catalog = null; IOException shapeFailure = sourceFailure;
        if (fixed != null) try { catalog = new GregTechExtrusionCodec.ShapeFacts(fixed); shapeFailure = null; }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError failure) { shapeFailure = GregTechAbi.expectedGap("挤压总线模板目录ABI不可用", failure); }
        shapes = catalog; shapeProblem = shapeFailure;
        GregTechExtrusionCodec.OperationFacts normal = null; IOException operationFailure = shapeFailure;
        if (fixed != null && catalog != null) try { normal = new GregTechExtrusionCodec.OperationFacts(fixed, catalog); operationFailure = null; }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError failure) { operationFailure = GregTechAbi.expectedGap("挤压总线正常操作ABI不可用", failure); }
        operations = normal; operationProblem = operationFailure;
    }
    public static boolean supported(Object prototype) { return prototype != null && TYPE.equals(prototype.getClass().getName()); }
    @Override public boolean probe(Object prototype) { return supported(prototype); }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return supported(prototype) ? new GregTechExtrusionBinding(prototype) : null; }
    private GregTechExtrusionCodec.SourceFacts require(ForgeGregTechMachines.Definition definition) throws IOException {
        if (definition == null || definition.prototype() != prototype || !supported(prototype) || definition.profiles.binding(GregTechExtrusionProfile.ID) != this)
            throw GregTechExtrusionCodec.gap("挤压总线不属于固定Definition与所属模块");
        if (source == null) throw sourceProblem;
        source.definition(definition); return source;
    }
    private GregTechExtrusionCodec.OperationFacts normal(ForgeGregTechMachines.Definition definition) throws IOException {
        require(definition); if (operations == null) throw operationProblem; return operations;
    }
    private static GregTechExtrusionBinding bound(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechMetaBindings.Binding binding = definition.profiles.binding(GregTechExtrusionProfile.ID);
        if (!(binding instanceof GregTechExtrusionBinding)) throw GregTechExtrusionCodec.gap("挤压总线缺少固定所属Binding");
        return (GregTechExtrusionBinding) binding;
    }
    static boolean parentConfigurationAvailable(ForgeGregTechMachines.Definition definition) {
        return definition != null && supported(definition.prototype()) && definition.profiles.binding(GregTechExtrusionProfile.ID) instanceof GregTechExtrusionBinding;
    }
    public static int circuitSlot(Object prototype) {
        if (!supported(prototype)) return -1;
        try {
            java.lang.reflect.Field tier = GregTechAbi.field(prototype.getClass(), "mTier", "gregtech.api.metatileentity.implementations.MTETieredMachineBlock", byte.class);
            return GregTechExtrusionProfile.circuitSlot(((Number) GregTechAbi.read(tier, prototype)).intValue());
        } catch (ReflectiveOperationException | IOException failure) { return -1; }
    }
    public static void nativeAvailable(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        GregTechExtrusionBinding fixed = bound(definition);
        fixed.normal(definition).shape(meta == null ? fixed.prototype : meta, meta == null || meta == fixed.prototype);
    }
    public static boolean matchesAppearance(ForgeGregTechMachines.Definition definition) {
        return definition != null && !definition.pipe && definition.profiles.binding(GregTechExtrusionProfile.ID) instanceof GregTechExtrusionBinding;
    }
    public static int requireAppearance(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechExtrusionBinding fixed = bound(definition);
        if (definition.prototype() != fixed.prototype) throw GregTechExtrusionCodec.gap("挤压总线静态来源不属固定 Binding");
        if (fixed.appearance == null) throw fixed.appearanceProblem;
        fixed.appearance.definition(definition); return fixed.appearance.tierValue;
    }
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) {
        return definition != null && definition.prototype() == prototype && definition.profiles.binding(GregTechExtrusionProfile.ID) == this;
    }
    @Override public boolean permitsLocalDefaultModes(ForgeGregTechMachines.Definition definition, String owner) {
        return supportsLocalConfiguration(definition) && GregTechExtrusionCodec.INPUT.equals(owner);
    }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try {
            normal(definition); String invalid = resourceProblem(state); if (!invalid.isEmpty()) return invalid;
            invalid = GregTechExtrusionProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechExtrusionProfile.ID), state); if (!invalid.isEmpty()) return invalid;
            if (!definition.profiles.has(GregTechMetaProfiles.INPUT_BUS) || GregTechMetaProfiles.values(state, GregTechMetaProfiles.INPUT_BUS) == null) return "挤压总线缺少父InputBus配置";
            if (!definition.profiles.has(GregTechMetaProfiles.CIRCUIT) || GregTechMetaProfiles.values(state, GregTechMetaProfiles.CIRCUIT) == null
                || definition.circuitSlot != source.circuitSlot) return "挤压总线缺少原生电路槽配置";
            return "";
        } catch (IOException failure) { return failure.getMessage(); }
    }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        int slots = GregTechExtrusionCodec.sourceSlots(definition, prototype, this);
        if (meta != null && source != null) source.shape(meta);
        return slots;
    }
    @Override public Set<Integer> hiddenInventorySlots(ForgeGregTechMachines.Definition definition) {
        int tier = GregTechExtrusionProfile.tier(definition.nativeCanonical);
        if (!supported(prototype) || definition.prototype() != prototype || tier < 0 || definition.id != GregTechExtrusionProfile.nativeId(tier)) return Collections.emptySet();
        Set<Integer> hidden = new HashSet<>(); hidden.add(GregTechExtrusionProfile.shapeSlot(tier)); hidden.add(GregTechExtrusionProfile.circuitSlot(tier));
        return Collections.unmodifiableSet(hidden);
    }
    @Override public boolean localFluidSource(ForgeGregTechMachines.Definition definition, String root) { return false; }
    private static String resourceProblem(SemanticValue state) {
        SemanticValue resources = SemanticFields.get(state, "resources"); if (resources == null) return "";
        if (resources.type != SemanticValue.Type.PROPERTIES) return "挤压总线resources须为compound";
        for (String key : new String[] {"stored_energy", "stored_steam"}) {
            SemanticValue value = SemanticFields.get(resources, key);
            if (value != null && (value.type != SemanticValue.Type.LONG || value.bits() != 0)) return "挤压总线没有能源或蒸汽资源能力：" + key;
        }
        SemanticValue fluids = SemanticFields.get(resources, "fluids");
        return fluids != null && (fluids.type != SemanticValue.Type.PROPERTIES || !fluids.propertyValues().isEmpty()) ? "挤压总线没有本地流体槽" : "";
    }
    @Override public SemanticValue captureResources(ForgeGregTechMachines.Definition definition, NBTTagCompound raw) throws IOException {
        GregTechExtrusionCodec.sourceSlots(definition, prototype, this);
        requireEmptyResources(raw); return SemanticValue.properties();
    }
    private static void requireEmptyResources(NBTTagCompound raw) throws IOException {
        for (String key : new String[] {"mStoredEnergy", "mStoredSteam"})
            if (raw.hasKey(key) && (!raw.hasKey(key, 4) || raw.getLong(key) != 0)) throw GregTechExtrusionCodec.gap("挤压总线来源含无所属能源或蒸汽资源：" + key);
        if (raw.hasKey("mFluid")) throw GregTechExtrusionCodec.gap("挤压总线没有本地流体槽");
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) throws IOException {
        int expected = GregTechExtrusionCodec.sourceSlots(definition, prototype, this);
        if (slots != expected) throw GregTechExtrusionCodec.gap("挤压总线来源未保持正常放置backing");
        requireEmptyResources(raw);
        GregTechExtrusionCodec.SourceFacts fixed = require(definition);
        SemanticValue value = GregTechExtrusionCodec.capture(raw, slots, fixed.shapeSlot);
        if (shapes == null) throw shapeProblem;
        shapes.stack(SemanticFields.get(value, "shape")); return value;
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        String invalid = GregTechExtrusionProfile.INSTANCE.validate(values); if (!invalid.isEmpty()) throw GregTechExtrusionCodec.gap(invalid);
        GregTechExtrusionCodec.OperationFacts fixed = normal(definition); fixed.shape(meta == null ? prototype : meta, meta == null || meta == prototype);
        fixed.stack(SemanticFields.get(values, "shape"));
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        preflight(definition, values, meta); operations.apply(meta, SemanticFields.get(values, "shape"));
    }
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException {
        preflight(definition, values, null); GregTechExtrusionCodec.write(SemanticFields.get(values, "shape"), tag, source.shapeSlot);
        // 父InputBus旧档迁移会把普通16槽当电路；新TE明确采用已编码的N+1电路位置。
        tag.setBoolean("migrationCircuitSlot", true);
    }
    @Override public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException { preflight(definition, values, null); }
    @Override public void preflightLocalInventory(ForgeGregTechMachines.Definition definition, SemanticValue state, net.minecraft.world.World world) throws IOException {
        String problem = localConfigurationProblem(definition, state); if (!problem.isEmpty()) throw GregTechExtrusionCodec.gap(problem);
    }
    @Override public ForgeInventoryConstruction.Access localInventory(final ForgeGregTechMachines.Definition definition, SemanticValue state, final TileEntity tile, final Object meta) throws IOException {
        final GregTechExtrusionCodec.SourceFacts fixed = require(definition); normal(definition).shape(meta, false);
        return new ForgeInventoryConstruction.Access() {
            private ItemStack[] slots() {
                try {
                    fixed.definition(definition);
                    if (fixed.carrier.live(meta, fixed.registry.id, fixed.baseMetadata, false, "挤压总线") != tile) throw GregTechExtrusionCodec.gap("挤压总线库存载体不属于目标TE");
                    return operations.shape(meta, false);
                } catch (IOException failure) { throw new IllegalStateException("挤压总线固定库存事实变化", failure); }
            }
            private void index(int slot) { if (slot < 0 || slot >= fixed.slots) throw new IndexOutOfBoundsException("挤压总线槽号越界"); }
            public int size() { slots(); return fixed.slots; }
            public ItemStack get(int slot) { index(slot); ItemStack item = slots()[slot]; return slot >= fixed.ordinarySlots ? null : item == null ? null : item.copy(); }
            public boolean accepts(int slot, ItemStack item) { index(slot); slots(); return slot < fixed.ordinarySlots && item != null && ((IInventory) meta).isItemValidForSlot(slot, item.copy()); }
            public int limit(int slot, ItemStack item) { index(slot); slots(); return slot >= fixed.ordinarySlots ? 0 : Math.min(((IInventory) meta).getInventoryStackLimit(), item == null ? 64 : item.getMaxStackSize()); }
            public void set(int slot, ItemStack item) {
                index(slot); slots(); if (slot >= fixed.ordinarySlots) throw new IllegalArgumentException("挤压总线shape和电路不可写作普通物品");
                if (item != null && (!accepts(slot, item) || item.stackSize < 1 || item.stackSize > limit(slot, item))) throw new IllegalArgumentException("挤压总线普通槽拒绝非法物品");
                ((IInventory) meta).setInventorySlotContents(slot, item == null ? null : item.copy());
                if (!ItemStack.areItemStacksEqual(item, slots()[slot])) throw new IllegalStateException("挤压总线普通槽写后回证不符"); tile.markDirty();
            }
        };
    }
}
