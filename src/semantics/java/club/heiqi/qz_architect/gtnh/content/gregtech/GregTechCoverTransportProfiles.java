package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 传输方向相对盖板所在面；工作条件引用机器工作许可，不引用当前运行状态。 */
public final class GregTechCoverTransportProfiles {
    public static final String CONVEYOR = "gregtech:conveyor", PUMP = "gregtech:pump";
    public static final List<String> DIRECTIONS = Collections.unmodifiableList(Arrays.asList("export", "import"));
    public static final List<String> CONDITIONS = Collections.unmodifiableList(Arrays.asList("always", "when_enabled", "when_disabled"));
    public static final List<String> OPPOSITE_FLOWS = Collections.unmodifiableList(Arrays.asList("block", "allow"));
    private GregTechCoverTransportProfiles() {}
    public static GregTechCoverProfiles.Profile transport() { return new Transport(); }
    private static final class Transport implements GregTechCoverProfiles.Profile {
        // 三个命名leaf由外层既有语义体计账；本验证只读、变换原值返回，无额外保留输出或暂存。
        @Override public long maximumInterpretationBytes() { return 0; }
        @Override public String problem(SemanticValue values) {
            if (values == null || values.type != SemanticValue.Type.PROPERTIES || values.propertyValues().size() != 3
                || !DIRECTIONS.contains(SemanticFields.text(values, "direction"))
                || !CONDITIONS.contains(SemanticFields.text(values, "condition"))
                || !OPPOSITE_FLOWS.contains(SemanticFields.text(values, "opposite_flow")))
                return "传输盖板需要命名direction、condition与opposite_flow三项策略";
            return "";
        }
        // 旋镜只变换外层worldSide；进出方向与反向通行均相对本面，配置没有内部世界方向。
        @Override public SemanticValue transform(SemanticValue values, SpatialTransform transform) { return values; }
    }
}
