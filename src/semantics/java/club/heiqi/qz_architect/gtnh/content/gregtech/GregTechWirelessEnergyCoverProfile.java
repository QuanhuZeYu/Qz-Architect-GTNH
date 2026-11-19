package club.heiqi.qz_architect.gtnh.content.gregtech;

import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 普通无线能源盖板的档位由物品身份决定，原生首次运行标记只属于现场。 */
public final class GregTechWirelessEnergyCoverProfile {
    public static final String ID = "gregtech:wireless_energy";
    private static final GregTechCoverProfiles.Profile PROFILE = new GregTechCoverProfiles.Profile() {
        @Override public long maximumInterpretationBytes() { return 0; }
        @Override public String problem(SemanticValue values) {
            return values != null && values.type == SemanticValue.Type.PROPERTIES && values.propertyValues().isEmpty()
                ? "" : "无线能源盖板配置必须为空properties";
        }
        @Override public SemanticValue transform(SemanticValue values, SpatialTransform transform) { return values; }
    };

    private GregTechWirelessEnergyCoverProfile() {}
    public static GregTechCoverProfiles.Profile profile() { return PROFILE; }
}
