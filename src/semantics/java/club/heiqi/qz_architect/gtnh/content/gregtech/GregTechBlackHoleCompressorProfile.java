package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Collections;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 黑洞渲染开关属于玩家配置，催化权益由独立资源profile持有。 */
public final class GregTechBlackHoleCompressorProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:black_hole_render";
    public static final GregTechBlackHoleCompressorProfile INSTANCE = new GregTechBlackHoleCompressorProfile();
    private GregTechBlackHoleCompressorProfile() {}
    @Override public Set<String> sourceFields() { return Collections.singleton("shouldRender"); }
    @Override public String validate(SemanticValue value) {
        SemanticValue render = SemanticFields.get(value, "shouldRender");
        return value != null && value.type == SemanticValue.Type.PROPERTIES && value.propertyValues().keySet().equals(Collections.singleton("shouldRender"))
            && render != null && render.type == SemanticValue.Type.BOOLEAN ? "" : "黑洞render配置须仅持有shouldRender BOOLEAN";
    }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return value; }
    public static SemanticValue values(boolean render) { return SemanticValue.properties(SemanticValue.property("shouldRender", SemanticValue.bool(render))); }
}
