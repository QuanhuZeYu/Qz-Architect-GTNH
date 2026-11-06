package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDataEndpointProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;

/** 六个精确TecTech数据端点。已知来源和静态外观不依赖正常GUI回调是否可用。 */
public final class GregTechDataEndpointBinding implements GregTechMetaBindings.Binding {
    private final Object prototype;
    private final GregTechDataEndpointCodec.SourceFacts source;
    private final GregTechDataEndpointCodec.OperationFacts operations;
    private final String problem;
    public GregTechDataEndpointBinding() { this(null, null, null, "数据端点尚未固定原型"); }
    private GregTechDataEndpointBinding(Object prototype, GregTechDataEndpointCodec.SourceFacts source, GregTechDataEndpointCodec.OperationFacts operations, String problem) {
        this.prototype = prototype; this.source = source; this.operations = operations; this.problem = problem;
    }
    public static boolean supported(Object prototype) { return GregTechDataEndpointCodec.supported(prototype); }
    @Override public boolean probe(Object prototype) { return supported(prototype); }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) {
        if (!supported(prototype)) return null;
        if (this.prototype == prototype) return this;
        GregTechDataEndpointCodec.SourceFacts source = null;
        try {
            source = new GregTechDataEndpointCodec.SourceFacts(prototype);
            return new GregTechDataEndpointBinding(prototype, source, new GregTechDataEndpointCodec.OperationFacts(source), "");
        } catch (ReflectiveOperationException | IOException | LinkageError unavailable) {
            org.apache.logging.log4j.LogManager.getLogger(GregTechDataEndpointBinding.class).warn("数据端点固定事实缺口", unavailable);
            return new GregTechDataEndpointBinding(prototype, source, null, "数据端点固定正常操作事实不可用：" + unavailable.getClass().getSimpleName());
        }
    }
    private GregTechDataEndpointCodec.SourceFacts source(ForgeGregTechMachines.Definition definition) throws IOException {
        if (source == null) throw GregTechDataEndpointCodec.gap(problem);
        source.definition(definition, this); return source;
    }
    private GregTechDataEndpointCodec.OperationFacts require(ForgeGregTechMachines.Definition definition) throws IOException {
        source(definition); if (operations == null) throw GregTechDataEndpointCodec.gap(problem);
        operations.shape(prototype, true);
        if (definition.baseType != operations.metadata || definition.stack().getItem() != operations.product) throw GregTechDataEndpointCodec.gap("数据端点固定成品定义变化");
        return operations;
    }
    /** Hatch背景观察只核固定来源布局，不因GUI回调能力缺口丢失观察或解释。 */
    public static void requireHatchShape(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        GregTechMetaBindings.Binding binding = definition.profiles.binding(GregTechDataEndpointProfile.ID);
        if (!(binding instanceof GregTechDataEndpointBinding)) throw GregTechDataEndpointCodec.gap("数据端点缺少本用途固定Binding");
        GregTechDataEndpointCodec.SourceFacts fixed = ((GregTechDataEndpointBinding) binding).source(definition);
        fixed.layout(meta == null ? fixed.prototype : meta);
    }
    public static int requireAppearance(ForgeGregTechMachines.Definition definition) throws IOException { requireHatchShape(definition, definition.prototype()); return GregTechDataEndpointProfile.tier(definition.id); }
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) {
        return definition != null && definition.prototype() == prototype && definition.profiles.binding(GregTechDataEndpointProfile.ID) == this;
    }
    @Override public boolean permitsLocalDefaultModes(ForgeGregTechMachines.Definition definition, String owner) { return supportsLocalConfiguration(definition) && GregTechDataEndpointCodec.COMMON.equals(owner); }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try {
            source(definition);
            // 完整来源LONG可以解释；不在共同资格检查处把非正常目标数值改判来源未知。
            return GregTechDataEndpointProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechDataEndpointProfile.ID), state);
        } catch (IOException unavailable) { return unavailable.getMessage(); }
    }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        GregTechDataEndpointCodec.SourceFacts fixed = source(definition); if (meta != null) fixed.layout(meta); return 0;
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound tag, NBTTagCompound physical, int slots) throws IOException {
        GregTechDataEndpointCodec.SourceFacts fixed = source(definition);
        if (slots != 0 || physical.hasKey("Inventory") && (!physical.hasKey("Inventory", 9) || physical.getTagList("Inventory", 10).tagCount() != 0)) throw GregTechDataEndpointCodec.gap("数据端点来源含不可忽略的非正常真实库存");
        String key = fixed.id == 15445 ? "requiredComputation" : fixed.id == 15441 || fixed.id == 15444 ? "comp" : null;
        if (key != null && tag.hasKey(key) && !tag.hasKey(key, 4)) throw GregTechDataEndpointCodec.gap("数据端点来源请求不是LONG");
        return GregTechDataEndpointProfile.values(fixed.id, key == null ? 0 : tag.getLong(key));
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        GregTechDataEndpointCodec.OperationFacts fixed = require(definition); fixed.shape(meta == null ? prototype : meta, meta == null);
        // null也用于既有载体的fresh-NBT writer，零值可达性须由有现场或明确新机的边界裁决。
        fixed.target(values, meta == null ? null : fixed.current(meta));
    }
    @Override public void preflightActor(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta, EntityPlayer actor) throws IOException {
        preflight(definition, values, meta); GregTechDataEndpointCodec.OperationFacts fixed = require(definition);
        long current = meta == null ? fixed.initial() : fixed.current(meta); fixed.target(values, current);
        if (actor != null || GregTechDataEndpointCodec.amount(fixed.source.id, values) != current) fixed.actor(meta, actor);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException { apply(definition, values, meta, null); }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta, EntityPlayer actor) throws IOException {
        preflight(definition, values, meta); require(definition).apply(meta, values, actor);
    }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {}
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException {
        preflight(definition, values, null); GregTechDataEndpointCodec.OperationFacts fixed = require(definition); fixed.target(values, fixed.initial());
        // 只补原构造缺省。目标请求经load后的原GUI回调到达，不回灌目标或网络运行根。
        String key = fixed.source.id == 15445 ? "requiredComputation" : fixed.source.id == 15441 || fixed.source.id == 15444 ? "comp" : null;
        if (key != null && !tag.hasKey(key)) tag.setLong(key, fixed.initial());
    }
    @Override public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException { preflight(definition, values, null); }
    @Override public ForgeInventoryConstruction.Access localInventory(final ForgeGregTechMachines.Definition definition, SemanticValue state, final TileEntity tile, final Object meta) throws IOException {
        final GregTechDataEndpointCodec.OperationFacts fixed = require(definition); fixed.shape(meta, false);
        if (GregTechAbi.call(fixed.base, meta) != tile) throw GregTechDataEndpointCodec.gap("数据端点零槽视图不是目标载体");
        return new ForgeInventoryConstruction.Access() {
            private void current() {
                try {
                    require(definition).shape(meta, false);
                    if (GregTechAbi.call(fixed.base, meta) != tile) throw GregTechDataEndpointCodec.gap("数据端点零槽载体变化");
                } catch (IOException unavailable) { throw new IllegalStateException("数据端点零槽固定事实变化", unavailable); }
            }
            private IndexOutOfBoundsException absent() { current(); return new IndexOutOfBoundsException("数据端点没有本地物品槽"); }
            public int size() { current(); return 0; }
            public ItemStack get(int slot) { throw absent(); }
            public void set(int slot, ItemStack item) { throw absent(); }
            public boolean accepts(int slot, ItemStack item) { current(); return false; }
            public int limit(int slot, ItemStack item) { current(); return 0; }
        };
    }
}
