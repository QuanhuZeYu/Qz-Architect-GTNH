package club.heiqi.qz_architect.gtnh.forge.construction;

import java.io.IOException;
import java.util.ArrayList;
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
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Placement;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Plan;
import club.heiqi.qz_architect.core.construction.ConstructionData.Actual;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.construction.ConstructionData.Result;
import club.heiqi.qz_architect.core.construction.ConstructionData.Status;
import club.heiqi.qz_architect.core.construction.ConstructionStatus.Mode;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechEnergyMaterials;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechFluidMaterials;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechFluidStore;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 同格资源共用一次预扣、全部只读准备、原生步骤及完整回证；材料仅用于计账。 */
final class GregTechResourceCoordinator {
    private final GregTechFluidStore store;
    private final String name;
    GregTechResourceCoordinator(GregTechFluidStore store, String name) { this.store = store; this.name = name; }

    Plan plan(Actual actual, Mode mode, boolean force) throws IOException {
        if (mode != Mode.SURVIVAL) return null;
        Interpretation target = actual.target.interpretation;
        if (!sameMachine(actual, target)) {
            try { store.preflightInstall(target.state); }
            catch (ForgeBlockContent.HostEncodingGap boundary) { return result(Status.UNSUPPORTED, boundary.getMessage()); }
            return null;
        }
        if (!target.semanticComplete || !target.problem.isEmpty() || !actual.problem.isEmpty())
            return result(Status.UNSUPPORTED, name + "资源需要完整目标与现场");
        if (!actual.members.isEmpty() || !actual.target.members.isEmpty()) return result(Status.UNSUPPORTED, name + "资源动作只受理本格");
        boolean fluidChanged = !fluids(target.state).equals(fluids(actual.state));
        boolean energy = fluidChanged && energyChanged(target.state, actual.state);
        if (!Objects.equals(remainder(target.comparisonState(), energy), remainder(actual.state, energy))) return null;
        store.require(target.state); store.require(actual.state);
        SemanticValue held = fluids(actual.state);
        if (!preserves(held, fluids(target.state))) return result(Status.CONFLICT, name + "保留空目标、超量或不同完整流体/tag的现场");
        final List<Material> materials;
        try {
            materials = new ArrayList<>(store.materials(target.state, held));
            if (energy) {
                Plan invalid = energyMaterials(target.state, actual.state, materials);
                if (invalid != null) return invalid;
            }
        } catch (ForgeBlockContent.HostEncodingGap boundary) { return result(Status.UNSUPPORTED, boundary.getMessage()); }
        // 是否有步骤由语义决定；零量身份等步骤也持有 INSTALL，不能用材料非空作标记。
        if (!fluidChanged && !energy) return result(Status.SATISFIED, name + "所属资源已满足");
        return new Plan(Result.of(Status.NEEDED, "一次预扣同格所属资源正差并执行全部语义步骤"),
            new Action(Operation.INSTALL, Collections.singletonList(new Placement(actual.target, actual.identity, target.state, true, actual)),
                force, materials, Collections.emptyList()));
    }
    private static boolean preserves(SemanticValue held, SemanticValue wanted) throws IOException {
        for (String slot : held.propertyValues().keySet()) {
            SemanticValue before = SemanticFields.get(held, slot), after = SemanticFields.get(wanted, slot);
            if (after == null || !Arrays.equals(GregTechFluidMaterials.data(before), GregTechFluidMaterials.data(after))
                || SemanticFields.integer(after, "amount", -1) < SemanticFields.integer(before, "amount", -1)) return false;
        }
        return true;
    }
    private boolean energyChanged(SemanticValue target, SemanticValue before) throws IOException {
        ForgeGregTechMachines.Definition definition = store.definition();
        if (definition.energyStore == null) return false;
        boolean steam = definition.energyStore.steamPowered();
        return GregTechMetaResources.resource(target, steam ? "stored_steam" : "stored_energy") != null
            && GregTechEnergyMaterials.amount(target, steam) != GregTechEnergyMaterials.amount(before, steam);
    }
    private Plan energyMaterials(SemanticValue target, SemanticValue before, List<Material> materials) throws IOException {
        ForgeGregTechMachines.Definition definition = store.definition();
        definition.energyStore.require(target);
        boolean steam = definition.energyStore.steamPowered();
        long wanted = GregTechEnergyMaterials.amount(target, steam), held = GregTechEnergyMaterials.amount(before, steam);
        if (wanted < held) return result(Status.CONFLICT, "同格资源保留现场多余能源");
        long capacity = steam ? definition.energyStore.nominalSteamCapacity() : definition.energyStore.nominalCapacity();
        if (wanted > held && held >= capacity) return result(Status.UNSUPPORTED, "能源写前余额已达额定，原增量拒绝");
        if (wanted > held) materials.add(GregTechEnergyMaterials.material(Math.subtractExact(wanted, held), steam));
        return null;
    }

