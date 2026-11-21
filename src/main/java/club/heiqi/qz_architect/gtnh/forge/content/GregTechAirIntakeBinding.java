package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.util.Collections;
import java.util.Set;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidStack;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAirIntakeProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHatchProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 精确进气族只承担固有布局和正常资格；过滤配置、普通库存付料、singleTank资源仍沿既有owner。 */
public final class GregTechAirIntakeBinding implements GregTechMetaBindings.Binding {
    private final Object prototype; private final GregTechAirIntakeCodec.SourceFacts source; private final GregTechAirIntakeCodec.OperationFacts operations;
    private final ForgeBlockContent.HostEncodingGap sourceProblem, operationProblem;
    public GregTechAirIntakeBinding() { prototype = null; source = null; operations = null; sourceProblem = operationProblem = GregTechAirIntakeCodec.gap("进气仓尚未绑定固定原型"); }
    private GregTechAirIntakeBinding(Object prototype) {
        this.prototype = prototype; GregTechAirIntakeCodec.SourceFacts captured = null; ForgeBlockContent.HostEncodingGap captureProblem = null;
        try { captured = new GregTechAirIntakeCodec.SourceFacts(prototype); } catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError failure) { captureProblem = GregTechAbi.expectedGap("进气仓来源事实不可用", failure); }
        source = captured; sourceProblem = captureProblem; GregTechAirIntakeCodec.OperationFacts normal = null; ForgeBlockContent.HostEncodingGap normalProblem = captureProblem;
        if (captured != null) try { normal = new GregTechAirIntakeCodec.OperationFacts(captured); normalProblem = null; } catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError failure) { normalProblem = GregTechAbi.expectedGap("进气仓正常操作事实不可用", failure); }
        operations = normal; operationProblem = normalProblem;
    }
    static boolean supportedType(String name) { return GregTechAirIntakeCodec.AIR.equals(name) || GregTechAirIntakeCodec.EXTREME.equals(name) || GregTechAirIntakeCodec.ATMOSPHERE.equals(name) || GregTechAirIntakeCodec.RESERVOIR.equals(name); }
    public static boolean supported(Object prototype) { return prototype != null && supportedType(prototype.getClass().getName()); }
    @Override public boolean probe(Object prototype) { return supported(prototype); }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return supported(prototype) ? new GregTechAirIntakeBinding(prototype) : null; }
    private GregTechAirIntakeCodec.SourceFacts source(ForgeGregTechMachines.Definition definition) throws IOException {
        if (source == null) throw sourceProblem; source.definition(definition);
        if (definition.profiles.binding(GregTechAirIntakeProfile.ID) != this) throw GregTechAirIntakeCodec.gap("进气仓不属于当前所属marker binding"); return source;
    }
    private GregTechAirIntakeCodec.OperationFacts require(ForgeGregTechMachines.Definition definition) throws IOException {
        source(definition); if (operations == null) throw operationProblem; operations.definition(definition); operations.shape(prototype, true); return operations;
    }
    private static GregTechAirIntakeBinding bound(GregTechMetaBindings.Snapshot profiles, Object prototype) throws IOException {
        GregTechMetaBindings.Binding binding = profiles.binding(GregTechAirIntakeProfile.ID);
        if (!(binding instanceof GregTechAirIntakeBinding) || ((GregTechAirIntakeBinding) binding).prototype != prototype) throw GregTechAirIntakeCodec.gap("进气仓缺少同用途所属固定binding");
        GregTechAirIntakeBinding own = (GregTechAirIntakeBinding) binding;
        if (own.source == null) throw own.sourceProblem; own.source.published(); return own;
    }
    public static void requireHatchShape(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        GregTechAirIntakeBinding own = bound(definition.profiles, definition.prototype()); own.source(definition).shape(meta == null ? definition.prototype() : meta);
    }
    public static int requireAppearance(ForgeGregTechMachines.Definition definition) throws IOException { requireHatchShape(definition, null); return GregTechAirIntakeProfile.tier(definition.id); }
    static void nativeAvailable(GregTechMetaBindings.Snapshot profiles, Object prototype, Object meta) throws IOException {
        GregTechAirIntakeBinding own = bound(profiles, prototype); if (own.operations == null) throw own.operationProblem; own.operations.shape(meta, meta == prototype);
    }
    static void nativeAvailable(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        GregTechAirIntakeBinding own = bound(definition.profiles, definition.prototype()); own.require(definition).shape(meta == null ? definition.prototype() : meta, meta == null || meta == definition.prototype());
    }
    static boolean targetFluidAllowed(GregTechMetaBindings.Snapshot profiles, Class<?> type, Object meta, FluidStack target) throws IOException {
        GregTechMetaBindings.Binding binding = profiles.binding(GregTechAirIntakeProfile.ID);
        if (!(binding instanceof GregTechAirIntakeBinding)) throw GregTechAirIntakeCodec.gap("进气仓目标流体缺少所属固定binding");
        GregTechAirIntakeBinding own = (GregTechAirIntakeBinding) binding;
        if (own.operationProblem != null) throw own.operationProblem;
        if (own.source.type != type || target == null) throw GregTechAirIntakeCodec.gap("进气仓目标流体或exact类不符");
        return own.operations.allows(meta, target);
    }
    /** 只接新机与新资源restore；已有现场按原生正差fill检查，资源缺席不读取世界生成选择。 */
    public static void preflightPlacement(ForgeGregTechMachines.Definition definition, SemanticValue state, World world) throws IOException {
        if (definition == null || !supported(definition.prototype())) return;
        SemanticValue target = GregTechFluidContent.input(state); if (target == null || SemanticFields.integer(target, "amount", 0) <= 0) return;
        GregTechAirIntakeBinding own = bound(definition.profiles, definition.prototype()); GregTechAirIntakeCodec.OperationFacts fixed = own.require(definition);
        if (definition.fluidTank == null) throw GregTechAirIntakeCodec.gap("进气仓新供液缺少既有singleTank"); definition.fluidTank.require(state);
        Fluid expected = fixed.expected(world);
        if (definition.fluidTank.nativeFluid(SemanticFields.text(target, "fluid")) != expected) throw GregTechAirIntakeCodec.gap("进气仓新流体目标不是目标世界的正常自产物");
    }
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) { return definition != null && definition.prototype() == prototype && definition.profiles.binding(GregTechAirIntakeProfile.ID) == this; }
    @Override public boolean permitsLocalDefaultModes(ForgeGregTechMachines.Definition definition, String owner) { return supportsLocalConfiguration(definition) && GregTechAirIntakeCodec.INPUT.equals(owner); }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try {
            require(definition); String invalid = GregTechAirIntakeProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechAirIntakeProfile.ID), state); if (!invalid.isEmpty()) return invalid;
            if (!definition.profiles.has(GregTechHatchProfiles.FLUID_INPUT_ID) || GregTechMetaProfiles.values(state, GregTechHatchProfiles.FLUID_INPUT_ID) == null) return "进气仓缺少父Input过滤配置";
            if (!definition.profiles.has(GregTechHatchProfiles.APPEARANCE_ID)) return "进气仓缺少固定Hatch背景观察";
            return GregTechHatchBindings.requiredAppearance(definition, state);
        } catch (IOException unavailable) { return unavailable.getMessage(); }
    }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException { GregTechAirIntakeCodec.SourceFacts fixed = source(definition); if (meta != null) fixed.shape(meta); return 3; }
    @Override public Set<Integer> hiddenInventorySlots(ForgeGregTechMachines.Definition definition) { return Collections.singleton(2); }
    @Override public boolean localFluidSource(ForgeGregTechMachines.Definition definition, String root) { return "mFluid".equals(root); }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) throws IOException {
        GregTechAirIntakeCodec.SourceFacts fixed = source(definition); fixed.physical(raw, physical); fixed.source(raw, slots); return SemanticValue.properties();
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        String invalid = GregTechAirIntakeProfile.INSTANCE.validate(values); if (!invalid.isEmpty()) throw GregTechAirIntakeCodec.gap(invalid); GregTechAirIntakeCodec.OperationFacts fixed = require(definition); if (meta != null) fixed.shape(meta, meta == prototype);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException { preflight(definition, values, meta); }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) { /* 进度仅保fresh运行根，marker不编码进度；mFluid仍由父Input资源合同独占。 */ }
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException { preflight(definition, values, null); }
    @Override public ForgeInventoryConstruction.Access localInventory(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta) throws IOException {
        final GregTechAirIntakeCodec.OperationFacts fixed = require(definition); fixed.inventory(meta, tile);
        return new ForgeInventoryConstruction.Access() {
            private ItemStack[] slots() { try { fixed.definition(definition); return fixed.inventory(meta, tile); } catch (IOException unavailable) { throw new IllegalStateException("进气仓固定本地库存不可用", unavailable); } }
            private void index(int slot) { if (slot < 0 || slot >= 3) throw new IndexOutOfBoundsException("进气仓现场backing槽号越界"); }
            private void physical(int slot) { index(slot); if (slot == 2) throw new IllegalArgumentException("进气仓显示项不可写作实物"); }
            public int size() { return slots().length; }
            public ItemStack get(int slot) { index(slot); ItemStack item = slots()[slot]; return item == null ? null : item.copy(); }
            private boolean acceptsChecked(int slot, ItemStack item) {
                return item == null || slot == 0 && item.stackSize > 0 && ((IInventory) meta).isItemValidForSlot(slot, item.copy());
            }
            private int limitChecked(int slot, ItemStack item) {
                try { return fixed.limit(meta, slot, item); }
                catch (IOException unavailable) { throw new IllegalStateException("进气仓正常限堆不可用", unavailable); }
            }
            public boolean accepts(int slot, ItemStack item) { physical(slot); slots(); return acceptsChecked(slot, item); }
            public int limit(int slot, ItemStack item) { physical(slot); slots(); return limitChecked(slot, item); }
            public void set(int slot, ItemStack item) {
                physical(slot);
                slots();
                if (!acceptsChecked(slot, item) || item != null && item.stackSize > limitChecked(slot, item))
                    throw new IllegalArgumentException("进气仓GUI只允许输入0新增物品，输出1不能正差投料");
                ItemStack expected = item == null ? null : item.copy();
                // 物品准入与限堆可能调用原生逻辑；首写前重核现场，写后重新取得完整观察。
                slots();
                ((IInventory) meta).setInventorySlotContents(slot, expected == null ? null : expected.copy());
                if (!ItemStack.areItemStacksEqual(expected, slots()[slot])) throw new IllegalStateException("进气仓普通setter完整物品回证不符");
                tile.markDirty();
            }
        };
    }
}
