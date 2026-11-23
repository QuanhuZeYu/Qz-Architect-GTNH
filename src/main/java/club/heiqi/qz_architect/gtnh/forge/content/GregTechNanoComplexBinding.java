package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Optional;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechNanoComplexProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 配置只走正常 setter；已付缓冲由独立 ResourceBinding 持有。 */
public final class GregTechNanoComplexBinding implements GregTechMetaBindings.Binding {
    private static final String ID = GregTechNanoComplexProfile.ID;
    private static final GregTechConfiguration.Declaration CONFIGURATION = new GregTechConfiguration.Declaration(
        Collections.singleton(ID), Collections.emptySet(), true, EnumSet.allOf(GregTechConfiguration.Role.class));
    private final Sources fixed;
    private final GregTechNanoComplexFacts.Operations operations;
    private final Throwable operationFailure;
    public GregTechNanoComplexBinding() { fixed = new Sources(null); operations = null; operationFailure = null; }
    private GregTechNanoComplexBinding(Object prototype) {
        fixed = new Sources(prototype); GregTechNanoComplexFacts.Operations found = null; Throwable failure = null;
        if (fixed.source != null) try { found = new GregTechNanoComplexFacts.Operations(fixed.source); }
        catch (ReflectiveOperationException | IOException | LinkageError unavailable) { failure = GregTechAbi.expectedFailure(unavailable); }
        operations = found; operationFailure = failure;
    }
    @Override public boolean probe(Object prototype) { return GregTechNanoComplexFacts.matches(prototype); }
    @Override public boolean requiredFor(Object prototype) { return probe(prototype); }
    @Override public boolean requiresConfiguration() { return true; }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return probe(prototype) ? new GregTechNanoComplexBinding(prototype) : null; }
    @Override public GregTechMetaBindings.Binding bindRequiredEntry(Object prototype, GregTechMetaBindings.Binding operation) {
        return operation instanceof GregTechNanoComplexBinding && ((GregTechNanoComplexBinding) operation).fixed.prototype == prototype ? operation : bindEntry(prototype);
    }
    @Override public GregTechConfiguration.Declaration configurationDeclaration() { return CONFIGURATION; }
    private GregTechNanoComplexFacts.SourceFacts source(ForgeGregTechMachines.Definition definition, Object meta) throws IOException { return fixed.require(definition, meta, ID, this); }
    private GregTechNanoComplexFacts.Operations normal(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        source(definition, meta);
        if (operations == null) { if (operationFailure == null) throw GregTechNanoComplexFacts.gap("正常配置尚未绑定"); throw GregTechAbi.expectedGap("Nano 主控正常配置不可用", operationFailure); }
        return operations;
    }
    @Override public boolean retainsSourceEvidence(String root) { return "matrixPortion".equals(root) || "allModuleToggle".equals(root); }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) throws IOException { return source(definition, null).capture(raw); }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue value) throws IOException { return source(definition, meta).configuration(meta); }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try { source(definition, null); GregTechNanoComplexFacts.targetValues(GregTechMetaProfiles.values(state, ID)); return ""; }
        catch (IOException invalid) { return invalid.getMessage(); }
    }
    @Override public boolean supportsCreativeDirectConfiguration(ForgeGregTechMachines.Definition definition) { return true; }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException { normal(definition, meta).preflight(meta, value); }
    @Override public void preflightActor(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta, EntityPlayer actor) throws IOException {
        preflight(definition, value, meta);
        if (meta == null) GregTechActors.require(actor == null ? null : actor.worldObj, actor);
        else if (!value.equals(fixed.source.configuration(meta))) GregTechActors.require(fixed.source.carrier.live(meta, GregTechNanoComplexFacts.NATIVE_ID, definition.baseType, false, "Nano 主控配置").getWorldObj(), actor);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException { apply(definition, value, meta, null); }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta, EntityPlayer actor) throws IOException { preflight(definition, value, meta); normal(definition, meta).apply(meta, value, actor, definition.baseType); }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {}
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        preflight(definition, value, null); tag.setInteger("matrixPortion", 25); tag.setBoolean("allModuleToggle", true);
    }
    @Override public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException { preflight(definition, value, null); }
    @Override public void preflightReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException { preflight(definition, GregTechMetaProfiles.values(state, ID), meta); }
    @Override public void verifyReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        SemanticValue value = GregTechMetaProfiles.values(state, ID); preflight(definition, value, meta);
        if (!value.equals(fixed.source.configuration(meta))) throw new IOException("Nano 主控配置重载回证不符");
    }
    /** 资源角色独立于可替换配置；公开资源声明不授予私有缓冲写入权。 */
    public static final class ResourceBinding implements GregTechMetaBindings.Binding, GregTechMetaBindings.CarrierResourceGuard {
        private static final String ID = GregTechNanoComplexProfile.Resources.ID;
        private final Sources fixed;
        private final GregTechNanoComplexFacts.ResourceOperations operations;
        private final Throwable operationFailure;
        public ResourceBinding() { fixed = new Sources(null); operations = null; operationFailure = null; }
        private ResourceBinding(Object prototype) {
            fixed = new Sources(prototype); GregTechNanoComplexFacts.ResourceOperations found = null; Throwable failure = null;
            if (fixed.source != null) try { found = new GregTechNanoComplexFacts.ResourceOperations(fixed.source); }
            catch (ReflectiveOperationException | IOException | LinkageError unavailable) { failure = GregTechAbi.expectedFailure(unavailable); }
            operations = found; operationFailure = failure;
        }
        @Override public boolean probe(Object prototype) { return GregTechNanoComplexFacts.matches(prototype); }
        @Override public boolean requiredFor(Object prototype) { return probe(prototype); }
        @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return probe(prototype) ? new ResourceBinding(prototype) : null; }
        @Override public GregTechMetaBindings.Binding bindRequiredEntry(Object prototype, GregTechMetaBindings.Binding operation) {
            return operation instanceof ResourceBinding && ((ResourceBinding) operation).fixed.prototype == prototype ? operation : bindEntry(prototype);
        }
        private GregTechNanoComplexFacts.SourceFacts source(ForgeGregTechMachines.Definition definition, Object meta) throws IOException { return fixed.require(definition, meta, ID, this); }
        private GregTechNanoComplexFacts.ResourceOperations normal(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
            source(definition, meta);
            if (operations == null) { if (operationFailure == null) throw GregTechNanoComplexFacts.gap("资源操作尚未绑定"); throw GregTechAbi.expectedGap("Nano 主控资源操作不可用", operationFailure); }
            return operations;
        }
        @Override public boolean retainsSourceEvidence(String root) { return GregTechNanoComplexProfile.Resources.ROOTS.contains(root) || "euBufferMax".equals(root) || root.startsWith("mOutputItem") || root.startsWith("mOutputFluid"); }
        @Override public Optional<SemanticValue> captureObserved(ForgeGregTechMachines.Definition definition, SemanticValue observed) { return Optional.empty(); }
        @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) { return null; }
        @Override public GregTechMetaBindings.ResourceCapture captureResourceResult(ForgeGregTechMachines.Definition definition, NBTTagCompound raw) throws IOException {
            SemanticValue resources = GregTechNanoComplexFacts.rawResources(raw);
            try { source(definition, null).requireEmpty(raw); return new GregTechMetaBindings.ResourceCapture(resources, ""); }
            catch (ForgeBlockContent.HostEncodingGap invalid) { return new GregTechMetaBindings.ResourceCapture(resources, invalid.getMessage()); }
        }
        @Override public SemanticValue captureLiveResources(ForgeGregTechMachines.Definition definition, Object meta) throws IOException { GregTechNanoComplexFacts.SourceFacts source = source(definition, meta); return source.resource(source.saved(meta)); }
        @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
            try { source(definition, null).requireTarget(state); return ""; } catch (IOException invalid) { return invalid.getMessage(); }
        }
        @Override public void requireResourceTarget(ForgeGregTechMachines.Definition definition, SemanticValue state, Object meta) throws IOException { source(definition, meta).requireTarget(state); }
        @Override public void preflightCarrierRemoval(ForgeGregTechMachines.Definition definition, TileEntity tile) throws IOException { Object meta = GregTechNanoComplexFacts.meta(tile); normal(definition, meta).empty(meta); }
        @Override public void prepareNewCarrier(ForgeGregTechMachines.Definition definition, TileEntity tile, EntityPlayer actor) throws IOException { Object meta = GregTechNanoComplexFacts.meta(tile); normal(definition, meta).empty(meta); }
        @Override public void writeCarrierResources(ForgeGregTechMachines.Definition definition, SemanticValue state, NBTTagCompound tag, boolean existing) throws IOException {
            source(definition, null).requireTarget(state); normal(definition, null);
            if (existing) return;
            tag.setTag("history", new net.minecraft.nbt.NBTTagList()); tag.removeTag("currentBlock");
            tag.setLong("euBuffer", 0L); tag.setLong("euBufferMax", 0L);
        }
        @Override public void preflightResourceReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException { source(definition, meta).requireTarget(state); normal(definition, meta).empty(meta); }
        @Override public void verifyResourceReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException { preflightResourceReload(definition, state, tile, meta, role); }
        @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException { source(definition, meta); }
        @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException { source(definition, meta); }
        @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {}
        @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException { throw GregTechNanoComplexFacts.gap("资源没有配置 writer"); }
    }
    private static final class Sources {
        final Object prototype; final GregTechNanoComplexFacts.SourceFacts source; final Throwable failure;
        Sources(Object prototype) {
            this.prototype = prototype; GregTechNanoComplexFacts.SourceFacts found = null; Throwable problem = null;
            if (prototype != null) try { found = new GregTechNanoComplexFacts.SourceFacts(prototype); }
            catch (ReflectiveOperationException | IOException | LinkageError unavailable) { problem = GregTechAbi.expectedFailure(unavailable); }
            source = found; failure = problem;
        }
        GregTechNanoComplexFacts.SourceFacts require(ForgeGregTechMachines.Definition definition, Object meta, String id, GregTechMetaBindings.Binding owner) throws IOException {
            if (definition == null || definition.prototype() != prototype || definition.profiles.binding(id) != owner && definition.profiles.requiredBinding(id) != owner) throw GregTechNanoComplexFacts.gap("固定来源用途变化");
            if (source == null) { if (failure == null) throw GregTechNanoComplexFacts.gap("来源尚未绑定"); throw GregTechAbi.expectedGap("Nano 主控来源不可用", failure); }
            source.require(definition, meta); return source;
        }
    }
}
