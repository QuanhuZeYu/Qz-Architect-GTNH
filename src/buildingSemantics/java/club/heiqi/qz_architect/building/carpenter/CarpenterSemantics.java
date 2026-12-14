package club.heiqi.qz_architect.building.carpenter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import club.heiqi.qz_architect.building.carpenter.CarpenterState.Part;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.ContentSemantics;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 三种木匠载体共享装饰和材料规则，原生物品可用性由宿主在执行时核验。 */
public final class CarpenterSemantics implements ContentSemantics.Capability {
    public static final String BLOCK = "CarpentersBlocks:blockCarpentersBlock";
    public static final String SLOPE = "CarpentersBlocks:blockCarpentersSlope";
    public static final String STAIRS = "CarpentersBlocks:blockCarpentersStairs";
    public static final String PROVIDER = "qz:carpenters-blocks";

    private CarpenterSemantics() {}

    public static void install() {
        CarpenterSemantics rules = new CarpenterSemantics();
        ContentSemantics.register(BLOCK, PROVIDER, null, rules);
        ContentSemantics.register(SLOPE, PROVIDER, null, rules);
        ContentSemantics.register(STAIRS, PROVIDER, null, rules);
    }

    @Override
    public long interpretationWorkspaceBytes(ContentSemantics context, ContentRecord record) {
        return maximumInterpretationBytes();
    }

    @Override
    public Interpretation interpret(ContentRecord record) {
        CarpenterState state = CarpenterState.decode(record.contract, record.value);
        String problem = SemanticFields.text(record.value, "semantic_gap");
        if (state != null) {
            problem = state.problem();
        } else if (problem == null || problem.isEmpty()) {
            problem = "木匠载体缺少完整的形状、姿态或装饰字段";
        }
        List<Material> materials = new ArrayList<>();
        if (problem.isEmpty()) {
            materials.add(new Material(record.contract, state.mainMeta(), 1));
            for (int side = 0; side <= CarpenterState.BODY; side++) {
                Part cover = state.cover(side);
                if (cover != null) {
                    materials.add(new Material(cover.item, CarpenterCover.itemMeta(cover), 1));
                }
                add(materials, state.dye(side));
                add(materials, state.overlay(side));
            }
            add(materials, state.illuminator);
        }
        return new Interpretation(record.contract, record.value, true, materials, Collections.emptyList(), "",
            null, false, problem, record.value, new int[] { 1, 2, 3 }, Collections.emptyList(),
            SemanticValue.properties(), problem.isEmpty());
    }

    private static void add(List<Material> materials, Part part) {
        if (part != null) {
            materials.add(new Material(part.item, part.meta, 1));
        }
    }

    @Override
    public SemanticValue fitOrientation(ContentSemantics context, String identity, SemanticValue source,
        SpatialTransform transform, SemanticValue exact) {
        if (exact != null) return null;
        CarpenterState state = CarpenterState.decode(identity, source);
        if (state == null || !state.problem().isEmpty()) return null;
        CarpenterState target = CarpenterOrientation.fit(state, transform);
        return target == null || !target.problem().isEmpty() ? null : target.value();
    }

    @Override
    public SemanticValue transform(String identity, SemanticValue value, SpatialTransform transform) {
        if (transform.isTranslation()) {
            return value;
        }
        CarpenterState state = CarpenterState.decode(identity, value);
        if (state == null || !state.problem().isEmpty()) {
            return value;
        }
        CarpenterState target = CarpenterOrientation.transform(state, transform);
        return target == null ? null : target.value();
    }
}
