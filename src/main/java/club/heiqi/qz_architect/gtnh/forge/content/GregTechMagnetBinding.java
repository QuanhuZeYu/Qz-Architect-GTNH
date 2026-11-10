package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHatchProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMagnetProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;

/** 单件电磁铁属于Host真实库存；空marker固定所属资格，父Hatch独占背景观察。 */
public final class GregTechMagnetBinding implements GregTechMetaBindings.Binding {
    public static final String TYPE = GregTechMagnetCodec.TYPE;
    private final Object prototype;
    private final GregTechMagnetCodec.SourceFacts source;
    private final GregTechMagnetCodec.InventoryFacts inventory;
    private final GregTechMagnetCodec.OperationFacts operations;
    private final IOException sourceProblem, inventoryProblem, operationProblem;
    public GregTechMagnetBinding() {
        prototype = null; source = null; inventory = null; operations = null;
        sourceProblem = inventoryProblem = operationProblem = GregTechMagnetCodec.gap("磁体舱尚未绑定固定原型");
    }
    private GregTechMagnetBinding(Object prototype) {
        this.prototype = prototype; GregTechMagnetCodec.SourceFacts origin = null; IOException failure = null;
        try { origin = new GregTechMagnetCodec.SourceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError unavailable) { failure = GregTechAbi.expectedGap("磁体舱最小来源事实不可用", unavailable); }
        source = origin; sourceProblem = failure;
        GregTechMagnetCodec.InventoryFacts slots = null;
        if (origin != null) try { slots = new GregTechMagnetCodec.InventoryFacts(origin); }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError unavailable) { failure = GregTechAbi.expectedGap("磁体舱真实库存来源不可用", unavailable); }
        inventory = slots; inventoryProblem = failure;
        GregTechMagnetCodec.OperationFacts normal = null;
        if (slots != null) try { normal = new GregTechMagnetCodec.OperationFacts(slots); }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError unavailable) { failure = GregTechAbi.expectedGap("磁体舱正常操作事实不可用", unavailable); }
        operations = normal; operationProblem = failure;
    }
    public static boolean supported(Object prototype) { return prototype != null && TYPE.equals(prototype.getClass().getName()); }
    @Override public boolean probe(Object prototype) { return supported(prototype); }
    @Override public boolean requiresConfiguration() { return true; }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) {
        return !supported(prototype) ? null : this.prototype == prototype ? this : new GregTechMagnetBinding(prototype);
    }
    private boolean bound(ForgeGregTechMachines.Definition definition) {
        return definition != null && definition.prototype() == prototype && supported(prototype) && definition.profiles.binding(GregTechMagnetProfile.ID) == this;
    }
    private static GregTechMagnetBinding binding(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechMetaBindings.Binding fixed = definition == null ? null : definition.profiles.binding(GregTechMagnetProfile.ID);
        if (!(fixed instanceof GregTechMagnetBinding)) throw GregTechMagnetCodec.gap("磁体舱缺少所属固定Binding");
        return (GregTechMagnetBinding) fixed;
    }
    private GregTechMagnetCodec.SourceFacts source(ForgeGregTechMachines.Definition definition) throws IOException {
        if (!bound(definition)) throw GregTechMagnetCodec.gap("磁体舱不属于本次固定Binding");
        if (source == null) throw sourceProblem;
        source.definition(definition); return source;
    }
    private GregTechMagnetCodec.InventoryFacts inventory(ForgeGregTechMachines.Definition definition) throws IOException {
        source(definition); if (inventory == null) throw inventoryProblem; return inventory;
    }
    private GregTechMagnetCodec.OperationFacts operations(ForgeGregTechMachines.Definition definition) throws IOException {
        inventory(definition); if (operations == null) throw operationProblem; return operations;
    }
    public static boolean matchesAppearance(ForgeGregTechMachines.Definition definition) {
        return definition != null && !definition.pipe && definition.profiles.binding(GregTechMagnetProfile.ID) instanceof GregTechMagnetBinding;
    }
    /** 预览仅核最小来源，库存setter、新机工厂及资源操作的缺口不污染背景。 */
    public static int requireAppearance(ForgeGregTechMachines.Definition definition) throws IOException {
        binding(definition).source(definition); return GregTechMagnetProfile.TIER;
    }
    public static String requiredAppearance(ForgeGregTechMachines.Definition definition) {
        try { requireAppearance(definition); return ""; }
        catch (IOException unavailable) { GregTechAbi.expectedFailure(unavailable); return unavailable.getMessage(); }
    }
    public static boolean parentConfigurationAvailable(ForgeGregTechMachines.Definition definition) {
        return matchesAppearance(definition) && bindingUnchecked(definition).bound(definition);
    }
    private static GregTechMagnetBinding bindingUnchecked(ForgeGregTechMachines.Definition definition) {
        return (GregTechMagnetBinding) definition.profiles.binding(GregTechMagnetProfile.ID);
    }
    /** 父背景读取本机最小身份即可；不提升背景观察为可写配置。 */
    public static void requireHatchShape(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        GregTechMagnetCodec.SourceFacts fixed = binding(definition).source(definition);
        fixed.identity(meta == null ? fixed.prototype : meta);
    }
    public static void nativeAvailable(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        GregTechMagnetBinding fixed = binding(definition);
        fixed.operations(definition).shape(meta == null ? fixed.prototype : meta, meta == null || meta == fixed.prototype);
    }
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) { return bound(definition); }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try {
            // requiredStateProblem由注册声明调用；现场事实必须回到本用途已固定的Entry。
            binding(definition).source(definition);
            String invalid = GregTechMagnetProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechMagnetProfile.ID), state);
            if (!invalid.isEmpty()) return invalid;
            if (!definition.profiles.has(GregTechHatchProfiles.APPEARANCE_ID)) return "磁体舱缺少父Hatch背景观察";
            return GregTechHatchBindings.requiredAppearance(definition, state);
        } catch (IOException unavailable) { GregTechAbi.expectedFailure(unavailable); return unavailable.getMessage(); }
    }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        String invalid = requiredStateProblem(definition, state); if (!invalid.isEmpty()) return invalid;
        try { operations(definition).shape(prototype, true); return ""; }
        catch (IOException unavailable) { GregTechAbi.expectedFailure(unavailable); return unavailable.getMessage(); }
    }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        GregTechMagnetCodec.InventoryFacts fixed = inventory(definition); fixed.layout(meta == null ? prototype : meta); return GregTechMagnetProfile.SLOTS;
    }
    @Override public boolean localFluidSource(ForgeGregTechMachines.Definition definition, String root) { return false; }
    @Override public SemanticValue captureResources(ForgeGregTechMachines.Definition definition, NBTTagCompound raw) throws IOException {
        source(definition); GregTechMagnetCodec.sourceResources(raw); return SemanticValue.properties();
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) throws IOException {
        inventory(definition);
        if (slots != GregTechMagnetProfile.SLOTS) throw GregTechMagnetCodec.gap("磁体舱来源须保持真实单槽布局");
        // 不从Inventory复制出免费profile；完整附件始终由Host捕获和计费。
        GregTechMagnetCodec.sourceResources(raw); return GregTechMagnetProfile.values();
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        String invalid = GregTechMagnetProfile.INSTANCE.validate(values); if (!invalid.isEmpty()) throw GregTechMagnetCodec.gap(invalid);
        operations(definition).shape(meta == null ? prototype : meta, meta == null || meta == prototype);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException { preflight(definition, values, meta); }
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound raw) throws IOException { preflight(definition, values, null); }
    @Override public void preflightLocalInventory(ForgeGregTechMachines.Definition definition, SemanticValue state, World world) throws IOException {
        String invalid = localConfigurationProblem(definition, state); if (!invalid.isEmpty()) throw GregTechMagnetCodec.gap(invalid);
        // 稀疏库存正差归Host；原生accepts只在真实新增边界执行，已满足槽保持原物品。
    }
    @Override public ForgeInventoryConstruction.Access localInventory(final ForgeGregTechMachines.Definition definition, SemanticValue state,
        final TileEntity tile, final Object meta) throws IOException {
        final GregTechMagnetCodec.OperationFacts fixed = operations(definition); fixed.current(definition, meta, tile);
        return GregTechMetaFacts.singleItemAccess(new GregTechMetaFacts.SingleItemSlots() {
            public ItemStack[] current() throws IOException { return fixed.current(definition, meta, tile); }
            public void slot(int slot) { if (slot != 0) throw new IndexOutOfBoundsException("磁体舱只有真实槽0"); }
            public boolean allowed(ItemStack item) throws IOException { return fixed.accepts(meta, item); }
        }, fixed.setter, meta, "磁体舱");
    }
    @Override public void preflightCarrierRemoval(ForgeGregTechMachines.Definition definition, TileEntity tile) throws IOException {
        GregTechMagnetCodec.OperationFacts fixed = operations(definition);
        Object meta = GregTechAbi.call(fixed.carrier.meta, tile); fixed.current(definition, meta, tile);
    }
}
