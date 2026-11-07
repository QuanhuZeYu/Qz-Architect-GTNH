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

import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts;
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
                    plan.action != null && plan.action.operation == Operation.INSTALL, ForgeGregTechMachines.from(content).definition(actual.target.interpretation.state));
                if (!problem.isEmpty()) return new Plan(Result.of(Status.UNSUPPORTED, problem), null);
            }
            if (plan.action == null) return new Plan(result, null);
            if (mode == Mode.SURVIVAL && plan.action.operation == Operation.INSTALL) {
                String problem = ForgeGregTechMachines.from(content).definition(actual.target.interpretation.state).placementProblem();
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
        if (target.interpretation == null || !club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaSemantics.supports(target.interpretation.identity)) return true;
        if (!target.interpretation.semanticComplete || !ForgeGregTechMachines.HOST.equals(Block.blockRegistry.getNameForObject(world.getBlock(p[0], p[1], p[2])))) return false;
        try {
            ForgeGregTechMachines.Definition machine = ForgeGregTechMachines.from(content).definition(target.interpretation.state);
            TileEntity tile = world.getTileEntity(p[0], p[1], p[2]);
            if (world.getBlockMetadata(p[0], p[1], p[2]) != machine.baseType || !machine.matches(tile)) return false;
            // privateAccess/getOwnerUuid均只读；playerOwnsThis会给无主机赋主，不能作为查询。
            if (!allowsAccess(tile, machine, actor)) return false;
            Interpretation observed = content.observeContent(ForgeGregTechMachines.HOST, machine.baseType, tile, target.interpretation);
            if (!observed.semanticComplete || !observed.problem.isEmpty()) return false;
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
            return observed.semanticComplete && observed.problem.isEmpty()
                && GregTechMetaResources.mismatch(target.interpretation.state, observed.state).isEmpty()
                && target.interpretation.comparisonState().equals(observed.comparisonState());
        } catch (ForgeBlockContent.HostEncodingGap gap) {
            return false;
        } catch (ReflectiveOperationException error) {
            throw new IOException("读取GT库存所属机器失败", ForgeGregTechMachines.cause(error));
        }
    }

    public static Outcome execute(WorldServer world, int[] p, Action action, ForgeBlockContent content, UUID actor, BooleanSupplier live) throws IOException {
        ForgeGregTechMachines machines = ForgeGregTechMachines.from(content);
        Outcome local = GregTechCoverConstruction.executeLocal(world, p, action, content, machines.coverTable(), actor, true, live);
        if (local != null) return local;
        if (action.placements.size() != 1 || actor == null || !live.getAsBoolean()) return unchanged("GT安装授权已失效");
        EntityPlayer player = null;
        for (Object candidate : world.playerEntities)
            if (candidate instanceof EntityPlayer && actor.equals(((EntityPlayer) candidate).getUniqueID())) player = (EntityPlayer) candidate;
        if (player == null || player.isDead || player.worldObj != world) return unchanged("GT安装玩家已失效");
        ForgeGregTechMachines.Definition machine = ForgeGregTechMachines.from(content).definition(action.state);
        try {
            machine.profiles.preflightLocalInventory(machine, action.state, world, actor);
            club.heiqi.qz_architect.gtnh.forge.content.GregTechCraftingInputBinding.preflightPlacement(machine, action.state, world, p[0], p[1], p[2], player);
            club.heiqi.qz_architect.gtnh.forge.content.GregTechAirIntakeBinding.preflightPlacement(machine, action.state, world);
            club.heiqi.qz_architect.gtnh.forge.content.GregTechCoverContent.encode(action.state, machines.coverTable());
            club.heiqi.qz_architect.gtnh.forge.content.GregTechCoverContent.preflightInstallation(machine.prototype(), action.state, machines.coverTable());
        } catch (ForgeBlockContent.HostEncodingGap gap) { return unchanged(gap.getMessage()); }
        List<Material> required = machines.materials(action.target.interpretation);
        if (!sameMaterials(required, action.materials) || !action.returned.isEmpty()) return unchanged("GT新机材料与固定目标需求不符");
        net.minecraft.item.ItemStack stack = machine.stack();
        Block before = world.getBlock(p[0], p[1], p[2]);
        int metadata = world.getBlockMetadata(p[0], p[1], p[2]);
        TileEntity oldTile = world.getTileEntity(p[0], p[1], p[2]);
        SemanticValue resourceState = oldTile == null ? null
            : ForgeGregTechMachines.from(content).observeBound(oldTile);
        String resourceProblem = survivalResources(action.state, resourceState, true, machine);
        if (!resourceProblem.isEmpty()) return unchanged(resourceProblem);
        if (oldTile != null || !before.isReplaceable(world, p[0], p[1], p[2])) return unchanged("GT安装保留不可替换现场");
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
        try {
            TileEntity tile = world.getTileEntity(p[0], p[1], p[2]);
            if (!machine.matches(tile)) return unknown("GT受理后机器构造不符", null);
            GregTechResourceOperations resources = machine.profiles.resourceOperations(machine);
            if (resources != null) resources.applyInstalledBeforeConfiguration(tile, action.state, machine);
            if (resources != null) {
                Object meta=tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
                machines.configureBound(tile,resources.configurationState(meta,action.state),player);
            } else if (machine.digitalChest != null) {
                Object meta=tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
                ForgeGregTechMachines.from(content).configureBound(tile,machine.digitalChest.configurationState(meta,action.state),player);
            } else if(machine.compressedInput!=null){
                Object meta=tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
                ForgeGregTechMachines.from(content).configureBound(tile,machine.compressedInput.configurationState(meta,action.state),player);
            } else ForgeGregTechMachines.from(content).configureBound(tile, action.state, player);
            GregTechCoverConstruction.applyInstalled(tile, action.state, machines.coverTable(), player);
            GregTechFluidConstruction.applyInstalled(tile, action.state, machine);
            GregTechEnergyConstruction.applyInstalled(tile, action.state, machine);
            GregTechDigitalChestConstruction.applyInstalled(tile,action.state,machine);
            GregTechCompressedInputConstruction.applyInstalled(tile,action.state,machine);
            if (resources != null) resources.applyInstalled(tile,action.state,machine);
            world.markBlockForUpdate(p[0], p[1], p[2]);
            world.notifyBlocksOfNeighborChange(p[0], p[1], p[2], world.getBlock(p[0], p[1], p[2]));
            if (!live.getAsBoolean() || tile != world.getTileEntity(p[0], p[1], p[2])
                || !machine.pipe && (!actor.equals(tile.getClass().getMethod("getOwnerUuid").invoke(tile))
                    || !player.getDisplayName().equals(tile.getClass().getMethod("getOwnerName").invoke(tile)))
                || !ownerMatches(world, p, action.target, content, actor)) return unknown("GT安装配置或当前玩家归属读回不符", null);
        } catch (ReflectiveOperationException | RuntimeException | IOException error) {
            return unknown("GT安装后的配置或读回异常", ForgeGregTechMachines.cause(error));
        }
        return new Outcome(Disposition.APPLIED, true, action.materials, action.returned, "GT机器安装完成");
    }

    /** 仅各自固定资源binding可消费已预扣目标；流体和EU按自身资格独立判定。 */
    private static String survivalResources(SemanticValue target, SemanticValue observed, boolean installing, ForgeGregTechMachines.Definition machine) {
        if (installing) {
            try {
                GregTechResourceOperations resources = machine.profiles.resourceOperations(machine);
                if (resources != null) {
                    if (!machine.profiles.resourceContents(observed).isEmpty()) return "GT所属资源新机安装保留旧现场物资";
                    resources.preflightNew(target);
                    return "";
                }
            } catch (IOException unavailable) { return unavailable.getMessage(); }
            if(machine.compressedInput!=null){
                if(!machine.profiles.resourceContents(observed).isEmpty())return "压缩总线新机安装保留旧现场资源";
                try{machine.compressedInput.requireSurvival(target,club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCompressedInputProfile.empty());return "";}
                catch(IOException unavailable){return unavailable.getMessage();}
            }
            if (machine.digitalChest != null) {
                if (!machine.profiles.resourceContents(observed).isEmpty()) return "数字箱新机安装保留原所属资源";
                try { machine.digitalChest.validateLayout(machine.prototype(),target,true); return ""; }
                catch (IOException unavailable) { return unavailable.getMessage(); }
            }
            if (!machine.profiles.resourceMaterials(target).isEmpty() || !machine.profiles.resourceMaterials(observed).isEmpty())
                return "GT所属成品资源安装/迁移尚无已确认供给与返还能力";
            String retained = machine.profiles.resourceContents(observed);
            if (!retained.isEmpty()) return "GT生存安装保留现场资源，尚无迁移能力：" + retained;
            if(machine.multiInput!=null)try {
                machine.multiInput.requireSurvival(target,SemanticValue.properties());
                if(GregTechMultiFluidConstruction.zeroIdentity(club.heiqi.qz_architect.gtnh.forge.content.GregTechMultiInputBinding.fluidState(target),SemanticValue.properties()))return "MultiInput新机零量身份需创造精确恢复";
            }catch(IOException unavailable){return unavailable.getMessage();}
            String required = machine.profiles.resourceContents(target);
            if (!required.isEmpty()) {
                try {
                    if (machine.energyStore != null && (required.equals("stored_energy") || required.equals("stored_steam") && machine.energyStore.steamPowered())) machine.energyStore.require(target);
                    else if(machine.multiInput!=null)machine.multiInput.requireSurvival(target,SemanticValue.properties());
                    else if (machine.fluidTank != null) machine.fluidTank.requireSurvival(target);
                    else return "GT生存恢复缺少资源供给能力：" + required;
                }
                catch (IOException unavailable) { return unavailable.getMessage(); }
            }
            return "";
        }
        String mismatch = GregTechMetaResources.mismatch(target, observed);
        return mismatch.isEmpty() ? "" : "GT生存资源与目标不符，尚无供给或迁移能力：" + mismatch;
    }

    private static boolean sameMaterials(List<Material> first, List<Material> second) {
        if (first.size() != second.size()) return false;
        for (int i = 0; i < first.size(); i++) {
            Material a = first.get(i), b = second.get(i);
            if (!a.identity.equals(b.identity) || a.damage != b.damage || a.count != b.count
                || !java.util.Arrays.equals(a.data(), b.data())) return false;
        }
        return true;
    }

    private static Outcome unchanged(String reason) {
        return new Outcome(Disposition.UNCHANGED, false, Collections.emptyList(), Collections.emptyList(), reason);
    }

    private static Outcome unknown(String reason, Throwable error) {
        return new Outcome(Disposition.UNKNOWN, false, Collections.emptyList(), Collections.emptyList(), reason, error);
    }
}
