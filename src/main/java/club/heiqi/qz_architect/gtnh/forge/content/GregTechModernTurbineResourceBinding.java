package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.Optional;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechModernTurbineResourceProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 只承接独立 holder 证据及空态保护；标准配置、普通库存和材料回执沿既有 owner。 */
public final class GregTechModernTurbineResourceBinding implements GregTechMetaBindings.Binding, GregTechMetaBindings.CarrierResourceGuard {
    private static final String ID = GregTechModernTurbineResourceProfile.ID;
    private final Object prototype;
    private final GregTechModernTurbineResourceFacts.SourceFacts source;
    private final GregTechModernTurbineResourceFacts.OperationFacts operations;
    private final Throwable sourceFailure, operationFailure;
    public GregTechModernTurbineResourceBinding() { prototype = null; source = null; operations = null; sourceFailure = operationFailure = null; }
    private GregTechModernTurbineResourceBinding(Object prototype) {
        this.prototype = prototype;
        GregTechModernTurbineResourceFacts.SourceFacts found = null; Throwable failure = null;
        try { found = new GregTechModernTurbineResourceFacts.SourceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | LinkageError unavailable) { failure = GregTechAbi.expectedFailure(unavailable); }
        source = found; sourceFailure = failure;
        GregTechModernTurbineResourceFacts.OperationFacts normal = null; failure = null;
        if (found != null) try { normal = new GregTechModernTurbineResourceFacts.OperationFacts(found); }
        catch (ReflectiveOperationException | IOException | LinkageError unavailable) { failure = GregTechAbi.expectedFailure(unavailable); }
        operations = normal; operationFailure = failure;
    }
    @Override public boolean probe(Object prototype) { return GregTechModernTurbineResourceFacts.index(prototype) >= 0; }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return probe(prototype) ? new GregTechModernTurbineResourceBinding(prototype) : null; }
    @Override public GregTechMetaBindings.Binding bindRequiredEntry(Object prototype, GregTechMetaBindings.Binding operation) {
        return operation instanceof GregTechModernTurbineResourceBinding ? operation : bindEntry(prototype);
    }
    private GregTechModernTurbineResourceFacts.SourceFacts source(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        if (definition == null || definition.prototype() != prototype
            || definition.profiles.binding(ID) != this && definition.profiles.requiredBinding(ID) != this)
            throw GregTechModernTurbineResourceFacts.gap("固定用途变化");
        if (source == null) {
            if (sourceFailure == null) throw GregTechModernTurbineResourceFacts.gap("来源事实尚未绑定");
            throw GregTechAbi.expectedGap("现代 XL 来源事实不可用", sourceFailure);
        }
        source.require(definition, meta); return source;
    }
    private GregTechModernTurbineResourceFacts.OperationFacts operations(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        source(definition, meta);
        if (operations == null) {
            if (operationFailure == null) throw GregTechModernTurbineResourceFacts.gap("操作事实尚未绑定");
            throw GregTechAbi.expectedGap("现代 XL 现场保护不可用", operationFailure);
        }
        return operations;
    }
    @Override public boolean retainsSourceEvidence(String root) { return GregTechModernTurbineResourceFacts.ROOT.equals(root); }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        GregTechModernTurbineResourceFacts.SourceFacts fixed = source(definition, meta);
        if (meta != null) fixed.observeLive(meta);
        // 捕获观察保留合法非空资源；核空仅属于恢复与移除门禁，不能连带丢掉普通两槽布局。
        return -1; // 仅利用既有现场观察时机，普通两槽布局仍由原库存 owner 决定。
    }
    @Override public Optional<SemanticValue> captureObserved(ForgeGregTechMachines.Definition definition, SemanticValue observations) { return Optional.empty(); }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) { return null; }
    @Override public GregTechMetaBindings.ResourceCapture captureResourceResult(ForgeGregTechMachines.Definition definition, NBTTagCompound raw) throws IOException {
        // 必须先保完整原根，再做固定事实和可恢复资格诊断；ABI 缺口同样不能擦掉已获得的资源。
        SemanticValue resources = GregTechModernTurbineResourceFacts.resource(raw);
        try { source(definition, null); GregTechModernTurbineResourceFacts.requireEmptySource(raw); }
        catch (ForgeBlockContent.HostEncodingGap invalid) { return new GregTechMetaBindings.ResourceCapture(resources, invalid.getMessage()); }
        return new GregTechMetaBindings.ResourceCapture(resources, "");
    }
    @Override public SemanticValue captureLiveResources(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        return GregTechModernTurbineResourceProfile.resources(club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt.project(source(definition, meta).snapshot(meta)));
    }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try { source(definition, null).requireTarget(state); return ""; }
        catch (IOException invalid) { return invalid.getMessage(); }
    }
    @Override public void requireResourceTarget(ForgeGregTechMachines.Definition definition, SemanticValue state, Object meta) throws IOException {
        GregTechModernTurbineResourceFacts.SourceFacts fixed = source(definition, meta); fixed.requireTarget(state);
        if (meta != null) fixed.requireEmptyLive(meta);
    }
    @Override public void preflightCarrierRemoval(ForgeGregTechMachines.Definition definition, TileEntity tile) throws IOException {
        Object meta = meta(tile); operations(definition, meta).requireEmpty(meta);
    }
    @Override public void prepareNewCarrier(ForgeGregTechMachines.Definition definition, TileEntity tile, EntityPlayer actor) throws IOException {
        Object meta = meta(tile); operations(definition, meta).requireEmpty(meta);
    }
    @Override public void writeCarrierResources(ForgeGregTechMachines.Definition definition, SemanticValue state, NBTTagCompound tag, boolean existing) throws IOException {
        source(definition, null).requireTarget(state); operations(definition, null);
        if (!existing) tag.setTag(GregTechModernTurbineResourceFacts.ROOT, GregTechModernTurbineResourceFacts.emptyHolder());
        // existing 不重放原根；同机直接配置保留同一 final holder 对象。
    }
    @Override public void preflightResourceReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        source(definition, meta).requireTarget(state); operations(definition, meta).requireEmpty(meta);
    }
    @Override public void verifyResourceReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        preflightResourceReload(definition, state, tile, meta, role);
    }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue values) throws IOException { source(definition, meta).requireEmptyLive(meta); return null; }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException { source(definition, meta); }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException { source(definition, meta); }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {}
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException { throw GregTechModernTurbineResourceFacts.gap("资源没有配置 writer"); }
    private static Object meta(TileEntity tile) throws IOException {
        if (tile == null) throw GregTechModernTurbineResourceFacts.gap("载体缺席");
        try { return tile.getClass().getMethod("getMetaTileEntity").invoke(tile); }
        catch (ReflectiveOperationException failure) { throw new IOException("现代 XL 载体读取失败", ForgeGregTechMachines.cause(failure)); }
    }
}
