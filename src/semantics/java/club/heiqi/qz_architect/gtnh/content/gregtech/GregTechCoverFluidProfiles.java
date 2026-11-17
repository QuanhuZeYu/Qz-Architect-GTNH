package club.heiqi.qz_architect.gtnh.content.gregtech;

import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 被动流体盖板只表达本面的准入策略，不表达罐中资源或推进原生流体操作。 */
public final class GregTechCoverFluidProfiles {
    public static final String LIMITER = "gregtech:fluid_limiter";
    private GregTechCoverFluidProfiles() {}

    public static GregTechCoverProfiles.Profile limiter() { return new Limiter(); }

    private static final class Limiter implements GregTechCoverProfiles.Profile {
        @Override public long maximumInterpretationBytes() { return 0; }
        @Override public String problem(SemanticValue values) {
            if (values == null || values.type != SemanticValue.Type.PROPERTIES || values.propertyValues().size() != 1)
                return "流体限流盖板需要唯一fill_threshold配置";
            SemanticValue threshold = SemanticFields.get(values, "fill_threshold");
            if (threshold == null || threshold.type != SemanticValue.Type.FLOAT)
                return "流体限流阈值需要FLOAT";
            float ratio = Float.intBitsToFloat((int) threshold.bits());
            return ratio >= 0 && ratio <= 1 ? "" : "流体限流阈值须为0到1的有限比例";
        }
        // 比例属于盖板本面的策略；旋镜只变换外层worldSide，保留螺丝刀产生的原生FLOAT位型。
        @Override public SemanticValue transform(SemanticValue values, SpatialTransform transform) { return values; }
    }
}
