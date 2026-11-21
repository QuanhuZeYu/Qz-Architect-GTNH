package club.heiqi.qz_architect.gtnh.forge.construction;

import java.io.IOException;
import java.util.Collections;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;
import club.heiqi.qz_architect.core.construction.ConstructionCapability;
import club.heiqi.qz_architect.core.construction.ConstructionData.Actual;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Result;
import club.heiqi.qz_architect.core.construction.ConstructionData.Status;
import club.heiqi.qz_architect.core.construction.ConstructionStatus.Mode;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAlignmentProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCoverState;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMachineModeProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMultiblockProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHatchProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDigitalTankProfile;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechDigitalTankBinding;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechHatchBindings;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechDroneBinding;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDroneProfiles;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechAlignmentBinding;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechConfiguration;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechCoverContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 已核控制器和标准仓室只配置明确profile差异；成品、附件和真实库存保持共同职责。 */
public final class GregTechMetaConfigurationConstruction implements ConstructionCapability {
    private static final String[] CONFIGURATION_PROFILES = {GregTechAlignmentProfile.ID, GregTechMultiblockProfile.ID,
        GregTechHatchProfiles.FLUID_INPUT_ID,
        GregTechHatchProfiles.FLUID_OUTPUT_ID, GregTechHatchProfiles.ITEM_OUTPUT_ID, GregTechDigitalTankProfile.ID,
        GregTechDroneProfiles.CENTRE_ID, GregTechDroneProfiles.DOWNLINK_ID};
    /** 由源adapter传入其固定Definition.profiles.preflight，不重新取LIVE注册或创建默认binding。 */
    public interface Preflight {
        void check(ForgeGregTechMachines.Definition definition, SemanticValue state, Object meta) throws IOException;
    }
    private final ConstructionCapability delegate;
    private final ForgeBlockContent content;
    private final Preflight preflight;
    public GregTechMetaConfigurationConstruction(ConstructionCapability delegate, ForgeBlockContent content, Preflight preflight) {
        this.delegate = Objects.requireNonNull(delegate); this.content = Objects.requireNonNull(content); this.preflight = Objects.requireNonNull(preflight);
    }
    @Override public Result compare(ContentRecord target, Actual actual, Mode mode) { return plan(target, actual, mode, false).result; }
    @Override public Plan plan(ContentRecord target, Actual actual, Mode mode, boolean force) {
        Plan local = local(actual, mode, force, content, preflight);
        return local == null ? delegate.plan(target, actual, mode, force) : local;
    }
    @Override public Plan planStatic(ContentRecord target, Actual actual, Mode mode, boolean force) {
        Plan local = local(actual, mode, force, content, preflight);
        return local == null ? delegate.planStatic(target, actual, mode, force) : local;
    }
    /** null表示交还盖板/主体职责；仅已声明的控制器或仓室profile变化且其它正式维度相同才受理。 */
    public static Plan local(Actual actual, Mode mode, boolean force, ForgeBlockContent content, Preflight preflight) {
        if (actual == null || actual.target == null || actual.target.interpretation == null) return null;
        Interpretation intent = actual.target.interpretation;
        if (mode == null || mode != Mode.SURVIVAL && mode != Mode.CREATIVE) return null;
        try {
            ForgeGregTechMachines.Definition definition = ForgeGregTechMachines.from(content, intent.identity).definition(intent.state);
            String direct = mode == Mode.CREATIVE ? definition.profiles.creativeDirectProfile(definition) : null;
            boolean controllerDirect = club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMultiblockProfile.ID.equals(direct);
            // 空位与异型不属于同实例配置，由下层完整恢复保留原有创建/替换边界。
            if (controllerDirect && (actual.state == null || !actual.tileEntity || !actual.identity.equals(intent.identity)
                || !Objects.equals(SemanticFields.text(intent.state, "machine"), SemanticFields.text(actual.state, "machine")))) return null;
            if (direct != null) {
                if (!intent.semanticComplete || !intent.problem.isEmpty()) return unsupported(intent.problem.isEmpty() ? "GT目标正式配置不完整" : intent.problem);
                if (!actual.problem.isEmpty()) return unsupported(actual.problem);
                if (!actual.members.isEmpty() || !actual.target.members.isEmpty()) return unsupported("GT配置仅受理完整单体控制器");
                if (actual.state == null || !actual.tileEntity || !actual.identity.equals(intent.identity))
                    return unsupported("GT创造直配需要同型现场载体；新建或替换请使用完整恢复");
                if (!ForgeGregTechMachines.sameCreativeDirectRemainder(directComparison(intent.comparisonState(), definition, controllerDirect),
                    directComparison(actual.state, definition, controllerDirect), direct))
                    return unsupported("GT创造直配只允许改变所属配置，现场其它正式状态须一致");
                if (intent.comparisonState().equals(actual.state)) return new Plan(Result.of(Status.SATISFIED, ""), null);
            } else if (actual.state == null || !actual.tileEntity || !actual.identity.equals(intent.identity)) return null;
            if (!changed(intent.state, actual.state, definition)) return null;
            if (!declared(intent.state,definition) || !declared(actual.state,definition)) return null;
            if (!intent.semanticComplete || !intent.problem.isEmpty()) return unsupported(intent.problem);
            if (!actual.problem.isEmpty()) return unsupported(actual.problem);
            if (!actual.members.isEmpty() || !actual.target.members.isEmpty()) return unsupported("GT配置仅受理完整单体控制器");
            if (direct != null) {
                if (GregTechMetaProfiles.values(intent.state, direct) == null || GregTechMetaProfiles.values(actual.state, direct) == null)
                    return unsupported("GT创造直配需要完整所属配置");
            } else {
                if (mode == Mode.CREATIVE && !definition.profiles.permitsReload(GregTechConfiguration.Role.EXISTING_LOAD))
                    return unsupported("GT所属配置不支持创造原位重载；可用生存配置或完整恢复");
                if (!Objects.equals(remainder(intent.comparisonState(), definition), remainder(actual.state, definition))) return null;
            }
            String supported = supported(definition, intent.state);
            if (!supported.isEmpty()) return unsupported(supported);
            if (mode == Mode.CREATIVE && direct == null && (GregTechDroneBinding.isCentre(definition.prototype()) || GregTechDroneBinding.isDownlink(definition.prototype())))
                return unsupported("GT Drone创造原位配置尚缺保留原MTE生命周期的宿主入口；生存同资源配置可用");
            String frontProblem = GregTechCoverContent.retainedFrontProblem(definition, actual.state, intent.state);
            if (!frontProblem.isEmpty()) return unsupported(frontProblem);
            preflight.check(definition, intent.state, null);
            return new Plan(Result.of(Status.NEEDED, "GT主体、资源与附件一致，仅配置已声明控制器或仓室字段"),
                new Action(Operation.INSTALL, Collections.singletonList(new Placement(actual.target, actual.identity, intent.state, true, actual)), force,
                    Collections.emptyList(), Collections.emptyList()));
        } catch (ForgeBlockContent.HostEncodingGap gap) { return unsupported(gap.getMessage()); }
        catch (IOException error) { throw new IllegalArgumentException("GT配置对象配置预检失败", error); }
    }
    public static boolean canConfigure(Actual actual, Mode mode, ForgeBlockContent content, Preflight preflight) {
        Plan plan = local(actual, mode, false, content, preflight);
        return plan != null && plan.action != null;
    }
    /** 生存custom入口先于盖板与新机分派；共同宿主已核区块、权限、expected，此处写前后再核。 */
    public static Outcome executeLocal(WorldServer world, int[] p, Action action, ForgeBlockContent content, UUID actor,
        BooleanSupplier live, Preflight preflight) throws IOException {
        if (action.operation != Operation.INSTALL || action.expected == null || !action.expected.tileEntity) return null;
        ForgeGregTechMachines machines = ForgeGregTechMachines.from(content, action.target.interpretation.identity);
        ForgeGregTechMachines.Definition definition;
        try {
            definition = machines.definition(action.state);
            if (!changed(action.state, action.expected.state, definition)) return null;
            if (!declared(action.state,definition) || !declared(action.expected.state,definition)) return null;
        } catch (ForgeBlockContent.HostEncodingGap gap) { return unchanged(gap.getMessage()); }
        if (action.placements.size() != 1 || !action.placements.get(0).tileEntity || actor == null || !live.getAsBoolean()
            || !action.materials.isEmpty() || !action.returned.isEmpty()) return unchanged("GT配置对象配置授权或零材料合同无效");
        if (action.target.interpretation == null || !action.target.interpretation.semanticComplete || !action.target.interpretation.problem.isEmpty()
            || !action.identity.equals(action.target.interpretation.identity) || !action.identity.equals(action.expected.identity)
            || !Objects.equals(action.state, action.target.interpretation.state))
            return unchanged("GT配置对象目标解释不完整");
        TileEntity tile = world.getTileEntity(p[0], p[1], p[2]);
        EntityPlayer player = GregTechConstructionSite.player(world, actor);
        if (tile == null || player == null) return unchanged("GT配置对象或操作玩家已失效");
        boolean modeConfiguration = definition.profiles.configuration().profileIds.contains(GregTechMachineModeProfile.ID);
        boolean muffler = mufflerConfiguration(definition);
        Object originalMeta, originalOwner;
        try {
            if (!supported(definition, action.state).isEmpty() || !definition.matches(tile) || !GregTechConstructionSite.owner(tile, actor)) return unchanged("GT配置对象身份或玩家归属不符");
            originalMeta = tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
            originalOwner = modeConfiguration ? ownerUuid(tile) : null;
            Interpretation before = GregTechConstructionSite.observe(world, p, tile, action, content);
            if (before == null || !before.semanticComplete || !before.problem.isEmpty() || !action.expected.problem.isEmpty()
                || !action.expected.identity.equals(before.identity) || world.getBlockMetadata(p[0], p[1], p[2]) != action.expected.sourceToken
                || !Objects.equals(action.expected.state, before.comparisonState())) return unchanged("GT配置对象expected已变化");
            if (!Objects.equals(remainder(before.comparisonState(), definition), remainder(action.target.interpretation.comparisonState(), definition)))
                return unchanged("GT配置对象主体、资源、附件或其它配置存在差异");
            if (modeConfiguration && SemanticFields.get(action.state, "covers") == null
                && SemanticFields.get(action.state, "work_allowed") != null && GregTechCoverState.hasWorkController(before.localState))
                return unchanged("GT保留的现场工作控制盖板拥有工作许可");
            String frontProblem = GregTechCoverContent.retainedFrontProblem(definition, before.localState, action.state);
            if (!frontProblem.isEmpty()) return unchanged(frontProblem);
            preflight.check(definition, action.state, originalMeta);
            if (!live.getAsBoolean() || tile != world.getTileEntity(p[0], p[1], p[2]) || !definition.matches(tile)
                || !GregTechConstructionSite.owner(tile, actor)) return unchanged("GT配置对象写入前现场或授权变化");
            if ((modeConfiguration || muffler) && !sameMeta(tile, originalMeta)) return unchanged("GT原位配置写前MTE实例已变化");
            if (modeConfiguration && !Objects.equals(originalOwner, ownerUuid(tile))) return unchanged("GT原位配置写前所有者已变化");
        } catch (ForgeBlockContent.HostEncodingGap gap) { return unchanged(gap.getMessage()); }
        catch (ReflectiveOperationException invalid) { throw new IOException("GT配置对象公开身份ABI失败", ForgeGregTechMachines.cause(invalid)); }
        try {
            machines.configureBound(tile, action.state, player);
            if ((modeConfiguration || muffler) && !sameMeta(tile, originalMeta)) return unknown("GT原位配置后MTE实例变化", null);
            world.markBlockForUpdate(p[0], p[1], p[2]);
            if (!live.getAsBoolean() || tile != world.getTileEntity(p[0], p[1], p[2]) || !definition.matches(tile) || !GregTechConstructionSite.owner(tile, actor)
                || world.getBlockMetadata(p[0], p[1], p[2]) != action.expected.sourceToken) return unknown("GT配置对象配置后现场或归属变化", null);
            Interpretation after = GregTechConstructionSite.observe(world, p, tile, action, content);
            if (after == null || !after.semanticComplete || !after.problem.isEmpty() || !action.target.interpretation.identity.equals(after.identity)
                || !Objects.equals(action.target.interpretation.comparisonState(), after.comparisonState())) return unknown("GT配置对象正式配置读回不符", null);
            if ((modeConfiguration || muffler) && (tile != world.getTileEntity(p[0], p[1], p[2])
                || !sameMeta(tile, originalMeta))) return unknown("GT完整观察后原位实例变化", null);
            if (modeConfiguration && !Objects.equals(originalOwner, ownerUuid(tile))) return unknown("GT完整观察后所有者变化", null);
            if (muffler) GregTechHatchBindings.mufflerNativeAvailable(definition, originalMeta);
            return new Outcome(Disposition.APPLIED, true, Collections.emptyList(), Collections.emptyList(), "GT配置对象配置完成");
        } catch (IOException | ReflectiveOperationException | RuntimeException error) { return unknown("GT配置对象配置已发起但未完整确认", ForgeGregTechMachines.cause(error)); }
    }

