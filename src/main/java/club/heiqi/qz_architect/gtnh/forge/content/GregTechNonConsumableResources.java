package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.construction.ConstructionData.Actual;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionStatus.Mode;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Plan;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDigitalChestProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechNonConsumableProfile;
import club.heiqi.qz_architect.gtnh.forge.construction.GregTechPaidConfigurationConstruction;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 单owner沿INSTALL预扣与正常AE注入；缓冲重排、减量和不明网络状态不产生资源写入。 */
final class GregTechNonConsumableResources implements GregTechResourceOperations.PaidConfiguration {
    private static final GregTechPaidConfigurationConstruction PAID = new GregTechPaidConfigurationConstruction(
        GregTechNonConsumableProfile.RESOURCE, GregTechNonConsumableProfile.ID, "非消耗舱", "非消耗舱物品", "非消耗舱资源与配置已满足", "补充非消耗舱bulk并应用输出锁");
    final GregTechNonConsumableBinding binding; final ForgeGregTechMachines.Definition definition;
    GregTechNonConsumableResources(GregTechNonConsumableBinding binding, ForgeGregTechMachines.Definition definition) { this.binding = binding; this.definition = definition; }
    @Override public GregTechPaidConfigurationConstruction paidConfiguration() { return PAID; }
    @Override public Plan plan(Actual actual, Mode mode, boolean force, ForgeBlockContent content) throws IOException {
        try { return PAID.plan(actual, mode, force, this); }
        catch (ForgeBlockContent.HostEncodingGap unsupported) { return new Plan(club.heiqi.qz_architect.core.construction.ConstructionData.Result.of(club.heiqi.qz_architect.core.construction.ConstructionData.Status.UNSUPPORTED, unsupported.getMessage()), null); }
    }
    @Override public boolean acceptsMachine(SemanticValue state) { return GregTechNonConsumableProfile.nativeId(SemanticFields.text(state, "machine")) == definition.id; }
    @Override public boolean available(ForgeGregTechMachines.Definition value) throws IOException { if (value != definition) return false; binding.operations(definition); return true; }
    static Object meta(GregTechNonConsumableCodec source, TileEntity tile) throws IOException {
        Object meta = GregTechAbi.call(source.carrier.meta, tile); source.shape(meta);
        if (source.carrier.tile(meta) != tile || !source.carrier.identity(meta, tile, source.id)) throw GregTechNonConsumableCodec.gap("非消耗舱载体双向身份变化"); return meta;
    }
    @Override public Object meta(TileEntity tile) throws IOException { return meta(binding.source(definition), tile); }
    @Override public SemanticValue observe(Object meta) throws IOException { return binding.source(definition).observe(meta); }
    static void validateTransition(SemanticValue target, SemanticValue held) {
        GregTechNonConsumableProfile.delta(target, held);
        if (!SemanticFields.get(target, "slots").equals(SemanticFields.get(held, "slots"))) throw new IllegalArgumentException("非消耗舱首版保持0/1缓冲原布局，不支持重排或新增缓冲");
        int wanted = GregTechNonConsumableProfile.bulk(target), before = GregTechNonConsumableProfile.bulk(held);
        if (wanted < before) throw new IllegalArgumentException("非消耗舱首版不支持生存减量");
        SemanticValue template = GregTechNonConsumableProfile.template(target), old = GregTechNonConsumableProfile.template(held);
        if (old.propertyValues().isEmpty()) {
            int seed = template.propertyValues().isEmpty() ? 0 : SemanticFields.integer(template, "count", -1);
            if (!template.propertyValues().isEmpty() && (seed <= 0 || seed > wanted)) throw new IllegalArgumentException("非消耗舱新模板须由不超过目标bulk的原数量seed正常建立");
        } else if (!old.equals(template)) throw new IllegalArgumentException("非消耗舱保留已有完整模板身份和原数量");
    }
    @Override public List<Material> additions(SemanticValue target, SemanticValue held) { validateTransition(target, held); return GregTechDigitalChestProfile.materials(GregTechNonConsumableProfile.delta(target, held)); }
    @Override public boolean covers(SemanticValue target, SemanticValue held) { return java.util.Objects.equals(target, held); }
    @Override public void validateMergedTarget(SemanticValue target, SemanticValue held) throws IOException {
        if (!acceptsMachine(target)) throw GregTechNonConsumableCodec.gap("非消耗舱目标不属于本固定原型");
        SemanticValue resource = GregTechNonConsumableProfile.resource(target); if (resource == null) resource = held;
        binding.source(definition).require(resource, definition.itemNames()); validateTransition(resource, held);
        SemanticValue values = SemanticFields.get(SemanticFields.get(target, "profiles"), GregTechNonConsumableProfile.ID);
        String problem = GregTechNonConsumableProfile.INSTANCE.validate(values); if (!problem.isEmpty()) throw GregTechNonConsumableCodec.gap(problem);
        if (SemanticFields.flag(target, "work_allowed")) {
            if (!SemanticFields.get(resource, "slots").list().isEmpty()) throw GregTechNonConsumableCodec.gap("非消耗舱含缓冲资源时开启搬运的循环尚未验证");
            if (!GregTechNonConsumableProfile.template(resource).propertyValues().isEmpty() && GregTechNonConsumableProfile.bulk(resource) == 0) throw GregTechNonConsumableCodec.gap("非消耗舱开启tick会清除保留的零模板身份");
            if (GregTechNonConsumableProfile.bulk(resource) > 0 && !SemanticFields.flag(values, "output_locked")) throw GregTechNonConsumableCodec.gap("非消耗舱首版尚未开放bulk到输出槽的循环");
        }
        // 原位目标缺席work字段表示保持现场；prepare/safe实时核原生工作状态。
        if (GregTechNonConsumableProfile.bulk(resource) > GregTechNonConsumableProfile.bulk(held) && SemanticFields.flag(target, "work_allowed")) throw GregTechNonConsumableCodec.gap("非消耗舱补量目标须停用原生搬运tick");
    }
    @Override public void prepare(Object meta, SemanticValue target, SemanticValue held) throws IOException {
        validateMergedTarget(target, held); if (!held.equals(observe(meta))) throw new Uncertain("非消耗舱准备前现场完整资源变化");
        SemanticValue resource = GregTechNonConsumableProfile.resource(target); if (resource == null) resource = held;
        binding.operations(definition).safeLayout(meta, resource, SemanticFields.flag(target, "work_allowed"));
        if (!resource.equals(held)) binding.operations(definition).safe(meta);
    }
    @Override public void writePaid(Object meta, SemanticValue target) throws IOException { throw GregTechNonConsumableCodec.gap("非消耗舱注入需要INSTALL写边界"); }
    @Override public void writePaid(Object meta, SemanticValue target, WriteBoundary boundary) throws IOException {
        SemanticValue wanted = GregTechNonConsumableProfile.resource(target); if (wanted == null || wanted.equals(observe(meta))) return;
        prepare(meta, target, observe(meta)); binding.operations(definition).inject(meta, wanted, definition.itemNames(), boundary);
    }
    @Override public void preflightRewrite(Object meta, SemanticValue target) throws IOException {
        validateMergedTarget(target, observe(meta));
        if (!observe(meta).equals(GregTechNonConsumableProfile.empty())) throw GregTechNonConsumableCodec.gap("非消耗舱有物品时不通过NBT重载配置");
    }
    @Override public void preflightNew(SemanticValue target) throws IOException {
        validateMergedTarget(target, GregTechNonConsumableProfile.empty());
        SemanticValue resource = GregTechNonConsumableProfile.resource(target);
        if (resource != null && GregTechNonConsumableProfile.bulk(resource) > 0) {
            SemanticValue work = SemanticFields.get(target, "work_allowed");
            // 新机缺省开工，缺席不能解释成停机；在材料预扣及放置前拒绝非空目标。
            if (work == null || work.type != SemanticValue.Type.BOOLEAN || work.bits() != 0) throw GregTechNonConsumableCodec.gap("非消耗舱非空初装须显式声明BOOLEAN work_allowed=false");
        }
    }
    @Override public void beforeConfiguration(TileEntity tile, SemanticValue target, ForgeGregTechMachines.Definition definition) throws IOException {
        if (this.definition != definition) throw GregTechNonConsumableCodec.gap("非消耗舱配置跨固定Definition"); validateMergedTarget(target, observe(meta(tile)));
    }
    @Override public void checkReplacementRemoval(ForgeBlockContent.RestoreContext context) throws IOException {
        if (context.previous != null) binding.preflightCarrierRemoval(definition, context.previous);
    }
    @Override public Object prepareRestore(Object meta, SemanticValue target, boolean newMachine) throws IOException { throw GregTechNonConsumableCodec.gap("非消耗舱首版只支持正常物品放置后的付费INSTALL，未开放NBT资源恢复"); }
    @Override public void finishRestore(TileEntity tile, SemanticValue target, ForgeGregTechMachines.Definition definition, Object token) throws IOException { throw GregTechNonConsumableCodec.gap("非消耗舱没有已准入的NBT资源恢复token"); }
    @Override public LocalAction localAction() {
        LocalAction paid = PAID.action(this);
        return new LocalAction() {
            public Plan quote(Actual actual, Mode mode, boolean force, ForgeBlockContent content) throws IOException { return plan(actual, mode, force, content); }
            public Set<String> installationKeys(ForgeGregTechMachines.Definition definition) { return Collections.singleton(GregTechNonConsumableProfile.RESOURCE); }
            public void preflightInstalled(ForgeGregTechMachines.Definition definition, SemanticValue target) throws IOException { if (GregTechNonConsumableResources.this.definition != definition) throw GregTechNonConsumableCodec.gap("非消耗舱INSTALL跨Definition"); preflightNew(target); }
            public List<Session> prepare(LocalContext context) throws IOException { return paid.prepare(context); }
            public boolean equivalent(SemanticValue expected, SemanticValue observed) { return java.util.Objects.equals(expected, observed); }
            public boolean delivered(LocalContext context, Interpretation after) throws IOException { return paid.delivered(context, after); }
            public void applyInstalled(TileEntity tile, SemanticValue target, ForgeGregTechMachines.Definition definition) throws IOException { GregTechNonConsumableResources.this.applyInstalled(tile, target, definition); }
            public SemanticValue installedConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue target) throws IOException { return configurationState(meta, target); }
        };
    }
    @Override public void applyInstalled(TileEntity tile, SemanticValue target, ForgeGregTechMachines.Definition definition) throws IOException {
        if (this.definition != definition) throw GregTechNonConsumableCodec.gap("非消耗舱新机INSTALL跨Definition");
        Object meta = meta(tile); SemanticValue held = observe(meta), wanted = GregTechNonConsumableProfile.resource(target); if (wanted == null || wanted.equals(held)) return;
        prepare(meta, target, held);
        binding.operations(definition).inject(meta, wanted, definition.itemNames(), new WriteBoundary() {
            public void check() throws IOException { binding.operations(definition).safe(meta); }
            public void begin() throws IOException { check(); }
            public void rejected() {}
        }); tile.markDirty();
    }
}
