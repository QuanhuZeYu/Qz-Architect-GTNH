package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialState;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 六侧集合与红石值图的共同规则；字段是否必填及检查顺序归调用方。 */
final class GregTechSides {
    private GregTechSides() {}

    static String setProblem(SemanticValue sides, String field, String shapeProblem, String sideProblem) {
        if (sides == null || sides.type != SemanticValue.Type.LIST) return shapeProblem + field;
        Set<String> seen = new HashSet<>();
        for (SemanticValue side : sides.list())
            if (side.type != SemanticValue.Type.TEXT || !GregTechMetaState.SIDES.contains(side.text()) || !seen.add(side.text())) return sideProblem + field;
        return "";
    }

    static String redstoneProblem(SemanticValue outputs, Set<String> derived, String shapeProblem, String strengthProblem) {
        String problem = redstoneValuesProblem(outputs, shapeProblem, strengthProblem);
        if (!problem.isEmpty()) return problem;
        for (String side : GregTechMetaState.SIDES)
            if (!derived.contains(side) && SemanticFields.get(outputs, side) == null) return shapeProblem + "：" + side;
        return "";
    }
    static String redstoneValuesProblem(SemanticValue outputs, String shapeProblem, String strengthProblem) {
        if (outputs == null || outputs.type != SemanticValue.Type.PROPERTIES) return shapeProblem;
        for (String side : outputs.propertyValues().keySet()) {
            if (!GregTechMetaState.SIDES.contains(side)) return shapeProblem + "：未知侧面" + side;
            SemanticValue strength = SemanticFields.get(outputs, side);
            if (strength.type != SemanticValue.Type.INT || strength.bits() < 0 || strength.bits() > 15) return strengthProblem + side;
        }
        return "";
    }

    static SemanticValue transformSet(SemanticValue sides, SpatialTransform transform) {
        List<SemanticValue> values = new ArrayList<>();
        for (SemanticValue side : sides.list()) {
            String target = SpatialState.direction(side.text(), transform);
            if (target == null) return null;
            values.add(SemanticValue.text(target));
        }
        values.sort((a, b) -> Integer.compare(GregTechMetaState.SIDES.indexOf(a.text()), GregTechMetaState.SIDES.indexOf(b.text())));
        return SemanticValue.list(values);
    }

    /** 只映射世界面键，不解释值；配额与红石继续沿各自合法域。 */
    static SemanticValue transformValues(SemanticValue source, SpatialTransform transform) {
        List<SemanticValue.Property> values = new ArrayList<>();
        for (String side : source.propertyValues().keySet()) {
            String target = SpatialState.direction(side, transform);
            if (target == null) return null;
            values.add(SemanticValue.property(target, SemanticFields.get(source, side)));
        }
        return SemanticValue.properties(values.toArray(new SemanticValue.Property[0]));
    }
}
