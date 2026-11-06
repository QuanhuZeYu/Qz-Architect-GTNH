package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 长距端点的medium是成品固有属性；原target缓存只保留在来源中，由正常管网运行重建。 */
public final class GregTechLongDistanceProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:long_distance_pipeline";
    public static final GregTechLongDistanceProfile INSTANCE = new GregTechLongDistanceProfile();
    private static final Set<String> SOURCE = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("target", "target.x", "target.y", "target.z")));
    private static final Set<String> FIELDS = Collections.singleton("medium");
    private GregTechLongDistanceProfile() {}

    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return SOURCE; }
    @Override public String validate(SemanticValue value) {
        return value != null && value.type == SemanticValue.Type.PROPERTIES && value.propertyValues().keySet().equals(FIELDS)
            && Arrays.asList("fluid", "item").contains(SemanticFields.text(value, "medium")) ? "" : "长距端点只声明成品固有medium=fluid/item";
    }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) {
        return validate(value).isEmpty() ? value : null;
    }
    // target四根仅归属原生运行资料。缓存格式、解析结果与坐标不参与蓝图准入或施工。
    @Override public String sourceProblem(SemanticValue source) { return ""; }
}
