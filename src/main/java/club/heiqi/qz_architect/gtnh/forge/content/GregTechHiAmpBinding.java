package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHiAmpProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;

/** 同用途HiAmp来源、正常工具、零槽与能源模式共同闭包。 */
public final class GregTechHiAmpBinding implements GregTechMetaBindings.Binding {
    public static final String TYPE = GregTechHiAmpCodec.TYPE;
    private final Object prototype;
    private final GregTechHiAmpCodec.SourceFacts source;
    private final GregTechHiAmpCodec.OperationFacts operations;
    private final String sourceProblem, operationProblem;
    public GregTechHiAmpBinding() { prototype = null; source = null; operations = null; sourceProblem = operationProblem = "高安培Transformer尚未绑定原型"; }
    private GregTechHiAmpBinding(Object prototype) {
        this.prototype = prototype; GregTechHiAmpCodec.SourceFacts fixed = null; String problem = "";
        try { fixed = new GregTechHiAmpCodec.SourceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError failure) { problem = "高安培Transformer来源不可用：" + GregTechAbi.expectedFailure(failure); }
        source = fixed; sourceProblem = problem; GregTechHiAmpCodec.OperationFacts normal = null;
        if (fixed != null) try { normal = new GregTechHiAmpCodec.OperationFacts(fixed); }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError failure) { problem = "高安培Transformer正常工具不可用：" + GregTechAbi.expectedFailure(failure); }
        operations = normal; operationProblem = problem;
    }
    public static boolean supported(Object prototype) { return prototype != null && TYPE.equals(prototype.getClass().getName()); }
    @Override public boolean probe(Object prototype) { return supported(prototype); }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return supported(prototype) ? new GregTechHiAmpBinding(prototype) : null; }
    GregTechHiAmpCodec.SourceFacts energyFacts() throws IOException { if (source == null) throw GregTechHiAmpCodec.gap(sourceProblem); source.shape(prototype); return source; }
    private GregTechHiAmpCodec.SourceFacts source(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechHiAmpCodec.SourceFacts fixed = energyFacts(); fixed.definition(definition);
        if (definition.profiles.binding(GregTechHiAmpProfile.ID) != this) throw GregTechHiAmpCodec.gap("高安培Transformer缺同用途所属binding"); return fixed;
    }
    private GregTechHiAmpCodec.OperationFacts normal(ForgeGregTechMachines.Definition definition) throws IOException {
        source(definition); if (operations == null) throw GregTechHiAmpCodec.gap(operationProblem); return operations;
    }
    public static int requireAppearance(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechMetaBindings.Binding binding = definition == null ? null : definition.profiles.binding(GregTechHiAmpProfile.ID);
        if (!(binding instanceof GregTechHiAmpBinding)) throw GregTechHiAmpCodec.gap("高安培Transformer外观缺固定binding");
        return ((GregTechHiAmpBinding) binding).source(definition).tier;
    }
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) { return definition != null && definition.prototype() == prototype && definition.profiles.binding(GregTechHiAmpProfile.ID) == this; }
    @Override public GregTechConfiguration.Declaration configurationDeclaration() {
        return new GregTechConfiguration.Declaration(java.util.Collections.singleton(GregTechHiAmpProfile.ID),
            java.util.Arrays.asList("facing", "color", "work_allowed"), true, java.util.EnumSet.allOf(GregTechConfiguration.Role.class));
    }
    @Override public void preflightReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        String problem = localConfigurationProblem(definition, state);
        if (!problem.isEmpty()) throw GregTechHiAmpCodec.gap(problem);
        definition.energyStore.require(state);
        if (meta != null) {
            if (role == GregTechConfiguration.Role.EXISTING_LOAD) {
                definition.modeFacts.verifyRuntime(meta, null, null);
                definition.energyStore.raw(tile);
            } else definition.modeFacts.preflightCandidate(meta, tile);
        }
    }
    @Override public void verifyReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        source(definition).shape(meta);
        definition.modeFacts.verifyState(meta, state);
    }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try { normal(definition); if (definition.energyStore == null || definition.modeFacts == null) return "高安培Transformer缺固定能源模式与Store";
            if (!definition.profiles.machineConfiguration().available()) return "高安培Transformer缺共同机器配置";
            return GregTechHiAmpProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechHiAmpProfile.ID), state);
        } catch (IOException failure) { return failure.getMessage(); }
    }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException { source(definition).shape(meta == null ? prototype : meta); return 0; }
    @Override public ForgeInventoryConstruction.Access localInventory(final ForgeGregTechMachines.Definition definition, SemanticValue state, final TileEntity tile, final Object meta) throws IOException {
        final GregTechHiAmpCodec.SourceFacts fixed = source(definition);
        return fixed.layout.access(() -> { source(definition).shape(meta);
            if (fixed.carrier.present(meta, fixed.registry.id, fixed.metadata, false, "高安培Transformer") != tile) throw GregTechHiAmpCodec.gap("高安培Transformer零槽视图不是目标载体");
        }, "高安培Transformer");
    }
    @Override public boolean localFluidSource(ForgeGregTechMachines.Definition definition, String root) { return false; }
    @Override public SemanticValue captureResources(ForgeGregTechMachines.Definition definition, NBTTagCompound raw) throws IOException { source(definition).resources(raw); return SemanticValue.properties(); }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) throws IOException { return source(definition).source(raw, slots); }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue values) throws IOException { return source(definition).configuration(meta); }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        GregTechHiAmpCodec.checked(value); source(definition).shape(meta == null ? prototype : meta);
        if (definition.energyStore == null || definition.modeFacts == null) throw GregTechHiAmpCodec.gap("高安培Transformer缺固定能源模式与Store");
        if (meta != null) definition.modeFacts.verifyRuntime(meta, null, null);
    }
    @Override public void preflightActor(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta, EntityPlayer actor) throws IOException {
        preflight(definition, value, meta); GregTechHiAmpCodec.OperationFacts normal = normal(definition);
        SemanticValue current = meta == null ? GregTechHiAmpProfile.values(false) : source.configuration(meta);
        if (actor != null || !value.equals(current)) normal.requireActor(meta, actor);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException { apply(definition, value, meta, null); }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta, EntityPlayer actor) throws IOException {
        preflight(definition, value, meta); normal(definition).apply(meta, value, actor); definition.modeFacts.verifyRuntime(meta, value, null);
    }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {}
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        preflight(definition, value, null);
        // fresh载体只补构造默认；目标半倍率由live真人工具切换，原位根和raw资源保持现场。
        if (!tag.hasKey("mHalfMode")) tag.setBoolean("mHalfMode", false);
    }
    @Override public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException { preflight(definition, value, null); }
}
