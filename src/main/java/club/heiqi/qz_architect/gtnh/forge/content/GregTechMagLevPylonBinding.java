package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMagLevPylonProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;

/** 固定零槽资格；共同 work/facing/color 与 EU Store 分别承担正常配置和能源。 */
public final class GregTechMagLevPylonBinding implements GregTechMetaBindings.Binding {
    public static final String TYPE = GregTechMagLevPylonCodec.TYPE;
    private final Object prototype;
    private final GregTechMagLevPylonCodec.SourceFacts source;
    private final GregTechMagLevPylonCodec.OperationFacts operations;
    private final String sourceProblem, operationProblem;
    public GregTechMagLevPylonBinding() {
        prototype = null; source = null; operations = null; sourceProblem = operationProblem = "MagLev 尚未绑定固定原型";
    }
    private GregTechMagLevPylonBinding(Object prototype) {
        this.prototype = prototype; GregTechMagLevPylonCodec.SourceFacts facts = null; String failed = "";
        try { facts = new GregTechMagLevPylonCodec.SourceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError unavailable) { failed = "MagLev 来源事实不可用：" + ForgeGregTechMachines.cause(unavailable); }
        source = facts; sourceProblem = failed; GregTechMagLevPylonCodec.OperationFacts normal = null;
        if (facts != null) try { normal = new GregTechMagLevPylonCodec.OperationFacts(facts); }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError unavailable) { failed = "MagLev 正常操作事实不可用：" + ForgeGregTechMachines.cause(unavailable); }
        operations = normal; operationProblem = failed;
    }
    public static boolean supported(Object prototype) { return prototype != null && TYPE.equals(prototype.getClass().getName()); }
    @Override public boolean requiresConfiguration() { return true; }
    @Override public boolean probe(Object prototype) { return supported(prototype); }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return supported(prototype) ? new GregTechMagLevPylonBinding(prototype) : null; }
    private GregTechMagLevPylonCodec.SourceFacts source(ForgeGregTechMachines.Definition definition) throws IOException {
        if (source == null) throw GregTechMagLevPylonCodec.gap(sourceProblem);
        source.definition(definition);
        if (definition.profiles.binding(GregTechMagLevPylonProfile.ID) != this) throw GregTechMagLevPylonCodec.gap("MagLev 缺少同用途固定所属 binding");
        return source;
    }
    private GregTechMagLevPylonCodec.OperationFacts normal(ForgeGregTechMachines.Definition definition) throws IOException {
        source(definition); if (operations == null) throw GregTechMagLevPylonCodec.gap(operationProblem); return operations;
    }
    private static GregTechMagLevPylonBinding bound(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechMetaBindings.Binding binding = definition == null ? null : definition.profiles.binding(GregTechMagLevPylonProfile.ID);
        if (!(binding instanceof GregTechMagLevPylonBinding)) throw GregTechMagLevPylonCodec.gap("MagLev 缺少所属资格 binding");
        return (GregTechMagLevPylonBinding) binding;
    }
    public static int requireAppearance(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechMagLevPylonBinding own = bound(definition); GregTechMagLevPylonCodec.SourceFacts facts = own.source(definition);
        facts.shape(own.prototype); return facts.tier;
    }
    /** 缺少所属 binding 时由主机中央门禁报告，不能因 marker 缺席跳过资格。 */
    public static String requiredProfiles(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        if (definition == null || !supported(definition.prototype())) return "";
        try {
            GregTechMagLevPylonBinding own = bound(definition); own.normal(definition).shape(own.prototype);
            if (!definition.profiles.machineConfiguration().available()) return "MagLev 缺少固定共同机器配置能力";
            if (definition.energyStore == null) return "MagLev 缺少固定 EU Store";
            return GregTechMagLevPylonProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechMagLevPylonProfile.ID), state);
        } catch (IOException unavailable) { return unavailable.getMessage(); }
    }
    /** 仅由真正原生重载成功后的执行点调用；准备和预检保持只读。 */
    public static void afterReload(ForgeGregTechMachines.Definition definition, Object previous, Object current) throws IOException {
        if (definition == null || !supported(definition.prototype()) || previous == null || current == null || previous == current) return;
        bound(definition).normal(definition).afterReload(previous, current);
    }
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) {
        return definition != null && definition.prototype() == prototype && definition.profiles.binding(GregTechMagLevPylonProfile.ID) == this;
    }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) { return requiredProfiles(definition, state); }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        source(definition).shape(meta == null ? prototype : meta); return 0;
    }
    @Override public ForgeInventoryConstruction.Access localInventory(final ForgeGregTechMachines.Definition definition, SemanticValue state, final TileEntity tile, final Object meta) throws IOException {
        final GregTechMagLevPylonCodec.SourceFacts facts = source(definition);
        return facts.layout.access(() -> {
            source(definition).shape(meta);
            if (facts.carrier.present(meta, facts.id, facts.metadata, true, "MagLev") != tile) throw GregTechMagLevPylonCodec.gap("MagLev 零槽视图不是目标载体");
        }, "MagLev");
    }
    @Override public boolean localFluidSource(ForgeGregTechMachines.Definition definition, String root) { return false; }
    @Override public SemanticValue captureResources(ForgeGregTechMachines.Definition definition, NBTTagCompound raw) throws IOException {
        source(definition).resources(raw); return SemanticValue.properties();
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) throws IOException {
        source(definition).source(raw, slots); return SemanticValue.properties();
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        String invalid = GregTechMagLevPylonProfile.INSTANCE.validate(values); if (!invalid.isEmpty()) throw GregTechMagLevPylonCodec.gap(invalid);
        if (definition.energyStore == null) throw GregTechMagLevPylonCodec.gap("MagLev 缺少固定 EU Store");
        normal(definition).shape(meta == null ? prototype : meta);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException { preflight(definition, values, meta); }
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException { preflight(definition, values, null); }
}
