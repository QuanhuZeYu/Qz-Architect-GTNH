package club.heiqi.qz_architect.gtnh.forge.construction;

import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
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
import club.heiqi.qz_architect.gtnh.forge.content.GregTechFrameContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 只受理原生框架单格动作；权限、区块、expected和预扣由既有INSTALL外层裁决。 */
public final class GregTechFrameConstruction implements ConstructionCapability {
    private final ConstructionCapability delegate;
    private final ForgeBlockContent content;
    public GregTechFrameConstruction(ConstructionCapability delegate, ForgeBlockContent content) {
        this.delegate = Objects.requireNonNull(delegate); this.content = Objects.requireNonNull(content);
    }
    @Override public Result compare(ContentRecord target, Actual actual, Mode mode) { return plan(target, actual, mode, false).result; }
    @Override public Plan plan(ContentRecord target, Actual actual, Mode mode, boolean force) { return adapt(delegate.plan(target, actual, mode, force), actual, mode); }
    @Override public Plan planStatic(ContentRecord target, Actual actual, Mode mode, boolean force) { return adapt(delegate.planStatic(target, actual, mode, force), actual, mode); }
    private Plan adapt(Plan plan, Actual actual, Mode mode) {
        try {
            GregTechFrameContent adapter = GregTechFrameContent.from(content);
            List<Material> materials = adapter.materials(actual.target.interpretation);
            Result result = plan.result.material == null ? plan.result : new Result(plan.result.status, materials.get(0), plan.result.reason);
            if (plan.action == null) return new Plan(result, null);
            if (plan.action.operation != Operation.INSTALL || plan.action.placements.size() != 1)
                return new Plan(Result.of(Status.UNSUPPORTED, "GT框架只声明单格原生INSTALL"), null);
            if (mode != Mode.SURVIVAL) return new Plan(result, plan.action);
            if (actual.tileEntity || actual.identity.equals(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechFrameSemantics.CONTRACT))
                return new Plan(Result.of(Status.UNSUPPORTED, "GT框架既有载体局部升级或补盖另由专属动作处理"), null);
            List<Material> charged = materials;
            return new Plan(result, new Action(plan.action.operation, plan.action.placements, plan.action.force, charged, plan.action.returned));
        } catch (ForgeBlockContent.HostEncodingGap gap) { return new Plan(Result.of(Status.UNSUPPORTED, gap.getMessage()), null); }
        catch (IOException invalid) { throw new IllegalArgumentException("GT框架材料编码失败", invalid); }
    }

