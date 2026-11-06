package club.heiqi.qz_architect.gtnh.forge.construction;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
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
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechEnergyMaterials;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** MIT；EU/steam 正差位于其它配置 wrapper 外，沿固定 Store 介质复用共同预扣与原生增量。 */
public final class GregTechEnergyConstruction implements ConstructionCapability {
    private final ConstructionCapability delegate;
    private final ForgeBlockContent content;
    public GregTechEnergyConstruction(ConstructionCapability delegate, ForgeBlockContent content) {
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
        if (mode != Mode.SURVIVAL || actual == null || actual.target == null || actual.target.interpretation == null
            || !actual.tileEntity || actual.state == null) return null;
        Interpretation target = actual.target.interpretation;
        if (!(GregTechContracts.BASIC_MACHINE.equals(target.identity) || GregTechContracts.META_TILE.equals(target.identity))
            || !actual.identity.equals(target.identity)
            || !Objects.equals(SemanticFields.text(target.state, "machine"), SemanticFields.text(actual.state, "machine"))) return null;
        try {
            ForgeGregTechMachines.Definition definition = ForgeGregTechMachines.from(content).definition(target.state);
            if (definition.energyStore == null || !definition.energyStore.supports(target.identity)) return null;
            boolean steam = definition.energyStore.steamPowered();
            if (club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources.resource(target.state, steam ? "stored_steam" : "stored_energy") == null) return null;
            long wanted = GregTechEnergyMaterials.amount(target.state, steam), held = GregTechEnergyMaterials.amount(actual.state, steam);
            if (wanted == 0 && held == 0) return null;
            if (!target.semanticComplete || !target.problem.isEmpty() || !actual.problem.isEmpty()) return unsupported("能源动作需要完整目标与现场解释");
            if (!actual.members.isEmpty() || !actual.target.members.isEmpty()) return unsupported("能源资源动作只受理已核单体原型");
            definition.energyStore.require(target.state);
            if (!Objects.equals(remainder(target.comparisonState(), steam), remainder(actual.state, steam))) return null;
            if (held > wanted) return new Plan(Result.of(Status.CONFLICT, "保留多于目标的现场能源，不抽走能源"), null);
            if (held == wanted) return new Plan(Result.of(Status.SATISFIED, "未裁剪能源余额已满足目标"), null);
            long capacity = steam ? definition.energyStore.nominalSteamCapacity() : definition.energyStore.nominalCapacity();
            if (held >= capacity) return unsupported("能源写前余额已满或 overcap，原增量拒绝且保留现场");
            Material material = GregTechEnergyMaterials.material(Math.subtractExact(wanted, held), steam);
            return new Plan(new Result(Status.NEEDED, material, "仅补齐已核原型能源正差量"),
                new Action(Operation.INSTALL, Collections.singletonList(new Placement(actual.target, actual.identity, target.state, true, actual)),
                    force, Collections.singletonList(material), Collections.emptyList()));
        } catch (IOException invalid) { return unsupported("能源能力或规范不可用：" + invalid.getMessage()); }
    }

