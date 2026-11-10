package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.Set;
import net.minecraft.nbt.NBTTagCompound;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMagicalAbsorberProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;

/** 固定四型魔法吸能器；EU和物理槽复用共同能力，范围订阅由正常原生更新负责。 */
public final class GregTechMagicalAbsorberBinding implements GregTechMetaBindings.Binding {
    public static final String TYPE = GregTechMagicalAbsorberCodec.TYPE;
    private final Object prototype; private final GregTechMagicalAbsorberCodec.SourceFacts source;
    private final GregTechMagicalAbsorberCodec.OperationFacts operations; private final String sourceProblem, operationProblem;
    public GregTechMagicalAbsorberBinding() { prototype = null; source = null; operations = null; sourceProblem = operationProblem = "魔法吸能器尚未绑定原型"; }
    private GregTechMagicalAbsorberBinding(Object prototype) {
        this.prototype = prototype; GregTechMagicalAbsorberCodec.SourceFacts facts = null; String problem = "";
        try { facts = new GregTechMagicalAbsorberCodec.SourceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError unavailable) { problem = "魔法吸能器来源不可用：" + GregTechAbi.expectedFailure(unavailable); }
        source = facts; sourceProblem = problem; GregTechMagicalAbsorberCodec.OperationFacts normal = null;
        if (facts != null) try { normal = new GregTechMagicalAbsorberCodec.OperationFacts(facts); }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError unavailable) { problem = "魔法吸能器正常配置不可用：" + GregTechAbi.expectedFailure(unavailable); }
        operations = normal; operationProblem = problem;
    }
    public static boolean supported(Object prototype) { return prototype != null && TYPE.equals(prototype.getClass().getName()); }
    @Override public boolean probe(Object prototype) { return supported(prototype); }
    @Override public GregTechEnergyContent.GeneratorDeclaration generatorEnergyDeclaration(Object prototype) {
        return supported(prototype)?new GregTechEnergyContent.GeneratorDeclaration(TYPE,false):null;
    }
    @Override public GregTechEnergyContent.EnergyQualification energyQualification()throws IOException {
        if(source==null)throw GregTechMagicalAbsorberCodec.gap(sourceProblem);
        final GregTechMagicalAbsorberCodec.SourceFacts fixed=source;
        return new GregTechEnergyContent.EnergyQualification() {
            @Override public void verifyPublishedIdentity(Object[] registry,int id,int metadata,Object prototype,String canonical)throws IOException {
                fixed.registry.published("能源来源");
                if(fixed.prototype!=prototype||fixed.registry.table!=registry||fixed.registry.id!=id||1!=metadata||!fixed.registry.canonical.equals(canonical))
                    throw GregTechMagicalAbsorberCodec.gap("能源来源与Store不是同固定注册用途");
            }
            @Override public void shape(Object meta)throws IOException { fixed.shape(meta); }
            @Override public void require(SemanticValue state)throws IOException {
                String problem=GregTechMagicalAbsorberProfile.INSTANCE.validate(GregTechMetaProfiles.values(state,GregTechMagicalAbsorberProfile.ID),state);
                if(!problem.isEmpty())throw GregTechMagicalAbsorberCodec.gap(problem);
                if(!fixed.registry.canonical.equals(club.heiqi.qz_architect.core.content.SemanticFields.text(state,"machine")))
                    throw GregTechMagicalAbsorberCodec.gap("能源目标不属于固定成品");
            }
        };
    }

    @Override public boolean requiresConfiguration() { return true; }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return supported(prototype) ? new GregTechMagicalAbsorberBinding(prototype) : null; }
    private GregTechMagicalAbsorberCodec.SourceFacts source(ForgeGregTechMachines.Definition definition) throws IOException {
        if (source == null) throw GregTechMagicalAbsorberCodec.gap(sourceProblem);
        source.definition(definition);
        if (definition.profiles.binding(GregTechMagicalAbsorberProfile.ID) != this) throw GregTechMagicalAbsorberCodec.gap("缺同用途所属binding");
        return source;
    }
    private GregTechMagicalAbsorberCodec.OperationFacts normal(ForgeGregTechMachines.Definition definition) throws IOException {
        source(definition); if (operations == null) throw GregTechMagicalAbsorberCodec.gap(operationProblem); return operations;
    }
    private static GregTechMagicalAbsorberBinding bound(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechMetaBindings.Binding binding = definition == null ? null : definition.profiles.binding(GregTechMagicalAbsorberProfile.ID);
        if (!(binding instanceof GregTechMagicalAbsorberBinding)) throw GregTechMagicalAbsorberCodec.gap("缺固定所属binding");
        return (GregTechMagicalAbsorberBinding) binding;
    }
    public static int requireAppearance(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechMagicalAbsorberBinding binding = bound(definition); binding.source(definition).shape(binding.prototype); return binding.source.tierValue;
    }
    /** 同载体重载已成功后释放旧MTE的全局认领；原生onRemoval不依赖已脱离的base。 */
    static void afterReload(ForgeGregTechMachines.Definition definition, Object previous, Object current) throws IOException {
        if (definition == null || !supported(definition.prototype()) || previous == null || previous == current) return;
        GregTechMagicalAbsorberBinding binding = bound(definition);
        GregTechMagicalAbsorberCodec.OperationFacts normal = binding.normal(definition); normal.shape(current);
        binding.source.carrier.live(current, binding.source.registry.id, 1, false, GregTechMagicalAbsorberCodec.LABEL);
        if (previous == binding.prototype || previous.getClass() != binding.source.type || binding.source.carrier.tile(previous) != null)
            throw GregTechMagicalAbsorberCodec.gap("重载旧实例尚未脱离原载体");
        GregTechAbi.call(normal.remove, previous);
    }
    public static String requiredProfiles(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        if (definition == null || !supported(definition.prototype())) return "";
        try {
            GregTechMagicalAbsorberBinding binding = bound(definition); binding.normal(definition).shape(binding.prototype);
            if (definition.energyStore == null || !definition.profiles.machineConfiguration().available()) return "魔法吸能器缺固定EU或共同机器配置能力";
            return GregTechMagicalAbsorberProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechMagicalAbsorberProfile.ID), state);
        } catch (IOException unavailable) { return unavailable.getMessage(); }
    }
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) { return definition != null && definition.prototype() == prototype && definition.profiles.binding(GregTechMagicalAbsorberProfile.ID) == this; }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) { return requiredProfiles(definition, state); }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException { source(definition).shape(meta == null ? prototype : meta); return meta == null ? GregTechMagicalAbsorberProfile.SLOTS : -1; }
    @Override public Set<Integer> hiddenInventorySlots(ForgeGregTechMachines.Definition definition) { return GregTechMagicalAbsorberProfile.LAYOUT.hiddenSlots(); }
    @Override public boolean localFluidSource(ForgeGregTechMachines.Definition definition, String root) { return false; }
    @Override public SemanticValue captureResources(ForgeGregTechMachines.Definition definition, NBTTagCompound raw) throws IOException { source(definition).resources(raw); return SemanticValue.properties(); }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) throws IOException { return source(definition).source(raw, slots); }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue values) throws IOException { return source(definition).shape(meta); }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        GregTechMagicalAbsorberCodec.OperationFacts normal = normal(definition);
        GregTechMagicalAbsorberCodec.checked(values, source.tierValue); normal.shape(meta == null ? prototype : meta);
        if (definition.energyStore == null) throw GregTechMagicalAbsorberCodec.gap("缺固定EU Store");
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException { preflight(definition, values, meta); normal(definition).apply(meta, values); }
    // 同TE预编码保留旧范围，由apply执行setTier+update；fresh恢复由首次tick刷新订阅。
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {}
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException { preflight(definition, values, null); tag.setInteger(GregTechMagicalAbsorberCodec.ROOT, GregTechMagicalAbsorberCodec.checked(values, source.tierValue)); }
    @Override public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException { preflight(definition, values, null); }
}
