package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechElectrodeProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHatchProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;

/** 电极唯一真实槽沿Host库存；父InputBus独占三开关与背景观察，叶标记只声明布局和实物归属。 */
public final class GregTechElectrodeBinding implements GregTechMetaBindings.Binding {
    public static final String TYPE = GregTechElectrodeCodec.TYPE;
    public static final int META_ID = GregTechElectrodeProfile.NATIVE_ID;
    private final Object prototype;
    private final GregTechElectrodeCodec.SourceFacts source;
    private final GregTechElectrodeCodec.InventoryFacts inventory;
    private final GregTechElectrodeCodec.OperationFacts operations;
    private final IOException sourceProblem, inventoryProblem, operationProblem;
    /** 外观消费的最小不可变投影，不依赖setter、库存或新机工厂可用。 */
    public static final class Source {
        public final int tier;
        private Source(int tier) { this.tier = tier; }
    }
    public GregTechElectrodeBinding() {
        prototype = null; source = null; inventory = null; operations = null;
        sourceProblem = inventoryProblem = operationProblem = GregTechElectrodeCodec.gap("电极舱尚未固定所属原型");
    }
    private GregTechElectrodeBinding(Object prototype) {
        this.prototype = prototype;
        GregTechElectrodeCodec.SourceFacts origin = null; IOException sourceFailure = null;
        try { origin = new GregTechElectrodeCodec.SourceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | LinkageError unavailable) { sourceFailure = GregTechAbi.expectedGap("电极舱最小来源不可用", unavailable); }
        source = origin; sourceProblem = sourceFailure;
        GregTechElectrodeCodec.InventoryFacts items = null; IOException itemFailure = sourceFailure;
        if (origin != null) try { items = new GregTechElectrodeCodec.InventoryFacts(origin); }
        catch (ReflectiveOperationException | IOException | LinkageError unavailable) { itemFailure = GregTechAbi.expectedGap("电极舱库存来源不可用", unavailable); }
        inventory = items; inventoryProblem = itemFailure;
        GregTechElectrodeCodec.OperationFacts fixed = null; IOException operationFailure = itemFailure;
        if (items != null) try { fixed = new GregTechElectrodeCodec.OperationFacts(items); }
        catch (ReflectiveOperationException | IOException | LinkageError unavailable) { operationFailure = GregTechAbi.expectedGap("电极舱正常操作不可用", unavailable); }
        operations = fixed; operationProblem = operationFailure;
    }
    public static boolean supported(Object value) { return value != null && TYPE.equals(value.getClass().getName()); }
    @Override public boolean probe(Object value) { return supported(value); }
    @Override public GregTechMetaBindings.Binding bindEntry(Object value) { return supported(value) ? new GregTechElectrodeBinding(value) : null; }
    @Override public boolean requiresConfiguration() { return true; }
    private boolean bound(ForgeGregTechMachines.Definition definition) {
        return definition != null && definition.prototype() == prototype && supported(prototype)
            && definition.profiles.binding(GregTechElectrodeProfile.ID) == this;
    }
    private static GregTechElectrodeBinding binding(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechMetaBindings.Binding fixed = definition == null ? null : definition.profiles.binding(GregTechElectrodeProfile.ID);
        if (!(fixed instanceof GregTechElectrodeBinding)) throw GregTechElectrodeCodec.gap("电极舱缺少本次固定所属Binding");
        return (GregTechElectrodeBinding) fixed;
    }
    private GregTechElectrodeCodec.SourceFacts source(ForgeGregTechMachines.Definition definition) throws IOException {
        if (!bound(definition)) throw GregTechElectrodeCodec.gap("电极舱来源不属于本次固定用途");
        if (source == null) throw sourceProblem;
        source.definition(definition); return source;
    }
    private GregTechElectrodeCodec.InventoryFacts inventory(ForgeGregTechMachines.Definition definition) throws IOException {
        source(definition); if (inventory == null) throw inventoryProblem; return inventory;
    }
    private GregTechElectrodeCodec.OperationFacts operations(ForgeGregTechMachines.Definition definition) throws IOException {
        inventory(definition); if (operations == null) throw operationProblem; return operations;
    }
    public static boolean matchesAppearance(ForgeGregTechMachines.Definition definition) {
        return definition != null && !definition.pipe && supported(definition.prototype())
            && definition.profiles.binding(GregTechElectrodeProfile.ID) instanceof GregTechElectrodeBinding;
    }
    public static Source requireAppearance(ForgeGregTechMachines.Definition definition) throws IOException {
        binding(definition).source(definition); return new Source(GregTechElectrodeProfile.TIER);
    }
    public static boolean parentConfigurationAvailable(ForgeGregTechMachines.Definition definition) { return matchesAppearance(definition); }
    public static void nativeAvailable(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        GregTechElectrodeBinding owner = binding(definition);
        owner.operations(definition).shape(meta == null ? owner.prototype : meta, meta == null || meta == owner.prototype);
    }
    /** 由注册声明调用；实际原生资料始终回到本用途已固定的Entry。 */
    public static String required(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try {
            GregTechElectrodeBinding owner = binding(definition); owner.source(definition);
            String invalid = GregTechElectrodeProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechElectrodeProfile.ID), state);
            if (!invalid.isEmpty()) return invalid;
            if (!definition.profiles.has(GregTechMetaProfiles.INPUT_BUS) || GregTechMetaProfiles.values(state, GregTechMetaProfiles.INPUT_BUS) == null)
                return "电极舱缺少父InputBus正式配置";
            if (!definition.profiles.has(GregTechHatchProfiles.APPEARANCE_ID)) return "电极舱缺少父Hatch背景观察";
            return GregTechHatchBindings.requiredAppearance(definition, state);
        } catch (IOException unavailable) { GregTechAbi.expectedFailure(unavailable); return unavailable.getMessage(); }
    }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) { return required(definition, state); }
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) { return bound(definition); }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        String invalid = required(definition, state); if (!invalid.isEmpty()) return invalid;
        try { inventory(definition).target(state); nativeAvailable(definition, null); return ""; }
        catch (IOException unavailable) { GregTechAbi.expectedFailure(unavailable); return unavailable.getMessage(); }
    }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        GregTechElectrodeCodec.InventoryFacts fixed = inventory(definition); fixed.layout(meta == null ? prototype : meta);
        return GregTechElectrodeProfile.SLOTS;
    }
    @Override public boolean localFluidSource(ForgeGregTechMachines.Definition definition, String root) { return false; }
    @Override public SemanticValue captureResources(ForgeGregTechMachines.Definition definition, NBTTagCompound raw) throws IOException {
        source(definition); GregTechElectrodeCodec.sourceResources(raw); return SemanticValue.properties();
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) throws IOException {
        inventory(definition).source(raw, slots); return GregTechElectrodeProfile.values();
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        String invalid = GregTechElectrodeProfile.INSTANCE.validate(values); if (!invalid.isEmpty()) throw GregTechElectrodeCodec.gap(invalid);
        nativeAvailable(definition, meta);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException { preflight(definition, values, meta); }
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound raw) throws IOException { preflight(definition, values, null); }
    @Override public void preflightLocalInventory(ForgeGregTechMachines.Definition definition, SemanticValue state, net.minecraft.world.World world) throws IOException {
        source(definition);
        String invalid = required(definition, state); if (!invalid.isEmpty()) throw GregTechElectrodeCodec.gap(invalid);
        inventory(definition).target(state); nativeAvailable(definition, null);
    }
    @Override public ForgeInventoryConstruction.Access localInventory(final ForgeGregTechMachines.Definition definition, SemanticValue state,
        final TileEntity tile, final Object meta) throws IOException {
        final GregTechElectrodeCodec.OperationFacts fixed = operations(definition); fixed.current(definition, meta, tile);
        return new ForgeInventoryConstruction.Access() {
            private ItemStack[] current() {
                try { return fixed.current(definition, meta, tile); }
                catch (IOException unavailable) { throw new IllegalStateException("电极舱固定库存事实变化", unavailable); }
            }
            private void slot(int slot) { if (slot != 0) throw new IndexOutOfBoundsException("电极舱只有真实槽0"); }
            private boolean allowed(ItemStack item) {
                try { return fixed.accepts(meta, item); }
                catch (IOException unavailable) { throw new IllegalStateException("电极舱正常物品准入不可用", unavailable); }
            }
            public int size() { current(); return GregTechElectrodeProfile.SLOTS; }
            public ItemStack get(int slot) { slot(slot); ItemStack item = current()[slot]; return item == null ? null : item.copy(); }
            public boolean accepts(int slot, ItemStack item) { slot(slot); current(); return allowed(item); }
            public int limit(int slot, ItemStack item) {
                slot(slot); current();
                try { return fixed.limit(meta, item); }
                catch (IOException unavailable) { throw new IllegalStateException("电极舱正常库存数量上限不可用", unavailable); }
            }
            public void set(int slot, ItemStack item) {
                slot(slot); ItemStack before = current()[slot];
                if (ItemStack.areItemStacksEqual(before, item)) return;
                ItemStack expected = item == null ? null : item.copy();
                if (!allowed(expected)) throw new IllegalArgumentException("电极舱只接受原生电极及正常数量");
                current();
                try { GregTechAbi.call(fixed.setter, meta, slot, expected == null ? null : expected.copy()); }
                catch (IOException unavailable) { throw new IllegalStateException("电极舱原库存setter失败", unavailable); }
                if (!ItemStack.areItemStacksEqual(expected, current()[slot])) throw new IllegalStateException("电极舱原库存setter完整物品读回不符");
            }
        };
    }
    @Override public void prepareNewCarrier(ForgeGregTechMachines.Definition definition, TileEntity tile, net.minecraft.entity.player.EntityPlayer actor) throws IOException {
        GregTechElectrodeCodec.OperationFacts fixed = operations(definition);
        if (tile == null || tile.getClass() != fixed.carrier.carrierType || tile.getWorldObj() != null || tile.isInvalid())
            throw GregTechElectrodeCodec.gap("电极舱完整恢复须提供独立新载体");
        Object meta = GregTechAbi.call(fixed.carrier.meta, tile);
        if (meta == prototype) throw GregTechElectrodeCodec.gap("电极舱完整恢复不能复用注册原型");
        // createAndLoad已加载正式Inventory及父配置；此处只读核完整backing，不调用需要world的父默认回调。
        fixed.shape(meta, true);
    }
    @Override public void preflightCarrierRemoval(ForgeGregTechMachines.Definition definition, TileEntity tile) throws IOException {
        GregTechElectrodeCodec.OperationFacts fixed = operations(definition);
        Object meta = GregTechAbi.call(fixed.carrier.meta, tile); fixed.current(definition, meta, tile);
    }
}
