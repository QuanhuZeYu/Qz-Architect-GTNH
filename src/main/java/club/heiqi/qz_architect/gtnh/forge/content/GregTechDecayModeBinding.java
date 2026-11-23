package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.Collections;
import java.util.EnumSet;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDecayModeProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;

/** 工作策略只授予正常模式 setter；余额、模板和 FIFO 沿独立资源 owner。 */
public final class GregTechDecayModeBinding implements GregTechMetaBindings.Binding, GregTechMetaBindings.InstalledConfigurationInitializer {
    private static final String ID = GregTechDecayModeProfile.ID;
    private static final GregTechConfiguration.Declaration CONFIGURATION = new GregTechConfiguration.Declaration(
        Collections.singleton(ID), Collections.emptySet(), true,
        EnumSet.of(GregTechConfiguration.Role.RESTORE_PLACEMENT, GregTechConfiguration.Role.RESTORE_FINAL));
    private final Object prototype;
    private final GregTechDecayModeFacts.SourceFacts source;
    private final GregTechDecayModeFacts.Operations operations;
    private final Throwable sourceFailure, operationFailure;
    public GregTechDecayModeBinding() { prototype = null; source = null; operations = null; sourceFailure = operationFailure = null; }
    private GregTechDecayModeBinding(Object prototype) {
        this.prototype = prototype; GregTechDecayModeFacts.SourceFacts found = null; Throwable failure = null;
        try { found = new GregTechDecayModeFacts.SourceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | LinkageError unavailable) { failure = GregTechAbi.expectedFailure(unavailable); }
        source = found; sourceFailure = failure;
        GregTechDecayModeFacts.Operations normal = null; failure = null;
        if (source != null) try { normal = new GregTechDecayModeFacts.Operations(source); }
        catch (ReflectiveOperationException | IOException | LinkageError unavailable) { failure = GregTechAbi.expectedFailure(unavailable); }
        operations = normal; operationFailure = failure;
    }
    @Override public boolean probe(Object prototype) { return GregTechDecayModeFacts.matches(prototype); }
    @Override public boolean requiredFor(Object prototype) { return probe(prototype); }
    @Override public boolean requiresConfiguration() { return true; }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return probe(prototype) ? new GregTechDecayModeBinding(prototype) : null; }
    @Override public GregTechMetaBindings.Binding bindRequiredEntry(Object prototype, GregTechMetaBindings.Binding operation) {
        return operation instanceof GregTechDecayModeBinding && ((GregTechDecayModeBinding) operation).prototype == prototype ? operation : bindEntry(prototype);
    }
    @Override public GregTechConfiguration.Declaration configurationDeclaration() { return CONFIGURATION; }
    private GregTechDecayModeFacts.SourceFacts source(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        if (definition == null || definition.prototype() != prototype || definition.profiles.binding(ID) != this && definition.profiles.requiredBinding(ID) != this) throw GregTechDecayModeFacts.gap("固定用途来源变化");
        if (source == null) {
            if (sourceFailure == null) throw GregTechDecayModeFacts.gap("来源尚未绑定");
            throw GregTechAbi.expectedGap("衰变仓模式来源不可用", sourceFailure);
        }
        source.require(definition, meta); return source;
    }
    private GregTechDecayModeFacts.Operations normal(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        source(definition, meta);
        if (operations == null) {
            if (operationFailure == null) throw GregTechDecayModeFacts.gap("正常操作尚未绑定");
            throw GregTechAbi.expectedGap("衰变仓正常模式操作不可用", operationFailure);
        }
        return operations;
    }
    @Override public boolean retainsSourceEvidence(String root) { return GregTechDecayModeFacts.ROOT.equals(root); }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) throws IOException {
        if (slots != 2) throw GregTechDecayModeFacts.gap("普通库存不是两槽"); return source(definition, null).capture(raw);
    }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue value) throws IOException { return source(definition, meta).configuration(meta); }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try { source(definition, null); GregTechDecayModeFacts.code(GregTechMetaProfiles.values(state, ID)); return ""; }
        catch (IOException invalid) { return invalid.getMessage(); }
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException { normal(definition, meta).preflight(meta, value); }
    @Override public void preflightActor(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta, EntityPlayer actor) throws IOException { preflight(definition, value, meta); }
    @Override public void initializeInstalledConfiguration(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        preflight(definition, value, meta); normal(definition, meta).apply(meta, value);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException { preflight(definition, value, meta); normal(definition, meta).apply(meta, value); }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta, EntityPlayer actor) throws IOException { apply(definition, value, meta); }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {}
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        preflight(definition, value, null); tag.setInteger(GregTechDecayModeFacts.ROOT, GregTechDecayModeFacts.code(value));
    }
    @Override public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException { preflight(definition, value, null); }
    @Override public void preflightReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        if (role == GregTechConfiguration.Role.EXISTING_LOAD) throw GregTechDecayModeFacts.gap("原位修改必须保持同 MTE 并沿正常模式 setter");
        preflight(definition, GregTechMetaProfiles.values(state, ID), meta);
    }
    @Override public void verifyReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        SemanticValue value = GregTechMetaProfiles.values(state, ID); preflightReload(definition, state, tile, meta, role);
        if (!value.equals(source.configuration(meta))) throw new IOException("衰变仓工作策略重载回证不符");
    }
}
