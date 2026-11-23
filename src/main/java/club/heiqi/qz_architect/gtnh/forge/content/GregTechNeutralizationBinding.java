package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.Collections;
import java.util.EnumSet;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechNeutralizationProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;

/** 中和引擎真实流量配置；原生公开setter与安装初始化共用固定事实。 */
public final class GregTechNeutralizationBinding implements GregTechMetaBindings.Binding, GregTechMetaBindings.InstalledConfigurationInitializer {
    private static final String ID = GregTechNeutralizationProfile.ID;
    private static final GregTechConfiguration.Declaration CONFIGURATION = new GregTechConfiguration.Declaration(
        Collections.singleton(ID), Collections.emptySet(), true,
        EnumSet.of(GregTechConfiguration.Role.RESTORE_PLACEMENT, GregTechConfiguration.Role.RESTORE_FINAL));
    private final Object prototype;
    private final GregTechNeutralizationFacts.SourceFacts source;
    private final GregTechNeutralizationFacts.OperationFacts operations;
    private final Throwable sourceFailure, operationFailure;
    public GregTechNeutralizationBinding() { prototype = null; source = null; operations = null; sourceFailure = operationFailure = null; }
    private GregTechNeutralizationBinding(Object prototype) {
        this.prototype = prototype; GregTechNeutralizationFacts.SourceFacts found = null; Throwable problem = null;
        try { found = new GregTechNeutralizationFacts.SourceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | LinkageError failure) { problem = GregTechAbi.expectedFailure(failure); }
        source = found; sourceFailure = problem; GregTechNeutralizationFacts.OperationFacts normal = null; problem = null;
        if (found != null) try { normal = new GregTechNeutralizationFacts.OperationFacts(found); }
        catch (ReflectiveOperationException | IOException | LinkageError failure) { problem = GregTechAbi.expectedFailure(failure); }
        operations = normal; operationFailure = problem;
    }
    @Override public boolean probe(Object prototype) { return GregTechNeutralizationFacts.supported(prototype); }
    @Override public boolean requiredFor(Object prototype) { return probe(prototype); }
    @Override public boolean requiresConfiguration() { return true; }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return probe(prototype) ? new GregTechNeutralizationBinding(prototype) : null; }
    @Override public GregTechMetaBindings.Binding bindRequiredEntry(Object prototype, GregTechMetaBindings.Binding operation) {
        return operation instanceof GregTechNeutralizationBinding && ((GregTechNeutralizationBinding) operation).prototype == prototype ? operation : bindEntry(prototype);
    }
    @Override public GregTechConfiguration.Declaration configurationDeclaration() { return CONFIGURATION; }
    private GregTechNeutralizationFacts.SourceFacts source(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        if (definition == null || definition.prototype() != prototype || definition.profiles.binding(ID) != this && definition.profiles.requiredBinding(ID) != this)
            throw GregTechNeutralizationFacts.gap("固定配置用途变化");
        if (source == null) throw sourceFailure == null ? GregTechNeutralizationFacts.gap("来源尚未绑定") : GregTechAbi.expectedGap("中和配置来源不可用", sourceFailure);
        source.require(definition, meta); return source;
    }
    private GregTechNeutralizationFacts.OperationFacts normal(ForgeGregTechMachines.Definition definition) throws IOException {
        source(definition, null);
        if (operations == null) throw operationFailure == null ? GregTechNeutralizationFacts.gap("正常流量上限操作尚未绑定") : GregTechAbi.expectedGap("中和配置正常操作不可用", operationFailure);
        return operations;
    }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try {
            source(definition, null); String problem = GregTechNeutralizationProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, ID));
            return problem;
        } catch (IOException failure) { return failure.getMessage(); }
    }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try { normal(definition); return requiredStateProblem(definition, state); } catch (IOException failure) { return failure.getMessage(); }
    }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException { source(definition, meta); return -1; }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) throws IOException {
        if (slots != 2) throw GregTechNeutralizationFacts.gap("中和引擎库存需要两槽");
        return source(definition, null).source(raw);
    }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue value) throws IOException {
        // 完整capture已先交付配置与typed权益；现场周期缺口只附加诊断。
        source(definition, meta).idle(meta); return source.configuration(meta);
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        source(definition, meta).checked(value); if (meta != null) source.idle(meta);
    }
    @Override public void preflightTarget(ForgeGregTechMachines.Definition definition, SemanticValue state) throws IOException {
        String problem = requiredStateProblem(definition, state); if (!problem.isEmpty()) throw GregTechNeutralizationFacts.gap(problem);
        normal(definition).preflight(definition, null, GregTechMetaProfiles.values(state, ID));
    }
    @Override public void preflightActor(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta, EntityPlayer actor) throws IOException {
        normal(definition).preflight(definition, meta, value);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException { normal(definition).apply(definition, meta, value); }
    @Override public void initializeInstalledConfiguration(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        // 正常安装后沿公开setter应用目标；相同值不写。
        apply(definition, value, meta);
    }
    @Override public boolean retainsSourceEvidence(String root) { return GregTechNeutralizationProfile.INSTANCE.sourceFields().contains(root); }
    @Override public void preflightCarrierRemoval(ForgeGregTechMachines.Definition definition, TileEntity tile) throws IOException {
        Object meta = GregTechNeutralizationFacts.meta(tile); source(definition, meta).idle(meta);
        if (GregTechAbi.call(source.carrier.base, meta) != tile) throw GregTechNeutralizationFacts.gap("生命周期载体与本次MTE双向引用不符");
    }
    @Override public void prepareNewCarrier(ForgeGregTechMachines.Definition definition, TileEntity tile, EntityPlayer actor) throws IOException {
        Object meta = GregTechNeutralizationFacts.meta(tile); source(definition, meta).idle(meta);
        if (GregTechAbi.call(source.carrier.base, meta) != tile) throw GregTechNeutralizationFacts.gap("生命周期载体与本次MTE双向引用不符");
    }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {}
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        preflight(definition, value, null); normal(definition);
        // 新载体只补构造默认200；实际来源缺根按loader的0捕获，目标仍沿正常setter。
        if (!tag.hasKey("maxFluidUse")) tag.setInteger("maxFluidUse", 200);
    }
    @Override public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        preflight(definition, value, null); normal(definition);
    }
    @Override public void preflightReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        preflightTarget(definition, state); if (meta != null) source(definition, meta).idle(meta);
        if (role == GregTechConfiguration.Role.EXISTING_LOAD) throw GregTechNeutralizationFacts.gap("中和引擎原位配置沿正常流量上限，私有世界流程仅允许fresh载体恢复");
    }
    @Override public void verifyReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        preflightReload(definition, state, tile, meta, role);
        if (!GregTechMetaProfiles.values(state, ID).equals(source.configuration(meta))) throw GregTechNeutralizationFacts.gap("正常流量上限恢复回证不符");
    }
}
