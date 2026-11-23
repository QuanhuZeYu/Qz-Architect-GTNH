package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.util.Collections;
import java.util.EnumSet;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechFlotationMaterialLockProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;

/** 材料锁是持久加工身份，首版拒绝非空迁移；不调私有字段写或同机整NBT重载。 */
public final class GregTechFlotationMaterialLockBinding implements GregTechMetaBindings.Binding, GregTechMetaBindings.InstalledConfigurationInitializer {
    private static final String ID = GregTechFlotationMaterialLockProfile.ID;
    private static final GregTechConfiguration.Declaration CONFIGURATION = new GregTechConfiguration.Declaration(
        Collections.singleton(ID), Collections.emptySet(), true,
        EnumSet.of(GregTechConfiguration.Role.RESTORE_PLACEMENT, GregTechConfiguration.Role.RESTORE_FINAL));
    private final Object prototype;
    private final GregTechFlotationMaterialLockFacts.Source source;
    private final GregTechFlotationMaterialLockFacts.Operations operations;
    private final Throwable sourceFailure, operationFailure;
    public GregTechFlotationMaterialLockBinding() { prototype = null; source = null; operations = null; sourceFailure = operationFailure = null; }
    private GregTechFlotationMaterialLockBinding(Object prototype) {
        this.prototype = prototype;
        GregTechFlotationMaterialLockFacts.Source found = null; Throwable problem = null;
        try { found = new GregTechFlotationMaterialLockFacts.Source(prototype); }
        catch (ReflectiveOperationException | IOException | LinkageError failure) { problem = expectedFailure(failure); }
        source = found; sourceFailure = problem;
        GregTechFlotationMaterialLockFacts.Operations normal = null; problem = null;
        if (found != null) try { normal = new GregTechFlotationMaterialLockFacts.Operations(found); }
        catch (ReflectiveOperationException | IOException | LinkageError failure) { problem = expectedFailure(failure); }
        operations = normal; operationFailure = problem;
    }
    @Override public boolean probe(Object prototype) { return GregTechFlotationMaterialLockFacts.matches(prototype); }
    @Override public boolean requiresConfiguration() { return true; }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return probe(prototype) ? new GregTechFlotationMaterialLockBinding(prototype) : null; }
    @Override public GregTechMetaBindings.Binding bindRequiredEntry(Object prototype, GregTechMetaBindings.Binding operation) {
        return operation instanceof GregTechFlotationMaterialLockBinding && ((GregTechFlotationMaterialLockBinding) operation).prototype == prototype
            ? operation : bindEntry(prototype);
    }
    @Override public GregTechConfiguration.Declaration configurationDeclaration() { return CONFIGURATION; }
    private GregTechFlotationMaterialLockFacts.Source source(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        if (definition == null || definition.prototype() != prototype
            || definition.profiles.binding(ID) != this && definition.profiles.requiredBinding(ID) != this) throw GregTechFlotationMaterialLockFacts.gap("固定用途身份变化");
        if (source == null) throw expectedGap("浮选材料锁来源不可用", sourceFailure);
        source.require(definition, meta); return source;
    }
    private GregTechFlotationMaterialLockFacts.Operations normal(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        source(definition, meta);
        if (operations == null) throw expectedGap("浮选材料锁正常操作不可用", operationFailure);
        return operations;
    }
    @Override public boolean retainsSourceEvidence(String root) { return GregTechFlotationMaterialLockFacts.ROOT.equals(root); }
    // 非空来源正常保留完整Profile；正式definition.requireComplete由原声明返回恢复缺口。
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try { source(definition, null); GregTechFlotationMaterialLockFacts.requireTarget(state); return ""; }
        catch (IOException failure) { return failure.getMessage(); }
    }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try { normal(definition, null); return requiredStateProblem(definition, state); }
        catch (IOException failure) { return failure.getMessage(); }
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) throws IOException {
        source(definition, null);
        return GregTechFlotationMaterialLockFacts.decode(raw);
    }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue value) throws IOException {
        return source(definition, meta).configuration(meta);
    }
    @Override public void preflightTarget(ForgeGregTechMachines.Definition definition, SemanticValue state) throws IOException {
        source(definition, null); GregTechFlotationMaterialLockFacts.requireTarget(state);
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        source(definition, meta); GregTechFlotationMaterialLockFacts.requireEmpty(value);
        if (meta != null) source.requireEmptyLive(meta);
    }
    @Override public boolean supportsCreativeDirectConfiguration(ForgeGregTechMachines.Definition definition) { return true; }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        // 空对空无状态写入；非空或不同身份在预检拒绝，不能用GUI同步或合成nest setter换料。
        preflight(definition, value, meta); normal(definition, meta);
    }
    @Override public void initializeInstalledConfiguration(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException { apply(definition, value, meta); }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {}
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        preflight(definition, value, null); normal(definition, null);
        // 新载体沿构造null；不写空串，不将来源的非空成品锁降为空。
        GregTechFlotationMaterialLockFacts.requireEmpty(GregTechFlotationMaterialLockFacts.decode(tag));
    }
    @Override public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        throw GregTechFlotationMaterialLockFacts.gap("同机材料身份只许空对空核验，禁止整NBT重载");
    }
    @Override public void preflightReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        if (!CONFIGURATION.reloadRoles.contains(role)) throw GregTechFlotationMaterialLockFacts.gap("材料锁恢复角色不符");
        preflightTarget(definition, state); normal(definition, meta); source.requireEmptyLive(meta);
    }
    @Override public void verifyReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        preflightReload(definition, state, tile, meta, role);
    }
    // 当前标准操作保护现场材料身份；第三方替换的载体保护属于其自身职责，不能伪装成资源声明。
    @Override public void preflightCarrierRemoval(ForgeGregTechMachines.Definition definition, TileEntity tile) throws IOException {
        Object meta = meta(tile); GregTechFlotationMaterialLockFacts.Operations fixed = normal(definition, meta);
        source.requireEmptyLive(meta);
        fixed.owners.preflightRemoval(tile, meta, definition.id, definition.baseType);
    }
    @Override public void prepareNewCarrier(ForgeGregTechMachines.Definition definition, TileEntity tile, EntityPlayer actor) throws IOException {
        Object meta = meta(tile); GregTechFlotationMaterialLockFacts.Operations fixed = normal(definition, meta);
        source.requireEmptyLive(meta);
        fixed.owners.prepareNew(tile, meta, definition.id, definition.baseType, actor);
    }
    private static Object meta(TileEntity tile) throws IOException {
        if (tile == null) throw GregTechFlotationMaterialLockFacts.gap("载体缺席");
        try { return tile.getClass().getMethod("getMetaTileEntity").invoke(tile); }
        catch (ReflectiveOperationException failure) { throw new IOException("浮选材料锁载体读取失败", ForgeGregTechMachines.cause(failure)); }
    }
}
