package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 控制盖板表达通行与检测策略；宿主位域、当前运行状态与红石输出分别归codec和现场。 */
public final class GregTechCoverControlProfiles {
    public static final String SHUTTER = "gregtech:shutter", ACTIVITY_DETECTOR = "gregtech:activity_detector";
    public static final List<String> DETECTIONS = Collections.unmodifiableList(Arrays.asList("recipe_progress", "machine_idle", "machine_enabled"));
    public static final List<String> SIGNALS = Collections.unmodifiableList(Arrays.asList("normal", "inverted"));
    public static final List<String> SHUTTER_MODES = Collections.unmodifiableList(Arrays.asList(
        "open_if_enabled", "open_if_disabled", "only_output", "only_input"));
    private GregTechCoverControlProfiles() {}
    public static GregTechCoverProfiles.Profile shutter() { return new Shutter(); }
    public static GregTechCoverProfiles.Profile activityDetector() { return new ActivityDetector(); }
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
    private static final class Shutter implements GregTechCoverProfiles.Profile {
        @Override public long maximumInterpretationBytes() { return 0; }
        @Override public String problem(SemanticValue values) {
            if (values == null || values.type != SemanticValue.Type.PROPERTIES || values.propertyValues().size() != 1
                || !SHUTTER_MODES.contains(SemanticFields.text(values, "mode"))) return "快门盖板需要唯一命名mode配置";
            return "";
        }
        // 输入/输出相对本盖板所在面，只有外层worldSide变换一次，策略本身无内部方向。
        @Override public SemanticValue transform(SemanticValue values, SpatialTransform transform) { return values; }
    }
}
