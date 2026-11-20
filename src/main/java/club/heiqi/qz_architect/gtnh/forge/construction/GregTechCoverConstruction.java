package club.heiqi.qz_architect.gtnh.forge.construction;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;
import club.heiqi.qz_architect.core.construction.ConstructionCapability;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Action;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Disposition;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Operation;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Outcome;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Plan;
import club.heiqi.qz_architect.core.construction.ConstructionData.Actual;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Placement;
import club.heiqi.qz_architect.core.construction.ConstructionData.Result;
import club.heiqi.qz_architect.core.construction.ConstructionData.Status;
import club.heiqi.qz_architect.core.construction.ConstructionStatus.Mode;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCoverState;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechCoverContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 盖板复用INSTALL与共同预扣；局部动作只改附件，新机材料由固定host一次组合。 */
public final class GregTechCoverConstruction implements ConstructionCapability {
    private final ConstructionCapability delegate;
    private final GregTechCoverContent.Snapshot covers;
    private final ForgeBlockContent content;
    public GregTechCoverConstruction(ConstructionCapability delegate, ForgeBlockContent content, GregTechCoverContent.Snapshot covers) {
        this.delegate = Objects.requireNonNull(delegate); this.content = Objects.requireNonNull(content); this.covers = Objects.requireNonNull(covers);
    }
    @Override public Result compare(ContentRecord target, Actual actual, Mode mode) { return plan(target, actual, mode, false).result; }
    @Override public Plan plan(ContentRecord target, Actual actual, Mode mode, boolean force) {
        Plan local = local(actual, mode, force, covers);
        return local != null ? preflightLocal(local) : installation(delegate.plan(target, actual, mode, force), mode, content, covers);
    }
    @Override public Plan planStatic(ContentRecord target, Actual actual, Mode mode, boolean force) {
        Plan local = local(actual, mode, force, covers);
        return local != null ? preflightLocal(local) : installation(delegate.planStatic(target, actual, mode, force), mode, content, covers);
    }
    private Plan preflightLocal(Plan plan) {
        if (plan.action == null) return plan;
        try {
            SemanticValue state = plan.action.state;
            GregTechCoverContent.preflightInstallation(ForgeGregTechMachines.from(content, plan.action.target.interpretation.identity).definition(state), state, covers);
            // 局部计划只保留原附件差量，不能再套新机安装的成品材料组合。
            return plan;
        } catch (ForgeBlockContent.HostEncodingGap gap) { return unsupported(gap.getMessage()); }
        catch (IOException error) { throw new IllegalArgumentException("GT盖板局部计划侧许可预检失败", error); }
    }
    /** 必须包在原ForgeGregTechConstruction之外；固定host.materials已组合成品与附件，本层只统一采用该清单。 */
    public static Plan installation(Plan plan, Mode mode, ForgeBlockContent content, GregTechCoverContent.Snapshot snapshot) {
        if (plan.action == null || plan.action.operation != Operation.INSTALL || plan.action.placements.size() != 1) return plan;
        try {
            SemanticValue target = plan.action.state;
            if (SemanticFields.get(target, "covers") == null) return plan;
            GregTechCoverContent.encode(target, snapshot); // 正式字段可精确持久化后才受理预扣。
            GregTechCoverContent.preflightInstallation(ForgeGregTechMachines.from(content, plan.action.target.interpretation.identity).definition(target), target, snapshot);
            List<Material> materials = mode == Mode.SURVIVAL && !plan.action.materials.isEmpty()
                ? content.materials(plan.action.target.interpretation) : Collections.emptyList();
            return new Plan(plan.result, new Action(plan.action.operation, plan.action.placements, plan.action.force, materials, plan.action.returned));
        } catch (ForgeBlockContent.HostEncodingGap gap) { return unsupported(gap.getMessage()); }
        catch (IOException error) { throw new IllegalArgumentException("GT盖板材料编码失败", error); }
    }
    /** null表示交回原机器计划；只有主体/资源完整相同的既有单机才能转为盖板局部动作。 */
    public static Plan local(Actual actual, Mode mode, boolean force, GregTechCoverContent.Snapshot snapshot) {
        // 创造模式由宿主已有的准确配置写入完整附件目标；生存仅补装或修改同物品配置。
        if (mode != Mode.SURVIVAL) return null;
        Interpretation intent = actual.target.interpretation;
        if (intent == null || SemanticFields.get(intent.state, "covers") == null || !actual.tileEntity || !actual.identity.equals(intent.identity)) return null;
        if (!intent.semanticComplete) return unsupported(intent.problem);
        if (!actual.problem.isEmpty()) return unsupported(actual.problem);
        if (actual.state == null || !actual.members.isEmpty() || !actual.target.members.isEmpty()) return unsupported("盖板局部动作要求完整单体现场");
        SemanticValue target = GregTechCoverState.normalize(intent.comparisonState()), observed = actual.state;
        if (!Objects.equals(SemanticFields.without(target, "covers"), SemanticFields.without(observed, "covers"))) return null;
        try { GregTechCoverContent.encode(intent.state, snapshot); }
        catch (ForgeBlockContent.HostEncodingGap gap) { return unsupported(gap.getMessage()); }
        catch (IOException error) { throw new IllegalArgumentException("GT盖板原生编码失败", error); }
        try {
            List<Material> delta = additions(intent.state, observed, snapshot);
            List<Material> returned = removals(intent.state, observed, snapshot);
            if (Objects.equals(SemanticFields.get(target, "covers"), SemanticFields.get(observed, "covers")))
                return new Plan(Result.of(Status.SATISFIED, "GT盖板正式配置已满足"), null);
            Action action = new Action(Operation.INSTALL,
                Collections.singletonList(new Placement(actual.target, actual.identity, intent.state, true, actual)), force,
                mode == Mode.SURVIVAL ? delta : Collections.emptyList(), returned);
            return new Plan(Result.of(Status.NEEDED, "GT主体与资源保持一致，补装或配置盖板"), action);
        } catch (ForgeBlockContent.HostEncodingGap gap) { return new Plan(Result.of(Status.CONFLICT, gap.getMessage()), null); }
        catch (IOException error) { throw new IllegalArgumentException("GT盖板局部计划失败", error); }
    }
    /** 静态目标材料走materials；动态差量仅补空侧，同物品配置不重复收料。 */
    private static List<Material> additions(SemanticValue target, SemanticValue observed, GregTechCoverContent.Snapshot snapshot) throws IOException {
        SemanticValue wanted = GregTechCoverContent.covers(target, snapshot), before = GregTechCoverContent.covers(observed, snapshot);
        if (before == null) throw new ForgeBlockContent.HostEncodingGap("现场缺少命名盖板观察，保留原附件");
        List<Material> result = new ArrayList<>();
        for (Map.Entry<String, SemanticValue> old : before.propertyValues().entrySet()) {
            SemanticValue next = SemanticFields.get(wanted, old.getKey());
            if (changedItem(old.getValue(), next) && !GregTechCoverContent.removableShutter(old.getValue(), snapshot))
                throw new ForgeBlockContent.HostEncodingGap("盖板移除或异类替换保持现场冲突：" + old.getKey());
        }
        for (Map.Entry<String, SemanticValue> next : wanted.propertyValues().entrySet()) {
            SemanticValue old = SemanticFields.get(before, next.getKey());
            boolean install = changedItem(old, next.getValue());
            if (install) result.add(GregTechCoverContent.material(SemanticFields.get(next.getValue(), "item")));
            result.addAll(GregTechCoverContent.coverInventoryAdditions(install ? null : old, next.getValue()));
        }
        return result;
    }
    private static boolean changedItem(SemanticValue old, SemanticValue next) throws IOException {
        if (old == null || next == null) return old != next;
        return !sameItem(SemanticFields.get(old, "item"), SemanticFields.get(next, "item"))
            || !Objects.equals(SemanticFields.text(old, "profile"), SemanticFields.text(next, "profile"));
    }

