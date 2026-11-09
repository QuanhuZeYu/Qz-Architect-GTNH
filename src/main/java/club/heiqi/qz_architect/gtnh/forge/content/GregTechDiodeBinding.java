package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDiodeProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;

/** 二极管同用途固定能力；来源、正常工具与存量EU分别归各所属事实。 */
public final class GregTechDiodeBinding implements GregTechMetaBindings.Binding {
    public static final String TYPE = GregTechDiodeCodec.TYPE;
    private final Object prototype;
    private final GregTechDiodeCodec.SourceFacts source;
    private final GregTechDiodeCodec.OperationFacts operations;
    private final String sourceProblem, operationProblem;
    public GregTechDiodeBinding() { prototype = null; source = null; operations = null; sourceProblem = operationProblem = "二极管尚未绑定固定原型"; }
    private GregTechDiodeBinding(Object prototype) {
        this.prototype = prototype; GregTechDiodeCodec.SourceFacts facts = null; String failed = "";
        try { facts = new GregTechDiodeCodec.SourceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError unavailable) { failed = "二极管来源事实不可用：" + ForgeGregTechMachines.cause(unavailable); }
        source = facts; sourceProblem = failed; GregTechDiodeCodec.OperationFacts normal = null; String normalFailed = failed;
        if (facts != null) try { normal = new GregTechDiodeCodec.OperationFacts(facts); normalFailed = ""; }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError unavailable) { normalFailed = "二极管正常工具事实不可用：" + ForgeGregTechMachines.cause(unavailable); }
        operations = normal; operationProblem = normalFailed;
    }
    GregTechDiodeCodec.SourceFacts energyFacts() throws IOException {
        if (source == null) throw GregTechDiodeCodec.gap(sourceProblem); source.shape(prototype); return source;
    }
    public static boolean supported(Object prototype) { return prototype != null && TYPE.equals(prototype.getClass().getName()); }
    @Override public boolean probe(Object prototype) { return supported(prototype); }
    @Override public GregTechEnergyContent.EnergyQualification energyQualification()throws IOException {
        if(source==null)throw GregTechDiodeCodec.gap(sourceProblem);
        final GregTechDiodeCodec.SourceFacts fixed=source;
        return new GregTechEnergyContent.EnergyQualification() {
            @Override public void verifyPublishedIdentity(Object[] registry,int id,int metadata,Object prototype,String canonical)throws IOException {
                fixed.registry.published("能源来源");
                if(fixed.prototype!=prototype||fixed.registry.table!=registry||fixed.registry.id!=id||fixed.metadata!=metadata||!fixed.registry.canonical.equals(canonical))
                    throw GregTechDiodeCodec.gap("能源来源与Store不是同固定注册用途");
            }
            @Override public void shape(Object meta)throws IOException { fixed.shape(meta); }
            @Override public void require(SemanticValue state)throws IOException {
                String problem=GregTechDiodeProfile.INSTANCE.validate(GregTechMetaProfiles.values(state,GregTechDiodeProfile.ID),state);
                if(!problem.isEmpty())throw GregTechDiodeCodec.gap(problem);
                if(!fixed.registry.canonical.equals(club.heiqi.qz_architect.core.content.SemanticFields.text(state,"machine")))
                    throw GregTechDiodeCodec.gap("能源目标不属于固定成品");
            }
        };
    }

    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return supported(prototype) ? new GregTechDiodeBinding(prototype) : null; }
    private GregTechDiodeCodec.SourceFacts source(ForgeGregTechMachines.Definition definition) throws IOException {
        if (source == null) throw GregTechDiodeCodec.gap(sourceProblem); source.definition(definition);
        if (definition.profiles.binding(GregTechDiodeProfile.ID) != this) throw GregTechDiodeCodec.gap("二极管缺少同用途固定binding"); return source;
    }
    private GregTechDiodeCodec.OperationFacts normal(ForgeGregTechMachines.Definition definition) throws IOException {
        source(definition); if (operations == null) throw GregTechDiodeCodec.gap(operationProblem); return operations;
    }
    public static int requireAppearance(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechMetaBindings.Binding binding = definition == null ? null : definition.profiles.binding(GregTechDiodeProfile.ID);
        if (!(binding instanceof GregTechDiodeBinding)) throw GregTechDiodeCodec.gap("二极管外观缺少所属binding");
        GregTechDiodeBinding own = (GregTechDiodeBinding) binding; GregTechDiodeCodec.SourceFacts facts = own.source(definition); facts.shape(own.prototype); return facts.tier;
    }
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) { return definition != null && definition.prototype() == prototype && definition.profiles.binding(GregTechDiodeProfile.ID) == this; }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try {
            normal(definition); source.shape(prototype);
            if (definition.energyStore == null) return "二极管缺少固定EU Store";
            if (!definition.profiles.machineConfiguration().available()) return "二极管缺少固定共同机器配置能力";
            return GregTechDiodeProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechDiodeProfile.ID), state);
        } catch (IOException unavailable) { return unavailable.getMessage(); }
    }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException { source(definition).shape(meta == null ? prototype : meta); return 0; }
    @Override public ForgeInventoryConstruction.Access localInventory(final ForgeGregTechMachines.Definition definition, SemanticValue state, final TileEntity tile, final Object meta) throws IOException {
        final GregTechDiodeCodec.SourceFacts facts = source(definition);
        return facts.layout.access(() -> {
            source(definition).shape(meta);
            if (facts.carrier.present(meta, facts.registry.id, facts.metadata, false, "二极管") != tile) throw GregTechDiodeCodec.gap("二极管零槽视图不是目标载体");
        }, "二极管");
    }
    @Override public boolean localFluidSource(ForgeGregTechMachines.Definition definition, String root) { return false; }
    @Override public SemanticValue captureResources(ForgeGregTechMachines.Definition definition, NBTTagCompound raw) throws IOException { source(definition).resources(raw); return SemanticValue.properties(); }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) throws IOException { return source(definition).source(raw, slots); }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue value) throws IOException { return source(definition).configuration(meta); }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        GregTechDiodeCodec.SourceFacts facts = source(definition); GregTechDiodeCodec.checked(value, facts.limit); facts.shape(meta == null ? prototype : meta);
        if (definition.energyStore == null) throw GregTechDiodeCodec.gap("二极管缺少固定EU Store");
    }
    @Override public void preflightActor(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta, EntityPlayer actor) throws IOException {
        preflight(definition, value, meta); GregTechDiodeCodec.OperationFacts normal = normal(definition);
        SemanticValue current = meta == null ? GregTechDiodeProfile.values(source.limit) : normal.configuration(meta);
        if (actor != null || !value.equals(current)) normal.requireActor(meta, actor);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException { apply(definition, value, meta, null); }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta, EntityPlayer actor) throws IOException { preflight(definition, value, meta); normal(definition).apply(meta, value, actor); }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {}
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        preflight(definition, value, null);
        // fresh载体仅补正常构造默认；完整目标在原生load后由正常工具到达。原位保留当前配置供工具变化。
        if (!tag.hasKey("maxAmp")) tag.setLong("maxAmp", source.limit);
        if (!tag.hasKey("Amps")) tag.setLong("Amps", source.limit);
    }
    @Override public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException { preflight(definition, value, null); }
}
