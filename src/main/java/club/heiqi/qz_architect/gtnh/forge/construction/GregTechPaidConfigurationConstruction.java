package club.heiqi.qz_architect.gtnh.forge.construction;

import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.entity.player.EntityPlayer;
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
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations.PaidConfiguration;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 配置实物先沿INSTALL正差预扣和正常写槽，再配置并回证；固定事实归所属owner。 */
public final class GregTechPaidConfigurationConstruction {
    private final String resourceKey, configurationProfileId, label, resourceName, satisfied, needed;
    public GregTechPaidConfigurationConstruction(String resourceKey, String configurationProfileId, String label, String resourceName, String satisfied, String needed) {
        this.resourceKey = resourceKey; this.configurationProfileId = configurationProfileId;
        this.label = label; this.resourceName = resourceName; this.satisfied = satisfied; this.needed = needed;
    }
    public Plan plan(Actual actual, Mode mode, boolean force, PaidConfiguration resources) throws IOException {
        if (mode != Mode.SURVIVAL || actual == null || actual.target == null || actual.target.interpretation == null || !actual.tileEntity || actual.state == null) return null;
        Interpretation target = actual.target.interpretation;
        if (resource(target.state) == null || !actual.identity.equals(target.identity)
            || !resources.acceptsMachine(actual.state)) return null;
        if (!target.semanticComplete || !target.problem.isEmpty() || !actual.problem.isEmpty()) return unsupported(label + "需要完整目标与现场资源解释");
        if (!actual.members.isEmpty() || !actual.target.members.isEmpty()) return unsupported(label + "仅受理单主体owner");
        if (!remainder(target.comparisonState()).equals(remainder(actual.state))) return null;
        try {
            resources.validateMergedTarget(target.state, resource(actual.state));
            List<Material> delta = resources.additions(resource(target.state), resource(actual.state));
            if (delta.isEmpty() && cfg(target.state).equals(cfg(actual.state))) return new Plan(Result.of(Status.SATISFIED, satisfied), null);
            return new Plan(Result.of(Status.NEEDED, needed), new Action(Operation.INSTALL,
                Collections.singletonList(new Placement(actual.target, actual.identity, target.state, true, actual)), force, delta, Collections.emptyList()));
        } catch (IllegalArgumentException | ArithmeticException conflict) { return new Plan(Result.of(Status.CONFLICT, conflict.getMessage()), null); }
    }
    public Outcome execute(WorldServer world, int[] p, Action action, ForgeBlockContent content, UUID actor, BooleanSupplier live, PaidConfiguration resources) throws IOException {
        if (action.operation != Operation.INSTALL || action.expected == null || !action.expected.tileEntity || resource(action.state) == null) return null;
        if (action.placements.size() != 1 || actor == null || !live.getAsBoolean() || !action.returned.isEmpty() || action.target.interpretation == null
            || !action.target.interpretation.semanticComplete || !action.target.interpretation.problem.isEmpty() || !action.state.equals(action.target.interpretation.state)) return unchanged(label + "行动、授权或目标失效");
        ForgeGregTechMachines machines = ForgeGregTechMachines.from(content); TileEntity tile = world.getTileEntity(p[0], p[1], p[2]);
        ForgeGregTechMachines.Definition definition; Object meta; SemanticValue beforeResource; List<Material> used; EntityPlayer player;
        try {
            definition = machines.definition(action.state); player = GregTechConstructionSite.player(world, actor);
            if (!resources.available(definition) || tile == null || !definition.matches(tile) || !GregTechConstructionSite.owner(tile, actor) || player == null) return unchanged(label + "原型、现场归属或玩家失效");
            Interpretation before = GregTechConstructionSite.observe(world, p, tile, action, content);
            if (before == null || !before.semanticComplete || !before.problem.isEmpty() || !action.expected.identity.equals(before.identity)
                || world.getBlockMetadata(p[0], p[1], p[2]) != action.expected.sourceToken || !action.expected.state.equals(before.comparisonState())) return unchanged(label + "expected正式状态已变化");
            if (!remainder(action.target.interpretation.comparisonState()).equals(remainder(before.comparisonState()))) return unchanged(label + "其它正式配置已变化");
            beforeResource = resource(before.state);
            used = resources.additions(resource(action.state), beforeResource);
            if (!GregTechConstructionSite.sameMaterials(used, action.materials)) return unchanged(label + "共同预扣与完整key正差不符");
            meta = resources.meta(tile); resources.prepare(meta, action.state, beforeResource);
            if (!live.getAsBoolean() || tile != world.getTileEntity(p[0], p[1], p[2]) || !GregTechConstructionSite.owner(tile, actor) || !beforeResource.equals(resources.observe(meta))) return unchanged(label + "原生资格检查后现场或授权变化");
        } catch (ForgeBlockContent.HostEncodingGap | IllegalArgumentException | ArithmeticException unavailable) { return unchanged(unavailable.getMessage()); }
        catch (ReflectiveOperationException unavailable) { throw new IOException(label + "只读身份检查失败", ForgeGregTechMachines.cause(unavailable)); }
        try {
            // 从writePaid调用开始沿UNKNOWN保留预扣；其内部预检失败也保持原边界。
            resources.writePaid(meta, action.state);
            machines.configureBound(tile, resources.configurationState(meta, action.state), player);
            tile.markDirty(); world.markBlockForUpdate(p[0], p[1], p[2]);
            if (!live.getAsBoolean() || tile != world.getTileEntity(p[0], p[1], p[2]) || !definition.matches(tile) || !GregTechConstructionSite.owner(tile, actor)) return unknown(label + "写后现场或授权变化", null);
            Interpretation after = GregTechConstructionSite.observe(world, p, tile, action, content);
            if (after == null || !after.semanticComplete || !after.problem.isEmpty() || !remainder(action.target.interpretation.comparisonState()).equals(remainder(after.comparisonState())) || !cfg(action.state).equals(cfg(after.state)) || !resources.covers(resource(action.state), resource(after.state))) return unknown(label + "配置与完整" + resourceName + "资源未读回", null);
            if (!GregTechConstructionSite.sameMaterials(used, resources.additions(resource(after.state), beforeResource))) return unknown(label + "实际" + resourceName + "增量与预扣不符", null);
            return new Outcome(Disposition.APPLIED, true, used, Collections.emptyList(), label + "正常配置与" + resourceName + "正差已确认");
        } catch (IOException | ReflectiveOperationException | RuntimeException failure) { return unknown(label + "写入已开始，保留预扣与现场", ForgeGregTechMachines.cause(failure)); }
    }
    private SemanticValue resource(SemanticValue state) { return GregTechMetaResources.resource(state, resourceKey); }
    private SemanticValue cfg(SemanticValue state) { return GregTechMetaProfiles.values(state, configurationProfileId); }
    public SemanticValue configurationState(Object meta, SemanticValue target, PaidConfiguration resources) throws IOException {
        return SemanticFields.with(target, "resources", SemanticFields.with(SemanticFields.get(target, "resources"), resourceKey, resources.observe(meta)));
    }
    private SemanticValue remainder(SemanticValue state) {
        SemanticValue resources = SemanticFields.get(state, "resources");
        if (resources != null) state = SemanticFields.with(state, "resources", SemanticFields.without(resources, resourceKey));
        SemanticValue profiles = SemanticFields.get(state, "profiles");
        if (profiles != null) { profiles = SemanticFields.without(profiles, configurationProfileId); state = profiles.propertyValues().isEmpty() ? SemanticFields.without(state, "profiles") : SemanticFields.with(state, "profiles", profiles); }
        return state;
    }
    private static Plan unsupported(String reason) { return new Plan(Result.of(Status.UNSUPPORTED, reason), null); }
    private static Outcome unchanged(String reason) { return new Outcome(Disposition.UNCHANGED, false, Collections.emptyList(), Collections.emptyList(), reason); }
    private static Outcome unknown(String reason, Throwable failure) { return new Outcome(Disposition.UNKNOWN, false, Collections.emptyList(), Collections.emptyList(), reason, failure); }
}
