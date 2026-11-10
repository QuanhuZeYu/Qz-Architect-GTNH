package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechVoidProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeInventoryCodec;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.InventoryCapture;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;

/** 两种虚空仓只恢复初始态与玩家过滤；ghost不进入实物库存或流体供给。 */
public final class GregTechVoidBinding implements GregTechMetaBindings.Binding {
    public static final String FLUID = "gregtech.api.metatileentity.implementations.MTEHatchVoid", ITEM = "gregtech.api.metatileentity.implementations.MTEHatchVoidBus";
    private final Object prototype;
    private final AppearanceFacts appearance;
    private final GregTechMetaFacts.Registry registry;
    private final GregTechMetaFacts.Carrier carrier;
    private final Method inventory, metadata, copy, paste;
    private final int slots, baseMetadata;
    private final Set<Integer> hidden;
    private final Throwable failure;
    public GregTechVoidBinding() { appearance = null; prototype = null; registry = null; carrier = null; inventory = metadata = copy = paste = null; slots = baseMetadata = 0; hidden = hidden(slots); failure = null; }
    private GregTechVoidBinding(Object prototype, AppearanceFacts appearance, Throwable failure) { this.appearance = appearance; this.prototype = prototype; this.failure = failure; registry = null; carrier = null; inventory = metadata = copy = paste = null; slots = ITEM.equals(prototype.getClass().getName()) ? 4 : 1; hidden = hidden(slots); baseMetadata = 0; }
    private GregTechVoidBinding(AppearanceFacts appearance) throws ReflectiveOperationException, IOException {
        this.appearance = appearance; this.prototype = appearance.prototype; Object prototype = appearance.prototype; failure = null; Class<?> type = prototype.getClass(); boolean item = ITEM.equals(type.getName()); slots = item ? 4 : 1; hidden = hidden(slots);
        registry = appearance.registered;
        carrier = GregTechMetaFacts.carrier(type);
        inventory = method(type, "getRealInventory", GregTechMetaFacts.COMMON, ItemStack[].class);
        metadata = method(type, "getTileEntityBaseType", "gregtech.api.metatileentity.implementations.MTETieredMachineBlock", byte.class);
        baseMetadata = appearance.metadata;
        copy = item ? method(type, "getCopiedData", ITEM, NBTTagCompound.class, EntityPlayer.class) : null;
        paste = item ? method(type, "pasteCopiedData", ITEM, boolean.class, EntityPlayer.class, NBTTagCompound.class) : null;
        shape(prototype);
    }
    public static boolean supported(Object prototype) { return prototype != null && (FLUID.equals(prototype.getClass().getName()) || ITEM.equals(prototype.getClass().getName())); }
    public boolean probe(Object prototype) { return supported(prototype); }
    public GregTechMetaBindings.Binding bindEntry(Object prototype) {
        if (!supported(prototype)) return null;
        AppearanceFacts fixed = null;
        try { fixed = new AppearanceFacts(prototype); return new GregTechVoidBinding(fixed); }
        catch (ReflectiveOperationException | IOException | LinkageError failure) { return new GregTechVoidBinding(prototype, fixed, GregTechAbi.expectedFailure(failure)); }
    }
    private static final class AppearanceFacts extends GregTechHatchBindings.AppearanceFacts {
        AppearanceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            super(prototype); boolean item = ITEM.equals(type.getName());
            if (id != (item ? 12110 : 12109) || !(item ? "hatch.void_bus.tier.00" : "hatch.void.tier.00").equals(canonical)) throw new ForgeBlockContent.HostEncodingGap("虚空仓不属已核双型");
        }
    }
    public static int requireAppearance(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechMetaBindings.Binding binding = definition.profiles.binding(GregTechVoidProfile.ID);
        if (!(binding instanceof GregTechVoidBinding)) throw new ForgeBlockContent.HostEncodingGap("虚空仓外观缺少所属 Binding");
        GregTechVoidBinding own = (GregTechVoidBinding) binding;
        if (own.appearance == null) throw GregTechAbi.expectedGap("虚空仓外观来源不可用", own.failure);
        own.appearance.definition(definition); return own.appearance.tierValue;
    }
    private void definition(ForgeGregTechMachines.Definition definition) throws IOException {
        if (registry == null) throw GregTechAbi.expectedGap("虚空仓配置ABI不可用", failure);
        registry.published("虚空仓");
        if (definition.prototype() != prototype || definition.id != registry.id || definition.profiles.binding(GregTechVoidProfile.ID) != this) throw new ForgeBlockContent.HostEncodingGap("虚空仓不属于固定用途");
    }
    private ItemStack[] shape(Object meta) throws IOException {
        if (meta == null || meta.getClass() != prototype.getClass() || ((Number) call(metadata, meta)).intValue() != baseMetadata) throw new ForgeBlockContent.HostEncodingGap("虚空仓本体变化");
        ItemStack[] items = (ItemStack[]) call(inventory, meta); if (items == null || items.length != slots) throw new ForgeBlockContent.HostEncodingGap("虚空仓原生ghost布局变化"); return items;
    }
    public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) { return true; }
    public void preflightActor(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta, EntityPlayer actor) throws IOException {
        preflight(definition, values, meta);
        if (slots == 4) {
            net.minecraft.world.World world = actor == null ? null : actor.worldObj;
            if (meta != null) world = ((TileEntity) carrier.tile(meta)).getWorldObj();
            GregTechActors.require(world, actor);
        }
    }
    public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException { definition(definition); if (meta != null) shape(meta); return slots; }
    private static Set<Integer> hidden(int slots) { Set<Integer> result = new HashSet<>(); for (int slot = 0; slot < slots; slot++) result.add(slot); return Collections.unmodifiableSet(result); }
    public Set<Integer> hiddenInventorySlots(ForgeGregTechMachines.Definition definition) { return hidden; }
    public boolean localFluidSource(ForgeGregTechMachines.Definition definition, String root) { return false; }
    private SemanticValue value(List<SemanticValue> filters) { return SemanticValue.properties(SemanticValue.property("kind", SemanticValue.text(slots == 4 ? "item" : "fluid")), SemanticValue.property("filters", SemanticValue.list(filters))); }
    private void readList(List<SemanticValue> filters, NBTTagList items, String key) throws IOException {
        for (int at = 0; at < items.tagCount(); at++) {
            NBTTagCompound raw = (NBTTagCompound) items.getCompoundTagAt(at).copy(); int slot = "IntSlot".equals(key) ? raw.getInteger(key) : raw.getByte(key);
            if (slot < 0 || slot >= slots) throw new ForgeBlockContent.HostEncodingGap("虚空总线ghost槽越界"); raw.removeTag(key);
            SemanticValue item = InventoryCapture.item(raw, true); if (item == null) throw new ForgeBlockContent.HostEncodingGap("虚空总线ghost物品无法命名");
            filters.set(slot, SemanticFields.without(item, "source"));
        }
    }
    // 原load先还原Common.Inventory，再以lockedItems兼容根覆盖相应槽；不从运行历史推导过滤器。
    public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound source, NBTTagCompound physical, int ignored) throws IOException {
        definition(definition); List<SemanticValue> filters = new ArrayList<>();
        if (slots == 4) { filters.addAll(Collections.nCopies(4, SemanticValue.properties())); readList(filters, source.getTagList("Inventory", 10), "IntSlot"); readList(filters, source.getTagList("lockedItems", 10), "Slot"); }
        SemanticValue result = value(filters); preflight(definition, result, null); return result;
    }
    public SemanticValue read(ForgeGregTechMachines.Definition definition, NBTTagCompound source, Object meta) throws IOException {
        definition(definition); shape(meta); if (slots == 1) return value(Collections.emptyList());
        NBTTagCompound copied = (NBTTagCompound) call(copy, meta, (Object) null); List<SemanticValue> filters = new ArrayList<>(Collections.nCopies(4, SemanticValue.properties())); readList(filters, copied.getTagList("lockedItems", 10), "Slot"); return value(filters);
    }
    private NBTTagList encode(SemanticValue values) throws IOException {
        NBTTagList result = new NBTTagList(); List<SemanticValue> filters = SemanticFields.get(values, "filters").list();
        for (int slot = 0; slot < filters.size(); slot++) if (!filters.get(slot).propertyValues().isEmpty()) { ItemStack item = ForgeInventoryCodec.stack(filters.get(slot)); if (item == null) throw new ForgeBlockContent.HostEncodingGap("虚空总线ghost物品不可用"); NBTTagCompound raw = item.writeToNBT(new NBTTagCompound()); raw.setByte("Slot", (byte) slot); result.appendTag(raw); }
        return result;
    }
    public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        definition(definition); String problem = GregTechVoidProfile.INSTANCE.validate(values); if (!problem.isEmpty()) throw new ForgeBlockContent.HostEncodingGap(problem);
        if (!(slots == 4 ? "item" : "fluid").equals(SemanticFields.text(values, "kind"))) throw new ForgeBlockContent.HostEncodingGap("虚空仓型号不符"); encode(values); if (meta != null) shape(meta);
    }
    public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try { preflight(definition, GregTechMetaProfiles.values(state, GregTechVoidProfile.ID), null); return GregTechHatchBindings.requiredAppearance(definition, state); } catch (IOException failure) { return failure.getMessage(); }
    }
    public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException { if (slots == 4) throw new ForgeBlockContent.HostEncodingGap("虚空总线配置需要真实操作者"); preflight(definition, values, meta); }
    public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta, EntityPlayer actor) throws IOException {
        preflight(definition, values, meta); carrier.live(meta, registry.id, baseMetadata, false, "虚空仓"); TileEntity tile = (TileEntity) carrier.tile(meta);
        if (slots == 4) { GregTechActors.require(tile.getWorldObj(), actor); NBTTagCompound data = new NBTTagCompound(); data.setString("type", "voidBusFilter"); data.setTag("lockedItems", encode(values)); if (!Boolean.TRUE.equals(call(paste, meta, actor, data))) throw new ForgeBlockContent.HostEncodingGap("虚空总线过滤配置未受理"); }
        if (!values.equals(read(definition, new NBTTagCompound(), meta))) throw new ForgeBlockContent.HostEncodingGap("虚空仓配置写后读回不符"); tile.markDirty();
    }
    public void write(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException { preflight(definition, values, null); if (slots == 4) tag.setTag("lockedItems", encode(values)); }
    public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException { preflight(definition, values, null); }
    public ForgeInventoryConstruction.Access localInventory(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta) throws IOException {
        definition(definition); shape(meta);
        return new ForgeInventoryConstruction.Access() {
            public int size() { return slots; }
            public ItemStack get(int slot) { return null; }
            public boolean accepts(int slot, ItemStack item) { return false; }
            public int limit(int slot, ItemStack item) { return 0; }
            public void set(int slot, ItemStack item) { throw new IllegalArgumentException("虚空仓不接受实物库存恢复"); }
        };
    }
}
