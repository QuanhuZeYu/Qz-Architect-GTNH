package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.Collections;
import java.util.EnumSet;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechOreFactoryProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;

/** 两代矿厂专属配置；正常工具保持普通库存与共同pending输出。 */
public final class GregTechOreFactoryBinding implements GregTechMetaBindings.Binding, GregTechMetaBindings.CarrierResourceGuard {
    private static final String ID = GregTechOreFactoryProfile.ID;
    private static final GregTechConfiguration.Declaration CONFIGURATION = new GregTechConfiguration.Declaration(
        Collections.singleton(ID), Collections.emptySet(), true,
        EnumSet.of(GregTechConfiguration.Role.RESTORE_PLACEMENT, GregTechConfiguration.Role.RESTORE_FINAL));
    private final Object prototype;
    private final GregTechOreFactoryFacts.SourceFacts source;
    private final GregTechOreFactoryFacts.OperationFacts operations;
    private final Throwable sourceFailure, operationFailure;
    public GregTechOreFactoryBinding() { prototype = null; source = null; operations = null; sourceFailure = operationFailure = null; }
    private GregTechOreFactoryBinding(Object prototype) {
        this.prototype = prototype; GregTechOreFactoryFacts.SourceFacts found = null; Throwable problem = null;
        try { found = new GregTechOreFactoryFacts.SourceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | LinkageError failure) { problem = GregTechAbi.expectedFailure(failure); }
        source = found; sourceFailure = problem; GregTechOreFactoryFacts.OperationFacts normal = null; problem = null;
        if (found != null) try { normal = new GregTechOreFactoryFacts.OperationFacts(found); }
        catch (ReflectiveOperationException | IOException | LinkageError failure) { problem = GregTechAbi.expectedFailure(failure); }
        operations = normal; operationFailure = problem;
    }
    @Override public boolean probe(Object prototype) { return GregTechOreFactoryFacts.descriptor(prototype) != null; }
    @Override public boolean requiredFor(Object prototype) { return probe(prototype); }
    @Override public boolean requiresConfiguration() { return true; }
    @Override public boolean retainsSourceEvidence(String root) { return GregTechOreFactoryProfile.INSTANCE.sourceFields().contains(root); }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try { source(definition, null).target(GregTechMetaProfiles.values(state, ID), state); return ""; }
        catch (IOException invalid) { return invalid.getMessage(); }
    }
    @Override public void preflightTarget(ForgeGregTechMachines.Definition definition, SemanticValue state) throws IOException {
        source(definition, null).target(GregTechMetaProfiles.values(state, ID), state); normal(definition);
    }
    @Override public void preflightCarrierRemoval(ForgeGregTechMachines.Definition definition, TileEntity tile) throws IOException {
        try { Object meta = tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
            source(definition, meta).carrier.live(meta, source.registry.id, definition.baseType, false, "矿厂移除"); source.pending(meta);
        } catch (ReflectiveOperationException failure) { throw new IOException("矿厂移除载体读取失败", failure); }
    }
    @Override public void requireResourceTarget(ForgeGregTechMachines.Definition definition, SemanticValue state, Object meta) throws IOException {
        source(definition, meta).target(GregTechMetaProfiles.values(state, ID), state); if (meta != null) source.pending(meta);
    }
    @Override public void writeCarrierResources(ForgeGregTechMachines.Definition definition, SemanticValue state, NBTTagCompound tag, boolean existing) throws IOException { requireResourceTarget(definition, state, null); }
    @Override public void preflightResourceReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException { requireResourceTarget(definition, state, meta); }
    @Override public void verifyResourceReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException { requireResourceTarget(definition, state, meta); }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return probe(prototype) ? new GregTechOreFactoryBinding(prototype) : null; }
    @Override public GregTechMetaBindings.Binding bindRequiredEntry(Object prototype, GregTechMetaBindings.Binding operation) {
        return operation instanceof GregTechOreFactoryBinding && ((GregTechOreFactoryBinding) operation).prototype == prototype ? operation : bindEntry(prototype);
    }
    @Override public GregTechConfiguration.Declaration configurationDeclaration() { return CONFIGURATION; }
    private GregTechOreFactoryFacts.SourceFacts source(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        if (definition == null || definition.prototype() != prototype || definition.profiles.binding(ID) != this && definition.profiles.requiredBinding(ID) != this) throw GregTechOreFactoryFacts.gap("配置固定用途变化");
        if (source == null) throw sourceFailure == null ? GregTechOreFactoryFacts.gap("来源尚未绑定") : GregTechAbi.expectedGap("集成矿厂来源不可用", sourceFailure);
        source.require(definition, meta); return source;
    }
    private GregTechOreFactoryFacts.OperationFacts normal(ForgeGregTechMachines.Definition definition) throws IOException {
        source(definition, null);
        if (operations == null) throw operationFailure == null ? GregTechOreFactoryFacts.gap("正常工具尚未绑定") : GregTechAbi.expectedGap("集成矿厂正常工具不可用", operationFailure);
        return operations;
    }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try { normal(definition); return requiredStateProblem(definition, state); } catch (IOException failure) { return failure.getMessage(); }
    }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException { source(definition, meta); return -1; }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) throws IOException {
        if (slots != 2) throw GregTechOreFactoryFacts.gap("普通库存需要两槽"); return source(definition, null).source(raw);
    }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue value) throws IOException { return source(definition, meta).configuration(meta); }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        source(definition, meta).checked(value); if (meta != null) source.configuration(meta);
    }
    @Override public void preflightActor(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta, EntityPlayer actor) throws IOException {
        preflight(definition, value, meta); normal(definition).preflight(definition, meta, value, actor);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException { apply(definition, value, meta, null); }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta, EntityPlayer actor) throws IOException {
        preflight(definition, value, meta); normal(definition).apply(definition, meta, value, actor);
    }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {}
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        preflight(definition, value, null); normal(definition);
        // 新载体只写所属叶两配置根，保留正常构造的运行批量/产物缓存。
        tag.setInteger(source.descriptor.modeRoot, GregTechOreFactoryFacts.mode(value));
        tag.setBoolean(source.descriptor.stoneRoot, GregTechOreFactoryFacts.stone(value));
    }
    @Override public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException { preflight(definition, value, null); normal(definition); }
    @Override public void preflightReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        preflight(definition, GregTechMetaProfiles.values(state, ID), meta); normal(definition);
        source.target(GregTechMetaProfiles.values(state, ID), state); if (meta != null) source.pending(meta);
        if (role == GregTechConfiguration.Role.EXISTING_LOAD) throw GregTechOreFactoryFacts.gap("原位配置须保持同MTE并沿正常工具");
    }
    @Override public void verifyReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        preflightReload(definition, state, tile, meta, role);
        if (!GregTechMetaProfiles.values(state, ID).equals(source.configuration(meta))) throw GregTechOreFactoryFacts.gap("新载体配置回证不符");
    }
}
