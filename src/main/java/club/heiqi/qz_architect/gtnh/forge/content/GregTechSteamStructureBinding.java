package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Collections;
import java.util.EnumSet;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechSteamStructureProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 仅31084结构版本；同机保持原MTE，新载体由既有恢复入口正常load。 */
final class GregTechSteamStructureBinding implements GregTechMetaBindings.Binding {
    private static final String ID = GregTechSteamStructureProfile.ID;
    private static final String TYPE = "gregtech.common.tileentities.machines.multi.steam.MTESteamMixer";
    private static final String CANONICAL = "gtpp.multimachine.steam.mixer";
    private static final GregTechConfiguration.Declaration CONFIGURATION = new GregTechConfiguration.Declaration(
        Collections.singleton(ID), Collections.emptySet(), true,
        EnumSet.of(GregTechConfiguration.Role.RESTORE_PLACEMENT, GregTechConfiguration.Role.RESTORE_FINAL));
    private final Object prototype;
    private final SourceFacts source;
    private final OperationFacts operations;
    private final Throwable sourceFailure, operationFailure;

    GregTechSteamStructureBinding() { prototype = null; source = null; operations = null; sourceFailure = operationFailure = null; }
    private GregTechSteamStructureBinding(Object prototype) {
        this.prototype = prototype;
        SourceFacts found = null; Throwable problem = null;
        try { found = new SourceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | LinkageError failure) { problem = expectedFailure(failure); }
        source = found; sourceFailure = problem;
        OperationFacts normal = null; problem = null;
        if (found != null) try { normal = new OperationFacts(found); }
        catch (ReflectiveOperationException | IOException | LinkageError failure) { problem = expectedFailure(failure); }
        operations = normal; operationFailure = problem;
    }
    @Override public boolean probe(Object prototype) { return prototype != null && TYPE.equals(prototype.getClass().getName()); }
    @Override public boolean requiredFor(Object prototype) { return probe(prototype); }
    @Override public boolean requiresConfiguration() { return true; }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return probe(prototype) ? new GregTechSteamStructureBinding(prototype) : null; }
    @Override public GregTechMetaBindings.Binding bindRequiredEntry(Object prototype, GregTechMetaBindings.Binding operation) {
        return operation instanceof GregTechSteamStructureBinding ? operation : bindEntry(prototype);
    }
    @Override public GregTechConfiguration.Declaration configurationDeclaration() { return CONFIGURATION; }
    private SourceFacts source(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        if (definition == null || definition.prototype() != prototype
            || definition.profiles.binding(ID) != this && definition.profiles.requiredBinding(ID) != this) throw gap("固定用途变化");
        if (source == null) throw expectedGap("GT蒸汽结构来源不可用", sourceFailure);
        source.require(definition, meta); return source;
    }
    private OperationFacts normal(ForgeGregTechMachines.Definition definition) throws IOException {
        source(definition, null);
        if (operations == null) throw expectedGap("GT蒸汽结构正常恢复不可用", operationFailure);
        return operations;
    }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try { source(definition, null).checked(GregTechMetaProfiles.values(state, ID)); return ""; }
        catch (IOException failure) { return failure.getMessage(); }
    }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try { normal(definition); return requiredStateProblem(definition, state); }
        catch (IOException failure) { return failure.getMessage(); }
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) throws IOException {
        if (slots != 2) throw gap("需要两槽实物布局");
        return source(definition, null).decode(raw);
    }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue value) throws IOException {
        return source(definition, meta).configuration(meta);
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        SourceFacts fixed = source(definition, meta); fixed.checked(value);
        if (meta != null) fixed.configuration(meta);
    }
    private void sameRevision(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        preflight(definition, value, meta); normal(definition);
        if (meta == null) return;
        source.carrier.live(meta, 31084, definition.baseType, true, "蒸汽结构配置");
        if (!value.equals(source.configuration(meta))) throw gap("原位结构版本不同且原生没有正常setter；须经新载体恢复");
    }
    @Override public void preflightActor(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta, EntityPlayer actor) throws IOException {
        sameRevision(definition, value, meta);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        if (meta == null) throw gap("配置缺少现场MTE");
        // 相同版本保持全部现场runtime和资源；不同版本不能用整NBT load模拟配置setter。
        sameRevision(definition, value, meta);
    }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {}
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        preflight(definition, value, null); normal(definition);
        tag.setInteger("revision", GregTechSteamStructureProfile.revision(value));
    }
    @Override public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        preflight(definition, value, null);
        throw gap("原位结构配置仅允许同版本正常apply，拒绝原位load");
    }
    @Override public void preflightReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        if (!CONFIGURATION.reloadRoles.contains(role)) throw gap("结构恢复角色不符");
        preflight(definition, GregTechMetaProfiles.values(state, ID), meta); normal(definition);
    }
    @Override public void verifyReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        if (!CONFIGURATION.reloadRoles.contains(role)) throw gap("结构回证角色不符");
        SemanticValue wanted = GregTechMetaProfiles.values(state, ID);
        preflight(definition, wanted, meta);
        if (!wanted.equals(source.configuration(meta))) throw gap("结构版本正常load回证不符");
    }
    private static final class SourceFacts {
        final Class<?> type;
        final GregTechMetaFacts.Registry registry;
        final GregTechMetaFacts.Carrier carrier;
        final Method save, slots;
        final Field revision;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            type = prototype.getClass();
            if (!GregTechStandardControllerType.STEAM.equals(type.getSuperclass().getName())) throw gap("精确父链变化");
            registry = GregTechMetaFacts.registry(prototype, TYPE, 31084, CANONICAL, "蒸汽结构");
            carrier = GregTechMetaFacts.carrier(type);
            save = method(type, "saveNBTData", TYPE, void.class, NBTTagCompound.class);
            slots = GregTechInventoryAbi.size(type, GregTechMetaFacts.COMMON);
            revision = type.getDeclaredField("revision");
            if (revision.getDeclaringClass() != type || revision.getType() != int.class || !Modifier.isPrivate(revision.getModifiers())
                || Modifier.isStatic(revision.getModifiers()) || Modifier.isFinal(revision.getModifiers())) throw gap("结构版本只读字段ABI变化");
            revision.setAccessible(true);
            shape(prototype);
            if (current(prototype) != 1) throw gap("原型结构版本不再为1");
        }
        void shape(Object meta) throws IOException {
            if (meta == null || meta.getClass() != type || !Integer.valueOf(2).equals(call(slots, meta))) throw gap("精确运行类或两槽布局变化");
        }
        void require(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
            registry.published("蒸汽结构");
            if (definition.prototype() != registry.prototype || definition.id != 31084) throw gap("固定Definition身份变化");
            Object actual = meta == null ? registry.prototype : meta;
            shape(actual);
            if (!CANONICAL.equals(call(registry.name, actual))) throw gap("运行canonical变化");
            carrier.present(actual, 31084, definition.baseType, true, "蒸汽结构");
        }
        SemanticValue checked(SemanticValue value) throws IOException {
            String problem = GregTechSteamStructureProfile.INSTANCE.validate(value);
            if (!problem.isEmpty()) throw gap(problem);
            return value;
        }
        SemanticValue decode(NBTTagCompound raw) throws IOException {
            if (raw.hasKey("revision") && !raw.hasKey("revision", 3)) throw gap("来源revision须为INT，坏类型缺少适配能力");
            // 原生按revision>=1选main、否则old；本仓只接住构造1及旧load缺根0的可达域。
            // 其他整数并非原生损坏，仍保留来源并报告本项能力缺口，不能归一成0/1。
            return checked(GregTechSteamStructureProfile.values(raw.hasKey("revision") ? raw.getInteger("revision") : 0));
        }
        int current(Object meta) throws IOException { return ((Integer) read(revision, meta)).intValue(); }
        SemanticValue configuration(Object meta) throws IOException {
            shape(meta);
            SemanticValue value = checked(GregTechSteamStructureProfile.values(current(meta)));
            NBTTagCompound raw = new NBTTagCompound(); call(save, meta, raw);
            if (!raw.hasKey("revision", 3) || !value.equals(decode(raw))) throw gap("结构字段与原生保存回证不符");
            return value;
        }
    }
    private static final class OperationFacts {
        final Method load;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            load = method(source.type, "loadNBTData", TYPE, void.class, NBTTagCompound.class);
        }
    }
    private static ForgeBlockContent.HostEncodingGap gap(String detail) { return new ForgeBlockContent.HostEncodingGap("GT蒸汽结构：" + detail); }
}
