package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.util.Collections;
import java.util.Set;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAutoChiselProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;

/** 固定原型绑定模板配置；真实物资继续交 Host，原生运行生命周期由机器自身维护。 */
public final class GregTechAutoChiselBinding implements GregTechMetaBindings.Binding {
    public static final String TYPE = "gtPlusPlus.xmod.gregtech.common.tileentities.machines.basic.MTEAutoChisel";
    private final Object prototype;
    private final GregTechAutoChiselCodec.Facts facts;
    private final String problem;
    public GregTechAutoChiselBinding() { this(null, null, "AutoChisel 尚未绑定固定原型"); }
    private GregTechAutoChiselBinding(Object prototype, GregTechAutoChiselCodec.Facts facts, String problem) {
        this.prototype = prototype; this.facts = facts; this.problem = problem;
    }
    public static boolean supported(Object prototype) { return prototype != null && TYPE.equals(prototype.getClass().getName()); }
    @Override public boolean probe(Object prototype) { return supported(prototype); }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) {
        if (!supported(prototype)) return null;
        if (this.prototype == prototype) return this;
        try { return new GregTechAutoChiselBinding(prototype, new GregTechAutoChiselCodec.Facts(prototype), ""); }
        catch (ReflectiveOperationException | IOException | LinkageError unavailable) {
            GregTechAbi.expectedFailure(unavailable);
            org.apache.logging.log4j.LogManager.getLogger(GregTechAutoChiselBinding.class).warn("AutoChisel 固定原型 ABI 缺口", unavailable);
            return new GregTechAutoChiselBinding(prototype, null, "AutoChisel 固定操作事实不可用：" + unavailable.getClass().getSimpleName());
        }
    }
    private GregTechAutoChiselCodec.Facts require(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechAutoChiselCodec.sourceSlots(definition, prototype, this);
        if (facts == null) throw GregTechAutoChiselCodec.gap(problem);
        facts.definition(definition); return facts;
    }
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) {
        return definition != null && definition.prototype() == prototype && definition.profiles.binding(GregTechAutoChiselProfile.ID) == this;
    }
    @Override public boolean permitsLocalDefaultModes(ForgeGregTechMachines.Definition definition, String owner) {
        return supportsLocalConfiguration(definition) && GregTechAutoChiselCodec.BASIC.equals(owner);
    }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try {
            GregTechAutoChiselCodec.Facts fixed = require(definition);
            SemanticValue value = GregTechMetaProfiles.values(state, GregTechAutoChiselProfile.ID);
            String invalid = GregTechAutoChiselProfile.INSTANCE.validate(value); if (!invalid.isEmpty()) return invalid;
            invalid = GregTechAutoChiselProfile.inventoryProblem(SemanticFields.get(state, "inventory")); if (!invalid.isEmpty()) return invalid;
            fixed.template(SemanticFields.get(value, "template")); return "";
        } catch (IOException unavailable) { return unavailable.getMessage(); }
    }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        int slots = GregTechAutoChiselCodec.sourceSlots(definition, prototype, this);
        // 已知来源布局独立于操作 Facts；ABI 缺口仍解码模板并保全真实物品。
        if (meta != null && (meta.getClass() != prototype.getClass() || !(meta instanceof IInventory)
            || ((IInventory) meta).getSizeInventory() != slots)) throw GregTechAutoChiselCodec.gap("AutoChisel 现场普通八槽库存形状不符");
        return slots;
    }
    @Override public Set<Integer> hiddenInventorySlots(ForgeGregTechMachines.Definition definition) {
        return Collections.singleton(GregTechAutoChiselProfile.SPECIAL_SLOT);
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound source, NBTTagCompound physical, int slots) throws IOException {
        if (slots != GregTechAutoChiselCodec.sourceSlots(definition, prototype, this)) throw GregTechAutoChiselCodec.gap("AutoChisel 来源须采用正常八槽布局");
        return GregTechAutoChiselCodec.capture(source);
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        String invalid = GregTechAutoChiselProfile.INSTANCE.validate(value); if (!invalid.isEmpty()) throw GregTechAutoChiselCodec.gap(invalid);
        GregTechAutoChiselCodec.Facts fixed = require(definition); Object target = meta == null ? prototype : meta;
        fixed.shape(target, meta == null); fixed.accepts(target, fixed.template(SemanticFields.get(value, "template")));
        if (meta != null) fixed.configuration(meta);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        preflight(definition, value, meta); require(definition).apply(meta, value);
    }
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        preflight(definition, value, null); GregTechAutoChiselCodec.write(SemanticFields.get(value, "template"), tag);
    }
    @Override public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        // 同 TE 保留 fresh 模板；共同原 load 之后再沿 apply 执行原 GUI setter。
        preflight(definition, value, null);
    }
    @Override public void preflightLocalInventory(ForgeGregTechMachines.Definition definition, SemanticValue state, net.minecraft.world.World world) throws IOException {
        String invalid = localConfigurationProblem(definition, state); if (!invalid.isEmpty()) throw GregTechAutoChiselCodec.gap(invalid);
    }
    @Override public ForgeInventoryConstruction.Access localInventory(final ForgeGregTechMachines.Definition definition, SemanticValue state, final TileEntity tile, final Object meta) throws IOException {
        final GregTechAutoChiselCodec.Facts fixed = require(definition); fixed.shape(meta, false);
        if (GregTechAbi.call(fixed.base, meta) != tile) throw GregTechAutoChiselCodec.gap("AutoChisel 本地库存载体不是目标 TE");
        return new ForgeInventoryConstruction.Access() {
            private ItemStack[] slots() {
                try { fixed.definition(definition); return fixed.shape(meta, false); }
                catch (IOException failure) { throw new IllegalStateException("AutoChisel 固定库存事实变化", failure); }
            }
            private void slot(int slot) { if (slot < 0 || slot >= GregTechAutoChiselProfile.INVENTORY_SLOTS) throw new IndexOutOfBoundsException("AutoChisel 槽号越界"); }
            public int size() { return slots().length; }
            public ItemStack get(int slot) {
                slot(slot); ItemStack stack = slots()[slot];
                return slot == GregTechAutoChiselProfile.SPECIAL_SLOT || stack == null ? null : stack.copy();
            }
            public boolean accepts(int slot, ItemStack stack) {
                slot(slot); slots();
                return GregTechAutoChiselProfile.realSlot(slot) && stack != null && ((IInventory) meta).isItemValidForSlot(slot, stack);
            }
            public int limit(int slot, ItemStack stack) {
                slot(slot); slots();
                return GregTechAutoChiselProfile.realSlot(slot) ? stack == null ? ((IInventory) meta).getInventoryStackLimit()
                    : Math.min(((IInventory) meta).getInventoryStackLimit(), stack.getMaxStackSize()) : 0;
            }
            public void set(int slot, ItemStack stack) {
                slot(slot); slots();
                if (!GregTechAutoChiselProfile.realSlot(slot) || stack != null && (!accepts(slot, stack) || stack.stackSize < 1 || stack.stackSize > limit(slot, stack)))
                    throw new IllegalArgumentException("AutoChisel Host 库存仅写正常真实槽1、5、6");
                ItemStack expected = stack == null ? null : stack.copy();
                ((IInventory) meta).setInventorySlotContents(slot, expected == null ? null : expected.copy());
                if (!ItemStack.areItemStacksEqual(expected, slots()[slot])) throw new IllegalStateException("AutoChisel 真实槽 setter 后完整物品读回不符");
            }
            public void dirty() { slots(); ((IInventory) meta).markDirty(); }
        };
    }
}
