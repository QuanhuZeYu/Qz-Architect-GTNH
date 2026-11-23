package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 分流规则只表达玩家配置；过滤物品是幽灵模板，不贡献材料或真实库存。 */
public final class GregTechNanoSplitterProfile implements GregTechInvariantProfile {
    public static final String ID = "gregtech:nano_splitter_rules";
    public static final int FILTER_SLOTS = 16;
    public static final GregTechNanoSplitterProfile INSTANCE = new GregTechNanoSplitterProfile();
    private static final Set<String> BASIC = keys("inputs", "outputs", "enabled", "filters"),
        REDSTONE = keys("inputs", "outputs", "enabled", "filters", "channel", "level"),
        ITEM = keys("identity", "count", "damage", "has_nbt", "properties");
    private GregTechNanoSplitterProfile() {}
    @Override public Set<String> sourceFields() { return Collections.singleton("rules"); }
    // 规则和模板只读且变换复用原值，输入树由 Core 线性包络持有，父固定工作区覆盖临时量。
    // 扫描时间随规则和身份文本增长；不复制模板负载或累积逐条输出。
    @Override public long maximumInterpretationBytes() { return 0; }
    public static SemanticValue values(SemanticValue rules) {
        return SemanticValue.properties(SemanticValue.property("rules", rules));
    }
    @Override public String validate(SemanticValue value) {
        SemanticValue rules = SemanticFields.get(value, "rules");
        if (!only(value, Collections.singleton("rules")) || rules == null || rules.type != SemanticValue.Type.LIST)
            return "Nano 分流配置需要唯一的 rules 列表";
        for (SemanticValue rule : rules.list()) {
            String problem = ruleProblem(rule); if (!problem.isEmpty()) return problem;
        }
        return "";
    }
    private static String ruleProblem(SemanticValue rule) {
        if (!only(rule, BASIC) && !only(rule, REDSTONE)) return "Nano 分流规则字段不完整或包含未知配置";
        SemanticValue inputs = SemanticFields.get(rule, "inputs"), outputs = SemanticFields.get(rule, "outputs"),
            enabled = SemanticFields.get(rule, "enabled"), filters = SemanticFields.get(rule, "filters");
        if (inputs.type != SemanticValue.Type.BYTES || outputs.type != SemanticValue.Type.BYTES)
            return "Nano 分流端口颜色需要完整 BYTE_ARRAY";
        if (enabled.type != SemanticValue.Type.INT || enabled.bits() < 0 || enabled.bits() > 2)
            return "Nano 分流 FilterType 需要 COLOR/REDSTONE/ITEM 的原生索引";
        if (SemanticFields.get(rule, "channel") != null && (SemanticFields.get(rule, "channel").type != SemanticValue.Type.INT
            || SemanticFields.get(rule, "level").type != SemanticValue.Type.INT)) return "Nano 分流红石 channel/level 需要配对 INT";
        if (filters.type != SemanticValue.Type.LIST || filters.list().size() != FILTER_SLOTS)
            return "Nano 分流规则需要完整的 16 个幽灵过滤槽";
        for (SemanticValue item : filters.list()) {
            String problem = itemProblem(item); if (!problem.isEmpty()) return problem;
        }
        return "";
    }
    public static String itemProblem(SemanticValue item) {
        if (item == null || item.type != SemanticValue.Type.PROPERTIES) return "Nano 幽灵模板需要物品 compound";
        if (item.propertyValues().isEmpty()) return "";
        if (!only(item, ITEM)) return "Nano 幽灵模板需要完整命名身份、数量和 typed 属性";
        String identity = SemanticFields.text(item, "identity");
        SemanticValue count = SemanticFields.get(item, "count"), damage = SemanticFields.get(item, "damage"),
            tagged = SemanticFields.get(item, "has_nbt"), properties = compoundFields(SemanticFields.get(item, "properties"));
        if (identity == null || identity.indexOf(':') < 1 || identity.indexOf(':') == identity.length() - 1)
            return "Nano 幽灵模板缺少命名物品身份";
        if (count.type != SemanticValue.Type.INT || count.bits() <= 0) return "Nano 幽灵模板数量需要原生正 INT";
        if (damage.type != SemanticValue.Type.INT || damage.bits() < 0 || damage.bits() > Short.MAX_VALUE)
            return "Nano 幽灵模板 damage 超出非负 SHORT 域";
        if (properties == null || tagged.type != SemanticValue.Type.BOOLEAN) return "Nano 幽灵模板缺少 typed 属性及标签存在性";
        for (String key : Arrays.asList("id", "Count", "Damage", "Slot", "IntSlot"))
            if (SemanticFields.get(properties, key) != null) return "Nano 幽灵模板重复声明原生身份或槽位：" + key;
        SemanticValue tag = SemanticFields.get(properties, "tag");
        if ((tagged.bits() != 0) != (tag != null) || tag != null && compoundFields(tag) == null)
            return "Nano 幽灵模板 tag 需要完整 compound 及明确存在性";
        return "";
    }
    private static SemanticValue compoundFields(SemanticValue value) {
        if (value == null || value.type != SemanticValue.Type.PROPERTIES) return null;
        SemanticValue kind = SemanticFields.get(value, "qz:nbt_kind");
        if (kind == null) return value;
        if (kind.type == SemanticValue.Type.TEXT && "compound".equals(kind.text())
            && only(value, keys("qz:nbt_kind", "fields"))) {
            SemanticValue fields = SemanticFields.get(value, "fields");
            return fields != null && fields.type == SemanticValue.Type.PROPERTIES ? fields : null;
        }
        return null;
    }
    private static Set<String> keys(String... names) { return Collections.unmodifiableSet(new HashSet<>(Arrays.asList(names))); }
    private static boolean only(SemanticValue value, Set<String> fields) {
        return value != null && value.type == SemanticValue.Type.PROPERTIES && value.propertyValues().keySet().equals(fields);
    }
}
