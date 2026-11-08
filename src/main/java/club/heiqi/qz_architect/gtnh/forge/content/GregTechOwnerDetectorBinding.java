package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechOwnerDetectorProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;

/** 同用途玩家检测器的注册、正常工具和零资源布局闭包。 */
public final class GregTechOwnerDetectorBinding implements GregTechMetaBindings.Binding {
    public static final String TYPE = GregTechOwnerDetectorCodec.TYPE;
    private final Object prototype;
    private final GregTechOwnerDetectorCodec.SourceFacts source;
    private final GregTechOwnerDetectorCodec.OperationFacts operations;
    private final String sourceProblem, operationProblem;
    public GregTechOwnerDetectorBinding() { prototype = null; source = null; operations = null; sourceProblem = operationProblem = "玩家检测器尚未绑定原型"; }
    private GregTechOwnerDetectorBinding(Object prototype) {
        this.prototype = prototype; GregTechOwnerDetectorCodec.SourceFacts fixed = null; String problem = "";
        try { fixed = new GregTechOwnerDetectorCodec.SourceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError failure) { problem = "玩家检测器来源不可用：" + ForgeGregTechMachines.cause(failure); }
        source = fixed; sourceProblem = problem; GregTechOwnerDetectorCodec.OperationFacts normal = null;
        if (fixed != null) try { normal = new GregTechOwnerDetectorCodec.OperationFacts(fixed); }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError failure) { problem = "玩家检测器正常工具不可用：" + ForgeGregTechMachines.cause(failure); }
        operations = normal; operationProblem = problem;
    }
    public static boolean supported(Object prototype) { return prototype != null && TYPE.equals(prototype.getClass().getName()); }
    @Override public boolean probe(Object prototype) { return supported(prototype); }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return supported(prototype) ? new GregTechOwnerDetectorBinding(prototype) : null; }
    private GregTechOwnerDetectorCodec.SourceFacts sourceFacts() throws IOException { if (source == null) throw GregTechOwnerDetectorCodec.gap(sourceProblem); source.shape(prototype); return source; }
    private GregTechOwnerDetectorCodec.SourceFacts source(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechOwnerDetectorCodec.SourceFacts fixed = sourceFacts(); fixed.definition(definition);
        if (definition.profiles.binding(GregTechOwnerDetectorProfile.ID) != this) throw GregTechOwnerDetectorCodec.gap("玩家检测器缺同用途所属binding"); return fixed;
    }
    private GregTechOwnerDetectorCodec.OperationFacts normal(ForgeGregTechMachines.Definition definition) throws IOException {
        source(definition); if (operations == null) throw GregTechOwnerDetectorCodec.gap(operationProblem); return operations;
    }
    public static int requireAppearance(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechMetaBindings.Binding binding = definition == null ? null : definition.profiles.binding(GregTechOwnerDetectorProfile.ID);
        if (!(binding instanceof GregTechOwnerDetectorBinding)) throw GregTechOwnerDetectorCodec.gap("玩家检测器外观缺固定binding");
        ((GregTechOwnerDetectorBinding) binding).source(definition); return GregTechOwnerDetectorProfile.TIER;
    }
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) { return definition != null && definition.prototype() == prototype && definition.profiles.binding(GregTechOwnerDetectorProfile.ID) == this; }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try { normal(definition);
            if (!definition.profiles.machineConfiguration().available()) return "玩家检测器缺共同机器配置";
            return GregTechOwnerDetectorProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechOwnerDetectorProfile.ID), state);
        } catch (IOException failure) { return failure.getMessage(); }
    }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException { source(definition).shape(meta == null ? prototype : meta); return 0; }
    @Override public ForgeInventoryConstruction.Access localInventory(final ForgeGregTechMachines.Definition definition, SemanticValue state, final TileEntity tile, final Object meta) throws IOException {
        final GregTechOwnerDetectorCodec.SourceFacts fixed = source(definition);
        return fixed.layout.access(() -> { source(definition).shape(meta);
            if (fixed.carrier.present(meta, fixed.registry.id, fixed.layout.metadata, true, "玩家检测器") != tile) throw GregTechOwnerDetectorCodec.gap("玩家检测器零槽视图不是目标载体");
        }, "玩家检测器");
    }
    @Override public boolean localFluidSource(ForgeGregTechMachines.Definition definition, String root) { return false; }
    @Override public SemanticValue captureResources(ForgeGregTechMachines.Definition definition, NBTTagCompound raw) throws IOException { source(definition).resources(raw); return SemanticValue.properties(); }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) throws IOException { return source(definition).source(raw, slots); }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue values) throws IOException { return source(definition).shape(meta); }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        GregTechOwnerDetectorCodec.checked(value); source(definition).shape(meta == null ? prototype : meta);
    }
    @Override public void preflightActor(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta, EntityPlayer actor) throws IOException {
        preflight(definition, value, meta); GregTechOwnerDetectorCodec.OperationFacts normal = normal(definition);
        SemanticValue current = meta == null ? GregTechOwnerDetectorProfile.values(true) : source.shape(meta);
        if (actor != null || !value.equals(current)) normal.requireActor(meta, actor);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException { apply(definition, value, meta, null); }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta, EntityPlayer actor) throws IOException {
        preflight(definition, value, meta); normal(definition).apply(meta, value, actor);
    }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {}
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        preflight(definition, value, null);
        // fresh载体保构造true；目标模式由live工具切换，首次tick再从目标owner派生UUID。
        if (!tag.hasKey("eInterDim")) tag.setBoolean("eInterDim", true);
        tag.setString("eUUID", "");
    }
    @Override public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException { preflight(definition, value, null); }
}
