package club.heiqi.qz_architect.gtnh.content.gregtech;

import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 传统无线红石以数字频率和公共／私有区段选址。 */
public final class GregTechLegacyWirelessCoverProfiles {
    public static final String TRANSMITTER_EXTERNAL = "gregtech:redstone_transmitter_external",
        TRANSMITTER_INTERNAL = "gregtech:redstone_transmitter_internal", RECEIVER_EXTERNAL = "gregtech:redstone_receiver_external";
    public static final int MAX_FREQUENCY = 65535;

    private static final GregTechCoverProfiles.Profile PROFILE = new GregTechCoverProfiles.Profile() {
        @Override public long maximumInterpretationBytes() { return 0; }
        @Override public String problem(SemanticValue values) {
            if (values == null || values.type != SemanticValue.Type.PROPERTIES || values.propertyValues().size() != 2)
                return "传统无线盖板需要频率和私有标记";
            SemanticValue frequency = SemanticFields.get(values, "frequency");
            if (frequency == null || frequency.type != SemanticValue.Type.INT || !validFrequency((int) frequency.bits()))
                return "传统无线频率需要0至65535的INT";
            SemanticValue privacy = SemanticFields.get(values, "private_channel");
            return privacy == null || privacy.type != SemanticValue.Type.BOOLEAN ? "传统无线私有标记需要BOOLEAN" : "";
        }
        @Override public SemanticValue transform(SemanticValue values, SpatialTransform transform) { return values; }
    };

    private GregTechLegacyWirelessCoverProfiles() {}
    public static GregTechCoverProfiles.Profile profile() { return PROFILE; }
    public static boolean validFrequency(int frequency) { return frequency >= 0 && frequency <= MAX_FREQUENCY; }
}
