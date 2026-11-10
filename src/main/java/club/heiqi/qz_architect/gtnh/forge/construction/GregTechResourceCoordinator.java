package club.heiqi.qz_architect.gtnh.forge.construction;

import java.io.IOException;
import java.util.ArrayList;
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
import club.heiqi.qz_architect.core.construction.ConstructionData.Actual;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.construction.ConstructionStatus.Mode;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations.LocalAction;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations.LocalContext;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations.Session;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations.Uncertain;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations.WriteBoundary;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 所有同格资源共用一次预扣、全部只读准备、首写边界和最终完整回证。 */
public final class GregTechResourceCoordinator {
    private GregTechResourceCoordinator() {}
    public static Outcome execute(LocalAction owner, WorldServer world, int[] p, Action action, ForgeBlockContent content, UUID actor, BooleanSupplier live) throws IOException {
        if (owner == null || action.operation != Operation.INSTALL || action.expected == null || !action.expected.tileEntity
            || action.expected.state == null || action.target.interpretation == null) return null;
        return new Execution(owner, world, p, action, content, actor, live).run();
    }
    /** 固定owner未提供本族会话时明确拒绝，保留已有资源与普通配置边界。 */
    public static LocalAction missingOwner(club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations resources) {
        return new LocalAction() {
            public Plan quote(Actual actual, Mode mode, boolean force, ForgeBlockContent content) throws IOException {
                Plan plan = resources.plan(actual, mode, force, content);
                return plan == null || plan.action == null ? plan : new Plan(club.heiqi.qz_architect.core.construction.ConstructionData.Result.of(
                    club.heiqi.qz_architect.core.construction.ConstructionData.Status.UNSUPPORTED, "固定资源owner缺少所属同格原生会话"), null);
            }
            public List<Session> prepare(LocalContext context) throws IOException { throw new IOException("固定资源owner缺少所属会话"); }
            public void preflightInstalled(ForgeGregTechMachines.Definition definition, club.heiqi.qz_architect.core.content.SemanticValue target) throws IOException { resources.preflightNew(target); }
        };
    }
    /** 报价扩展失败也处于共同结算内；不确定异常始终保留预扣。 */
    public static Outcome quoteFailure(WorldServer world, int[] p, Action action, ForgeBlockContent content, UUID actor, BooleanSupplier live, Throwable failure) {
        if (failure instanceof Uncertain) return unknown("资源报价不确定，保留全部预扣", failure);
        try {
            TileEntity tile = world.getTileEntity(p[0], p[1], p[2]);
            ForgeGregTechMachines.Definition definition = ForgeGregTechMachines.from(content, action.target.interpretation.identity).definition(action.state);
            Interpretation observed = GregTechConstructionSite.observe(world, p, tile, action, content);
            if (tile != null && definition.matches(tile) && live.getAsBoolean() && actor != null && ForgeGregTechConstruction.allowsAccess(tile, definition, actor)
                && GregTechConstructionSite.player(world, actor) != null && observed != null && observed.semanticComplete && observed.problem.isEmpty()
                && action.expected != null && action.expected.identity.equals(observed.identity)
                && world.getBlockMetadata(p[0], p[1], p[2]) == action.expected.sourceToken && Objects.equals(action.expected.state, observed.comparisonState()))
                return unchanged("资源报价失败且完整现场未变", ForgeGregTechMachines.cause(failure));
        } catch (ReflectiveOperationException | IOException | RuntimeException unavailable) { return unknown("资源报价失败后无法证明完整现场未变", ForgeGregTechMachines.cause(unavailable)); }
        return unknown("资源报价失败后现场或授权无法回证", ForgeGregTechMachines.cause(failure));
    }
    private static final class Execution implements WriteBoundary {
        private final LocalAction owner;
        private final WorldServer world;
        private final int[] p;
        private final Action action;
        private final ForgeBlockContent content;
        private final UUID actor;
        private final BooleanSupplier live;
        private final List<Session> sessions = new ArrayList<>();
        private final TileEntity tile;
        private LocalContext context;
        private boolean started, rejection;
        private int writes;
        private final List<Material> used = new ArrayList<>();
        Execution(LocalAction owner, WorldServer world, int[] p, Action action, ForgeBlockContent content, UUID actor, BooleanSupplier live) {
            this.owner = owner; this.world = world; this.p = p; this.action = action; this.content = content; this.actor = actor; this.live = live;
            tile = world.getTileEntity(p[0], p[1], p[2]);
        }
        Outcome run() {
            try {
                validateAction();
                Interpretation before = observe();
                if (!expected(before)) return unchanged("资源 expected 正式现场已变化", null);
                ForgeGregTechMachines.Definition definition = ForgeGregTechMachines.from(content, action.target.interpretation.identity).definition(action.state);
                Object meta = tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
                context = new LocalContext(definition, content, tile, meta, action, before, GregTechConstructionSite.player(world, actor));
                check();
                prepare();
                if (!expected(observe())) throw new Uncertain("资源只读准备改变完整现场");
                return write();
            } catch (Uncertain uncertain) { return unknown("资源准备或执行不确定，保留全部预扣", uncertain); }
            catch (ReflectiveOperationException | IOException | RuntimeException failure) { return failed(failure); }
        }
        private void prepare() throws IOException {
            Actual actual = new Actual(action.target, context.before.identity, context.before.comparisonState(), action.expected.sourceToken,
                true, action.expected.solidSupport, Collections.emptyList(), false, context.before.problem);
            Plan checked = owner.quote(actual, Mode.SURVIVAL, action.force, content);
            if (checked == null || checked.action == null || !GregTechConstructionSite.sameMaterials(action.materials, checked.action.materials))
                throw new IOException("完整现场正差与整份预扣不符");
            sessions.addAll(owner.prepare(context));
            List<Material> prepared = new ArrayList<>();
            for (Session session : sessions) prepared.addAll(session.materials());
            if (sessions.isEmpty() || !GregTechConstructionSite.sameMaterials(action.materials, prepared)) throw new IOException("资源会话整份材料变化");
            // 所有步骤构造与只读准备结束前，任何步骤均不能写入。
            for (Session session : sessions) { check(); session.preflight(); }
            check();
        }
        private Outcome write() throws IOException {
            for (Session session : sessions) {
                check(); used.addAll(session.write(this));
                if (rejection) return failed(new IOException("原生资源明确零交付拒绝"));
            }
            tile.markDirty(); world.markBlockForUpdate(p[0], p[1], p[2]);
            check(); Interpretation after = observe();
            if (!complete(after) || !GregTechConstructionSite.sameMaterials(action.materials, used) || !owner.delivered(context, after))
                throw new Uncertain("资源实际材料或完整正式目标未回证");
            for (Session session : sessions) if (!session.verify(context, after)) throw new Uncertain("所属资源实际增量未回证");
            return new Outcome(Disposition.APPLIED, true, used, Collections.emptyList(), "同格全部原生资源步骤与完整语义已回证");
        }
        public void check() throws IOException {
            try {
                if (actor == null || context == null || !live.getAsBoolean() || tile == null || tile != world.getTileEntity(p[0], p[1], p[2])
                    || !context.definition.matches(tile) || tile.getClass().getMethod("getMetaTileEntity").invoke(tile) != context.meta
                    || !ForgeGregTechConstruction.allowsAccess(tile, context.definition, actor) || GregTechConstructionSite.player(world, actor) == null
                    || world.getBlockMetadata(p[0], p[1], p[2]) != action.expected.sourceToken) throw new IOException("资源现场身份或实时授权变化");
            } catch (ReflectiveOperationException failure) { throw new IOException("资源原生身份无法回证", ForgeGregTechMachines.cause(failure)); }
        }
        public void begin() throws IOException { check(); started = true; writes = Math.addExact(writes, 1); rejection = false; }
        public void rejected() throws IOException {
            if (writes != 1 || !used.isEmpty()) throw new Uncertain("已有其它写入或交付后不能用零交付拒绝退还整份预扣");
            check(); rejection = true;
        }
        private Outcome failed(Throwable failure) {
            if (started && (!rejection || writes != 1 || !used.isEmpty())) return unknown("资源首写已开始，保留全部预扣", ForgeGregTechMachines.cause(failure));
            try {
                if (started) check();
                if (tile != null && tile == world.getTileEntity(p[0], p[1], p[2]) && expected(observe()))
                    return unchanged("资源拒绝且完整现场未变", ForgeGregTechMachines.cause(failure));
            } catch (IOException | RuntimeException unavailable) { return unknown("资源拒绝后无法证明完整现场未变", ForgeGregTechMachines.cause(unavailable)); }
            return unknown("资源拒绝后完整现场已变化", ForgeGregTechMachines.cause(failure));
        }
        private void validateAction() throws IOException {
            if (action.placements.size() != 1 || !action.returned.isEmpty() || !action.target.interpretation.semanticComplete
                || !action.target.interpretation.problem.isEmpty() || !action.state.equals(action.target.interpretation.state)
                || !action.identity.equals(action.target.interpretation.identity) || !action.identity.equals(action.expected.identity))
                throw new IOException("资源行动目标不完整");
        }
        private boolean complete(Interpretation value) {
            return value != null && value.semanticComplete && value.problem.isEmpty() && action.identity.equals(value.identity)
                && world.getBlockMetadata(p[0], p[1], p[2]) == action.expected.sourceToken;
        }
        private boolean expected(Interpretation value) throws IOException {
            return complete(value) && owner.equivalent(action.expected.state, value.comparisonState());
        }
        private Interpretation observe() throws IOException { return GregTechConstructionSite.observe(world, p, tile, action, content); }
    }
    private static Outcome unchanged(String reason, Throwable failure) { return new Outcome(Disposition.UNCHANGED, false, Collections.emptyList(), Collections.emptyList(), reason, failure); }
    private static Outcome unknown(String reason, Throwable failure) { return new Outcome(Disposition.UNKNOWN, false, Collections.emptyList(), Collections.emptyList(), reason, failure); }
}
