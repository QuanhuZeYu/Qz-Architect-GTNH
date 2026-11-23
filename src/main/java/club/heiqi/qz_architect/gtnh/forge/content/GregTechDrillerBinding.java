package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.Collections;
import java.util.EnumSet;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDrillerProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;

/** 局部配置沿固定ProfileBinding组合；原位只正常apply，新载体只初始化配置与构造运行默认。 */
public final class GregTechDrillerBinding implements GregTechMetaBindings.Binding, GregTechMetaBindings.InstalledConfigurationInitializer {
    private static final String ID = GregTechDrillerProfile.ID;
    private static final GregTechConfiguration.Declaration CONFIGURATION = new GregTechConfiguration.Declaration(
        Collections.singleton(ID), Collections.emptySet(), true,
        EnumSet.of(GregTechConfiguration.Role.RESTORE_PLACEMENT, GregTechConfiguration.Role.RESTORE_FINAL));
    private final Object prototype;
    private final GregTechDrillerFacts.SourceFacts source;
    private final GregTechDrillerFacts.OperationFacts operations;
    private final Throwable sourceFailure, operationFailure;
    public GregTechDrillerBinding() { prototype = null; source = null; operations = null; sourceFailure = operationFailure = null; }
    private GregTechDrillerBinding(Object prototype) {
        this.prototype = prototype;
        GregTechDrillerFacts.SourceFacts found = null; Throwable problem = null;
        try { found = new GregTechDrillerFacts.SourceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | LinkageError failure) { problem = GregTechAbi.expectedFailure(failure); }
        source = found; sourceFailure = problem;
        GregTechDrillerFacts.OperationFacts normal = null; problem = null;
        if (found != null) try { normal = new GregTechDrillerFacts.OperationFacts(found); }
        catch (ReflectiveOperationException | IOException | LinkageError failure) { problem = GregTechAbi.expectedFailure(failure); }
        operations = normal; operationFailure = problem;
    }
    @Override public boolean probe(Object prototype) { return GregTechDrillerFacts.descriptor(prototype) != null; }
    @Override public boolean requiredFor(Object prototype) { return probe(prototype); }
    @Override public boolean requiresConfiguration() { return true; }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return probe(prototype) ? new GregTechDrillerBinding(prototype) : null; }
    @Override public GregTechMetaBindings.Binding bindRequiredEntry(Object prototype, GregTechMetaBindings.Binding operation) {
        // 内建操作复用同一固定事实；替换操作仍保留按本原型绑定的独立必需声明。
        return operation instanceof GregTechDrillerBinding && ((GregTechDrillerBinding) operation).prototype == prototype ? operation : bindEntry(prototype);
    }
    @Override public GregTechConfiguration.Declaration configurationDeclaration() { return CONFIGURATION; }
    private GregTechDrillerFacts.SourceFacts source(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        if (definition == null || definition.prototype() != prototype
            || definition.profiles.binding(ID) != this && definition.profiles.requiredBinding(ID) != this) throw GregTechDrillerFacts.gap("固定用途变化");
        if (source == null) throw GregTechAbi.expectedGap("GT钻井来源不可用", sourceFailure);
        source.require(definition, meta); return source;
    }
    private GregTechDrillerFacts.OperationFacts normal(ForgeGregTechMachines.Definition definition) throws IOException {
        source(definition, null);
        if (operations == null) throw GregTechAbi.expectedGap("GT钻井正常配置不可用", operationFailure);
        return operations;
    }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try { source(definition, null).checked(GregTechMetaProfiles.values(state, ID)); return ""; }
        catch (IOException failure) { return failure.getMessage(); }
    }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try { normal(definition); return requiredStateProblem(definition, state); }
        catch (IOException failure) { return failure.getMessage(); }
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) throws IOException {
        if (slots != 2) throw GregTechDrillerFacts.gap("需要两槽实物布局");
        return source(definition, null).source(raw);
    }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue value) throws IOException {
        return source(definition, meta).configuration(meta);
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        GregTechDrillerFacts.SourceFacts fixed = source(definition, meta); fixed.checked(value);
        if (meta != null) fixed.configuration(meta);
    }
    @Override public void preflightActor(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta, EntityPlayer actor) throws IOException {
        preflight(definition, value, meta); normal(definition).preflight(definition, meta, value);
    }
    @Override public void initializeInstalledConfiguration(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        // 此职责只由已核成品放置成功的INSTALL入口分派；不调用一般来源观察，也不冒充原位调整。
        source(definition, meta).checked(value);
        normal(definition).initializeInstalled(definition, meta, value);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        preflight(definition, value, meta); normal(definition).apply(definition, meta, value);
    }
    @Override public void preflightCarrierRemoval(ForgeGregTechMachines.Definition definition, TileEntity tile) throws IOException {
        GregTechDrillerFacts.SourceFacts fixed = source(definition, null);
        Object meta = GregTechAbi.call(fixed.carrier.meta, tile);
        fixed.require(definition, meta);
        fixed.carrier.live(meta, fixed.registry.id, definition.baseType, false, "钻井移除");
        normal(definition).removal(meta);
    }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {}
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        preflight(definition, value, null); normal(definition);
        GregTechDrillerFacts.Descriptor d = source.descriptor;
        // 新机范围直接作为配置初值加载，之后apply无需在未建立坐标的现场adjust。
        // 同机路径writeExisting保持原根，由正常adjust负责失效缓存与区块票据。
        tag.setBoolean("chunkLoadingEnabled", SemanticFields.flag(value, "chunk_loading"));
        SemanticValue local = source.local(value);
        if ("backfill".equals(d.family)) tag.setBoolean("liquidenabled", SemanticFields.flag(local, "liquid"));
        else {
            tag.setInteger(d.rangeKey(), source.range(value));
            tag.setBoolean("showWorkArea", SemanticFields.flag(local, "show"));
            if ("ore".equals(d.family)) tag.setBoolean("replaceWithCobblestone", SemanticFields.flag(local, "replace"));
        }
        // 这些运行资料不归Profile，不迁移源管柱进度、工作区坐标或VP显示缓存。
        tag.setInteger("workState", 0); tag.setBoolean("isChunkloading", false);
        for (String key : new String[] {"isPickingPipes", "loadedChunkXPos", "loadedChunkZPos", "veinName"}) tag.removeTag(key);
    }
    @Override public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        preflight(definition, value, null); normal(definition);
    }
    @Override public void preflightReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        SemanticValue wanted = GregTechMetaProfiles.values(state, ID);
        preflight(definition, wanted, meta); normal(definition);
        if (role == GregTechConfiguration.Role.EXISTING_LOAD) throw GregTechDrillerFacts.gap("原位配置须保持同MTE并沿正常apply");
        // 两阶段恢复均使用新载体；只观察候选构造态，不清票据或强制abort。
        NBTTagCompound raw = new NBTTagCompound(); GregTechAbi.call(source.save, meta, raw);
        if (raw.getInteger("workState") != 0 || GregTechAbi.call(operations.activeChunk, meta) != null)
            throw GregTechDrillerFacts.gap("新载体不处于DOWNWARD且无工作区的构造状态");
    }
    @Override public void verifyReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        SemanticValue wanted = GregTechMetaProfiles.values(state, ID);
        preflight(definition, wanted, meta);
        if (!wanted.equals(source.configuration(meta))) throw GregTechDrillerFacts.gap("恢复配置回证不符");
        // 正常范围操作可以失效运行缓存；回证仅验证配置，不要求旧油/矿缓存仍相同。
    }
}
