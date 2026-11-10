package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAlignmentProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMultiblockProfile;

/** 标准焦炉两个固定配置角色；资源与本体marker由所属库存/流体模块负责。 */
public final class GregTechCokeConfigurationBinding implements GregTechMetaBindings.Binding {
    private final Object prototype;
    private final boolean alignment;
    private final String profile, sourceProblem, operationProblem;
    private final GregTechCokeConfigurationCodec.SourceFacts source;
    private final GregTechCokeConfigurationCodec.OperationFacts operations;
    private GregTechCokeConfigurationBinding(Object prototype, boolean alignment) {
        this.prototype = prototype; this.alignment = alignment; profile = alignment ? GregTechAlignmentProfile.ID : GregTechMultiblockProfile.ID;
        GregTechCokeConfigurationCodec.SourceFacts observed = null; GregTechCokeConfigurationCodec.OperationFacts normal = null; String problem = "";
        try { observed = new GregTechCokeConfigurationCodec.SourceFacts(prototype, alignment); }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError unavailable) { problem = "Coke配置来源事实不可用：" + GregTechAbi.expectedFailure(unavailable); }
        source = observed; sourceProblem = problem;
        if (observed != null) try { normal = new GregTechCokeConfigurationCodec.OperationFacts(observed); }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError unavailable) { problem = "Coke正常玩家配置ABI不可用：" + GregTechAbi.expectedFailure(unavailable); }
        operations = normal; operationProblem = problem;
    }
    public static boolean supported(Object prototype) { return GregTechCokeConfigurationCodec.supported(prototype); }
    public static GregTechMetaBindings.Binding alignment(Object prototype) { return supported(prototype) ? new GregTechCokeConfigurationBinding(prototype, true) : null; }
    public static GregTechMetaBindings.Binding multiblock(Object prototype) { return supported(prototype) ? new GregTechCokeConfigurationBinding(prototype, false) : null; }
    @Override public GregTechCoverContent.SidePolicy coverSidePolicy(Object prototype) {
        return this.prototype == prototype ? GregTechCoverContent.SidePolicy.NONE : null;
    }
    @Override public boolean probe(Object prototype) { return this.prototype == prototype && supported(prototype); }
    private GregTechCokeConfigurationCodec.SourceFacts source(ForgeGregTechMachines.Definition definition) throws IOException {
        if (source == null) throw GregTechCokeConfigurationCodec.gap(sourceProblem); source.definition(definition, this, profile); return source;
    }
    private GregTechCokeConfigurationCodec.OperationFacts normal(ForgeGregTechMachines.Definition definition) throws IOException {
        source(definition); if (operations == null) throw GregTechCokeConfigurationCodec.gap(operationProblem); return operations;
    }
    /** 供共同放置门禁使用，只检查本用途身份/正常载体，不依赖setter、库存或运行结果。 */
    public static void requireShape(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        GregTechMetaBindings.Binding binding = definition.profiles.binding(GregTechAlignmentProfile.ID);
        if (!(binding instanceof GregTechCokeConfigurationBinding) || !((GregTechCokeConfigurationBinding) binding).alignment) throw GregTechCokeConfigurationCodec.gap("Coke缺少本用途固定姿态角色");
        GregTechCokeConfigurationCodec.SourceFacts fixed = ((GregTechCokeConfigurationBinding) binding).source(definition); fixed.layout(meta == null ? fixed.prototype : meta);
    }
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) { return definition != null && definition.prototype() == prototype && definition.profiles.binding(profile) == this; }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try { source(definition).target(GregTechMetaProfiles.values(state, profile), null); return ""; }
        catch (IOException unavailable) { return unavailable.getMessage(); }
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) throws IOException { return source(definition).capture(raw); }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue values) throws IOException { return source(definition).current(meta); }
    @Override public boolean localFluidSource(ForgeGregTechMachines.Definition definition, String root) {
        // 父待产物只属运行根，不得被通用FluidName/Amount扫描误认初装资源；其它根交本体资源owner。
        return alignment || root == null || !(root.startsWith("mOutputItem") || root.startsWith("mOutputFluid"));
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException { source(definition).target(values, meta); normal(definition); }
    @Override public void preflightActor(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta, EntityPlayer actor) throws IOException {
        preflight(definition, values, meta);
        World world = actor == null ? null : actor.worldObj;
        if (meta != null) world = source(definition).live(meta).getWorldObj();
        GregTechActors.require(world, actor);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException { throw GregTechCokeConfigurationCodec.gap("Coke正常玩家配置需要本次请求的真实操作者"); }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta, EntityPlayer actor) throws IOException {
        preflightActor(definition, values, meta, actor); normal(definition).apply(meta, values, actor);
    }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {}
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException { preflight(definition, values, null); normal(definition).writeNew(tag); }
    @Override public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException {
        preflight(definition, values, null); // 保留fresh真实别名、配方记忆及六项现场配置，实际变化沿正常setter。
    }
}
