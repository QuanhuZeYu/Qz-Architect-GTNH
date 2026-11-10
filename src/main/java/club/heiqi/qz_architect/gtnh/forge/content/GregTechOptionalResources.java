package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Action;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Outcome;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Plan;
import club.heiqi.qz_architect.core.construction.ConstructionData.Actual;
import club.heiqi.qz_architect.core.construction.ConstructionStatus.Mode;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 资源目标缺席时只保持现场；声明目标才委托原owner的供给及精确恢复。 */
final class GregTechOptionalResources implements GregTechResourceOperations {
    private final GregTechResourceOperations owner;
    private final Set<String> keys;
    GregTechOptionalResources(GregTechResourceOperations owner, Set<String> keys) {
        this.owner = owner; this.keys = java.util.Collections.unmodifiableSet(new java.util.LinkedHashSet<>(keys));
    }
    @Override public LocalAction localAction() {
        LocalAction action = owner.localAction();
        if (action == null) return null;
        return new LocalAction() {
            public Plan quote(Actual actual, Mode mode, boolean force, ForgeBlockContent content) throws IOException {
                return actual == null || actual.target == null || actual.target.interpretation == null || !declared(actual.target.interpretation.state)
                    ? null : action.quote(actual, mode, force, content);
            }
            public java.util.Set<String> installationKeys(ForgeGregTechMachines.Definition definition) { return keys; }
            public void preflightInstalled(ForgeGregTechMachines.Definition definition, SemanticValue target) throws IOException { GregTechOptionalResources.this.preflightNew(target); }
            public java.util.List<Session> prepare(LocalContext context) throws IOException { return action.prepare(context); }
            public boolean equivalent(SemanticValue expected, SemanticValue observed) throws IOException { return action.equivalent(expected, observed); }
            public boolean delivered(LocalContext context, club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation after) throws IOException { return action.delivered(context, after); }
        };
    }
    /** 组合时固定的资源归属；单个owner只可证明自己拥有的非空资源集合。 */
    boolean owns(Set<String> resources) { return !resources.isEmpty() && keys.containsAll(resources); }
    @Override public void checkReplacementRemoval(ForgeBlockContent.RestoreContext context) throws IOException { owner.checkReplacementRemoval(context); }
    @Override public boolean preservesReplacementResources(ForgeBlockContent.RestoreContext context) throws IOException { return owner.preservesReplacementResources(context); }
    @Override public Set<String> builtinResourceKeys() { return owner.builtinResourceKeys(); }
    @Override public void writeBuiltinResources(SemanticValue target, net.minecraft.nbt.NBTTagCompound tag, boolean existing) throws IOException {
        owner.writeBuiltinResources(target, tag, existing);
    }
    private boolean declared(SemanticValue state) {
        SemanticValue resources = SemanticFields.get(state, "resources");
        for (String key : keys) if (SemanticFields.get(resources, key) != null) return true;
        return false;
    }
    private SemanticValue owned(SemanticValue state) {
        SemanticValue value = SemanticValue.properties(), resources = SemanticFields.get(state, "resources");
        for (String key : keys) { SemanticValue resource = SemanticFields.get(resources, key); if (resource != null) value = SemanticFields.with(value, key, resource); }
        return value;
    }
    @Override public Plan plan(Actual actual, Mode mode, boolean force, ForgeBlockContent content) throws IOException {
        return actual == null || actual.target == null || actual.target.interpretation == null || !declared(actual.target.interpretation.state) ? null : owner.plan(actual, mode, force, content);
    }
    @Override public Outcome execute(WorldServer world, int[] position, Action action, ForgeBlockContent content, UUID actor, BooleanSupplier live) throws IOException {
        return declared(action.state) ? owner.execute(world, position, action, content, actor, live) : null;
    }
    @Override public SemanticValue configurationState(Object meta, SemanticValue target) throws IOException { return owner.configurationState(meta, target); }
    @Override public void preflightRewrite(Object meta, SemanticValue target) throws IOException { owner.preflightRewrite(meta, owner.configurationState(meta, target)); }
    @Override public void preflightNew(SemanticValue target) throws IOException { if (declared(target)) owner.preflightNew(target); }
    private static final class Retained {
        final SemanticValue resources;
        Retained(SemanticValue resources) { this.resources = resources; }
    }
    @Override public Object prepareRestore(Object meta, SemanticValue target, boolean newMachine) throws IOException {
        if (declared(target)) return owner.prepareRestore(meta, target, newMachine);
        SemanticValue held = owner.configurationState(meta, target);
        owner.preflightRewrite(meta, held);
        return new Retained(owned(held));
    }
    @Override public void finishRestore(TileEntity tile, SemanticValue target, ForgeGregTechMachines.Definition definition, Object token) throws IOException {
        if (!(token instanceof Retained)) { owner.finishRestore(tile, target, definition, token); return; }
        try {
            Object meta = tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
            if (!((Retained) token).resources.equals(owned(owner.configurationState(meta, target)))) throw new IOException("GT未声明资源目标的现场存量在正常配置后变化");
        } catch (ReflectiveOperationException failure) { throw new IOException("GT保留资源写后回证失败", ForgeGregTechMachines.cause(failure)); }
    }
    @Override public void applyInstalledBeforeConfiguration(TileEntity tile, SemanticValue target, ForgeGregTechMachines.Definition definition) throws IOException { if (declared(target)) owner.applyInstalledBeforeConfiguration(tile, target, definition); }
    @Override public void beforeConfiguration(TileEntity tile, SemanticValue target, ForgeGregTechMachines.Definition definition) throws IOException { owner.beforeConfiguration(tile, target, definition); }
    @Override public void applyInstalled(TileEntity tile, SemanticValue target, ForgeGregTechMachines.Definition definition) throws IOException { if (declared(target)) owner.applyInstalled(tile, target, definition); }
}
