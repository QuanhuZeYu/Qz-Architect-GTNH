package club.heiqi.qz_architect.gtnh.content.gregtech;

import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** TecTech 盖板只表达附件配置，Tesla 网与 Ender 容器由原生世界持有。 */
public final class GregTechTecTechCoverProfiles {
    public static final String TESLA_COIL = "gregtech:tesla_coil";
    public static final String TESLA_COIL_ULTIMATE = "gregtech:tesla_coil_ultimate";
    public static final String ENDER_FLUID_LINK = "gregtech:ender_fluid_link";
    public static final String POWER_PASS_UPGRADE = "gregtech:power_pass_upgrade";
    public static final String EXPORT = "export", PRIVATE_CHANNEL = "private_channel", FREQUENCY = "frequency";

    private static final GregTechCoverProfiles.Profile EMPTY = new GregTechCoverProfiles.Profile() {
        @Override public long maximumInterpretationBytes() { return 0; }
        @Override public String problem(SemanticValue values) {
            return values != null && values.type == SemanticValue.Type.PROPERTIES && values.propertyValues().isEmpty()
                ? "" : "TecTech 盖板配置需要空 properties";
        }
        @Override public SemanticValue transform(SemanticValue values, SpatialTransform transform) { return values; }
    };

    private static final GregTechCoverProfiles.Profile ENDER = new GregTechCoverProfiles.Profile() {
        @Override public long maximumInterpretationBytes() { return 0; }
        @Override public String problem(SemanticValue values) {
            if (!GregTechCoverState.only(values, EXPORT, PRIVATE_CHANNEL, FREQUENCY)
                || !hasType(values, EXPORT, SemanticValue.Type.BOOLEAN)
                || !hasType(values, PRIVATE_CHANNEL, SemanticValue.Type.BOOLEAN)
                || !hasType(values, FREQUENCY, SemanticValue.Type.TEXT))
                return "Ender Fluid Link 需要传输方向、私有频道标记与频率文本";
            return "";
        }
        @Override public SemanticValue transform(SemanticValue values, SpatialTransform transform) { return values; }
    };

    private GregTechTecTechCoverProfiles() {}

    public static GregTechCoverProfiles.Profile teslaCoil() { return EMPTY; }
    public static GregTechCoverProfiles.Profile teslaCoilUltimate() { return EMPTY; }
    public static GregTechCoverProfiles.Profile enderFluidLink() { return ENDER; }
    public static GregTechCoverProfiles.Profile powerPassUpgrade() { return EMPTY; }

    /** 两种 Tesla 共用宿主键，PowerPass placement 也只允许同一宿主拥有一个。 */
    public static String carrierProblem(SemanticValue covers) {
        if (covers == null || covers.type != SemanticValue.Type.PROPERTIES) return "";
        boolean tesla = false, powerPass = false;
        for (SemanticValue cover : covers.propertyValues().values()) {
            String profile = SemanticFields.text(cover, "profile");
            if (TESLA_COIL.equals(profile) || TESLA_COIL_ULTIMATE.equals(profile)) {
                if (tesla) return "同一宿主只支持一个 Tesla 线圈盖板";
                tesla = true;
            }
            if (POWER_PASS_UPGRADE.equals(profile)) {
                if (powerPass) return "同一宿主只允许一个 PowerPass Upgrade";
                powerPass = true;
            }
        }
        return "";
    }

    private static boolean hasType(SemanticValue values, String key, SemanticValue.Type type) {
        SemanticValue value = SemanticFields.get(values, key);
        return value != null && value.type == type;
    }
}
