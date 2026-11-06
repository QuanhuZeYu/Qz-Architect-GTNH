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
            ForgeGregTechMachines.Definition definition = ForgeGregTechMachines.from(content).definition(actual.target.interpretation.state);
            GregTechResourceOperations owner = definition.profiles.resourceOperations(definition);
            return owner == null ? null : owner.plan(actual, mode, force, content);
        } catch (ForgeBlockContent.HostEncodingGap gap) { return new Plan(Result.of(Status.UNSUPPORTED, gap.getMessage()), null); }
        catch (IOException failure) { throw new IllegalArgumentException("GT所属资源规划失败", failure); }
    }
    public static boolean canConfigure(Actual actual, Mode mode, ForgeBlockContent content) {
        Plan plan = local(actual, mode, false, content); return plan != null && plan.action != null;
    }
    public static Outcome executeLocal(WorldServer world, int[] position, Action action, ForgeBlockContent content, UUID actor, BooleanSupplier live) throws IOException {
        ForgeGregTechMachines.Definition definition = ForgeGregTechMachines.from(content).definition(action.state);
        GregTechResourceOperations owner = definition.profiles.resourceOperations(definition);
        return owner == null ? null : owner.execute(world, position, action, content, actor, live);
    }
}
