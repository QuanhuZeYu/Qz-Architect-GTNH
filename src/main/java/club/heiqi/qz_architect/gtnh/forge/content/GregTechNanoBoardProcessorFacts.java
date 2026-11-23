package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.fluids.FluidStack;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechNanoBoardProcessorProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;

/** 板处理的配置 setter 与已付流体缓冲相互独立；不调用 flushTank 或整机 load。 */
final class GregTechNanoBoardProcessorFacts {
    static final String TYPE = "gregtech.common.tileentities.machines.multi.nanochip.modules.MTEBoardProcessorModule",
        NAME = "multimachine.nanochipmodule.boadprocessor";
    static final int NATIVE_ID = 9506;
    private GregTechNanoBoardProcessorFacts() {}
    // 原生 ABI 缺席不妨碍保留来源里的已付 typed 根；此投影不读取任何原型事实。
    static SemanticValue rawResources(NBTTagCompound raw) throws IOException {
        NBTTagCompound selected = new NBTTagCompound();
        for (String key : GregTechNanoBoardProcessorProfile.Resources.ROOTS) if (raw.hasKey(key)) selected.setTag(key, raw.getTag(key).copy());
        return GregTechNanoBoardProcessorProfile.Resources.resources(ForgeSemanticNbt.project(selected));
    }
    static boolean matches(Object prototype) { return prototype != null && TYPE.equals(prototype.getClass().getName()); }
    static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap("Nano 板处理：" + message); }
    static final class SourceFacts {
        final Class<?> type;
        final GregTechMetaFacts.Registry registry;
        final GregTechMetaFacts.Carrier carrier;
        final Method save, get;
        final Field[] buffers;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            if (!matches(prototype)) throw gap("未声明的精确叶"); type = prototype.getClass();
            if (!GregTechNanoModuleFacts.BASE.equals(type.getSuperclass().getName())) throw gap("直接父类变化");
            registry = GregTechMetaFacts.registry(prototype, TYPE, NATIVE_ID, NAME, "Nano 板处理"); carrier = GregTechMetaFacts.carrier(type);
            save = method(type, "saveNBTData", TYPE, void.class, NBTTagCompound.class);
            get = method(type, "getAutoFlushPercentage", TYPE, int.class);
            List<Field> fields = new ArrayList<>();
            fields.add(declared(type, "storedFluidStack", FluidStack.class)); fields.add(declared(type, "fluidAmount", int.class));
            fields.add(declared(type, "impurityFluidStack", FluidStack.class)); fields.add(declared(type, "impurityFluidAmount", int.class));
            fields.add(declared(type, "processedItems", int.class)); buffers = fields.toArray(new Field[0]);
            Method capacity = method(type, "getCapacity", TYPE, int.class);
            if (!Integer.valueOf(1000000).equals(call(capacity, prototype))) throw gap("板处理独立流体容量变化");
            if (!GregTechNanoBoardProcessorProfile.values(100).equals(configuration(prototype))) throw gap("板处理原型构造默认变化");
        }
        void require(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
            registry.published("Nano 板处理");
            if (definition == null || definition.prototype() != registry.prototype || definition.id != NATIVE_ID) throw gap("固定用途身份变化");
            Object actual = meta == null ? registry.prototype : meta;
            if (actual.getClass() != type || !NAME.equals(call(registry.name, actual))) throw gap("精确运行类或命名变化");
            carrier.present(actual, NATIVE_ID, definition.baseType, true, "Nano 板处理");
        }
        SemanticValue capture(NBTTagCompound raw) throws IOException {
            if (!raw.hasKey("automationPercentage", 3)) throw gap("来源缺少完整 automationPercentage INT");
            return GregTechNanoBoardProcessorProfile.values(raw.getInteger("automationPercentage"));
        }
        NBTTagCompound saved(Object meta) throws IOException {
            if (meta == null || meta.getClass() != type) throw gap("读取需要精确运行叶");
            NBTTagCompound raw = new NBTTagCompound(); call(save, meta, raw); return raw;
        }
        SemanticValue configuration(Object meta) throws IOException {
            SemanticValue value = capture(saved(meta));
            if (!value.equals(GregTechNanoBoardProcessorProfile.values((Integer) call(get, meta)))) throw gap("正常 getter 与保存配置不符");
            return value;
        }
        SemanticValue resource(NBTTagCompound raw) throws IOException { return rawResources(raw); }
        void requireEmpty(NBTTagCompound raw) throws IOException {
            for (String key : new String[] {"fluidAmount", "impurityFluidAmount", "processedItems"}) {
                if (!raw.hasKey(key, 3)) throw gap("来源缺少完整缓冲 INT：" + key);
                if (raw.getInteger(key) != 0) throw gap("非空流体或已付处理权益尚无完整迁移合同，保留资源：" + key);
            }
            for (String key : new String[] {"storedFluid", "impurityFluid"}) {
                if (!raw.hasKey(key, 8)) throw gap("来源缺少完整流体身份：" + key);
                if (!raw.getString(key).isEmpty()) throw gap("残留流体身份尚无完整迁移合同，保留资源：" + key);
            }
        }
        void requireTarget(SemanticValue state) throws IOException {
            SemanticValue buffers = SemanticFields.get(SemanticFields.get(state, "resources"), GregTechNanoBoardProcessorProfile.Resources.KEY);
            if (buffers == null) throw gap("目标缺少完整板处理缓冲资源");
            NBTTagCompound raw = ForgeSemanticNbt.compound(buffers);
            for (Object key : raw.func_150296_c()) if (!GregTechNanoBoardProcessorProfile.Resources.ROOTS.contains(key)) throw gap("目标含未获空态恢复资格的缓冲字段：" + key);
            requireEmpty(raw);
            // 正式空资源不能掩盖保留原根中的已付权益；缺根/错型沿原生必写合同拒绝。
            SemanticValue properties = SemanticFields.get(state, "properties");
            if (properties == null || properties.type != SemanticValue.Type.PROPERTIES) throw gap("目标缺少完整的保留来源 properties");
            NBTTagCompound retained = ForgeSemanticNbt.compound(properties);
            requireEmpty(retained);
        }
        SemanticValue liveResource(Object meta) throws IOException {
            NBTTagCompound raw = new NBTTagCompound();
            NBTTagCompound saved = saved(meta);
            for (String key : GregTechNanoBoardProcessorProfile.Resources.ROOTS) if (saved.hasKey(key)) raw.setTag(key, saved.getTag(key).copy());
            Object stored = read(buffers[0], meta), impurity = read(buffers[2], meta);
            if (stored != null) raw.setTag("liveStoredFluidStack", ((FluidStack) stored).writeToNBT(new NBTTagCompound()));
            if (impurity != null) raw.setTag("liveImpurityFluidStack", ((FluidStack) impurity).writeToNBT(new NBTTagCompound()));
            return GregTechNanoBoardProcessorProfile.Resources.resources(ForgeSemanticNbt.project(raw));
        }
        void emptyLive(Object meta) throws IOException {
            NBTTagCompound saved = saved(meta);
            NBTTagCompound selected = new NBTTagCompound();
            for (String key : GregTechNanoBoardProcessorProfile.Resources.ROOTS) if (saved.hasKey(key)) selected.setTag(key, saved.getTag(key).copy());
            requireEmpty(selected);
            for (Field field : buffers) {
                Object value = read(field, meta);
                if (field.getType() == int.class ? !Integer.valueOf(0).equals(value) : value != null) throw gap("现场缓冲尚未为空：" + field.getName());
            }
        }
        Object[] snapshot(Object meta) throws IOException {
            Object[] values = new Object[buffers.length + 1];
            for (int index = 0; index < buffers.length; index++) values[index] = read(buffers[index], meta);
            values[buffers.length] = liveResource(meta); return values;
        }
        void verify(Object meta, Object[] before) throws IOException {
            Object[] after = snapshot(meta);
            for (int index = 0; index < buffers.length; index++)
                if (buffers[index].getType().isPrimitive() ? !java.util.Objects.equals(before[index], after[index]) : before[index] != after[index])
                    throw new IOException("Nano 板处理正常 setter 改变了缓冲：" + buffers[index].getName());
            if (!before[buffers.length].equals(after[buffers.length])) throw new IOException("Nano 板处理正常 setter 改变了完整流体标签或数量");
        }
    }
    static final class Operations {
        final SourceFacts source; final Method set;
        Operations(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source; set = method(source.type, "setAutoFlushPercentage", TYPE, void.class, int.class);
        }
        void apply(Object meta, SemanticValue value, EntityPlayer actor, int metadata) throws IOException {
            if (value.equals(source.configuration(meta))) return;
            TileEntity tile = source.carrier.live(meta, NATIVE_ID, metadata, false, "Nano 板处理"); GregTechActors.require(tile.getWorldObj(), actor);
            Object[] before = source.snapshot(meta);
            call(set, meta, SemanticFields.integer(value, "automationPercentage", 100)); source.verify(meta, before);
            if (!value.equals(source.configuration(meta))) throw new IOException("Nano 板处理正常 setter 读回不符");
        }
    }
    static final class ResourceOperations {
        final SourceFacts source;
        ResourceOperations(SourceFacts source) throws IOException { this.source = source; source.emptyLive(source.registry.prototype); }
        void empty(Object meta) throws IOException { source.emptyLive(meta); }
    }
    static void values(SemanticValue value) throws IOException {
        String problem = GregTechNanoBoardProcessorProfile.INSTANCE.validate(value); if (!problem.isEmpty()) throw gap(problem);
    }
    static Field declared(Class<?> type, String name, Class<?> fieldType) throws ReflectiveOperationException, IOException {
        Field field = type.getDeclaredField(name);
        if (!TYPE.equals(field.getDeclaringClass().getName()) || field.getType() != fieldType || Modifier.isStatic(field.getModifiers())) throw gap("字段声明变化：" + name);
        field.setAccessible(true); return field;
    }
    static Object meta(TileEntity tile) throws IOException {
        if (tile == null) throw gap("载体缺席");
        try { return tile.getClass().getMethod("getMetaTileEntity").invoke(tile); }
        catch (ReflectiveOperationException failure) { throw new IOException("Nano 板处理载体读取失败", ForgeGregTechMachines.cause(failure)); }
    }
}
