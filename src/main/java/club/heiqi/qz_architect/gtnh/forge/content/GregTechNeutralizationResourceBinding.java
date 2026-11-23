package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.Optional;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechNeutralizationResources;

/** 增益与毒渣权益独立于玩家配置；普通两槽及外仓资源沿原有owner。 */
public final class GregTechNeutralizationResourceBinding implements GregTechMetaBindings.Binding, GregTechMetaBindings.CarrierResourceGuard {
    private static final String ID = GregTechNeutralizationResources.ID;
    private final Object prototype;
    private final GregTechNeutralizationFacts.SourceFacts source;
    private final GregTechNeutralizationFacts.OperationFacts operations;
    private final Throwable sourceFailure, operationFailure;
    public GregTechNeutralizationResourceBinding() { prototype = null; source = null; operations = null; sourceFailure = operationFailure = null; }
    private GregTechNeutralizationResourceBinding(Object prototype) {
        this.prototype = prototype;
        GregTechNeutralizationFacts.SourceFacts found = null; Throwable failure = null;
        try { found = new GregTechNeutralizationFacts.SourceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | LinkageError unavailable) { failure = GregTechAbi.expectedFailure(unavailable); }
        source = found; sourceFailure = failure;
        GregTechNeutralizationFacts.OperationFacts normal = null; failure = null;
        if (found != null) try { normal = new GregTechNeutralizationFacts.OperationFacts(found); }
        catch (ReflectiveOperationException | IOException | LinkageError unavailable) { failure = GregTechAbi.expectedFailure(unavailable); }
        operations = normal; operationFailure = failure;
    }
    @Override public boolean probe(Object prototype) { return GregTechNeutralizationFacts.supported(prototype); }
    @Override public boolean requiredFor(Object prototype) { return probe(prototype); }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return probe(prototype) ? new GregTechNeutralizationResourceBinding(prototype) : null; }
    @Override public GregTechMetaBindings.Binding bindRequiredEntry(Object prototype, GregTechMetaBindings.Binding operation) {
        return operation instanceof GregTechNeutralizationResourceBinding && ((GregTechNeutralizationResourceBinding) operation).prototype == prototype
            ? operation : bindEntry(prototype);
    }
    private GregTechNeutralizationFacts.SourceFacts source(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        if (definition == null || definition.prototype() != prototype
            || definition.profiles.binding(ID) != this && definition.profiles.requiredBinding(ID) != this)
            throw GregTechNeutralizationFacts.gap("固定用途变化");
        if (source == null) {
            if (sourceFailure == null) throw GregTechNeutralizationFacts.gap("来源事实尚未绑定");
            throw GregTechAbi.expectedGap("中和周期 来源事实不可用", sourceFailure);
        }
        source.require(definition, meta); return source;
    }
    private GregTechNeutralizationFacts.OperationFacts operations(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        source(definition, meta);
        if (operations == null) {
            if (operationFailure == null) throw GregTechNeutralizationFacts.gap("操作事实尚未绑定");
            throw GregTechAbi.expectedGap("中和周期 现场保护不可用", operationFailure);
        }
        return operations;
    }
    @Override public boolean retainsSourceEvidence(String root) { return GregTechNeutralizationResources.INSTANCE.resourceSourceFields().contains(root); }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        source(definition, meta);
        return -1; // 独立资源诊断不阻断普通两槽布局，库存仍由原 owner 捕获。
    }
    @Override public Optional<SemanticValue> captureObserved(ForgeGregTechMachines.Definition definition, SemanticValue observations) { return Optional.empty(); }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) { return null; }
    @Override public GregTechMetaBindings.ResourceCapture captureResourceResult(ForgeGregTechMachines.Definition definition, NBTTagCompound raw) throws IOException {
        // 必须先保完整原根，再做固定事实和可恢复资格诊断；ABI 缺口同样不能擦掉已获得的资源。
        SemanticValue resources = GregTechNeutralizationFacts.resources(raw);
        try {
            source(definition, null); GregTechNeutralizationFacts.cold(raw);
        }
        catch (IOException invalid) { return new GregTechMetaBindings.ResourceCapture(resources, invalid.getMessage()); }
        return new GregTechMetaBindings.ResourceCapture(resources, "");
    }
    @Override public SemanticValue captureLiveResources(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        return GregTechNeutralizationFacts.resources(source(definition, meta).saved(meta));
    }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try { source(definition, null).target(state); return ""; }
        catch (IOException invalid) { return invalid.getMessage(); }
    }
    @Override public void requireResourceTarget(ForgeGregTechMachines.Definition definition, SemanticValue state, Object meta) throws IOException {
        GregTechNeutralizationFacts.SourceFacts fixed = source(definition, meta); fixed.target(state);
        if (meta != null) fixed.idle(meta);
    }
    @Override public void preflightCarrierRemoval(ForgeGregTechMachines.Definition definition, TileEntity tile) throws IOException {
        Object meta = meta(tile);
        if (source(definition, meta).carrier.live(meta, source.registry.id, definition.baseType, false, "中和周期移除保护") != tile)
            throw GregTechNeutralizationFacts.gap("移除载体与MTE双向引用不符");
        operations(definition, meta).empty(meta);
    }
    @Override public void prepareNewCarrier(ForgeGregTechMachines.Definition definition, TileEntity tile, EntityPlayer actor) throws IOException {
        Object meta = meta(tile); operations(definition, meta).empty(meta);
        if (GregTechAbi.call(source.carrier.base, meta) != tile) throw GregTechNeutralizationFacts.gap("新载体与MTE双向引用不符");
    }
    @Override public void writeCarrierResources(ForgeGregTechMachines.Definition definition, SemanticValue state, NBTTagCompound tag, boolean existing) throws IOException {
        source(definition, null).target(state); operations(definition, null);
        if (!existing) source.writeNew(state, tag);
        // existing不回放或清理现场周期权益余量，配置能力不借资源开关删减证据。
    }
    @Override public void preflightResourceReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        source(definition, meta).target(state); operations(definition, meta).empty(meta);
    }
    @Override public void verifyResourceReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        preflightResourceReload(definition, state, tile, meta, role);
    }
    // 此观察在完整配置与typed资源捕获后执行；现场周期/关联gap保留已采集的玩家意图。
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue values) throws IOException { source(definition, meta).idle(meta); return null; }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException { source(definition, meta); }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException { source(definition, meta); }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {}
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException { throw GregTechNeutralizationFacts.gap("资源没有配置 writer"); }
    private static Object meta(TileEntity tile) throws IOException {
        if (tile == null) throw GregTechNeutralizationFacts.gap("载体缺席");
        try { return tile.getClass().getMethod("getMetaTileEntity").invoke(tile); }
        catch (ReflectiveOperationException failure) { throw new IOException("中和周期 载体读取失败", ForgeGregTechMachines.cause(failure)); }
    }
}
