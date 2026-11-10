package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechRackProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;

/** 机架的空专属配置与真实单件槽；来源认领运行根，操作保持现场生命周期。 */
public final class GregTechRackBinding implements GregTechMetaBindings.Binding {
    private final Object prototype;
    private final GregTechRackCodec.SourceFacts source;
    private final GregTechRackCodec.OperationFacts operations;
    private final String problem;
    public GregTechRackBinding() { this(null, null, null, "机架尚未固定原型"); }
    private GregTechRackBinding(Object prototype, GregTechRackCodec.SourceFacts source, GregTechRackCodec.OperationFacts operations, String problem) {
        this.prototype = prototype; this.source = source; this.operations = operations; this.problem = problem;
    }
    public static boolean supported(Object prototype) { return prototype != null && GregTechRackCodec.TYPE.equals(prototype.getClass().getName()); }
    @Override public boolean probe(Object prototype) { return supported(prototype); }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) {
        if (!supported(prototype)) return null;
        if (this.prototype == prototype) return this;
        GregTechRackCodec.SourceFacts source = null;
        try {
            source = new GregTechRackCodec.SourceFacts(prototype);
            return new GregTechRackBinding(prototype, source, new GregTechRackCodec.OperationFacts(source), "");
        } catch (ReflectiveOperationException | IOException | LinkageError unavailable) { GregTechAbi.expectedFailure(unavailable);
            org.apache.logging.log4j.LogManager.getLogger(GregTechRackBinding.class).warn("机架固定事实缺口", unavailable);
            return new GregTechRackBinding(prototype, source, null, "机架固定正常操作事实不可用：" + unavailable.getClass().getSimpleName());
        }
    }
    private GregTechRackCodec.SourceFacts source(ForgeGregTechMachines.Definition definition) throws IOException {
        if (source == null) throw GregTechRackCodec.gap(problem);
        source.definition(definition, this); return source;
    }
    private GregTechRackCodec.OperationFacts require(ForgeGregTechMachines.Definition definition) throws IOException {
        source(definition); if (operations == null) throw GregTechRackCodec.gap(problem);
        operations.shape(prototype, true);
        if (definition.baseType != operations.product.metadata || definition.stack().getItem() != operations.product.item) throw GregTechRackCodec.gap("机架固定成品定义变化");
        return operations;
    }
    /** 背景与来源观察只核已固定的真实槽，不借库存setter取得已知资格。 */
    public static void requireHatchShape(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        GregTechMetaBindings.Binding binding = definition.profiles.binding(GregTechRackProfile.ID);
        if (!(binding instanceof GregTechRackBinding)) throw GregTechRackCodec.gap("机架缺少本用途固定Binding");
        GregTechRackCodec.SourceFacts fixed = ((GregTechRackBinding) binding).source(definition);
        fixed.layout(meta == null ? fixed.prototype : meta);
    }
    public static int requireAppearance(ForgeGregTechMachines.Definition definition) throws IOException { requireHatchShape(definition, definition.prototype()); return GregTechRackProfile.TIER; }
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) {
        return definition != null && definition.prototype() == prototype && definition.profiles.binding(GregTechRackProfile.ID) == this;
    }
    @Override public boolean permitsLocalDefaultModes(ForgeGregTechMachines.Definition definition, String owner) { return supportsLocalConfiguration(definition) && GregTechRackCodec.COMMON.equals(owner); }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try { source(definition); return GregTechRackProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechRackProfile.ID), state); }
        catch (IOException unavailable) { return unavailable.getMessage(); }
    }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        GregTechRackCodec.SourceFacts fixed = source(definition); if (meta != null) fixed.layout(meta); return GregTechRackProfile.SLOTS;
    }
    @Override public boolean localFluidSource(ForgeGregTechMachines.Definition definition, String root) { return false; }
    @Override public SemanticValue captureResources(ForgeGregTechMachines.Definition definition, NBTTagCompound tag) throws IOException {
        source(definition);
        if (tag.hasKey("mFluid")) throw GregTechRackCodec.gap("机架没有正常本地流体罐，保留异常mFluid原资料");
        return SemanticValue.properties();
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound tag, NBTTagCompound physical, int slots) throws IOException {
        source(definition); if (slots != GregTechRackProfile.SLOTS) throw GregTechRackCodec.gap("机架来源真实槽布局不符");
        return GregTechRackProfile.values();
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        String invalid = GregTechRackProfile.INSTANCE.validate(values); if (!invalid.isEmpty()) throw GregTechRackCodec.gap(invalid);
        require(definition).shape(meta == null ? prototype : meta, meta == null);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException { preflight(definition, values, meta); }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {}
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException { preflight(definition, values, null); }
    @Override public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException { preflight(definition, values, null); }
    @Override public void preflightLocalInventory(ForgeGregTechMachines.Definition definition, SemanticValue state, World world) throws IOException {
        SemanticValue inventory = SemanticFields.get(state, "inventory"); if (inventory == null) return;
        String invalid = GregTechRackProfile.inventoryProblem(inventory); if (!invalid.isEmpty()) throw GregTechRackCodec.gap(invalid);
        require(definition);
        // 稀疏库存正差归Host；已满足槽不枚举accepts，正常物品域只在Access的实际新增边界核对。
    }
    @Override public ForgeInventoryConstruction.Access localInventory(final ForgeGregTechMachines.Definition definition, SemanticValue state, final TileEntity tile, final Object meta) throws IOException {
        final GregTechRackCodec.OperationFacts fixed = require(definition); fixed.shape(meta, false);
        if (GregTechAbi.call(fixed.base, meta) != tile) throw GregTechRackCodec.gap("机架真实库存不是目标载体");
        // 原getter/setter只访问真实backing；热量与active属于GUI/运行生命周期，不清空未声明槽。
        return GregTechMetaFacts.singleItemAccess(new GregTechMetaFacts.SingleItemSlots() {
            public ItemStack[] current() throws IOException {
                require(definition).shape(meta, false);
                if (GregTechAbi.call(fixed.base, meta) != tile) throw GregTechRackCodec.gap("机架真实库存载体变化");
                return fixed.source.layout(meta);
            }
            public void slot(int slot) { if (slot < 0 || slot >= GregTechRackProfile.SLOTS) throw new IndexOutOfBoundsException("机架真实槽号越界"); }
            public boolean allowed(ItemStack item) throws IOException { return fixed.accepts(meta, item); }
        }, fixed.setter, meta, "机架");
    }
}
