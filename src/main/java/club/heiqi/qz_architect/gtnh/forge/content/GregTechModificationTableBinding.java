package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechModificationTableProfile;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;
import club.heiqi.qz_architect.platform.forge.content.ForgeInventoryCodec;

/** 单件整甲与正常handler配对；装甲内部部件不成为额外槽或配置收费。 */
public final class GregTechModificationTableBinding implements GregTechMetaBindings.Binding {
    public static final String TYPE = GregTechModificationTableCodec.TYPE;
    private final Object prototype;
    private final GregTechModificationTableCodec.SourceFacts source;
    private final GregTechModificationTableCodec.OperationFacts operations;
    private final String sourceProblem, operationProblem;
    public GregTechModificationTableBinding() {
        prototype = null; source = null; operations = null;
        sourceProblem = operationProblem = "改装台尚未绑定固定原型";
    }
    private GregTechModificationTableBinding(Object prototype) {
        this.prototype = prototype; GregTechModificationTableCodec.SourceFacts facts = null; String failed = "";
        try { facts = new GregTechModificationTableCodec.SourceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError unavailable) { failed = "改装台来源事实不可用：" + GregTechAbi.expectedFailure(unavailable); }
        source = facts; sourceProblem = failed;
        GregTechModificationTableCodec.OperationFacts normal = null; failed = "";
        if (facts != null) try { normal = new GregTechModificationTableCodec.OperationFacts(facts); }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError unavailable) { failed = "改装台正常操作不可用：" + GregTechAbi.expectedFailure(unavailable); }
        operations = normal; operationProblem = failed;
    }
    public static boolean supported(Object prototype) { return prototype != null && TYPE.equals(prototype.getClass().getName()); }
    @Override public boolean requiresConfiguration() { return true; }
    @Override public boolean probe(Object prototype) { return supported(prototype); }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return supported(prototype) ? new GregTechModificationTableBinding(prototype) : null; }
    private GregTechModificationTableCodec.SourceFacts source(ForgeGregTechMachines.Definition definition) throws IOException {
        if (source == null) throw GregTechModificationTableCodec.gap(sourceProblem);
        source.definition(definition);
        if (definition.profiles.binding(GregTechModificationTableProfile.ID) != this) throw GregTechModificationTableCodec.gap("改装台缺少同用途固定binding");
        return source;
    }
    private GregTechModificationTableCodec.OperationFacts normal(ForgeGregTechMachines.Definition definition) throws IOException {
        source(definition); if (operations == null) throw GregTechModificationTableCodec.gap(operationProblem); return operations;
    }
    private static GregTechModificationTableBinding bound(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechMetaBindings.Binding binding = definition == null ? null : definition.profiles.binding(GregTechModificationTableProfile.ID);
        if (!(binding instanceof GregTechModificationTableBinding)) throw GregTechModificationTableCodec.gap("改装台缺少所属资格binding");
        return (GregTechModificationTableBinding) binding;
    }
    public static void requireAppearance(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechModificationTableBinding own = bound(definition); own.source(definition).shape(own.prototype);
    }
    public static String requiredProfiles(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        if (definition == null || !supported(definition.prototype())) return "";
        try {
            GregTechModificationTableBinding own = bound(definition); own.normal(definition).shape(own.prototype);
            if (!definition.profiles.machineConfiguration().available()) return "改装台缺少固定共同机器配置能力";
            return GregTechModificationTableProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechModificationTableProfile.ID), state);
        } catch (IOException unavailable) { return unavailable.getMessage(); }
    }
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) {
        return definition != null && definition.prototype() == prototype && definition.profiles.binding(GregTechModificationTableProfile.ID) == this;
    }
    @Override public boolean permitsLocalDefaultModes(ForgeGregTechMachines.Definition definition, String owner) {
        return supportsLocalConfiguration(definition) && GregTechMetaFacts.COMMON.equals(owner);
    }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) { return requiredProfiles(definition, state); }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        GregTechModificationTableCodec.SourceFacts fixed = source(definition); fixed.shape(meta == null ? prototype : meta);
        return GregTechModificationTableProfile.SLOTS;
    }
    @Override public boolean localFluidSource(ForgeGregTechMachines.Definition definition, String root) { return false; }
    @Override public SemanticValue captureResources(ForgeGregTechMachines.Definition definition, NBTTagCompound raw) throws IOException {
        source(definition).resources(raw); return SemanticValue.properties();
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) throws IOException {
        source(definition).project(raw, physical, slots); return SemanticValue.properties();
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        String invalid = GregTechModificationTableProfile.INSTANCE.validate(values); if (!invalid.isEmpty()) throw GregTechModificationTableCodec.gap(invalid);
        GregTechModificationTableCodec.OperationFacts fixed = normal(definition); fixed.shape(meta == null ? prototype : meta);
        if (meta != null) fixed.preflightItem(fixed.source.current(meta));
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        preflight(definition, values, meta); normal(definition).refresh(meta);
    }
    /** 同TE配置来自fresh保存，现场armor与普通库存共同保留。完整新编码另由write规范化。 */
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {}
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException {
        preflight(definition, values, null); normal(definition).encodeArmor(tag);
    }
    @Override public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException {
        preflight(definition, values, null); // fresh的现场装甲不被蓝图库存提前覆盖。
    }
    @Override public void preflightLocalInventory(ForgeGregTechMachines.Definition definition, SemanticValue state, World world) throws IOException {
        GregTechModificationTableCodec.OperationFacts fixed = normal(definition); SemanticValue inventory = SemanticFields.get(state, "inventory");
        String invalid = GregTechModificationTableProfile.inventoryProblem(inventory); if (!invalid.isEmpty()) throw GregTechModificationTableCodec.gap(invalid);
        if (inventory != null) for (SemanticValue entry : SemanticFields.get(inventory, "items").list()) fixed.preflightItem(ForgeInventoryCodec.stack(SemanticFields.get(entry, "item")));
    }
    @Override public ForgeInventoryConstruction.Access localInventory(final ForgeGregTechMachines.Definition definition, SemanticValue state, final TileEntity tile, final Object meta) throws IOException {
        final GregTechModificationTableCodec.OperationFacts fixed = normal(definition); fixed.live(meta);
        if (fixed.source.carrier.tile(meta) != tile) throw GregTechModificationTableCodec.gap("改装台库存不是目标载体");
        return new ForgeInventoryConstruction.Access() {
            private void slot(int slot) { if (slot != 0) throw new IndexOutOfBoundsException("改装台只有装甲槽零"); }
            private ItemStack current() {
                try {
                    normal(definition).live(meta);
                    if (fixed.source.carrier.tile(meta) != tile) throw GregTechModificationTableCodec.gap("改装台库存载体变化");
                    return fixed.source.current(meta);
                } catch (IOException unavailable) { throw new IllegalStateException("改装台权威库存事实不可用", unavailable); }
            }
            public int size() { current(); return 1; }
            public ItemStack get(int slot) { slot(slot); ItemStack item = current(); return item == null ? null : item.copy(); }
            public boolean accepts(int slot, ItemStack item) {
                slot(slot); current();
                try { return fixed.allowed(item); }
                catch (IOException unavailable) { throw new IllegalStateException("改装台正常物品准入不可用", unavailable); }
            }
            public int limit(int slot, ItemStack item) { slot(slot); current(); return 1; }
            public void set(int slot, ItemStack item) {
                slot(slot); current();
                try { fixed.set(meta, item); current(); }
                catch (IOException unavailable) { throw new IllegalStateException("改装台正常handler写入失败", unavailable); }
            }
        };
    }
}
