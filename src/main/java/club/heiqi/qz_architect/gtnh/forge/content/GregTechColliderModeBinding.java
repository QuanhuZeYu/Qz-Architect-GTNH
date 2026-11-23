package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.Collections;
import java.util.EnumSet;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechColliderModeProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;

/** 工作策略只授予正常模式 setter；在途粒子和缓冲沿独立 Beam 资源 owner。 */
public final class GregTechColliderModeBinding implements GregTechMetaBindings.Binding, GregTechMetaBindings.InstalledConfigurationInitializer {
    private static final String ID = GregTechColliderModeProfile.ID;
    private static final GregTechConfiguration.Declaration CONFIGURATION = new GregTechConfiguration.Declaration(
        Collections.singleton(ID), Collections.emptySet(), true,
        EnumSet.of(GregTechConfiguration.Role.RESTORE_PLACEMENT, GregTechConfiguration.Role.RESTORE_FINAL));
    private final Object prototype;
    private final GregTechColliderModeFacts.SourceFacts source;
    private final GregTechColliderModeFacts.Operations operations;
    private final Throwable sourceFailure, operationFailure;
    public GregTechColliderModeBinding() { prototype = null; source = null; operations = null; sourceFailure = operationFailure = null; }
    private GregTechColliderModeBinding(Object prototype) {
        this.prototype = prototype; GregTechColliderModeFacts.SourceFacts found = null; Throwable failure = null;
        try { found = new GregTechColliderModeFacts.SourceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | LinkageError unavailable) { failure = GregTechAbi.expectedFailure(unavailable); }
        source = found; sourceFailure = failure;
        GregTechColliderModeFacts.Operations normal = null; failure = null;
        if (source != null) try { normal = new GregTechColliderModeFacts.Operations(source); }
        catch (ReflectiveOperationException | IOException | LinkageError unavailable) { failure = GregTechAbi.expectedFailure(unavailable); }
        operations = normal; operationFailure = failure;
    }
    @Override public boolean probe(Object prototype) { return GregTechColliderModeFacts.matches(prototype); }
    @Override public boolean requiredFor(Object prototype) { return probe(prototype); }
    @Override public boolean requiresConfiguration() { return true; }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return probe(prototype) ? new GregTechColliderModeBinding(prototype) : null; }
    @Override public GregTechMetaBindings.Binding bindRequiredEntry(Object prototype, GregTechMetaBindings.Binding operation) {
        return operation instanceof GregTechColliderModeBinding && ((GregTechColliderModeBinding) operation).prototype == prototype ? operation : bindEntry(prototype);
    }
    @Override public GregTechConfiguration.Declaration configurationDeclaration() { return CONFIGURATION; }
    private GregTechColliderModeFacts.SourceFacts source(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        if (definition == null || definition.prototype() != prototype || definition.profiles.binding(ID) != this && definition.profiles.requiredBinding(ID) != this) throw GregTechColliderModeFacts.gap("固定用途来源变化");
        if (source == null) {
            if (sourceFailure == null) throw GregTechColliderModeFacts.gap("来源尚未绑定");
            throw GregTechAbi.expectedGap("大型强子对撞机模式来源不可用", sourceFailure);
        }
        source.require(definition, meta); return source;
    }
    private GregTechColliderModeFacts.Operations normal(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        source(definition, meta);
        if (operations == null) {
            if (operationFailure == null) throw GregTechColliderModeFacts.gap("正常操作尚未绑定");
            throw GregTechAbi.expectedGap("大型强子对撞机正常模式操作不可用", operationFailure);
        }
        return operations;
    }
    @Override public boolean retainsSourceEvidence(String root) { return GregTechColliderModeFacts.ROOT.equals(root); }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) throws IOException {
        if (slots != 2) throw GregTechColliderModeFacts.gap("普通库存不是两槽"); return source(definition, null).capture(raw);
    }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue value) throws IOException { return source(definition, meta).configuration(meta); }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try { source(definition, null); GregTechColliderModeFacts.code(GregTechMetaProfiles.values(state, ID)); return ""; }
        catch (IOException invalid) { return invalid.getMessage(); }
    }
    // 创造直配只由 Multiblock 唯一入口裁决；本独立维度不再授予 direct 能力，权限沿共同 Forge 门禁。
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException { normal(definition, meta).preflight(meta, value); }
    @Override public void preflightActor(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta, EntityPlayer actor) throws IOException { preflight(definition, value, meta); }
    @Override public void initializeInstalledConfiguration(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        preflight(definition, value, meta); normal(definition, meta).apply(meta, value);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException { preflight(definition, value, meta); normal(definition, meta).apply(meta, value); }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta, EntityPlayer actor) throws IOException { apply(definition, value, meta); }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {}
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        preflight(definition, value, null); tag.setInteger(GregTechColliderModeFacts.ROOT, GregTechColliderModeFacts.code(value));
    }
    @Override public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException { preflight(definition, value, null); }
    @Override public void preflightReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        if (role == GregTechConfiguration.Role.EXISTING_LOAD) throw GregTechColliderModeFacts.gap("原位修改必须保持同 MTE 并沿正常模式 setter");
        preflight(definition, GregTechMetaProfiles.values(state, ID), meta);
    }
    @Override public void verifyReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        SemanticValue value = GregTechMetaProfiles.values(state, ID); preflightReload(definition, state, tile, meta, role);
        if (!value.equals(source.configuration(meta))) throw new IOException("大型强子对撞机工作策略重载回证不符");
    }
}
