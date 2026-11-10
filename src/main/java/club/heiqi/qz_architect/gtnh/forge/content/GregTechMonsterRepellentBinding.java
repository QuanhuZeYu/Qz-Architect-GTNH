package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMonsterRepellentProfile;

/** 驱怪器零槽资格；EU归固定Store，共同work/facing/color沿META_TILE机器配置。 */
public final class GregTechMonsterRepellentBinding implements GregTechMetaBindings.Binding {
    public static final String TYPE = GregTechMonsterRepellentCodec.TYPE;
    private final Object prototype;
    private final GregTechMonsterRepellentCodec.SourceFacts source;
    private final GregTechMonsterRepellentCodec.OperationFacts operations;
    private final String sourceProblem, operationProblem;
    public GregTechMonsterRepellentBinding() {
        prototype = null; source = null; operations = null; sourceProblem = operationProblem = "驱怪器尚未绑定固定原型";
    }
    private GregTechMonsterRepellentBinding(Object prototype) {
        this.prototype = prototype; GregTechMonsterRepellentCodec.SourceFacts captured = null; String failed = "";
        try { captured = new GregTechMonsterRepellentCodec.SourceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError unavailable) { failed = "驱怪器来源事实不可用：" + GregTechAbi.expectedFailure(unavailable); }
        source = captured; sourceProblem = failed; GregTechMonsterRepellentCodec.OperationFacts normal = null; String normalFailed = failed;
        if (captured != null) try { normal = new GregTechMonsterRepellentCodec.OperationFacts(captured); normalFailed = ""; }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError unavailable) { normalFailed = "驱怪器正常操作事实不可用：" + GregTechAbi.expectedFailure(unavailable); }
        operations = normal; operationProblem = normalFailed;
    }
    public static boolean supported(Object prototype) { return prototype != null && TYPE.equals(prototype.getClass().getName()); }
    @Override public boolean requiresConfiguration() { return true; }
    @Override public boolean probe(Object prototype) { return supported(prototype); }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return supported(prototype) ? new GregTechMonsterRepellentBinding(prototype) : null; }
    private GregTechMonsterRepellentCodec.SourceFacts source(ForgeGregTechMachines.Definition definition) throws IOException {
        if (source == null) throw GregTechMonsterRepellentCodec.gap(sourceProblem);
        source.definition(definition);
        if (definition.profiles.binding(GregTechMonsterRepellentProfile.ID) != this) throw GregTechMonsterRepellentCodec.gap("驱怪器缺少同用途固定所属binding");
        return source;
    }
    private GregTechMonsterRepellentCodec.OperationFacts normal(ForgeGregTechMachines.Definition definition) throws IOException {
        source(definition); if (operations == null) throw GregTechMonsterRepellentCodec.gap(operationProblem); return operations;
    }
    private static GregTechMonsterRepellentBinding bound(ForgeGregTechMachines.Definition definition) throws IOException {
        if (definition == null) throw GregTechMonsterRepellentCodec.gap("驱怪器缺少固定Definition");
        GregTechMetaBindings.Binding binding = definition.profiles.binding(GregTechMonsterRepellentProfile.ID);
        if (!(binding instanceof GregTechMonsterRepellentBinding)) throw GregTechMonsterRepellentCodec.gap("驱怪器缺少所属资格binding");
        return (GregTechMonsterRepellentBinding) binding;
    }
    /** 供共同外观准入核固定来源；外观纹理仍由客户端原生纹理入口消费。 */
    public static int requireAppearance(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechMonsterRepellentBinding own = bound(definition);
        GregTechMonsterRepellentCodec.SourceFacts fixed = own.source(definition); fixed.shape(own.prototype); return fixed.tierValue;
    }
    /** 已知型号缺Binding必须由主机中央门禁调用，不能因profile缺席而跳过所属资格。 */
    public static String requiredProfiles(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        if (definition == null || !supported(definition.prototype())) return "";
        try {
            GregTechMonsterRepellentBinding own = bound(definition); own.normal(definition).shape(own.prototype);
            if (!definition.profiles.machineConfiguration().available()) return "驱怪器缺少固定共同机器配置能力";
            if (definition.energyStore == null) return "驱怪器缺少固定EU Store";
            return GregTechMonsterRepellentProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechMonsterRepellentProfile.ID), state);
        } catch (IOException unavailable) { return unavailable.getMessage(); }
    }
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) {
        return definition != null && definition.prototype() == prototype && definition.profiles.binding(GregTechMonsterRepellentProfile.ID) == this;
    }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) { return requiredProfiles(definition, state); }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        source(definition).shape(meta == null ? prototype : meta); return 0;
    }
    /** 来源零槽视图只依赖source；每次访问重核固定用途、布局与目标载体，不以正常操作ABI作为读取门禁。 */
    @Override public ForgeInventoryConstruction.Access localInventory(final ForgeGregTechMachines.Definition definition, SemanticValue state, final TileEntity tile, final Object meta) throws IOException {
        final GregTechMonsterRepellentCodec.SourceFacts fixed = source(definition);
        return fixed.layout.access(() -> {
            source(definition).shape(meta);
            if (fixed.carrier.present(meta, fixed.id, fixed.metadata, true, "驱怪器") != tile)
                throw GregTechMonsterRepellentCodec.gap("驱怪器零槽视图不是目标载体");
        }, "驱怪器");
    }
    @Override public boolean localFluidSource(ForgeGregTechMachines.Definition definition, String root) { return false; }
    @Override public SemanticValue captureResources(ForgeGregTechMachines.Definition definition, NBTTagCompound raw) throws IOException {
        source(definition).resources(raw); return SemanticValue.properties();
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) throws IOException {
        source(definition).source(raw, slots); return SemanticValue.properties();
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        String invalid = GregTechMonsterRepellentProfile.INSTANCE.validate(values); if (!invalid.isEmpty()) throw GregTechMonsterRepellentCodec.gap(invalid);
        if (definition.energyStore == null) throw GregTechMonsterRepellentCodec.gap("驱怪器缺少固定EU Store");
        normal(definition).shape(meta == null ? prototype : meta);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException { preflight(definition, values, meta); }
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException { preflight(definition, values, null); }
}
