package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.util.Collections;
import java.util.EnumSet;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechPCBConfigurationProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;

/** PCB配置只走正常粗糙度setter；升级关系保意图并拒绝未支持的链接恢复。 */
public final class GregTechPCBConfigurationBinding implements GregTechMetaBindings.Binding, GregTechMetaBindings.InstalledConfigurationInitializer {
    private static final String ID = GregTechPCBConfigurationProfile.ID;
    private static final GregTechConfiguration.Declaration CONFIGURATION = new GregTechConfiguration.Declaration(
        Collections.singleton(ID), Collections.emptySet(), true,
        EnumSet.of(GregTechConfiguration.Role.RESTORE_PLACEMENT, GregTechConfiguration.Role.RESTORE_FINAL));
    private final Object prototype;
    private final GregTechPCBConfigurationFacts.Source source;
    private final GregTechPCBConfigurationFacts.Operations operations;
    private final Throwable sourceFailure, operationFailure;
    public GregTechPCBConfigurationBinding() { prototype = null; source = null; operations = null; sourceFailure = operationFailure = null; }
    private GregTechPCBConfigurationBinding(Object prototype) {
        this.prototype = prototype;
        GregTechPCBConfigurationFacts.Source found = null; Throwable problem = null;
        try { found = new GregTechPCBConfigurationFacts.Source(prototype); }
        catch (ReflectiveOperationException | IOException | LinkageError failure) { problem = expectedFailure(failure); }
        source = found; sourceFailure = problem;
        GregTechPCBConfigurationFacts.Operations normal = null; problem = null;
        if (found != null) try { normal = new GregTechPCBConfigurationFacts.Operations(found); }
        catch (ReflectiveOperationException | IOException | LinkageError failure) { problem = expectedFailure(failure); }
        operations = normal; operationFailure = problem;
    }
    @Override public boolean probe(Object prototype) { return GregTechPCBConfigurationFacts.index(prototype) >= 0; }
    @Override public boolean requiresConfiguration() { return true; }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return probe(prototype) ? new GregTechPCBConfigurationBinding(prototype) : null; }
    @Override public GregTechMetaBindings.Binding bindRequiredEntry(Object prototype, GregTechMetaBindings.Binding operation) {
        return operation instanceof GregTechPCBConfigurationBinding && ((GregTechPCBConfigurationBinding) operation).prototype == prototype
            ? operation : bindEntry(prototype);
    }
    @Override public GregTechConfiguration.Declaration configurationDeclaration() { return CONFIGURATION; }
    private GregTechPCBConfigurationFacts.Source source(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        if (definition == null || definition.prototype() != prototype
            || definition.profiles.binding(ID) != this && definition.profiles.requiredBinding(ID) != this) throw GregTechPCBConfigurationFacts.gap("固定用途身份变化");
        if (source == null) throw expectedGap("PCB配置来源不可用", sourceFailure);
        source.require(definition, meta); return source;
    }
    private GregTechPCBConfigurationFacts.Operations normal(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        source(definition, meta);
        if (operations == null) throw expectedGap("PCB配置正常操作不可用", operationFailure);
        return operations;
    }
    @Override public boolean retainsSourceEvidence(String root) { return GregTechPCBConfigurationProfile.INSTANCE.sourceFields().contains(root); }
    // 非空来源正常保留完整Profile；正式definition.requireComplete由原声明返回恢复缺口。
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try { source(definition, null).requireTarget(state); return ""; }
        catch (IOException failure) { return failure.getMessage(); }
    }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try { normal(definition, null); return requiredStateProblem(definition, state); }
        catch (IOException failure) { return failure.getMessage(); }
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) throws IOException {
        source(definition, null);
        return source.capture(raw);
    }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue value) throws IOException {
        return source(definition, meta).live(meta);
    }
    @Override public void preflightTarget(ForgeGregTechMachines.Definition definition, SemanticValue state) throws IOException {
        source(definition, null).requireTarget(state);
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        source(definition, meta).requireValue(value);
        if (meta != null) source.requireUnlinkedLive(meta);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        // setter只改变目标raw合法映射的粗糙度；所有链接和Compat都须先确认未绑定。
        preflight(definition, value, meta); normal(definition, meta).apply(meta, value);
    }
    @Override public void initializeInstalledConfiguration(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException { apply(definition, value, meta); }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {}
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        preflight(definition, value, null); normal(definition, null);
        // 仅新载体的正常load片段写粗糙度；不复制旧链接，不调用整机load。
        NBTTagCompound encoded = GregTechPCBConfigurationFacts.intent(value);
        NBTTagCompound fragment = GregTechPCBConfigurationFacts.intent(source.capture(tag));
        if (source.index == 0) fragment.setTag(GregTechPCBConfigurationProfile.ROUGHNESS, encoded.getTag(GregTechPCBConfigurationProfile.ROUGHNESS).copy());
        GregTechPCBConfigurationFacts.requireUnlinked(fragment, source.index == 0);
        if (source.index == 0) tag.setTag(GregTechPCBConfigurationProfile.ROUGHNESS, encoded.getTag(GregTechPCBConfigurationProfile.ROUGHNESS).copy());
    }
    @Override public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        throw GregTechPCBConfigurationFacts.gap("同机PCB配置沿正常setter，禁止整NBT重载");
    }
    @Override public void preflightReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        if (!CONFIGURATION.reloadRoles.contains(role)) throw GregTechPCBConfigurationFacts.gap("PCB配置恢复角色不符");
        preflightTarget(definition, state); normal(definition, meta); source.requireUnlinkedLive(meta);
    }
    @Override public void verifyReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        preflightReload(definition, state, tile, meta, role);
        if (source.index == 0) {
            SemanticValue wanted = club.heiqi.qz_architect.core.content.SemanticFields.get(
                club.heiqi.qz_architect.core.content.SemanticFields.get(GregTechMetaProfiles.values(state, ID), "intent"), GregTechPCBConfigurationProfile.ROUGHNESS);
            SemanticValue actual = club.heiqi.qz_architect.core.content.SemanticFields.get(
                club.heiqi.qz_architect.core.content.SemanticFields.get(source.live(meta), "intent"), GregTechPCBConfigurationProfile.ROUGHNESS);
            if (!wanted.equals(actual)) throw GregTechPCBConfigurationFacts.gap("新载体恢复后粗糙度原位与目标不符");
        }
    }
    // 标准现场的链接是玩家意图，拆机前实时重核；绑定对象的解绑回调仍由原生生命周期负责。
    @Override public void preflightCarrierRemoval(ForgeGregTechMachines.Definition definition, TileEntity tile) throws IOException {
        Object meta = meta(tile); GregTechPCBConfigurationFacts.Operations fixed = normal(definition, meta);
        source.requireUnlinkedLive(meta);
        fixed.owners.preflightRemoval(tile, meta, definition.id, definition.baseType);
    }
    @Override public void prepareNewCarrier(ForgeGregTechMachines.Definition definition, TileEntity tile, EntityPlayer actor) throws IOException {
        Object meta = meta(tile); GregTechPCBConfigurationFacts.Operations fixed = normal(definition, meta);
        source.requireUnlinkedLive(meta);
        fixed.owners.prepareNew(tile, meta, definition.id, definition.baseType, actor);
    }
    private static Object meta(TileEntity tile) throws IOException {
        if (tile == null) throw GregTechPCBConfigurationFacts.gap("载体缺席");
        try { return tile.getClass().getMethod("getMetaTileEntity").invoke(tile); }
        catch (ReflectiveOperationException failure) { throw new IOException("PCB配置载体读取失败", ForgeGregTechMachines.cause(failure)); }
    }
}
