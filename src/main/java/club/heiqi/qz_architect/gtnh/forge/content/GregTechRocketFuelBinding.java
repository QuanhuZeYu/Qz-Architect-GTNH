package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.Optional;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechRocketFuelProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 只承接已付燃料与历史速率证据及零态保护；标准配置、普通库存和材料回执沿既有 owner。 */
public final class GregTechRocketFuelBinding implements GregTechMetaBindings.Binding, GregTechMetaBindings.CarrierResourceGuard {
    private static final String ID = GregTechRocketFuelProfile.ID;
    private final Object prototype;
    private final GregTechRocketFuelFacts.SourceFacts source;
    private final GregTechRocketFuelFacts.OperationFacts operations;
    private final Throwable sourceFailure, operationFailure;
    public GregTechRocketFuelBinding() { prototype = null; source = null; operations = null; sourceFailure = operationFailure = null; }
    private GregTechRocketFuelBinding(Object prototype) {
        this.prototype = prototype;
        GregTechRocketFuelFacts.SourceFacts found = null; Throwable failure = null;
        try { found = new GregTechRocketFuelFacts.SourceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | LinkageError unavailable) { failure = GregTechAbi.expectedFailure(unavailable); }
        source = found; sourceFailure = failure;
        GregTechRocketFuelFacts.OperationFacts normal = null; failure = null;
        if (found != null) try { normal = new GregTechRocketFuelFacts.OperationFacts(found); }
        catch (ReflectiveOperationException | IOException | LinkageError unavailable) { failure = GregTechAbi.expectedFailure(unavailable); }
        operations = normal; operationFailure = failure;
    }
    @Override public boolean probe(Object prototype) { return GregTechRocketFuelFacts.matches(prototype); }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return probe(prototype) ? new GregTechRocketFuelBinding(prototype) : null; }
    @Override public GregTechMetaBindings.Binding bindRequiredEntry(Object prototype, GregTechMetaBindings.Binding operation) {
        return operation instanceof GregTechRocketFuelBinding && ((GregTechRocketFuelBinding) operation).prototype == prototype
            ? operation : bindEntry(prototype);
    }
    private GregTechRocketFuelFacts.SourceFacts source(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        if (definition == null || definition.prototype() != prototype
            || definition.profiles.binding(ID) != this && definition.profiles.requiredBinding(ID) != this)
            throw GregTechRocketFuelFacts.gap("固定用途变化");
        if (source == null) {
            if (sourceFailure == null) throw GregTechRocketFuelFacts.gap("来源事实尚未绑定");
            throw GregTechAbi.expectedGap("大型火箭引擎 来源事实不可用", sourceFailure);
        }
        source.require(definition, meta); return source;
    }
    private GregTechRocketFuelFacts.OperationFacts operations(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        source(definition, meta);
        if (operations == null) {
            if (operationFailure == null) throw GregTechRocketFuelFacts.gap("操作事实尚未绑定");
            throw GregTechAbi.expectedGap("大型火箭引擎 现场保护不可用", operationFailure);
        }
        return operations;
    }
    @Override public boolean retainsSourceEvidence(String root) { return GregTechRocketFuelFacts.TICKS.equals(root) || GregTechRocketFuelFacts.RATE.equals(root); }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        source(definition, meta);
        return -1; // 独立资源诊断不阻断普通两槽布局，库存仍由原 owner 捕获。
    }
    @Override public Optional<SemanticValue> captureObserved(ForgeGregTechMachines.Definition definition, SemanticValue observations) { return Optional.empty(); }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) { return null; }
    @Override public GregTechMetaBindings.ResourceCapture captureResourceResult(ForgeGregTechMachines.Definition definition, NBTTagCompound raw) throws IOException {
        // 必须先保完整原根，再做固定事实和可恢复资格诊断；ABI 缺口同样不能擦掉已获得的资源。
        SemanticValue resources = GregTechRocketFuelFacts.resource(raw);
        try { source(definition, null); GregTechRocketFuelFacts.requireZeroSource(raw); }
        catch (ForgeBlockContent.HostEncodingGap invalid) { return new GregTechMetaBindings.ResourceCapture(resources, invalid.getMessage()); }
        return new GregTechMetaBindings.ResourceCapture(resources, "");
    }
    @Override public SemanticValue captureLiveResources(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        return GregTechRocketFuelProfile.resources(club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt.project(source(definition, meta).snapshot(meta)));
    }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try { source(definition, null).requireTarget(state); return ""; }
        catch (IOException invalid) { return invalid.getMessage(); }
    }
    @Override public void requireResourceTarget(ForgeGregTechMachines.Definition definition, SemanticValue state, Object meta) throws IOException {
        GregTechRocketFuelFacts.SourceFacts fixed = source(definition, meta); fixed.requireTarget(state);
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
        if (!existing) { tag.setInteger(GregTechRocketFuelFacts.TICKS, 0); tag.setInteger(GregTechRocketFuelFacts.RATE, 0); }
        // existing 不重放或清理现场燃料与历史速率；配置能力不受资源开关控制。
    }
    @Override public void preflightResourceReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        source(definition, meta).requireTarget(state); operations(definition, meta).requireZero(meta);
    }
    @Override public void verifyResourceReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        preflightResourceReload(definition, state, tile, meta, role);
    }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue values) throws IOException { source(definition, meta).requireZeroLive(meta); return null; }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException { source(definition, meta); }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException { source(definition, meta); }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {}
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException { throw GregTechRocketFuelFacts.gap("资源没有配置 writer"); }
    private static Object meta(TileEntity tile) throws IOException {
        if (tile == null) throw GregTechRocketFuelFacts.gap("载体缺席");
        try { return tile.getClass().getMethod("getMetaTileEntity").invoke(tile); }
        catch (ReflectiveOperationException failure) { throw new IOException("大型火箭引擎 载体读取失败", ForgeGregTechMachines.cause(failure)); }
    }
}
