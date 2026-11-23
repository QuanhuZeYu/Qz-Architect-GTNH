package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.LinkedHashMap;
import net.minecraft.nbt.NBTTagCompound;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechPurificationResources;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;

/** 已付周期与原生关系现场保护；只读字段不作为配置writer。 */
final class GregTechPurificationResourceFacts {
    private GregTechPurificationResourceFacts() {}
    static SemanticValue resources(NBTTagCompound raw) throws IOException {
        NBTTagCompound cycle = new NBTTagCompound();
        for (String root : GregTechPurificationResources.INSTANCE.resourceSourceFields()) if (raw.hasKey(root)) cycle.setTag(root, raw.getTag(root).copy());
        return GregTechPurificationResources.resources(ForgeSemanticNbt.project(cycle));
    }
    static final class SourceFacts {
        final GregTechPurificationFacts.SourceFacts source;
        final Map<String, Field> fields = new LinkedHashMap<>();
        private final NBTTagCompound defaults;
        private final Map<String, Object> initialScalars;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            source = new GregTechPurificationFacts.SourceFacts(prototype);
            String unit = GregTechPurificationFacts.UNIT, leaf = source.type.getName();
            if (!source.descriptor.plant) {
                add("currentRecipe", unit, nativeClass("gregtech.api.util.GTRecipe", source.type.getClassLoader()));
                add("currentRecipeChance", unit, float.class); add("effectiveParallel", unit, int.class);
                // storedFluids是getStoredFluids输入仓视图缓存，不在此重复收费；普通流体资源仍属输入仓。
            }
            switch (source.descriptor.id) {
                case 9405: add("inputFluidConsumed", leaf, long.class); break;
                case 9406: add("currentpHValue", leaf, float.class); break;
                case 9408: add("currentTemperature", leaf, long.class); add("cyclesCompleted", leaf, int.class); add("ruinedCycle", leaf, boolean.class); break;
                case 9409: add("numSwapsPerformed", leaf, int.class); add("timeUntilNextSwap", leaf, int.class);
                    add("removedTooEarly", leaf, boolean.class); add("lensCycle", leaf, nativeClass(GregTechPurificationFacts.PREFIX + "UVTreatmentLensCycle", source.type.getClassLoader())); break;
                case 9412: add("insertedStuffThisCycle", leaf, HashMap.class); add("outputMultiplier", leaf, float.class); break;
                case 9414: add("insertedCatalysts", leaf, ArrayList.class); add("correctStartIndex", leaf, int.class); break;
                default: break;
            }
            Map<String, Object> initial = new LinkedHashMap<>();
            for (Map.Entry<String, Field> entry : fields.entrySet()) {
                Object value = read(entry.getValue(), prototype);
                if (value instanceof Map) { if (!((Map<?, ?>) value).isEmpty()) throw paid(entry.getKey()); }
                else if (value instanceof ArrayList) { if (!((ArrayList<?>) value).isEmpty()) throw paid(entry.getKey()); }
                else if (value == null || value instanceof Number || value instanceof Boolean) initial.put(entry.getKey(), value);
                else throw paid(entry.getKey());
            }
            // published只核原型注册身份；标量缺省在用途固定时冻结，不随原型字段后续变化漂移。
            // 容器只固定其空态合同，绝不保存可变容器引用作为运行现场的expected。
            initialScalars = Collections.unmodifiableMap(initial);
            defaults = roots(source.saved(prototype));
            emptyLive(prototype);
        }
        void add(String name, String owner, Class<?> type) throws ReflectiveOperationException, IOException { fields.put(name, GregTechPurificationFacts.flag(source.type, name, owner, type)); }
        NBTTagCompound observe(Object meta) throws IOException { return source.saved(meta); }
        void emptyLive(Object meta) throws IOException {
            source.detached(meta); requireEmpty(observe(meta), source.descriptor.id);
            Object tile = source.carrier.tile(meta);
            if (tile != null && Boolean.TRUE.equals(call(source.active, tile))) throw GregTechPurificationFacts.gap("活动净水周期不能移除、重载或重建");
            for (Map.Entry<String, Field> entry : fields.entrySet()) {
                Object actual = read(entry.getValue(), meta), original = initialScalars.get(entry.getKey());
                if (actual instanceof Map) { if (!((Map<?, ?>) actual).isEmpty()) throw paid(entry.getKey()); }
                else if (actual instanceof ArrayList) { if (!((ArrayList<?>) actual).isEmpty()) throw paid(entry.getKey()); }
                else if ("currentRecipe".equals(entry.getKey()) || "lensCycle".equals(entry.getKey())) { if (actual != null) throw paid(entry.getKey()); }
                else if (original == null ? actual != null : !original.equals(actual)) throw paid(entry.getKey());
            }
            // Baryonic.load正常生成currentCombination；该缓存无已付催化剂时不代表资源，不复制或清理它。
        }
        void target(SemanticValue state) throws IOException {
            SemanticValue value = SemanticFields.get(SemanticFields.get(state, "resources"), GregTechPurificationResources.CYCLE);
            if (value == null) throw GregTechPurificationFacts.gap("目标缺净水周期typed资源证据");
            NBTTagCompound raw = ForgeSemanticNbt.compound(value);
            if (!value.equals(ForgeSemanticNbt.project(raw))) throw GregTechPurificationFacts.gap("目标净水周期typed资源不能完整往返");
            for (Object root : raw.func_150296_c()) if (!GregTechPurificationResources.INSTANCE.resourceSourceFields().contains(root)) throw GregTechPurificationFacts.gap("目标含未知净水周期字段：" + root);
            requireEmpty(raw, source.descriptor.id);
            NBTTagCompound retained = new NBTTagCompound();
            for (String root : GregTechPurificationResources.INSTANCE.resourceSourceFields()) {
                SemanticValue evidence = SemanticFields.get(SemanticFields.get(state, "properties"), root);
                if (evidence != null) retained.setTag(root, ForgeSemanticNbt.compound(SemanticValue.properties(SemanticValue.property(root, evidence))).getTag(root));
            }
            if (!retained.hasNoTags()) requireEmpty(retained, source.descriptor.id);
        }
        void writeNew(NBTTagCompound tag) {
            for (Object rawKey : defaults.func_150296_c()) { String key = (String) rawKey; tag.setTag(key, defaults.getTag(key).copy()); }
        }
    }
    static final class OperationFacts {
        final SourceFacts source;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source;
            method(source.source.type, "loadNBTData", source.source.descriptor.saveOwner, void.class, NBTTagCompound.class);
            source.emptyLive(source.source.registry.prototype);
        }
        void empty(Object meta) throws IOException { source.emptyLive(meta); }
    }
    private static NBTTagCompound roots(NBTTagCompound raw) {
        NBTTagCompound result = new NBTTagCompound();
        for (String key : GregTechPurificationResources.INSTANCE.resourceSourceFields()) if (raw.hasKey(key)) result.setTag(key, raw.getTag(key).copy());
        return result;
    }
    static void requireEmpty(NBTTagCompound raw, int id) throws IOException {
        for (String root : GregTechPurificationResources.INSTANCE.resourceSourceFields()) if (raw.hasKey(root)) {
            if ("insertedFluidMap".equals(root) || "insertedItems".equals(root)) {
                if (!raw.hasKey(root, 10) || !raw.getCompoundTag(root).hasNoTags()) throw paid(root);
            } else if ("mCycleState".equals(root)) {
                if (!raw.hasKey(root, 8) || !"Heating".equals(raw.getString(root))) throw paid(root);
            } else {
                GregTechPurificationFacts.numeric(raw, root);
                boolean empty;
                if ("effectiveParallel".equals(root)) empty = raw.getInteger(root) == 1;
                else if ("outputMultiplier".equals(root)) empty = Float.compare(raw.getFloat(root), 1F) == 0;
                else if ("correctStartIndex".equals(root)) empty = raw.getInteger(root) == -1;
                else if ("currentRecipeChance".equals(root) || "mCurrentpH".equals(root)) empty = Float.compare(raw.getFloat(root), 0F) == 0;
                else if ("mInputFluidConsumed".equals(root) || "mCurrentTemperature".equals(root)) empty = raw.getLong(root) == 0L;
                else if ("mRuinedCycle".equals(root)) empty = !raw.getBoolean(root);
                else if ("controlSignal".equals(root)) empty = raw.getByte(root) == 0;
                else empty = raw.getInteger(root) == 0;
                if (!empty) throw paid(root);
            }
        }
        // 这些叶的loader对缺键并不保留构造初值，故缺失也不能伪装为可恢复空态。
        if (id == 9408 && !raw.hasKey("mCycleState")) throw paid("mCycleState缺失");
        if (id == 9412 && !raw.hasKey("outputMultiplier")) throw paid("outputMultiplier缺失");
    }
    private static IOException paid(String root) { return GregTechPurificationFacts.gap("净水周期权益或历史尚非构造空态：" + root + "；完整资源保留，当前没有恢复合同"); }
}
