package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.storage.binary.ValueCodec;

/** ME输出cache是尚未入网的真实产物；drive及其分区模板只归普通库存，不在这里展开。 */
public final class GregTechMEOutputResources {
    public static final String ITEM_RESOURCE = "me_item_output_cache", FLUID_RESOURCE = "me_fluid_output_cache";
    private GregTechMEOutputResources() {}
    public static String resourceKey(boolean item) { return item ? ITEM_RESOURCE : FLUID_RESOURCE; }

    public static SemanticValue empty(boolean item) { return value(item, Collections.emptyList()); }

    public static SemanticValue entry(SemanticValue template, long amount) {
        if (amount <= 0) throw bad("ME输出缓存数量必须为正LONG");
        return SemanticValue.properties(SemanticValue.property("template", template),
            SemanticValue.property("amount", SemanticValue.longValue(amount)));
    }

    /** 捕获可合并原生同完整键条目；正式资源只有一种唯一有序表达。 */
    public static SemanticValue canonical(boolean item, List<SemanticValue> entries) {
        return canonical(item, value(item, entries));
    }
    public static SemanticValue canonical(boolean item, SemanticValue cache) {
        List<SemanticValue> entries = new ArrayList<>();
        for (Map.Entry<Key, Long> held : read(item, cache, false).entrySet())
            entries.add(entry(held.getKey().template, held.getValue()));
        return value(item, entries);
    }
    private static SemanticValue value(boolean item, List<SemanticValue> entries) {
        return SemanticValue.properties(SemanticValue.property("medium", SemanticValue.text(item ? "item" : "fluid")),
            SemanticValue.property("contents", SemanticValue.list(entries)));
    }

    public static String validate(boolean item, SemanticValue cache) {
        try { read(item, cache, true); return ""; }
        catch (IllegalArgumentException | ArithmeticException invalid) { return invalid.getMessage(); }
    }
    public static Map<SemanticValue, Long> totals(boolean item, SemanticValue cache) {
        Map<SemanticValue, Long> totals = new LinkedHashMap<>();
        for (Map.Entry<Key, Long> held : read(item, cache, true).entrySet())
            totals.put(held.getKey().template, held.getValue());
        return Collections.unmodifiableMap(totals);
    }
    public static List<Material> materials(boolean item, SemanticValue cache) {
        Map<SemanticValue, Long> totals = totals(item, cache);
        if (item) return GregTechDigitalChestProfile.materials(totals);
        List<Material> materials = new ArrayList<>();
        for (Map.Entry<SemanticValue, Long> held : totals.entrySet()) {
            try { materials.add(GregTechFluidMaterials.material(held.getKey(), held.getValue())); }
            catch (IOException invalid) { throw new IllegalArgumentException("ME输出流体完整材料键无法编码", invalid); }
        }
        return Collections.unmodifiableList(materials);
    }

    private static Map<Key, Long> read(boolean item, SemanticValue cache, boolean requireCanonical) {
        if (!only(cache, "medium", "contents") || !(item ? "item" : "fluid").equals(SemanticFields.text(cache, "medium")))
            throw bad("ME输出缓存需要明确媒介与完整contents");
        SemanticValue contents = SemanticFields.get(cache, "contents");
        if (contents == null || contents.type != SemanticValue.Type.LIST) throw bad("ME输出缓存contents不是LIST");
        Map<Key, Long> totals = new TreeMap<>();
        Key previous = null;
        long total = 0;
        for (SemanticValue held : contents.list()) {
            if (!only(held, "template", "amount")) throw bad("ME输出缓存条目字段无效");
            SemanticValue amount = SemanticFields.get(held, "amount"), template = SemanticFields.get(held, "template");
            if (amount == null || amount.type != SemanticValue.Type.LONG || amount.bits() <= 0)
                throw bad("ME输出缓存数量必须为正LONG");
            validateTemplate(item, template);
            Key key = new Key(template);
            if (requireCanonical && previous != null && previous.compareTo(key) >= 0)
                throw bad("ME输出缓存完整键必须唯一且按规范字节升序");
            // 原cache计数器还有总量LONG；跨不同键的总和也必须可表示。
            total = Math.addExact(total, amount.bits());
            totals.put(key, Math.addExact(totals.getOrDefault(key, 0L), amount.bits()));
            previous = key;
        }
        return totals;
    }
    private static void validateTemplate(boolean item, SemanticValue template) {
        // 单件物品复用数字箱完整材料键，数量只由外层LONG维护；damage与完整data均参与身份。
        if (item) { GregTechDigitalChestProfile.validateItem(template); return; }
        String problem = GregTechMetaResources.fluidProblem(template);
        if (!problem.isEmpty()) throw bad(problem);
        if (SemanticFields.integer(template, "amount", -1) != 1) throw bad("ME输出流体模板必须为单件");
        // 准入与报价复用同一完整材料编码边界，含工作集、编码长度与嵌套深度；不另设cache限额。
        try { GregTechFluidMaterials.data(template); }
        catch (IOException invalid) { throw new IllegalArgumentException("ME输出流体模板无法形成完整材料键：" + invalid.getMessage(), invalid); }
    }

    /** ValueCodec保留全部类型和值；不使用hash或toString代替完整键，排序与合并采用同一身份。 */
    private static final class Key implements Comparable<Key> {
        final SemanticValue template;
        final byte[] bytes;
        Key(SemanticValue template) {
            this.template = template;
            try {
                ByteArrayOutputStream buffer = new ByteArrayOutputStream();
                ValueCodec.write(new DataOutputStream(buffer), template);
                bytes = buffer.toByteArray();
            } catch (IOException invalid) { throw new IllegalArgumentException("ME输出完整键无法规范编码", invalid); }
        }
        @Override public int compareTo(Key other) {
            int length = Math.min(bytes.length, other.bytes.length);
            for (int i = 0; i < length; i++) {
                int order = Integer.compare(bytes[i] & 255, other.bytes[i] & 255);
                if (order != 0) return order;
            }
            return Integer.compare(bytes.length, other.bytes.length);
        }
    }
    private static boolean only(SemanticValue value, String... names) {
        return value != null && value.type == SemanticValue.Type.PROPERTIES
            && value.propertyValues().keySet().equals(new LinkedHashSet<>(Arrays.asList(names)));
    }
    private static IllegalArgumentException bad(String message) { return new IllegalArgumentException(message); }
}
