package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.Collections;
import java.util.EnumSet;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechNanoSplitterProfile;

/** 规则配置单一 owner；Nano 能源、连接和真实库存继续由既有资源保护负责。 */
public final class GregTechNanoSplitterBinding implements GregTechMetaBindings.Binding {
    private static final String ID = GregTechNanoSplitterProfile.ID;
    private static final GregTechConfiguration.Declaration CONFIGURATION = new GregTechConfiguration.Declaration(
        Collections.singleton(ID), Collections.emptySet(), true, EnumSet.allOf(GregTechConfiguration.Role.class));
    private final Object prototype;
    private final GregTechNanoSplitterFacts.SourceFacts source;
    private final GregTechNanoSplitterFacts.OperationFacts operations;
    private final Throwable sourceFailure, operationFailure;
    public GregTechNanoSplitterBinding() {
        prototype = null; source = null; operations = null; sourceFailure = operationFailure = null;
    }
    private GregTechNanoSplitterBinding(Object prototype) {
        this.prototype = prototype;
        GregTechNanoSplitterFacts.SourceFacts found = null; Throwable problem = null;
        try { found = new GregTechNanoSplitterFacts.SourceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | LinkageError failure) { problem = GregTechAbi.expectedFailure(failure); }
        source = found; sourceFailure = problem;
        GregTechNanoSplitterFacts.OperationFacts normal = null; problem = null;
        if (found != null) try { normal = new GregTechNanoSplitterFacts.OperationFacts(found); }
        catch (ReflectiveOperationException | IOException | LinkageError failure) { problem = GregTechAbi.expectedFailure(failure); }
        operations = normal; operationFailure = problem;
    }
    @Override public boolean probe(Object prototype) { return GregTechNanoSplitterFacts.matches(prototype); }
    @Override public boolean requiredFor(Object prototype) { return probe(prototype); }
    @Override public boolean requiresConfiguration() { return true; }
    @Override public boolean retainsSourceEvidence(String root) { return "rules".equals(root); }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) {
        return probe(prototype) ? new GregTechNanoSplitterBinding(prototype) : null;
    }
    @Override public GregTechMetaBindings.Binding bindRequiredEntry(Object prototype, GregTechMetaBindings.Binding operation) {
        if (operation instanceof GregTechNanoSplitterBinding && ((GregTechNanoSplitterBinding) operation).prototype == prototype) return operation;
        return bindEntry(prototype);
    }
    @Override public GregTechConfiguration.Declaration configurationDeclaration() { return CONFIGURATION; }
    private GregTechNanoSplitterFacts.SourceFacts source(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        if (definition == null || definition.prototype() != prototype
            || definition.profiles.binding(ID) != this && definition.profiles.requiredBinding(ID) != this)
            throw GregTechNanoSplitterFacts.gap("固定用途与来源声明不一致");
        if (source == null) {
            if (sourceFailure == null) throw GregTechNanoSplitterFacts.gap("来源尚未绑定");
            throw GregTechAbi.expectedGap("Nano 分流规则来源事实不可用", sourceFailure);
        }
        source.require(definition, meta); return source;
    }
    private GregTechNanoSplitterFacts.OperationFacts normal(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        source(definition, meta);
        if (operations == null) {
            if (operationFailure == null) throw GregTechNanoSplitterFacts.gap("正常配置尚未绑定");
            throw GregTechAbi.expectedGap("Nano 分流规则正常加载不可用", operationFailure);
        }
        return operations;
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) throws IOException {
        return source(definition, null).capture(raw);
    }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue value) throws IOException {
        return source(definition, meta).configuration(meta);
    }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try {
            source(definition, null);
            // 原声明始终持有自己的完整语义校验；替换操作不能省略规则或借 ghost 注册为实物。
            GregTechNanoSplitterFacts.encode(GregTechMetaProfiles.values(state, ID));
            return "";
        } catch (IOException failure) { return failure.getMessage(); }
    }
    @Override public boolean supportsCreativeDirectConfiguration(ForgeGregTechMachines.Definition definition) { return true; }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        normal(definition, meta).preflight(value);
    }
    @Override public void preflightActor(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta, EntityPlayer actor) throws IOException {
        GregTechNanoSplitterFacts.OperationFacts fixed = normal(definition, meta); fixed.preflight(value);
        if (meta == null || !value.equals(source.configuration(meta))) fixed.requireActor(meta, actor, definition.baseType);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        apply(definition, value, meta, null);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta, EntityPlayer actor) throws IOException {
        normal(definition, meta).apply(meta, value, actor, definition.baseType);
    }
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        preflight(definition, value, null);
        tag.setTag("rules", GregTechNanoSplitterFacts.encode(value));
    }
    @Override public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        write(definition, value, tag);
    }
    @Override public void preflightReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        preflight(definition, GregTechMetaProfiles.values(state, ID), meta);
    }
    @Override public void verifyReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        SemanticValue wanted = GregTechMetaProfiles.values(state, ID);
        preflight(definition, wanted, meta);
        if (!wanted.equals(source.configuration(meta))) throw new IOException("Nano 分流规则重载后完整回证不符");
    }
}
