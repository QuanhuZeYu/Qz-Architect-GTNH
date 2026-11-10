package club.heiqi.qz_architect.gtnh.forge.construction;

import java.io.IOException;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations.LocalAction;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations.LocalContext;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations.Session;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations.WriteBoundary;
import java.util.Arrays;
import java.util.Collections;
import java.util.Objects;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Action;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Plan;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Placement;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Operation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Actual;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.construction.ConstructionData.Result;
import club.heiqi.qz_architect.core.construction.ConstructionData.Status;
import club.heiqi.qz_architect.core.construction.ConstructionStatus.Mode;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechFluidMaterials;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechFluidContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** MIT；资源差量位于整机/盖板wrapper之外，只借共同INSTALL与预扣，避免被改回整机材料。 */
public final class GregTechFluidConstruction {
    private GregTechFluidConstruction() {}
    private static Plan local(Actual actual, Mode mode, boolean force, ForgeBlockContent content) {
        if (mode != Mode.SURVIVAL || actual == null || actual.target == null || actual.target.interpretation == null
            || !actual.tileEntity || actual.state == null) return null;
        Interpretation target = actual.target.interpretation;
        if (!actual.identity.equals(target.identity) || !Objects.equals(SemanticFields.text(target.state, "machine"), SemanticFields.text(actual.state, "machine"))) return null;
        if (GregTechFluidContent.input(target.state) == null && GregTechFluidContent.input(actual.state) == null) return null;
        try {
            ForgeGregTechMachines.Definition definition = ForgeGregTechMachines.from(content, target.identity).definition(target.state);
            if (definition.fluidTank == null) return null;
            if (!target.semanticComplete || !target.problem.isEmpty() || !actual.problem.isEmpty())
                return unsupported("流体资源动作需要完整目标与现场解释");
            if (!actual.members.isEmpty() || !actual.target.members.isEmpty()) return unsupported("流体资源只受理标准单槽仓");
            if (GregTechMetaResources.resource(target.state, "fluids") == null) return null;
            definition.fluidTank.require(target.state); definition.fluidTank.require(actual.state);
            String profileId = definition.fluidTank.configurationId();
            if (!Objects.equals(remainder(target.comparisonState(), profileId), remainder(actual.state, profileId))) return null;
            boolean configuration = !Objects.equals(profile(target.state, profileId), profile(actual.state, profileId));
            long delta = delta(target.state, actual.state);
            if (delta < 0) return new Plan(Result.of(Status.CONFLICT, "保留异种流体、完整tag不同或多于目标的现场标准仓流体槽"), null);
            if (delta == 0 && !Objects.equals(GregTechFluidContent.input(target.state), GregTechFluidContent.input(actual.state)))
                return unsupported("单槽零量资料/存在性变更需创造精确恢复，生存保留现场");
            if (delta == 0) return configuration ? null : new Plan(Result.of(Status.SATISFIED, "标准仓流体量已满足目标"), null);
            definition.fluidTank.requireSurvival(target.state);
            Material material = GregTechFluidMaterials.material(GregTechFluidContent.input(target.state), delta);
            return new Plan(new Result(Status.NEEDED, material, "仅补齐标准仓流体正差量"),
                new Action(Operation.INSTALL, Collections.singletonList(new Placement(actual.target, actual.identity, target.state, true, actual)),
                    force, Collections.singletonList(material), Collections.emptyList()));
        } catch (ForgeBlockContent.HostEncodingGap gap) { return unsupported(gap.getMessage()); }
        catch (IOException invalid) { return unsupported("流体材料规范无效：" + invalid.getMessage()); }
    }

