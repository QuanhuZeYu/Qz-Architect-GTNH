package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.Optional;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechResearchAspectProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 只承接已付aspect证据及零态保护；标准配置、普通库存和材料回执沿既有 owner。 */
public final class GregTechResearchAspectBinding implements GregTechMetaBindings.Binding, GregTechMetaBindings.CarrierResourceGuard {
    private static final String ID = GregTechResearchAspectProfile.ID;
    private final Object prototype;
    private final GregTechResearchAspectFacts.SourceFacts source;
    private final GregTechResearchAspectFacts.OperationFacts operations;
    private final Throwable sourceFailure, operationFailure;
    public GregTechResearchAspectBinding() { prototype = null; source = null; operations = null; sourceFailure = operationFailure = null; }
    private GregTechResearchAspectBinding(Object prototype) {
        this.prototype = prototype;
        GregTechResearchAspectFacts.SourceFacts found = null; Throwable failure = null;
        try { found = new GregTechResearchAspectFacts.SourceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | LinkageError unavailable) { failure = GregTechAbi.expectedFailure(unavailable); }
        source = found; sourceFailure = failure;
        GregTechResearchAspectFacts.OperationFacts normal = null; failure = null;
        if (found != null) try { normal = new GregTechResearchAspectFacts.OperationFacts(found); }
        catch (ReflectiveOperationException | IOException | LinkageError unavailable) { failure = GregTechAbi.expectedFailure(unavailable); }
        operations = normal; operationFailure = failure;
    }
    @Override public boolean probe(Object prototype) { return GregTechResearchAspectFacts.matches(prototype); }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return probe(prototype) ? new GregTechResearchAspectBinding(prototype) : null; }
    @Override public GregTechMetaBindings.Binding bindRequiredEntry(Object prototype, GregTechMetaBindings.Binding operation) {
        return operation instanceof GregTechResearchAspectBinding && ((GregTechResearchAspectBinding) operation).prototype == prototype
            ? operation : bindEntry(prototype);
    }
    private GregTechResearchAspectFacts.SourceFacts source(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        if (definition == null || definition.prototype() != prototype
            || definition.profiles.binding(ID) != this && definition.profiles.requiredBinding(ID) != this)
            throw GregTechResearchAspectFacts.gap("固定用途变化");
        if (source == null) {
            if (sourceFailure == null) throw GregTechResearchAspectFacts.gap("来源事实尚未绑定");
            throw GregTechAbi.expectedGap("研究完成器 来源事实不可用", sourceFailure);
        }
        source.require(definition, meta); return source;
    }
    private GregTechResearchAspectFacts.OperationFacts operations(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        source(definition, meta);
        if (operations == null) {
            if (operationFailure == null) throw GregTechResearchAspectFacts.gap("操作事实尚未绑定");
            throw GregTechAbi.expectedGap("研究完成器 现场保护不可用", operationFailure);
        }
        return operations;
    }
    @Override public boolean retainsSourceEvidence(String root) { return GregTechResearchAspectFacts.COST.equals(root) || GregTechResearchAspectFacts.ABSORBED.equals(root); }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        source(definition, meta);
        return -1; // 独立资源诊断不阻断普通两槽布局，库存仍由原 owner 捕获。
    }
    @Override public Optional<SemanticValue> captureObserved(ForgeGregTechMachines.Definition definition, SemanticValue observations) { return Optional.empty(); }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) { return null; }
    @Override public GregTechMetaBindings.ResourceCapture captureResourceResult(ForgeGregTechMachines.Definition definition, NBTTagCompound raw) throws IOException {
        // 必须先保完整原根，再做固定事实和可恢复资格诊断；ABI 缺口同样不能擦掉已获得的资源。
        SemanticValue resources = GregTechResearchAspectFacts.resource(raw);
        try { source(definition, null); GregTechResearchAspectFacts.requireZeroSource(raw); }
        catch (ForgeBlockContent.HostEncodingGap invalid) { return new GregTechMetaBindings.ResourceCapture(resources, invalid.getMessage()); }
        return new GregTechMetaBindings.ResourceCapture(resources, "");
    }
    @Override public SemanticValue captureLiveResources(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        return GregTechResearchAspectProfile.resources(club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt.project(source(definition, meta).snapshot(meta)));
    }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try { source(definition, null).requireTarget(state); return ""; }
        catch (IOException invalid) { return invalid.getMessage(); }
    }
    @Override public void requireResourceTarget(ForgeGregTechMachines.Definition definition, SemanticValue state, Object meta) throws IOException {
        GregTechResearchAspectFacts.SourceFacts fixed = source(definition, meta); fixed.requireTarget(state);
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
        if (!existing) { tag.setInteger(GregTechResearchAspectFacts.COST, 0); tag.setInteger(GregTechResearchAspectFacts.ABSORBED, 0); }
        // existing 不重放或清理现场aspect；配置能力不受资源开关控制。
    }
    @Override public void preflightResourceReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        source(definition, meta).requireTarget(state); operations(definition, meta).requireZero(meta);
    }
    @Override public void verifyResourceReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        preflightResourceReload(definition, state, tile, meta, role);
    }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue values) throws IOException { source(definition, meta); return null; }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException { source(definition, meta); }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException { source(definition, meta); }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {}
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException { throw GregTechResearchAspectFacts.gap("资源没有配置 writer"); }
    private static Object meta(TileEntity tile) throws IOException {
        if (tile == null) throw GregTechResearchAspectFacts.gap("载体缺席");
        try { return tile.getClass().getMethod("getMetaTileEntity").invoke(tile); }
        catch (ReflectiveOperationException failure) { throw new IOException("研究完成器 载体读取失败", ForgeGregTechMachines.cause(failure)); }
    }
}
