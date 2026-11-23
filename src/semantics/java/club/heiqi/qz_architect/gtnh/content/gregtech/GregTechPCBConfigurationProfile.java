package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** PCB粗糙度与玩家链接意图；原始typed根保真，链接恢复资格由宿主固定事实判断。 */
public final class GregTechPCBConfigurationProfile implements GregTechInvariantProfile {
    public static final String ID = "gregtech:pcb_configuration", ROUGHNESS = "mRoughnessMultiplier";
    public static final GregTechPCBConfigurationProfile INSTANCE = new GregTechPCBConfigurationProfile();
    private static final Set<String> ROOTS = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(
        ROUGHNESS, "compatMode", "mSetTier", "mBioUpgrade", "mOCTier1Upgrade", "mOCTier2Upgrade",
        "mOCTier1OffsetX", "mOCTier1OffsetZ", "mOCTier2OffsetX", "mOCTier2OffsetZ", "mBioChamber", "mCoolingTower", "controllers")));
    private GregTechPCBConfigurationProfile() {}
    @Override public Set<String> sourceFields() { return ROOTS; }
    @Override public String validate(SemanticValue value) {
        if (value == null || value.type != SemanticValue.Type.PROPERTIES
            || !value.propertyValues().keySet().equals(new LinkedHashSet<>(Arrays.asList("kind", "intent")))) return "PCB配置须完整持有kind和intent";
        String kind = SemanticFields.text(value, "kind");
        if (!Arrays.asList("factory", "bio_chamber", "cooling_tower").contains(kind)) return "PCB配置型号不明";
        SemanticValue intent = SemanticFields.get(value, "intent");
        return intent != null && intent.type == SemanticValue.Type.PROPERTIES ? "" : "PCB配置须保留完整typed意图";
    }
    public static SemanticValue values(String kind, SemanticValue intent) {
        return SemanticValue.properties(SemanticValue.property("kind", SemanticValue.text(kind)), SemanticValue.property("intent", intent));
    }
    /** setter域按FLOAT原位反解；getter的两次float运算会丢回原整数，不承担配置身份。 */
    public static int traceSize(SemanticValue roughness) {
        if (roughness == null || roughness.type != SemanticValue.Type.FLOAT) return -1;
        int wanted = (int) roughness.bits(), result = -1;
        for (int width = 50; width <= 200; width++) if (Float.floatToIntBits(100f / width) == wanted) {
            if (result != -1) return -1;
            result = width;
        }
        return result;
    }
}
