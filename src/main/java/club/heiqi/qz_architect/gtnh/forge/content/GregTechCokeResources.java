package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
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
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCokeProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 仅Coke本地私有存量的leaf；预扣/INSTALL/回执、可选资源保护均由现ResourceOperations宿主消费。 */
final class GregTechCokeResources implements GregTechResourceOperations {
    private final GregTechCokeBinding binding; private final ForgeGregTechMachines.Definition definition;
    GregTechCokeResources(GregTechCokeBinding binding, ForgeGregTechMachines.Definition definition) { this.binding = binding; this.definition = definition; }
    private Object meta(TileEntity tile) throws IOException {
        binding.source(definition);
        try {
            if (tile == null || !definition.matches(tile)) throw GregTechCokeCodec.gap("焦炉资源载体不属于固定Definition");
            Object meta = tile.getClass().getMethod("getMetaTileEntity").invoke(tile); binding.source.shape(meta); return meta;
        }
        catch (ReflectiveOperationException failure) { throw new IOException("焦炉资源本地载体读取失败", ForgeGregTechMachines.cause(failure)); }
    }
    private SemanticValue observe(Object meta) throws IOException { return binding.source(definition).observe(definition, meta); }
    private void schema(SemanticValue target) throws IOException {
        binding.source(definition); String invalid = GregTechCokeProfile.storeProblem(GregTechCokeProfile.resource(target)); if (!invalid.isEmpty()) throw GregTechCokeCodec.gap(invalid);
    }
    private void prepare(Object meta, SemanticValue target, SemanticValue held) throws IOException {
        schema(target); SemanticValue wanted = GregTechCokeProfile.resource(target); if (wanted == null || GregTechCokeProfile.delta(wanted, held) == 0) return;
        GregTechCokeCodec.OperationFacts fixed = binding.require(definition); fixed.shape(meta, meta == binding.prototype); fixed.target(wanted, held, definition, meta);
    }
    private static SemanticValue remainder(SemanticValue state) {
        SemanticValue resources = SemanticFields.get(state, "resources"); if (resources != null) { resources = SemanticFields.without(resources, GregTechCokeProfile.RESOURCE); state = resources.propertyValues().isEmpty() ? SemanticFields.without(state, "resources") : SemanticFields.with(state, "resources", resources); } return state;
    }
    @Override public Plan plan(Actual actual, Mode mode, boolean force, ForgeBlockContent content) throws IOException {
        if (mode != Mode.SURVIVAL || actual == null || actual.target == null || actual.target.interpretation == null || !actual.tileEntity || actual.state == null) return null;
        Interpretation target = actual.target.interpretation;
        if (GregTechCokeProfile.resource(target.state) == null || !actual.identity.equals(target.identity) || !binding.source.canonical.equals(SemanticFields.text(actual.state, "machine"))) return null;
        if (!target.semanticComplete || !target.problem.isEmpty() || !actual.problem.isEmpty()) return new Plan(Result.of(Status.UNSUPPORTED, "焦炉流体需要完整目标与真实本地来源"), null);
        if (!actual.members.isEmpty() || !actual.target.members.isEmpty() || !remainder(target.comparisonState()).equals(remainder(actual.state))) return null;
        try {
            schema(target.state); SemanticValue wanted = GregTechCokeProfile.resource(target.state), held = GregTechCokeProfile.resource(actual.state);
            List<Material> missing = GregTechCokeProfile.materials(wanted, held); if (missing.isEmpty()) return new Plan(Result.of(Status.SATISFIED, "焦炉目标持液已满足"), null);
            prepare(binding.prototype, target.state, held);
            return new Plan(Result.of(Status.NEEDED, "以共同INSTALL正差付料补齐焦炉私有持液"), new Action(Operation.INSTALL, Collections.singletonList(new Placement(actual.target, actual.identity, target.state, true, actual)), force, missing, Collections.emptyList()));
        } catch (ForgeBlockContent.HostEncodingGap unavailable) { return new Plan(Result.of(Status.UNSUPPORTED, unavailable.getMessage()), null); }
        catch (IllegalArgumentException conflict) { return new Plan(Result.of(Status.CONFLICT, conflict.getMessage()), null); }
    }
    @Override public Outcome execute(WorldServer world, int[] p, Action action, ForgeBlockContent content, UUID actor, BooleanSupplier live) throws IOException {
        if (action.operation != Operation.INSTALL || action.expected == null || !action.expected.tileEntity || GregTechCokeProfile.resource(action.state) == null) return null;
        if (action.placements.size() != 1 || actor == null || !live.getAsBoolean() || !action.returned.isEmpty() || action.target.interpretation == null || !action.target.interpretation.semanticComplete || !action.target.interpretation.problem.isEmpty() || !action.state.equals(action.target.interpretation.state)) return unchanged("焦炉资源行动、授权或目标失效");
        ForgeGregTechMachines machines = ForgeGregTechMachines.from(content); TileEntity tile = world.getTileEntity(p[0], p[1], p[2]); Object meta; SemanticValue held; List<Material> used; Interpretation before;
        try {
            if (machines == null || machines.definition(action.state) != definition || tile == null || !definition.matches(tile) || !owner(tile, actor) || player(world, actor) == null) return unchanged("焦炉资源原型、现场或操作者失效");
            before = observe(world, p, tile, action, content);
            if (before == null || !before.semanticComplete || !before.problem.isEmpty() || !action.expected.identity.equals(before.identity) || world.getBlockMetadata(p[0], p[1], p[2]) != action.expected.sourceToken || !action.expected.state.equals(before.comparisonState()) || !remainder(action.target.interpretation.comparisonState()).equals(remainder(before.comparisonState()))) return unchanged("焦炉expected正式状态或其它配置已变化");
            meta = meta(tile); held = observe(meta); used = GregTechCokeProfile.materials(GregTechCokeProfile.resource(action.state), held); if (!same(used, action.materials)) return unchanged("焦炉完整流体key正差与共同预扣不符");
            prepare(meta, action.state, held);
            if (!live.getAsBoolean() || tile != world.getTileEntity(p[0], p[1], p[2]) || !owner(tile, actor) || !held.equals(observe(meta))) return unchanged("焦炉写前现场或授权变化");
        } catch (ForgeBlockContent.HostEncodingGap | IllegalArgumentException unavailable) { return unchanged(unavailable.getMessage()); }
        catch (ReflectiveOperationException failure) { throw new IOException("焦炉资源只读权限检查失败", ForgeGregTechMachines.cause(failure)); }
        try {
            // 首次normal setter之后失败保留UNKNOWN与预扣，不猜测回滚真实资源。
            binding.require(definition).writePaid(definition, meta, GregTechCokeProfile.resource(action.state)); tile.markDirty(); world.markBlockForUpdate(p[0], p[1], p[2]);
            if (!live.getAsBoolean() || tile != world.getTileEntity(p[0], p[1], p[2]) || !definition.matches(tile) || !owner(tile, actor)) return unknown("焦炉写后现场或授权变化", null);
            SemanticValue after = observe(meta), expected = GregTechCokeCodec.merged(GregTechCokeProfile.resource(action.state), held); Interpretation result = observe(world, p, tile, action, content);
            if (!expected.equals(after) || !same(used, GregTechCokeProfile.materials(after, held)) || result == null || !result.semanticComplete || !result.problem.isEmpty() || !remainder(before.comparisonState()).equals(remainder(result.comparisonState()))) return unknown("焦炉实际流体增量或完整正式状态未回证", null);
            return new Outcome(Disposition.APPLIED, true, used, Collections.emptyList(), "焦炉normal setter与完整持久存量正差已确认");
        } catch (IOException | ReflectiveOperationException | RuntimeException failure) { return unknown("焦炉流体写入已开始，保留预扣与现场", ForgeGregTechMachines.cause(failure)); }
    }
    @Override public SemanticValue configurationState(Object meta, SemanticValue target) throws IOException { return GregTechCokeCodec.withResource(target, observe(meta)); }
    @Override public void preflightRewrite(Object meta, SemanticValue target) throws IOException { schema(target); binding.source.shape(meta); }
    @Override public void preflightNew(SemanticValue target) throws IOException { prepare(binding.prototype, target, GregTechCokeCodec.empty()); }
    private static final class Token {
        final GregTechCokeBinding owner; final SemanticValue value; final NBTTagCompound[] ordinary;
        Token(GregTechCokeBinding owner, SemanticValue value, NBTTagCompound[] ordinary) { this.owner = owner; this.value = value; this.ordinary = ordinary; }
    }
    @Override public Object prepareRestore(Object meta, SemanticValue target, boolean newMachine) throws IOException {
        ItemStack[] slots = binding.source(definition).shape(meta); SemanticValue held = observe(meta); prepare(newMachine ? binding.prototype : meta, target, newMachine ? GregTechCokeCodec.empty() : held);
        NBTTagCompound[] ordinary = null; if (!newMachine && SemanticFields.get(target, "inventory") == null) { ordinary = new NBTTagCompound[slots.length]; for (int slot = 0; slot < slots.length; slot++) if (slots[slot] != null) ordinary[slot] = slots[slot].writeToNBT(new NBTTagCompound()); }
        SemanticValue wanted = GregTechCokeProfile.resource(target); SemanticValue value = wanted == null ? held : GregTechCokeCodec.merged(wanted, held); return new Token(binding, value, ordinary);
    }
    @Override public void finishRestore(TileEntity tile, SemanticValue target, ForgeGregTechMachines.Definition definition, Object raw) throws IOException {
        if (this.definition != definition || !(raw instanceof Token) || ((Token) raw).owner != binding) throw GregTechCokeCodec.gap("焦炉资源恢复token不属本用途"); Token token = (Token) raw; Object meta = meta(tile);
        if (!token.value.equals(observe(meta))) throw GregTechCokeCodec.gap("焦炉资源恢复未完整读回");
        if (token.ordinary != null) { ItemStack[] slots = binding.source.shape(meta); for (int slot = 0; slot < slots.length; slot++) if (!java.util.Objects.equals(token.ordinary[slot], slots[slot] == null ? null : slots[slot].writeToNBT(new NBTTagCompound()))) throw GregTechCokeCodec.gap("焦炉未声明库存目标的真实本地槽被改写"); }
    }
    @Override public void applyInstalled(TileEntity tile, SemanticValue target, ForgeGregTechMachines.Definition definition) throws IOException {
        if (this.definition != definition) throw GregTechCokeCodec.gap("焦炉INSTALL跨Definition"); SemanticValue wanted = GregTechCokeProfile.resource(target); Object meta = meta(tile);
        if (wanted == null || GregTechCokeProfile.delta(wanted, observe(meta)) == 0) return; binding.require(definition).writePaid(definition, meta, wanted); tile.markDirty();
    }
    private static boolean same(List<Material> a, List<Material> b) { if (a.size() != b.size()) return false; for (int at = 0; at < a.size(); at++) { Material x = a.get(at), y = b.get(at); if (!x.identity.equals(y.identity) || x.damage != y.damage || x.count != y.count || !Arrays.equals(x.data(), y.data())) return false; } return true; }
    private static boolean owner(TileEntity tile, UUID actor) throws ReflectiveOperationException { return !(Boolean) tile.getClass().getMethod("privateAccess").invoke(tile) || actor.equals(tile.getClass().getMethod("getOwnerUuid").invoke(tile)); }
    private static EntityPlayer player(WorldServer world, UUID actor) { for (Object raw : world.playerEntities) if (raw instanceof EntityPlayer) { EntityPlayer player = (EntityPlayer) raw; if (!player.isDead && player.worldObj == world && actor.equals(player.getUniqueID())) return player; } return null; }
    private static Interpretation observe(WorldServer world, int[] p, TileEntity tile, Action action, ForgeBlockContent content) throws IOException { return content.observeContent((String) Block.blockRegistry.getNameForObject(world.getBlock(p[0], p[1], p[2])), world.getBlockMetadata(p[0], p[1], p[2]), tile, action.target.interpretation); }
    private static Outcome unchanged(String reason) { return new Outcome(Disposition.UNCHANGED, false, Collections.emptyList(), Collections.emptyList(), reason); }
    private static Outcome unknown(String reason, Throwable failure) { return new Outcome(Disposition.UNKNOWN, false, Collections.emptyList(), Collections.emptyList(), reason, failure); }
}
