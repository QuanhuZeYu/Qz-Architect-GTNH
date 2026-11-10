package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechBrickedBlastFurnaceProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;

/** 原始砖高炉空专属配置。六槽完整观察，输入槽沿原GUI物品域补正差。 */
public final class GregTechBrickedBlastFurnaceBinding implements GregTechMetaBindings.Binding {
    private final Object prototype;
    private final GregTechBrickedBlastFurnaceCodec.SourceFacts source;
    private final GregTechBrickedBlastFurnaceCodec.OperationFacts operations;
    private final String problem;
    public GregTechBrickedBlastFurnaceBinding() { this(null, null, null, "砖高炉尚未固定原型"); }
    private GregTechBrickedBlastFurnaceBinding(Object prototype, GregTechBrickedBlastFurnaceCodec.SourceFacts source, GregTechBrickedBlastFurnaceCodec.OperationFacts operations, String problem) {
        this.prototype = prototype; this.source = source; this.operations = operations; this.problem = problem;
    }
    public static boolean supported(Object prototype) { return prototype != null && GregTechBrickedBlastFurnaceCodec.TYPE.equals(prototype.getClass().getName()); }
    @Override public boolean probe(Object prototype) { return supported(prototype); }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) {
        if (!supported(prototype)) return null;
        if (this.prototype == prototype) return this;
        GregTechBrickedBlastFurnaceCodec.SourceFacts source = null;
        try {
            source = new GregTechBrickedBlastFurnaceCodec.SourceFacts(prototype);
            return new GregTechBrickedBlastFurnaceBinding(prototype, source, new GregTechBrickedBlastFurnaceCodec.OperationFacts(source), "");
        } catch (ReflectiveOperationException | IOException | LinkageError unavailable) {
            GregTechAbi.expectedFailure(unavailable);
            org.apache.logging.log4j.LogManager.getLogger(GregTechBrickedBlastFurnaceBinding.class).warn("砖高炉固定事实缺口", unavailable);
            return new GregTechBrickedBlastFurnaceBinding(prototype, source, null, "砖高炉固定正常操作事实不可用：" + unavailable.getClass().getSimpleName());
        }
    }
    private GregTechBrickedBlastFurnaceCodec.SourceFacts source(ForgeGregTechMachines.Definition definition) throws IOException {
        if (source == null) throw GregTechBrickedBlastFurnaceCodec.gap(problem);
        source.definition(definition, this); return source;
    }
    private GregTechBrickedBlastFurnaceCodec.OperationFacts require(ForgeGregTechMachines.Definition definition) throws IOException {
        source(definition); if (operations == null) throw GregTechBrickedBlastFurnaceCodec.gap(problem);
        operations.shape(prototype, true);
        if (definition.baseType != operations.metadata || definition.stack().getItem() != operations.product) throw GregTechBrickedBlastFurnaceCodec.gap("砖高炉固定成品定义变化");
        return operations;
    }
    /** 自有外观只核固定来源布局，不依赖库存setter、结构形成或运行阶段。 */
    public static void requireAppearance(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechMetaBindings.Binding binding = definition.profiles.binding(GregTechBrickedBlastFurnaceProfile.ID);
        if (!(binding instanceof GregTechBrickedBlastFurnaceBinding)) throw GregTechBrickedBlastFurnaceCodec.gap("砖高炉缺少本用途固定Binding");
        GregTechBrickedBlastFurnaceCodec.SourceFacts fixed = ((GregTechBrickedBlastFurnaceBinding) binding).source(definition);
        fixed.layout(fixed.prototype);
    }
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) {
        return definition != null && definition.prototype() == prototype && definition.profiles.binding(GregTechBrickedBlastFurnaceProfile.ID) == this;
    }
    @Override public boolean permitsLocalDefaultModes(ForgeGregTechMachines.Definition definition, String owner) { return supportsLocalConfiguration(definition) && GregTechBrickedBlastFurnaceCodec.COMMON.equals(owner); }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try { source(definition); return GregTechBrickedBlastFurnaceProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechBrickedBlastFurnaceProfile.ID), state); }
        catch (IOException unavailable) { return unavailable.getMessage(); }
    }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        GregTechBrickedBlastFurnaceCodec.SourceFacts fixed = source(definition); if (meta != null) fixed.layout(meta); return GregTechBrickedBlastFurnaceProfile.SLOTS;
    }
    @Override public boolean localFluidSource(ForgeGregTechMachines.Definition definition, String root) { return false; }
    @Override public SemanticValue captureResources(ForgeGregTechMachines.Definition definition, NBTTagCompound tag) throws IOException {
        source(definition);
        if (tag.hasKey("mFluid")) throw GregTechBrickedBlastFurnaceCodec.gap("砖高炉没有正常本地流体罐，保留异常mFluid原资料");
        return SemanticValue.properties();
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound tag, NBTTagCompound physical, int slots) throws IOException {
        source(definition); if (slots != GregTechBrickedBlastFurnaceProfile.SLOTS) throw GregTechBrickedBlastFurnaceCodec.gap("砖高炉来源不是六个真实槽");
        return GregTechBrickedBlastFurnaceProfile.values();
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        String invalid = GregTechBrickedBlastFurnaceProfile.INSTANCE.validate(values); if (!invalid.isEmpty()) throw GregTechBrickedBlastFurnaceCodec.gap(invalid);
        require(definition).shape(meta == null ? prototype : meta, meta == null);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException { preflight(definition, values, meta); }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {}
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException { preflight(definition, values, null); }
    @Override public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException { preflight(definition, values, null); }
    @Override public void preflightLocalInventory(ForgeGregTechMachines.Definition definition, SemanticValue state, World world) throws IOException {
        SemanticValue inventory = SemanticFields.get(state, "inventory"); if (inventory == null) return;
        String invalid = GregTechBrickedBlastFurnaceProfile.inventoryProblem(inventory); if (!invalid.isEmpty()) throw GregTechBrickedBlastFurnaceCodec.gap(invalid);
        require(definition);
        // Host按实际正差调用accepts；不预先枚举产物槽，不拒绝已满足项，也不清目标缺席槽。
    }
    @Override public ForgeInventoryConstruction.Access localInventory(final ForgeGregTechMachines.Definition definition, SemanticValue state, final TileEntity tile, final Object meta) throws IOException {
        final GregTechBrickedBlastFurnaceCodec.OperationFacts fixed = require(definition); fixed.shape(meta, false);
        if (GregTechAbi.call(fixed.base, meta) != tile) throw GregTechBrickedBlastFurnaceCodec.gap("砖高炉真实库存不是目标载体");
        return new ForgeInventoryConstruction.Access() {
            private ItemStack[] slots() {
                try {
                    require(definition).shape(meta, false);
                    if (GregTechAbi.call(fixed.base, meta) != tile) throw GregTechBrickedBlastFurnaceCodec.gap("砖高炉真实库存载体变化");
                    return fixed.source.layout(meta);
                } catch (IOException unavailable) { throw new IllegalStateException("砖高炉固定库存事实变化", unavailable); }
            }
            private void slot(int slot) { if (slot < 0 || slot >= GregTechBrickedBlastFurnaceProfile.SLOTS) throw new IndexOutOfBoundsException("砖高炉真实槽号越界"); }
            private boolean allowed(int slot, ItemStack item) {
                try { return fixed.accepts(meta, slot, item); }
                catch (IOException unavailable) { throw new IllegalStateException("砖高炉正常GUI物品准入不可用", unavailable); }
            }
            public int size() { return slots().length; }
            public ItemStack get(int slot) { slot(slot); ItemStack item = slots()[slot]; return item == null ? null : item.copy(); }
            public boolean accepts(int slot, ItemStack item) { slot(slot); slots(); return allowed(slot, item); }
            public int limit(int slot, ItemStack item) {
                slot(slot); slots();
                try { return fixed.limit(meta, item); }
                catch (IOException unavailable) { throw new IllegalStateException("砖高炉正常槽上限不可用", unavailable); }
            }
            public void set(int slot, ItemStack item) {
                slot(slot); ItemStack before = slots()[slot];
                if (ItemStack.areItemStacksEqual(before, item)) return;
                ItemStack expected = item == null ? null : item.copy();
                boolean taking = expected == null || before != null && before.isItemEqual(expected) && ItemStack.areItemStackTagsEqual(before, expected) && expected.stackSize > 0 && expected.stackSize <= before.stackSize;
                if (!taking && !allowed(slot, expected)) throw new IllegalArgumentException(slot >= GregTechBrickedBlastFurnaceProfile.INPUT_SLOTS ? "砖高炉产物槽不支持正差插入：slot=" + slot : "砖高炉输入物品超出正常GUI物品域或槽上限");
                // 调用原IInventory setter及其原通知；等待产物、进度和结构状态均保持现场生命周期。
                slots();
                try { GregTechAbi.call(fixed.setter, meta, slot, expected == null ? null : expected.copy()); }
                catch (IOException unavailable) { throw new IllegalStateException("砖高炉原库存setter失败", unavailable); }
                if (!ItemStack.areItemStacksEqual(expected, slots()[slot])) throw new IllegalStateException("砖高炉原库存setter完整物品读回不符");
            }
        };
    }
}
