package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 污染探测器只配置红石阈值；污染读数保留为来源观察，采样状态归原机生命周期。 */
public final class GregTechPollutionDetectorProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gtpp:pollution_detector", MACHINE = "pollutiondetector.01.tier.single";
    public static final int NATIVE_ID = 756, TIER = 0, METADATA = 0;
    public static final GregTechPollutionDetectorProfile INSTANCE = new GregTechPollutionDetectorProfile();
    // 三根均属于本叶：阈值是配置，另两根仅用于有界来源观察；writer只替换阈值根。
    private static final Set<String> SOURCE = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(
        "mRedstoneLevel", "mCurrentPollution", "mAveragePollution")));
    private GregTechPollutionDetectorProfile() {}
    @Override public Set<String> sourceFields() { return SOURCE; }
    @Override public long maximumInterpretationBytes() { return 0; }
    public static SemanticValue value(long threshold) {
        return SemanticValue.properties(SemanticValue.property("threshold", SemanticValue.longValue(threshold)));
    }
    public static long threshold(SemanticValue value) { return SemanticFields.get(value, "threshold").bits(); }
    @Override public String validate(SemanticValue value) {
        if (value == null || value.type != SemanticValue.Type.PROPERTIES
            || !value.propertyValues().keySet().equals(Collections.singleton("threshold"))) return "污染探测器须完整声明threshold";
        // 原生NBT是有符号LONG，工具加减无clamp；配置不是非负资源量。
        SemanticValue threshold = SemanticFields.get(value, "threshold");
        return threshold != null && threshold.type == SemanticValue.Type.LONG ? "" : "污染探测器阈值须为LONG";
    }
    @Override public String validate(SemanticValue value, SemanticValue state) {
        String invalid = validate(value); if (!invalid.isEmpty()) return invalid;
        if (!MACHINE.equals(SemanticFields.text(state, "machine"))) return "污染探测器只属于固定注册成品";
        if (SemanticFields.get(state, "strong_redstone") != null || SemanticFields.get(state, "redstone_outputs") != null)
            return "污染探测器红石输出属于目标运行态";
        SemanticValue inventory = SemanticFields.get(state, "inventory"), items = SemanticFields.get(inventory, "items");
        if (inventory != null && (inventory.type != SemanticValue.Type.PROPERTIES || SemanticFields.integer(inventory, "slots", -1) != 0
            || items == null || items.type != SemanticValue.Type.LIST || !items.list().isEmpty())) return "污染探测器须保持零槽空库存";
        SemanticValue resources = SemanticFields.get(state, "resources");
        if (resources == null) return "";
        if (resources.type != SemanticValue.Type.PROPERTIES) return "污染探测器资源须为compound";
        for (String key : Arrays.asList("stored_energy", "stored_steam")) {
            SemanticValue amount = SemanticFields.get(resources, key);
            if (amount != null && (amount.type != SemanticValue.Type.LONG || amount.bits() != 0)) return "污染探测器不承载能源：" + key;
        }
        SemanticValue fluids = SemanticFields.get(resources, "fluids");
        return fluids != null && (fluids.type != SemanticValue.Type.PROPERTIES || !fluids.propertyValues().isEmpty()) ? "污染探测器不承载流体" : "";
    }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return validate(value).isEmpty() ? value : null; }
}
