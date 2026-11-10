package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.Set;
import net.minecraft.nbt.NBTTagCompound;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechNaquadahReactorProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;

/** 固定五型固体硅岩反应堆；资格、来源和正常操作共持同用途事实，资源复用既有能力。 */
public final class GregTechNaquadahReactorBinding implements GregTechMetaBindings.Binding {
    public static final String TYPE = GregTechNaquadahReactorCodec.TYPE;
    private final Object prototype; private final GregTechNaquadahReactorCodec.SourceFacts source;
    private final GregTechNaquadahReactorCodec.OperationFacts operations; private final String sourceProblem, operationProblem;
    public GregTechNaquadahReactorBinding() { prototype = null; source = null; operations = null; sourceProblem = operationProblem = "硅岩反应堆尚未绑定原型"; }
    private GregTechNaquadahReactorBinding(Object prototype) {
        this.prototype = prototype; GregTechNaquadahReactorCodec.SourceFacts facts = null; String problem = "";
        try { facts = new GregTechNaquadahReactorCodec.SourceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError unavailable) { problem = "硅岩反应堆来源不可用：" + GregTechAbi.expectedFailure(unavailable); }
        source = facts; sourceProblem = problem; GregTechNaquadahReactorCodec.OperationFacts normal = null;
        if (facts != null) try { normal = new GregTechNaquadahReactorCodec.OperationFacts(facts); }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError unavailable) { problem = "硅岩反应堆正常操作不可用：" + GregTechAbi.expectedFailure(unavailable); }
        operations = normal; operationProblem = problem;
    }
    public static boolean supported(Object prototype) { return prototype != null && TYPE.equals(prototype.getClass().getName()); }
    @Override public boolean probe(Object prototype) { return supported(prototype); }
    @Override public GregTechEnergyContent.GeneratorDeclaration generatorEnergyDeclaration(Object prototype) {
        return supported(prototype)?new GregTechEnergyContent.GeneratorDeclaration(GregTechNaquadahReactorCodec.GENERATOR,false):null;
    }
    @Override public GregTechEnergyContent.EnergyQualification energyQualification()throws IOException {
        if(source==null)throw GregTechNaquadahReactorCodec.gap(sourceProblem);
        final GregTechNaquadahReactorCodec.SourceFacts fixed=source;
        return new GregTechEnergyContent.EnergyQualification() {
            @Override public void verifyPublishedIdentity(Object[] registry,int id,int metadata,Object prototype,String canonical)throws IOException {
                fixed.registry.published("能源来源");
                if(fixed.prototype!=prototype||fixed.registry.table!=registry||fixed.registry.id!=id||fixed.baseTypeValue!=metadata||!fixed.registry.canonical.equals(canonical))
                    throw GregTechNaquadahReactorCodec.gap("能源来源与Store不是同固定注册用途");
            }
            @Override public void shape(Object meta)throws IOException { fixed.shape(meta); }
            @Override public void require(SemanticValue state)throws IOException {
                String problem=GregTechNaquadahReactorProfile.INSTANCE.validate(GregTechMetaProfiles.values(state,GregTechNaquadahReactorProfile.ID),state);
                if(!problem.isEmpty())throw GregTechNaquadahReactorCodec.gap(problem);
                if(!fixed.registry.canonical.equals(club.heiqi.qz_architect.core.content.SemanticFields.text(state,"machine")))
                    throw GregTechNaquadahReactorCodec.gap("能源目标不属于固定成品");
            }
        };
    }

    @Override public boolean requiresConfiguration() { return true; }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return supported(prototype) ? new GregTechNaquadahReactorBinding(prototype) : null; }
    private GregTechNaquadahReactorCodec.SourceFacts source(ForgeGregTechMachines.Definition definition) throws IOException {
        if (source == null) throw GregTechNaquadahReactorCodec.gap(sourceProblem);
        source.definition(definition);
        if (definition.profiles.binding(GregTechNaquadahReactorProfile.ID) != this) throw GregTechNaquadahReactorCodec.gap("缺同用途所属binding");
        return source;
    }
    private GregTechNaquadahReactorCodec.OperationFacts normal(ForgeGregTechMachines.Definition definition) throws IOException {
        source(definition); if (operations == null) throw GregTechNaquadahReactorCodec.gap(operationProblem); return operations;
    }
    private static GregTechNaquadahReactorBinding bound(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechMetaBindings.Binding binding = definition == null ? null : definition.profiles.binding(GregTechNaquadahReactorProfile.ID);
        if (!(binding instanceof GregTechNaquadahReactorBinding)) throw GregTechNaquadahReactorCodec.gap("缺固定所属binding");
        return (GregTechNaquadahReactorBinding) binding;
    }
    public static int requireAppearance(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechNaquadahReactorBinding binding = bound(definition); binding.source(definition).shape(binding.prototype); return binding.source.tierValue;
    }
    public static String requiredProfiles(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        if (definition == null || !supported(definition.prototype())) return "";
        try {
            GregTechNaquadahReactorBinding binding = bound(definition); binding.normal(definition).shape(binding.prototype);
            if (definition.energyStore == null || !definition.profiles.machineConfiguration().available()) return "硅岩反应堆缺固定EU或共同机器配置能力";
            return GregTechNaquadahReactorProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechNaquadahReactorProfile.ID), state);
        } catch (IOException unavailable) { return unavailable.getMessage(); }
    }
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) { return definition != null && definition.prototype() == prototype && definition.profiles.binding(GregTechNaquadahReactorProfile.ID) == this; }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) { return requiredProfiles(definition, state); }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException { source(definition).shape(meta == null ? prototype : meta); return meta == null ? GregTechNaquadahReactorProfile.SLOTS : -1; }
    @Override public Set<Integer> hiddenInventorySlots(ForgeGregTechMachines.Definition definition) { return GregTechNaquadahReactorProfile.LAYOUT.hiddenSlots(); }
    @Override public boolean localFluidSource(ForgeGregTechMachines.Definition definition, String root) { return false; }
    @Override public SemanticValue captureResources(ForgeGregTechMachines.Definition definition, NBTTagCompound raw) throws IOException { source(definition).resources(raw); return SemanticValue.properties(); }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) throws IOException { return source(definition).source(raw, slots); }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue values) throws IOException { source(definition).shape(meta); return SemanticValue.properties(); }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        GregTechNaquadahReactorCodec.checked(values); normal(definition).shape(meta == null ? prototype : meta);
        if (definition.energyStore == null) throw GregTechNaquadahReactorCodec.gap("缺固定EU Store");
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException { preflight(definition, values, meta); normal(definition).apply(meta); }
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException { preflight(definition, values, null); }
}
