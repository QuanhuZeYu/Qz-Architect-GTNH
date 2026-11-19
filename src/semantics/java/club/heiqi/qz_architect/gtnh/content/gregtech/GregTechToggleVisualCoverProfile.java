package club.heiqi.qz_architect.gtnh.content.gregtech;

import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 连接开关属于盖板正式配置；原生位置缓存只是该配置的本地派生状态。 */
public final class GregTechToggleVisualCoverProfile {
    public static final String ID = "gregtech:toggle_visual";
    private static final GregTechCoverProfiles.Profile PROFILE = new GregTechCoverProfiles.Profile() {
        @Override public long maximumInterpretationBytes() { return 0; }
        @Override public String problem(SemanticValue values) {
            if (values == null || values.type != SemanticValue.Type.PROPERTIES || values.propertyValues().size() != 1)
                return "显示切换盖板需要唯一的connections_allowed配置";
            SemanticValue allowed = SemanticFields.get(values, "connections_allowed");
            return allowed != null && allowed.type == SemanticValue.Type.BOOLEAN
                ? "" : "显示切换盖板connections_allowed需要BOOLEAN";
        }
        @Override public SemanticValue transform(SemanticValue values, SpatialTransform transform) { return values; }
    };

    private GregTechToggleVisualCoverProfile() {}
    public static GregTechCoverProfiles.Profile profile() { return PROFILE; }
}
