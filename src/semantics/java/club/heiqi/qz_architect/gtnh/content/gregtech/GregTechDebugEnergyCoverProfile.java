package club.heiqi.qz_architect.gtnh.content.gregtech;

import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 原生调试供能盖板没有配置；能源存量归机器资源，自然tick独立运行。 */
public final class GregTechDebugEnergyCoverProfile {
    public static final String ID = "gregtech:debug_energy";
    private static final GregTechCoverProfiles.Profile PROFILE = new GregTechCoverProfiles.Profile() {
        @Override public long maximumInterpretationBytes() { return 0; }
        @Override public String problem(SemanticValue values) {
            return values != null && values.type == SemanticValue.Type.PROPERTIES && values.propertyValues().isEmpty()
                ? "" : "调试能源盖板需要空配置";
        }
        @Override public SemanticValue transform(SemanticValue values, SpatialTransform transform) { return values; }
    };

    private GregTechDebugEnergyCoverProfile() {}
    public static GregTechCoverProfiles.Profile profile() { return PROFILE; }
}
