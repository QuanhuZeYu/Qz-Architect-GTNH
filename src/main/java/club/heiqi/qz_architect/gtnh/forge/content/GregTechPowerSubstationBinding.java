package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.util.Collections;
import java.util.EnumSet;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechPowerSubstationProfile;

/** 812输出配置的固定用途绑定；同机与普通成品沿正常public模式钩子。 */
final class GregTechPowerSubstationBinding implements GregTechMetaBindings.Binding {
    private static final String ID = GregTechPowerSubstationProfile.ID;
    private static final GregTechConfiguration.Declaration CONFIGURATION = new GregTechConfiguration.Declaration(
        Collections.singleton(ID), Collections.emptySet(), true,
        EnumSet.of(GregTechConfiguration.Role.RESTORE_PLACEMENT, GregTechConfiguration.Role.RESTORE_FINAL));
    private final Object prototype;
    private final GregTechPowerSubstationFacts.Source source;
    private final GregTechPowerSubstationFacts.Operations operations;
    private final Throwable sourceFailure, operationFailure;
    GregTechPowerSubstationBinding() { prototype = null; source = null; operations = null; sourceFailure = operationFailure = null; }
    private GregTechPowerSubstationBinding(Object prototype) {
        this.prototype = prototype;
        GregTechPowerSubstationFacts.Source found = null; Throwable problem = null;
        try { found = new GregTechPowerSubstationFacts.Source(prototype); }
        catch (ReflectiveOperationException | IOException | LinkageError failure) { problem = expectedFailure(failure); }
        source = found; sourceFailure = problem;
        GregTechPowerSubstationFacts.Operations normal = null; problem = null;
        if (found != null) try { normal = new GregTechPowerSubstationFacts.Operations(found); }
        catch (ReflectiveOperationException | IOException | LinkageError failure) { problem = expectedFailure(failure); }
        operations = normal; operationFailure = problem;
    }
    @Override public boolean probe(Object prototype) { return GregTechPowerSubstationFacts.matches(prototype); }
    @Override public boolean requiredFor(Object prototype) { return probe(prototype); }
    @Override public boolean requiresConfiguration() { return true; }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return probe(prototype) ? new GregTechPowerSubstationBinding(prototype) : null; }
    @Override public GregTechMetaBindings.Binding bindRequiredEntry(Object prototype, GregTechMetaBindings.Binding operation) {
        return operation instanceof GregTechPowerSubstationBinding && ((GregTechPowerSubstationBinding) operation).prototype == prototype ? operation : bindEntry(prototype);
    }
    @Override public GregTechConfiguration.Declaration configurationDeclaration() { return CONFIGURATION; }
    private GregTechPowerSubstationFacts.Source source(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        if (definition == null || definition.prototype() != prototype
            || definition.profiles.binding(ID) != this && definition.profiles.requiredBinding(ID) != this) throw GregTechPowerSubstationFacts.gap("固定用途身份变化");
        if (source == null) throw preparationGap("GT储能站来源不可用", sourceFailure);
        source.require(definition, meta); return source;
    }
    private GregTechPowerSubstationFacts.Operations normal(ForgeGregTechMachines.Definition definition) throws IOException {
        source(definition, null);
        if (operations == null) throw preparationGap("GT储能站正常操作不可用", operationFailure);
        return operations;
    }
    private static club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap preparationGap(String context, Throwable failure) {
        // 能力诊断面只消费message；固定准备失败的cause须在此显露，仍保留原cause链。
        StringBuilder detail = new StringBuilder(context);
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            detail.append(" <- ").append(cause.getClass().getSimpleName());
            if (cause.getMessage() != null) detail.append(": ").append(cause.getMessage());
        }
        return expectedGap(detail.toString(), failure);
    }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try {
            source(definition, null); GregTechPowerSubstationFacts.checked(GregTechMetaProfiles.values(state, ID));
            GregTechPowerSubstationFacts.requireTargetBalance(state);
            return "";
        } catch (IOException failure) { return failure.getMessage(); }
    }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try { normal(definition); return requiredStateProblem(definition, state); }
        catch (IOException failure) { return failure.getMessage(); }
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) throws IOException {
        source(definition, null);
        if (slots != 2) throw GregTechPowerSubstationFacts.gap("来源需要两槽布局");
        return GregTechPowerSubstationFacts.decode(raw);
    }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue value) throws IOException {
        return source(definition, meta).configuration(meta);
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        source(definition, meta); GregTechPowerSubstationFacts.checked(value);
        if (meta != null) source.configuration(meta);
    }
    @Override public void preflightActor(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta, EntityPlayer actor) throws IOException {
        preflight(definition, value, meta); normal(definition).preflight(definition, meta, value, actor);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        preflight(definition, value, meta);
        if (meta == null || !value.equals(source.configuration(meta))) throw GregTechPowerSubstationFacts.gap("输出差异必须由真实玩家沿正常公开模式钩子执行");
        source.requireEmptyLive(meta);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta, EntityPlayer actor) throws IOException {
        preflight(definition, value, meta); normal(definition).apply(definition, meta, value, actor);
    }
    @Override public void preflightTarget(ForgeGregTechMachines.Definition definition, SemanticValue state) throws IOException {
        source(definition, null); GregTechPowerSubstationFacts.requireTargetBalance(state);
    }
    @Override public void writeTarget(ForgeGregTechMachines.Definition definition, SemanticValue state, NBTTagCompound tag) throws IOException {
        source(definition, null); GregTechPowerSubstationFacts.requireTargetBalance(state);
        // 来源属性可保留扫描缓存作证据；新载体不回放它，实际电池结构由正常checkMachine再生容量。
        tag.removeTag("mBatteryCapacity");
    }
    /** 供固定Definition实际移除/角色边界接入的固有余额事实，不声明第二份资源owner。 */
    static void requireCarrierBalance(ForgeGregTechMachines.Definition definition, TileEntity tile) throws IOException {
        if (definition == null || tile == null) throw GregTechPowerSubstationFacts.gap("固有余额guard缺载体或Definition");
        GregTechMetaBindings.Binding declaration = definition.profiles.requiredBinding(ID);
        if (!(declaration instanceof GregTechPowerSubstationBinding)) throw GregTechPowerSubstationFacts.gap("固有余额guard缺固定声明");
        GregTechPowerSubstationBinding binding = (GregTechPowerSubstationBinding) declaration;
        Object meta = call(binding.source(definition, null).carrier.meta, tile);
        GregTechPowerSubstationFacts.Source facts = binding.source(definition, meta);
        if (facts.carrier.live(meta, 812, definition.baseType, true, "储能站固有余额保护") != tile) throw GregTechPowerSubstationFacts.gap("余额guard载体引用不一致");
        facts.requireEmptyLive(meta);
    }
    @Override public void preflightCarrierRemoval(ForgeGregTechMachines.Definition definition, TileEntity tile) throws IOException { requireCarrierBalance(definition, tile); }
    @Override public void prepareNewCarrier(ForgeGregTechMachines.Definition definition, TileEntity tile, EntityPlayer actor) throws IOException { requireCarrierBalance(definition, tile); }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {}
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        preflight(definition, value, null); normal(definition);
        tag.setBoolean("mIsOutputtingPower", GregTechPowerSubstationProfile.outputting(value));
    }
    @Override public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        // 同机预编码保留旧开关；随后apply由真实玩家消费差异并调用正常公开模式钩子。
        preflight(definition, value, null); normal(definition);
    }
    @Override public void preflightReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        if (!CONFIGURATION.reloadRoles.contains(role)) throw GregTechPowerSubstationFacts.gap("配置恢复角色不符");
        preflight(definition, GregTechMetaProfiles.values(state, ID), meta); normal(definition);
        GregTechPowerSubstationFacts.requireTargetBalance(state);
        requireCarrierBalance(definition, tile);
    }
    @Override public void verifyReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        preflightReload(definition, state, tile, meta, role);
        if (!GregTechMetaProfiles.values(state, ID).equals(source.configuration(meta))) throw GregTechPowerSubstationFacts.gap("新载体配置回证不符");
    }
}
