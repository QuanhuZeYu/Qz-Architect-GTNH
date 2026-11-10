package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMiningProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;

/** 固定 Miner/Pump 所属配置及普通真实库存；真实玩家沿原工具操作，采掘进度不回放。 */
public final class GregTechMiningBinding implements GregTechMetaBindings.Binding {
    public static final String MINER_TYPE = "gregtech.common.tileentities.machines.basic.MTEMiner", PUMP_TYPE = "gregtech.common.tileentities.machines.basic.MTEPump";
    private final boolean pump;
    private final Object prototype;
    private final GregTechMiningCodec.Facts facts;
    private final String problem;
    public GregTechMiningBinding(boolean pump) { this(pump, null, null, "基础采掘机尚未绑定固定原型"); }
    private GregTechMiningBinding(boolean pump, Object prototype, GregTechMiningCodec.Facts facts, String problem) {
        this.pump = pump; this.prototype = prototype; this.facts = facts; this.problem = problem;
    }
    public static boolean supported(Object prototype, boolean pump) { return prototype != null && (pump ? PUMP_TYPE : MINER_TYPE).equals(prototype.getClass().getName()); }
    public static boolean supported(Object prototype) { return supported(prototype, false) || supported(prototype, true); }
    @Override public boolean probe(Object prototype) { return supported(prototype, pump); }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) {
        if (!probe(prototype)) return null;
        if (this.prototype == prototype) return this;
        try { return new GregTechMiningBinding(pump, prototype, new GregTechMiningCodec.Facts(prototype, pump), ""); }
        catch (ReflectiveOperationException | IOException | LinkageError unavailable) { GregTechAbi.expectedFailure(unavailable);
            org.apache.logging.log4j.LogManager.getLogger(GregTechMiningBinding.class).warn("采掘机固定原型 ABI 缺口", unavailable);
            return new GregTechMiningBinding(pump, prototype, null, "采掘机固定操作事实不可用：" + unavailable.getClass().getSimpleName());
        }
    }
    private GregTechMiningCodec.Facts require(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechMiningCodec.sourceTier(definition, prototype, this, pump);
        if (facts == null) throw GregTechMiningCodec.gap(problem);
        facts.definition(definition); return facts;
    }
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) {
        return definition != null && definition.prototype() == prototype && definition.profiles.binding(GregTechMiningCodec.profile(pump).id()) == this;
    }
    @Override public boolean permitsLocalDefaultModes(ForgeGregTechMachines.Definition definition, String owner) {
        return supportsLocalConfiguration(definition) && GregTechMiningCodec.BASIC.equals(owner);
    }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try {
            GregTechMiningCodec.Facts fixed = require(definition);
            String invalid = GregTechMiningCodec.profile(pump).validate(GregTechMetaProfiles.values(state, GregTechMiningCodec.profile(pump).id()), fixed.tierValue);
            return invalid.isEmpty() ? GregTechMiningProfile.inventoryProblem(SemanticFields.get(state, "inventory")) : invalid;
        } catch (IOException unavailable) { return unavailable.getMessage(); }
    }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        GregTechMiningCodec.sourceTier(definition, prototype, this, pump);
        if (meta != null && (meta.getClass() != prototype.getClass() || !(meta instanceof IInventory) || ((IInventory) meta).getSizeInventory() != GregTechMiningProfile.INVENTORY_SLOTS))
            throw GregTechMiningCodec.gap("采掘机来源十槽库存形状不符");
        return GregTechMiningProfile.INVENTORY_SLOTS;
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound source, NBTTagCompound physical, int slots) throws IOException {
        int tier = GregTechMiningCodec.sourceTier(definition, prototype, this, pump);
        if (slots != GregTechMiningProfile.INVENTORY_SLOTS) throw GregTechMiningCodec.gap("采掘机来源须为十槽布局");
        return GregTechMiningCodec.capture(source, pump, tier);
    }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue values) throws IOException {
        return require(definition).configuration(meta);
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        GregTechMiningCodec.Facts fixed = require(definition);
        String invalid = GregTechMiningCodec.profile(pump).validate(value, fixed.tierValue); if (!invalid.isEmpty()) throw GregTechMiningCodec.gap(invalid);
        fixed.shape(meta == null ? prototype : meta, meta == null);
        // 目标可达域不按原型当前半径、采掘游标、队列或运行进度门禁。
    }
    @Override public void preflightActor(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta, EntityPlayer actor) throws IOException {
        preflight(definition, value, meta); GregTechMiningCodec.Facts fixed = require(definition);
        SemanticValue current = meta == null ? GregTechMiningProfile.values(pump, GregTechMiningProfile.maximumRadius(pump, fixed.tierValue), true) : fixed.configuration(meta);
        if (actor != null || !value.equals(current)) fixed.requireActor(meta, actor);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException { apply(definition, value, meta, null); }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta, EntityPlayer actor) throws IOException {
        preflight(definition, value, meta); require(definition).apply(meta, value, actor);
    }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {}
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        preflight(definition, value, null);
        // 新载体只给原生正常缺省。Miner load 对较小半径有原版本条件错误；目标仅由 load 后工具回调到达。
        if (!tag.hasKey("radiusConfig")) tag.setInteger("radiusConfig", GregTechMiningProfile.maximumRadius(pump, require(definition).tierValue));
        if (pump && !tag.hasKey("mDisallowRetract")) tag.setBoolean("mDisallowRetract", true);
        // 原 Pump 以 mEUt 是否存在识别旧槽位格式；正常新机种 INT 0，避免把当前库存再次按旧版迁移。
        if (pump && !tag.hasKey("mEUt")) tag.setInteger("mEUt", 0);
    }
    @Override public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        preflight(definition, value, null); // fresh 保原配置及原生命周期，目标在正常 load 后沿 apply。
    }
    @Override public void preflightLocalInventory(ForgeGregTechMachines.Definition definition, SemanticValue state, net.minecraft.world.World world) throws IOException {
        String invalid = localConfigurationProblem(definition, state); if (!invalid.isEmpty()) throw GregTechMiningCodec.gap(invalid);
    }
    @Override public ForgeInventoryConstruction.Access localInventory(final ForgeGregTechMachines.Definition definition, SemanticValue state, final TileEntity tile, final Object meta) throws IOException {
        final GregTechMiningCodec.Facts fixed = require(definition); fixed.shape(meta, false);
        if (fixed.carrier.tile(meta) != tile) throw GregTechMiningCodec.gap("采掘机本地库存不是目标载体");
        return new ForgeInventoryConstruction.Access() {
            private ItemStack[] slots() {
                try { fixed.definition(definition); return fixed.shape(meta, false); }
                catch (IOException failure) { throw new IllegalStateException("采掘机固定库存事实变化", failure); }
            }
            private void slot(int slot) { if (slot < 0 || slot >= GregTechMiningProfile.INVENTORY_SLOTS) throw new IndexOutOfBoundsException("采掘机槽号越界"); }
            public int size() { return slots().length; }
            public ItemStack get(int slot) { slot(slot); ItemStack stack = slots()[slot]; return stack == null ? null : stack.copy(); }
            public boolean accepts(int slot, ItemStack stack) {
                slot(slot); slots(); return GregTechMiningProfile.realSlot(slot) && stack != null && ((IInventory) meta).isItemValidForSlot(slot, stack);
            }
            public int limit(int slot, ItemStack stack) {
                slot(slot); slots(); return GregTechMiningProfile.realSlot(slot) ? stack == null ? ((IInventory) meta).getInventoryStackLimit()
                    : Math.min(((IInventory) meta).getInventoryStackLimit(), stack.getMaxStackSize()) : 0;
            }
            public void set(int slot, ItemStack stack) {
                slot(slot); slots();
                if (!GregTechMiningProfile.realSlot(slot) || stack != null && (!accepts(slot, stack) || stack.stackSize < 1 || stack.stackSize > limit(slot, stack)))
                    throw new IllegalArgumentException("采掘机 Host 库存只写正常真实槽1、5、6、7、8");
                ItemStack expected = stack == null ? null : stack.copy();
                ((IInventory) meta).setInventorySlotContents(slot, expected == null ? null : expected.copy());
                if (!ItemStack.areItemStacksEqual(expected, slots()[slot])) throw new IllegalStateException("采掘机真实槽 setter 后完整物品读回不符");
            }
            public void dirty() { slots(); ((IInventory) meta).markDirty(); }
        };
    }
}
