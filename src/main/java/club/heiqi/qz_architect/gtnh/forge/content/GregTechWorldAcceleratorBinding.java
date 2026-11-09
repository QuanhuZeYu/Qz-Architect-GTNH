package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechWorldAcceleratorProfile;

/** 固定八型号所属能力；来源缺口与正常工具缺口分开报告。 */
public final class GregTechWorldAcceleratorBinding implements GregTechMetaBindings.Binding {
    public static final String TYPE = GregTechWorldAcceleratorCodec.TYPE;
    private final Object prototype;
    private final GregTechWorldAcceleratorCodec.SourceFacts source;
    private final GregTechWorldAcceleratorCodec.OperationFacts operations;
    private final String sourceProblem, operationProblem;
    public GregTechWorldAcceleratorBinding() {
        prototype = null; source = null; operations = null; sourceProblem = operationProblem = "世界加速器尚未绑定固定原型";
    }
    private GregTechWorldAcceleratorBinding(Object prototype) {
        this.prototype = prototype; GregTechWorldAcceleratorCodec.SourceFacts captured = null; String failed = "";
        try { captured = new GregTechWorldAcceleratorCodec.SourceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError unavailable) { failed = "世界加速器来源事实不可用：" + ForgeGregTechMachines.cause(unavailable); }
        source = captured; sourceProblem = failed; GregTechWorldAcceleratorCodec.OperationFacts normal = null; String normalFailed = failed;
        if (captured != null) try { normal = new GregTechWorldAcceleratorCodec.OperationFacts(captured); normalFailed = ""; }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError unavailable) { normalFailed = "世界加速器正常工具事实不可用：" + ForgeGregTechMachines.cause(unavailable); }
        operations = normal; operationProblem = normalFailed;
    }
    public static boolean supported(Object prototype) { return prototype != null && TYPE.equals(prototype.getClass().getName()); }
    public boolean probe(Object prototype) { return supported(prototype); }
    public GregTechMetaBindings.Binding bindEntry(Object prototype) { return supported(prototype) ? new GregTechWorldAcceleratorBinding(prototype) : null; }
    private GregTechWorldAcceleratorCodec.SourceFacts source(ForgeGregTechMachines.Definition definition) throws IOException {
        if (source == null) throw GregTechWorldAcceleratorCodec.gap(sourceProblem);
        source.definition(definition);
        if (definition.profiles.binding(GregTechWorldAcceleratorProfile.ID) != this) throw GregTechWorldAcceleratorCodec.gap("世界加速器缺少同用途固定所属binding");
        return source;
    }
    private GregTechWorldAcceleratorCodec.OperationFacts normal(ForgeGregTechMachines.Definition definition) throws IOException {
        source(definition); if (operations == null) throw GregTechWorldAcceleratorCodec.gap(operationProblem); return operations;
    }
    private static GregTechWorldAcceleratorBinding bound(ForgeGregTechMachines.Definition definition) throws IOException {
        if (definition == null) throw GregTechWorldAcceleratorCodec.gap("世界加速器缺少固定用途");
        GregTechMetaBindings.Binding binding = definition.profiles.binding(GregTechWorldAcceleratorProfile.ID);
        if (!(binding instanceof GregTechWorldAcceleratorBinding)) throw GregTechWorldAcceleratorCodec.gap("世界加速器缺少所属binding");
        return (GregTechWorldAcceleratorBinding) binding;
    }
    /** 外观只消费来源身份，不以正常工具ABI作为创造恢复门禁。 */
    public static int requireAppearance(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechWorldAcceleratorBinding own = bound(definition); GregTechWorldAcceleratorCodec.SourceFacts fixed = own.source(definition); fixed.shape(own.prototype); return fixed.level;
    }
    public static String requiredProfiles(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        if (definition == null || !supported(definition.prototype())) return "";
        try {
            GregTechWorldAcceleratorBinding own = bound(definition); own.normal(definition).shape(own.prototype);
            if (definition.energyStore == null) return "世界加速器缺少固定EU Store";
            if (!definition.profiles.machineConfiguration().available()) return "世界加速器缺少固定共同机器配置能力";
            return GregTechWorldAcceleratorProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechWorldAcceleratorProfile.ID), state);
        } catch (IOException unavailable) { return unavailable.getMessage(); }
    }
    public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) {
        return definition != null && definition.prototype() == prototype && definition.profiles.binding(GregTechWorldAcceleratorProfile.ID) == this;
    }
    public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) { return requiredProfiles(definition, state); }
    public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        GregTechWorldAcceleratorCodec.SourceFacts fixed = source(definition); fixed.shape(meta == null ? prototype : meta); return 0;
    }
    /** 来源零槽视图只依赖source；每次访问重核固定用途、布局与目标载体，不以正常操作ABI作为读取门禁。 */
    @Override public boolean requiresConfiguration() { return true; }
    @Override public ForgeInventoryConstruction.Access localInventory(final ForgeGregTechMachines.Definition definition, SemanticValue state, final TileEntity tile, final Object meta) throws IOException {
        final GregTechWorldAcceleratorCodec.SourceFacts fixed = source(definition);
        return fixed.layout.access(() -> {
            source(definition).shape(meta);
            if (fixed.carrier.present(meta, fixed.registry.id, fixed.metadata, true, "世界加速器") != tile)
                throw GregTechWorldAcceleratorCodec.gap("世界加速器零槽视图不是目标载体");
        }, "世界加速器");
    }
    public boolean localFluidSource(ForgeGregTechMachines.Definition definition, String root) { return false; }
    public SemanticValue captureResources(ForgeGregTechMachines.Definition definition, NBTTagCompound raw) throws IOException {
        source(definition).resources(raw); return SemanticValue.properties();
    }
    public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) throws IOException { return source(definition).source(raw, slots); }
    public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue values) throws IOException { return source(definition).configuration(meta); }
    public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        GregTechWorldAcceleratorCodec.OperationFacts fixed = normal(definition);
        if (definition.energyStore == null) throw GregTechWorldAcceleratorCodec.gap("世界加速器缺少固定EU Store");
        GregTechWorldAcceleratorCodec.checked(value, source.level); fixed.shape(meta == null ? prototype : meta);
    }
    public void preflightActor(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta, EntityPlayer actor) throws IOException {
        preflight(definition, value, meta); GregTechWorldAcceleratorCodec.OperationFacts fixed = normal(definition);
        SemanticValue current = meta == null ? GregTechWorldAcceleratorProfile.values(1, source.level, source.level) : fixed.configuration(meta);
        if (actor != null || !value.equals(current)) fixed.requireActor(meta, actor);
    }
    public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException { apply(definition, value, meta, null); }
    public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta, EntityPlayer actor) throws IOException {
        preflight(definition, value, meta); normal(definition).apply(meta, value, actor);
    }
    public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {}
    public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        preflight(definition, value, null);
        // fresh只补正常构造缺省；目标在原生load后由apply工具到达。
        if (!tag.hasKey("mAccelMode")) tag.setByte("mAccelMode", (byte) 1);
        if (!tag.hasKey("mSpeed")) tag.setByte("mSpeed", (byte) source.level);
        if (!tag.hasKey("mRadius")) tag.setByte("mRadius", (byte) source.level);
    }
    public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException { preflight(definition, value, null); }
}
