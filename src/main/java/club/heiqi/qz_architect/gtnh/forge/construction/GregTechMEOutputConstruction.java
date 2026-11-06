package club.heiqi.qz_architect.gtnh.forge.construction;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;
import club.heiqi.qz_architect.core.construction.ConstructionCapability;
import club.heiqi.qz_architect.core.construction.ConstructionData.Actual;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.construction.ConstructionData.Result;
import club.heiqi.qz_architect.core.construction.ConstructionData.Status;
import club.heiqi.qz_architect.core.construction.ConstructionStatus.Mode;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechMEOutputStore;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 缓存完整key正差量复用一次INSTALL与预扣；drive由普通库存独占，新机只在正式付费闭包后添加缓存。 */
public final class GregTechMEOutputConstruction {
    private GregTechMEOutputConstruction() {}
    public static ConstructionCapability.Plan localPlan(GregTechMEOutputStore store, Actual actual, Mode mode, boolean force, ForgeBlockContent content) throws IOException {
        if (mode != Mode.SURVIVAL || actual == null || actual.target == null || actual.target.interpretation == null || actual.state == null || !actual.tileEntity) return null;
        Interpretation target = actual.target.interpretation;
        if (!actual.identity.equals(target.identity) || !Objects.equals(SemanticFields.text(actual.state, "machine"), SemanticFields.text(target.state, "machine"))) return null;
        ForgeGregTechMachines.Definition definition = ForgeGregTechMachines.from(content).definition(target.state);
        if (GregTechMEOutputStore.resolve(definition) != store) return null;
        if (!target.semanticComplete || !target.problem.isEmpty() || !actual.problem.isEmpty() || !actual.members.isEmpty() || !actual.target.members.isEmpty()) return unsupported("ME输出cache动作需要完整单格目标与现场");
        store.require(target.state); store.require(actual.state);
        if (!remainder(store, target.comparisonState()).equals(remainder(store, actual.state))) return null;
        List<Material> materials;
        try { materials = store.materials(store.resource(target.state), store.resource(actual.state)); }
        catch (ForgeBlockContent.HostEncodingGap conflict) { return new ConstructionCapability.Plan(Result.of(Status.CONFLICT, conflict.getMessage()), null); }
        if (materials.isEmpty()) return Objects.equals(configuration(store, target.state), configuration(store, actual.state))
            ? new ConstructionCapability.Plan(Result.of(Status.SATISFIED, "ME输出缓存完整key/LONG量已满足"), null) : null;
        return new ConstructionCapability.Plan(Result.of(Status.NEEDED, "仅补齐尚未入网产物缓存的完整key正差量"),
            new ConstructionCapability.Action(ConstructionCapability.Operation.INSTALL,
                Collections.singletonList(new ConstructionCapability.Placement(actual.target, actual.identity, target.state, true, actual)),
                force, materials, Collections.emptyList()));
    }
    public static ConstructionCapability.Outcome executeLocal(GregTechMEOutputStore store, WorldServer world, int[] p, ConstructionCapability.Action action,
        ForgeBlockContent content, UUID actor, BooleanSupplier live) throws IOException {
        if (action.operation != ConstructionCapability.Operation.INSTALL || action.expected == null || !action.expected.tileEntity || action.target.interpretation == null || action.materials.isEmpty()) return null;
        ForgeGregTechMachines machines = ForgeGregTechMachines.from(content);
        ForgeGregTechMachines.Definition definition;
        try { definition = machines.definition(action.state); }
        catch (ForgeBlockContent.HostEncodingGap unavailable) { return null; }
        if (GregTechMEOutputStore.resolve(definition) != store) return null;
        if (action.placements.size() != 1 || !action.placements.get(0).tileEntity || actor == null || !live.getAsBoolean() || !action.returned.isEmpty()
            || !action.target.interpretation.semanticComplete || !action.target.interpretation.problem.isEmpty() || !action.state.equals(action.target.interpretation.state)
            || !action.identity.equals(action.expected.identity) || !action.identity.equals(action.target.interpretation.identity)) return unchanged("ME输出cache行动目标/授权不完整");
        TileEntity tile = world.getTileEntity(p[0], p[1], p[2]); Object meta; SemanticValue held; boolean configure; GregTechMEOutputStore.Session session;
        try {
            if (tile == null || !definition.matches(tile) || !GregTechFluidConstruction.owner(tile, actor) || GregTechFluidConstruction.player(world, actor) == null) return unchanged("ME输出固定原型或归属已变化");
            Interpretation before = GregTechFluidConstruction.observe(world, p, tile, action, content);
            if (before == null || !before.semanticComplete || !before.problem.isEmpty() || !before.identity.equals(action.expected.identity)
                || world.getBlockMetadata(p[0], p[1], p[2]) != action.expected.sourceToken || !action.expected.state.equals(before.comparisonState())) return unchanged("ME输出cache expected现场已变化");
            ConstructionCapability.Plan checked = localPlan(store, new Actual(action.target, before.identity, before.comparisonState(), action.expected.sourceToken,
                true, action.expected.solidSupport, Collections.emptyList(), false, before.problem), Mode.SURVIVAL, action.force, content);
            if (checked == null || checked.action == null || !same(action.materials, checked.action.materials)) return unchanged("ME输出cache差量与共同预扣不符");
            meta = tile.getClass().getMethod("getMetaTileEntity").invoke(tile); held = store.read(meta);
            store.preflightConfiguration(definition, action.state, meta);
            configure = !Objects.equals(configuration(store, action.state), configuration(store, before.state));
            session = store.prepare(meta, action.state);
            if (!same(action.materials, session.materials()) || !valid(world, p, tile, meta, definition, actor, live)) return unchanged("ME输出cache写前材料/现场/授权变化");
        } catch (ReflectiveOperationException | IOException | RuntimeException failure) {
            return new ConstructionCapability.Outcome(ConstructionCapability.Disposition.UNCHANGED, false, Collections.emptyList(), Collections.emptyList(),
                "ME输出cache只读预检未发起写入", ForgeGregTechMachines.cause(failure));
        }
        try {
            // 配置也是首写；不写目标cache到NBT，不临时改配后回滚，任何此后不确定结果保留预扣。
            if (configure) {
                machines.configureBound(tile, store.configurationState(meta, action.state));
                if (!held.equals(store.read(meta))) return unknown("ME输出配置改变已持有cache，保留预扣", null);
                session = store.prepare(meta, action.state);
            }
            if (!valid(world, p, tile, meta, definition, actor, live)) return unknown("ME输出cache提交边界现场/授权变化", null);
            List<Material> used = session.write(); tile.markDirty(); world.markBlockForUpdate(p[0], p[1], p[2]);
            Interpretation after = GregTechFluidConstruction.observe(world, p, tile, action, content);
            if (!same(action.materials, used) || !valid(world, p, tile, meta, definition, actor, live) || world.getBlockMetadata(p[0], p[1], p[2]) != action.expected.sourceToken
                || after == null || !after.semanticComplete || !after.problem.isEmpty() || !action.target.interpretation.comparisonState().equals(after.comparisonState())
                || !same(action.materials, store.materials(store.resource(after.state), held))) return unknown("ME输出cache/drive/配置或实际完整key差量未完整读回", null);
            return new ConstructionCapability.Outcome(ConstructionCapability.Disposition.APPLIED, true, used, Collections.emptyList(), "ME输出cache完整key实际正差量已确认");
        } catch (ReflectiveOperationException | IOException | RuntimeException failure) { return unknown("ME输出cache首写后异常，保留全部预扣", ForgeGregTechMachines.cause(failure)); }
    }
    /** 仅由明确新机INSTALL的完整预扣与主体身份闭包调用，不是可由普通配置触达的资源编码入口。 */
    public static void applyInstalled(GregTechMEOutputStore store, TileEntity tile, SemanticValue state, ForgeGregTechMachines.Definition definition) throws IOException {
        try {
            if (tile == null || GregTechMEOutputStore.resolve(definition) != store || !definition.matches(tile)) throw new IOException("ME输出付费新机不属于固定资源owner");
            Object meta = tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
            if (!store.empty().equals(store.read(meta))) throw new IOException("ME输出新机cache非空，不能抵扣未归属资源");
            store.prepare(meta, state).write(); tile.markDirty();
        } catch (ReflectiveOperationException failure) { throw new IOException("ME输出付费新机原身份读回失败", ForgeGregTechMachines.cause(failure)); }
    }
    private static boolean valid(WorldServer world, int[] p, TileEntity tile, Object meta, ForgeGregTechMachines.Definition definition, UUID actor, BooleanSupplier live) throws ReflectiveOperationException {
        return live.getAsBoolean() && tile == world.getTileEntity(p[0], p[1], p[2]) && definition.matches(tile)
            && tile.getClass().getMethod("getMetaTileEntity").invoke(tile) == meta && GregTechFluidConstruction.owner(tile, actor) && GregTechFluidConstruction.player(world, actor) != null;
    }
    private static SemanticValue configuration(GregTechMEOutputStore store, SemanticValue state) { return GregTechMetaProfiles.values(state, store.configurationId()); }
    private static SemanticValue remainder(GregTechMEOutputStore store, SemanticValue state) {
        SemanticValue profiles = SemanticFields.without(SemanticFields.get(state, "profiles"), store.configurationId());
        state = profiles == null || profiles.propertyValues().isEmpty() ? SemanticFields.without(state, "profiles") : SemanticFields.with(state, "profiles", profiles);
        SemanticValue resources = SemanticFields.without(SemanticFields.get(state, "resources"), store.resourceKey());
        return SemanticFields.with(state, "resources", resources);
    }
    private static boolean same(List<Material> a, List<Material> b) {
        if (a.size() != b.size()) return false;
        for (int i = 0; i < a.size(); i++) { Material x = a.get(i), y = b.get(i);
            if (!x.identity.equals(y.identity) || x.damage != y.damage || x.count != y.count || !Arrays.equals(x.data(), y.data())) return false; }
        return true;
    }
    private static ConstructionCapability.Plan unsupported(String problem) { return new ConstructionCapability.Plan(Result.of(Status.UNSUPPORTED, problem), null); }
    private static ConstructionCapability.Outcome unchanged(String problem) { return new ConstructionCapability.Outcome(ConstructionCapability.Disposition.UNCHANGED, false, Collections.emptyList(), Collections.emptyList(), problem); }
    private static ConstructionCapability.Outcome unknown(String problem, Throwable cause) { return new ConstructionCapability.Outcome(ConstructionCapability.Disposition.UNKNOWN, false, Collections.emptyList(), Collections.emptyList(), problem, cause); }
}
