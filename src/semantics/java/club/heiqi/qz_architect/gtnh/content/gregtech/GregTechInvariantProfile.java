package club.heiqi.qz_architect.gtnh.content.gregtech;

import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 配置不随空间变换改变；沿所属值校验保留原值，非法值仍拒绝变换。 */
interface GregTechInvariantProfile extends GregTechMetaProfiles.Profile {
    @Override default SemanticValue transform(SemanticValue value, SpatialTransform transform) {
        return validate(value).isEmpty() ? value : null;
    }
}
