package club.heiqi.qz_architect.gtnh.forge.construction;

import java.io.IOException;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations.LocalAction;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations.LocalContext;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations.Session;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations.WriteBoundary;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations.Uncertain;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;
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
    public LocalAction action(PaidConfiguration resources) {
        return new LocalAction() {
            public Plan quote(Actual actual, Mode mode, boolean force, ForgeBlockContent content) throws IOException {
                return plan(actual, mode, force, resources);
            }
            public List<Session> prepare(LocalContext context) throws IOException {
                if (!resources.available(context.definition) || resources.meta(context.tile) != context.meta) throw new IOException("付费配置固定能力变化");
                SemanticValue held = resource(context.before.state);
                List<Material> used = resources.additions(resource(context.target()), held);
                resources.prepare(context.meta, context.target(), held);
                if (!held.equals(resources.observe(context.meta))) throw new Uncertain("付费配置只读准备改变已持有资源");
                return Collections.singletonList(new Session() {
                    public List<Material> materials() { return used; }
                    public List<Material> write(WriteBoundary boundary) throws IOException {
                        resources.writePaid(context.meta, context.target(), boundary);
                        context.configure(resources.configurationState(context.meta, context.target()), boundary);
                        return used;
                    }
                    public boolean verify(LocalContext current, Interpretation after) {
                        return resources.covers(resource(context.target()), resource(after.state))
                            && GregTechConstructionSite.sameMaterials(used, resources.additions(resource(after.state), held));
                    }
                });
            }
            public boolean delivered(LocalContext context, Interpretation after) {
                return remainder(context.action.target.interpretation.comparisonState()).equals(remainder(after.comparisonState()))
                    && cfg(context.target()).equals(cfg(after.state));
            }
        };
    }
    public Outcome execute(WorldServer world, int[] p, Action action, ForgeBlockContent content, UUID actor, BooleanSupplier live, PaidConfiguration resources) throws IOException {
        return GregTechResourceCoordinator.execute(action(resources), world, p, action, content, actor, live);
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
