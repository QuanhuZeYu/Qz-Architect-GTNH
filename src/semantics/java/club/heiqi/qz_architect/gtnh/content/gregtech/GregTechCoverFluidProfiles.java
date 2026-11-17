package club.heiqi.qz_architect.gtnh.content.gregtech;

import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 流体盖板表达本面的准入与溢流策略；罐中资源及自然tick归载体。 */
public final class GregTechCoverFluidProfiles {
    public static final String LIMITER = "gregtech:fluid_limiter", OVERFLOW_VALVE = "gtplusplus:overflow_valve";
    private GregTechCoverFluidProfiles() {}

    public static GregTechCoverProfiles.Profile limiter() { return new Limiter(); }

    public static GregTechCoverProfiles.Profile overflowValve() { return new OverflowValve(); }

    private abstract static class FluidPolicy implements GregTechCoverProfiles.Profile {
        @Override public long maximumInterpretationBytes() { return 0; }
        // 配置属于挂面；旋镜只变换外层worldSide。
        @Override public SemanticValue transform(SemanticValue values, SpatialTransform transform) { return values; }
    }
    private static final class Limiter extends FluidPolicy {
        @Override public String problem(SemanticValue values) {
            if (values == null || values.type != SemanticValue.Type.PROPERTIES || values.propertyValues().size() != 1)
                return "流体限流盖板需要唯一fill_threshold配置";
            SemanticValue threshold = SemanticFields.get(values, "fill_threshold");
            if (threshold == null || threshold.type != SemanticValue.Type.FLOAT)
                return "流体限流阈值需要FLOAT";
            float ratio = Float.intBitsToFloat((int) threshold.bits());
            return ratio >= 0 && ratio <= 1 ? "" : "流体限流阈值须为0到1的有限比例";
        }
    }
    private static final class OverflowValve extends FluidPolicy {
        @Override public String problem(SemanticValue values) {
            if (values == null || values.type != SemanticValue.Type.PROPERTIES || values.propertyValues().size() != 4
                || !nonnegativeInteger(values, "void_threshold") || !nonnegativeInteger(values, "voiding_rate")
                || !permission(values, "input_permitted") || !permission(values, "output_permitted"))
                return "溢流阀需要非负INT阈值和速率，以及独立BOOLEAN输入与输出许可";
            return "";
        }
        // 0关闭原生溢流；所属材料档位的上界由固定Prepared核对，不以载体现有容量裁剪。
    }
    private static boolean nonnegativeInteger(SemanticValue values, String name) {
        SemanticValue value = SemanticFields.get(values, name);
        return value != null && value.type == SemanticValue.Type.INT && value.bits() >= 0;
    }
    private static boolean permission(SemanticValue values, String name) {
        SemanticValue value = SemanticFields.get(values, name);
        return value != null && value.type == SemanticValue.Type.BOOLEAN;
    }
}
