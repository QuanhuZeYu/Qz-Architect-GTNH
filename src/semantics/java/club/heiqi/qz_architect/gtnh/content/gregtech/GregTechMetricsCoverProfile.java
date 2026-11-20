package club.heiqi.qz_architect.gtnh.content.gregtech;

import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 指标发射器的配对频率属于现场，正式配置仅复用盖板通用调度。 */
public final class GregTechMetricsCoverProfile {
    public static final String ID = "gregtech:metrics_transmitter";
    private static final GregTechCoverProfiles.Profile PROFILE = new GregTechCoverProfiles.Profile() {
        @Override public long maximumInterpretationBytes() { return 0; }
        @Override public String problem(SemanticValue values) {
            return values != null && values.type == SemanticValue.Type.PROPERTIES && values.propertyValues().isEmpty()
                ? "" : "指标发射器配置必须为空properties";
        }
        @Override public SemanticValue transform(SemanticValue values, SpatialTransform transform) { return values; }
    };

    private GregTechMetricsCoverProfile() {}
    public static GregTechCoverProfiles.Profile profile() { return PROFILE; }
}
