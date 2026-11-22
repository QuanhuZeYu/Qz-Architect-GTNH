package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Collections;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 工业粉碎机的成品等级。结构等级由现场结构检查建立。 */
public final class GregTechMaceratorProfile implements GregTechInvariantProfile {
    public static final String ID = "gregtech:macerator";
    public static final int NATIVE_ID = 15539;
    public static final String MACHINE = "industrialmacerator.controller.tier.single";
    public static final String BLUEPRINT_MACHINE = MACHINE + "@macerationstack";
    public static final String LEGACY_BLUEPRINT_MACHINE = MACHINE + "@industrial_macerationstack";
    public static final byte BASE = 1, UPGRADED = 2;
    public static final GregTechMaceratorProfile INSTANCE = new GregTechMaceratorProfile();
    private static final String TIER = "controller_tier";

    private GregTechMaceratorProfile() {}

    public static SemanticValue values(byte tier) {
        return SemanticValue.properties(SemanticValue.property(TIER, SemanticValue.byteValue(tier)));
    }

    public static byte tier(SemanticValue values) {
        if (values == null || values.type != SemanticValue.Type.PROPERTIES || values.propertyValues().size() != 1) return -1;
        SemanticValue tier = SemanticFields.get(values, TIER);
        if (tier == null || tier.type != SemanticValue.Type.BYTE || !legalTier(tier.bits())) return -1;
        return (byte) tier.bits();
    }

    public static boolean legalTier(long tier) { return tier == BASE || tier == UPGRADED; }

    @Override public long maximumInterpretationBytes() { return 128; }
    @Override public Set<String> sourceFields() { return Collections.singleton("mTier"); }
    @Override public String validate(SemanticValue values) {
        return tier(values) >= 0 ? "" : "工业粉碎机 controller_tier 须为 BYTE 1 或 2";
    }
    @Override public String validate(SemanticValue values, SemanticValue state) {
        String machine = SemanticFields.text(state, "machine");
        if (!BLUEPRINT_MACHINE.equals(machine) && !LEGACY_BLUEPRINT_MACHINE.equals(machine))
            return "工业粉碎机等级只属于固定 15539 或 797 成品";
        return validate(values);
    }
}
