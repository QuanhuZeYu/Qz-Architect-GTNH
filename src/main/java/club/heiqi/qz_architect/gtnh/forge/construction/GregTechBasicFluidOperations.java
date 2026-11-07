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
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Action;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Disposition;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Operation;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Outcome;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Plan;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Placement;
import club.heiqi.qz_architect.core.construction.ConstructionData.Actual;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.construction.ConstructionData.Result;
import club.heiqi.qz_architect.core.construction.ConstructionData.Status;
import club.heiqi.qz_architect.core.construction.ConstructionStatus.Mode;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechFluidMaterials;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechBasicFluidStore;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 共同 INSTALL 预扣真实正差；原生首写后的不确定状态保留全部预扣。 */
public final class GregTechBasicFluidOperations implements GregTechResourceOperations {
    private final GregTechBasicFluidStore store;
    public GregTechBasicFluidOperations(GregTechBasicFluidStore store) { this.store = Objects.requireNonNull(store); }
    @Override public Plan plan(Actual actual, Mode mode, boolean force, ForgeBlockContent content) throws IOException {
        if (mode != Mode.SURVIVAL || actual == null || actual.target == null || actual.target.interpretation == null) return null;
        Interpretation target = actual.target.interpretation;
        if (!actual.tileEntity || actual.state == null || !actual.identity.equals(target.identity)
            || !Objects.equals(SemanticFields.text(target.state, "machine"), SemanticFields.text(actual.state, "machine"))) {
            // 通用材料也用于读取已有输出罐；新机的生存写入许可由所属规划判断。
            try { store.materials(target.state, SemanticValue.properties()); }
            catch (ForgeBlockContent.HostEncodingGap boundary) { return unsupported(boundary.getMessage()); }
            return null;
        }
        if (!target.semanticComplete || !target.problem.isEmpty() || !actual.problem.isEmpty()) return unsupported("Basic输入流体资源需要完整目标与现场");
        if (!actual.members.isEmpty() || !actual.target.members.isEmpty()) return unsupported("Basic输入流体资源动作只受理本格");
        store.require(target.state); store.require(actual.state);
        if (!Objects.equals(remainder(target.comparisonState()), remainder(actual.state))) return null;
        SemanticValue wanted = GregTechBasicFluidStore.fluids(target.state), held = GregTechBasicFluidStore.fluids(actual.state);
        for (String slot : held.propertyValues().keySet()) {
            SemanticValue before = SemanticFields.get(held, slot), after = SemanticFields.get(wanted, slot);
            if (after == null || !Arrays.equals(GregTechFluidMaterials.data(before), GregTechFluidMaterials.data(after))
                || SemanticFields.integer(after, "amount", -1) < SemanticFields.integer(before, "amount", -1))
                return new Plan(Result.of(Status.CONFLICT, "Basic输入流体保留空目标、超量或不同完整流体/tag的现场"), null);
        }
        final List<Material> materials;
        try { materials = store.materials(target.state, held); }
        catch (ForgeBlockContent.HostEncodingGap boundary) { return unsupported(boundary.getMessage()); }
        if (materials.isEmpty() && wanted.equals(held)) return new Plan(Result.of(Status.SATISFIED, "Basic输入流体输入槽资源已满足"), null);
        return new Plan(Result.of(Status.NEEDED, "按完整流体 key 预扣输入槽正差，经原 fill 补齐"),
            new Action(Operation.INSTALL, Collections.singletonList(new Placement(actual.target, actual.identity, target.state, true, actual)), force, materials, Collections.emptyList()));
    }
    @Override public Outcome execute(WorldServer world, int[] p, Action action, ForgeBlockContent content, UUID actor, BooleanSupplier live) throws IOException {
        if (action.operation != Operation.INSTALL) return null;
        if (action.expected == null || !action.expected.tileEntity) {
            try { store.materials(action.state, SemanticValue.properties()); }
            catch (ForgeBlockContent.HostEncodingGap boundary) { return unchanged(boundary.getMessage(), boundary); }
            return null;
        }
        for (Material material : action.materials) if (!GregTechFluidMaterials.ID.equals(material.identity)) return null;
        if (action.placements.size() != 1 || actor == null || !live.getAsBoolean() || !action.returned.isEmpty() || action.target.interpretation == null
            || !action.target.interpretation.semanticComplete || !action.target.interpretation.problem.isEmpty() || !action.state.equals(action.target.interpretation.state)
            || !action.identity.equals(action.target.interpretation.identity) || !action.identity.equals(action.expected.identity)) return unchanged("Basic输入流体行动或授权不完整", null);
        TileEntity tile = world.getTileEntity(p[0], p[1], p[2]); Object meta; GregTechBasicFluidStore.Session session;
        ForgeGregTechMachines.Definition definition = store.definition();
        try {
            if (ForgeGregTechMachines.from(content).definition(action.state) != definition || tile == null || !definition.matches(tile)
                || !GregTechFluidConstruction.owner(tile, actor) || GregTechFluidConstruction.player(world, actor) == null) return unchanged("Basic输入流体固定原型或玩家变化", null);
            Interpretation before = GregTechFluidConstruction.observe(world, p, tile, action, content);
            if (before == null || !before.semanticComplete || !before.problem.isEmpty() || !action.expected.identity.equals(before.identity)
                || world.getBlockMetadata(p[0], p[1], p[2]) != action.expected.sourceToken || !Objects.equals(action.expected.state, before.comparisonState())) return unchanged("Basic输入流体 expected 已变化", null);
            Plan checked = plan(new Actual(action.target, before.identity, before.comparisonState(), action.expected.sourceToken, true,
                action.expected.solidSupport, Collections.emptyList(), false, before.problem), Mode.SURVIVAL, action.force, content);
            if (checked == null || checked.action == null || !sameMaterials(action.materials, checked.action.materials)) return unchanged("Basic输入流体现场正差与预扣不符", null);
            meta = store.meta(tile); store.preflightConfiguration(meta, action.state); session = store.prepare(meta, action.state, false);
            if (!sameMaterials(action.materials, session.materials())) return unchanged("Basic输入流体输入槽正差再次变化", null);
            session.preflight();
        } catch (GregTechBasicFluidStore.Uncertain mutation) { return unknown("Basic输入流体 fill(false) 改变存量，保留预扣", mutation); }
        catch (ReflectiveOperationException | IOException | RuntimeException failure) { return unchanged("Basic输入流体只读预检未通过", ForgeGregTechMachines.cause(failure)); }
        BooleanSupplier authorized = () -> current(world, p, tile, meta, definition, actor, live);
        try {
            List<Material> used = session.write(authorized); tile.markDirty(); world.markBlockForUpdate(p[0], p[1], p[2]);
            Interpretation after = GregTechFluidConstruction.observe(world, p, tile, action, content);
            if (!sameMaterials(action.materials, used) || !authorized.getAsBoolean() || world.getBlockMetadata(p[0], p[1], p[2]) != action.expected.sourceToken
                || after == null || !after.semanticComplete || !after.problem.isEmpty() || !Objects.equals(action.target.interpretation.comparisonState(), after.comparisonState())) return unknown("Basic输入流体写后现场/完整语义/授权读回不符", null);
            return new Outcome(Disposition.APPLIED, true, used, Collections.emptyList(), "Basic输入流体原生 fill 已交付完整输入槽正差");
        } catch (GregTechBasicFluidStore.Uncertain mutation) { return unknown("Basic输入流体原生执行结果不确定，保留全部预扣", mutation); }
        catch (IOException | RuntimeException failure) {
            return session.started() ? unknown("Basic输入流体原写入已发起，保留全部预扣", failure) : unchanged("Basic输入流体首写前现场或授权变化", failure);
        }
    }
    private boolean current(WorldServer world, int[] p, TileEntity tile, Object meta, ForgeGregTechMachines.Definition definition, UUID actor, BooleanSupplier live) {
        try { return live.getAsBoolean() && tile == world.getTileEntity(p[0], p[1], p[2]) && definition.matches(tile) && store.meta(tile) == meta
            && GregTechFluidConstruction.owner(tile, actor) && GregTechFluidConstruction.player(world, actor) != null; }
        catch (ReflectiveOperationException | IOException | RuntimeException failure) { return false; }
    }
    @Override public SemanticValue configurationState(Object meta, SemanticValue target) throws IOException { return store.configurationState(meta, target); }
    @Override public void preflightRewrite(Object meta, SemanticValue target) throws IOException {
        store.preflightTopology(meta, target); if (!GregTechBasicFluidStore.fluids(target).equals(store.read(meta))) throw new IOException("Basic输入流体普通配置须保现场流体；资源变化归所属 INSTALL/恢复");
    }
    @Override public void preflightNew(SemanticValue target) throws IOException { store.preflightNew(target); }
    @Override public Object prepareRestore(Object meta, SemanticValue target, boolean newMachine) throws IOException {
        store.require(target); SemanticValue held = store.read(meta);
        // Host先createAndLoadEntity，再交付脱离世界的创造候选；此时应已完整加载目标双罐。
        if (newMachine && !GregTechBasicFluidStore.fluids(target).equals(held)) throw new IOException("Basic创造候选原生load双罐读回不符");
        return new RestoreToken(this, store.tile(meta), target);
    }
    @Override public void finishRestore(TileEntity tile, SemanticValue target, ForgeGregTechMachines.Definition definition, Object token) throws IOException {
        if (!(token instanceof RestoreToken)) throw new IOException("Basic输入流体恢复缺所属 token");
        RestoreToken held = (RestoreToken) token;
        Object currentMeta = store.meta(tile);
        // 原 loadMetaTileNBT 总会 newMetaEntity；跨 load 核同 TE/注册身份及资源，不要求旧 MTE/数组引用。
        if (held.owner != this || held.used || definition != store.definition() || held.tile != tile || !target.equals(held.target)
            || !GregTechBasicFluidStore.fluids(target).equals(store.read(currentMeta))) throw new IOException("Basic恢复角色/原载体/双罐原生load读回不符");
        held.used = true; tile.markDirty();
    }
    @Override public void applyInstalled(TileEntity tile, SemanticValue target, ForgeGregTechMachines.Definition definition) throws IOException {
        if (definition != store.definition()) throw new IOException("Basic输入流体新机不属于本次固定资源分派");
        Object meta = store.meta(tile); if (!store.read(meta).propertyValues().isEmpty()) throw new IOException("Basic输入流体新机通道须全空，不抵扣既有资源");
        GregTechBasicFluidStore.Session session = store.prepare(meta, target, false); session.preflight();
        session.write(() -> installedCurrent(tile, definition, meta)); tile.markDirty();
    }
    private boolean installedCurrent(TileEntity tile, ForgeGregTechMachines.Definition definition, Object meta) {
        try { return tile.getWorldObj() != null && tile.getWorldObj().getTileEntity(tile.xCoord, tile.yCoord, tile.zCoord) == tile
            && definition.matches(tile) && store.meta(tile) == meta; }
        catch (ReflectiveOperationException | IOException | RuntimeException failure) { return false; }
    }
    private static final class RestoreToken {
        final GregTechBasicFluidOperations owner; final TileEntity tile; final SemanticValue target; boolean used;
        RestoreToken(GregTechBasicFluidOperations owner, TileEntity tile, SemanticValue target) { this.owner = owner; this.tile = tile; this.target = target; }
    }
    private static SemanticValue remainder(SemanticValue state) {
        SemanticValue resources = SemanticFields.get(state, "resources");
        if (resources == null) return state;
        resources = SemanticFields.without(resources, "fluids");
        return resources.propertyValues().isEmpty() ? SemanticFields.without(state, "resources") : SemanticFields.with(state, "resources", resources);
    }
    private static boolean sameMaterials(List<Material> first, List<Material> second) {
        if (first.size() != second.size()) return false;
        for (int i = 0; i < first.size(); i++) {
            Material a = first.get(i), b = second.get(i);
            if (!a.identity.equals(b.identity) || a.damage != b.damage || a.count != b.count || !Arrays.equals(a.data(), b.data())) return false;
        }
        return true;
    }
    private static Plan unsupported(String reason) { return new Plan(Result.of(Status.UNSUPPORTED, reason), null); }
    private static Outcome unchanged(String reason, Throwable failure) { return new Outcome(Disposition.UNCHANGED, false, Collections.emptyList(), Collections.emptyList(), reason, failure); }
    private static Outcome unknown(String reason, Throwable failure) { return new Outcome(Disposition.UNKNOWN, false, Collections.emptyList(), Collections.emptyList(), reason, failure); }
}
