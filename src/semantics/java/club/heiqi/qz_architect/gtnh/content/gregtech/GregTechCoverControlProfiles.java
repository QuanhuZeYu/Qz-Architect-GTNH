package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 控制盖板表达通行与检测策略；宿主位域、当前运行状态与红石输出分别归codec和现场。 */
public final class GregTechCoverControlProfiles {
    public static final String SHUTTER = "gregtech:shutter", ACTIVITY_DETECTOR = "gregtech:activity_detector", PLAYER_DETECTOR = "gregtech:player_detector", LIQUID_METER = "gregtech:liquid_meter", ITEM_METER = "gregtech:item_meter";
    public static final List<String> DETECTIONS = Collections.unmodifiableList(Arrays.asList("recipe_progress", "machine_idle", "machine_enabled"));
    public static final List<String> SIGNALS = Collections.unmodifiableList(Arrays.asList("normal", "inverted"));
    public static final List<String> SHUTTER_MODES = Collections.unmodifiableList(Arrays.asList(
        "open_if_enabled", "open_if_disabled", "only_output", "only_input"));
    // 按GT265实际tick策略排列；原生GUI枚举和聊天把owner/other_players标签反置，编码仍原样往返0/1/2。
    public static final List<String> PLAYER_SCOPES = Collections.unmodifiableList(Arrays.asList("any_player", "owner", "other_players"));
    private GregTechCoverControlProfiles() {}
    public static GregTechCoverProfiles.Profile shutter() { return new Policy("mode", SHUTTER_MODES, "快门盖板需要唯一命名mode配置"); }
    public static GregTechCoverProfiles.Profile playerDetector() { return new Policy("player_scope", PLAYER_SCOPES, "玩家检测盖板需要唯一命名player_scope配置"); }
    public static GregTechCoverProfiles.Profile activityDetector() { return new ActivityDetector(); }
    public static GregTechCoverProfiles.Profile liquidMeter() { return new QuantityMeter("minimum_amount", false, "液量检测"); }
    // 普通槽位按堆叠上限折算为每槽64单位负载；数字箱等特殊载体由原生计量，阈值不是通用原始件数。
    public static GregTechCoverProfiles.Profile itemMeter() { return new QuantityMeter("load_threshold", true, "物品量检测"); }
    private static final class QuantityMeter implements GregTechCoverProfiles.Profile {
        private final String thresholdField, label;
        private final boolean selectedSlot;
        QuantityMeter(String thresholdField, boolean selectedSlot, String label) {
            this.thresholdField = thresholdField; this.selectedSlot = selectedSlot; this.label = label;
        }
        @Override public long maximumInterpretationBytes() { return 0; }
        @Override public String problem(SemanticValue values) {
            if (values == null || values.type != SemanticValue.Type.PROPERTIES || values.propertyValues().size() != (selectedSlot ? 3 : 2)
                || !SIGNALS.contains(SemanticFields.text(values, "signal"))) return label + "盖板需要命名极性与计量配置";
            SemanticValue threshold = SemanticFields.get(values, thresholdField);
            if (threshold == null || threshold.type != SemanticValue.Type.INT || threshold.bits() < 0)
                return label + "阈值需要非负INT，0表示关闭门控";
            if (selectedSlot) {
                SemanticValue slot = SemanticFields.get(values, "slot");
                // -1选择全部可访问槽；螺丝刀可达slot==来源库存大小，不以来源或目标槽数裁剪配置意图。
                if (slot == null || slot.type != SemanticValue.Type.INT || slot.bits() < -1) return "物品量检测槽需要-1或非负INT";
            }
            return "";
        }
        // 阈值是配置意图，不以当前载体容量截断；0禁用门控，正向低于阈值清零，反向达到阈值清零。
        // 液位汇总、门控和红石输出只由正常tick派生。
        @Override public SemanticValue transform(SemanticValue values, SpatialTransform transform) { return values; }
    }
    private static final class ActivityDetector implements GregTechCoverProfiles.Profile {
        // 配置正文由共同语义体计账；只读校验和原值变换无需额外工作区。
        @Override public long maximumInterpretationBytes() { return 0; }
        @Override public String problem(SemanticValue values) {
            if (values == null || values.type != SemanticValue.Type.PROPERTIES || values.propertyValues().size() != 2
                || !DETECTIONS.contains(SemanticFields.text(values, "detection")) || !SIGNALS.contains(SemanticFields.text(values, "signal")))
                return "活动检测盖板需要命名detection与signal策略";
            return "";
        }
        // machine_idle原生判定为getMaxProgress()==0；输出红石强度是派生运行态，不属配置。
        // 检测与极性不含内部世界方向，旋镜只变换外层盖板所在面。
        @Override public SemanticValue transform(SemanticValue values, SpatialTransform transform) { return values; }
    }
    private static final class Policy implements GregTechCoverProfiles.Profile {
        private final String field, problem;
        private final List<String> choices;
        Policy(String field, List<String> choices, String problem) { this.field = field; this.choices = choices; this.problem = problem; }
        @Override public long maximumInterpretationBytes() { return 0; }
        @Override public String problem(SemanticValue values) {
            if (values == null || values.type != SemanticValue.Type.PROPERTIES || values.propertyValues().size() != 1
                || !choices.contains(SemanticFields.text(values, field))) return problem;
            return "";
        }
        // 策略没有内部世界方向，只有外层worldSide变换；玩家名单、宿主owner、供能范围与红石输出均由正常tick派生。
        @Override public SemanticValue transform(SemanticValue values, SpatialTransform transform) { return values; }
    }
}
