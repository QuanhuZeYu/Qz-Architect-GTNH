package club.heiqi.qz_architect.gtnh.forge.construction;

import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;



import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;

import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.construction.ConstructionCapability;
import club.heiqi.qz_architect.core.construction.ConstructionData.Actual;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.construction.ConstructionData.Result;
import club.heiqi.qz_architect.core.construction.ConstructionData.Status;
import club.heiqi.qz_architect.core.construction.ConstructionData.Target;
import club.heiqi.qz_architect.core.construction.ConstructionStatus.Mode;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechFluidPipeBinding;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations;

/** GT普通单体沿现有INSTALL受理，成品由共同预扣结算，官方放置只负责宿主初始化。 */
public final class ForgeGregTechConstruction implements ConstructionCapability {
    private final ConstructionCapability delegate;
    private final ForgeBlockContent content;

    public ForgeGregTechConstruction(ConstructionCapability delegate, ForgeBlockContent content) {
        this.delegate = delegate;
        this.content = content;
    }

    @Override public Result compare(ContentRecord target, Actual actual, Mode mode) { return plan(target, actual, mode, false).result; }
    @Override public Plan plan(ContentRecord target, Actual actual, Mode mode, boolean force) { return adapt(delegate.plan(target, actual, mode, force), actual, mode); }
    @Override public Plan planStatic(ContentRecord target, Actual actual, Mode mode, boolean force) { return adapt(delegate.planStatic(target, actual, mode, force), actual, mode); }

    private Plan adapt(Plan plan, Actual actual, Mode mode) {
        try {
            List<Material> exact = content.materials(actual.target.interpretation);
            Result result = plan.result.material == null ? plan.result : new Result(plan.result.status, exact.get(0), plan.result.reason);
            // 安装器已拒绝的现场保持原冲突；资源比较只判定可执行动作或已满足主体。
            if (mode == Mode.SURVIVAL && (plan.action != null || result.status == Status.SATISFIED)) {
                SemanticValue observed = actual.state;
                String problem = survivalResources(actual.target.interpretation.state, observed,
                    plan.action != null && plan.action.operation == Operation.INSTALL, ForgeGregTechMachines.from(content, actual.target.interpretation.identity).definition(actual.target.interpretation.state));
                if (!problem.isEmpty()) return new Plan(Result.of(Status.UNSUPPORTED, problem), null);
            }
            if (plan.action == null) return new Plan(result, null);
            if (mode == Mode.SURVIVAL && plan.action.operation == Operation.INSTALL) {
                String problem = ForgeGregTechMachines.from(content, actual.target.interpretation.identity).definition(actual.target.interpretation.state).placementProblem();
                if (!problem.isEmpty()) return new Plan(Result.of(Status.UNSUPPORTED, problem), null);
            }
            if (plan.action.placements.size() != 1) return new Plan(Result.of(Status.UNSUPPORTED, "GT仅支持单体普通机器"), null);
            return new Plan(result, new Action(plan.action.operation, plan.action.placements, plan.action.force,
                plan.action.materials.isEmpty() ? Collections.emptyList() : exact, plan.action.returned));
        } catch (ForgeBlockContent.HostEncodingGap gap) {
            return new Plan(Result.of(Status.UNSUPPORTED, gap.getMessage()), null);
        } catch (IOException error) {
            throw new IllegalArgumentException("GT成品材料编码失败", error);
        }
    }

