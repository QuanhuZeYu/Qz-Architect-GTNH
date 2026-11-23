package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.Optional;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDecayWarehouseResourceProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 只承接分数余额与已接收FIFO证据及零态保护；标准配置、普通库存和材料回执沿既有 owner。 */
public final class GregTechDecayWarehouseResourceBinding implements GregTechMetaBindings.Binding, GregTechMetaBindings.CarrierResourceGuard {
    private static final String ID = GregTechDecayWarehouseResourceProfile.ID;
    private final Object prototype;
    private final GregTechDecayWarehouseResourceFacts.SourceFacts source;
    private final GregTechDecayWarehouseResourceFacts.OperationFacts operations;
    private final Throwable sourceFailure, operationFailure;
    public GregTechDecayWarehouseResourceBinding() { prototype = null; source = null; operations = null; sourceFailure = operationFailure = null; }
    private GregTechDecayWarehouseResourceBinding(Object prototype) {
        this.prototype = prototype;
        GregTechDecayWarehouseResourceFacts.SourceFacts found = null; Throwable failure = null;
        try { found = new GregTechDecayWarehouseResourceFacts.SourceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | LinkageError unavailable) { failure = GregTechAbi.expectedFailure(unavailable); }
        source = found; sourceFailure = failure;
        GregTechDecayWarehouseResourceFacts.OperationFacts normal = null; failure = null;
        if (found != null) try { normal = new GregTechDecayWarehouseResourceFacts.OperationFacts(found); }
        catch (ReflectiveOperationException | IOException | LinkageError unavailable) { failure = GregTechAbi.expectedFailure(unavailable); }
        operations = normal; operationFailure = failure;
    }
    @Override public boolean probe(Object prototype) { return GregTechDecayWarehouseResourceFacts.matches(prototype); }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return probe(prototype) ? new GregTechDecayWarehouseResourceBinding(prototype) : null; }
    @Override public GregTechMetaBindings.Binding bindRequiredEntry(Object prototype, GregTechMetaBindings.Binding operation) {
        return operation instanceof GregTechDecayWarehouseResourceBinding && ((GregTechDecayWarehouseResourceBinding) operation).prototype == prototype
            ? operation : bindEntry(prototype);
    }
    private GregTechDecayWarehouseResourceFacts.SourceFacts source(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        if (definition == null || definition.prototype() != prototype
            || definition.profiles.binding(ID) != this && definition.profiles.requiredBinding(ID) != this)
            throw GregTechDecayWarehouseResourceFacts.gap("固定用途变化");
        if (source == null) {
            if (sourceFailure == null) throw GregTechDecayWarehouseResourceFacts.gap("来源事实尚未绑定");
            throw GregTechAbi.expectedGap("衰变仓 来源事实不可用", sourceFailure);
        }
        source.require(definition, meta); return source;
    }
    private GregTechDecayWarehouseResourceFacts.OperationFacts operations(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        source(definition, meta);
        if (operations == null) {
            if (operationFailure == null) throw GregTechDecayWarehouseResourceFacts.gap("操作事实尚未绑定");
            throw GregTechAbi.expectedGap("衰变仓 现场保护不可用", operationFailure);
        }
        return operations;
    }
    @Override public boolean retainsSourceEvidence(String root) { return GregTechDecayWarehouseResourceProfile.INSTANCE.resourceSourceFields().contains(root); }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        source(definition, meta);
        return -1; // 独立资源诊断不阻断普通两槽布局，库存仍由原 owner 捕获。
    }
    @Override public Optional<SemanticValue> captureObserved(ForgeGregTechMachines.Definition definition, SemanticValue observations) { return Optional.empty(); }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) { return null; }
    @Override public GregTechMetaBindings.ResourceCapture captureResourceResult(ForgeGregTechMachines.Definition definition, NBTTagCompound raw) throws IOException {
        // 必须先保完整原根，再做固定事实和可恢复资格诊断；ABI 缺口同样不能擦掉已获得的资源。
        SemanticValue resources = GregTechDecayWarehouseResourceFacts.resource(raw);
        try { source(definition, null); GregTechDecayWarehouseResourceFacts.requireZeroSource(raw); }
        catch (ForgeBlockContent.HostEncodingGap invalid) { return new GregTechMetaBindings.ResourceCapture(resources, invalid.getMessage()); }
        return new GregTechMetaBindings.ResourceCapture(resources, "");
    }
    @Override public SemanticValue captureLiveResources(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        return GregTechDecayWarehouseResourceFacts.resource(source(definition, meta).snapshot(meta));
    }
    @Override public GregTechMetaBindings.ResourceCapture captureLiveResourceResult(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        NBTTagCompound raw = source(definition, meta).snapshot(meta);
        SemanticValue resources = GregTechDecayWarehouseResourceFacts.resource(raw);
        try { GregTechDecayWarehouseResourceFacts.requireZeroSource(raw); }
        catch (ForgeBlockContent.HostEncodingGap invalid) { return new GregTechMetaBindings.ResourceCapture(resources, invalid.getMessage()); }
        return new GregTechMetaBindings.ResourceCapture(resources, "");
    }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try { source(definition, null).requireTarget(state); return ""; }
        catch (IOException invalid) { return invalid.getMessage(); }
    }
    @Override public void requireResourceTarget(ForgeGregTechMachines.Definition definition, SemanticValue state, Object meta) throws IOException {
        GregTechDecayWarehouseResourceFacts.SourceFacts fixed = source(definition, meta); fixed.requireTarget(state);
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
        if (!existing) {
            net.minecraft.nbt.NBTTagCompound amounts = club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt.compound(
                club.heiqi.qz_architect.core.content.SemanticFields.get(club.heiqi.qz_architect.core.content.SemanticFields.get(state, "resources"), GregTechDecayWarehouseResourceProfile.BALANCE));
            tag.setTag("storedIsotope", amounts.getTag("storedIsotope").copy());
            tag.setTag("storedProduct", amounts.getTag("storedProduct").copy());
            tag.setTag("pendingInputs", new net.minecraft.nbt.NBTTagList());
        }
        // existing 不重放或清理现场分数余额与FIFO；配置能力不受资源开关控制。
    }
    @Override public void preflightResourceReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        if (role == GregTechConfiguration.Role.EXISTING_LOAD) throw GregTechDecayWarehouseResourceFacts.gap("原生load会addAll FIFO，同机配置不得重载整NBT");
        source(definition, meta).requireTarget(state); operations(definition, meta).requireZero(meta);
    }
    @Override public void verifyResourceReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        preflightResourceReload(definition, state, tile, meta, role);
    }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue values) throws IOException { source(definition, meta); return null; }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException { source(definition, meta); }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException { source(definition, meta); }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {}
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException { throw GregTechDecayWarehouseResourceFacts.gap("资源没有配置 writer"); }
    private static Object meta(TileEntity tile) throws IOException {
        if (tile == null) throw GregTechDecayWarehouseResourceFacts.gap("载体缺席");
        try { return tile.getClass().getMethod("getMetaTileEntity").invoke(tile); }
        catch (ReflectiveOperationException failure) { throw new IOException("衰变仓 载体读取失败", ForgeGregTechMachines.cause(failure)); }
    }
}
