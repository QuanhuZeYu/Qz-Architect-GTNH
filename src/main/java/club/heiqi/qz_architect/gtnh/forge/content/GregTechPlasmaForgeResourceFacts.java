package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import net.minecraft.nbt.NBTTagCompound;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechPlasmaForgeResources;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;

/** 冷机连续运行资源；原始typed根先保留，再裁决是否可恢复。 */
final class GregTechPlasmaForgeResourceFacts {
    private GregTechPlasmaForgeResourceFacts() {}
    static NBTTagCompound roots(NBTTagCompound raw) throws IOException {
        if (raw == null) throw GregTechPlasmaForgeFacts.gap("连续运行来源NBT缺席");
        NBTTagCompound result = new NBTTagCompound();
        for (String root : GregTechPlasmaForgeResources.INSTANCE.resourceSourceFields()) if (raw.hasKey(root)) result.setTag(root, raw.getTag(root).copy());
        return result;
    }
    static SemanticValue resources(NBTTagCompound raw) throws IOException { return GregTechPlasmaForgeResources.resources(ForgeSemanticNbt.project(roots(raw))); }
    static void requireCold(NBTTagCompound raw) throws IOException {
        // 构造discount=1；load缺根却读0。只有显式LONG0/DOUBLE1可作无优惠冷态，不能把缺根或历史异常免费补正。
        if (!raw.hasKey(GregTechPlasmaForgeResources.RUNNING, 4) || !raw.hasKey(GregTechPlasmaForgeResources.DISCOUNT, 6)
            || raw.getLong(GregTechPlasmaForgeResources.RUNNING) != 0L
            || Double.doubleToRawLongBits(raw.getDouble(GregTechPlasmaForgeResources.DISCOUNT)) != Double.doubleToRawLongBits(1.0D))
            throw GregTechPlasmaForgeFacts.gap("连续运行资源仅支持显式LONG0/DOUBLE1冷态；其它原值完整保留并报告能力缺口");
    }
    static void requireColdLive(GregTechPlasmaForgeFacts.Source source, Object meta) throws IOException {
        source.noLease(meta);
        if (Boolean.TRUE.equals(call(source.active, source.carrier.tile(meta)))) throw GregTechPlasmaForgeFacts.gap("活动锻炉不能按冷机配置、移除或重载");
        NBTTagCompound saved = source.saved(meta); requireCold(saved);
        if (!Long.valueOf(saved.getLong(GregTechPlasmaForgeResources.RUNNING)).equals(read(source.running, meta))
            || !Double.valueOf(saved.getDouble(GregTechPlasmaForgeResources.DISCOUNT)).equals(read(source.discount, meta)))
            throw GregTechPlasmaForgeFacts.gap("连续运行只读字段与原生保存不一致");
    }
    static final class Source {
        final GregTechPlasmaForgeFacts.Source source;
        Source(Object prototype) throws ReflectiveOperationException, IOException {
            source = new GregTechPlasmaForgeFacts.Source(prototype);
            cold(prototype);
        }
        void cold(Object meta) throws IOException {
            requireColdLive(source, meta);
        }
        NBTTagCompound observe(Object meta) throws IOException {
            // 先返回完整资源；lease资格在observeConfiguration阶段独立诊断，避免擦掉已取得的资源。
            return source.saved(meta);
        }
        void target(SemanticValue state) throws IOException {
            SemanticValue value = SemanticFields.get(SemanticFields.get(state, "resources"), GregTechPlasmaForgeResources.CONTINUITY);
            if (value == null) throw GregTechPlasmaForgeFacts.gap("目标缺连续运行typed资源证据");
            NBTTagCompound raw = ForgeSemanticNbt.compound(value);
            if (!value.equals(ForgeSemanticNbt.project(raw))) throw GregTechPlasmaForgeFacts.gap("连续运行typed资源不能完整往返");
            for (Object key : raw.func_150296_c()) if (!GregTechPlasmaForgeResources.INSTANCE.resourceSourceFields().contains(key)) throw GregTechPlasmaForgeFacts.gap("未知连续运行资源根：" + key);
            requireCold(raw);
            NBTTagCompound retained = new NBTTagCompound();
            for (String root : GregTechPlasmaForgeResources.INSTANCE.resourceSourceFields()) {
                SemanticValue evidence = SemanticFields.get(SemanticFields.get(state, "properties"), root);
                if (evidence != null) retained.setTag(root, ForgeSemanticNbt.compound(SemanticValue.properties(SemanticValue.property(root, evidence))).getTag(root));
            }
            if (!retained.hasNoTags()) requireCold(retained);
        }
        void writeNew(NBTTagCompound tag) {
            tag.setLong(GregTechPlasmaForgeResources.RUNNING, 0L); tag.setDouble(GregTechPlasmaForgeResources.DISCOUNT, 1.0D);
        }
    }
    static final class Operations {
        final Source source;
        Operations(Source source) throws ReflectiveOperationException, IOException {
            this.source = source;
            method(source.source.type, "loadNBTData", GregTechPlasmaForgeFacts.TYPE, void.class, NBTTagCompound.class);
            source.cold(source.source.registry.prototype);
        }
        void cold(Object meta) throws IOException { source.cold(meta); }
    }
}
