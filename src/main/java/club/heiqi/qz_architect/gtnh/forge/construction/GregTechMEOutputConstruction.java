package club.heiqi.qz_architect.gtnh.forge.construction;

import java.io.IOException;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations.LocalAction;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations.LocalContext;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations.Session;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations.WriteBoundary;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations.Uncertain;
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
        ForgeGregTechMachines.Definition definition = ForgeGregTechMachines.from(content, target.identity).definition(target.state);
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
    public static LocalAction action(GregTechMEOutputStore store) {
        return new LocalAction() {
            public ConstructionCapability.Plan quote(Actual actual, Mode mode, boolean force, ForgeBlockContent content) throws IOException {
                return localPlan(store, actual, mode, force, content);
            }
            public List<Session> prepare(LocalContext context) throws IOException {
                store.preflightConfiguration(context.definition, context.target(), context.meta);
                SemanticValue held = store.read(context.meta);
                boolean configure = !Objects.equals(configuration(store, context.target()), configuration(store, context.before.state));
                GregTechMEOutputStore.Session prepared = store.prepare(context.meta, context.target());
                return Collections.singletonList(new Session() {
                    public List<Material> materials() { return prepared.materials(); }
                    public List<Material> write(WriteBoundary boundary) throws IOException {
                        GregTechMEOutputStore.Session current = prepared;
                        if (configure) {
                            context.configure(store.configurationState(context.meta, context.target()), boundary);
                            if (!held.equals(store.read(context.meta))) throw new Uncertain("ME配置改变已持有cache");
                            current = store.prepare(context.meta, context.target());
                        }
                        boundary.check(); return current.write(boundary);
                    }
                    public boolean verify(LocalContext current, Interpretation after) throws IOException {
                        return GregTechConstructionSite.sameMaterials(context.action.materials, store.materials(store.resource(after.state), held));
                    }
                });
            }
        };
    }
    public static ConstructionCapability.Outcome executeLocal(GregTechMEOutputStore store, WorldServer world, int[] p, ConstructionCapability.Action action,
        ForgeBlockContent content, UUID actor, BooleanSupplier live) throws IOException {
        return GregTechResourceCoordinator.execute(action(store), world, p, action, content, actor, live);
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
            && tile.getClass().getMethod("getMetaTileEntity").invoke(tile) == meta && GregTechConstructionSite.owner(tile, actor) && GregTechConstructionSite.player(world, actor) != null;
    }
    private static SemanticValue configuration(GregTechMEOutputStore store, SemanticValue state) { return GregTechMetaProfiles.values(state, store.configurationId()); }
    private static SemanticValue remainder(GregTechMEOutputStore store, SemanticValue state) {
        SemanticValue profiles = SemanticFields.without(SemanticFields.get(state, "profiles"), store.configurationId());
        state = profiles == null || profiles.propertyValues().isEmpty() ? SemanticFields.without(state, "profiles") : SemanticFields.with(state, "profiles", profiles);
        SemanticValue resources = SemanticFields.without(SemanticFields.get(state, "resources"), store.resourceKey());
        return SemanticFields.with(state, "resources", resources);
    }
    private static ConstructionCapability.Plan unsupported(String problem) { return new ConstructionCapability.Plan(Result.of(Status.UNSUPPORTED, problem), null); }
    private static ConstructionCapability.Outcome unchanged(String problem) { return new ConstructionCapability.Outcome(ConstructionCapability.Disposition.UNCHANGED, false, Collections.emptyList(), Collections.emptyList(), problem); }
    private static ConstructionCapability.Outcome unknown(String problem, Throwable cause) { return new ConstructionCapability.Outcome(ConstructionCapability.Disposition.UNKNOWN, false, Collections.emptyList(), Collections.emptyList(), problem, cause); }
}
