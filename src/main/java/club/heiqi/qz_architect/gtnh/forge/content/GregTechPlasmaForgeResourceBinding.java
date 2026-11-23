package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.Optional;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechPlasmaForgeResources;

/** 连续运行优惠与bridge租约独立于玩家配置；普通两槽沿既有owner。 */
public final class GregTechPlasmaForgeResourceBinding implements GregTechMetaBindings.Binding, GregTechMetaBindings.CarrierResourceGuard {
    private static final String ID = GregTechPlasmaForgeResources.ID;
    private final Object prototype;
    private final GregTechPlasmaForgeResourceFacts.Source source;
    private final GregTechPlasmaForgeResourceFacts.Operations operations;
    private final Throwable sourceFailure, operationFailure;
    public GregTechPlasmaForgeResourceBinding() { prototype = null; source = null; operations = null; sourceFailure = operationFailure = null; }
    private GregTechPlasmaForgeResourceBinding(Object prototype) {
        this.prototype = prototype;
        GregTechPlasmaForgeResourceFacts.Source found = null; Throwable failure = null;
        try { found = new GregTechPlasmaForgeResourceFacts.Source(prototype); }
        catch (ReflectiveOperationException | IOException | LinkageError unavailable) { failure = GregTechAbi.expectedFailure(unavailable); }
        source = found; sourceFailure = failure;
        GregTechPlasmaForgeResourceFacts.Operations normal = null; failure = null;
        if (found != null) try { normal = new GregTechPlasmaForgeResourceFacts.Operations(found); }
        catch (ReflectiveOperationException | IOException | LinkageError unavailable) { failure = GregTechAbi.expectedFailure(unavailable); }
        operations = normal; operationFailure = failure;
    }
    @Override public boolean probe(Object prototype) { return GregTechPlasmaForgeFacts.matches(prototype); }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return probe(prototype) ? new GregTechPlasmaForgeResourceBinding(prototype) : null; }
    @Override public GregTechMetaBindings.Binding bindRequiredEntry(Object prototype, GregTechMetaBindings.Binding operation) {
        return operation instanceof GregTechPlasmaForgeResourceBinding && ((GregTechPlasmaForgeResourceBinding) operation).prototype == prototype
            ? operation : bindEntry(prototype);
    }
    private GregTechPlasmaForgeResourceFacts.Source source(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        if (definition == null || definition.prototype() != prototype
            || definition.profiles.binding(ID) != this && definition.profiles.requiredBinding(ID) != this)
            throw GregTechPlasmaForgeFacts.gap("固定用途变化");
        if (source == null) {
            if (sourceFailure == null) throw GregTechPlasmaForgeFacts.gap("来源事实尚未绑定");
            throw GregTechAbi.expectedGap("锻炉连续运行 来源事实不可用", sourceFailure);
        }
        source.source.require(definition, meta); return source;
    }
    private GregTechPlasmaForgeResourceFacts.Operations operations(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        source(definition, meta);
        if (operations == null) {
            if (operationFailure == null) throw GregTechPlasmaForgeFacts.gap("操作事实尚未绑定");
            throw GregTechAbi.expectedGap("锻炉连续运行 现场保护不可用", operationFailure);
        }
        return operations;
    }
    @Override public boolean retainsSourceEvidence(String root) { return GregTechPlasmaForgeResources.INSTANCE.resourceSourceFields().contains(root); }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        source(definition, meta);
        return -1; // 独立资源诊断不阻断普通两槽布局，库存仍由原 owner 捕获。
    }
    @Override public Optional<SemanticValue> captureObserved(ForgeGregTechMachines.Definition definition, SemanticValue observations) { return Optional.empty(); }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) { return null; }
    @Override public GregTechMetaBindings.ResourceCapture captureResourceResult(ForgeGregTechMachines.Definition definition, NBTTagCompound raw) throws IOException {
        // 必须先保完整原根，再做固定事实和可恢复资格诊断；ABI 缺口同样不能擦掉已获得的资源。
        SemanticValue resources = GregTechPlasmaForgeResourceFacts.resources(raw);
        try {
            source(definition, null); GregTechPlasmaForgeResourceFacts.requireCold(raw);
        }
        catch (IOException invalid) { return new GregTechMetaBindings.ResourceCapture(resources, invalid.getMessage()); }
        return new GregTechMetaBindings.ResourceCapture(resources, "");
    }
    @Override public SemanticValue captureLiveResources(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        return GregTechPlasmaForgeResourceFacts.resources(source(definition, meta).observe(meta));
    }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try { source(definition, null).target(state); return ""; }
        catch (IOException invalid) { return invalid.getMessage(); }
    }
    @Override public void requireResourceTarget(ForgeGregTechMachines.Definition definition, SemanticValue state, Object meta) throws IOException {
        GregTechPlasmaForgeResourceFacts.Source fixed = source(definition, meta); fixed.target(state);
        if (meta != null) fixed.cold(meta);
    }
    @Override public void preflightCarrierRemoval(ForgeGregTechMachines.Definition definition, TileEntity tile) throws IOException {
        Object meta = meta(tile);
        source(definition, meta).source.carrier.live(meta, source.source.registry.id, definition.baseType, false, "锻炉连续运行移除保护");
        operations(definition, meta).cold(meta);
    }
    @Override public void prepareNewCarrier(ForgeGregTechMachines.Definition definition, TileEntity tile, EntityPlayer actor) throws IOException {
        Object meta = meta(tile); operations(definition, meta).cold(meta);
    }
    @Override public void writeCarrierResources(ForgeGregTechMachines.Definition definition, SemanticValue state, NBTTagCompound tag, boolean existing) throws IOException {
        source(definition, null).target(state); operations(definition, null);
        if (!existing) source.writeNew(tag);
        // existing不回放或清理现场连续运行优惠，配置能力不借资源开关删减优惠与租约证据。
    }
    @Override public void preflightResourceReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        if (role != GregTechConfiguration.Role.RESTORE_PLACEMENT && role != GregTechConfiguration.Role.RESTORE_FINAL)
            throw GregTechPlasmaForgeFacts.gap("连续运行资源仅支持新载体完整恢复角色");
        GregTechPlasmaForgeResourceFacts.Source fixed = source(definition, meta); fixed.target(state);
        if (fixed.source.carrier.live(meta, 1004, definition.baseType, true, "锻炉连续运行恢复") != tile) throw GregTechPlasmaForgeFacts.gap("恢复载体与MTE引用不一致");
        operations(definition, meta).cold(meta);
    }
    @Override public void verifyResourceReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        preflightResourceReload(definition, state, tile, meta, role);
    }
    // 此观察在完整配置与typed资源捕获后执行；现场周期/关联gap保留已采集的玩家意图。
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue values) throws IOException { source(definition, meta).cold(meta); return null; }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException { source(definition, meta); }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException { source(definition, meta); }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {}
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException { throw GregTechPlasmaForgeFacts.gap("资源没有配置 writer"); }
    private static Object meta(TileEntity tile) throws IOException {
        if (tile == null) throw GregTechPlasmaForgeFacts.gap("载体缺席");
        try { return tile.getClass().getMethod("getMetaTileEntity").invoke(tile); }
        catch (ReflectiveOperationException failure) { throw new IOException("锻炉连续运行 载体读取失败", ForgeGregTechMachines.cause(failure)); }
    }
}
