package club.heiqi.qz_architect.gtnh.forge.construction;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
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
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechFluidMaterials;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechFluidContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** MIT；资源差量位于整机/盖板wrapper之外，只借共同INSTALL与预扣，避免被改回整机材料。 */
public final class GregTechFluidConstruction implements ConstructionCapability {
    private final ConstructionCapability delegate;
    private final ForgeBlockContent content;
    public GregTechFluidConstruction(ConstructionCapability delegate, ForgeBlockContent content) {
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
    public static boolean canConfigure(Actual actual, Mode mode, ForgeBlockContent content) {
        Plan local = local(actual, mode, false, content);
        return local != null && local.action != null;
    }
    private static Plan local(Actual actual, Mode mode, boolean force, ForgeBlockContent content) {
        Plan multi=GregTechMultiFluidConstruction.local(actual,mode,force,content);if(multi!=null)return multi;
        if (mode != Mode.SURVIVAL || actual == null || actual.target == null || actual.target.interpretation == null
            || !actual.tileEntity || actual.state == null) return null;
        Interpretation target = actual.target.interpretation;
        if (!actual.identity.equals(target.identity) || !Objects.equals(SemanticFields.text(target.state, "machine"), SemanticFields.text(actual.state, "machine"))) return null;
        if (GregTechFluidContent.input(target.state) == null && GregTechFluidContent.input(actual.state) == null) return null;
        try {
            ForgeGregTechMachines.Definition definition = ForgeGregTechMachines.from(content).definition(target.state);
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

    public static Outcome executeLocal(WorldServer world, int[] p, Action action, ForgeBlockContent content, UUID actor, BooleanSupplier live) throws IOException {
        Outcome multi=GregTechMultiFluidConstruction.execute(world,p,action,content,actor,live);if(multi!=null)return multi;
        try { if (!owns(action, content)) return null; }
        catch (IOException | RuntimeException failure) {
            return new Outcome(Disposition.UNCHANGED, false, Collections.emptyList(), Collections.emptyList(),
                "单槽资源归属只读核对失败", ForgeGregTechMachines.cause(failure));
        }
        if (action.placements.size() != 1 || action.materials.size() != 1 || actor == null || !live.getAsBoolean() || !action.returned.isEmpty()
            || action.target.interpretation == null || !Objects.equals(action.state, action.target.interpretation.state)) return unchanged("流体资源行动或授权不完整");
        TileEntity tile = world.getTileEntity(p[0], p[1], p[2]);
        ForgeGregTechMachines machines = ForgeGregTechMachines.from(content);
        ForgeGregTechMachines.Definition definition;
        Object meta;
        long amount;
        boolean configuration;
        try {
            definition = machines.definition(action.state);
            if (definition.fluidTank == null || tile == null || !definition.matches(tile) || !GregTechConstructionSite.owner(tile, actor)
                || GregTechConstructionSite.player(world, actor) == null) return unchanged("流体资源所属机器或玩家已变化");
            Interpretation before = GregTechConstructionSite.observe(world, p, tile, action, content);
            if (before == null || !before.semanticComplete || !before.problem.isEmpty()
                || !action.expected.identity.equals(before.identity) || world.getBlockMetadata(p[0], p[1], p[2]) != action.expected.sourceToken
                || !Objects.equals(action.expected.state, before.comparisonState())) return unchanged("流体资源expected现场已变化");
            Plan checked = local(new Actual(action.target, before.identity, before.comparisonState(), action.expected.sourceToken,
                true, action.expected.solidSupport, Collections.emptyList(), false, before.problem), Mode.SURVIVAL, action.force, content);
            if (checked == null || checked.action == null || !same(action.materials.get(0), checked.action.materials.get(0)))
                return unchanged("流体资源差量与共同预扣材料不符");
            amount = checked.action.materials.get(0).count;
            meta = tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
            definition.fluidTank.preflightConfiguration(definition, action.state, meta);
            String profileId = definition.fluidTank.configurationId();
            configuration = !Objects.equals(profile(action.state, profileId), profile(before.state, profileId));
            // 配置一致时原fill(false)仍在只读边界；需要目标配置时延后到配置写入之后。
            if (!configuration) definition.fluidTank.prepare(meta, action.state, amount);
            if (definition.fluidTank.delta(meta, action.state) != amount || !live.getAsBoolean() || tile != world.getTileEntity(p[0], p[1], p[2])
                || !GregTechConstructionSite.owner(tile, actor)) return unchanged("标准仓流体槽写入前差量或授权变化");
        } catch (club.heiqi.qz_architect.gtnh.forge.content.GregTechFluidStore.Uncertain mutation) { return unknown("标准仓只读模拟改变现场或无法回证，保留全部预扣", mutation); }
        catch (ForgeBlockContent.HostEncodingGap gap) { return unchanged(gap.getMessage()); }
        catch (ReflectiveOperationException | IOException | RuntimeException error) {
            return new Outcome(Disposition.UNCHANGED, false, Collections.emptyList(), Collections.emptyList(),
                "标准仓流体槽只读预检失败，未发起写入", ForgeGregTechMachines.cause(error));
        }
        try {
            if (configuration) {
                // 第一次配置写入即进入UNKNOWN边界；不临时改配再回滚伪装为只读预检。
                machines.configureBound(tile, action.state);
                if (!live.getAsBoolean() || tile != world.getTileEntity(p[0], p[1], p[2]) || !definition.matches(tile) || !GregTechConstructionSite.owner(tile, actor))
                    return unknown("标准仓目标配置后现场或授权变化", null);
                definition.fluidTank.prepare(meta, action.state, amount);
            }
            definition.fluidTank.write(meta, action.state, amount);
            tile.markDirty(); world.markBlockForUpdate(p[0], p[1], p[2]);
            Interpretation after = GregTechConstructionSite.observe(world, p, tile, action, content);
            if (!live.getAsBoolean() || tile != world.getTileEntity(p[0], p[1], p[2]) || !definition.matches(tile) || !GregTechConstructionSite.owner(tile, actor)
                || after == null || !after.semanticComplete || !after.problem.isEmpty()
                || !Objects.equals(action.target.interpretation.comparisonState(), after.comparisonState())) return unknown("标准仓流体槽写后现场或正式读回不符", null);
            return new Outcome(Disposition.APPLIED, true, action.materials, Collections.emptyList(), "标准仓流体资源差量已写入");
        } catch (ReflectiveOperationException | IOException | RuntimeException error) { return unknown("标准仓流体槽写入已发起，保留共同预扣", ForgeGregTechMachines.cause(error)); }
    }

    /** 单槽动作由固定能力及语义差异认领，材料身份仅在完整预扣核对时使用。 */
    private static boolean owns(Action action, ForgeBlockContent content) throws IOException {
        if (action.operation != Operation.INSTALL || action.expected == null || !action.expected.tileEntity || action.expected.state == null
            || action.target.interpretation == null || !action.identity.equals(action.expected.identity)
            || !Objects.equals(SemanticFields.text(action.state, "machine"), SemanticFields.text(action.expected.state, "machine"))) return false;
        ForgeGregTechMachines.Definition definition = ForgeGregTechMachines.from(content).definition(action.state);
        club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations owner = definition.profiles.resourceOperations(definition);
        return definition.fluidTank != null && (owner == null || !owner.builtinResourceKeys().contains("fluids"))
            && !Objects.equals(GregTechFluidContent.input(action.state), GregTechFluidContent.input(action.expected.state));
    }

    /** 原生安装成功后的资源写入；新机必须为空，不把原有资源抵扣到已预扣的整份目标上。 */
    public static void applyInstalled(TileEntity tile, SemanticValue state, ForgeGregTechMachines.Definition definition) throws IOException, ReflectiveOperationException {
        if (GregTechMetaResources.resource(state,"fluids")==null) return;
        club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations owner = definition.profiles.resourceOperations(definition);
        if (owner != null && owner.builtinResourceKeys().contains("fluids")) return;
        if(definition.multiInput!=null){GregTechMultiFluidConstruction.applyInstalled(tile,state,definition);return;}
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
    private static boolean same(Material a, Material b) {
        return a.identity.equals(b.identity) && a.damage == b.damage && a.count == b.count && Arrays.equals(a.data(), b.data());
    }
    private static Plan unsupported(String reason) { return new Plan(Result.of(Status.UNSUPPORTED, reason), null); }
    private static Outcome unchanged(String reason) { return new Outcome(Disposition.UNCHANGED, false, Collections.emptyList(), Collections.emptyList(), reason); }
    private static Outcome unknown(String reason, Throwable error) { return new Outcome(Disposition.UNKNOWN, false, Collections.emptyList(), Collections.emptyList(), reason, error); }
}
