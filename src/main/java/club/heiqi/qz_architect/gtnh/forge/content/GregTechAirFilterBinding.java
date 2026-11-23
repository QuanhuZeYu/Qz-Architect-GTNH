package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.Collections;
import java.util.EnumSet;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAirFilterProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;

/** 仅持有mode/size玩家配置；滤芯余量由独立资源Binding保护。 */
public final class GregTechAirFilterBinding implements GregTechMetaBindings.Binding, GregTechMetaBindings.InstalledConfigurationInitializer {
    private static final String ID = GregTechAirFilterProfile.ID;
    private static final GregTechConfiguration.Declaration CONFIGURATION = new GregTechConfiguration.Declaration(
        Collections.singleton(ID), Collections.emptySet(), true,
        EnumSet.of(GregTechConfiguration.Role.RESTORE_PLACEMENT, GregTechConfiguration.Role.RESTORE_FINAL));
    private final Object prototype;
    private final GregTechAirFilterFacts.SourceFacts source;
    private final GregTechAirFilterFacts.OperationFacts operations;
    private final Throwable sourceFailure, operationFailure;
    public GregTechAirFilterBinding() { prototype = null; source = null; operations = null; sourceFailure = operationFailure = null; }
    private GregTechAirFilterBinding(Object prototype) {
        this.prototype = prototype; GregTechAirFilterFacts.SourceFacts found = null; Throwable problem = null;
        try { found = new GregTechAirFilterFacts.SourceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | LinkageError failure) { problem = GregTechAbi.expectedFailure(failure); }
        source = found; sourceFailure = problem; GregTechAirFilterFacts.OperationFacts normal = null; problem = null;
        if (found != null) try { normal = new GregTechAirFilterFacts.OperationFacts(found); }
        catch (ReflectiveOperationException | IOException | LinkageError failure) { problem = GregTechAbi.expectedFailure(failure); }
        operations = normal; operationFailure = problem;
    }
    @Override public boolean probe(Object prototype) { return GregTechAirFilterFacts.tier(prototype) != 0; }
    @Override public boolean requiredFor(Object prototype) { return probe(prototype); }
    @Override public boolean requiresConfiguration() { return true; }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return probe(prototype) ? new GregTechAirFilterBinding(prototype) : null; }
    @Override public GregTechMetaBindings.Binding bindRequiredEntry(Object prototype, GregTechMetaBindings.Binding operation) {
        return operation instanceof GregTechAirFilterBinding && ((GregTechAirFilterBinding) operation).prototype == prototype ? operation : bindEntry(prototype);
    }
    @Override public GregTechConfiguration.Declaration configurationDeclaration() { return CONFIGURATION; }
    private GregTechAirFilterFacts.SourceFacts source(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        if (definition == null || definition.prototype() != prototype || definition.profiles.binding(ID) != this && definition.profiles.requiredBinding(ID) != this) throw GregTechAirFilterFacts.gap("配置固定用途变化");
        if (source == null) throw sourceFailure == null ? GregTechAirFilterFacts.gap("来源尚未绑定") : GregTechAbi.expectedGap("空气过滤来源不可用", sourceFailure);
        source.require(definition, meta); return source;
    }
    private GregTechAirFilterFacts.OperationFacts normal(ForgeGregTechMachines.Definition definition) throws IOException {
        source(definition, null);
        if (operations == null) throw operationFailure == null ? GregTechAirFilterFacts.gap("正常工具尚未绑定") : GregTechAbi.expectedGap("空气过滤正常工具不可用", operationFailure);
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
        if (slots != 2) throw GregTechAirFilterFacts.gap("普通库存需要两槽"); return source(definition, null).source(raw);
    }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue value) throws IOException { return source(definition, meta).configuration(meta); }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        source(definition, meta).checked(value); if (meta != null) source.configuration(meta);
    }
    @Override public void preflightActor(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta, EntityPlayer actor) throws IOException {
        preflight(definition, value, meta); normal(definition).preflight(definition, meta, value, actor);
    }
    @Override public void initializeInstalledConfiguration(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        source(definition, meta).checked(value); normal(definition).initialize(definition, meta);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException { apply(definition, value, meta, null); }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta, EntityPlayer actor) throws IOException {
        preflight(definition, value, meta); normal(definition).apply(definition, meta, value, actor);
    }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {}
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        preflight(definition, value, null); normal(definition);
        // 完整新载体由正常load读取目标配置；不迁移来源遍历游标。
        tag.setInteger("mode", GregTechAirFilterFacts.number(value, "mode")); tag.setInteger("size", GregTechAirFilterFacts.number(value, "size")); tag.setInteger("chunkIndex", 0);
    }
    @Override public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException { preflight(definition, value, null); normal(definition); }
    @Override public void preflightReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        preflight(definition, GregTechMetaProfiles.values(state, ID), meta); normal(definition);
        if (role == GregTechConfiguration.Role.EXISTING_LOAD) throw GregTechAirFilterFacts.gap("原位配置须保持同MTE并沿正常工具");
    }
    @Override public void verifyReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        preflightReload(definition, state, tile, meta, role);
        if (!GregTechMetaProfiles.values(state, ID).equals(source.configuration(meta))) throw GregTechAirFilterFacts.gap("新载体配置回证不符");
    }
}