    private static List<Material> removals(SemanticValue target, SemanticValue observed, GregTechCoverContent.Snapshot snapshot) throws IOException {
        SemanticValue wanted = GregTechCoverContent.covers(target, snapshot), before = GregTechCoverContent.covers(observed, snapshot);
        List<Material> result = new ArrayList<>();
        for (Map.Entry<String, SemanticValue> entry : before.propertyValues().entrySet())
            if (changedItem(entry.getValue(), SemanticFields.get(wanted, entry.getKey())))
                result.add(GregTechCoverContent.material(SemanticFields.get(entry.getValue(), "item")));
        return result;
    }

    private static boolean sameItem(SemanticValue left, SemanticValue right) throws IOException {
        Material a = GregTechCoverContent.material(left), b = GregTechCoverContent.material(right);
        return a.identity.equals(b.identity) && a.damage == b.damage && java.util.Arrays.equals(a.data(), b.data());
    }
    /** 主机器install分派先调用；null继续新机安装。共同宿主此前仍负责区块、权限及expected核对。 */
    public static Outcome executeLocal(WorldServer world, int[] p, Action action, ForgeBlockContent content,
        GregTechCoverContent.Snapshot snapshot, UUID actor, boolean survival, BooleanSupplier live) throws IOException {
        if (action.operation != Operation.INSTALL || action.expected == null || !action.expected.tileEntity || SemanticFields.get(action.state, "covers") == null) return null;
        if (action.placements.size() != 1 || actor == null || !live.getAsBoolean()) return unchanged("盖板局部动作授权已失效");
        TileEntity tile = world.getTileEntity(p[0], p[1], p[2]);
        if (!GregTechCoverContent.isCarrier(tile)) return unchanged("现场已失去GT盖板载体");
        EntityPlayer player = GregTechConstructionSite.player(world, actor);
        if (player == null) return unchanged("盖板操作玩家已失效");
        List<GregTechCoverContent.ShutterRemoval> detachments;
        try {
            ForgeGregTechMachines.Definition machine = ForgeGregTechMachines.from(content, action.target.interpretation.identity).definition(action.state);
            if (!machine.matches(tile) || !ownerMatches(tile, ForgeGregTechMachines.from(content, action.target.interpretation.identity).definition(action.state), actor)) return unchanged("机器身份或当前玩家归属不符");
            Interpretation observed = GregTechConstructionSite.observe(world, p, tile, action, content);
            if (observed == null || !observed.semanticComplete || !observed.problem.isEmpty()
                || !action.expected.identity.equals(observed.identity) || world.getBlockMetadata(p[0], p[1], p[2]) != action.expected.sourceToken
                || !Objects.equals(action.expected.state, observed.comparisonState())) return unchanged("盖板现场已变化，未发起写入");
            SemanticValue state = observed.comparisonState();
            if (!Objects.equals(SemanticFields.without(state, "covers"), SemanticFields.without(GregTechCoverState.normalize(action.target.interpretation.comparisonState()), "covers")))
                return unchanged("机器主体或资源与目标不符，保留现场");
            List<Material> delta = additions(action.state, state, snapshot);
            if (!GregTechConstructionSite.sameMaterials(survival ? delta : Collections.emptyList(), action.materials)) return unchanged("盖板预扣材料与实际附件差量不符");
            if (!GregTechConstructionSite.sameMaterials(removals(action.state, state, snapshot), action.returned))
                return unchanged("盖板预期退料与现场附件差量不符");
            detachments = prepareLocal(tile, action.state, snapshot);
        } catch (ForgeBlockContent.HostEncodingGap gap) { return unchanged(gap.getMessage()); }
        catch (ReflectiveOperationException invalid) { throw new IOException("盖板所属机器公开ABI失败", invalid); }
        if (!live.getAsBoolean() || tile != world.getTileEntity(p[0], p[1], p[2])) return unchanged("盖板写入前现场或授权已变化");
        List<Material> returned = new ArrayList<>();
        try {
            for (GregTechCoverContent.ShutterRemoval removal : detachments) {
                returned.add(removal.detach());
                removal.finish();
            }
        } catch (IOException | RuntimeException error) {
            return returned.isEmpty() ? unknown("快门退料未能确认", error)
                : new Outcome(Disposition.APPLIED, false, Collections.emptyList(), returned, "已确认部分快门退料", error);
        }
        try {
            preflight(tile, action.state, snapshot);
        } catch (IOException | RuntimeException error) {
            return incomplete(Collections.emptyList(), returned, "盖板二次预检失败", error);
        }
        boolean applied = false;
        try {
            applyInstalled(tile, action.state, snapshot, player, returned);
            applied = true;
            world.markBlockForUpdate(p[0], p[1], p[2]);
            if (detachments.isEmpty()) world.notifyBlocksOfNeighborChange(p[0], p[1], p[2], world.getBlock(p[0], p[1], p[2]));
            if (!live.getAsBoolean() || tile != world.getTileEntity(p[0], p[1], p[2])
                || !ownerMatches(tile, ForgeGregTechMachines.from(content, action.target.interpretation.identity).definition(action.state), actor)) return incomplete(action.materials, returned, "盖板应用后现场或授权变化", null);
            Interpretation after = GregTechConstructionSite.observe(world, p, tile, action, content);
            if (after == null || !after.semanticComplete || !after.problem.isEmpty()
                || !action.target.interpretation.identity.equals(after.identity)
                || !Objects.equals(action.target.interpretation.comparisonState(), after.comparisonState())) return incomplete(action.materials, returned, "盖板应用后正式状态读回不符", null);
            return new Outcome(Disposition.APPLIED, true, action.materials, returned, "GT盖板应用完成");
        } catch (IOException | RuntimeException error) {
            if (applied || action.materials.isEmpty())
                return incomplete(applied ? action.materials : Collections.emptyList(), returned, "GT盖板应用或读回异常", error);
            return unknown("GT盖板物料去向未能核定，保留共同预扣", error);
        }
    }
    /** 新机放置后调用；外层原机器动作统一报告成品与盖板用量，不在此再扣库存。 */
    public static void applyInstalled(TileEntity tile, SemanticValue state, GregTechCoverContent.Snapshot snapshot, EntityPlayer actor,
        List<Material> returned) throws IOException {
        preflight(tile, state, snapshot);
        SemanticValue wanted = GregTechCoverContent.covers(state, snapshot);
        if (wanted == null) return;
        SemanticValue before = GregTechCoverContent.observe(tile, snapshot);
        for (Map.Entry<String, SemanticValue> side : wanted.propertyValues().entrySet()) {
            if (Objects.equals(SemanticFields.get(before, side.getKey()), side.getValue())) continue;
            GregTechCoverContent.apply(tile, GregTechCoverState.SIDES.indexOf(side.getKey()), side.getValue(), snapshot, actor, returned);
        }
        tile.markDirty();
        if (!wanted.equals(GregTechCoverContent.observe(tile, snapshot))) throw new IOException("盖板正式配置读回不符");
    }
    public static void preflight(TileEntity tile, SemanticValue state, GregTechCoverContent.Snapshot snapshot) throws IOException {
        SemanticValue wanted = GregTechCoverContent.covers(state, snapshot);
        if (wanted == null) return;
        if (!GregTechCoverContent.isCarrier(tile)) throw new ForgeBlockContent.HostEncodingGap("机器当前缺少盖板载体");
        SemanticValue before = GregTechCoverContent.observe(tile, snapshot);
        additions(state, SemanticValue.properties(SemanticValue.property("covers", before)), snapshot);
        for (Map.Entry<String, SemanticValue> side : wanted.propertyValues().entrySet())
            if (!Objects.equals(SemanticFields.get(before, side.getKey()), side.getValue()))
                GregTechCoverContent.preflight(tile, GregTechCoverState.SIDES.indexOf(side.getKey()), side.getValue(), snapshot);
    }
    private static List<GregTechCoverContent.ShutterRemoval> prepareLocal(TileEntity tile, SemanticValue state,
        GregTechCoverContent.Snapshot snapshot) throws IOException {
        SemanticValue wanted = GregTechCoverContent.covers(state, snapshot), before = GregTechCoverContent.observe(tile, snapshot);
        List<GregTechCoverContent.ShutterRemoval> removals = new ArrayList<>();
        for (int side = 0; side < GregTechCoverState.SIDES.size(); side++) {
            String name = GregTechCoverState.SIDES.get(side);
            SemanticValue old = SemanticFields.get(before, name), next = SemanticFields.get(wanted, name);
            GregTechCoverContent.ShutterRemoval removal = old != null && changedItem(old, next)
                ? GregTechCoverContent.prepareShutterRemoval(tile, side, old, state, snapshot) : null;
            if (removal != null) removals.add(removal);
            if (next != null && !next.equals(old)) GregTechCoverContent.preflight(tile, side, next, snapshot, removal);
        }
        return removals;
    }
    private static boolean ownerMatches(TileEntity tile, ForgeGregTechMachines.Definition machine, UUID actor) throws IOException {
        try { return ForgeGregTechConstruction.allowsAccess(tile, machine, actor); }
        catch (ReflectiveOperationException failure) { throw new IOException("GT盖板玩家归属不可读", ForgeGregTechMachines.cause(failure)); }
    }
    private static Plan unsupported(String reason) { return new Plan(Result.of(Status.UNSUPPORTED, reason), null); }
    private static Outcome unchanged(String reason) { return new Outcome(Disposition.UNCHANGED, false, Collections.emptyList(), Collections.emptyList(), reason); }
    private static Outcome incomplete(List<Material> used, List<Material> returned, String reason, Throwable error) {
        return new Outcome(Disposition.APPLIED, false, used, returned, reason, error);
    }
    private static Outcome unknown(String reason, Throwable error) { return new Outcome(Disposition.UNKNOWN, false, Collections.emptyList(), Collections.emptyList(), reason, error); }
}
