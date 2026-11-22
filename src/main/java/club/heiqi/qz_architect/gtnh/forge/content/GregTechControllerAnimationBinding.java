package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.Collections;
import java.util.EnumSet;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechControllerAnimationProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;

/** 控制器动画配置接入既有注册快照；来源资格与工具资格分别交付。 */
public final class GregTechControllerAnimationBinding implements GregTechMetaBindings.Binding {
    private static final String ID = GregTechControllerAnimationProfile.ID;
    // 这些控制器的构造缺省均为动画开启；INSTALL先创建空载体，再以正常回调应用目标。
    private static final GregTechConfiguration.Declaration CONFIGURATION = new GregTechConfiguration.Declaration(
        Collections.singleton(ID), Collections.emptySet(), true, EnumSet.allOf(GregTechConfiguration.Role.class));
    private final Object prototype;
    private final GregTechControllerAnimationCodec.SourceFacts source;
    private final GregTechControllerAnimationCodec.OperationFacts operations;
    private final String sourceProblem, operationProblem;
    public GregTechControllerAnimationBinding() { prototype = null; source = null; operations = null; sourceProblem = operationProblem = "动画配置尚未绑定原型"; }
    private GregTechControllerAnimationBinding(Object prototype) {
        this.prototype = prototype;
        GregTechControllerAnimationCodec.SourceFacts found = null; String problem = "";
        try { found = new GregTechControllerAnimationCodec.SourceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | LinkageError failure) { problem = "动画来源不可用：" + GregTechAbi.expectedFailure(failure); }
        source = found; sourceProblem = problem;
        GregTechControllerAnimationCodec.OperationFacts normal = null; problem = "";
        if (found != null) try { normal = new GregTechControllerAnimationCodec.OperationFacts(found); }
        catch (ReflectiveOperationException | IOException | LinkageError failure) { problem = "动画正常工具不可用：" + GregTechAbi.expectedFailure(failure); }
        operations = normal; operationProblem = problem;
    }
    @Override public boolean probe(Object prototype) { return GregTechControllerAnimationCodec.descriptor(prototype) != null; }
    @Override public boolean requiredFor(Object prototype) { return probe(prototype); }
    @Override public boolean requiresConfiguration() { return true; }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return probe(prototype) ? new GregTechControllerAnimationBinding(prototype) : null; }
    @Override public GregTechConfiguration.Declaration configurationDeclaration() { return CONFIGURATION; }
    private GregTechControllerAnimationCodec.SourceFacts source(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        if (definition == null || definition.prototype() != prototype || definition.profiles.binding(ID) != this) throw GregTechControllerAnimationCodec.gap("动画配置固定用途变化");
        if (source == null) throw GregTechControllerAnimationCodec.gap(sourceProblem);
        source.require(definition, meta); return source;
    }
    private GregTechControllerAnimationCodec.OperationFacts normal(ForgeGregTechMachines.Definition definition) throws IOException {
        source(definition, null); if (operations == null) throw GregTechControllerAnimationCodec.gap(operationProblem); return operations;
    }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) { return GregTechControllerAnimationProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, ID)); }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try { normal(definition); return requiredStateProblem(definition, state); } catch (IOException failure) { return failure.getMessage(); }
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) throws IOException {
        if (slots != 2) throw GregTechControllerAnimationCodec.gap("动画控制器需要两槽布局");
        return source(definition, null).source(raw);
    }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue values) throws IOException { return source(definition, meta).configuration(meta); }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException { GregTechControllerAnimationCodec.checked(value); source(definition, meta); if (meta != null) source.configuration(meta); }
    @Override public void preflightActor(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta, EntityPlayer actor) throws IOException {
        preflight(definition, value, meta);
        GregTechControllerAnimationCodec.OperationFacts normal = normal(definition);
        SemanticValue current = meta == null ? GregTechControllerAnimationProfile.values(false) : source.configuration(meta);
        if (actor != null || !value.equals(current)) normal.requireActor(meta, actor, definition.baseType);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException { apply(definition, value, meta, null); }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta, EntityPlayer actor) throws IOException { preflight(definition, value, meta); normal(definition).apply(meta, value, actor, definition.baseType); }
    @Override public void preflightCarrierRemoval(ForgeGregTechMachines.Definition definition, TileEntity tile) throws IOException { source(definition, null).removal(definition, tile); }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {}
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        preflight(definition, value, null);
        // 新载体仅补原生构造默认；目标开关由live真人工具完成，原位保持原根。
        if (!tag.hasKey(source.key)) tag.setBoolean(source.key, source.enabledPolarity);
    }
    @Override public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException { preflight(definition, value, null); }
    @Override public void preflightReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException { preflight(definition, GregTechMetaProfiles.values(state, ID), meta); normal(definition); }
    @Override public void verifyReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        SemanticValue wanted = GregTechMetaProfiles.values(state, ID);
        preflight(definition, wanted, meta);
        if (!wanted.equals(source.configuration(meta))) throw GregTechControllerAnimationCodec.gap("动画配置重载回证不符");
    }
}
