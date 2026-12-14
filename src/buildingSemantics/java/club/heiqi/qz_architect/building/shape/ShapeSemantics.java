package club.heiqi.qz_architect.building.shape;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.ContentSemantics;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 普通与发光载体共享形状规则。成品需求在纯语义中按材质区分，宿主负责物品根资料。 */
public final class ShapeSemantics implements ContentSemantics.Capability {
    public static final String CONTRACT = "ArchitectureCraft:shape";
    public static final String CONTRACT_SE = "ArchitectureCraft:shapeSE";
    public static final String PROVIDER = "qz:architecturecraft-shape";

    private ShapeSemantics() {}

    public static void install() {
        ShapeSemantics rules = new ShapeSemantics();
        ContentSemantics.register(CONTRACT, PROVIDER, null, rules);
        ContentSemantics.register(CONTRACT_SE, PROVIDER, null, rules);
    }

    @Override
    public long interpretationWorkspaceBytes(ContentSemantics context, ContentRecord record) {
        return maximumInterpretationBytes();
    }

    @Override
    public Interpretation interpret(ContentRecord record) {
        ShapeState state = ShapeState.decode(record.value);
        String problem = SemanticFields.text(record.value, "semantic_gap");
        if (state != null) {
            problem = state.problem();
        } else if (problem == null || problem.isEmpty()) {
            problem = "建筑形状缺少完整的材料或姿态字段";
        }
        List<Material> materials = new ArrayList<>(2);
        if (problem.isEmpty()) {
            materials.add(new Material(record.contract + "/" + state.shape + "/" + state.base, state.baseMeta, 1));
            if (state.secondary != null) {
                String item = state.window() ? state.secondary : "ArchitectureCraft:cladding/" + state.secondary;
                materials.add(new Material(item, state.secondaryMeta, 1));
            }
        }
        return new Interpretation(record.contract, record.value, true, materials, Collections.emptyList(), "",
            null, false, problem, record.value, new int[] { 1, 2, 3 }, Collections.emptyList(),
            SemanticValue.properties(), problem.isEmpty());
    }

    @Override
    public SemanticValue fitOrientation(ContentSemantics context, String identity, SemanticValue source,
        SpatialTransform transform, SemanticValue exact) {
        if (exact != null) return null;
        ShapeState state = ShapeState.decode(source);
        if (state == null || !state.problem().isEmpty()) return null;
        ShapeState target = ShapeOrientation.fit(state, transform);
        return target.problem().isEmpty() ? target.value() : null;
    }

    @Override
    public SemanticValue transform(String identity, SemanticValue value, SpatialTransform transform) {
        if (transform.isTranslation()) {
            return value;
        }
        ShapeState state = ShapeState.decode(value);
        if (state == null || !state.problem().isEmpty()) {
            return value;
        }
        ShapeState target = ShapeOrientation.transform(state, transform);
        return target == null ? null : target.value();
    }
}