    public static Outcome execute(GregTechFrameContent adapter, WorldServer world, int[] p, Action action,
        ForgeBlockContent content, UUID actor, BooleanSupplier live) throws IOException {
        if (action.operation != Operation.INSTALL || action.placements.size() != 1 || actor == null || !live.getAsBoolean()) return unchanged("GT框架安装授权失效");
        if (GregTechFrameContent.from(content) != adapter) return unchanged("GT框架安装固定能力不一致");
        EntityPlayer player = null;
        for (Object candidate : world.playerEntities) if (candidate instanceof EntityPlayer && actor.equals(((EntityPlayer) candidate).getUniqueID())) player = (EntityPlayer) candidate;
        if (player == null || player.isDead || player.worldObj != world) return unchanged("GT框架安装玩家失效");
        GregTechFrameContent.Binding binding; ItemStack stack; List<Material> exact;
        try { binding = adapter.binding(action.state); stack = adapter.stack(binding); exact = adapter.materials(action.target.interpretation); }
        catch (ForgeBlockContent.HostEncodingGap invalid) { return unchanged(invalid.getMessage()); }
        if (!action.materials.isEmpty() && !sameMaterials(exact, action.materials)) return unchanged("GT框架预扣与真实主体及附件不符");
        Block before = world.getBlock(p[0], p[1], p[2]);
        int beforeMetadata = world.getBlockMetadata(p[0], p[1], p[2]);
        TileEntity beforeTile = world.getTileEntity(p[0], p[1], p[2]);
        boolean existing = before == adapter.block();
        if (existing || beforeTile != null || !before.isReplaceable(world, p[0], p[1], p[2]))
            return unchanged("GT框架生存安装保留既有主体和附件");
        if (!sameMaterials(exact, action.materials)) return unchanged("GT框架生存原生安装必须完整预扣主体与附件");
        if (!live.getAsBoolean()) return unchanged("GT框架写入前授权失效");
        boolean accepted = false;
        try {
            if (!existing) {
                // ItemFrames.placeBlockAt继承已核ItemBlock，不扣库存；共同材料层拥有唯一结算。
                boolean placed = adapter.placeNative(binding, stack, player, world, p);
                if (!placed) {
                    if (before == world.getBlock(p[0], p[1], p[2]) && beforeMetadata == world.getBlockMetadata(p[0], p[1], p[2]) && beforeTile == world.getTileEntity(p[0], p[1], p[2]))
                        return unchanged("GT框架原生物品未受理且现场未变");
                    return unknown("GT框架物品未完整受理且现场已变", null);
                }
                accepted = true;
            }
            if (!live.getAsBoolean()) return unknown("GT框架受理后授权失效", null);
            if (world.getBlock(p[0], p[1], p[2]) != adapter.block()) return unknown("GT框架原生受理后主体丢失", null);
            if (!existing && world.getBlockMetadata(p[0], p[1], p[2]) != binding.slot) return unknown("GT框架原生材料编码不符", null);
            if (SemanticFields.flag(action.state, "block_entity")) {
                TileEntity base = adapter.spawnNative(binding, world, player, p);
                if (!binding.machine.equals(adapter.machineName(base))) return unknown("GT框架原生升级构造不符", null);
                adapter.configureNative(base, action.state);
                GregTechCoverConstruction.applyInstalled(base, action.state, adapter.covers(), player);
            } else if (world.getTileEntity(p[0], p[1], p[2]) != null) return unknown("GT普通框架受理后出现未声明TE", null);
            if (!live.getAsBoolean()) return unknown("GT框架完成时授权失效", null);
            Interpretation after = adapter.observe(content, (String) Block.blockRegistry.getNameForObject(world.getBlock(p[0], p[1], p[2])),
                world.getBlockMetadata(p[0], p[1], p[2]), world.getTileEntity(p[0], p[1], p[2]), action.target.interpretation);
            if (after == null || !after.semanticComplete || !after.problem.isEmpty()
                || !action.target.interpretation.comparisonState().equals(after.comparisonState())) return unknown("GT框架安装正式状态读回不符", null);
            return new Outcome(Disposition.APPLIED, true, action.materials, action.returned, "GT框架原生安装完成");
        } catch (IOException | RuntimeException failure) {
            boolean unchanged = !accepted && before == world.getBlock(p[0], p[1], p[2]) && beforeMetadata == world.getBlockMetadata(p[0], p[1], p[2]) && beforeTile == world.getTileEntity(p[0], p[1], p[2]);
            return unchanged ? unchanged("GT框架写入前拒绝：" + failure.getMessage()) : unknown("GT框架原生受理或读回异常，保留预扣", failure);
        }
    }
    private static boolean sameMaterials(List<Material> left, List<Material> right) {
        if (left.size() != right.size()) return false;
        for (int i = 0; i < left.size(); i++) {
            Material a = left.get(i), b = right.get(i);
            if (!a.identity.equals(b.identity) || a.damage != b.damage || a.count != b.count || !java.util.Arrays.equals(a.data(), b.data())) return false;
        }
        return true;
    }
    private static Outcome unchanged(String reason) { return new Outcome(Disposition.UNCHANGED, false, Collections.emptyList(), Collections.emptyList(), reason); }
    private static Outcome unknown(String reason, Throwable failure) { return new Outcome(Disposition.UNKNOWN, false, Collections.emptyList(), Collections.emptyList(), reason, failure); }
}
