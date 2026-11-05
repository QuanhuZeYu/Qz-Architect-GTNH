package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 控制盖板只表达通行策略；宿主位域与当前机器运行状态分别归codec和现场。 */
public final class GregTechCoverControlProfiles {
    public static final String SHUTTER = "gregtech:shutter";
    public static final List<String> SHUTTER_MODES = Collections.unmodifiableList(Arrays.asList(
        "open_if_enabled", "open_if_disabled", "only_output", "only_input"));
    private GregTechCoverControlProfiles() {}
    public static GregTechCoverProfiles.Profile shutter() { return new Shutter(); }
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
