package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechPollutionDetectorProfile;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;

/** 每次用途固定原型与失败状态；最小外观来源独立于NBT更新、零槽及施工操作事实。 */
public final class GregTechPollutionDetectorBinding implements GregTechMetaBindings.Binding {
    public static final String TYPE = GregTechPollutionDetectorCodec.TYPE;
    private final Object prototype;
    private final GregTechSensorBindingBase.Source source;
    private final GregTechPollutionDetectorCodec.Facts facts;
    private final IOException sourceProblem, operationProblem;
    public GregTechPollutionDetectorBinding() {
        prototype = null; source = null; facts = null;
        sourceProblem = operationProblem = GregTechPollutionDetectorCodec.gap("尚未绑定固定原型");
    }
    private GregTechPollutionDetectorBinding(Object prototype) {
        this.prototype = prototype; GregTechSensorBindingBase.Source origin = null; IOException problem = null;
        try { origin = GregTechPollutionDetectorCodec.source(prototype); }
        catch (ReflectiveOperationException | IOException | LinkageError unavailable) { problem = GregTechAbi.expectedGap("污染探测器最小来源不可用", unavailable); }
        source = origin; sourceProblem = problem;
        GregTechPollutionDetectorCodec.Facts operations = null;
        if (origin != null) try { operations = new GregTechPollutionDetectorCodec.Facts(origin); }
        catch (ReflectiveOperationException | IOException | LinkageError unavailable) { problem = GregTechAbi.expectedGap("污染探测器固定操作事实不可用", unavailable); }
        facts = operations; operationProblem = problem;
    }
    public static boolean supported(Object prototype) { return prototype != null && TYPE.equals(prototype.getClass().getName()); }
    @Override public boolean probe(Object prototype) { return supported(prototype); }
    @Override public boolean requiresConfiguration() { return true; }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) {
        return !supported(prototype) ? null : this.prototype == prototype ? this : new GregTechPollutionDetectorBinding(prototype);
    }
    private boolean bound(ForgeGregTechMachines.Definition definition) {
        return definition != null && definition.prototype() == prototype && supported(prototype)
            && definition.profiles.binding(GregTechPollutionDetectorProfile.ID) == this;
    }
    private static GregTechPollutionDetectorBinding binding(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechMetaBindings.Binding binding = definition == null ? null : definition.profiles.binding(GregTechPollutionDetectorProfile.ID);
        if (!(binding instanceof GregTechPollutionDetectorBinding)) throw GregTechPollutionDetectorCodec.gap("缺少所属固定Binding");
        return (GregTechPollutionDetectorBinding) binding;
    }
    private GregTechSensorBindingBase.Source source(ForgeGregTechMachines.Definition definition) throws IOException {
        if (!bound(definition)) throw GregTechPollutionDetectorCodec.gap("不属于本次固定Binding");
        if (source == null) throw sourceProblem;
        source.definition(definition); return source;
    }
    private GregTechPollutionDetectorCodec.Facts facts(ForgeGregTechMachines.Definition definition) throws IOException {
        source(definition); if (facts == null) throw operationProblem; facts.definition(definition); return facts;
    }
    public static boolean appearanceMatches(ForgeGregTechMachines.Definition definition) {
        return definition != null && !definition.pipe && definition.profiles.binding(GregTechPollutionDetectorProfile.ID) instanceof GregTechPollutionDetectorBinding;
    }
    public static GregTechSensorBindingBase.Source requireAppearance(ForgeGregTechMachines.Definition definition) throws IOException {
        return binding(definition).source(definition);
    }
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) { return bound(definition); }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try {
            GregTechPollutionDetectorBinding fixed = binding(definition); fixed.source(definition);
            return GregTechPollutionDetectorProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechPollutionDetectorProfile.ID), state);
        } catch (IOException unavailable) { GregTechAbi.expectedFailure(unavailable); return unavailable.getMessage(); }
    }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try {
            facts(definition);
            if (!definition.profiles.machineConfiguration().available()) return "污染探测器缺少共同机器配置";
            return GregTechPollutionDetectorProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechPollutionDetectorProfile.ID), state);
        } catch (IOException unavailable) { GregTechAbi.expectedFailure(unavailable); return unavailable.getMessage(); }
    }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        facts(definition).shape(meta == null ? prototype : meta, true); return 0;
    }
    @Override public ForgeInventoryConstruction.Access localInventory(final ForgeGregTechMachines.Definition definition, SemanticValue state,
        final TileEntity tile, final Object meta) throws IOException {
        final GregTechPollutionDetectorCodec.Facts fixed = facts(definition);
        return fixed.layout.access(() -> {
            facts(definition).shape(meta, true);
            if (fixed.carrier.present(meta, GregTechPollutionDetectorProfile.NATIVE_ID, fixed.layout.metadata, true, "污染探测器") != tile)
                throw GregTechPollutionDetectorCodec.gap("零槽视图不是目标载体");
        }, "污染探测器");
    }
    @Override public boolean localFluidSource(ForgeGregTechMachines.Definition definition, String root) { return false; }
    @Override public SemanticValue captureResources(ForgeGregTechMachines.Definition definition, NBTTagCompound raw) throws IOException {
        source(definition); GregTechPollutionDetectorCodec.resources(raw); return SemanticValue.properties();
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) throws IOException {
        source(definition); return GregTechPollutionDetectorCodec.capture(raw, slots);
    }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue values) throws IOException {
        return facts(definition).configuration(meta);
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        GregTechPollutionDetectorCodec.checked(value); facts(definition).shape(meta == null ? prototype : meta, true);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        preflight(definition, value, meta); facts(definition).apply(meta, value);
    }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {
        // 同TE保留污染观察；新载体由独立空tag开始，观察沿构造和load默认。
        tag.removeTag(GregTechPollutionDetectorCodec.ROOT);
    }
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        preflight(definition, value, null); GregTechPollutionDetectorCodec.encode(value, tag);
    }
    @Override public void preflightCarrierRemoval(ForgeGregTechMachines.Definition definition, TileEntity tile) throws IOException {
        GregTechPollutionDetectorCodec.Facts fixed = facts(definition);
        if (tile == null || tile.getClass() != fixed.carrier.carrierType) throw GregTechPollutionDetectorCodec.gap("移除载体类型变化");
        Object meta = GregTechAbi.call(fixed.carrier.meta, tile); fixed.shape(meta, true);
        if (fixed.carrier.live(meta, GregTechPollutionDetectorProfile.NATIVE_ID, fixed.layout.metadata, false, "污染探测器") != tile)
            throw GregTechPollutionDetectorCodec.gap("移除载体不是当前现场");
    }
}
