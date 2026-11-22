package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.math.BigInteger;
import java.util.Optional;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechNanoModuleProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 只承接额外能源与载体门禁；标准配置、库存与 ActionOutcome 沿原有 owner。 */
public final class GregTechNanoModuleBinding implements GregTechMetaBindings.Binding, GregTechMetaBindings.CarrierResourceGuard {
    private static final String ID = GregTechNanoModuleProfile.ID;
    private final Object prototype;
    private final GregTechNanoModuleFacts.SourceFacts source;
    private final GregTechNanoModuleFacts.OperationFacts operations;
    private final Throwable sourceFailure, operationFailure;
    public GregTechNanoModuleBinding() { prototype = null; source = null; operations = null; sourceFailure = operationFailure = null; }
    private GregTechNanoModuleBinding(Object prototype) {
        this.prototype = prototype;
        GregTechNanoModuleFacts.SourceFacts found = null; Throwable problem = null;
        try { found = new GregTechNanoModuleFacts.SourceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | LinkageError failure) { problem = GregTechAbi.expectedFailure(failure); }
        source = found; sourceFailure = problem;
        GregTechNanoModuleFacts.OperationFacts normal = null; problem = null;
        if (found != null) try { normal = new GregTechNanoModuleFacts.OperationFacts(found); }
        catch (ReflectiveOperationException | IOException | LinkageError failure) { problem = GregTechAbi.expectedFailure(failure); }
        operations = normal; operationFailure = problem;
    }
    @Override public boolean probe(Object prototype) { return GregTechNanoModuleFacts.descriptor(prototype) != null; }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return probe(prototype) ? new GregTechNanoModuleBinding(prototype) : null; }
    @Override public GregTechMetaBindings.Binding bindRequiredEntry(Object prototype, GregTechMetaBindings.Binding operation) {
        return operation instanceof GregTechNanoModuleBinding ? operation : bindEntry(prototype);
    }
    private GregTechNanoModuleFacts.SourceFacts source(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        if (definition == null || definition.prototype() != prototype
            || definition.profiles.binding(ID) != this && definition.profiles.requiredBinding(ID) != this)
            throw GregTechNanoModuleFacts.gap("固定用途变化");
        if (source == null) {
            if (sourceFailure == null) throw GregTechNanoModuleFacts.gap("来源事实尚未绑定");
            throw GregTechAbi.expectedGap("Nano 来源事实不可用", sourceFailure);
        }
        source.require(definition, meta); return source;
    }
    private GregTechNanoModuleFacts.OperationFacts operations(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        source(definition, meta);
        if (operations == null) {
            if (operationFailure == null) throw GregTechNanoModuleFacts.gap("现场操作事实尚未绑定");
            throw GregTechAbi.expectedGap("Nano 现场保护不可用", operationFailure);
        }
        return operations;
    }
    @Override public boolean retainsSourceEvidence(String root) {
        return root.equals("currentEU") || root.equals("bufferSize") || root.equals("availableEUt") || root.equals("connected")
            || root.equals("outputColor") || root.equals("machineTier") || root.startsWith("mOutputItem") || root.startsWith("mOutputFluid");
    }
    @Override public Optional<SemanticValue> captureObserved(ForgeGregTechMachines.Definition definition, SemanticValue observations) { return Optional.empty(); }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) { return null; }
    @Override public GregTechMetaBindings.ResourceCapture captureResourceResult(ForgeGregTechMachines.Definition definition, NBTTagCompound raw) throws IOException {
        GregTechNanoModuleFacts.SourceFacts fixed = source(definition, null);
        SemanticValue resources = SemanticValue.properties();
        try { resources = GregTechNanoModuleProfile.resources(fixed.sourceEnergy(raw)); }
        catch (ForgeBlockContent.HostEncodingGap invalid) { return new GregTechMetaBindings.ResourceCapture(resources, invalid.getMessage()); }
        try { fixed.requireSource(raw); }
        catch (ForgeBlockContent.HostEncodingGap invalid) { return new GregTechMetaBindings.ResourceCapture(resources, invalid.getMessage()); }
        return new GregTechMetaBindings.ResourceCapture(resources, "");
    }
    @Override public SemanticValue captureLiveResources(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        return GregTechNanoModuleProfile.resources(source(definition, meta).live(meta).toByteArray());
    }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try { source(definition, null).requireTarget(state); return ""; }
        catch (IOException invalid) { return invalid.getMessage(); }
    }
    @Override public void requireResourceTarget(ForgeGregTechMachines.Definition definition, SemanticValue state, Object meta) throws IOException {
        source(definition, meta).requireTarget(state);
    }
    @Override public void preflightCarrierRemoval(ForgeGregTechMachines.Definition definition, TileEntity tile) throws IOException {
        Object meta = meta(tile); operations(definition, meta).requireDetached(meta);
        // 普通 pending 根仍由 ForgeGregTechMachines.checkRemoval 的既有 owner 检查。
    }
    @Override public void prepareNewCarrier(ForgeGregTechMachines.Definition definition, TileEntity tile, EntityPlayer actor) throws IOException {
        Object meta = meta(tile); operations(definition, meta).requireDetached(meta);
    }
    @Override public void writeCarrierResources(ForgeGregTechMachines.Definition definition, SemanticValue state, NBTTagCompound tag, boolean existing) throws IOException {
        source(definition, null).requireTarget(state);
        operations(definition, null);
        if (existing) return; // 同载体不重放能源、容量或任何运行根。
        source.requireDetachedTarget(state);
        // 只有明确 new 载体在完整零能源来源核定后补原生构造默认；坏来源永远不会走到这里。
        tag.setByteArray("currentEU", BigInteger.ZERO.toByteArray());
        tag.setByteArray("bufferSize", BigInteger.ZERO.toByteArray());
        tag.setLong("availableEUt", 0L); tag.setBoolean("connected", false); tag.setByte("outputColor", (byte) -1);
        if (definition.id == 9504) tag.setInteger("machineTier", -1);
        else tag.removeTag("machineTier");
    }
    @Override public void preflightResourceReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        source(definition, meta).requireTarget(state);
        if (role != GregTechConfiguration.Role.EXISTING_LOAD) source.requireDetachedTarget(state);
        // 同 MTE 的标准直接配置不经过 load；重载会重建 Java 引用，首批仅接入空闲断连载体。
        operations(definition, meta).requireDetached(meta);
    }
    @Override public void verifyResourceReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        preflightResourceReload(definition, state, tile, meta, role);
    }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue values) throws IOException { source(definition, meta); return null; }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException { source(definition, meta); }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException { source(definition, meta); }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {}
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException { throw GregTechNanoModuleFacts.gap("资源没有配置 writer"); }
    private static Object meta(TileEntity tile) throws IOException {
        if (tile == null) throw GregTechNanoModuleFacts.gap("载体缺席");
        try { return tile.getClass().getMethod("getMetaTileEntity").invoke(tile); }
        catch (ReflectiveOperationException failure) { throw new IOException("Nano 载体读取失败", ForgeGregTechMachines.cause(failure)); }
    }
}
