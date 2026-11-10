package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.Collections;
import java.util.Set;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHatchProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechLensProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;

/** 单格透镜资源与指示仓固定入口；父InputBus独占配置，叶不复制三个开关。 */
public final class GregTechLensBinding implements GregTechMetaBindings.Binding {
    public static final String HOUSING = GregTechLensCodec.HOUSING, INDICATOR = GregTechLensCodec.INDICATOR;
    private final Object prototype;
    private final GregTechLensCodec.SourceFacts source;
    private final GregTechLensCodec.Facts facts;
    private final IOException sourceProblem, problem;
    public GregTechLensBinding() { prototype = null; source = null; facts = null; sourceProblem = problem = GregTechLensCodec.gap("透镜仓尚未绑定"); }
    /** 两款透镜仓共享同一来源事实，客户端仅取该不可变投影。 */
    public static final class AppearanceFacts {
        public final int tier; public final boolean housing;
        AppearanceFacts(int tier, boolean housing) { this.tier = tier; this.housing = housing; }
    }
    private GregTechLensBinding(Object prototype) {
        this.prototype = prototype; GregTechLensCodec.SourceFacts origin = null; IOException sourceFailure = null;
        try { origin = new GregTechLensCodec.SourceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError unavailable) { sourceFailure = GregTechAbi.expectedGap("透镜仓来源事实不可用", unavailable); }
        source = origin; sourceProblem = sourceFailure;
        GregTechLensCodec.Facts fixed = null; IOException failure = sourceFailure;
        if (origin != null) try { fixed = new GregTechLensCodec.Facts(origin); }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError unavailable) { failure = GregTechAbi.expectedGap("透镜仓固定操作事实不可用", unavailable); }
        facts = fixed; problem = failure;
    }
    public static boolean supported(Object prototype) { return GregTechLensCodec.supported(prototype); }
    @Override public boolean probe(Object prototype) { return supported(prototype); }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return supported(prototype) ? new GregTechLensBinding(prototype) : null; }
    private GregTechLensCodec.Facts require(ForgeGregTechMachines.Definition definition) throws IOException {
        requireSource(definition);
        if (facts == null) throw problem;
        facts.definition(definition);
        if (definition.profiles.binding(GregTechLensProfile.ID) != this) throw GregTechLensCodec.gap("透镜仓缺少同用途所属marker");
        return facts;
    }
    private static GregTechLensBinding bound(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechMetaBindings.Binding binding = definition.profiles.binding(GregTechLensProfile.ID);
        if (!(binding instanceof GregTechLensBinding)) throw GregTechLensCodec.gap("透镜仓缺少固定所属binding");
        return (GregTechLensBinding) binding;
    }
    private GregTechLensCodec.SourceFacts requireSource(ForgeGregTechMachines.Definition definition) throws IOException {
        if (definition == null || definition.prototype() != prototype || definition.profiles.binding(GregTechLensProfile.ID) != this)
            throw GregTechLensCodec.gap("透镜仓缺少同用途所属 Binding");
        if (source == null) throw sourceProblem;
        source.definition(definition); return source;
    }
    public static boolean matchesAppearance(ForgeGregTechMachines.Definition definition) {
        return definition != null && !definition.pipe && definition.profiles.binding(GregTechLensProfile.ID) instanceof GregTechLensBinding;
    }
    public static AppearanceFacts requireAppearance(ForgeGregTechMachines.Definition definition) throws IOException {
        return bound(definition).requireSource(definition).appearance;
    }
    public static String requiredAppearance(ForgeGregTechMachines.Definition definition) {
        try { requireAppearance(definition); return ""; }
        catch (IOException unavailable) { GregTechAbi.expectedFailure(unavailable); return unavailable.getMessage(); }
    }
    static boolean parentConfigurationAvailable(ForgeGregTechMachines.Definition definition) {
        return definition != null && HOUSING.equals(definition.prototype().getClass().getName()) && definition.profiles.binding(GregTechLensProfile.ID) instanceof GregTechLensBinding;
    }
    static void nativeAvailable(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        GregTechLensCodec.Facts fixed = bound(definition).require(definition);
        Object value = meta == null ? fixed.prototype : meta; fixed.shape(value);
        fixed.carrier.live(value, fixed.registry.id, fixed.baseMetadata, value == fixed.prototype, "透镜仓");
    }
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) {
        return definition != null && definition.prototype() == prototype && definition.profiles.binding(GregTechLensProfile.ID) == this;
    }
    @Override public boolean permitsLocalDefaultModes(ForgeGregTechMachines.Definition definition, String owner) {
        // ItemMachines.placeBlockAt本来调用此回调；Indicator只setActive(true)，不访问邻格或恢复isOn。
        return INDICATOR.equals(owner) && supportsLocalConfiguration(definition) && facts != null && !facts.housing;
    }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try {
            GregTechLensCodec.Facts fixed = require(definition); fixed.present(prototype);
            String invalid = GregTechLensProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechLensProfile.ID), state); if (!invalid.isEmpty()) return invalid;
            if (!definition.profiles.has(GregTechHatchProfiles.APPEARANCE_ID)) return "透镜仓缺少Hatch背景观察";
            if (fixed.housing && (!definition.profiles.has(GregTechMetaProfiles.INPUT_BUS) || GregTechMetaProfiles.values(state, GregTechMetaProfiles.INPUT_BUS) == null)) return "透镜仓缺少父InputBus配置";
            SemanticValue inventory = SemanticFields.get(state, "inventory");
            if (inventory != null && SemanticFields.integer(inventory, "slots", -1) != fixed.slots) return "透镜仓目标backing槽数与固定安装布局不符";
            return GregTechHatchBindings.requiredAppearance(definition, state);
        } catch (IOException unavailable) { return unavailable.getMessage(); }
    }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        GregTechLensCodec.Facts fixed = require(definition); fixed.present(meta == null ? prototype : meta); return fixed.slots;
    }
    @Override public Set<Integer> hiddenInventorySlots(ForgeGregTechMachines.Definition definition) { return facts == null ? Collections.emptySet() : facts.hidden; }
    @Override public boolean localFluidSource(ForgeGregTechMachines.Definition definition, String root) { return false; }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound source, NBTTagCompound physical, int slots) throws IOException {
        require(definition).source(source, slots); return SemanticValue.properties();
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        String invalid = GregTechLensProfile.INSTANCE.validate(values); if (!invalid.isEmpty()) throw GregTechLensCodec.gap(invalid);
        GregTechLensCodec.Facts fixed = require(definition); Object value = meta == null ? prototype : meta; fixed.shape(value);
        fixed.carrier.live(value, fixed.registry.id, fixed.baseMetadata, value == prototype, "透镜仓");
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException { preflight(definition, values, meta); }
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException { preflight(definition, values, null); }
    @Override public ForgeInventoryConstruction.Access localInventory(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta) throws IOException {
        final GregTechLensCodec.Facts fixed = require(definition); fixed.inventory(definition, meta, tile);
        return new ForgeInventoryConstruction.Access() {
            private IInventory current(int slot) {
                try {
                    IInventory items = fixed.inventory(definition, meta, tile);
                    if (slot < 0 || slot >= fixed.slots) throw new IndexOutOfBoundsException("透镜仓槽号越界");
                    return items;
                } catch (IOException unavailable) { throw new IllegalStateException(unavailable); }
            }
            public int size() { try { fixed.inventory(definition, meta, tile); return fixed.slots; } catch (IOException unavailable) { throw new IllegalStateException(unavailable); } }
            public ItemStack get(int slot) { IInventory items = current(slot); if (fixed.hidden.contains(slot)) return null; ItemStack held = items.getStackInSlot(slot); return held == null ? null : held.copy(); }
            public boolean accepts(int slot, ItemStack item) { IInventory items = current(slot); return !fixed.hidden.contains(slot) && (item == null || items.isItemValidForSlot(slot, item.copy())); }
            public int limit(int slot, ItemStack item) { IInventory items = current(slot); return fixed.hidden.contains(slot) ? 0 : Math.min(items.getInventoryStackLimit(), item == null ? 64 : item.getMaxStackSize()); }
            public void set(int slot, ItemStack item) {
                IInventory items = current(slot);
                if (fixed.hidden.contains(slot) || item != null && !items.isItemValidForSlot(slot, item.copy())) throw new IllegalArgumentException("透镜仓只接受原生透镜槽物品");
                items.setInventorySlotContents(slot, item == null ? null : item.copy()); tile.markDirty();
            }
        };
    }
}
