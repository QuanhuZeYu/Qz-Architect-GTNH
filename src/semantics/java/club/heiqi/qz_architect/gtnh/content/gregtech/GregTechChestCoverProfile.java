package club.heiqi.qz_architect.gtnh.content.gregtech;

import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 箱盖档位由物品决定。空箱盖无附加正式配置。 */
public final class GregTechChestCoverProfile {
    public static final String ID = "gregtech:chest";

    private static final GregTechCoverProfiles.Profile PROFILE = new GregTechCoverProfiles.Profile() {
        @Override public long maximumInterpretationBytes() { return 0; }
        @Override public String problem(SemanticValue configuration) {
            return configuration != null && configuration.type == SemanticValue.Type.PROPERTIES && configuration.propertyValues().isEmpty()
                ? "" : "空箱盖配置必须为空properties";
        }
        @Override public SemanticValue transform(SemanticValue configuration, SpatialTransform transform) { return configuration; }
    };

    private GregTechChestCoverProfile() {}
    public static GregTechCoverProfiles.Profile profile() { return PROFILE; }
}
