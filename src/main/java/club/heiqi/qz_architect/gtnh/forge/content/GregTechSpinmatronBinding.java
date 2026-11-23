package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.Collections;
import java.util.EnumSet;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechSpinmatronProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;

/** 仅持有Spinmatron三项玩家配置；独立八槽转子由资源Binding保护。 */
public final class GregTechSpinmatronBinding implements GregTechMetaBindings.Binding {
    private static final String ID = GregTechSpinmatronProfile.ID;
    private static final GregTechConfiguration.Declaration CONFIGURATION = new GregTechConfiguration.Declaration(
        Collections.singleton(ID), Collections.emptySet(), true,
        EnumSet.of(GregTechConfiguration.Role.RESTORE_PLACEMENT, GregTechConfiguration.Role.RESTORE_FINAL));
    private final Object prototype;
    private final GregTechSpinmatronFacts.SourceFacts source;
    private final GregTechSpinmatronFacts.OperationFacts operations;
    private final Throwable sourceFailure, operationFailure;
    public GregTechSpinmatronBinding() { prototype = null; source = null; operations = null; sourceFailure = operationFailure = null; }
    private GregTechSpinmatronBinding(Object prototype) {
        this.prototype = prototype; GregTechSpinmatronFacts.SourceFacts found = null; Throwable problem = null;
        try { found = new GregTechSpinmatronFacts.SourceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | LinkageError failure) { problem = GregTechAbi.expectedFailure(failure); }
        source = found; sourceFailure = problem; GregTechSpinmatronFacts.OperationFacts normal = null; problem = null;
        if (found != null) try { normal = new GregTechSpinmatronFacts.OperationFacts(found); }
        catch (ReflectiveOperationException | IOException | LinkageError failure) { problem = GregTechAbi.expectedFailure(failure); }
        operations = normal; operationFailure = problem;
    }
    @Override public boolean probe(Object prototype) { return GregTechSpinmatronFacts.matches(prototype); }
    @Override public boolean requiredFor(Object prototype) { return probe(prototype); }
    @Override public boolean requiresConfiguration() { return true; }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return probe(prototype) ? new GregTechSpinmatronBinding(prototype) : null; }
    @Override public GregTechMetaBindings.Binding bindRequiredEntry(Object prototype, GregTechMetaBindings.Binding operation) {
        return operation instanceof GregTechSpinmatronBinding && ((GregTechSpinmatronBinding) operation).prototype == prototype ? operation : bindEntry(prototype);
    }
    @Override public GregTechConfiguration.Declaration configurationDeclaration() { return CONFIGURATION; }
    private GregTechSpinmatronFacts.SourceFacts source(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        if (definition == null || definition.prototype() != prototype || definition.profiles.binding(ID) != this && definition.profiles.requiredBinding(ID) != this) throw GregTechSpinmatronFacts.gap("配置固定用途变化");
        if (source == null) throw sourceFailure == null ? GregTechSpinmatronFacts.gap("来源尚未绑定") : GregTechAbi.expectedGap("Spinmatron来源不可用", sourceFailure);
        source.require(definition, meta); return source;
    }
    private GregTechSpinmatronFacts.OperationFacts normal(ForgeGregTechMachines.Definition definition) throws IOException {
        source(definition, null);
        if (operations == null) throw operationFailure == null ? GregTechSpinmatronFacts.gap("正常工具尚未绑定") : GregTechAbi.expectedGap("Spinmatron正常工具不可用", operationFailure);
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
        if (slots != 2) throw GregTechSpinmatronFacts.gap("普通库存需要两槽"); return source(definition, null).source(raw);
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
        // 新载体由正常load读取玩家配置；不迁移结构与RP缓存。
        tag.setDouble("multiMode", GregTechSpinmatronFacts.mode(value));
        tag.setBoolean("tier2FluidOn", GregTechSpinmatronFacts.flag(value, "tier2FluidOn"));
        tag.setBoolean("turbineAnimationsStatic", GregTechSpinmatronFacts.flag(value, "turbineAnimationsStatic"));
    }
    @Override public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException { preflight(definition, value, null); normal(definition); }
    @Override public void preflightReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        preflight(definition, GregTechMetaProfiles.values(state, ID), meta); normal(definition);
        if (role == GregTechConfiguration.Role.EXISTING_LOAD) throw GregTechSpinmatronFacts.gap("原位配置须保持同MTE并沿正常工具");
    }
    @Override public void verifyReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        preflightReload(definition, state, tile, meta, role);
        if (!GregTechMetaProfiles.values(state, ID).equals(source.configuration(meta))) throw GregTechSpinmatronFacts.gap("新载体配置回证不符");
    }
}
