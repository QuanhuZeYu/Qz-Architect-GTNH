package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 流体传输配置相对挂面；周期只由外层tick_interval表达。 */
public final class GregTechFluidTransferCoverProfiles {
    public static final String DRAIN = "gregtech:drain", REGULATOR = "gregtech:fluid_regulator", STEAM_REGULATOR = "gregtech:steam_regulator";
    public static final String AMOUNT_PER_CYCLE = "amount_per_cycle";
    public static final List<String> DRAIN_MODES = Collections.unmodifiableList(Arrays.asList("import", "no_fluid"));
    // Drain的通行和自然tick有各自的原生判定，不能把原生条件名简化成单一工作开关。
    public static final List<String> DRAIN_CONDITIONS = Collections.unmodifiableList(Arrays.asList("always", "conditional", "inverted"));
    // 调节器按实际判定命名；对应原生Always、Conditional、Inverted的保存顺序。
    public static final List<String> REGULATOR_CONDITIONS = Collections.unmodifiableList(Arrays.asList("always", "when_disabled", "when_enabled"));
    private static final GregTechCoverProfiles.Profile DRAIN_PROFILE = new Drain(), REGULATOR_PROFILE = new Regulator();
    private GregTechFluidTransferCoverProfiles() {}

    public static GregTechCoverProfiles.Profile drain() { return DRAIN_PROFILE; }
    public static GregTechCoverProfiles.Profile regulator() { return REGULATOR_PROFILE; }

    private abstract static class TransferPolicy implements GregTechCoverProfiles.Profile {
        @Override public long maximumInterpretationBytes() { return 0; }
        @Override public SemanticValue transform(SemanticValue values, SpatialTransform transform) { return values; }
    }
    private static final class Drain extends TransferPolicy {
        @Override public String problem(SemanticValue values) {
            if (values == null || values.type != SemanticValue.Type.PROPERTIES || values.propertyValues().size() != 2
                || !DRAIN_MODES.contains(SemanticFields.text(values, "mode"))
                || !DRAIN_CONDITIONS.contains(SemanticFields.text(values, "condition")))
                return "排液盖板需要原生mode与condition";
            return "";
        }
    }
    private static final class Regulator extends TransferPolicy {
        @Override public String problem(SemanticValue values) {
            if (values == null || values.type != SemanticValue.Type.PROPERTIES || values.propertyValues().size() != 2
                || !REGULATOR_CONDITIONS.contains(SemanticFields.text(values, "condition")))
                return "调节器需要有符号amount_per_cycle与工作条件，周期仅使用外层tick_interval";
            SemanticValue amount = SemanticFields.get(values, AMOUNT_PER_CYCLE);
            // 正数输出、负数输入、0停止；材料与周期决定的边界由宿主校验。
            return amount != null && amount.type == SemanticValue.Type.INT ? "" : "调节器每周期传输量需要有符号INT";
        }
    }
}
