package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.Set;
import net.minecraft.nbt.NBTTagCompound;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechGasTurbineProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.forge.construction.GregTechGasTurbineOperations;

/** 五型燃气轮机的固定所属声明，来源与操作缺口各自归属。 */
public final class GregTechGasTurbineBinding implements GregTechMetaBindings.Binding {
    public static final String TYPE = GregTechGasTurbineCodec.TYPE;
    private final Object prototype; private final GregTechGasTurbineCodec.SourceFacts source;
    private final GregTechGasTurbineCodec.OperationFacts normal;
    private final String sourceProblem, normalProblem;
    public GregTechGasTurbineBinding() { prototype = null; source = null; normal = null; sourceProblem = normalProblem = "尚未绑定固定原型"; }
    private GregTechGasTurbineBinding(Object prototype) {
        this.prototype = prototype; GregTechGasTurbineCodec.SourceFacts read = null;
        GregTechGasTurbineCodec.OperationFacts write = null; String readGap = "", writeGap = "";
        try { read = new GregTechGasTurbineCodec.SourceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError unavailable) { readGap = "原生来源ABI不可用：" + GregTechAbi.expectedFailure(unavailable); }
        if (read != null) try { write = new GregTechGasTurbineCodec.OperationFacts(read); }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError unavailable) { writeGap = "原生正常操作ABI不可用：" + GregTechAbi.expectedFailure(unavailable); }
        source = read; normal = write; sourceProblem = readGap; normalProblem = writeGap;
    }
    public static boolean supported(Object prototype) { return prototype != null && TYPE.equals(prototype.getClass().getName()); }
    @Override public boolean probe(Object prototype) { return supported(prototype); }
    @Override public GregTechEnergyContent.GeneratorDeclaration generatorEnergyDeclaration(Object prototype) {
        return supported(prototype)?new GregTechEnergyContent.GeneratorDeclaration(GregTechGasTurbineCodec.GENERATOR,true):null;
    }
    @Override public GregTechEnergyContent.EnergyQualification energyQualification()throws IOException {
        if(source==null)throw GregTechGasTurbineCodec.gap(sourceProblem);
        final GregTechGasTurbineCodec.SourceFacts fixed=source;
        return new GregTechEnergyContent.EnergyQualification() {
            @Override public void verifyPublishedIdentity(Object[] registry,int id,int metadata,Object prototype,String canonical)throws IOException {
                fixed.registry.published("能源来源");
                if(fixed.prototype!=prototype||fixed.registry.table!=registry||fixed.registry.id!=id||fixed.metadata!=metadata||!fixed.registry.canonical.equals(canonical))
                    throw GregTechGasTurbineCodec.gap("能源来源与Store不是同固定注册用途");
            }
            @Override public void shape(Object meta)throws IOException { fixed.shape(meta); }
            @Override public void require(SemanticValue state)throws IOException {
                fixed.require(state);
            }
        };
    }

    @Override public boolean requiresConfiguration() { return true; }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return supported(prototype) ? new GregTechGasTurbineBinding(prototype) : null; }
    GregTechGasTurbineCodec.SourceFacts energyFacts() throws IOException {
        if (source == null) throw GregTechGasTurbineCodec.gap(sourceProblem); source.published(); return source;
    }
    private GregTechGasTurbineCodec.SourceFacts source(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechGasTurbineCodec.SourceFacts facts = energyFacts(); facts.definition(definition); return facts;
    }
    private GregTechGasTurbineCodec.OperationFacts normal(ForgeGregTechMachines.Definition definition) throws IOException {
        source(definition); if (normal == null) throw GregTechGasTurbineCodec.gap(normalProblem); return normal;
    }
    private static GregTechGasTurbineBinding bound(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechMetaBindings.Binding binding = definition == null ? null : definition.profiles.binding(GregTechGasTurbineProfile.ID);
        if (!(binding instanceof GregTechGasTurbineBinding)) throw GregTechGasTurbineCodec.gap("缺固定所属binding");
        return (GregTechGasTurbineBinding) binding;
    }
    static GregTechGasTurbineCodec.SourceFacts energyFacts(ForgeGregTechMachines.Definition definition) throws IOException { return bound(definition).source(definition); }
    static GregTechGasTurbineCodec.OperationFacts operationFacts(ForgeGregTechMachines.Definition definition) throws IOException { return bound(definition).normal(definition); }
    public static int requireAppearance(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechGasTurbineBinding binding = bound(definition); binding.source(definition).shape(binding.prototype); return binding.source.tierValue;
    }
    public static String requiredProfiles(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        if (definition == null || !supported(definition.prototype())) return "";
        try {
            GregTechGasTurbineBinding binding = bound(definition); binding.normal(definition).shape(binding.prototype);
            if (definition.energyStore == null || !definition.profiles.machineConfiguration().available()) return "燃气轮机缺固定EU或共同机器配置能力";
            return GregTechGasTurbineProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechGasTurbineProfile.ID), state);
        } catch (IOException unavailable) { GregTechAbi.expectedFailure(unavailable); return unavailable.getMessage(); }
    }
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) {
        return definition != null && definition.prototype() == prototype && definition.profiles.binding(GregTechGasTurbineProfile.ID) == this;
    }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) { return requiredProfiles(definition, state); }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        source(definition).shape(meta == null ? prototype : meta); return meta == null ? GregTechGasTurbineProfile.SLOTS : -1;
    }
    @Override public Set<Integer> hiddenInventorySlots(ForgeGregTechMachines.Definition definition) { return GregTechGasTurbineProfile.LAYOUT.hiddenSlots(); }
    // 本族不承担的异常输出流体根随缺口保原文，不能提升为初装燃料。
    @Override public boolean retainsSourceEvidence(String root) { return "mOutputFluid".equals(root); }
    @Override public boolean localFluidSource(ForgeGregTechMachines.Definition definition, String root) { return "mFluid".equals(root); }
    @Override public SemanticValue captureResources(ForgeGregTechMachines.Definition definition, NBTTagCompound raw) throws IOException {
        source(definition).rawResources(raw); captureFuel(definition, raw); return SemanticValue.properties();
    }
    private void captureFuel(ForgeGregTechMachines.Definition definition, NBTTagCompound raw) throws IOException {
        if (!raw.hasKey("mFluid")) return;
        if (!raw.hasKey("mFluid", 10)) throw GregTechGasTurbineCodec.gap("来源燃料根不是compound");
        NBTTagCompound encoded = raw.getCompoundTag("mFluid");
        net.minecraftforge.fluids.FluidStack stack = net.minecraftforge.fluids.FluidStack.loadFluidStackFromNBT(encoded);
        if (stack == null || stack.amount < 0 || stack.amount > GregTechGasTurbineProfile.CAPACITY
            || !encoded.equals(stack.writeToNBT(new NBTTagCompound()))) throw GregTechGasTurbineCodec.gap("来源燃料含未承担资料或数量越界");
        source(definition).fluid(stack); definition.fluidFacts().value(stack);
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) throws IOException {
        captureFuel(definition, raw); return source(definition).source(raw, slots);
    }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue values) throws IOException {
        source(definition).shape(meta); return SemanticValue.properties();
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        GregTechGasTurbineCodec.checked(values); normal(definition).shape(meta == null ? prototype : meta);
        if (definition.energyStore == null) throw GregTechGasTurbineCodec.gap("缺固定EU Store");
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException { preflight(definition, values, meta); normal(definition).apply(meta); }
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException { preflight(definition, values, null); }
    @Override public GregTechResourceOperations resourceOperations(ForgeGregTechMachines.Definition definition) throws IOException {
        return new GregTechGasTurbineOperations(new GregTechGasTurbineFluidStore(definition));
    }
}
