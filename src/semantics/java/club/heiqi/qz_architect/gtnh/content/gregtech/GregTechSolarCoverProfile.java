package club.heiqi.qz_architect.gtnh.content.gregtech;

import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 污垢属于盖板持久状态；电压来自注册材料，天气由自然执行重新观测。 */
public final class GregTechSolarCoverProfile {
    public static final String ID = "gregtech:solar_panel";
    private static final GregTechCoverProfiles.Profile PROFILE = new GregTechCoverProfiles.Profile() {
        @Override public long maximumInterpretationBytes() { return 0; }
        @Override public String problem(SemanticValue values) {
            if (values == null || values.type != SemanticValue.Type.PROPERTIES || values.propertyValues().size() != 1)
                return "太阳能盖板需要唯一的dirt配置";
            SemanticValue dirt = SemanticFields.get(values, "dirt");
            return dirt != null && dirt.type == SemanticValue.Type.INT && dirt.bits() >= 0 && dirt.bits() <= 100
                ? "" : "太阳能盖板dirt需要0到100的INT";
        }
        @Override public String placementProblem(String side, SemanticValue configuration) {
            // 原生允许六面安装，但非UP第一次执行会清空整个正文；拒绝变换后丢失污垢。
            return "up".equals(side) || SemanticFields.get(configuration, "dirt").bits() == 0
                ? "" : "非顶部太阳能盖板无法保留非零污垢";
        }
        @Override public SemanticValue transform(SemanticValue values, SpatialTransform transform) { return values; }
    };

    private GregTechSolarCoverProfile() {}
    public static GregTechCoverProfiles.Profile profile() { return PROFILE; }
}