    /** 管道载体没有机器私有访问接口；已固定定义决定访问能力，不靠反射失败猜测公开。 */
    static boolean allowsAccess(TileEntity tile, ForgeGregTechMachines.Definition machine, UUID actor) throws ReflectiveOperationException {
        return machine.pipe || !(Boolean) tile.getClass().getMethod("privateAccess").invoke(tile)
            || actor != null && actor.equals(tile.getClass().getMethod("getOwnerUuid").invoke(tile));
    }
    public static boolean ownerMatches(WorldServer world, int[] p, Target target, ForgeBlockContent content, UUID actor) throws IOException {
        return ownerMatches(world, p, target, content, actor, false);
    }
    private static boolean readbackMismatch(boolean diagnostic, String problem) throws IOException {
        if (diagnostic) throw new IOException(problem);
        return false;
    }
    private static boolean ownerMatches(WorldServer world, int[] p, Target target, ForgeBlockContent content, UUID actor, boolean diagnostic) throws IOException {
        if (target.interpretation == null || !club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaSemantics.supports(target.interpretation.identity)) return true;
        if (!target.interpretation.semanticComplete || !ForgeGregTechMachines.HOST.equals(Block.blockRegistry.getNameForObject(world.getBlock(p[0], p[1], p[2])))) return false;
        try {
            ForgeGregTechMachines.Definition machine = ForgeGregTechMachines.from(content, target.interpretation.identity).definition(target.interpretation.state);
            TileEntity tile = world.getTileEntity(p[0], p[1], p[2]);
            if (world.getBlockMetadata(p[0], p[1], p[2]) != machine.baseType || !machine.matches(tile)) return false;
            // privateAccess/getOwnerUuid均只读；playerOwnsThis会给无主机赋主，不能作为查询。
            if (!allowsAccess(tile, machine, actor)) return false;
            Interpretation observed = content.observeContent(ForgeGregTechMachines.HOST, machine.baseType, tile, target.interpretation);
            if (!observed.semanticComplete || !observed.problem.isEmpty())
                return readbackMismatch(diagnostic, "GT正式观察未完整：" + observed.problem);
            SemanticValue inventory = target.content==null ? null : SemanticFields.get(target.content.value,"inventory");
            SemanticValue entries = SemanticFields.get(inventory,"items");
            if (machine.digitalChest!=null && target.content!=null
                && club.heiqi.qz_architect.core.construction.InventoryConstruction.CONTRACT.equals(target.content.contract)
                && SemanticFields.integer(inventory,"slots",-1)==3 && entries!=null && entries.type==SemanticValue.Type.LIST && entries.list().isEmpty()) {
                Object meta=tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
                if (!machine.digitalChest.sameOwnedTotals(meta,target.interpretation.state,observed.state)) return false;
                // 只在此空generic视图忽略owner布局的守恒搬运，其余资源/配置/附件仍全部逐值核对。
                return GregTechMetaResources.mismatch(
                    club.heiqi.qz_architect.gtnh.forge.content.GregTechDigitalChestStore.withoutOwnedResource(target.interpretation.state),
                    club.heiqi.qz_architect.gtnh.forge.content.GregTechDigitalChestStore.withoutOwnedResource(observed.state)).isEmpty()
                    && club.heiqi.qz_architect.gtnh.forge.content.GregTechDigitalChestStore.withoutOwnedResource(target.interpretation.comparisonState())
                        .equals(club.heiqi.qz_architect.gtnh.forge.content.GregTechDigitalChestStore.withoutOwnedResource(observed.comparisonState()));
            }
            String resourceMismatch = GregTechMetaResources.mismatch(target.interpretation.state, observed.state);
            if (!resourceMismatch.isEmpty()) return readbackMismatch(diagnostic, "GT正式资源读回：" + resourceMismatch);
            if (!target.interpretation.comparisonState().equals(observed.comparisonState())) {
                java.util.List<String> fields = new java.util.ArrayList<>();
                SemanticValue expected = target.interpretation.comparisonState(), actual = observed.comparisonState();
                if (expected.type == SemanticValue.Type.PROPERTIES && actual.type == SemanticValue.Type.PROPERTIES) {
                    java.util.Set<String> names = new java.util.TreeSet<>(expected.propertyValues().keySet());
                    names.addAll(actual.propertyValues().keySet());
                    for (String name : names) if (!java.util.Objects.equals(SemanticFields.get(expected, name), SemanticFields.get(actual, name))) {
                        fields.add(name);
                        if ("profiles".equals(name) && diagnostic)
                            fields.add("profiles: " + SemanticFields.get(expected, name) + " -> " + SemanticFields.get(actual, name));
                    }
                }
                return readbackMismatch(diagnostic, "GT正式配置读回字段不符：" + fields);
            }
            return true;
        } catch (ForgeBlockContent.HostEncodingGap gap) {
            return false;
        } catch (ReflectiveOperationException error) {
            throw new IOException("读取GT库存所属机器失败", ForgeGregTechMachines.cause(error));
        }
    }

