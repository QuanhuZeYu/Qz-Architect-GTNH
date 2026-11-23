package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import net.minecraft.nbt.NBTTagCompound;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechQuantumForceProfile.Resources;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;

/** 运行流体增益的独立资源事实；外置催化仓扫描列表不是控制器持有量。 */
final class GregTechQuantumForceResourceFacts {
    static final String TYPE = GregTechQuantumForceFacts.TYPE;
    private GregTechQuantumForceResourceFacts() {}
    static boolean matches(Object prototype) { return GregTechQuantumForceFacts.matches(prototype); }
    static club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap gap(String detail) { return GregTechQuantumForceFacts.gap("已付运行增益：" + detail); }
    static SemanticValue resource(NBTTagCompound raw) throws IOException {
        if (raw == null) throw gap("来源NBT缺席");
        NBTTagCompound pair = new NBTTagCompound();
        for (String root : Resources.INSTANCE.resourceSourceFields()) pair.setTag(root, raw.hasKey(root) ? raw.getTag(root).copy() : new net.minecraft.nbt.NBTTagByte((byte) 0));
        return Resources.resources(ForgeSemanticNbt.project(pair));
    }
    static void requireZeroSource(NBTTagCompound raw) throws IOException {
        if (raw == null) throw gap("来源NBT缺席");
        for (String root : Resources.INSTANCE.resourceSourceFields()) {
            if (raw.hasKey(root) && !raw.hasKey(root, 1)) throw gap("原flag不是精确BYTE，完整typed资源已保留");
            if (raw.getBoolean(root)) throw gap("运行流体许可已取得，完整资源已保留，当前无付费增益恢复能力");
        }
    }
    static final class SourceFacts {
        final Class<?> type;
        final GregTechMetaFacts.Registry registry;
        final GregTechMetaFacts.Carrier carrier;
        final Field fermium, neptunium;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            if (!matches(prototype)) throw gap("未声明的精确叶"); type = prototype.getClass();
            if (!"gregtech.api.metatileentity.implementations.MTEExtendedPowerMultiBlockBase".equals(type.getSuperclass().getName())) throw gap("直接父类变化");
            registry = GregTechMetaFacts.registry(prototype, TYPE, 31151, "quantumforcetransformer.controller.tier.single", "量子运行增益"); carrier = GregTechMetaFacts.carrier(type);
            fermium = GregTechQuantumForceFacts.declared(type, "doFermium", boolean.class, Modifier.PRIVATE, false);
            neptunium = GregTechQuantumForceFacts.declared(type, "doNeptunium", boolean.class, Modifier.PRIVATE, false);
        }
        void require(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
            registry.published("量子运行增益");
            if (definition == null || definition.prototype() != registry.prototype || definition.id != registry.id) throw gap("固定用途变化");
            Object actual = meta == null ? registry.prototype : meta;
            if (actual.getClass() != type || !registry.canonical.equals(call(registry.name, actual))) throw gap("精确现场身份变化");
            carrier.present(actual, registry.id, definition.baseType, true, "量子运行增益");
        }
        NBTTagCompound snapshot(Object meta) throws IOException {
            if (meta == null || meta.getClass() != type) throw gap("精确运行类变化");
            NBTTagCompound raw = new NBTTagCompound(); raw.setBoolean("doFermium", (Boolean) read(fermium, meta)); raw.setBoolean("doNeptunium", (Boolean) read(neptunium, meta)); return raw;
        }
        void requireZeroLive(Object meta) throws IOException { requireZeroSource(snapshot(meta)); }
        void requireTarget(SemanticValue state) throws IOException {
            SemanticValue values = SemanticFields.get(SemanticFields.get(state, "resources"), Resources.KEY);
            if (values == null) throw gap("目标缺完整运行资源");
            NBTTagCompound pair = ForgeSemanticNbt.compound(values);
            if (!values.equals(ForgeSemanticNbt.project(pair)) || pair.func_150296_c().size() != 2 || !pair.hasKey("doFermium", 1) || !pair.hasKey("doNeptunium", 1)) throw gap("目标须无损持有两个精确BYTE许可");
            requireZeroSource(pair);
            SemanticValue properties = SemanticFields.get(state, "properties"); if (properties != null) requireZeroSource(ForgeSemanticNbt.compound(properties));
        }
    }
    static final class OperationFacts {
        final SourceFacts source;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source; method(source.type, "loadNBTData", TYPE, void.class, NBTTagCompound.class); source.requireZeroLive(source.registry.prototype);
        }
        void requireZero(Object meta) throws IOException { source.requireZeroLive(meta); }
    }
}
