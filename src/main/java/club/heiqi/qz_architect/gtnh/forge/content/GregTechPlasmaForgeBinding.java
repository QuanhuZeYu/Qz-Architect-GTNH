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
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechPlasmaForgeProfile;

/** 1004配置的固定用途绑定；同机与新装初始化均沿正常public setter。 */
final class GregTechPlasmaForgeBinding implements GregTechMetaBindings.Binding, GregTechMetaBindings.InstalledConfigurationInitializer {
    private static final String ID = GregTechPlasmaForgeProfile.ID;
    private static final GregTechConfiguration.Declaration CONFIGURATION = new GregTechConfiguration.Declaration(
        Collections.singleton(ID), Collections.emptySet(), true,
        EnumSet.of(GregTechConfiguration.Role.RESTORE_PLACEMENT, GregTechConfiguration.Role.RESTORE_FINAL));
    private final Object prototype;
    private final GregTechPlasmaForgeFacts.Source source;
    private final GregTechPlasmaForgeFacts.Operations operations;
    private final Throwable sourceFailure, operationFailure;
    GregTechPlasmaForgeBinding() { prototype = null; source = null; operations = null; sourceFailure = operationFailure = null; }
    private GregTechPlasmaForgeBinding(Object prototype) {
        this.prototype = prototype;
        GregTechPlasmaForgeFacts.Source found = null; Throwable problem = null;
        try { found = new GregTechPlasmaForgeFacts.Source(prototype); }
        catch (ReflectiveOperationException | IOException | LinkageError failure) { problem = expectedFailure(failure); }
        source = found; sourceFailure = problem;
        GregTechPlasmaForgeFacts.Operations normal = null; problem = null;
        if (found != null) try { normal = new GregTechPlasmaForgeFacts.Operations(found); }
        catch (ReflectiveOperationException | IOException | LinkageError failure) { problem = expectedFailure(failure); }
        operations = normal; operationFailure = problem;
    }
    @Override public boolean probe(Object prototype) { return GregTechPlasmaForgeFacts.matches(prototype); }
    @Override public boolean requiredFor(Object prototype) { return probe(prototype); }
    @Override public boolean requiresConfiguration() { return true; }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return probe(prototype) ? new GregTechPlasmaForgeBinding(prototype) : null; }
    @Override public GregTechMetaBindings.Binding bindRequiredEntry(Object prototype, GregTechMetaBindings.Binding operation) {
        return operation instanceof GregTechPlasmaForgeBinding && ((GregTechPlasmaForgeBinding) operation).prototype == prototype ? operation : bindEntry(prototype);
    }
    @Override public GregTechConfiguration.Declaration configurationDeclaration() { return CONFIGURATION; }
    private GregTechPlasmaForgeFacts.Source source(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        if (definition == null || definition.prototype() != prototype
            || definition.profiles.binding(ID) != this && definition.profiles.requiredBinding(ID) != this) throw GregTechPlasmaForgeFacts.gap("固定用途身份变化");
        if (source == null) throw expectedGap("GT等离子锻炉来源不可用", sourceFailure);
        source.require(definition, meta); return source;
    }
    private GregTechPlasmaForgeFacts.Operations normal(ForgeGregTechMachines.Definition definition) throws IOException {
        source(definition, null);
        if (operations == null) throw expectedGap("GT等离子锻炉正常操作不可用", operationFailure);
        return operations;
    }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try {
            source(definition, null); GregTechPlasmaForgeFacts.checked(GregTechMetaProfiles.values(state, ID));
            return "";
        } catch (IOException failure) { return failure.getMessage(); }
    }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try { normal(definition); return requiredStateProblem(definition, state); }
        catch (IOException failure) { return failure.getMessage(); }
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) throws IOException {
        source(definition, null);
        if (slots != 2) throw GregTechPlasmaForgeFacts.gap("来源需要两槽布局");
        return GregTechPlasmaForgeFacts.decode(raw);
    }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue value) throws IOException {
        return source(definition, meta).configuration(meta);
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        source(definition, meta); GregTechPlasmaForgeFacts.checked(value);
        if (meta != null) source.configuration(meta);
    }
    @Override public void preflightActor(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta, EntityPlayer actor) throws IOException {
        preflight(definition, value, meta); normal(definition).preflight(definition, meta, value);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        preflight(definition, value, meta); normal(definition).apply(definition, meta, value);
    }
    @Override public void initializeInstalledConfiguration(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        // 普通成品放置后的初值先沿同一个public setter确认，不继承旧机连续运行优惠与bridge租约。
        apply(definition, value, meta);
    }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {}
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        preflight(definition, value, null); normal(definition);
        tag.setBoolean("convergence", GregTechPlasmaForgeProfile.convergence(value));
        tag.setInteger("catalystType", GregTechPlasmaForgeProfile.catalyst(value));
    }
    @Override public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        preflight(definition, value, null); throw GregTechPlasmaForgeFacts.gap("原位锻炉配置须保持同MTE并沿正常setter，拒绝整NBT重载");
    }
    @Override public void preflightReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        if (!CONFIGURATION.reloadRoles.contains(role)) throw GregTechPlasmaForgeFacts.gap("配置恢复角色不符");
        preflight(definition, GregTechMetaProfiles.values(state, ID), meta); normal(definition);
    }
    @Override public void verifyReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        preflightReload(definition, state, tile, meta, role);
        if (!GregTechMetaProfiles.values(state, ID).equals(source.configuration(meta))) throw GregTechPlasmaForgeFacts.gap("新载体配置回证不符");
    }
}
