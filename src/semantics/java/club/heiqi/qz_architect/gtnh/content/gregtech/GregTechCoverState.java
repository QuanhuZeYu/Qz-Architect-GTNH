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
        java.util.regex.Pattern.compile("[A-Za-z0-9_.-]+:[A-Za-z0-9_./-]+");
    public static final List<String> SIDES = java.util.Collections.unmodifiableList(Arrays.asList("down", "up", "north", "south", "west", "east"));
    private GregTechCoverState() {}
    /** 只兼容已表达的空旧列表；非空数字来源不能跨存档猜身份。 */
    public static SemanticValue normalize(SemanticValue state) {
        if (hasWorkController(state)) state = withoutWorkPermission(state);
        state = projectRedstone(state, derivedRedstoneSides(state));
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
    /** 只投影已经解释的现场；目标初装检测器时也退出其派生面，不重新校验稀疏比较视图。 */
    public static SemanticValue observation(SemanticValue observed, SemanticValue target) {
        if (hasWorkController(target)) observed = withoutWorkPermission(observed);
        java.util.Set<String> derived = derivedRedstoneSides(target);
        if (!derived.isEmpty()) observed = projectRedstone(observed, derived);
        // Meta/Pipe的covers缺席表示保留现场附件；输出按目标明确keys比较，不能扩大成其它独立面的目标。
        SemanticValue wanted = SemanticFields.get(target, "redstone_outputs"), outputs = SemanticFields.get(observed, "redstone_outputs");
        if (SemanticFields.get(target, "covers") == null && wanted != null && wanted.type == SemanticValue.Type.PROPERTIES
            && outputs != null && outputs.type == SemanticValue.Type.PROPERTIES) {
            for (String side : outputs.propertyValues().keySet())
                if (SemanticFields.get(wanted, side) == null) outputs = SemanticFields.without(outputs, side);
            observed = SemanticFields.with(observed, "redstone_outputs", outputs);
        }
        return observed;
    }

    /** 检测拥有原生输出面；维护同时拥有对面，重叠按并集，strong_redstone仍是独立配置。 */
    public static java.util.Set<String> derivedRedstoneSides(SemanticValue state) {
        java.util.Set<String> result = new java.util.LinkedHashSet<>();
        SemanticValue covers = SemanticFields.get(state, "covers");
        if (covers != null && covers.type == SemanticValue.Type.PROPERTIES)
            for (Map.Entry<String, SemanticValue> side : covers.propertyValues().entrySet()) {
                if (!SIDES.contains(side.getKey())) continue;
                String profile = SemanticFields.text(side.getValue(), "profile");
                if (!detector(profile)) continue;
                result.add(side.getKey());
                if (GregTechCoverControlProfiles.MAINTENANCE_DETECTOR.equals(profile))
                    result.add(SIDES.get(SIDES.indexOf(side.getKey()) ^ 1));
            }
        return result;
    }
    private static boolean detector(String profile) {
        return GregTechCoverControlProfiles.ACTIVITY_DETECTOR.equals(profile)
            || GregTechCoverControlProfiles.PLAYER_DETECTOR.equals(profile)
            || GregTechCoverControlProfiles.LIQUID_METER.equals(profile)
            || GregTechCoverControlProfiles.ITEM_METER.equals(profile)
            || GregTechCoverControlProfiles.ENERGY_METER.equals(profile)
            || GregTechCoverControlProfiles.MAINTENANCE_DETECTOR.equals(profile)
            || GregTechLegacyWirelessCoverProfiles.RECEIVER_EXTERNAL.equals(profile)
            || GregTechWirelessCoverProfiles.RECEIVER_EXTERNAL.equals(profile)
            || GregTechWirelessTransmitterCoverProfiles.ACTIVITY.equals(profile)
            || GregTechWirelessTransmitterCoverProfiles.FLUID.equals(profile)
            || GregTechWirelessTransmitterCoverProfiles.ITEM.equals(profile)
            || GregTechWirelessTransmitterCoverProfiles.MAINTENANCE.equals(profile);
    }
    private static SemanticValue projectRedstone(SemanticValue state, java.util.Set<String> derived) {
        if (derived.isEmpty()) return state;
        SemanticValue properties = SemanticFields.get(state, "properties");
        SemanticValue raw = SemanticFields.get(properties, "mRedstoneSided");
        // 合法旧来源先完整提升再剥离；损坏来源保留，由共同校验报告，不能靠删除洗白。
        state = promoteRedstoneSource(state);
        SemanticValue outputs = SemanticFields.get(state, "redstone_outputs");
        if (raw != null && rawRedstoneProblem(raw).isEmpty())
            state = SemanticFields.with(state, "properties", SemanticFields.without(properties, "mRedstoneSided"));
        if (outputs != null && GregTechSides.redstoneValuesProblem(outputs, "GT红石输出需要侧面properties", "GT红石强度无效：").isEmpty()) {
            for (String side : derived) outputs = SemanticFields.without(outputs, side);
            state = SemanticFields.with(state, "redstone_outputs", outputs);
        }
        return state;
    }
    /** Frame恢复也可用合法旧raw表达独立输出；正式图一旦存在，就不从来源补缺侧。 */
    static SemanticValue promoteRedstoneSource(SemanticValue state) {
        if (SemanticFields.get(state, "redstone_outputs") != null) return state;
        SemanticValue raw = SemanticFields.get(SemanticFields.get(state, "properties"), "mRedstoneSided");
        if (raw == null || !rawRedstoneProblem(raw).isEmpty()) return state;
        SemanticValue outputs = SemanticValue.properties();
        byte[] values = raw.bytes();
        for (int i = 0; i < SIDES.size(); i++) outputs = SemanticFields.with(outputs, SIDES.get(i), SemanticValue.intValue(values[i]));
        return SemanticFields.with(state, "redstone_outputs", outputs);
    }
    private static String rawRedstoneProblem(SemanticValue raw) {
        if (raw.type != SemanticValue.Type.BYTES || raw.bytes().length != SIDES.size()) return "GT来源红石数组需要六侧BYTES";
        for (byte value : raw.bytes()) if (value < 0 || value > 15) return "GT来源红石强度无效";
        return "";
    }
    /** covers缺席保留现场附件；在剥离前核显式意图，不能静默吞掉被托管侧的目标。 */
    public static String retainedOutputProblem(SemanticValue intent, SemanticValue retained) {
        if (SemanticFields.get(intent, "covers") != null) return "";
        SemanticValue outputs = SemanticFields.get(intent, "redstone_outputs");
        SemanticValue raw = SemanticFields.get(SemanticFields.get(intent, "properties"), "mRedstoneSided");
        for (String side : derivedRedstoneSides(retained))
            if (raw != null || SemanticFields.get(outputs, side) != null)
                return "目标未声明covers，将保留现场检测盖板；不能同时声明其托管红石输出：" + side + "，请明确盖板目标";
        return "";
    }
    public static boolean hasWorkController(SemanticValue state) {
        SemanticValue covers = SemanticFields.get(state, "covers");
        if (covers != null && covers.type == SemanticValue.Type.PROPERTIES)
            for (SemanticValue cover : covers.propertyValues().values())
                if (workController(SemanticFields.text(cover, "profile"))) return true;
        return false;
    }
    public static String problem(SemanticValue state, GregTechCoverProfiles.Snapshot profiles) {
        return problemNormalized(normalize(state), profiles);
    }
    /** 消费所属流程已经归一的盖板状态。 */
    static String problemNormalized(SemanticValue state, GregTechCoverProfiles.Snapshot profiles) {
        SemanticValue covers = SemanticFields.get(state, "covers");
        SemanticValue rawRedstone = SemanticFields.get(SemanticFields.get(state, "properties"), "mRedstoneSided");
        if (!derivedRedstoneSides(state).isEmpty() && rawRedstone != null && !rawRedstoneProblem(rawRedstone).isEmpty()) return rawRedstoneProblem(rawRedstone);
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
            String entryProblem = entryProblem(cover, profiles);
            if (!entryProblem.isEmpty()) return entryProblem;
            String identity = SemanticFields.text(cover, "profile");
            if (workController(identity)) {
                if (workController) return "每个GT载体最多声明一份工作控制盖板";
                workController = true;
            }
            GregTechCoverProfiles.Profile profile = profiles.find(identity);
            SemanticValue configuration = SemanticFields.get(cover, "configuration");
            String problem = profile.placementProblem(side.getKey(), configuration);
            if (!problem.isEmpty()) return problem;
        }
        return GregTechTecTechCoverProfiles.carrierProblem(covers);
    }
    /** 单件身份、配置与周期校验不假造安装侧；所在侧另由完整盖板图校验。 */
    public static String entryProblem(SemanticValue cover, GregTechCoverProfiles.Snapshot profiles) {
        if (!only(cover, "item", "profile", "configuration", "tick_interval", GregTechChannel.LINK))
            return "GT盖板条目包含未知字段或类型";
        if (!GregTechChannel.validLink(SemanticFields.text(cover, "profile"), SemanticFields.get(cover, GregTechChannel.LINK)))
            return "GT盖板内部频道关系无效";
        String itemProblem = itemProblem(SemanticFields.get(cover, "item"));
        if (!itemProblem.isEmpty()) return itemProblem;
        SemanticValue interval = SemanticFields.get(cover, "tick_interval");
        if (interval == null || interval.type != SemanticValue.Type.INT || interval.bits() < 0)
            return "GT盖板调度需要非负INT间隔，0表示不调度";
        String identity = SemanticFields.text(cover, "profile");
        GregTechCoverProfiles.Profile profile = profiles.find(identity);
        if (profile == null) return "GT盖板配置族当前缺少纯语义能力：" + identity;
        String ownedItemProblem = profile.itemProblem(SemanticFields.get(cover, "item"));
        return ownedItemProblem.isEmpty() ? profile.problem(SemanticFields.get(cover, "configuration")) : ownedItemProblem;
    }
    private static boolean workController(String profile) {
        return GregTechCoverControlProfiles.WORK_CONTROLLER.equals(profile)
            || GregTechWirelessCoverProfiles.RECEIVER_INTERNAL.equals(profile)
            || GregTechWirelessCoverProfiles.CONTROLLER.equals(profile)
            || GregTechWirelessCoverProfiles.ADVANCED_CONTROLLER.equals(profile);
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
            String targetSide = SpatialState.direction(side.getKey(), transform);
            String placement = profile.placementProblem(targetSide, configuration);
            if (!placement.isEmpty()) throw new IllegalArgumentException(placement);
            result.put(targetSide, SemanticFields.with(cover, "configuration", configuration));
        }
        return SemanticFields.with(state, "covers", SemanticFields.value(result));
    }
    public static boolean only(SemanticValue value, String... keys) {
        return value != null && value.type == SemanticValue.Type.PROPERTIES && Arrays.asList(keys).containsAll(value.propertyValues().keySet());
    }
}
