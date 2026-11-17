package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialState;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** covers按世界侧面命名；完整物品、配置与调度是正式状态，原生数字ID仅保留在来源。 */
public final class GregTechCoverState {
    private static final java.util.regex.Pattern ITEM_ID_PATTERN =
        java.util.regex.Pattern.compile("[a-z0-9_.-]+:[A-Za-z0-9_./-]+");
    public static final List<String> SIDES = java.util.Collections.unmodifiableList(Arrays.asList("down", "up", "north", "south", "west", "east"));
    private GregTechCoverState() {}
    /** 只兼容已表达的空旧列表；非空数字来源不能跨存档猜身份。 */
    public static SemanticValue normalize(SemanticValue state) {
        if (hasWorkController(state)) state = withoutWorkPermission(state);
        SemanticValue covers = SemanticFields.get(state, "covers");
        if (covers != null && covers.type == SemanticValue.Type.LIST && covers.list().isEmpty()
            || covers == null && emptySourceList(SemanticFields.get(SemanticFields.get(state, "properties"), "gt.covers")))
            return SemanticFields.with(state, "covers", SemanticValue.properties());
        if (covers != null && covers.type == SemanticValue.Type.PROPERTIES) {
            SemanticValue canonical = covers;
            for (Map.Entry<String, SemanticValue> side : covers.propertyValues().entrySet()) {
                SemanticValue cover = side.getValue(), item = SemanticFields.get(cover, "item"), properties = SemanticFields.get(item, "properties");
                if (item == null || item.type != SemanticValue.Type.PROPERTIES || properties == null || properties.type != SemanticValue.Type.PROPERTIES) continue;
                // 物品source是来源备份；正式完整属性由properties唯一表达。
                item = SemanticFields.without(item, "source");
                SemanticValue plain = SemanticFields.get(item, "plain");
                if (plain != null && plain.type == SemanticValue.Type.BOOLEAN && plain.bits() != 0 && properties.propertyValues().isEmpty()) item = SemanticFields.without(item, "plain");
                if (SemanticFields.get(item, "has_nbt") == null) item = SemanticFields.with(item, "has_nbt", SemanticValue.bool(properties.propertyValues().containsKey("tag")));
                canonical = SemanticFields.with(canonical, side.getKey(), SemanticFields.with(cover, "item", item));
            }
            return SemanticFields.with(state, "covers", canonical);
        }
        return state;
    }
    /** 工作控制盖板拥有许可；同时去掉旧来源，避免后续解释重新提升mWorks。 */
    public static SemanticValue withoutWorkPermission(SemanticValue state) {
        state = SemanticFields.without(state, "work_allowed");
        SemanticValue properties = SemanticFields.get(state, "properties");
        return SemanticFields.get(properties, "mWorks") == null ? state
            : SemanticFields.with(state, "properties", SemanticFields.without(properties, "mWorks"));
    }
    /** 目标接管许可时，初装前的现场也须剥除旧来源；后续interpret不得重新提升。 */
    public static SemanticValue observation(SemanticValue observed, SemanticValue target) {
        return hasWorkController(target) ? withoutWorkPermission(observed) : observed;
    }
    public static boolean hasWorkController(SemanticValue state) {
        SemanticValue covers = SemanticFields.get(state, "covers");
        if (covers != null && covers.type == SemanticValue.Type.PROPERTIES)
            for (SemanticValue cover : covers.propertyValues().values())
                if (GregTechCoverControlProfiles.WORK_CONTROLLER.equals(SemanticFields.text(cover, "profile"))) return true;
        return false;
    }
    public static String problem(SemanticValue state, GregTechCoverProfiles.Snapshot profiles) {
        return problemNormalized(normalize(state), profiles);
    }
    /** 消费所属流程已经归一的盖板状态。 */
    static String problemNormalized(SemanticValue state, GregTechCoverProfiles.Snapshot profiles) {
        SemanticValue covers = SemanticFields.get(state, "covers");
        if (covers == null) {
            SemanticValue raw = SemanticFields.get(SemanticFields.get(state, "properties"), "gt.covers");
            if (raw != null && !emptySourceList(raw))
                return "旧GT盖板数字来源缺少捕获时命名事实";
            return "";
        }
        if (covers.type != SemanticValue.Type.PROPERTIES) return "GT盖板需要命名侧面properties，非空旧列表缺少命名事实";
        if (covers.memoryBytes() > 512 * 1024) return "GT盖板正式资料超过512KiB";
        boolean workController = false;
        for (Map.Entry<String, SemanticValue> side : covers.propertyValues().entrySet()) {
            if (!SIDES.contains(side.getKey())) return "GT盖板侧面未知：" + side.getKey();
            SemanticValue cover = side.getValue();
            if (!only(cover, "item", "profile", "configuration", "tick_interval")) return "GT盖板条目包含未知字段或类型";
            String itemProblem = itemProblem(SemanticFields.get(cover, "item"));
            if (!itemProblem.isEmpty()) return itemProblem;
            SemanticValue interval = SemanticFields.get(cover, "tick_interval");
            if (interval == null || interval.type != SemanticValue.Type.INT || interval.bits() < 0)
                return "GT盖板调度需要非负INT间隔，0表示不调度";
            String identity = SemanticFields.text(cover, "profile");
            if (GregTechCoverControlProfiles.WORK_CONTROLLER.equals(identity)) {
                if (workController) return "每个GT载体最多声明一份工作控制盖板";
                workController = true;
            }
            GregTechCoverProfiles.Profile profile = profiles.find(identity);
            if (profile == null) return "GT盖板配置族当前缺少纯语义能力：" + identity;
            String problem = profile.problem(SemanticFields.get(cover, "configuration"));
            if (!problem.isEmpty()) return problem;
        }
        return "";
    }
    private static boolean emptySourceList(SemanticValue value) {
        if (value == null) return false;
        if (value.type == SemanticValue.Type.LIST) return value.list().isEmpty();
        SemanticValue values = SemanticFields.get(value, "values"), element = SemanticFields.get(value, "element_type");
        return only(value, "qz:nbt_kind", "values", "element_type") && value.propertyValues().size() == 3
            && "list".equals(SemanticFields.text(value, "qz:nbt_kind")) && values != null && values.type == SemanticValue.Type.LIST
            && values.list().isEmpty() && element != null && element.type == SemanticValue.Type.INT && (element.bits() == 0 || element.bits() == 10);
    }
    public static String itemProblem(SemanticValue item) {
        if (!only(item, "identity", "count", "damage", "has_nbt", "properties", "source", "plain")) return "GT盖板物品正式字段未知";
        SemanticValue identity = SemanticFields.get(item, "identity"), count = SemanticFields.get(item, "count"), damage = SemanticFields.get(item, "damage");
        if (identity == null || identity.type != SemanticValue.Type.TEXT || !ITEM_ID_PATTERN.matcher(identity.text()).matches()) return "GT盖板物品缺少命名身份";
        if (count == null || count.type != SemanticValue.Type.INT || count.bits() != 1) return "每侧GT盖板必须恰好一件";
        if (damage == null || damage.type != SemanticValue.Type.INT || damage.bits() < 0) return "GT盖板物品damage需要非负INT";
        SemanticValue properties = SemanticFields.get(item, "properties"), plain = SemanticFields.get(item, "plain"), hasNbt = SemanticFields.get(item, "has_nbt");
        if (properties == null && (plain == null || plain.type != SemanticValue.Type.BOOLEAN || plain.bits() == 0)) return "GT盖板完整物品缺少正式properties";
        if (properties != null && properties.type != SemanticValue.Type.PROPERTIES) return "GT盖板物品properties类型无效";
        if (plain != null && (plain.type != SemanticValue.Type.BOOLEAN || plain.bits() == 0 || properties != null && !properties.propertyValues().isEmpty())) return "GT盖板plain与完整属性冲突";
        if (properties != null && (properties.propertyValues().containsKey("id") || properties.propertyValues().containsKey("Count") || properties.propertyValues().containsKey("Damage"))) return "GT盖板物品剩余属性重复声明身份字段";
        if (hasNbt != null && (hasNbt.type != SemanticValue.Type.BOOLEAN || (hasNbt.bits() != 0) != (properties != null && properties.propertyValues().containsKey("tag")))) return "GT盖板物品标签存在性与正式属性冲突";
        return item.memoryBytes() > 65536 ? "GT盖板完整物品超过64KiB" : "";
    }
    public static SemanticValue transform(SemanticValue state, SpatialTransform transform, GregTechCoverProfiles.Snapshot profiles) {
        state = normalize(state);
        String problem = problemNormalized(state, profiles);
        if (!problem.isEmpty()) throw new IllegalArgumentException(problem);
        return transformValidated(state, transform, profiles);
    }
    /** 同一流程已完成归一和输入校验；扩展变换的输出仍在此回证。 */
    static SemanticValue transformValidated(SemanticValue state, SpatialTransform transform, GregTechCoverProfiles.Snapshot profiles) {
        SemanticValue covers = SemanticFields.get(state, "covers");
        if (covers == null) return state;
        Map<String, SemanticValue> result = new java.util.TreeMap<>();
        for (Map.Entry<String, SemanticValue> side : covers.propertyValues().entrySet()) {
            SemanticValue cover = side.getValue();
            GregTechCoverProfiles.Profile profile = profiles.find(SemanticFields.text(cover, "profile"));
            SemanticValue configuration = profile.transform(SemanticFields.get(cover, "configuration"), transform);
            if (configuration == null || !profile.problem(configuration).isEmpty()) throw new IllegalArgumentException("盖板配置变换未保持正式合同");
            result.put(SpatialState.direction(side.getKey(), transform), SemanticFields.with(cover, "configuration", configuration));
        }
        return SemanticFields.with(state, "covers", SemanticFields.value(result));
    }
    public static boolean only(SemanticValue value, String... keys) {
        return value != null && value.type == SemanticValue.Type.PROPERTIES && Arrays.asList(keys).containsAll(value.propertyValues().keySet());
    }
}
