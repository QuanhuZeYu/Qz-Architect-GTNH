package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.Optional;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMolecularAssemblerProfile.Resources;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 只承接待产出与已付AE任务证据及零态保护；标准配置、普通库存和材料回执沿既有 owner。 */
public final class GregTechMolecularAssemblerResourceBinding implements GregTechMetaBindings.Binding, GregTechMetaBindings.CarrierResourceGuard {
    private static final String ID = Resources.ID;
    private final Object prototype;
    private final GregTechMolecularAssemblerResourceFacts.SourceFacts source;
    private final GregTechMolecularAssemblerResourceFacts.OperationFacts operations;
    private final Throwable sourceFailure, operationFailure;
    public GregTechMolecularAssemblerResourceBinding() { prototype = null; source = null; operations = null; sourceFailure = operationFailure = null; }
    private GregTechMolecularAssemblerResourceBinding(Object prototype) {
        this.prototype = prototype;
        GregTechMolecularAssemblerResourceFacts.SourceFacts found = null; Throwable failure = null;
        try { found = new GregTechMolecularAssemblerResourceFacts.SourceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | LinkageError unavailable) { failure = GregTechAbi.expectedFailure(unavailable); }
        source = found; sourceFailure = failure;
        GregTechMolecularAssemblerResourceFacts.OperationFacts normal = null; failure = null;
        if (found != null) try { normal = new GregTechMolecularAssemblerResourceFacts.OperationFacts(found); }
        catch (ReflectiveOperationException | IOException | LinkageError unavailable) { failure = GregTechAbi.expectedFailure(unavailable); }
        operations = normal; operationFailure = failure;
    }
    @Override public boolean probe(Object prototype) { return GregTechMolecularAssemblerResourceFacts.matches(prototype); }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return probe(prototype) ? new GregTechMolecularAssemblerResourceBinding(prototype) : null; }
    @Override public GregTechMetaBindings.Binding bindRequiredEntry(Object prototype, GregTechMetaBindings.Binding operation) {
        return operation instanceof GregTechMolecularAssemblerResourceBinding && ((GregTechMolecularAssemblerResourceBinding) operation).prototype == prototype
            ? operation : bindEntry(prototype);
    }
    private GregTechMolecularAssemblerResourceFacts.SourceFacts source(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        if (definition == null || definition.prototype() != prototype
            || definition.profiles.binding(ID) != this && definition.profiles.requiredBinding(ID) != this)
            throw GregTechMolecularAssemblerResourceFacts.gap("固定用途变化");
        if (source == null) {
            if (sourceFailure == null) throw GregTechMolecularAssemblerResourceFacts.gap("来源事实尚未绑定");
            throw GregTechAbi.expectedGap("分子任务资源 来源事实不可用", sourceFailure);
        }
        source.require(definition, meta); return source;
    }
    private GregTechMolecularAssemblerResourceFacts.OperationFacts operations(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        source(definition, meta);
        if (operations == null) {
            if (operationFailure == null) throw GregTechMolecularAssemblerResourceFacts.gap("操作事实尚未绑定");
            throw GregTechAbi.expectedGap("分子任务资源 现场保护不可用", operationFailure);
        }
        return operations;
    }
    @Override public boolean retainsSourceEvidence(String root) { return Resources.INSTANCE.resourceSourceFields().contains(root); }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        source(definition, meta);
        return -1; // 独立资源诊断不阻断普通两槽布局，库存仍由原 owner 捕获。
    }
    @Override public Optional<SemanticValue> captureObserved(ForgeGregTechMachines.Definition definition, SemanticValue observations) { return Optional.empty(); }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) { return null; }
    @Override public GregTechMetaBindings.ResourceCapture captureResourceResult(ForgeGregTechMachines.Definition definition, NBTTagCompound raw) throws IOException {
        // 必须先保完整原根，再做固定事实和可恢复资格诊断；ABI 缺口同样不能擦掉已获得的资源。
        SemanticValue resources = GregTechMolecularAssemblerResourceFacts.resource(raw);
        try { source(definition, null); GregTechMolecularAssemblerResourceFacts.requireZeroSource(raw); }
        catch (ForgeBlockContent.HostEncodingGap invalid) { return new GregTechMetaBindings.ResourceCapture(resources, invalid.getMessage()); }
        return new GregTechMetaBindings.ResourceCapture(resources, "");
    }
    @Override public SemanticValue captureLiveResources(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        return GregTechMolecularAssemblerResourceFacts.resource(source(definition, meta).snapshot(meta));
    }
    @Override public GregTechMetaBindings.ResourceCapture captureLiveResourceResult(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        NBTTagCompound raw = source(definition, meta).snapshot(meta);
        SemanticValue resources = GregTechMolecularAssemblerResourceFacts.resource(raw);
        try { GregTechMolecularAssemblerResourceFacts.requireZeroSource(raw); }
        catch (ForgeBlockContent.HostEncodingGap invalid) { return new GregTechMetaBindings.ResourceCapture(resources, invalid.getMessage()); }
        return new GregTechMetaBindings.ResourceCapture(resources, "");
    }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try { source(definition, null).requireTarget(state); return ""; }
        catch (IOException invalid) { return invalid.getMessage(); }
    }
    @Override public void requireResourceTarget(ForgeGregTechMachines.Definition definition, SemanticValue state, Object meta) throws IOException {
        GregTechMolecularAssemblerResourceFacts.SourceFacts fixed = source(definition, meta); fixed.requireTarget(state);
        if (meta != null) fixed.requireZeroLive(meta);
    }
    @Override public void preflightCarrierRemoval(ForgeGregTechMachines.Definition definition, TileEntity tile) throws IOException {
        Object meta = meta(tile); operations(definition, meta).requireZero(meta);
    }
    @Override public void prepareNewCarrier(ForgeGregTechMachines.Definition definition, TileEntity tile, EntityPlayer actor) throws IOException {
        Object meta = meta(tile); operations(definition, meta).requireZero(meta);
    }
    @Override public void writeCarrierResources(ForgeGregTechMachines.Definition definition, SemanticValue state, NBTTagCompound tag, boolean existing) throws IOException {
        source(definition, null).requireTarget(state); operations(definition, null);
        if (!existing) tag.setTag("cachedOutputs", new net.minecraft.nbt.NBTTagList());
    }
    @Override public void preflightResourceReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        if (role == GregTechConfiguration.Role.EXISTING_LOAD) throw GregTechMolecularAssemblerResourceFacts.gap("正常工具配置不重载同机完整NBT");
        source(definition, meta).requireTarget(state); operations(definition, meta).requireZero(meta);
    }
    @Override public void verifyResourceReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        preflightResourceReload(definition, state, tile, meta, role);
    }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue values) throws IOException { source(definition, meta); return null; }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException { source(definition, meta); }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException { source(definition, meta); }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {}
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException { throw GregTechMolecularAssemblerResourceFacts.gap("资源没有配置 writer"); }
    private static Object meta(TileEntity tile) throws IOException {
        if (tile == null) throw GregTechMolecularAssemblerResourceFacts.gap("载体缺席");
        try { return tile.getClass().getMethod("getMetaTileEntity").invoke(tile); }
        catch (ReflectiveOperationException failure) { throw new IOException("分子任务资源 载体读取失败", ForgeGregTechMachines.cause(failure)); }
    }
}