    Outcome execute(WorldServer world, int[] p, Action action, ForgeBlockContent content, UUID actor, BooleanSupplier live) throws IOException {
        if (action.operation != Operation.INSTALL || action.expected == null || action.target.interpretation == null) return null;
        if (!sameMachine(action.expected, action.target.interpretation)) {
            try { store.preflightInstall(action.state); }
            catch (ForgeBlockContent.HostEncodingGap boundary) { return unchanged(boundary.getMessage(), boundary); }
            return null;
        }
        // 固定 owner 与目标/expected 的资源差异认领；新机和普通配置仍由正常安装器处理。
        if (action.expected.state == null || fluids(action.state).equals(fluids(action.expected.state))) return null;
        if (!complete(action) || actor == null || !live.getAsBoolean()) return unchanged(name + "行动或授权不完整", null);
        Execution execution = new Execution(world, p, action, content, actor, live);
        Outcome refused = execution.prepare();
        if (refused != null) return refused;
        return execution.ready ? execution.write() : null;
    }
    /** 只持有本次服务器动作的步骤与首写状态，执行结束即释放。 */
    private final class Execution {
        private final WorldServer world;
        private final int[] p;
        private final Action action;
        private final ForgeBlockContent content;
        private final UUID actor;
        private final BooleanSupplier live;
        private final ForgeGregTechMachines.Definition definition = store.definition();
        private final TileEntity tile;
        private final List<Step> steps = new ArrayList<>();
        private Object meta;
        private boolean ready;
        Execution(WorldServer world, int[] p, Action action, ForgeBlockContent content, UUID actor, BooleanSupplier live) {
            this.world = world; this.p = p; this.action = action; this.content = content; this.actor = actor; this.live = live;
            tile = world.getTileEntity(p[0], p[1], p[2]);
        }
        Outcome prepare() {
            try {
                if (!fixedSite()) return unchanged(name + "固定原型或玩家变化", null);
                Interpretation before = observe();
                if (!expected(world, p, action, before)) return unchanged(name + " expected 已变化", null);
                Plan checked = plan(new Actual(action.target, before.identity, before.comparisonState(), action.expected.sourceToken, true,
                    action.expected.solidSupport, Collections.emptyList(), false, before.problem), Mode.SURVIVAL, action.force);
                if (checked == null) return null;
                if (checked.action == null || !GregTechConstructionSite.sameMaterials(action.materials, checked.action.materials))
                    return unchanged(name + "现场完整正差与预扣不符", null);
                prepareSteps(before.comparisonState());
                if (!expected(world, p, action, observe())) return unknown(name + "只读准备后无法证明完整现场未变", null);
                ready = true;
                return null;
            } catch (GregTechFluidStore.Uncertain mutation) { return unknown(name + "只读准备改变存量或无法回证，保留全部预扣", mutation); }
            catch (ReflectiveOperationException | IOException | RuntimeException failure) {
                return beforeWriteFailure("只读预检未通过", failure);
            }
        }
        private void prepareSteps(SemanticValue before) throws IOException {
            meta = store.meta(tile);
            steps.add(new FluidStep(store.prepareFill(meta, action.state)));
            if (energyChanged(action.state, before)) steps.add(new EnergyStep(tile, action.state, before));
            List<Material> preparedMaterials = new ArrayList<>();
            for (Step step : steps) preparedMaterials.addAll(step.materials());
            if (!GregTechConstructionSite.sameMaterials(action.materials, preparedMaterials)) throw new IOException("准备的整份材料变化");
            for (Step step : steps) step.preflight();
        }
        Outcome write() {
            try {
                List<Material> used = new ArrayList<>();
                for (Step step : steps) {
                    if (!authorized()) throw new IOException("同格资源步骤前授权变化");
                    used.addAll(step.write(this::authorized));
                }
                tile.markDirty(); world.markBlockForUpdate(p[0], p[1], p[2]);
                if (!delivered(used, observe())) return unknown(name + "写后现场、完整语义或整份材料回证不符", null);
                return new Outcome(Disposition.APPLIED, true, used, Collections.emptyList(), name + "全部原生资源步骤已完整回证");
            } catch (GregTechFluidStore.Uncertain mutation) { return unknown(name + "原生执行不确定，保留全部预扣", mutation); }
            catch (IOException | RuntimeException failure) {
                return started() ? unknown(name + "原写入已发起，保留全部预扣", ForgeGregTechMachines.cause(failure))
                    : beforeWriteFailure("首写前现场或授权变化", failure);
            }
        }
        private boolean delivered(List<Material> used, Interpretation after) {
            return GregTechConstructionSite.sameMaterials(action.materials, used) && authorized()
                && world.getBlockMetadata(p[0], p[1], p[2]) == action.expected.sourceToken && after != null && after.semanticComplete
                && after.problem.isEmpty() && action.identity.equals(after.identity)
                && Objects.equals(action.target.interpretation.comparisonState(), after.comparisonState());
        }
        private Outcome beforeWriteFailure(String reason, Throwable failure) {
            try {
                if (tile == world.getTileEntity(p[0], p[1], p[2]) && expected(world, p, action, observe()))
                    return unchanged(name + reason + "且完整现场未变", ForgeGregTechMachines.cause(failure));
            } catch (IOException | RuntimeException unavailable) {
                return unknown(name + reason + "后无法证明现场未变", ForgeGregTechMachines.cause(unavailable));
            }
            return unknown(name + reason + "后完整现场变化", ForgeGregTechMachines.cause(failure));
        }
        private boolean started() { for (Step step : steps) if (step.started()) return true; return false; }
        private boolean authorized() { return current(world, p, tile, meta, definition, actor, live); }
        private Interpretation observe() throws IOException { return GregTechConstructionSite.observe(world, p, tile, action, content); }
        private boolean fixedSite() throws IOException, ReflectiveOperationException {
            return ForgeGregTechMachines.from(content).definition(action.state) == definition && tile != null && definition.matches(tile)
                && ForgeGregTechConstruction.allowsAccess(tile, definition, actor) && GregTechConstructionSite.player(world, actor) != null;
        }
    }
    private interface Step {
        List<Material> materials();
        void preflight() throws IOException;
        List<Material> write(BooleanSupplier live) throws IOException;
        boolean started();
    }
    private static final class FluidStep implements Step {
        private final GregTechFluidStore.FillSession session;
        FluidStep(GregTechFluidStore.FillSession session) { this.session = session; }
        public List<Material> materials() { return session.materials(); }
        public void preflight() throws IOException { session.preflight(); }
        public List<Material> write(BooleanSupplier live) throws IOException { return session.write(live); }
        public boolean started() { return session.started(); }
    }
    private final class EnergyStep implements Step {
        private final TileEntity tile;
        private final SemanticValue target;
        private final long delta;
        private final boolean steam;
        private final List<Material> materials;
        private boolean started;
        EnergyStep(TileEntity tile, SemanticValue target, SemanticValue before) throws IOException {
            this.tile = tile; this.target = target; steam = store.definition().energyStore.steamPowered();
            delta = Math.subtractExact(GregTechEnergyMaterials.amount(target, steam), GregTechEnergyMaterials.amount(before, steam));
            materials = Collections.singletonList(GregTechEnergyMaterials.material(delta, steam));
        }
        public List<Material> materials() { return materials; }
        public boolean started() { return started; }
        public void preflight() throws IOException {
            if (steam) store.definition().energyStore.prepareSteam(tile, target, delta);
            else store.definition().energyStore.prepare(tile, target, delta);
        }
        public List<Material> write(BooleanSupplier live) throws IOException {
            preflight();
            if (!live.getAsBoolean()) throw new IOException("能源首写前授权变化");
            started = true;
            long delivered = steam ? store.definition().energyStore.writeSteam(tile, target, delta) : store.definition().energyStore.write(tile, target, delta);
            if (delivered != delta) throw new GregTechFluidStore.Uncertain("正常能源增量未完整交付");
            return Collections.singletonList(GregTechEnergyMaterials.material(delivered, steam));
        }
    }
    private boolean current(WorldServer world, int[] p, TileEntity tile, Object meta, ForgeGregTechMachines.Definition definition, UUID actor, BooleanSupplier live) {
        try { return live.getAsBoolean() && tile == world.getTileEntity(p[0], p[1], p[2]) && definition.matches(tile) && store.meta(tile) == meta
            && ForgeGregTechConstruction.allowsAccess(tile, definition, actor) && GregTechConstructionSite.player(world, actor) != null; }
        catch (ReflectiveOperationException | IOException | RuntimeException failure) { return false; }
    }
    private static boolean complete(Action action) {
        return action.placements.size() == 1 && action.returned.isEmpty() && action.target.interpretation != null
            && action.target.interpretation.semanticComplete && action.target.interpretation.problem.isEmpty()
            && action.state.equals(action.target.interpretation.state) && action.identity.equals(action.target.interpretation.identity)
            && action.identity.equals(action.expected.identity);
    }
    private static boolean expected(WorldServer world, int[] p, Action action, Interpretation before) {
        return before != null && before.semanticComplete && before.problem.isEmpty() && action.expected.identity.equals(before.identity)
            && world.getBlockMetadata(p[0], p[1], p[2]) == action.expected.sourceToken && Objects.equals(action.expected.state, before.comparisonState());
    }
    private static boolean sameMachine(Actual actual, Interpretation target) {
        return actual.tileEntity && actual.state != null && actual.identity.equals(target.identity)
            && Objects.equals(SemanticFields.text(target.state, "machine"), SemanticFields.text(actual.state, "machine"));
    }
    private SemanticValue remainder(SemanticValue state, boolean energy) {
        SemanticValue resources = SemanticFields.get(state, "resources");
        if (resources == null) return state;
        resources = SemanticFields.without(resources, "fluids");
        if (energy) resources = SemanticFields.without(resources, store.definition().energyStore.steamPowered() ? "stored_steam" : "stored_energy");
        return resources.propertyValues().isEmpty() ? SemanticFields.without(state, "resources") : SemanticFields.with(state, "resources", resources);
    }
    static SemanticValue fluids(SemanticValue state) {
        SemanticValue value = GregTechMetaResources.resource(state, "fluids");
        return value == null ? SemanticValue.properties() : value;
    }
    private static Plan result(Status status, String reason) { return new Plan(Result.of(status, reason), null); }
    private static Outcome unchanged(String reason, Throwable failure) { return new Outcome(Disposition.UNCHANGED, false, Collections.emptyList(), Collections.emptyList(), reason, failure); }
    private static Outcome unknown(String reason, Throwable failure) { return new Outcome(Disposition.UNKNOWN, false, Collections.emptyList(), Collections.emptyList(), reason, failure); }
}