    public static Outcome executeLocal(WorldServer world, int[] p, Action action, ForgeBlockContent content, UUID actor, BooleanSupplier live) throws IOException {
        try { if (!owns(action, content)) return null; }
        catch (IOException | RuntimeException failure) {
            return new Outcome(Disposition.UNCHANGED, false, Collections.emptyList(), Collections.emptyList(),
                "能源动作归属只读核对失败，未发起写入", ForgeGregTechMachines.cause(failure));
        }
        if (action.placements.size() != 1 || action.materials.size() != 1 || actor == null || !live.getAsBoolean() || !action.returned.isEmpty()
            || action.target.interpretation == null || !action.target.interpretation.semanticComplete || !action.target.interpretation.problem.isEmpty()
            || !Objects.equals(action.state, action.target.interpretation.state)) return unchanged("能源行动或授权不完整");
        TileEntity tile = world.getTileEntity(p[0], p[1], p[2]);
        ForgeGregTechMachines machines = ForgeGregTechMachines.from(content);
        ForgeGregTechMachines.Definition definition;
        long delta;
        boolean steam;
        try {
            definition = machines.definition(action.state);
            steam = definition.energyStore != null && definition.energyStore.steamPowered();
            if (definition.energyStore == null || !definition.energyStore.supports(action.target.interpretation.identity) || tile == null || !definition.matches(tile) || !owner(tile, actor)
                || player(world, actor) == null) return unchanged("能源所属机器或玩家已变化");
            Interpretation before = observe(world, p, tile, action, content);
            if (before == null || !before.semanticComplete || !before.problem.isEmpty()
                || !action.expected.identity.equals(before.identity) || world.getBlockMetadata(p[0], p[1], p[2]) != action.expected.sourceToken
                || !Objects.equals(action.expected.state, before.comparisonState())) return unchanged("能源 expected现场已变化");
            Plan checked = local(new Actual(action.target, before.identity, before.comparisonState(), action.expected.sourceToken,
                true, action.expected.solidSupport, Collections.emptyList(), false, before.problem), Mode.SURVIVAL, action.force, content);
            if (checked == null || checked.action == null || !same(action.materials.get(0), checked.action.materials.get(0))) return unchanged("能源差量与完整材料预扣不符");
            delta = Math.subtractExact(GregTechEnergyMaterials.amount(action.state, steam), GregTechEnergyMaterials.amount(before.comparisonState(), steam));
            if (steam) definition.energyStore.prepareSteam(tile, action.state, delta);
            else definition.energyStore.prepare(tile, action.state, delta);
            if (!live.getAsBoolean() || tile != world.getTileEntity(p[0], p[1], p[2]) || !definition.matches(tile) || !owner(tile, actor) || player(world, actor) == null)
                return unchanged("能源写入前机器或授权变化");
        } catch (ReflectiveOperationException | IOException | RuntimeException failure) {
            return new Outcome(Disposition.UNCHANGED, false, Collections.emptyList(), Collections.emptyList(),
                "能源只读预检失败，未发起写入", ForgeGregTechMachines.cause(failure));
        }
        long actualDelta;
        try { actualDelta = steam ? definition.energyStore.writeSteam(tile, action.state, delta) : definition.energyStore.write(tile, action.state, delta); }
        catch (ForgeBlockContent.HostEncodingGap beforeWrite) { return unchanged(beforeWrite.getMessage()); }
        catch (IOException | RuntimeException failure) { return unknown("能源写入已发起，保留共同预扣", ForgeGregTechMachines.cause(failure)); }
        try {
            if (actualDelta > 0) { tile.markDirty(); world.markBlockForUpdate(p[0], p[1], p[2]); }
            Interpretation after = observe(world, p, tile, action, content);
            if (!live.getAsBoolean() || tile != world.getTileEntity(p[0], p[1], p[2]) || !definition.matches(tile) || !owner(tile, actor)
                || player(world,actor) == null || world.getBlockMetadata(p[0],p[1],p[2]) != action.expected.sourceToken
                || after == null || !action.target.interpretation.identity.equals(after.identity) || !after.semanticComplete || !after.problem.isEmpty()) return unknown("能源原生调用后现场、身份或授权变化", null);
            if (actualDelta == 0) {
                // false只是未接纳；只有原身份及完整正式现场均不变，才允许共同层结算为未写入。
                return Objects.equals(action.expected.state,after.comparisonState())
                    ? unchanged("原生能源未受理且完整现场不变") : unknown("原生能源未受理但其它正式状态变化",null);
            }
            if (actualDelta != delta || !Objects.equals(action.target.interpretation.comparisonState(), after.comparisonState()))
                return unknown("能源实际增量或完整目标读回不符", null);
            Material used = GregTechEnergyMaterials.material(actualDelta, steam);
            if (!same(used,action.materials.get(0))) return unknown("能源实际用量键与共同预扣不符",null);
            return new Outcome(Disposition.APPLIED, true, Collections.singletonList(used), Collections.emptyList(), "能源真实正差量已写入并完整回证");
        } catch (ReflectiveOperationException | IOException | RuntimeException failure) { return unknown("能源写入已发起，保留共同预扣", ForgeGregTechMachines.cause(failure)); }
    }

