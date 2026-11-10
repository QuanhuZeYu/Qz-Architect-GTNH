package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDataAccessProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;

/** 随固定 Entry 持有所属 Facts；数据棒由 Host 普通库存计费并经原生 setter 更新。 */
public final class GregTechDataAccessBinding implements GregTechMetaBindings.Binding {
    public static final String TYPE = "gregtech.api.metatileentity.implementations.MTEHatchDataAccess";
    private final Object prototype;
    private final GregTechDataAccessCodec.AppearanceFacts appearance;
    private final GregTechDataAccessCodec.Facts facts;
    private final String problem;
    public GregTechDataAccessBinding() { this(null, null, null, "Data Access 尚未绑定固定原型"); }
    private GregTechDataAccessBinding(Object prototype, GregTechDataAccessCodec.AppearanceFacts appearance, GregTechDataAccessCodec.Facts facts, String problem) {
        this.prototype = prototype; this.appearance = appearance; this.facts = facts; this.problem = problem;
    }
    public static boolean supported(Object prototype) { return prototype != null && TYPE.equals(prototype.getClass().getName()); }
    @Override public boolean probe(Object prototype) { return supported(prototype); }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) {
        if (!supported(prototype)) return null;
        GregTechDataAccessCodec.AppearanceFacts appearance = null;
        try {
            appearance = new GregTechDataAccessCodec.AppearanceFacts(prototype);
            return new GregTechDataAccessBinding(prototype, appearance, new GregTechDataAccessCodec.Facts(appearance), "");
        }
        catch (ReflectiveOperationException | IOException | LinkageError failure) {
            GregTechAbi.expectedFailure(failure);
            org.apache.logging.log4j.LogManager.getLogger(GregTechDataAccessBinding.class).warn("Data Access 固定原型 ABI 缺口", failure);
            return new GregTechDataAccessBinding(prototype, appearance, null, "Data Access 固定原型 ABI 不可用：" + failure.getClass().getSimpleName());
        }
    }
    /** 型号、等级和原型身份统一消费本用途固定 Facts。 */
    public static int requireAppearance(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechMetaBindings.Binding binding = definition.profiles.binding(GregTechDataAccessProfile.ID);
        if (!(binding instanceof GregTechDataAccessBinding)) throw GregTechDataAccessCodec.gap("Data Access 外观缺少本用途固定 Binding");
        GregTechDataAccessBinding owner = (GregTechDataAccessBinding) binding;
        if (owner.appearance == null) throw GregTechDataAccessCodec.gap(owner.problem);
        owner.appearance.definition(definition); return owner.appearance.tierValue;
    }
    private GregTechDataAccessCodec.Facts facts(ForgeGregTechMachines.Definition definition) throws IOException {
        if (definition == null || definition.prototype() != prototype || definition.profiles.binding(GregTechDataAccessProfile.ID) != this)
            throw GregTechDataAccessCodec.gap("Data Access Definition 不属于本次固定 Binding");
        if (facts == null) throw GregTechDataAccessCodec.gap(problem);
        facts.definition(definition); return facts;
    }
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) {
        return definition != null && definition.prototype() == prototype && definition.profiles.binding(GregTechDataAccessProfile.ID) == this;
    }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        String invalid = GregTechDataAccessProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechDataAccessProfile.ID));
        if (!invalid.isEmpty()) return invalid;
        try { return facts(definition).target(state); }
        catch (IOException failure) { return failure.getMessage(); }
    }
    private int sourceSlots(ForgeGregTechMachines.Definition definition) throws IOException {
        if (definition == null || definition.prototype() != prototype || !supported(prototype)
            || definition.profiles.binding(GregTechDataAccessProfile.ID) != this || definition.pipe)
            throw GregTechDataAccessCodec.gap("Data Access 来源不属于本次固定 Binding");
        if (definition.id == 145 && "hatch.dataaccess".equals(definition.nativeCanonical)) return 4;
        if (definition.id == 146 && "hatch.dataaccess.adv".equals(definition.nativeCanonical)
            || definition.id == 147 && "hatch.dataaccess.auto".equals(definition.nativeCanonical)) return 16;
        throw GregTechDataAccessCodec.gap("Data Access 来源缺少已核注册身份及正常槽布局");
    }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        // 来源布局独立于操作 ABI；setter、资源或现场能力缺口仍须保留已知数据棒材料。
        return sourceSlots(definition);
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound source, NBTTagCompound physical, int slots) throws IOException {
        if (slots != sourceSlots(definition)) throw GregTechDataAccessCodec.gap("Data Access 来源须采用正常放置槽数");
        return GregTechDataAccessProfile.values();
    }
    @Override public SemanticValue captureResources(ForgeGregTechMachines.Definition definition, NBTTagCompound source) throws IOException {
        GregTechDataAccessCodec.sourceResources(source); return SemanticValue.properties();
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        String invalid = GregTechDataAccessProfile.INSTANCE.validate(value);
        if (!invalid.isEmpty()) throw GregTechDataAccessCodec.gap(invalid);
        GregTechDataAccessCodec.Facts fixed = facts(definition); Object target = meta == null ? prototype : meta;
        fixed.shape(target, meta == null); fixed.resources(target);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException { preflight(definition, value, meta); }
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException { preflight(definition, value, null); }
    @Override public ForgeInventoryConstruction.Access localInventory(final ForgeGregTechMachines.Definition definition, SemanticValue state,
        final TileEntity tile, final Object meta) throws IOException {
        final GregTechDataAccessCodec.Facts fixed = facts(definition); fixed.shape(meta, false);
        if (GregTechAbi.call(fixed.base, meta) != tile) throw GregTechDataAccessCodec.gap("Data Access 本地库存载体不是目标 TE");
        return new ForgeInventoryConstruction.Access() {
            private IInventory inventory() {
                try { fixed.definition(definition); fixed.shape(meta, false); return (IInventory) meta; }
                catch (IOException failure) { throw new IllegalStateException("Data Access 本地库存固定事实变化", failure); }
            }
            private void slot(int slot) { if (slot < 0 || slot >= fixed.placedSlots) throw new IndexOutOfBoundsException("Data Access 槽号超出本地布局"); }
            public int size() { inventory(); return fixed.placedSlots; }
            public ItemStack get(int slot) { slot(slot); ItemStack stack = inventory().getStackInSlot(slot); return stack == null ? null : stack.copy(); }
            public boolean accepts(int slot, ItemStack stack) {
                slot(slot); return stack != null && inventory().isItemValidForSlot(slot, stack);
            }
            public int limit(int slot, ItemStack stack) {
                slot(slot); IInventory inventory = inventory(); return stack == null ? inventory.getInventoryStackLimit() : Math.min(inventory.getInventoryStackLimit(), stack.getMaxStackSize());
            }
            public void set(int slot, ItemStack stack) {
                slot(slot); IInventory inventory = inventory();
                if (stack != null && (!inventory.isItemValidForSlot(slot, stack) || stack.stackSize < 1 || stack.stackSize > limit(slot, stack)))
                    throw new IllegalArgumentException("Data Access 槽拒绝目标物品或数量");
                ItemStack expected = stack == null ? null : stack.copy();
                // MetaTileEntity setter 调 DataAccess.onContentsChanged，由原生失效缓存并通知 watcher。
                inventory.setInventorySlotContents(slot, expected == null ? null : expected.copy());
                if (!ItemStack.areItemStacksEqual(expected, inventory().getStackInSlot(slot))) throw new IllegalStateException("Data Access 原 setter 未完整保留数据棒键和数量");
            }
            public void dirty() { inventory().markDirty(); }
        };
    }
}
