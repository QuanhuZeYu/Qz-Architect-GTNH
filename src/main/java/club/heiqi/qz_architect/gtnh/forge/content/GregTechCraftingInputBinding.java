package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCraftingInputProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;

/** 2714/2715本地46槽与2716零槽；样板实物唯一归可选资源owner，代理绝不枚举master资源。 */
public final class GregTechCraftingInputBinding implements GregTechMetaBindings.Binding {
    public static final String MASTER_TYPE = "gregtech.common.tileentities.machines.MTEHatchCraftingInputME", SLAVE_TYPE = "gregtech.common.tileentities.machines.MTEHatchCraftingInputSlave";
    private static final Set<Integer> HIDDEN;
    static { Set<Integer> slots = new LinkedHashSet<>(); for (int slot = 0; slot <= 36; slot++) slots.add(slot); HIDDEN = Collections.unmodifiableSet(slots); }
    private final boolean slave; private final Object prototype;
    private final GregTechCraftingInputCodec.SourceFacts source; private final GregTechCraftingInputCodec.OperationFacts operations;
    private final String sourceProblem, operationProblem;
    public GregTechCraftingInputBinding(boolean slave) { this.slave = slave; prototype = null; source = null; operations = null; sourceProblem = operationProblem = "ME合成输入尚未绑定固定原型"; }
    private GregTechCraftingInputBinding(boolean slave, Object prototype) {
        this.slave = slave; this.prototype = prototype; GregTechCraftingInputCodec.SourceFacts captured = null; String decode = "";
        try { captured = new GregTechCraftingInputCodec.SourceFacts(prototype, slave); }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError unavailable) { decode = "ME合成输入来源ABI不可用：" + GregTechAbi.expectedFailure(unavailable); }
        source = captured; sourceProblem = decode; GregTechCraftingInputCodec.OperationFacts installed = null; String problem = "";
        if (captured != null) try { installed = new GregTechCraftingInputCodec.OperationFacts(captured); }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError unavailable) { problem = "ME合成输入normal操作ABI不可用：" + GregTechAbi.expectedFailure(unavailable); }
        else problem = decode; operations = installed; operationProblem = problem;
    }
    public static boolean supported(Object prototype, boolean slave) { return prototype != null && (slave ? SLAVE_TYPE : MASTER_TYPE).equals(prototype.getClass().getName()); }
    private GregTechCraftingInputProfile profile() { return slave ? GregTechCraftingInputProfile.SLAVE : GregTechCraftingInputProfile.MASTER; }
    /** phase0仅装主体和反序配置；原完整目标留在Host恢复token，phase1再正常建立持久关系。 */
    public static SemanticValue restorationState(ForgeGregTechMachines.Definition definition, SemanticValue state, int phase) throws IOException {
        GregTechCraftingInputBinding binding = slaveBinding(definition);
        if (binding == null || phase != 0) return state;
        SemanticValue value = GregTechMetaProfiles.values(state, GregTechCraftingInputProfile.SLAVE_ID);
        binding.preflight(definition, value, null);
        if (!SemanticFields.flag(value, "linked")) return state;
        SemanticValue deferred = GregTechCraftingInputCodec.slave(SemanticFields.flag(value, "reverse_recipes"), false, SemanticValue.list(Collections.emptyList()));
        return SemanticFields.with(state, "profiles", SemanticFields.with(SemanticFields.get(state, "profiles"),
            GregTechCraftingInputProfile.SLAVE_ID, deferred));
    }
    /** 普通新装在首次放置前核唯一现有Master；创造仅在phase1调用，查询不强载区块。 */
    public static void preflightPlacement(ForgeGregTechMachines.Definition definition, SemanticValue state, World world,
        int x, int y, int z, EntityPlayer actor) throws IOException {
        GregTechCraftingInputBinding binding = slaveBinding(definition);
        if (binding == null) return;
        SemanticValue value = GregTechMetaProfiles.values(state, GregTechCraftingInputProfile.SLAVE_ID);
        binding.preflight(definition, value, null);
        if (!SemanticFields.flag(value, "linked")) return;
        GregTechActors.require(world, actor);
        binding.operations(definition).target(world, x, y, z, value);
    }
    private static GregTechCraftingInputBinding slaveBinding(ForgeGregTechMachines.Definition definition) {
        GregTechMetaBindings.Binding binding = definition == null ? null : definition.profiles.binding(GregTechCraftingInputProfile.SLAVE_ID);
        return binding instanceof GregTechCraftingInputBinding && ((GregTechCraftingInputBinding) binding).slave
            ? (GregTechCraftingInputBinding) binding : null;
    }
    @Override public boolean probe(Object prototype) { return supported(prototype, slave); }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return probe(prototype) ? new GregTechCraftingInputBinding(slave, prototype) : null; }
    @Override public GregTechMetaBindings.Binding bindRequiredEntry(Object prototype, GregTechMetaBindings.Binding operation) {
        // 来源声明与操作各自固定；同一原型和分型可复用，否则保留独立的必需来源事实。
        return operation instanceof GregTechCraftingInputBinding
            && ((GregTechCraftingInputBinding) operation).prototype == prototype
            && ((GregTechCraftingInputBinding) operation).slave == slave ? operation : bindEntry(prototype);
    }
    private GregTechCraftingInputCodec.SourceFacts source(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechCraftingInputCodec.sourceSlots(definition, prototype, this, slave); if (source == null) throw GregTechCraftingInputCodec.gap(sourceProblem); source.definition(definition); return source;
    }
    private GregTechCraftingInputCodec.OperationFacts operations(ForgeGregTechMachines.Definition definition) throws IOException { source(definition); if (operations == null) throw GregTechCraftingInputCodec.gap(operationProblem); return operations; }
    GregTechCraftingInputResources resources(ForgeGregTechMachines.Definition definition) throws IOException { return slave ? null : new GregTechCraftingInputResources(this, definition, source(definition), operations(definition)); }
    @Override public GregTechResourceOperations resourceOperations(ForgeGregTechMachines.Definition definition) throws IOException { return resources(definition); }
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) { return definition != null && definition.prototype() == prototype && definition.profiles.binding(profile().id()) == this; }
    @Override public boolean permitsLocalDefaultModes(ForgeGregTechMachines.Definition definition, String owner) { return supportsLocalConfiguration(definition) && GregTechCraftingInputCodec.INPUT.equals(owner); }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try {
            operations(definition); SemanticValue value = GregTechMetaProfiles.values(state, profile().id()); String invalid = profile().validate(value, state); if (!invalid.isEmpty()) return invalid;
            SemanticValue inventory = SemanticFields.get(state, "inventory");
            if (inventory != null) {
                if (SemanticFields.integer(inventory, "slots", -1) != (slave ? 0 : 46)) return "ME合成输入普通库存须保持固定原生槽号";
                SemanticValue items = SemanticFields.get(inventory, "items"); if (items == null || items.type != SemanticValue.Type.LIST) return "ME合成输入普通库存缺items";
                for (SemanticValue entry : items.list()) { int slot = SemanticFields.integer(entry, "slot", -1); if (slave || slot < 37 || slot > 45) return "ME合成输入普通库存只受理manual37..45，样板由唯一owner付料"; }
            }
            if (!slave) resources(definition).require(GregTechCraftingInputProfile.resource(state)); return "";
        } catch (IOException unavailable) { return unavailable.getMessage(); }
    }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        int count = GregTechCraftingInputCodec.sourceSlots(definition, prototype, this, slave); if (meta != null) source(definition).shape(meta); return count;
    }
    @Override public boolean localFluidSource(ForgeGregTechMachines.Definition definition, String root) { return false; }
    @Override public Set<Integer> hiddenInventorySlots(ForgeGregTechMachines.Definition definition) { return slave ? Collections.emptySet() : HIDDEN; }
    @Override public Set<Integer> ownedInventorySlots(ForgeGregTechMachines.Definition definition, SemanticValue resources) throws IOException { String invalid = profile().resourceProblem(resources); if (!invalid.isEmpty()) throw GregTechCraftingInputCodec.gap(invalid); return slave ? Collections.emptySet() : HIDDEN; }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) throws IOException {
        if (slots != GregTechCraftingInputCodec.sourceSlots(definition, prototype, this, slave)) throw GregTechCraftingInputCodec.gap("ME合成输入捕获槽数不符"); return GregTechCraftingInputCodec.capture(slave, raw, physical);
    }
    @Override public SemanticValue captureResources(ForgeGregTechMachines.Definition definition, NBTTagCompound raw) throws IOException {
        GregTechCraftingInputCodec.sourceSlots(definition, prototype, this, slave); return slave ? SemanticValue.properties() : SemanticValue.properties(SemanticValue.property(GregTechCraftingInputProfile.RESOURCE, GregTechCraftingInputResources.capture(raw)));
    }
    @Override public SemanticValue captureLiveResources(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        return slave ? SemanticValue.properties() : SemanticValue.properties(SemanticValue.property(GregTechCraftingInputProfile.RESOURCE, new GregTechCraftingInputResources(this, definition, source(definition), operations).observe(meta)));
    }
    @Override public void preflightResources(ForgeGregTechMachines.Definition definition, SemanticValue resources) throws IOException { if (!slave) resources(definition).require(SemanticFields.get(resources, GregTechCraftingInputProfile.RESOURCE)); }
    @Override public void preflightLocalInventory(ForgeGregTechMachines.Definition definition, SemanticValue state, World world) throws IOException { if (!slave) resources(definition).targetWorld(state, world); }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        String invalid = profile().validate(value); if (!invalid.isEmpty()) throw GregTechCraftingInputCodec.gap(invalid); operations(definition);
        if (meta != null) {
            GregTechCraftingInputCodec.SourceFacts fixed = source(definition); TileEntity tile = fixed.live(definition, meta);
            if (slave) {
                if (!SemanticFields.flag(value, "linked") && SemanticFields.flag(fixed.configuration(definition, meta), "linked"))
                    throw GregTechCraftingInputCodec.gap("Slave已有现场链接，未链接目标不能暗清关系");
                operations(definition).target(tile.getWorldObj(), tile.xCoord, tile.yCoord, tile.zCoord, value);
            }
        }
    }
    @Override public void preflightActor(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta, EntityPlayer actor) throws IOException {
        preflight(definition, value, meta);
        if (slave && meta != null) GregTechActors.require(source(definition).live(definition, meta).getWorldObj(), actor);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException { apply(definition, value, meta, null); }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta, EntityPlayer actor) throws IOException { preflight(definition, value, meta); operations(definition).apply(definition, meta, value, actor); }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue value) throws IOException { return source(definition).configuration(definition, meta); }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {
        if (slave) {
            tag.removeTag("reverseRecipes");
            tag.removeTag("recipeOrder");
        } else {
            for (String key : GregTechCraftingInputCodec.MASTER_CONFIG) tag.removeTag(key);
        }
    }
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        preflight(definition, value, null);
        if (slave) {
            if (tag.hasKey("master")) throw GregTechCraftingInputCodec.gap("Slave新机编码不能包含来源绝对关系，链接由正常入口建立");
            GregTechCraftingInputCodec.writeOrder(tag, value);
            return;
        }
        tag.setBoolean("additionalConnection", SemanticFields.flag(value, "all_sides")); tag.setBoolean("disablePatternOptimization", SemanticFields.flag(value, "optimization_disabled")); tag.setBoolean("showPattern", SemanticFields.flag(value, "show_pattern"));
        tag.setBoolean("disableSort", SemanticFields.flag(value, "sort_disabled")); tag.setBoolean("disableFilter", SemanticFields.flag(value, "filter_disabled")); tag.setBoolean("disableLimited", SemanticFields.flag(value, "one_stack_disabled"));
        if (SemanticFields.flag(value, "named")) tag.setString("customName", SemanticFields.text(value, "name"));
    }
    @Override public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        if (!slave) { write(definition, value, tag); return; }
        preflight(definition, value, null);
        if (!SemanticFields.flag(value, "linked") && tag.hasKey("master")) throw GregTechCraftingInputCodec.gap("Slave未链接目标不能清已有现场关系");
        // fresh关系根保持现场原值；新目标关系只在挂载后经正常入口建立，零槽代理不碰Master资源。
        GregTechCraftingInputCodec.writeOrder(tag, value);
    }
    @Override public void writeResources(ForgeGregTechMachines.Definition definition, SemanticValue resources, NBTTagCompound tag) throws IOException { if (!slave) resources(definition).writeTag(SemanticFields.get(resources, GregTechCraftingInputProfile.RESOURCE), tag); }
    @Override public ForgeInventoryConstruction.Access localInventory(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta) throws IOException {
        GregTechCraftingInputCodec.SourceFacts fixed = source(definition); fixed.live(definition, meta);
        return new ForgeInventoryConstruction.Access() {
            private ItemStack[] slots() { try { return fixed.shape(meta); } catch (IOException failure) { throw new IllegalStateException("ME手动槽固定事实变化", failure); } }
            private void index(int slot) { if (slave || slot < 37 || slot > 45) throw new IndexOutOfBoundsException("ME本机手动槽仅37..45"); }
            public int size() { return fixed.slots; }
            public ItemStack get(int slot) { index(slot); ItemStack stack = slots()[slot]; return stack == null ? null : stack.copy(); }
            public boolean accepts(int slot, ItemStack stack) { index(slot); slots(); return stack != null && stack.stackSize == 1 && ((IInventory) meta).isItemValidForSlot(slot, stack.copy()); }
            public int limit(int slot, ItemStack stack) { index(slot); return 1; }
            public void set(int slot, ItemStack stack) { if (!accepts(slot, stack)) throw new IllegalArgumentException("ME手动槽拒绝超量实物"); ((IInventory) meta).setInventorySlotContents(slot, stack.copy()); if (!ItemStack.areItemStacksEqual(stack, slots()[slot])) throw new IllegalStateException("ME手动槽完整实物写后读回不符"); tile.markDirty(); }
        };
    }
}
