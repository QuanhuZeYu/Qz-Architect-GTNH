package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechBuckProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;

/** 同用途Buck来源、正常工具、零槽与能源模式共同闭包。 */
public final class GregTechBuckBinding implements GregTechMetaBindings.Binding {
    public static final String TYPE = GregTechBuckCodec.TYPE;
    private final Object prototype;
    private final GregTechPreparedFacts<GregTechBuckCodec.SourceFacts> source;
    private final GregTechPreparedFacts<GregTechBuckCodec.OperationFacts> operations;
    public GregTechBuckBinding() {
        prototype = null;
        source = GregTechPreparedFacts.unavailable("Buck尚未绑定原型");
        operations = source.derive("Buck正常工具不可用：", GregTechBuckCodec.OperationFacts::new);
    }
    private GregTechBuckBinding(Object prototype) {
        this.prototype = prototype;
        source = GregTechPreparedFacts.prepare("Buck来源不可用：", () -> new GregTechBuckCodec.SourceFacts(prototype));
        operations = source.derive("Buck正常工具不可用：", GregTechBuckCodec.OperationFacts::new);
    }
    public static boolean supported(Object prototype) { return prototype != null && TYPE.equals(prototype.getClass().getName()); }
    @Override public boolean probe(Object prototype) { return supported(prototype); }
    @Override public GregTechEnergyContent.EnergyQualification energyQualification()throws IOException {
        final GregTechBuckCodec.SourceFacts fixed = source.require();
        return new GregTechEnergyContent.EnergyQualification() {
            @Override public void verifyPublishedIdentity(Object[] registry,int id,int metadata,Object prototype,String canonical)throws IOException {
                fixed.registry.published("能源来源");
                if(fixed.prototype!=prototype||fixed.registry.table!=registry||fixed.registry.id!=id||fixed.metadata!=metadata||!fixed.registry.canonical.equals(canonical))
                    throw GregTechBuckCodec.gap("能源来源与Store不是同固定注册用途");
            }
            @Override public void shape(Object meta)throws IOException { fixed.shape(meta); }
            @Override public void require(SemanticValue state)throws IOException {
                String problem=GregTechBuckProfile.INSTANCE.validate(GregTechMetaProfiles.values(state,GregTechBuckProfile.ID),state);
                if(!problem.isEmpty())throw GregTechBuckCodec.gap(problem);
                if(!fixed.registry.canonical.equals(club.heiqi.qz_architect.core.content.SemanticFields.text(state,"machine")))
                    throw GregTechBuckCodec.gap("能源目标不属于固定成品");
            }
            @Override public void verifyRuntime(Object meta,SemanticValue expectedState)throws IOException {
                if(expectedState==null)fixed.verifyRuntime(meta,null,null);else fixed.verifyState(meta,expectedState);
            }
        };
    }

    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return supported(prototype) ? new GregTechBuckBinding(prototype) : null; }
    GregTechBuckCodec.SourceFacts energyFacts() throws IOException { GregTechBuckCodec.SourceFacts fixed = source.require(); fixed.shape(prototype); return fixed; }
    private GregTechBuckCodec.SourceFacts source(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechBuckCodec.SourceFacts fixed = energyFacts(); fixed.definition(definition);
        if (definition.profiles.binding(GregTechBuckProfile.ID) != this) throw GregTechBuckCodec.gap("Buck缺同用途所属binding"); return fixed;
    }
    private GregTechBuckCodec.OperationFacts normal(ForgeGregTechMachines.Definition definition) throws IOException {
        source(definition); return operations.require();
    }
    public static int requireAppearance(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechMetaBindings.Binding binding = definition == null ? null : definition.profiles.binding(GregTechBuckProfile.ID);
        if (!(binding instanceof GregTechBuckBinding)) throw GregTechBuckCodec.gap("Buck外观缺固定binding");
        return ((GregTechBuckBinding) binding).source(definition).tier;
    }
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) { return definition != null && definition.prototype() == prototype && definition.profiles.binding(GregTechBuckProfile.ID) == this; }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try { normal(definition); if (definition.energyStore == null) return "Buck缺固定能源模式与Store";
            if (!definition.profiles.machineConfiguration().available()) return "Buck缺共同机器配置";
            return GregTechBuckProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechBuckProfile.ID), state);
        } catch (IOException failure) { return failure.getMessage(); }
    }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException { source(definition).shape(meta == null ? prototype : meta); return 0; }
    @Override public ForgeInventoryConstruction.Access localInventory(final ForgeGregTechMachines.Definition definition, SemanticValue state, final TileEntity tile, final Object meta) throws IOException {
        final GregTechBuckCodec.SourceFacts fixed = source(definition);
        return fixed.layout.access(() -> { source(definition).shape(meta);
            if (fixed.carrier.present(meta, fixed.registry.id, fixed.metadata, true, "Buck") != tile) throw GregTechBuckCodec.gap("Buck零槽视图不是目标载体");
        }, "Buck");
    }
    @Override public boolean localFluidSource(ForgeGregTechMachines.Definition definition, String root) { return false; }
    @Override public SemanticValue captureResources(ForgeGregTechMachines.Definition definition, NBTTagCompound raw) throws IOException { source(definition).resources(raw); return SemanticValue.properties(); }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) throws IOException { return source(definition).source(raw, slots); }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue values) throws IOException { return source(definition).configuration(meta); }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        GregTechBuckCodec.checked(value, source(definition).tier); source(definition).shape(meta == null ? prototype : meta);
        if (definition.energyStore == null) throw GregTechBuckCodec.gap("Buck缺固定能源模式与Store");
        if (meta != null) source.require().verifyRuntime(meta, null, null);
    }
    @Override public void preflightActor(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta, EntityPlayer actor) throws IOException {
        preflight(definition, value, meta); GregTechBuckCodec.OperationFacts normal = normal(definition);
        SemanticValue current = meta == null ? GregTechBuckProfile.defaults() : source.require().configuration(meta);
        if (actor != null || !value.equals(current)) normal.requireActor(meta, actor);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException { apply(definition, value, meta, null); }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta, EntityPlayer actor) throws IOException {
        preflight(definition, value, meta); normal(definition).apply(meta, value, actor); source.require().verifyRuntime(meta, value, null);
    }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {}
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        preflight(definition, value, null);
        // fresh只补构造默认，正常load后由live GUI setter应用完整目标；旧别名不能盖过新根。
        tag.removeTag("eEUT"); tag.removeTag("eAMP");
        if (!tag.hasKey("eVoltage")) tag.setInteger("eVoltage", 8);
        if (!tag.hasKey("eVoltageTier")) tag.setByte("eVoltageTier", (byte) 0);
        if (!tag.hasKey("eUsingTiers")) tag.setBoolean("eUsingTiers", false);
        if (!tag.hasKey("eAmperage")) tag.setInteger("eAmperage", 1);
    }
    @Override public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException { preflight(definition, value, null); tag.removeTag("eEUT"); tag.removeTag("eAMP"); }
}