package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.Optional;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAirFilterResources;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 已付滤芯余量独立于玩家配置；普通两槽转子与材料回执沿既有owner。 */
public final class GregTechAirFilterResourceBinding implements GregTechMetaBindings.Binding, GregTechMetaBindings.CarrierResourceGuard {
    private static final String ID = GregTechAirFilterResources.ID;
    private final Object prototype;
    private final GregTechAirFilterFacts.SourceFacts source;
    private final GregTechAirFilterFacts.ResourceOperations operations;
    private final Throwable sourceFailure, operationFailure;
    public GregTechAirFilterResourceBinding() { prototype = null; source = null; operations = null; sourceFailure = operationFailure = null; }
    private GregTechAirFilterResourceBinding(Object prototype) {
        this.prototype = prototype;
        GregTechAirFilterFacts.SourceFacts found = null; Throwable failure = null;
        try { found = new GregTechAirFilterFacts.SourceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | LinkageError unavailable) { failure = GregTechAbi.expectedFailure(unavailable); }
        source = found; sourceFailure = failure;
        GregTechAirFilterFacts.ResourceOperations normal = null; failure = null;
        if (found != null) try { normal = new GregTechAirFilterFacts.ResourceOperations(found); }
        catch (ReflectiveOperationException | IOException | LinkageError unavailable) { failure = GregTechAbi.expectedFailure(unavailable); }
        operations = normal; operationFailure = failure;
    }
    @Override public boolean probe(Object prototype) { return GregTechAirFilterFacts.tier(prototype) != 0; }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return probe(prototype) ? new GregTechAirFilterResourceBinding(prototype) : null; }
    @Override public GregTechMetaBindings.Binding bindRequiredEntry(Object prototype, GregTechMetaBindings.Binding operation) {
        return operation instanceof GregTechAirFilterResourceBinding && ((GregTechAirFilterResourceBinding) operation).prototype == prototype
            ? operation : bindEntry(prototype);
    }
    private GregTechAirFilterFacts.SourceFacts source(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        if (definition == null || definition.prototype() != prototype
            || definition.profiles.binding(ID) != this && definition.profiles.requiredBinding(ID) != this)
            throw GregTechAirFilterFacts.gap("固定用途变化");
        if (source == null) {
            if (sourceFailure == null) throw GregTechAirFilterFacts.gap("来源事实尚未绑定");
            throw GregTechAbi.expectedGap("空气过滤滤芯 来源事实不可用", sourceFailure);
        }
        source.require(definition, meta); return source;
    }
    private GregTechAirFilterFacts.ResourceOperations operations(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        source(definition, meta);
        if (operations == null) {
            if (operationFailure == null) throw GregTechAirFilterFacts.gap("操作事实尚未绑定");
            throw GregTechAbi.expectedGap("空气过滤滤芯 现场保护不可用", operationFailure);
        }
        return operations;
    }
    @Override public boolean retainsSourceEvidence(String root) { return GregTechAirFilterFacts.LOADED.equals(root) || GregTechAirFilterFacts.REMAINING.equals(root); }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        source(definition, meta);
        return -1; // 独立资源诊断不阻断普通两槽布局，库存仍由原 owner 捕获。
    }
    @Override public Optional<SemanticValue> captureObserved(ForgeGregTechMachines.Definition definition, SemanticValue observations) { return Optional.empty(); }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) { return null; }
    @Override public GregTechMetaBindings.ResourceCapture captureResourceResult(ForgeGregTechMachines.Definition definition, NBTTagCompound raw) throws IOException {
        // 必须先保完整原根，再做固定事实和可恢复资格诊断；ABI 缺口同样不能擦掉已获得的资源。
        SemanticValue resources = GregTechAirFilterFacts.resources(raw);
        try { source(definition, null); GregTechAirFilterFacts.requireEmpty(raw); }
        catch (ForgeBlockContent.HostEncodingGap invalid) { return new GregTechMetaBindings.ResourceCapture(resources, invalid.getMessage()); }
        return new GregTechMetaBindings.ResourceCapture(resources, "");
    }
    @Override public SemanticValue captureLiveResources(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        return GregTechAirFilterFacts.resources(source(definition, meta).observeResources(meta));
    }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try { source(definition, null).targetResources(state); return ""; }
        catch (IOException invalid) { return invalid.getMessage(); }
    }
    @Override public void requireResourceTarget(ForgeGregTechMachines.Definition definition, SemanticValue state, Object meta) throws IOException {
        GregTechAirFilterFacts.SourceFacts fixed = source(definition, meta); fixed.targetResources(state);
        if (meta != null) fixed.emptyLive(meta);
    }
    @Override public void preflightCarrierRemoval(ForgeGregTechMachines.Definition definition, TileEntity tile) throws IOException {
        Object meta = meta(tile);
        source(definition, meta).carrier.live(meta, source.registry.id, definition.baseType, false, "滤芯移除保护");
        operations(definition, meta).empty(meta);
    }
    @Override public void prepareNewCarrier(ForgeGregTechMachines.Definition definition, TileEntity tile, EntityPlayer actor) throws IOException {
        Object meta = meta(tile); operations(definition, meta).empty(meta);
    }
    @Override public void writeCarrierResources(ForgeGregTechMachines.Definition definition, SemanticValue state, NBTTagCompound tag, boolean existing) throws IOException {
        source(definition, null).targetResources(state); operations(definition, null);
        if (!existing) { tag.setBoolean(GregTechAirFilterFacts.LOADED, false); tag.setInteger(GregTechAirFilterFacts.REMAINING, 0); }
        // existing不回放或清理现场滤芯余量，配置能力不借资源开关删减证据。
    }
    @Override public void preflightResourceReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        source(definition, meta).targetResources(state); operations(definition, meta).empty(meta);
    }
    @Override public void verifyResourceReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        preflightResourceReload(definition, state, tile, meta, role);
    }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue values) throws IOException { source(definition, meta).emptyLive(meta); return null; }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException { source(definition, meta); }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException { source(definition, meta); }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {}
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException { throw GregTechAirFilterFacts.gap("资源没有配置 writer"); }
    private static Object meta(TileEntity tile) throws IOException {
        if (tile == null) throw GregTechAirFilterFacts.gap("载体缺席");
        try { return tile.getClass().getMethod("getMetaTileEntity").invoke(tile); }
        catch (ReflectiveOperationException failure) { throw new IOException("空气过滤滤芯 载体读取失败", ForgeGregTechMachines.cause(failure)); }
    }
}
