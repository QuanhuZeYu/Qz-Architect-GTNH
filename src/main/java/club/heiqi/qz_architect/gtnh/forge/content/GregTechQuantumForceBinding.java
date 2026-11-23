package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.Collections;
import java.util.EnumSet;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechQuantumForceProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;

/** 配置与运行资源独立绑定；原位两开关只走正常真人螺丝刀。 */
public final class GregTechQuantumForceBinding implements GregTechMetaBindings.Binding {
    private static final String ID = GregTechQuantumForceProfile.ID;
    private static final GregTechConfiguration.Declaration CONFIGURATION = new GregTechConfiguration.Declaration(
        Collections.singleton(ID), Collections.emptySet(), true, EnumSet.of(GregTechConfiguration.Role.RESTORE_PLACEMENT, GregTechConfiguration.Role.RESTORE_FINAL));
    private final Object prototype;
    private final GregTechQuantumForceFacts.SourceFacts source;
    private final GregTechQuantumForceFacts.OperationFacts operations;
    private final Throwable sourceFailure, operationFailure;
    public GregTechQuantumForceBinding() { prototype = null; source = null; operations = null; sourceFailure = operationFailure = null; }
    private GregTechQuantumForceBinding(Object prototype) {
        this.prototype = prototype;
        GregTechQuantumForceFacts.SourceFacts found = null; Throwable problem = null;
        try { found = new GregTechQuantumForceFacts.SourceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | LinkageError failure) { problem = GregTechAbi.expectedFailure(failure); }
        source = found; sourceFailure = problem;
        GregTechQuantumForceFacts.OperationFacts normal = null; problem = null;
        if (found != null) try { normal = new GregTechQuantumForceFacts.OperationFacts(found); }
        catch (ReflectiveOperationException | IOException | LinkageError failure) { problem = GregTechAbi.expectedFailure(failure); }
        operations = normal; operationFailure = problem;
    }
    @Override public boolean probe(Object prototype) { return GregTechQuantumForceFacts.matches(prototype); }
    @Override public boolean requiresConfiguration() { return true; }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return probe(prototype) ? new GregTechQuantumForceBinding(prototype) : null; }
    @Override public GregTechMetaBindings.Binding bindRequiredEntry(Object prototype, GregTechMetaBindings.Binding operation) {
        return operation instanceof GregTechQuantumForceBinding && ((GregTechQuantumForceBinding) operation).prototype == prototype ? operation : bindEntry(prototype);
    }
    @Override public GregTechConfiguration.Declaration configurationDeclaration() { return CONFIGURATION; }
    private GregTechQuantumForceFacts.SourceFacts source(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        if (definition == null || definition.prototype() != prototype
            || definition.profiles.binding(ID) != this && definition.profiles.requiredBinding(ID) != this) throw GregTechQuantumForceFacts.gap("固定配置用途变化");
        if (source == null) {
            if (sourceFailure == null) throw GregTechQuantumForceFacts.gap("来源事实尚未绑定");
            throw GregTechAbi.expectedGap("量子配置来源事实不可用", sourceFailure);
        }
        source.require(definition, meta); return source;
    }
    private GregTechQuantumForceFacts.OperationFacts normal(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        source(definition, meta);
        if (operations == null) {
            if (operationFailure == null) throw GregTechQuantumForceFacts.gap("操作事实尚未绑定");
            throw GregTechAbi.expectedGap("量子正常工具事实不可用", operationFailure);
        }
        return operations;
    }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try {
            source(definition, null); GregTechQuantumForceFacts.checked(GregTechMetaProfiles.values(state, ID));
            SemanticValue raw = SemanticFields.get(state, "properties"); if (raw != null) GregTechQuantumForceFacts.capture(ForgeSemanticNbt.compound(raw));
            return "";
        } catch (IOException failure) { return failure.getMessage(); }
    }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try { normal(definition, null); return requiredStateProblem(definition, state); } catch (IOException failure) { return failure.getMessage(); }
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) throws IOException {
        source(definition, null); return GregTechQuantumForceFacts.capture(raw);
    }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue value) throws IOException { return source(definition, meta).configuration(meta); }
    @Override public void preflightTarget(ForgeGregTechMachines.Definition definition, SemanticValue state) throws IOException {
        String problem = requiredStateProblem(definition, state); if (!problem.isEmpty()) throw GregTechQuantumForceFacts.gap(problem);
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        source(definition, meta); GregTechQuantumForceFacts.checked(value); if (meta != null) source.configuration(meta);
    }
    @Override public void preflightActor(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta, EntityPlayer actor) throws IOException {
        preflight(definition, value, meta); normal(definition, meta).preflight(definition, meta, value, actor);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException { apply(definition, value, meta, null); }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta, EntityPlayer actor) throws IOException {
        preflight(definition, value, meta); normal(definition, meta).apply(definition, meta, value, actor);
    }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {}
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        preflight(definition, value, null); normal(definition, null);
        // 仅新载体的明确配置load片段；原位调用工具，不重载整机。
        tag.setBoolean("mFluidMode", GregTechQuantumForceFacts.flag(value, "mFluidMode")); tag.setBoolean("renderDisabled", GregTechQuantumForceFacts.flag(value, "renderDisabled"));
    }
    @Override public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        preflight(definition, value, null); normal(definition, null); // 原位片段不写，实际整load由角色门禁拒绝。
    }
    @Override public void preflightReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        if (role == GregTechConfiguration.Role.EXISTING_LOAD) throw GregTechQuantumForceFacts.gap("原位配置禁止完整NBT重载");
        preflightTarget(definition, state); preflight(definition, GregTechMetaProfiles.values(state, ID), meta); normal(definition, meta);
    }
    @Override public void verifyReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        preflightReload(definition, state, tile, meta, role);
        if (!GregTechMetaProfiles.values(state, ID).equals(source.configuration(meta))) throw GregTechQuantumForceFacts.gap("新载体双工具配置回证不符");
    }
}
