package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHatchProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechSolidifierProfile;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;

/** 每个注册原型各持有 final Facts；模具零材料，真实物品沿 Host commoninventory。 */
public final class GregTechSolidifierBinding implements GregTechMetaBindings.Binding {
    public static final String TYPE = "gtPlusPlus.xmod.gregtech.api.metatileentity.implementations.MTEHatchSolidifier";
    private static final Set<Integer> HIDDEN = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(2, 3)));
    private final Object prototype;
    private final GregTechSolidifierCodec.SourceFacts source;
    private final GregTechSolidifierCodec.Facts facts;
    private final IOException sourceProblem, problem;
    public GregTechSolidifierBinding() { prototype = null; source = null; facts = null; sourceProblem = problem = GregTechSolidifierCodec.gap("凝固仓尚未绑定固定原型"); }
    private GregTechSolidifierBinding(Object prototype) {
        this.prototype = prototype; GregTechSolidifierCodec.SourceFacts origin = null; IOException failure = null;
        try { origin = new GregTechSolidifierCodec.SourceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError unavailable) { failure = GregTechAbi.expectedGap("凝固仓来源事实不可用", unavailable); }
        source = origin; sourceProblem = failure; GregTechSolidifierCodec.Facts fixed = null;
        if (origin != null) try { fixed = new GregTechSolidifierCodec.Facts(origin); }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError unavailable) { failure = GregTechAbi.expectedGap("凝固仓固定操作事实不可用", unavailable); }
        facts = fixed; problem = failure;
    }
    public static boolean supported(Object prototype) { return prototype != null && TYPE.equals(prototype.getClass().getName()); }
    @Override public boolean probe(Object prototype) { return supported(prototype); }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) {
        if (!supported(prototype)) return null;
        if (this.prototype == prototype) return this;
        return new GregTechSolidifierBinding(prototype);
    }
    private GregTechSolidifierCodec.SourceFacts source(ForgeGregTechMachines.Definition definition) throws IOException {
        if (!supportsLocalConfiguration(definition)) throw GregTechSolidifierCodec.gap("凝固仓来源不属本次固定 Binding");
        if (source == null) throw sourceProblem;
        source.definition(definition); return source;
    }
    public static boolean matchesAppearance(ForgeGregTechMachines.Definition definition) {
        return definition != null && !definition.pipe && definition.profiles.binding(GregTechSolidifierProfile.ID) instanceof GregTechSolidifierBinding;
    }
    public static int requireAppearance(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechMetaBindings.Binding binding = definition == null ? null : definition.profiles.binding(GregTechSolidifierProfile.ID);
        if (!(binding instanceof GregTechSolidifierBinding)) throw GregTechSolidifierCodec.gap("凝固仓缺少所属固定 Binding");
        return ((GregTechSolidifierBinding) binding).source(definition).tierValue;
    }
    private GregTechSolidifierCodec.Facts require(ForgeGregTechMachines.Definition definition) throws IOException {
        source(definition);
        if (facts == null) throw problem;
        facts.definition(definition); return facts;
    }
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) {
        return definition != null && definition.prototype() == prototype && definition.profiles.binding(GregTechSolidifierProfile.ID) == this;
    }
    @Override public boolean permitsLocalDefaultModes(ForgeGregTechMachines.Definition definition, String owner) {
        return supportsLocalConfiguration(definition) && GregTechSolidifierCodec.INPUT.equals(owner);
    }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try {
            GregTechSolidifierCodec.Facts fixed = require(definition);
            String invalid = GregTechSolidifierProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechSolidifierProfile.ID));
            if (!invalid.isEmpty()) return invalid;
            invalid = GregTechSolidifierProfile.inventoryProblem(SemanticFields.get(state, "inventory"), fixed.placedSlots);
            if (!invalid.isEmpty()) return invalid;
            if (!definition.profiles.has(GregTechHatchProfiles.FLUID_INPUT_ID) || definition.fluidTank == null
                || GregTechMetaProfiles.values(state, GregTechHatchProfiles.FLUID_INPUT_ID) == null) return "凝固仓缺少既有标准输入配置或唯一单槽流体 owner";
            if (!definition.profiles.has(GregTechMetaProfiles.CIRCUIT) || GregTechMetaProfiles.values(state, GregTechMetaProfiles.CIRCUIT) == null
                || definition.circuitSlot != GregTechSolidifierProfile.CIRCUIT_SLOT) return "凝固仓缺少原生槽3配置电路合同";
            return "";
        } catch (IOException unavailable) { return unavailable.getMessage(); }
    }
    /** 唯一标准 Tank 可复用本族固定现场形状，不另建资源 owner。 */
    public static void nativeAvailable(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        nativeAvailable(definition.profiles, definition.prototype(), meta);
        ((GregTechSolidifierBinding) definition.profiles.binding(GregTechSolidifierProfile.ID)).require(definition);
    }
    /** Tank 已持有 Snapshot/prototype，直接沿原固定快照重核，不向 Definition 增加字段。 */
    public static void nativeAvailable(GregTechMetaBindings.Snapshot profiles, Object prototype, Object meta) throws IOException {
        GregTechMetaBindings.Binding binding = profiles.binding(GregTechSolidifierProfile.ID);
        if (!(binding instanceof GregTechSolidifierBinding)) throw GregTechSolidifierCodec.gap("凝固仓缺少所属固定 Binding");
        GregTechSolidifierBinding fixed = (GregTechSolidifierBinding) binding;
        if (fixed.prototype != prototype) throw GregTechSolidifierCodec.gap("凝固仓固定原型不符");
        if (fixed.facts == null) throw fixed.problem;
        fixed.facts.shape(meta, meta == prototype);
    }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        // decoder 只依 exact 注册身份；setter/选择器 ABI 缺口仍保留全部已知真实库存。
        int slots = source(definition).placedSlots;
        if (meta != null && facts != null) facts.shape(meta, true);
        return slots;
    }
    @Override public Set<Integer> hiddenInventorySlots(ForgeGregTechMachines.Definition definition) { return HIDDEN; }
    @Override public boolean localFluidSource(ForgeGregTechMachines.Definition definition, String root) { return "mFluid".equals(root); }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound source, NBTTagCompound physical, int slots) throws IOException {
        if (slots != source(definition).placedSlots) throw GregTechSolidifierCodec.gap("凝固仓来源未使用正常放置槽形状");
        SemanticValue value = GregTechSolidifierCodec.capture(source, slots);
        require(definition).stack(SemanticFields.get(value, "mold"));
        return value;
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        String invalid = GregTechSolidifierProfile.INSTANCE.validate(value);
        if (!invalid.isEmpty()) throw GregTechSolidifierCodec.gap(invalid);
        GregTechSolidifierCodec.Facts fixed = require(definition); fixed.stack(SemanticFields.get(value, "mold"));
        fixed.shape(meta == null ? prototype : meta, meta == null);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        preflight(definition, value, meta); require(definition).apply(meta, SemanticFields.get(value, "mold"));
    }
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        preflight(definition, value, null); GregTechSolidifierCodec.write(SemanticFields.get(value, "mold"), tag);
    }
    @Override public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        // 同 TE 保持 fresh 模板，交 apply 执行正常 setMold；新 TE 由 write 编码。
        preflight(definition, value, null);
    }
    @Override public void preflightLocalInventory(ForgeGregTechMachines.Definition definition, SemanticValue state, net.minecraft.world.World world) throws IOException {
        String invalid = localConfigurationProblem(definition, state);
        if (!invalid.isEmpty()) throw GregTechSolidifierCodec.gap(invalid);
    }
    @Override public ForgeInventoryConstruction.Access localInventory(final ForgeGregTechMachines.Definition definition, SemanticValue state, final TileEntity tile, final Object meta) throws IOException {
        final GregTechSolidifierCodec.Facts fixed = require(definition); fixed.shape(meta, false);
        if (GregTechAbi.call(fixed.base, meta) != tile) throw GregTechSolidifierCodec.gap("凝固仓 commoninventory 载体不是目标 TE");
        return new ForgeInventoryConstruction.Access() {
            private ItemStack[] slots() {
                try { fixed.definition(definition); return fixed.shape(meta, false); }
                catch (IOException failure) { throw new IllegalStateException("凝固仓固定库存事实变化", failure); }
            }
            private void slot(int slot) { if (slot < 0 || slot >= fixed.placedSlots) throw new IndexOutOfBoundsException("凝固仓槽号越界"); }
            public int size() { slots(); return fixed.placedSlots; }
            public ItemStack get(int slot) {
                slot(slot); ItemStack[] local = slots();
                if (HIDDEN.contains(slot)) return null;
                ItemStack stack = local[slot]; return stack == null ? null : stack.copy();
            }
            public boolean accepts(int slot, ItemStack stack) {
                slot(slot); slots(); return slot <= 1 && stack != null && ((IInventory) meta).isItemValidForSlot(slot, stack);
            }
            public int limit(int slot, ItemStack stack) {
                slot(slot); slots(); return slot <= 1 ? stack == null ? ((IInventory) meta).getInventoryStackLimit()
                    : Math.min(((IInventory) meta).getInventoryStackLimit(), stack.getMaxStackSize()) : 0;
            }
            public void set(int slot, ItemStack stack) {
                slot(slot); slots();
                if (slot > 1 || stack != null && (!accepts(slot, stack) || stack.stackSize < 1 || stack.stackSize > limit(slot, stack)))
                    throw new IllegalArgumentException("凝固仓 commoninventory 仅写正常真实容器槽0、1");
                ItemStack expected = stack == null ? null : stack.copy();
                ((IInventory) meta).setInventorySlotContents(slot, expected == null ? null : expected.copy());
                if (!ItemStack.areItemStacksEqual(expected, slots()[slot])) throw new IllegalStateException("凝固仓真实槽 setter 未完整保留物品键和数量");
            }
            public void dirty() { slots(); ((IInventory) meta).markDirty(); }
        };
    }
}
