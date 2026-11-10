package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechLockerProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.platform.forge.content.ForgeInventoryCodec;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;

/** 精确注册盔甲柜的配置与普通四槽；库存关闭时不产生物品目标，也不清除现场库存。 */
public final class GregTechLockerBinding implements GregTechMetaBindings.Binding {
    private final Object prototype;
    private final GregTechLockerCodec.SourceFacts source;
    private final GregTechLockerCodec.OperationFacts operations;
    private final String problem;
    public GregTechLockerBinding() { this(null, null, null, "盔甲柜尚未固定原型"); }
    private GregTechLockerBinding(Object prototype, GregTechLockerCodec.SourceFacts source, GregTechLockerCodec.OperationFacts operations, String problem) {
        this.prototype = prototype; this.source = source; this.operations = operations; this.problem = problem;
    }
    public static boolean supported(Object prototype) { return prototype != null && GregTechLockerCodec.TYPE.equals(prototype.getClass().getName()); }
    @Override public boolean probe(Object prototype) { return supported(prototype); }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) {
        if (!supported(prototype)) return null;
        if (this.prototype == prototype) return this;
        GregTechLockerCodec.SourceFacts source = null;
        try {
            source = new GregTechLockerCodec.SourceFacts(prototype);
            return new GregTechLockerBinding(prototype, source, new GregTechLockerCodec.OperationFacts(source), "");
        } catch (ReflectiveOperationException | IOException | LinkageError unavailable) { GregTechAbi.expectedFailure(unavailable);
            org.apache.logging.log4j.LogManager.getLogger(GregTechLockerBinding.class).warn("盔甲柜固定事实缺口", unavailable);
            return new GregTechLockerBinding(prototype, source, null, "盔甲柜固定操作事实不可用：" + unavailable.getClass().getSimpleName());
        }
    }
    private GregTechLockerCodec.SourceFacts source(ForgeGregTechMachines.Definition definition) throws IOException {
        if (source == null) throw GregTechLockerCodec.gap(problem);
        source.definition(definition, this); return source;
    }
    private GregTechLockerCodec.OperationFacts require(ForgeGregTechMachines.Definition definition) throws IOException {
        source(definition); if (operations == null) throw GregTechLockerCodec.gap(problem);
        operations.shape(prototype, true);
        if (definition.baseType != operations.metadata || definition.stack().getItem() != operations.product) throw GregTechLockerCodec.gap("盔甲柜固定成品或metadata不符");
        return operations;
    }
    public static int requireAppearance(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechMetaBindings.Binding binding = definition.profiles.binding(GregTechLockerProfile.ID);
        if (!(binding instanceof GregTechLockerBinding)) throw GregTechLockerCodec.gap("盔甲柜外观缺少本用途所属Binding");
        return ((GregTechLockerBinding) binding).require(definition).source.tier;
    }
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) {
        return definition != null && definition.prototype() == prototype && definition.profiles.binding(GregTechLockerProfile.ID) == this;
    }
    @Override public boolean permitsLocalDefaultModes(ForgeGregTechMachines.Definition definition, String owner) { return supportsLocalConfiguration(definition) && GregTechLockerCodec.COMMON.equals(owner); }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try {
            require(definition);
            return GregTechLockerProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechLockerProfile.ID), state);
        } catch (IOException unavailable) { return unavailable.getMessage(); }
    }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        GregTechLockerCodec.SourceFacts fixed = source(definition); if (meta != null) fixed.layout(meta);
        return GregTechLockerProfile.SLOTS;
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound source, NBTTagCompound physical, int slots) throws IOException {
        source(definition);
        if (slots != GregTechLockerProfile.SLOTS || source.hasKey("mType") && !source.hasKey("mType", 1)) throw GregTechLockerCodec.gap("盔甲柜来源须为四槽及BYTE配置");
        return GregTechLockerProfile.values(source.getByte("mType"));
    }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue values) throws IOException {
        GregTechLockerCodec.OperationFacts fixed = require(definition); fixed.shape(meta, false);
        return GregTechLockerProfile.values(fixed.currentStyle(meta));
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        GregTechLockerCodec.style(values); require(definition).shape(meta == null ? prototype : meta, meta == null);
    }
    @Override public void preflightActor(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta, EntityPlayer actor) throws IOException {
        preflight(definition, values, meta); GregTechLockerCodec.OperationFacts fixed = require(definition);
        byte current = meta == null ? 0 : fixed.currentStyle(meta);
        if (actor != null || current != GregTechLockerCodec.style(values)) fixed.actor(meta, actor);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException { apply(definition, values, meta, null); }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta, EntityPlayer actor) throws IOException {
        preflight(definition, values, meta); require(definition).apply(meta, values, actor);
    }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {}
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException {
        preflight(definition, values, null);
        // 新载体只补原构造缺省；目标style在正常load之后沿真实玩家的工具回调到达。
        if (!tag.hasKey("mType")) tag.setByte("mType", (byte) 0);
    }
    @Override public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException { preflight(definition, values, null); }
    @Override public void preflightLocalInventory(ForgeGregTechMachines.Definition definition, SemanticValue state, World world) throws IOException { preflightLocalInventory(definition, state, world, null); }
    @Override public void preflightLocalInventory(ForgeGregTechMachines.Definition definition, SemanticValue state, World world, UUID actor) throws IOException {
        require(definition); SemanticValue inventory = SemanticFields.get(state, "inventory");
        if (inventory == null) return;
        String invalid = GregTechLockerProfile.inventoryProblem(inventory); if (!invalid.isEmpty()) throw GregTechLockerCodec.gap(invalid);
        for (SemanticValue entry : SemanticFields.get(inventory, "items").list()) {
            int slot = SemanticFields.integer(entry, "slot", -1); ItemStack stack = ForgeInventoryCodec.stack(SemanticFields.get(entry, "item"));
            if (!GregTechLockerCodec.armor(stack, slot, GregTechActors.find(world, actor))) throw GregTechLockerCodec.gap("盔甲柜目标物品不属于请求玩家的正常穿戴槽");
        }
    }
    @Override public ForgeInventoryConstruction.Access localInventory(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta) throws IOException { return localInventory(definition, state, tile, meta, null); }
    @Override public ForgeInventoryConstruction.Access localInventory(final ForgeGregTechMachines.Definition definition, SemanticValue state, final TileEntity tile, final Object meta, final UUID actor) throws IOException {
        final GregTechLockerCodec.OperationFacts fixed = require(definition); fixed.shape(meta, false);
        if (GregTechAbi.call(fixed.base, meta) != tile) throw GregTechLockerCodec.gap("盔甲柜库存不是目标载体");
        return new ForgeInventoryConstruction.Access() {
            private ItemStack[] slots() {
                try {
                    require(definition).shape(meta, false);
                    if (GregTechAbi.call(fixed.base, meta) != tile) throw GregTechLockerCodec.gap("盔甲柜库存载体变化");
                    return (ItemStack[]) GregTechAbi.read(fixed.inventory, meta);
                } catch (IOException unavailable) { throw new IllegalStateException("盔甲柜固定库存事实不可用", unavailable); }
            }
            private void slot(int slot) { if (slot < 0 || slot >= GregTechLockerProfile.SLOTS) throw new IndexOutOfBoundsException("盔甲柜槽号越界"); }
            private EntityPlayerMP player() {
                try { return GregTechActors.find(tile.getWorldObj(), actor); }
                catch (IOException unavailable) { throw new IllegalStateException("盔甲柜库存请求玩家不可用", unavailable); }
            }
            public int size() { return slots().length; }
            public ItemStack get(int slot) { slot(slot); ItemStack item = slots()[slot]; return item == null ? null : item.copy(); }
            public boolean accepts(int slot, ItemStack item) { slot(slot); slots(); return GregTechLockerCodec.armor(item, slot, player()); }
            public int limit(int slot, ItemStack item) { slot(slot); slots(); return 1; }
            public void set(int slot, ItemStack item) {
                slot(slot); slots(); EntityPlayerMP current = player();
                if (!GregTechLockerCodec.armor(item, slot, current)) throw new IllegalArgumentException("盔甲柜仅接受正常对应穿戴槽的单件物品");
                ItemStack expected = item == null ? null : item.copy();
                // Mod护甲规则可能回调业务，正常setter前再核当前载体和同一UUID的真实玩家。
                slots(); if (player() != current) throw new IllegalStateException("盔甲柜写入期间请求玩家变化");
                ((IInventory) meta).setInventorySlotContents(slot, expected == null ? null : expected.copy());
                if (!ItemStack.areItemStacksEqual(expected, slots()[slot])) throw new IllegalStateException("盔甲柜本地setter完整物品读回不符");
            }
        };
    }
}
