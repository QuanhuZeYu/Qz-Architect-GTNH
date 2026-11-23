package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.Collections;
import java.util.EnumSet;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechPurificationProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;

/** 仅持有调试、并行与主控意图；周期权益由独立资源Binding保护。 */
public final class GregTechPurificationBinding implements GregTechMetaBindings.Binding {
    private static final String ID = GregTechPurificationProfile.ID;
    private static final GregTechConfiguration.Declaration CONFIGURATION = new GregTechConfiguration.Declaration(
        Collections.singleton(ID), Collections.emptySet(), true,
        EnumSet.of(GregTechConfiguration.Role.RESTORE_PLACEMENT, GregTechConfiguration.Role.RESTORE_FINAL));
    private final Object prototype;
    private final GregTechPurificationFacts.SourceFacts source;
    private final GregTechPurificationFacts.OperationFacts operations;
    private final Throwable sourceFailure, operationFailure;
    public GregTechPurificationBinding() { prototype = null; source = null; operations = null; sourceFailure = operationFailure = null; }
    private GregTechPurificationBinding(Object prototype) {
        this.prototype = prototype; GregTechPurificationFacts.SourceFacts found = null; Throwable problem = null;
        try { found = new GregTechPurificationFacts.SourceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | LinkageError failure) { problem = GregTechAbi.expectedFailure(failure); }
        source = found; sourceFailure = problem; GregTechPurificationFacts.OperationFacts normal = null; problem = null;
        if (found != null) try { normal = new GregTechPurificationFacts.OperationFacts(found); }
        catch (ReflectiveOperationException | IOException | LinkageError failure) { problem = GregTechAbi.expectedFailure(failure); }
        operations = normal; operationFailure = problem;
    }
    @Override public boolean probe(Object prototype) { return GregTechPurificationFacts.descriptor(prototype) != null; }
    @Override public boolean requiredFor(Object prototype) { return probe(prototype); }
    @Override public boolean requiresConfiguration() { return true; }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return probe(prototype) ? new GregTechPurificationBinding(prototype) : null; }
    @Override public GregTechMetaBindings.Binding bindRequiredEntry(Object prototype, GregTechMetaBindings.Binding operation) {
        return operation instanceof GregTechPurificationBinding && ((GregTechPurificationBinding) operation).prototype == prototype ? operation : bindEntry(prototype);
    }
    @Override public GregTechConfiguration.Declaration configurationDeclaration() { return CONFIGURATION; }
    private GregTechPurificationFacts.SourceFacts source(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        if (definition == null || definition.prototype() != prototype || definition.profiles.binding(ID) != this && definition.profiles.requiredBinding(ID) != this) throw GregTechPurificationFacts.gap("配置固定用途变化");
        if (source == null) throw sourceFailure == null ? GregTechPurificationFacts.gap("来源尚未绑定") : GregTechAbi.expectedGap("净水来源不可用", sourceFailure);
        source.require(definition, meta); return source;
    }
    private GregTechPurificationFacts.OperationFacts normal(ForgeGregTechMachines.Definition definition) throws IOException {
        source(definition, null);
        if (operations == null) throw operationFailure == null ? GregTechPurificationFacts.gap("正常工具尚未绑定") : GregTechAbi.expectedGap("净水正常工具不可用", operationFailure);
        return operations;
    }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try { source(definition, null).checked(GregTechMetaProfiles.values(state, ID)); return ""; } catch (IOException failure) { return failure.getMessage(); }
    }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try { normal(definition); return requiredStateProblem(definition, state); } catch (IOException failure) { return failure.getMessage(); }
    }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException { source(definition, meta); return -1; }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) throws IOException {
        if (slots != 2) throw GregTechPurificationFacts.gap("普通库存需要两槽"); return source(definition, null).source(raw);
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
    @Override public boolean retainsSourceEvidence(String root) { return GregTechPurificationProfile.INSTANCE.sourceFields().contains(root); }
    @Override public void preflightCarrierRemoval(ForgeGregTechMachines.Definition definition, TileEntity tile) throws IOException {
        Object meta = GregTechPurificationFacts.meta(tile); source(definition, meta).detached(meta);
    }
    @Override public void prepareNewCarrier(ForgeGregTechMachines.Definition definition, TileEntity tile, EntityPlayer actor) throws IOException {
        Object meta = GregTechPurificationFacts.meta(tile); source(definition, meta).detached(meta);
    }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {}
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        preflight(definition, value, null); normal(definition);
        // 新载体仅补原生构造缺省，目标值由正常setter应用；绝不写controller伪造绑定。
        if (source.descriptor.plant) { if (!tag.hasKey("debugMode")) tag.setBoolean("debugMode", false); }
        else if (!tag.hasKey("configuredParallel")) tag.setInteger("configuredParallel", 1);
    }
    @Override public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException { preflight(definition, value, null); normal(definition); }
    @Override public void preflightReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        preflight(definition, GregTechMetaProfiles.values(state, ID), meta); normal(definition);
        if (meta != null) source.detached(meta);
        if (role == GregTechConfiguration.Role.EXISTING_LOAD) throw GregTechPurificationFacts.gap("原位配置须保持同MTE并沿正常工具");
    }
    @Override public void verifyReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        preflightReload(definition, state, tile, meta, role);
        if (!GregTechMetaProfiles.values(state, ID).equals(source.configuration(meta))) throw GregTechPurificationFacts.gap("新载体配置回证不符");
    }
}
