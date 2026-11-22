package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import net.minecraft.nbt.NBTTagCompound;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechRocketFuelProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;

/** 来源事实与操作资格分开冻结；protected 字段仅用于现场只读保护。 */
final class GregTechRocketFuelFacts {
    static final String TYPE = "gtPlusPlus.xmod.gregtech.common.tileentities.machines.multi.production.MTELargeRocketEngine";
    static final String BASE = "gtPlusPlus.xmod.gregtech.api.metatileentity.implementations.base.GTPPMultiBlockBase";
    static final String TICKS = GregTechRocketFuelProfile.TICKS, RATE = GregTechRocketFuelProfile.RATE;
    private GregTechRocketFuelFacts() {}
    static boolean matches(Object prototype) { return prototype != null && TYPE.equals(prototype.getClass().getName()); }
    static ForgeBlockContent.HostEncodingGap gap(String problem) { return new ForgeBlockContent.HostEncodingGap("大型火箭引擎燃料资源：" + problem); }
    static NBTTagCompound zero() {
        NBTTagCompound fuel = new NBTTagCompound(); fuel.setInteger(TICKS, 0); fuel.setInteger(RATE, 0); return fuel;
    }
    static SemanticValue resource(NBTTagCompound raw) throws IOException {
        if (raw == null) throw gap("来源 NBT 缺席");
        NBTTagCompound fuel = zero();
        if (raw.hasKey(TICKS)) fuel.setTag(TICKS, raw.getTag(TICKS).copy());
        if (raw.hasKey(RATE)) fuel.setTag(RATE, raw.getTag(RATE).copy());
        return GregTechRocketFuelProfile.resources(ForgeSemanticNbt.project(fuel));
    }
    static void requireZeroSource(NBTTagCompound raw) throws IOException {
        if (raw == null) throw gap("来源 NBT 缺席");
        requireZeroRoot(raw, TICKS); requireZeroRoot(raw, RATE);
    }
    private static void requireZeroRoot(NBTTagCompound raw, String root) throws IOException {
        if (raw.hasKey(root) && !raw.hasKey(root, 3)) throw gap(root + " 必须为 INT，完整原证据已保留");
        if (raw.getInteger(root) != 0) throw gap("当前恢复域仅支持 freeFuelTicks 与 euProduction 均为零；非零完整资源已保留，包含原生可加载的负值及残留历史速率");
    }
    static final class SourceFacts {
        final Class<?> type;
        final GregTechMetaFacts.Registry registry;
        final GregTechMetaFacts.Carrier carrier;
        final Field ticks, rate;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            if (!matches(prototype)) throw gap("未声明的精确叶");
            type = prototype.getClass();
            if (!BASE.equals(type.getSuperclass().getName())) throw gap("精确直接父类变化");
            registry = GregTechMetaFacts.registry(prototype, TYPE, 996, "gtpp.multimachine.rocketengine", "大型火箭引擎");
            carrier = GregTechMetaFacts.carrier(type);
            ticks = protectedInt(type, TICKS); rate = protectedInt(type, RATE);
            method(type, "saveNBTData", TYPE, void.class, NBTTagCompound.class);
        }
        void require(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
            registry.published("大型火箭引擎");
            if (definition == null || definition.prototype() != registry.prototype || definition.id != registry.id) throw gap("固定用途身份变化");
            Object actual = meta == null ? registry.prototype : meta;
            if (actual.getClass() != type || !registry.canonical.equals(call(registry.name, actual))) throw gap("精确运行身份变化");
            carrier.present(actual, registry.id, definition.baseType, true, "大型火箭引擎");
        }
        NBTTagCompound snapshot(Object meta) throws IOException {
            if (meta == null || meta.getClass() != type) throw gap("精确运行类变化");
            NBTTagCompound fuel = new NBTTagCompound();
            fuel.setInteger(TICKS, (Integer) read(ticks, meta)); fuel.setInteger(RATE, (Integer) read(rate, meta));
            return fuel;
        }
        void requireZeroLive(Object meta) throws IOException { requireZeroSource(snapshot(meta)); }
        void requireTarget(SemanticValue state) throws IOException {
            SemanticValue fuel = SemanticFields.get(SemanticFields.get(state, "resources"), GregTechRocketFuelProfile.FUEL);
            if (fuel == null) throw gap("目标缺少完整燃料资源");
            NBTTagCompound restored;
            try { restored = ForgeSemanticNbt.compound(fuel); }
            catch (IOException invalid) { throw gap("目标燃料资源不是可恢复 compound"); }
            if (!fuel.equals(ForgeSemanticNbt.project(restored))) throw gap("目标燃料 typed NBT 无法无损往返");
            if (restored.func_150296_c().size() != 2 || !restored.hasKey(TICKS, 3) || !restored.hasKey(RATE, 3))
                throw gap("目标燃料资源须精确完整持有两根 INT");
            requireZeroSource(restored);
            NBTTagCompound evidence = new NBTTagCompound();
            SemanticValue properties = SemanticFields.get(state, "properties");
            for (String root : new String[] { TICKS, RATE }) {
                SemanticValue value = SemanticFields.get(properties, root);
                if (value != null) {
                    // 借 compound decoder 保留精确原根类型，不能用数值转换吞掉坏类型。
                    SemanticValue wrapper = SemanticValue.properties(SemanticValue.property(root, value));
                    evidence.setTag(root, ForgeSemanticNbt.compound(wrapper).getTag(root));
                }
            }
            requireZeroSource(evidence);
        }
    }
    static final class OperationFacts {
        final SourceFacts source;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source;
            method(source.type, "loadNBTData", TYPE, void.class, NBTTagCompound.class);
            source.requireZeroLive(source.registry.prototype);
        }
        void requireZero(Object meta) throws IOException { source.requireZeroLive(meta); }
    }
    private static Field protectedInt(Class<?> type, String name) throws ReflectiveOperationException, IOException {
        // 精确叶即最近 owner；拒绝继承、隐藏和字段 flags 漂移，不提供任何写入口。
        Field field = type.getDeclaredField(name);
        int flags = field.getModifiers();
        if (!TYPE.equals(field.getDeclaringClass().getName()) || field.getType() != int.class
            || !Modifier.isProtected(flags) || Modifier.isStatic(flags) || Modifier.isFinal(flags)) throw gap("protected int 字段声明变化：" + name);
        field.setAccessible(true); return field;
    }
}