    private static boolean sameMeta(TileEntity tile, Object meta) throws ReflectiveOperationException {
        return meta != null && tile.getClass().getMethod("getMetaTileEntity").invoke(tile) == meta;
    }

    private static Object ownerUuid(TileEntity tile) throws ReflectiveOperationException {
        return tile.getClass().getMethod("getOwnerUuid").invoke(tile);
    }

    private static boolean controller(SemanticValue state) {
        return GregTechMetaProfiles.values(state, GregTechAlignmentProfile.ID) != null
            && (GregTechMetaProfiles.values(state, GregTechMultiblockProfile.ID) != null || GregTechMetaProfiles.values(state, GregTechDroneProfiles.CENTRE_ID) != null);
    }
    private static boolean declared(SemanticValue state, ForgeGregTechMachines.Definition definition) {
        return !definition.pipe && definition.profiles.machineConfiguration().available()
            || definition.profiles.supportsProfileConfiguration(definition)
            || controller(state)
            || GregTechMetaProfiles.values(state, GregTechDigitalTankProfile.ID) != null
            // 只读背景不再是目标profile；真实配置资格仍由同一固定Definition和supported核。
            || definition!=null&&GregTechHatchBindings.configurationPrototype(definition)
                && definition.profiles.has(GregTechHatchProfiles.APPEARANCE_ID);
    }
    private static String supported(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        if(definition.profiles.supportsProfileConfiguration(definition))return definition.profiles.localConfigurationProblem(definition,state);
        if (GregTechAlignmentBinding.supported(definition.prototype())) return controller(state) ? "" : "GT配置对象缺少完整姿态和标准模式";
        if (GregTechDigitalTankBinding.supported(definition.prototype()))
            return definition.fluidTank != null && GregTechMetaProfiles.values(state, GregTechDigitalTankProfile.ID) != null ? "" : "数字罐配置缺少固定完整能力";
        if (GregTechHatchBindings.configurationPrototype(definition)) return GregTechHatchBindings.requiredProfiles(definition, state);
        return !definition.pipe && definition.profiles.machineConfiguration().available() ? "" : "GT配置仅接受已核共同能力、控制器或标准仓室";
    }
    private static boolean changed(SemanticValue left, SemanticValue right, ForgeGregTechMachines.Definition definition) {
        if(definition.profiles.localConfigurationChanged(definition,left,right))return true;
        if (!definition.pipe) for (java.util.Map.Entry<String, String> flag : club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaState.MACHINE_FLAGS.entrySet())
            if (!Objects.equals(SemanticFields.get(left, flag.getKey()), SemanticFields.get(right, flag.getKey()))) return true;
        for (String id : CONFIGURATION_PROFILES)
            if (!Objects.equals(GregTechMetaProfiles.values(left, id), GregTechMetaProfiles.values(right, id))) return true;
        if(commonConfiguration(definition))for(String key:new String[]{"facing","color","work_allowed"})
            if(!Objects.equals(SemanticFields.get(left,key),SemanticFields.get(right,key)))return true;
        return false;
    }
    private static boolean commonConfiguration(ForgeGregTechMachines.Definition definition){
        return mufflerConfiguration(definition)||definition.profiles.supportsLocalConfiguration(definition);
    }
    private static boolean mufflerConfiguration(ForgeGregTechMachines.Definition definition){
        return GregTechHatchBindings.mufflerConfigurationAvailable(definition);
    }
    private static SemanticValue directComparison(SemanticValue state, ForgeGregTechMachines.Definition definition, boolean controller) {
        if (!controller) return state;
        SemanticValue profiles = SemanticFields.get(state, "profiles");
        if (profiles != null) state = SemanticFields.with(state, "profiles", SemanticFields.without(profiles, definition.profiles.configuration().profileIds.toArray(new String[0])));
        for (String key : definition.profiles.configuration().commonFields) state = SemanticFields.without(state, key);
        for (String key : club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaState.MACHINE_FLAGS.keySet()) state = SemanticFields.without(state, key);
        return state;
    }
    private static SemanticValue remainder(SemanticValue state, ForgeGregTechMachines.Definition definition) {
        // 固定本地配置模块复用共同玩家设置，缓存与背景归原运行生命周期。
        java.util.Set<String> commonFields = definition.profiles.configuration().commonFields;
        if (!commonFields.isEmpty()) state = SemanticFields.without(state, commonFields.toArray(new String[0]));
        if(commonConfiguration(definition))state=SemanticFields.without(state,"facing","color","work_allowed");
        if (!definition.pipe) {
            java.util.Set<String> machineFields = club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaState.MACHINE_FLAGS.keySet();
            if (!machineFields.isEmpty()) state = SemanticFields.without(state, machineFields.toArray(new String[0]));
        }
        // target与现场均已由本用途固定语义解释；比较只投影profile，不再次从来源迁移共同字段。
        SemanticValue profiles = SemanticFields.get(state, "profiles");
        if (profiles == null || profiles.type != SemanticValue.Type.PROPERTIES) return state;
        profiles = definition.profiles.localConfigurationRemainder(definition, profiles);
        profiles = SemanticFields.without(profiles, CONFIGURATION_PROFILES);
        return profiles.propertyValues().isEmpty() ? SemanticFields.without(state, "profiles") : SemanticFields.with(state, "profiles", profiles);
    }
    private static Plan unsupported(String reason) { return new Plan(Result.of(Status.UNSUPPORTED, reason), null); }
    private static Outcome unchanged(String reason) { return new Outcome(Disposition.UNCHANGED, false, Collections.emptyList(), Collections.emptyList(), reason); }
    private static Outcome unknown(String reason, Throwable cause) { return new Outcome(Disposition.UNKNOWN, false, Collections.emptyList(), Collections.emptyList(), reason, cause); }
}
