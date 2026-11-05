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

/** MIT；EU差量位于其它配置wrapper外，仅接管自己的INSTALL，不把局部资源动作重定为整机材料。 */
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
            long wanted = GregTechEnergyMaterials.amount(target.state), held = GregTechEnergyMaterials.amount(actual.state);
            if (wanted == 0 && held == 0) return null;
            ForgeGregTechMachines.Definition definition = ForgeGregTechMachines.from(content).definition(target.state);
            if (definition.energyStore == null || !definition.energyStore.supports(target.identity)) return null;
            if (!target.semanticComplete || !target.problem.isEmpty() || !actual.problem.isEmpty()) return unsupported("EU动作需要完整目标与现场解释");
            if (!actual.members.isEmpty() || !actual.target.members.isEmpty()) return unsupported("EU资源动作只受理已核单体原型");
            definition.energyStore.require(target.state);
            if (!Objects.equals(remainder(target.comparisonState()), remainder(actual.state))) return null;
            if (held > wanted) return new Plan(Result.of(Status.CONFLICT, "保留多于目标的现场EU，不抽走能源"), null);
            if (held == wanted) return new Plan(Result.of(Status.SATISFIED, "未裁剪EU余额已满足目标"), null);
            if (held >= definition.energyStore.nominalCapacity()) return unsupported("EU写前余额已满或overcap，原增量拒绝且保留现场");
            Material material = GregTechEnergyMaterials.material(Math.subtractExact(wanted, held));
            return new Plan(new Result(Status.NEEDED, material, "仅补齐已核原型EU正差量"),
                new Action(Operation.INSTALL, Collections.singletonList(new Placement(actual.target, actual.identity, target.state, true, actual)),
                    force, Collections.singletonList(material), Collections.emptyList()));
        } catch (IOException invalid) { return unsupported("EU能力或规范不可用：" + invalid.getMessage()); }
    }

    public static Outcome executeLocal(WorldServer world, int[] p, Action action, ForgeBlockContent content, UUID actor, BooleanSupplier live) throws IOException {
        if (action.operation != Operation.INSTALL || action.expected == null || !action.expected.tileEntity
            || action.materials.size() != 1 || !GregTechEnergyMaterials.ID.equals(action.materials.get(0).identity)) return null;
        if (action.placements.size() != 1 || actor == null || !live.getAsBoolean() || !action.returned.isEmpty()
            || action.target.interpretation == null || !action.target.interpretation.semanticComplete || !action.target.interpretation.problem.isEmpty()
            || !Objects.equals(action.state, action.target.interpretation.state)) return unchanged("EU行动或授权不完整");
        TileEntity tile = world.getTileEntity(p[0], p[1], p[2]);
        ForgeGregTechMachines machines = ForgeGregTechMachines.from(content);
        ForgeGregTechMachines.Definition definition;
        long delta;
        try {
            definition = machines.definition(action.state);
            if (definition.energyStore == null || !definition.energyStore.supports(action.target.interpretation.identity) || tile == null || !definition.matches(tile) || !owner(tile, actor)
                || player(world, actor) == null) return unchanged("EU所属机器或玩家已变化");
            Interpretation before = observe(world, p, tile, action, content);
            if (before == null || !before.semanticComplete || !before.problem.isEmpty()
                || !action.expected.identity.equals(before.identity) || world.getBlockMetadata(p[0], p[1], p[2]) != action.expected.sourceToken
                || !Objects.equals(action.expected.state, before.comparisonState())) return unchanged("EU expected现场已变化");
            Plan checked = local(new Actual(action.target, before.identity, before.comparisonState(), action.expected.sourceToken,
                true, action.expected.solidSupport, Collections.emptyList(), false, before.problem), Mode.SURVIVAL, action.force, content);
            if (checked == null || checked.action == null || !same(action.materials.get(0), checked.action.materials.get(0))) return unchanged("EU差量与完整材料预扣不符");
            delta = checked.action.materials.get(0).count;
            definition.energyStore.prepare(tile, action.state, delta);
            if (!live.getAsBoolean() || tile != world.getTileEntity(p[0], p[1], p[2]) || !definition.matches(tile) || !owner(tile, actor))
                return unchanged("EU写入前机器或授权变化");
        } catch (ReflectiveOperationException | IOException | RuntimeException failure) {
            return new Outcome(Disposition.UNCHANGED, false, Collections.emptyList(), Collections.emptyList(),
                "EU只读预检失败，未发起写入", ForgeGregTechMachines.cause(failure));
        }
        long actualDelta;
        try { actualDelta = definition.energyStore.write(tile, action.state, delta); }
        catch (ForgeBlockContent.HostEncodingGap beforeWrite) { return unchanged(beforeWrite.getMessage()); }
        catch (IOException | RuntimeException failure) { return unknown("EU写入已发起，保留共同预扣", ForgeGregTechMachines.cause(failure)); }
        try {
            if (actualDelta > 0) { tile.markDirty(); world.markBlockForUpdate(p[0], p[1], p[2]); }
            Interpretation after = observe(world, p, tile, action, content);
            if (!live.getAsBoolean() || tile != world.getTileEntity(p[0], p[1], p[2]) || !definition.matches(tile) || !owner(tile, actor)
                || player(world,actor) == null || world.getBlockMetadata(p[0],p[1],p[2]) != action.expected.sourceToken
                || after == null || !action.target.interpretation.identity.equals(after.identity) || !after.semanticComplete || !after.problem.isEmpty()) return unknown("EU原生调用后现场、身份或授权变化", null);
            if (actualDelta == 0) {
                // false只是未接纳；只有原身份及完整正式现场均不变，才允许共同层结算为未写入。
                return Objects.equals(action.expected.state,after.comparisonState())
                    ? unchanged("原生EU未受理且完整现场不变") : unknown("原生EU未受理但其它正式状态变化",null);
            }
            if (actualDelta != delta || !Objects.equals(action.target.interpretation.comparisonState(), after.comparisonState()))
                return unknown("EU实际增量或完整目标读回不符", null);
            Material used = GregTechEnergyMaterials.material(actualDelta);
            if (!same(used,action.materials.get(0))) return unknown("EU实际用量键与共同预扣不符",null);
            return new Outcome(Disposition.APPLIED, true, Collections.singletonList(used), Collections.emptyList(), "EU真实正差量已写入并完整回证");
        } catch (ReflectiveOperationException | IOException | RuntimeException failure) { return unknown("EU写入已发起，保留共同预扣", ForgeGregTechMachines.cause(failure)); }
    }

    /** 空气中新机已付成品与整份EU；非空原生能量不能静默抵扣这份预扣。 */
    public static void applyInstalled(TileEntity tile, SemanticValue state, ForgeGregTechMachines.Definition definition) throws IOException {
        long amount = GregTechEnergyMaterials.amount(state);
        if (amount == 0) {
            if (definition.energyStore != null && definition.energyStore.preservesRawEnergy()) definition.energyStore.verifyRestored(tile,state);
            return;
        }
        if (definition.energyStore == null) throw new IOException("新机没有固定EU承载能力");
        definition.energyStore.prepare(tile, state, amount);
        long actualDelta = definition.energyStore.write(tile, state, amount);
        if (actualDelta != amount) throw new IOException("新机原生EU实际增量不等整份预扣，安装已发生");
        definition.energyStore.verifyRestored(tile,state);
    }
    private static SemanticValue remainder(SemanticValue state) {
        SemanticValue resources = SemanticFields.get(state, "resources");
        return resources == null ? state : SemanticFields.with(state, "resources", SemanticFields.without(resources, "stored_energy"));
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
