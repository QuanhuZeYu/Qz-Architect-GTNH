package club.heiqi.qz_architect.gtnh.forge.construction;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.block.Block;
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
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechIndustrialApiaryProfile;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechIndustrialApiaryResources;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 已有蜂房的配置升级在同一INSTALL正差预扣、正常写槽与最终配置回证中消费。 */
public final class GregTechIndustrialApiaryConstruction {
    private GregTechIndustrialApiaryConstruction() {}
    public static Plan plan(Actual actual, Mode mode, boolean force, ForgeBlockContent content, GregTechIndustrialApiaryResources resources) throws IOException {
        if (mode != Mode.SURVIVAL || actual == null || actual.target == null || actual.target.interpretation == null || !actual.tileEntity || actual.state == null) return null;
        Interpretation target = actual.target.interpretation;
        if (GregTechIndustrialApiaryProfile.resource(target.state) == null || !actual.identity.equals(target.identity)
            || !GregTechIndustrialApiaryProfile.MACHINE.equals(SemanticFields.text(actual.state, "machine"))) return null;
        if (!target.semanticComplete || !target.problem.isEmpty() || !actual.problem.isEmpty()) return unsupported("工业蜂房需要完整目标与现场资源解释");
        if (!actual.members.isEmpty() || !actual.target.members.isEmpty()) return unsupported("工业蜂房仅受理单主体owner");
        if (!remainder(target.comparisonState()).equals(remainder(actual.state))) return null;
        try {
            resources.validateMergedTarget(target.state, GregTechIndustrialApiaryProfile.resource(actual.state));
            List<Material> delta = GregTechIndustrialApiaryProfile.materials(GregTechIndustrialApiaryProfile.delta(GregTechIndustrialApiaryProfile.resource(target.state), GregTechIndustrialApiaryProfile.resource(actual.state)));
            if (delta.isEmpty() && cfg(target.state).equals(cfg(actual.state))) return new Plan(Result.of(Status.SATISFIED, "工业蜂房配置与四升级槽已满足"), null);
            return new Plan(Result.of(Status.NEEDED, "补齐付料升级后应用正常蜂房配置"), new Action(Operation.INSTALL,
                Collections.singletonList(new Placement(actual.target, actual.identity, target.state, true, actual)), force, delta, Collections.emptyList()));
        } catch (IllegalArgumentException | ArithmeticException conflict) { return new Plan(Result.of(Status.CONFLICT, conflict.getMessage()), null); }
    }
    public static Outcome execute(WorldServer world, int[] p, Action action, ForgeBlockContent content, UUID actor, BooleanSupplier live, GregTechIndustrialApiaryResources resources) throws IOException {
        if (action.operation != Operation.INSTALL || action.expected == null || !action.expected.tileEntity || GregTechIndustrialApiaryProfile.resource(action.state) == null) return null;
        if (action.placements.size() != 1 || actor == null || !live.getAsBoolean() || !action.returned.isEmpty() || action.target.interpretation == null
            || !action.target.interpretation.semanticComplete || !action.target.interpretation.problem.isEmpty() || !action.state.equals(action.target.interpretation.state)) return unchanged("工业蜂房行动、授权或目标失效");
        ForgeGregTechMachines machines = ForgeGregTechMachines.from(content); TileEntity tile = world.getTileEntity(p[0], p[1], p[2]);
        ForgeGregTechMachines.Definition definition; Object meta; SemanticValue beforeResource; List<Material> used; EntityPlayer player;
        try {
            definition = machines.definition(action.state); player = player(world, actor);
            if (GregTechIndustrialApiaryResources.from(definition) == null || tile == null || !definition.matches(tile) || !owner(tile, actor) || player == null) return unchanged("工业蜂房原型、现场归属或玩家失效");
            Interpretation before = observe(world, p, tile, action, content);
            if (before == null || !before.semanticComplete || !before.problem.isEmpty() || !action.expected.identity.equals(before.identity)
                || world.getBlockMetadata(p[0], p[1], p[2]) != action.expected.sourceToken || !action.expected.state.equals(before.comparisonState())) return unchanged("工业蜂房expected正式状态已变化");
            if (!remainder(action.target.interpretation.comparisonState()).equals(remainder(before.comparisonState()))) return unchanged("工业蜂房其它正式配置已变化");
            beforeResource = GregTechIndustrialApiaryProfile.resource(before.state);
            used = GregTechIndustrialApiaryProfile.materials(GregTechIndustrialApiaryProfile.delta(GregTechIndustrialApiaryProfile.resource(action.state), beforeResource));
            if (!same(used, action.materials)) return unchanged("工业蜂房共同预扣与完整key正差不符");
            meta = resources.meta(tile); resources.prepare(meta, action.state, beforeResource);
            if (!live.getAsBoolean() || tile != world.getTileEntity(p[0], p[1], p[2]) || !owner(tile, actor) || !beforeResource.equals(resources.observe(meta))) return unchanged("工业蜂房原生资格检查后现场或授权变化");
        } catch (ForgeBlockContent.HostEncodingGap | IllegalArgumentException | ArithmeticException unavailable) { return unchanged(unavailable.getMessage()); }
        catch (ReflectiveOperationException unavailable) { throw new IOException("工业蜂房只读身份检查失败", ForgeGregTechMachines.cause(unavailable)); }
        try {
            // 首个normal setter之后的所有失败沿UNKNOWN保留预扣，不猜测升级消耗或回滚真实物品。
            resources.writePaid(meta, action.state);
            machines.configureBound(tile, resources.configurationState(meta, action.state), player);
            tile.markDirty(); world.markBlockForUpdate(p[0], p[1], p[2]);
            if (!live.getAsBoolean() || tile != world.getTileEntity(p[0], p[1], p[2]) || !definition.matches(tile) || !owner(tile, actor)) return unknown("工业蜂房写后现场或授权变化", null);
            Interpretation after = observe(world, p, tile, action, content);
            if (after == null || !after.semanticComplete || !after.problem.isEmpty() || !remainder(action.target.interpretation.comparisonState()).equals(remainder(after.comparisonState())) || !cfg(action.state).equals(cfg(after.state)) || !GregTechIndustrialApiaryProfile.delta(GregTechIndustrialApiaryProfile.resource(action.state), GregTechIndustrialApiaryProfile.resource(after.state)).isEmpty()) return unknown("工业蜂房配置与完整升级资源未读回", null);
            if (!same(used, GregTechIndustrialApiaryProfile.materials(GregTechIndustrialApiaryProfile.delta(GregTechIndustrialApiaryProfile.resource(after.state), beforeResource)))) return unknown("工业蜂房实际升级增量与预扣不符", null);
            return new Outcome(Disposition.APPLIED, true, used, Collections.emptyList(), "工业蜂房正常配置与升级正差已确认");
        } catch (IOException | ReflectiveOperationException | RuntimeException failure) { return unknown("工业蜂房写入已开始，保留预扣与现场", ForgeGregTechMachines.cause(failure)); }
    }
    private static SemanticValue cfg(SemanticValue state) { return club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles.values(state, GregTechIndustrialApiaryProfile.ID); }
    private static SemanticValue remainder(SemanticValue state) {
        SemanticValue resources = SemanticFields.get(state, "resources");
        if (resources != null) state = SemanticFields.with(state, "resources", SemanticFields.without(resources, GregTechIndustrialApiaryProfile.RESOURCE));
        SemanticValue profiles = SemanticFields.get(state, "profiles");
        if (profiles != null) { profiles = SemanticFields.without(profiles, GregTechIndustrialApiaryProfile.ID); state = profiles.propertyValues().isEmpty() ? SemanticFields.without(state, "profiles") : SemanticFields.with(state, "profiles", profiles); }
        return state;
    }
    private static boolean same(List<Material> a, List<Material> b) { if (a.size() != b.size()) return false; for (int at = 0; at < a.size(); at++) { Material x = a.get(at), y = b.get(at); if (!x.identity.equals(y.identity) || x.damage != y.damage || x.count != y.count || !Arrays.equals(x.data(), y.data())) return false; } return true; }
    private static boolean owner(TileEntity tile, UUID actor) throws ReflectiveOperationException { return !(Boolean) tile.getClass().getMethod("privateAccess").invoke(tile) || actor.equals(tile.getClass().getMethod("getOwnerUuid").invoke(tile)); }
    private static EntityPlayer player(WorldServer world, UUID actor) { for (Object raw : world.playerEntities) if (raw instanceof EntityPlayer) { EntityPlayer player = (EntityPlayer) raw; if (!player.isDead && player.worldObj == world && actor.equals(player.getUniqueID())) return player; } return null; }
    private static Interpretation observe(WorldServer world, int[] p, TileEntity tile, Action action, ForgeBlockContent content) throws IOException { return content.observeContent((String) Block.blockRegistry.getNameForObject(world.getBlock(p[0], p[1], p[2])), world.getBlockMetadata(p[0], p[1], p[2]), tile, action.target.interpretation); }
    private static Plan unsupported(String reason) { return new Plan(Result.of(Status.UNSUPPORTED, reason), null); }
    private static Outcome unchanged(String reason) { return new Outcome(Disposition.UNCHANGED, false, Collections.emptyList(), Collections.emptyList(), reason); }
    private static Outcome unknown(String reason, Throwable failure) { return new Outcome(Disposition.UNKNOWN, false, Collections.emptyList(), Collections.emptyList(), reason, failure); }
}
