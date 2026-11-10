package club.heiqi.qz_architect.gtnh.forge.construction;

import java.io.IOException;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.world.WorldServer;
import club.heiqi.qz_architect.core.construction.ConstructionCapability;
import club.heiqi.qz_architect.core.construction.ConstructionData.Actual;
import club.heiqi.qz_architect.core.construction.ConstructionData.Result;
import club.heiqi.qz_architect.core.construction.ConstructionData.Status;
import club.heiqi.qz_architect.core.construction.ConstructionStatus.Mode;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 共同链只发现固定Binding的资源职责，具体材料、变更与回证由所属模块决定。 */
public final class GregTechResourceConstruction implements ConstructionCapability {
    private final ConstructionCapability delegate;
    private final ForgeBlockContent content;
    public GregTechResourceConstruction(ConstructionCapability delegate, ForgeBlockContent content) {
        this.delegate = Objects.requireNonNull(delegate); this.content = Objects.requireNonNull(content);
    }
    @Override public Result compare(ContentRecord target, Actual actual, Mode mode) { return plan(target, actual, mode, false).result; }
    @Override public Plan plan(ContentRecord target, Actual actual, Mode mode, boolean force) {
        Plan local = local(actual, mode, force, content);
        return local == null ? delegate.plan(target, actual, mode, force) : local;
    }
    @Override public Plan planStatic(ContentRecord target, Actual actual, Mode mode, boolean force) {
        Plan local = local(actual, mode, force, content);
        return local == null ? delegate.planStatic(target, actual, mode, force) : local;
    }
    private static Plan local(Actual actual, Mode mode, boolean force, ForgeBlockContent content) {
        if (actual == null || actual.target == null || actual.target.interpretation == null) return null;
        try {
            ForgeGregTechMachines.Definition definition = ForgeGregTechMachines.from(content, actual.target.interpretation.identity).definition(actual.target.interpretation.state);
            return select(definition, actual, mode, force, content).plan;
        } catch (ForgeBlockContent.HostEncodingGap gap) { return new Plan(Result.of(Status.UNSUPPORTED, gap.getMessage()), null); }
        catch (IOException failure) { throw new IllegalArgumentException("GT所属资源规划失败", failure); }
    }
    /** 先完成全部只读报价再唯一选取；有效动作优先于其它能力的宽泛结果。 */
    private static Selection select(ForgeGregTechMachines.Definition definition, Actual actual, Mode mode, boolean force, ForgeBlockContent content) throws IOException {
        Selection selected = new Selection();
        for (GregTechResourceOperations.LocalAction owner : definition.localResourceActions()) {
            Plan plan;
            try { plan = owner.quote(actual, mode, force, content); }
            catch (ForgeBlockContent.HostEncodingGap gap) { plan = new Plan(Result.of(Status.UNSUPPORTED, gap.getMessage()), null); }
            if (plan == null) continue;
            if (plan.action != null) {
                if (selected.owner != null) selected.conflict = true;
                selected.owner = owner; selected.plan = plan;
            } else if (selected.owner == null && (selected.plan == null || priority(plan) > priority(selected.plan))) selected.plan = plan;
        }
        if (selected.conflict) {
            selected.owner = null;
            selected.plan = new Plan(Result.of(Status.CONFLICT, "同格资源被多个固定能力同时认领"), null);
        }
        return selected;
    }
    private static int priority(Plan plan) {
        if (plan.result.status == Status.CONFLICT) return 3;
        if (plan.result.status == Status.SATISFIED) return 1;
        return 2;
    }
    private static final class Selection {
        GregTechResourceOperations.LocalAction owner;
        Plan plan;
        boolean conflict;
    }
    public static boolean canConfigure(Actual actual, Mode mode, ForgeBlockContent content) {
        Plan plan = local(actual, mode, false, content); return plan != null && plan.action != null;
    }
    public static String newMachineProblem(club.heiqi.qz_architect.core.content.SemanticValue target,
        club.heiqi.qz_architect.core.content.SemanticValue observed, ForgeGregTechMachines.Definition definition) {
        if (!definition.profiles.resourceContents(observed).isEmpty()) return "GT新机安装保留旧现场资源";
        try {
            java.util.Set<String> supplied = new java.util.LinkedHashSet<>();
            for (GregTechResourceOperations.LocalAction action : definition.localResourceActions()) {
                action.preflightInstalled(definition, target); supplied.addAll(action.installationKeys(definition));
            }
            club.heiqi.qz_architect.core.content.SemanticValue resources = club.heiqi.qz_architect.core.content.SemanticFields.get(target, "resources");
            if (resources != null) for (String key : resources.propertyValues().keySet()) {
                club.heiqi.qz_architect.core.content.SemanticValue single = club.heiqi.qz_architect.core.content.SemanticFields.with(target, "resources",
                    club.heiqi.qz_architect.core.content.SemanticValue.properties(club.heiqi.qz_architect.core.content.SemanticValue.property(key,
                        club.heiqi.qz_architect.core.content.SemanticFields.get(resources, key))));
                if (!supplied.contains(key) && !definition.profiles.resourceContents(single).isEmpty()) return "GT生存安装缺所属资源供给能力：" + key;
            }
            return "";
        } catch (IOException unavailable) { return unavailable.getMessage(); }
    }
    public static club.heiqi.qz_architect.core.content.SemanticValue installedConfiguration(net.minecraft.tileentity.TileEntity tile,
        club.heiqi.qz_architect.core.content.SemanticValue target, ForgeGregTechMachines.Definition definition) throws IOException {
        try {
            Object meta = tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
            GregTechResourceOperations resources = definition.profiles.resourceOperations(definition);
            if (resources != null) target = resources.configurationState(meta, target);
            for (GregTechResourceOperations.LocalAction action : definition.localResourceActions()) target = action.installedConfiguration(definition, meta, target);
            return target;
        } catch (ReflectiveOperationException failure) { throw new IOException("资源新机固定载体无法读取", failure); }
    }
    public static void applyInstalled(net.minecraft.tileentity.TileEntity tile, club.heiqi.qz_architect.core.content.SemanticValue target,
        ForgeGregTechMachines.Definition definition) throws IOException {
        for (GregTechResourceOperations.LocalAction action : definition.localResourceActions()) action.applyInstalled(tile, target, definition);
    }
    public static Outcome executeLocal(WorldServer world, int[] position, Action action, ForgeBlockContent content, UUID actor, BooleanSupplier live) throws IOException {
        if (action.operation != Operation.INSTALL || action.expected == null || !action.expected.tileEntity) return null;
        try {
            ForgeGregTechMachines.Definition definition = ForgeGregTechMachines.from(content, action.target.interpretation.identity).definition(action.state);
            Selection selected = select(definition, action.expected, Mode.SURVIVAL, action.force, content);
            if (selected.conflict || selected.owner == null && selected.plan != null && selected.plan.result.status != Status.SATISFIED)
                return GregTechResourceCoordinator.quoteFailure(world, position, action, content, actor, live, new IOException(selected.plan.result.reason));
            return selected.owner == null ? null : GregTechResourceCoordinator.execute(selected.owner, world, position, action, content, actor, live);
        } catch (IOException | RuntimeException failure) {
            return GregTechResourceCoordinator.quoteFailure(world, position, action, content, actor, live, failure);
        }
    }
}
