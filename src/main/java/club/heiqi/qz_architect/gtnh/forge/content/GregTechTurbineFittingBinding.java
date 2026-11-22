package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.Collections;
import java.util.EnumSet;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechTurbineFittingProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;

/** 控制器涡轮松紧配置接入既有注册快照；来源资格与工具资格分别交付。 */
public final class GregTechTurbineFittingBinding implements GregTechMetaBindings.Binding {
    private static final String ID = GregTechTurbineFittingProfile.ID;
    // 原位仅以正常工具差量配置；恢复新载体时保留构造缺省false。
    private static final GregTechConfiguration.Declaration CONFIGURATION = new GregTechConfiguration.Declaration(
        Collections.singleton(ID), Collections.emptySet(), true, EnumSet.allOf(GregTechConfiguration.Role.class));
    private final Object prototype;
    private final GregTechTurbineFittingCodec.SourceFacts source;
    private final GregTechTurbineFittingCodec.OperationFacts operations;
    private final String sourceProblem, operationProblem;
    public GregTechTurbineFittingBinding() { prototype = null; source = null; operations = null; sourceProblem = operationProblem = "涡轮松紧配置尚未绑定原型"; }
    private GregTechTurbineFittingBinding(Object prototype) {
        this.prototype = prototype;
        GregTechTurbineFittingCodec.SourceFacts found = null; String problem = "";
        try { found = new GregTechTurbineFittingCodec.SourceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | LinkageError failure) { problem = "涡轮松紧来源不可用：" + GregTechAbi.expectedFailure(failure); }
        source = found; sourceProblem = problem;
        GregTechTurbineFittingCodec.OperationFacts normal = null; problem = "";
        if (found != null) try { normal = new GregTechTurbineFittingCodec.OperationFacts(found); }
        catch (ReflectiveOperationException | IOException | LinkageError failure) { problem = "涡轮松紧正常工具不可用：" + GregTechAbi.expectedFailure(failure); }
        operations = normal; operationProblem = problem;
    }
    @Override public boolean probe(Object prototype) { return GregTechTurbineFittingCodec.descriptor(prototype) != null; }
    @Override public boolean requiredFor(Object prototype) { return probe(prototype); }
    @Override public boolean requiresConfiguration() { return true; }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return probe(prototype) ? new GregTechTurbineFittingBinding(prototype) : null; }
    @Override public GregTechConfiguration.Declaration configurationDeclaration() { return CONFIGURATION; }
    private GregTechTurbineFittingCodec.SourceFacts source(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        if (definition == null || definition.prototype() != prototype || definition.profiles.binding(ID) != this) throw GregTechTurbineFittingCodec.gap("涡轮松紧配置固定用途变化");
        if (source == null) throw GregTechTurbineFittingCodec.gap(sourceProblem);
        source.require(definition, meta); return source;
    }
    private GregTechTurbineFittingCodec.OperationFacts normal(ForgeGregTechMachines.Definition definition) throws IOException {
        source(definition, null); if (operations == null) throw GregTechTurbineFittingCodec.gap(operationProblem); return operations;
    }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) { return GregTechTurbineFittingProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, ID)); }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try { normal(definition); return requiredStateProblem(definition, state); } catch (IOException failure) { return failure.getMessage(); }
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) throws IOException {
        if (slots != 2) throw GregTechTurbineFittingCodec.gap("涡轮松紧控制器需要两槽布局");
        return source(definition, null).source(raw);
    }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue values) throws IOException { return source(definition, meta).configuration(meta); }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException { GregTechTurbineFittingCodec.checked(value); source(definition, meta); if (meta != null) source.configuration(meta); }
    @Override public void preflightActor(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta, EntityPlayer actor) throws IOException {
        preflight(definition, value, meta);
        GregTechTurbineFittingCodec.OperationFacts normal = normal(definition);
        normal.preflight(meta, value);
        SemanticValue current = meta == null ? GregTechTurbineFittingProfile.values(false) : source.configuration(meta);
        if (actor != null || !value.equals(current)) normal.requireActor(meta, actor, definition.baseType);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException { apply(definition, value, meta, null); }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta, EntityPlayer actor) throws IOException { preflight(definition, value, meta); normal(definition).apply(meta, value, actor, definition.baseType); }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {}
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        preflight(definition, value, null);
        // 新载体仅补原生构造默认；目标开关由live真人工具完成，原位保持原根。
        if (!tag.hasKey(GregTechTurbineFittingCodec.KEY)) tag.setBoolean(GregTechTurbineFittingCodec.KEY, false);
    }
    @Override public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException { preflight(definition, value, null); }
    @Override public void preflightReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        SemanticValue wanted = GregTechMetaProfiles.values(state, ID);
        preflight(definition, wanted, meta); normal(definition).preflight(meta, wanted);
    }
    @Override public void verifyReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        SemanticValue wanted = GregTechMetaProfiles.values(state, ID);
        preflight(definition, wanted, meta);
        if (!wanted.equals(source.configuration(meta))) throw GregTechTurbineFittingCodec.gap("涡轮松紧配置重载回证不符");
    }
}