    /** 空气中新机已付成品与整份所选能源；非空原余额不能静默抵扣共同预扣。 */
    public static void applyInstalled(TileEntity tile, SemanticValue state, ForgeGregTechMachines.Definition definition) throws IOException {
        if (definition.energyStore == null) {
            if (GregTechEnergyMaterials.amount(state) != 0 || GregTechEnergyMaterials.amount(state, true) != 0)
                throw new IOException("新机没有对应固定能源承载能力");
            return;
        }
        definition.energyStore.require(state);
        boolean steam = definition.energyStore.steamPowered();
        long amount = GregTechEnergyMaterials.amount(state, steam);
        if (amount != 0) {
            if (steam) definition.energyStore.prepareSteam(tile, state, amount);
            else definition.energyStore.prepare(tile, state, amount);
            long actualDelta = steam ? definition.energyStore.writeSteam(tile, state, amount) : definition.energyStore.write(tile, state, amount);
            if (actualDelta != amount) throw new IOException("新机原生能源实际增量不等整份预扣，安装已发生");
        }
        definition.energyStore.verifyRestored(tile, state);
        if (steam) definition.energyStore.verifySteamRestored(tile, state);
    }
    /** 所选资源的正差动作由本 owner 认领；共享 fluid 材料键不作为 steam 动作的单独标记。 */
    private static boolean owns(Action action, ForgeBlockContent content) throws IOException {
        if (action.operation != Operation.INSTALL || action.expected == null || !action.expected.tileEntity
            || action.target.interpretation == null) return false;
        if (action.materials.stream().anyMatch(material -> GregTechEnergyMaterials.ID.equals(material.identity))) return true;
        ForgeGregTechMachines.Definition definition = ForgeGregTechMachines.from(content).definition(action.state);
        if (definition.energyStore == null || !definition.energyStore.supports(action.target.interpretation.identity)) return false;
        boolean steam = definition.energyStore.steamPowered();
        return GregTechEnergyMaterials.amount(action.state, steam) != GregTechEnergyMaterials.amount(action.expected.state, steam);
    }
    private static SemanticValue remainder(SemanticValue state, boolean steam) {
        SemanticValue resources = SemanticFields.get(state, "resources");
        return resources == null ? state : SemanticFields.with(state, "resources", SemanticFields.without(resources, steam ? "stored_steam" : "stored_energy"));
    }
    private static boolean same(Material a, Material b) {
        return a.identity.equals(b.identity) && a.damage == b.damage && a.count == b.count && Arrays.equals(a.data(), b.data());
    }
    private static boolean owner(TileEntity tile, UUID actor) throws ReflectiveOperationException {
        return !(Boolean) tile.getClass().getMethod("privateAccess").invoke(tile) || actor.equals(tile.getClass().getMethod("getOwnerUuid").invoke(tile));
    }
    private static EntityPlayer player(WorldServer world, UUID actor) {
        for (Object candidate : world.playerEntities) if (candidate instanceof EntityPlayer) {
            EntityPlayer value = (EntityPlayer) candidate;
            if (!value.isDead && value.worldObj == world && actor.equals(value.getUniqueID())) return value;
        }
        return null;
    }
    private static Interpretation observe(WorldServer world, int[] p, TileEntity tile, Action action, ForgeBlockContent content) throws IOException {
        String host = (String) Block.blockRegistry.getNameForObject(world.getBlock(p[0], p[1], p[2]));
        return content.observeContent(host, world.getBlockMetadata(p[0], p[1], p[2]), tile, action.target.interpretation);
    }
    private static Plan unsupported(String reason) { return new Plan(Result.of(Status.UNSUPPORTED, reason), null); }
    private static Outcome unchanged(String reason) { return new Outcome(Disposition.UNCHANGED, false, Collections.emptyList(), Collections.emptyList(), reason); }
    private static Outcome unknown(String reason, Throwable failure) { return new Outcome(Disposition.UNKNOWN, false, Collections.emptyList(), Collections.emptyList(), reason, failure); }
}