    public static LocalAction action() { return LOCAL; }
    private static final LocalAction LOCAL = new LocalAction() {
        public java.util.Set<String> installationKeys(ForgeGregTechMachines.Definition definition) { return Collections.singleton("fluids"); }
        public void preflightInstalled(ForgeGregTechMachines.Definition definition, SemanticValue target) throws IOException { definition.fluidTank.requireSurvival(target); }

        public void applyInstalled(TileEntity tile, SemanticValue target, ForgeGregTechMachines.Definition definition) throws IOException {
            try { GregTechFluidConstruction.applyInstalled(tile, target, definition); }
            catch (ReflectiveOperationException failure) { throw new IOException("新机标准罐身份读取失败", failure); }
        }
        public Plan quote(Actual actual, Mode mode, boolean force, ForgeBlockContent content) { return local(actual, mode, force, content); }
        public java.util.List<Session> prepare(LocalContext context) throws IOException {
            context.definition.fluidTank.preflightConfiguration(context.definition, context.target(), context.meta);
            long amount = delta(context.target(), context.before.comparisonState());
            String id = context.definition.fluidTank.configurationId();
            boolean configure = !Objects.equals(profile(context.target(), id), profile(context.before.state, id));
            if (context.definition.fluidTank.delta(context.meta, context.target()) != amount) throw new IOException("标准仓准备时差量变化");
            return Collections.singletonList(new Session() {
                public java.util.List<Material> materials() throws IOException { return Collections.singletonList(GregTechFluidMaterials.material(GregTechFluidContent.input(context.target()), amount)); }
                public void preflight() throws IOException { if (!configure) context.definition.fluidTank.prepare(context.meta, context.target(), amount); }
                public java.util.List<Material> write(WriteBoundary boundary) throws IOException {
                    if (configure) context.configure(context.target(), boundary);
                    context.definition.fluidTank.prepare(context.meta, context.target(), amount);
                    boundary.begin(); context.definition.fluidTank.write(context.meta, context.target(), amount);
                    return materials();
                }
            });
        }
    };

    /** 原生安装成功后的资源写入；新机必须为空，不把原有资源抵扣到已预扣的整份目标上。 */
    public static void applyInstalled(TileEntity tile, SemanticValue state, ForgeGregTechMachines.Definition definition) throws IOException, ReflectiveOperationException {
        if (GregTechMetaResources.resource(state,"fluids")==null) return;
        club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations owner = definition.profiles.resourceOperations(definition);
        if (owner != null && owner.builtinResourceKeys().contains("fluids")) return;
        if (definition.fluidTank != null && definition.fluidTank.digital()) {
            Object meta = tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
            definition.fluidTank.applyInstalled(meta, state);
            return;
        }
        if (GregTechFluidContent.input(state) == null) return;
        if (definition.fluidTank == null) throw new IOException("新机没有固定流体资源承载能力");
        Object meta = tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
        long amount = GregTechFluidContent.amount(state);
        if (definition.fluidTank.delta(meta, state) != amount) throw new IOException("新机标准仓流体槽并非空槽，保留已预扣目标量");
        definition.fluidTank.prepare(meta, state, amount);
        definition.fluidTank.write(meta, state, amount);
    }

    /** 当前只接受同规范正差量；空目标、过量和不同完整tag均不抽走现场资源。 */
    private static long delta(SemanticValue target, SemanticValue observed) throws IOException {
        SemanticValue wanted = GregTechFluidContent.input(target), current = GregTechFluidContent.input(observed);
        long desired = GregTechFluidContent.amount(target), held = GregTechFluidContent.amount(observed);
        if (current != null && (wanted == null || !Arrays.equals(GregTechFluidMaterials.data(wanted), GregTechFluidMaterials.data(current)))) return -1;
        return desired < held ? -1 : desired - held;
    }
    private static SemanticValue profile(SemanticValue state, String id) {
        return club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles.values(state, id);
    }
    private static SemanticValue remainder(SemanticValue state, String profileId) {
        SemanticValue profiles = SemanticFields.get(state, "profiles");
        if (profiles != null) {
            profiles = SemanticFields.without(profiles, profileId);
            state = profiles.propertyValues().isEmpty() ? SemanticFields.without(state, "profiles") : SemanticFields.with(state, "profiles", profiles);
        }
        SemanticValue resources = SemanticFields.get(state, "resources");
        if (resources == null) return state;
        SemanticValue fluids = SemanticFields.get(resources, "fluids");
        if (fluids != null) resources = SemanticFields.with(resources, "fluids", SemanticFields.without(fluids, "input"));
        return SemanticFields.with(state, "resources", resources);
    }
    private static Plan unsupported(String reason) { return new Plan(Result.of(Status.UNSUPPORTED, reason), null); }
}
