package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialState;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 只保存原生水平front；固定向上、无镜像是该能力的边界，不冒充ExtendedFacing。 */
public final class GregTechBaseFacingProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:base_facing";
    public static final GregTechBaseFacingProfile INSTANCE = new GregTechBaseFacingProfile();
    public static final List<String> DIRECTIONS = Collections.unmodifiableList(Arrays.asList("north", "south", "west", "east"));
    @Override public long maximumInterpretationBytes() { return 0; }
    public static SemanticValue facing(String forward) { return SemanticValue.properties(SemanticValue.property("forward", SemanticValue.text(forward))); }
    @Override public String validate(SemanticValue value) {
        if (value == null || value.type != SemanticValue.Type.PROPERTIES || value.propertyValues().size() != 1
            || !DIRECTIONS.contains(SemanticFields.text(value, "forward"))) return "普通控制器只接受forward水平四向";
        return "";
    }
    @Override public String validate(SemanticValue value, SemanticValue state) {
        String problem = validate(value); if (!problem.isEmpty()) return problem;
        SemanticValue alias = SemanticFields.get(state, "facing");
        if (alias != null && (alias.type != SemanticValue.Type.TEXT || !alias.text().equals(SemanticFields.text(value, "forward")))) return "普通front与共同facing不符";
        if (SemanticFields.get(SemanticFields.get(state, "profiles"), GregTechAlignmentProfile.ID) != null) return "普通front不能与extended姿态共同声明";
        SemanticValue up = SemanticFields.get(state, "up"), mirror = SemanticFields.get(state, "mirrored");
        if (up != null && (up.type != SemanticValue.Type.TEXT || !"up".equals(up.text()))) return "普通控制器不支持改变up";
        if (mirror != null && (mirror.type != SemanticValue.Type.BOOLEAN || SemanticFields.flag(state, "mirrored"))) return "普通控制器不支持镜像";
        return "";
    }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) {
        if (!validate(value).isEmpty() || !"up".equals(SpatialState.direction("up", transform))) return null;
        int[] basis = transform.basis(); int inversions = 0;
        for (int i = 0; i < 3; i++) for (int j = i + 1; j < 3; j++) if (Math.abs(basis[i]) > Math.abs(basis[j])) inversions++;
        boolean reflected = (inversions & 1) != 0;
        for (int axis : basis) if (axis < 0) reflected = !reflected;
        if (reflected) return null;
        String forward = SpatialState.direction(SemanticFields.text(value, "forward"), transform);
        return DIRECTIONS.contains(forward) ? facing(forward) : null;
    }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform, SemanticValue state) {
        return validate(value, state).isEmpty() ? transform(value, transform) : null;
    }
    @Override public Set<String> sourceFields() { return Collections.singleton("mFacing"); }
}
