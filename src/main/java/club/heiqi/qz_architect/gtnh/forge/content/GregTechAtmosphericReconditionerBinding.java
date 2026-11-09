package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.nbt.NBTTagCompound;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAtmosphericReconditionerProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;

/** 净化器专用配置；九槽库存、EU和双朝向消费既有Basic能力，原机不开放配置电路。 */
public final class GregTechAtmosphericReconditionerBinding implements GregTechMetaBindings.Binding {
    public static final String TYPE = GregTechAtmosphericReconditionerCodec.TYPE;
    private static final Set<Integer> HIDDEN = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(0, 2, 4, 8)));
    private final Object prototype;
    private final GregTechAtmosphericReconditionerCodec.SourceFacts source;
    private final GregTechAtmosphericReconditionerCodec.OperationFacts operations;
    private final String sourceProblem, operationProblem;
    public GregTechAtmosphericReconditionerBinding() { prototype = null; source = null; operations = null; sourceProblem = operationProblem = "净化器尚未绑定原型"; }
    private GregTechAtmosphericReconditionerBinding(Object prototype) {
        this.prototype = prototype; GregTechAtmosphericReconditionerCodec.SourceFacts facts = null; String problem = "";
        try { facts = new GregTechAtmosphericReconditionerCodec.SourceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError unavailable) { problem = "净化器来源不可用：" + ForgeGregTechMachines.cause(unavailable); }
        source = facts; sourceProblem = problem; GregTechAtmosphericReconditionerCodec.OperationFacts normal = null;
        if (facts != null) try { normal = new GregTechAtmosphericReconditionerCodec.OperationFacts(facts); }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError unavailable) { problem = "净化器正常配置不可用：" + ForgeGregTechMachines.cause(unavailable); }
        operations = normal; operationProblem = problem;
    }
    public static boolean supported(Object prototype) { return prototype != null && TYPE.equals(prototype.getClass().getName()); }
    @Override public boolean probe(Object prototype) { return supported(prototype); }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return supported(prototype) ? new GregTechAtmosphericReconditionerBinding(prototype) : null; }
    private GregTechAtmosphericReconditionerCodec.SourceFacts source(ForgeGregTechMachines.Definition definition) throws IOException {
        if (source == null) throw GregTechAtmosphericReconditionerCodec.gap(sourceProblem);
        source.definition(definition);
        if (definition.profiles.binding(GregTechAtmosphericReconditionerProfile.ID) != this) throw GregTechAtmosphericReconditionerCodec.gap("缺固定所属binding");
        return source;
    }
    private GregTechAtmosphericReconditionerCodec.OperationFacts normal(ForgeGregTechMachines.Definition definition) throws IOException {
        source(definition); if (operations == null) throw GregTechAtmosphericReconditionerCodec.gap(operationProblem); return operations;
    }
    private static GregTechAtmosphericReconditionerBinding bound(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechMetaBindings.Binding binding = definition == null ? null : definition.profiles.binding(GregTechAtmosphericReconditionerProfile.ID);
        if (!(binding instanceof GregTechAtmosphericReconditionerBinding)) throw GregTechAtmosphericReconditionerCodec.gap("缺固定所属binding");
        return (GregTechAtmosphericReconditionerBinding) binding;
    }
    public static String requiredProfiles(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        if (definition == null || !supported(definition.prototype())) return "";
        try {
            GregTechAtmosphericReconditionerBinding own = bound(definition); own.normal(definition).shape(own.prototype);
            if (definition.energyStore == null || definition.basicFluid == null || !definition.profiles.machineConfiguration().available())
                return "净化器缺固定Basic能源、零容量流体或共同配置能力";
            return GregTechAtmosphericReconditionerProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechAtmosphericReconditionerProfile.ID), state);
        } catch (IOException unavailable) { return unavailable.getMessage(); }
    }
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) {
        return definition != null && definition.prototype() == prototype && definition.profiles.binding(GregTechAtmosphericReconditionerProfile.ID) == this;
    }
    @Override public boolean permitsLocalDefaultModes(ForgeGregTechMachines.Definition definition, String owner) {
        return supportsLocalConfiguration(definition) && GregTechMetaFacts.COMMON.equals(owner);
    }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) { return requiredProfiles(definition, state); }
    @Override public Set<Integer> hiddenInventorySlots(ForgeGregTechMachines.Definition definition) { return HIDDEN; }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        source(definition).shape(meta == null ? prototype : meta);
        // 来源声明固定布局；现场库存由既有Basic Access负责，所属模块不发布第二份访问视图。
        return meta == null ? GregTechAtmosphericReconditionerProfile.SLOTS : -1;
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) throws IOException {
        return source(definition).source(raw, slots);
    }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue values) throws IOException {
        return source(definition).observe(meta);
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        GregTechAtmosphericReconditionerCodec.checked(values); normal(definition).shape(meta == null ? prototype : meta);
        if (definition.energyStore == null || definition.basicFluid == null) throw GregTechAtmosphericReconditionerCodec.gap("缺固定Basic资源能力");
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        preflight(definition, values, meta); normal(definition).apply(meta, values);
    }
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException {
        preflight(definition, values, null); tag.removeTag("mOptimalAirFlow");
        tag.setBoolean("mSaveRotor", GregTechAtmosphericReconditionerCodec.enabled(values));
    }
    /** fresh现场派生风量继续保留；新建Tag由write清理缓存，采用原生初始值。 */
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) { tag.removeTag("mSaveRotor"); }
    @Override public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException {
        preflight(definition, values, null); tag.setBoolean("mSaveRotor", GregTechAtmosphericReconditionerCodec.enabled(values));
    }
}
