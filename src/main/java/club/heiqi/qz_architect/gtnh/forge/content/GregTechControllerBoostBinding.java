package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Collections;
import java.util.EnumSet;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechControllerBoostProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;

/** 两机GUI直接写公开开关；预热仅供观察核验，原生运行进度仍归现场MTE。 */
public final class GregTechControllerBoostBinding implements GregTechMetaBindings.Binding {
    private static final String ID = GregTechControllerBoostProfile.ID;
    // reload角色沿既有组合求交；同MTE直配由标准控制器唯一owner负责。
    private static final GregTechConfiguration.Declaration CONFIGURATION = new GregTechConfiguration.Declaration(
        Collections.singleton(ID), Collections.emptySet(), true, EnumSet.allOf(GregTechConfiguration.Role.class));
    private final Object prototype;
    private final SourceFacts source;
    private final OperationFacts operations;
    private final String sourceProblem, operationProblem;

    public GregTechControllerBoostBinding() { prototype = null; source = null; operations = null; sourceProblem = operationProblem = "增益配置尚未绑定原型"; }
    private GregTechControllerBoostBinding(Object prototype) {
        this.prototype = prototype;
        SourceFacts found = null; String problem = "";
        try { found = new SourceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | LinkageError failure) { problem = "增益来源不可用：" + expectedFailure(failure); }
        source = found; sourceProblem = problem;
        OperationFacts normal = null; problem = "";
        if (found != null) try { normal = new OperationFacts(found); }
        catch (ReflectiveOperationException | IOException | LinkageError failure) { problem = "增益正常操作不可用：" + expectedFailure(failure); }
        operations = normal; operationProblem = problem;
    }
    @Override public boolean probe(Object value) { return Kind.find(value) != null; }
    @Override public boolean requiredFor(Object value) { return probe(value); }
    @Override public boolean requiresConfiguration() { return true; }
    @Override public GregTechMetaBindings.Binding bindEntry(Object value) { return probe(value) ? new GregTechControllerBoostBinding(value) : null; }
    @Override public GregTechConfiguration.Declaration configurationDeclaration() { return CONFIGURATION; }
    private SourceFacts source(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        if (definition == null || definition.prototype() != prototype || definition.profiles.binding(ID) != this) throw gap("增益配置固定用途变化");
        if (source == null) throw gap(sourceProblem);
        source.require(definition, meta); return source;
    }
    private OperationFacts normal(ForgeGregTechMachines.Definition definition) throws IOException {
        source(definition, null); if (operations == null) throw gap(operationProblem); return operations;
    }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        return GregTechControllerBoostProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, ID), state);
    }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try { normal(definition); return requiredStateProblem(definition, state); } catch (IOException failure) { return failure.getMessage(); }
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) throws IOException {
        if (slots != 2) throw gap("增益控制器需要两槽布局");
        return source(definition, null).source(raw);
    }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue values) throws IOException {
        return source(definition, meta).configuration(meta);
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        checked(value); source(definition, meta); if (meta != null) source.configuration(meta);
    }
    @Override public void preflightActor(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta, EntityPlayer actor) throws IOException {
        preflight(definition, value, meta);
        OperationFacts normal = normal(definition);
        SemanticValue current = meta == null ? GregTechControllerBoostProfile.values(false) : source.configuration(meta);
        if (actor != null || !value.equals(current)) normal.requireActor(meta, actor, definition.baseType);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException { apply(definition, value, meta, null); }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta, EntityPlayer actor) throws IOException {
        preflight(definition, value, meta); normal(definition).apply(meta, value, actor, definition.baseType);
    }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {}
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        preflight(definition, value, null);
        // 新载体load缺根会把构造1F改成0F；只补缺席默认，不回放来源预热。
        if (!tag.hasKey(source.kind.key)) tag.setBoolean(source.kind.key, false);
        if (!tag.hasKey(source.kind.warm)) tag.setFloat(source.kind.warm, 1F);
    }
    @Override public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException { preflight(definition, value, null); }
    @Override public void preflightReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        preflight(definition, GregTechMetaProfiles.values(state, ID), meta); normal(definition);
    }
    @Override public void verifyReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        SemanticValue wanted = GregTechMetaProfiles.values(state, ID);
        preflight(definition, wanted, meta);
        if (!wanted.equals(source.configuration(meta))) throw gap("增益配置重载回证不符");
    }

    private enum Kind {
        FRIDGE("MTEEndothermicFridge", 15518, "multimachine.endothermichfridge", "fluidDraining", "isCryoEnabled", "speedBoost"),
        HEARTH("MTEExothermicHearth", 15517, "multimachine.exothermichearth", "pyro", "isPyroSupplied", "parallelModifier");
        final String type, machine, key, flag, warm;
        final int id;
        Kind(String simpleType, int id, String machine, String key, String flag, String warm) {
            type = "gregtech.common.tileentities.machines.multi." + simpleType; this.id = id; this.machine = machine;
            this.key = key; this.flag = flag; this.warm = warm;
        }
        static Kind find(Object value) {
            if (value == null) return null;
            for (Kind kind : values()) if (kind.type.equals(value.getClass().getName())) return kind;
            return null;
        }
    }
    private static final class SourceFacts {
        final GregTechStandardController controller;
        final Class<?> type;
        final Kind kind;
        final GregTechMetaFacts.Registry registry;
        final GregTechMetaFacts.Carrier carrier;
        final Field enabled, warm;
        final Method save;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            kind = Kind.find(prototype);
            if (kind == null || !GregTechStandardController.supported(prototype)) throw gap("增益控制器未准入标准控制器合同");
            controller = new GregTechStandardController(prototype); type = prototype.getClass();
            registry = GregTechMetaFacts.registry(prototype, kind.type, kind.id, kind.machine, "控制器增益");
            carrier = GregTechMetaFacts.carrier(type);
            enabled = type.getDeclaredField(kind.flag);
            int flags = enabled.getModifiers();
            if (enabled.getType() != boolean.class || !Modifier.isPublic(flags) || Modifier.isStatic(flags) || Modifier.isFinal(flags)) throw gap("增益公开开关声明变化");
            warm = type.getDeclaredField(kind.warm); flags = warm.getModifiers();
            if (warm.getType() != float.class || !Modifier.isPrivate(flags) || Modifier.isStatic(flags) || Modifier.isFinal(flags)) throw gap("增益只读预热字段声明变化");
            warm.setAccessible(true);
            save = method(type, "saveNBTData", kind.type, void.class, NBTTagCompound.class);
            method(type, "loadNBTData", kind.type, void.class, NBTTagCompound.class);
            if (!GregTechControllerBoostProfile.values(false).equals(configuration(prototype)) || !Float.valueOf(1F).equals(read(warm, prototype))) throw gap("增益控制器构造默认值变化");
        }
        void require(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
            controller.require(definition, meta);
            Object value = meta == null ? controller.prototype : meta;
            if (!registry.canonical.equals(call(registry.name, value))) throw gap("增益控制器运行身份变化");
            carrier.present(value, registry.id, definition.baseType, true, "控制器增益");
        }
        SemanticValue source(NBTTagCompound raw) throws IOException {
            if (!raw.hasKey(kind.key)) return GregTechControllerBoostProfile.values(false);
            if (!raw.hasKey(kind.key, 1) || raw.getByte(kind.key) < 0 || raw.getByte(kind.key) > 1) throw gap("增益开关须为BOOLEAN BYTE：" + kind.key);
            return GregTechControllerBoostProfile.values(raw.getBoolean(kind.key));
        }
        SemanticValue configuration(Object meta) throws IOException {
            if (meta == null || meta.getClass() != type) throw gap("增益精确运行类变化");
            NBTTagCompound raw = new NBTTagCompound(); call(save, meta, raw);
            if (!raw.hasKey(kind.key) || !raw.hasKey(kind.warm, 5)) throw gap("增益控制器原生保存缺开关或预热根");
            SemanticValue actual = source(raw);
            if (!actual.equals(GregTechControllerBoostProfile.values((Boolean) read(enabled, meta)))
                || Float.floatToIntBits(raw.getFloat(kind.warm)) != Float.floatToIntBits((Float) read(warm, meta))) throw gap("增益字段与原生保存不符");
            return actual;
        }
    }
    private static final class OperationFacts {
        final SourceFacts source;
        final Field enabled;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source;
            enabled = source.type.getField(source.kind.flag);
            if (enabled.getDeclaringClass() != source.type || !enabled.equals(source.enabled)) throw gap("增益GUI公开写入口变化");
        }
        void requireActor(Object meta, EntityPlayer actor, int metadata) throws IOException {
            if (meta == null) GregTechActors.require(actor == null ? null : actor.worldObj, actor);
            else live(meta, actor, metadata);
        }
        private TileEntity live(Object meta, EntityPlayer actor, int metadata) throws IOException {
            TileEntity tile = source.carrier.live(meta, source.registry.id, metadata, false, "控制器增益");
            GregTechActors.require(tile.getWorldObj(), actor); return tile;
        }
        void apply(Object meta, SemanticValue wanted, EntityPlayer actor, int metadata) throws IOException {
            if (wanted.equals(source.configuration(meta))) return;
            TileEntity tile = live(meta, actor, metadata);
            NBTTagCompound before = new NBTTagCompound(); tile.writeToNBT(before);
            // 精确265 GUI的BooleanSyncValue直接赋这两个public boolean；不通过NBT重载改变运行缓存。
            try { enabled.setBoolean(meta, SemanticFields.flag(wanted, "enabled")); }
            catch (IllegalAccessException failure) { throw gap("增益公开开关写入失败：" + expectedFailure(failure)); }
            SemanticValue actual = source.configuration(meta);
            if (live(meta, actor, metadata) != tile) throw gap("增益操作改变载体");
            NBTTagCompound after = new NBTTagCompound(); tile.writeToNBT(after);
            before.removeTag(source.kind.key); after.removeTag(source.kind.key);
            if (!wanted.equals(actual) || !before.equals(after)) throw gap("增益操作改变所属开关以外的持久状态");
            ((IInventory) meta).markDirty();
        }
    }
    private static void checked(SemanticValue value) throws IOException {
        String problem = GregTechControllerBoostProfile.INSTANCE.validate(value); if (!problem.isEmpty()) throw gap(problem);
    }
    private static IOException gap(String problem) { return GregTechMetaFacts.gap("GT控制器增益：" + problem); }
}
