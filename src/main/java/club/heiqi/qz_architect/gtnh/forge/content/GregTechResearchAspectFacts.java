package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import net.minecraft.nbt.NBTTagCompound;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechResearchAspectProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;

/** 来源事实与操作资格分开冻结；private 字段仅用于现场只读保护。 */
final class GregTechResearchAspectFacts {
    static final String TYPE = "gregtech.common.tileentities.machines.multi.MTEResearchCompleter";
    static final String BASE = "gregtech.api.metatileentity.implementations.MTEEnhancedMultiBlockBase";
    // mLength 为结构扫描缓存，不属于本资源或配置。
    static final String COST = GregTechResearchAspectProfile.COST, ABSORBED = GregTechResearchAspectProfile.ABSORBED;
    private GregTechResearchAspectFacts() {}
    static boolean matches(Object prototype) { return prototype != null && TYPE.equals(prototype.getClass().getName()); }
    static ForgeBlockContent.HostEncodingGap gap(String problem) { return new ForgeBlockContent.HostEncodingGap("研究完成器aspect资源：" + problem); }
    static NBTTagCompound zero() {
        NBTTagCompound aspects = new NBTTagCompound(); aspects.setInteger(COST, 0); aspects.setInteger(ABSORBED, 0); return aspects;
    }
    static SemanticValue resource(NBTTagCompound raw) throws IOException {
        if (raw == null) throw gap("来源 NBT 缺席");
        NBTTagCompound aspects = zero();
        if (raw.hasKey(COST)) aspects.setTag(COST, raw.getTag(COST).copy());
        if (raw.hasKey(ABSORBED)) aspects.setTag(ABSORBED, raw.getTag(ABSORBED).copy());
        return GregTechResearchAspectProfile.resources(ForgeSemanticNbt.project(aspects));
    }
    static void requireZeroSource(NBTTagCompound raw) throws IOException {
        if (raw == null) throw gap("来源 NBT 缺席");
        requireZeroRoot(raw, COST); requireZeroRoot(raw, ABSORBED);
    }
    private static void requireZeroRoot(NBTTagCompound raw, String root) throws IOException {
        if (raw.hasKey(root) && !raw.hasKey(root, 3)) throw gap(root + " 必须为 INT，完整原证据已保留");
        if (raw.getInteger(root) != 0) throw gap("当前恢复域仅支持 recipeAspectCost 与 aspectsAbsorbed 均为零；非零完整资源已保留，尚无已付aspect的供取与恢复能力");
    }
    static final class SourceFacts {
        final Class<?> type;
        final GregTechMetaFacts.Registry registry;
        final GregTechMetaFacts.Carrier carrier;
        final Field cost, absorbed;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            if (!matches(prototype)) throw gap("未声明的精确叶");
            type = prototype.getClass();
            if (!BASE.equals(type.getSuperclass().getName())) throw gap("精确直接父类变化");
            registry = GregTechMetaFacts.registry(prototype, TYPE, 13001, "research_completer", "研究完成器");
            carrier = GregTechMetaFacts.carrier(type);
            cost = privateInt(type, COST); absorbed = privateInt(type, ABSORBED);
            method(type, "saveNBTData", TYPE, void.class, NBTTagCompound.class);
        }
        void require(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
            registry.published("研究完成器");
            if (definition == null || definition.prototype() != registry.prototype || definition.id != registry.id) throw gap("固定用途身份变化");
            Object actual = meta == null ? registry.prototype : meta;
            if (actual.getClass() != type || !registry.canonical.equals(call(registry.name, actual))) throw gap("精确运行身份变化");
            carrier.present(actual, registry.id, definition.baseType, true, "研究完成器");
        }
        NBTTagCompound snapshot(Object meta) throws IOException {
            if (meta == null || meta.getClass() != type) throw gap("精确运行类变化");
            NBTTagCompound aspects = new NBTTagCompound();
            aspects.setInteger(COST, (Integer) read(cost, meta)); aspects.setInteger(ABSORBED, (Integer) read(absorbed, meta));
            return aspects;
        }
        void requireZeroLive(Object meta) throws IOException { requireZeroSource(snapshot(meta)); }
        void requireTarget(SemanticValue state) throws IOException {
            SemanticValue aspects = SemanticFields.get(SemanticFields.get(state, "resources"), GregTechResearchAspectProfile.ASPECTS);
            if (aspects == null) throw gap("目标缺少完整aspect资源");
            NBTTagCompound restored;
            try { restored = ForgeSemanticNbt.compound(aspects); }
            catch (IOException invalid) { throw gap("目标aspect资源不是可恢复 compound"); }
            if (!aspects.equals(ForgeSemanticNbt.project(restored))) throw gap("目标aspect typed NBT 无法无损往返");
            if (restored.func_150296_c().size() != 2 || !restored.hasKey(COST, 3) || !restored.hasKey(ABSORBED, 3))
                throw gap("目标aspect资源须精确完整持有两根 INT");
            requireZeroSource(restored);
            NBTTagCompound evidence = new NBTTagCompound();
            SemanticValue properties = SemanticFields.get(state, "properties");
            for (String root : new String[] { COST, ABSORBED }) {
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
    private static Field privateInt(Class<?> type, String name) throws ReflectiveOperationException, IOException {
        // 精确叶即最近 owner；拒绝继承、隐藏和字段 flags 漂移，不提供任何写入口。
        Field field = type.getDeclaredField(name);
        int flags = field.getModifiers();
        if (!TYPE.equals(field.getDeclaringClass().getName()) || field.getType() != int.class
            || !Modifier.isPrivate(flags) || Modifier.isStatic(flags) || Modifier.isFinal(flags)) throw gap("private int 字段声明变化：" + name);
        field.setAccessible(true); return field;
    }
}
