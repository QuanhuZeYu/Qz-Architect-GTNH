package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.Collections;
import java.util.EnumSet;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechBaseFacingProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;

/** 两型Tooltip的真实普通front合同；固定资格先于Generic方位动作，安装后沿同一合同回证。 */
public final class GregTechBaseFacingBinding implements GregTechMetaBindings.Binding, GregTechMetaBindings.InstalledConfigurationInitializer {
    private static final String ID = GregTechBaseFacingProfile.ID;
    private static final GregTechConfiguration.Declaration CONFIGURATION = new GregTechConfiguration.Declaration(
        Collections.singleton(ID), Collections.singleton("facing"), true,
        EnumSet.of(GregTechConfiguration.Role.RESTORE_PLACEMENT, GregTechConfiguration.Role.RESTORE_FINAL));
    private final Object prototype;
    private final GregTechBaseFacingFacts.SourceFacts source;
    private final GregTechBaseFacingFacts.OperationFacts operations;
    private final Throwable sourceFailure, operationFailure;
    public GregTechBaseFacingBinding() { prototype = null; source = null; operations = null; sourceFailure = operationFailure = null; }
    private GregTechBaseFacingBinding(Object prototype) {
        this.prototype = prototype; GregTechBaseFacingFacts.SourceFacts found = null; Throwable problem = null;
        try { found = new GregTechBaseFacingFacts.SourceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | LinkageError failure) { problem = GregTechAbi.expectedFailure(failure); }
        source = found; sourceFailure = problem; GregTechBaseFacingFacts.OperationFacts normal = null; problem = null;
        if (found != null) try { normal = new GregTechBaseFacingFacts.OperationFacts(found); }
        catch (ReflectiveOperationException | IOException | LinkageError failure) { problem = GregTechAbi.expectedFailure(failure); }
        operations = normal; operationFailure = problem;
    }
    @Override public boolean probe(Object prototype) { return GregTechBaseFacingFacts.descriptor(prototype) != null; }
    @Override public boolean requiredFor(Object prototype) { return probe(prototype); }
    @Override public boolean requiresConfiguration() { return true; }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return probe(prototype) ? new GregTechBaseFacingBinding(prototype) : null; }
    @Override public GregTechMetaBindings.Binding bindRequiredEntry(Object prototype, GregTechMetaBindings.Binding operation) {
        return operation instanceof GregTechBaseFacingBinding && ((GregTechBaseFacingBinding) operation).prototype == prototype ? operation : bindEntry(prototype);
    }
    @Override public GregTechConfiguration.Declaration configurationDeclaration() { return CONFIGURATION; }
    private GregTechBaseFacingFacts.SourceFacts source(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        if (definition == null || definition.prototype() != prototype || definition.profiles.binding(ID) != this && definition.profiles.requiredBinding(ID) != this)
            throw GregTechBaseFacingFacts.gap("固定配置用途变化");
        if (source == null) throw sourceFailure == null ? GregTechBaseFacingFacts.gap("来源尚未绑定") : GregTechAbi.expectedGap("普通front来源不可用", sourceFailure);
        source.require(definition, meta); return source;
    }
    private GregTechBaseFacingFacts.OperationFacts normal(ForgeGregTechMachines.Definition definition) throws IOException {
        source(definition, null);
        if (operations == null) throw operationFailure == null ? GregTechBaseFacingFacts.gap("正常front操作尚未绑定") : GregTechAbi.expectedGap("普通front正常操作不可用", operationFailure);
        return operations;
    }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try {
            source(definition, null); String problem = GregTechBaseFacingProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, ID), state);
            return problem;
        } catch (IOException failure) { return failure.getMessage(); }
    }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try { normal(definition); return requiredStateProblem(definition, state); } catch (IOException failure) { return failure.getMessage(); }
    }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException { source(definition, meta); return -1; }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) throws IOException {
        if (slots != 2) throw GregTechBaseFacingFacts.gap("普通Tooltip库存需要两槽");
        return source(definition, null).source(raw);
    }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue value) throws IOException {
        // 完整capture已先交付forward与原资源；运行/关系缺口只附加诊断，不能重启世界流程。
        source(definition, meta).idle(meta); return source.configuration(meta);
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        source(definition, meta).checked(value); if (meta != null) source.idle(meta);
    }
    @Override public void preflightTarget(ForgeGregTechMachines.Definition definition, SemanticValue state) throws IOException {
        String problem = requiredStateProblem(definition, state); if (!problem.isEmpty()) throw GregTechBaseFacingFacts.gap(problem);
        normal(definition).preflight(definition, null, GregTechMetaProfiles.values(state, ID));
    }
    @Override public void preflightActor(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta, EntityPlayer actor) throws IOException {
        normal(definition).preflight(definition, meta, value);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException { normal(definition).apply(definition, meta, value); }
    @Override public void initializeInstalledConfiguration(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        // 正常成品先取得真实front；同值只回证，不重复Generic已执行的方位动作。
        apply(definition, value, meta);
    }
    @Override public boolean retainsSourceEvidence(String root) { return GregTechBaseFacingProfile.INSTANCE.sourceFields().contains(root); }
    @Override public void preflightCarrierRemoval(ForgeGregTechMachines.Definition definition, TileEntity tile) throws IOException {
        Object meta = GregTechBaseFacingFacts.meta(tile); source(definition, meta).idle(meta);
        if (source.tile(meta) != tile) throw GregTechBaseFacingFacts.gap("生命周期载体与本次MTE双向引用不符");
    }
    @Override public void prepareNewCarrier(ForgeGregTechMachines.Definition definition, TileEntity tile, EntityPlayer actor) throws IOException {
        Object meta = GregTechBaseFacingFacts.meta(tile); source(definition, meta).idle(meta);
        if (source.tile(meta) != tile) throw GregTechBaseFacingFacts.gap("生命周期载体与本次MTE双向引用不符");
    }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {}
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        preflight(definition, value, null); normal(definition);
        // 新载体构造只需有效水平初值；目标front仍沿正常setter，绝不补造extended编码。
        if (!tag.hasKey("mFacing")) tag.setShort("mFacing", (short) 2);
    }
    @Override public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        preflight(definition, value, null); normal(definition);
    }
    @Override public void preflightReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        preflightTarget(definition, state); if (meta != null) source(definition, meta).idle(meta);
        if (role == GregTechConfiguration.Role.EXISTING_LOAD) throw GregTechBaseFacingFacts.gap("普通Tooltip原位配置沿正常front，私有世界流程仅允许fresh载体恢复");
    }
    @Override public void verifyReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        preflightReload(definition, state, tile, meta, role);
        if (!GregTechMetaProfiles.values(state, ID).equals(source.configuration(meta))) throw GregTechBaseFacingFacts.gap("正常front恢复回证不符");
    }
}