    public static Outcome execute(WorldServer world, int[] p, Action action, ForgeBlockContent content, UUID actor, BooleanSupplier live) throws IOException {
        ForgeGregTechMachines machines = ForgeGregTechMachines.from(content, action.target.interpretation.identity);
        Outcome local = GregTechCoverConstruction.executeLocal(world, p, action, content, machines.coverTable(), actor, true, live);
        if (local != null) return local;
        if (action.placements.size() != 1 || actor == null || !live.getAsBoolean()) return unchanged("GT安装授权已失效");
        EntityPlayer player = GregTechConstructionSite.player(world, actor);
        if (player == null) return unchanged("GT安装玩家已失效");
        ForgeGregTechMachines.Definition machine = machines.definition(action.state);
        try {
            machine.profiles.preflightLocalInventory(machine, action.state, world, actor);
            club.heiqi.qz_architect.gtnh.forge.content.GregTechCraftingInputBinding.preflightPlacement(machine, action.state, world, p[0], p[1], p[2], player);
            club.heiqi.qz_architect.gtnh.forge.content.GregTechAirIntakeBinding.preflightPlacement(machine, action.state, world);
            club.heiqi.qz_architect.gtnh.forge.content.GregTechTargetEndpointBinding.preflightPlacement(machine, action.state, world, p[0], p[1], p[2]);
            club.heiqi.qz_architect.gtnh.forge.content.GregTechCoverContent.encode(action.state, machines.coverTable());
            club.heiqi.qz_architect.gtnh.forge.content.GregTechCoverContent.preflightInstallation(machine, action.state, machines.coverTable());
            club.heiqi.qz_architect.gtnh.forge.content.GregTechCoverContent.preflightPlacement(world, p[0], p[1], p[2], action.state, machines.coverTable());
            if (GregTechFluidPipeBinding.supported(machine.prototype())) {
                GregTechFluidPipeBinding.store(machine).checkPlacement(world, p[0], p[1], p[2], action.state);
            }
        } catch (ForgeBlockContent.HostEncodingGap gap) { return unchanged(gap.getMessage()); }
        List<Material> required = machines.materials(action.target.interpretation);
        if (!GregTechConstructionSite.sameMaterials(required, action.materials) || !action.returned.isEmpty()) return unchanged("GT新机材料与固定目标需求不符");
        net.minecraft.item.ItemStack stack = machine.stack(action.state);
        Block before = world.getBlock(p[0], p[1], p[2]);
        int metadata = world.getBlockMetadata(p[0], p[1], p[2]);
        TileEntity oldTile = world.getTileEntity(p[0], p[1], p[2]);
        // 原位修改由前面的所属分支处理；新机安装只接管没有TE的可替换格位。
        if (oldTile != null || !before.isReplaceable(world, p[0], p[1], p[2])) return unchanged("GT安装保留不可替换现场");
        String resourceProblem = survivalResources(action.state, null, true, machine);
        if (!resourceProblem.isEmpty()) return unchanged(resourceProblem);
        if (!live.getAsBoolean()) return unchanged("GT写入前授权已失效");
        boolean accepted;
        try { accepted = machine.place(stack, player, world, p); }
        catch (ForgeBlockContent.HostEncodingGap gap) { return unchanged(gap.getMessage()); }
        catch (ReflectiveOperationException | RuntimeException error) { return unknown("GT官方安装异常，保留预扣", ForgeGregTechMachines.cause(error)); }
        if (!accepted) {
            if (before == world.getBlock(p[0], p[1], p[2]) && metadata == world.getBlockMetadata(p[0], p[1], p[2])
                && oldTile == world.getTileEntity(p[0], p[1], p[2])) return unchanged("GT官方放置未受理，现场未变");
            return unknown("GT放置未完整受理且现场已变化", null);
        }
        if (!live.getAsBoolean()) return unknown("GT安装后授权已失效", null);
        List<Material> returned = new ArrayList<>();
        try {
            TileEntity tile = world.getTileEntity(p[0], p[1], p[2]);
            if (!machine.matches(tile)) return unknown("GT受理后机器构造不符", null);
            GregTechResourceOperations resources = machine.profiles.resourceOperations(machine);
            if (resources != null) resources.applyInstalledBeforeConfiguration(tile, action.state, machine);
            machines.configureInstalledBound(tile, GregTechResourceConstruction.installedConfiguration(tile, action.state, machine), player, live);
            GregTechCoverConstruction.applyInstalled(tile, action.state, machines.coverTable(), player, returned);
            GregTechResourceConstruction.applyInstalled(tile, action.state, machine);
            if (resources != null) resources.applyInstalled(tile,action.state,machine);
            world.markBlockForUpdate(p[0], p[1], p[2]);
            world.notifyBlocksOfNeighborChange(p[0], p[1], p[2], world.getBlock(p[0], p[1], p[2]));
            if (!live.getAsBoolean()) return unknown("GT安装读回时授权失效", null);
            if (tile != world.getTileEntity(p[0], p[1], p[2])) return unknown("GT安装读回时载体引用变化", null);
            if (!machine.pipe && !actor.equals(tile.getClass().getMethod("getOwnerUuid").invoke(tile)))
                return unknown("GT安装读回时所属玩家UUID不符", null);
            if (!machine.pipe && !player.getDisplayName().equals(tile.getClass().getMethod("getOwnerName").invoke(tile)))
                return unknown("GT安装读回时所属玩家名称不符", null);
            if (!ownerMatches(world, p, action.target, content, actor, true)) return unknown("GT安装正式配置或资源读回不符", null);
            machine.scheduleInstalledPower(tile);
        } catch (ReflectiveOperationException | RuntimeException | IOException error) {
            return unknown("GT安装后的配置或读回异常：" + error.getClass().getSimpleName() + ": " + error.getMessage(), ForgeGregTechMachines.cause(error));
        }
        return new Outcome(Disposition.APPLIED, true, action.materials, returned, "GT机器安装完成");
    }

    /** 仅各自固定资源binding可消费已预扣目标；流体和EU按自身资格独立判定。 */
    private static String survivalResources(SemanticValue target, SemanticValue observed, boolean installing, ForgeGregTechMachines.Definition machine) throws IOException {
        if (installing) {
            try {
                machine.profiles.preflightSurvivalInstallation(machine, target);
            } catch (ForgeBlockContent.HostEncodingGap gap) { return gap.getMessage(); }
            return GregTechResourceConstruction.newMachineProblem(target, observed, machine);
        }
        String mismatch = GregTechMetaResources.mismatch(target, observed);
        return mismatch.isEmpty() ? "" : "GT生存资源与目标不符，尚无供给或迁移能力：" + mismatch;
    }

    private static Outcome unchanged(String reason) {
        return new Outcome(Disposition.UNCHANGED, false, Collections.emptyList(), Collections.emptyList(), reason);
    }

    private static Outcome unknown(String reason, Throwable error) {
        return new Outcome(Disposition.UNKNOWN, false, Collections.emptyList(), Collections.emptyList(), reason, error);
    }
}
