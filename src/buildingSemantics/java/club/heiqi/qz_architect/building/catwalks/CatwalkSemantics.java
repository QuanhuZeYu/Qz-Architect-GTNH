package club.heiqi.qz_architect.building.catwalks;

import java.io.IOException;
import java.util.Collections;
import java.util.Set;

import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.ContentSemantics;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialState;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 走道和笼梯必须直立；支柱只受无向轴约束。 */
public final class CatwalkSemantics implements ContentSemantics.Capability {
    public static final String PROVIDER = "qz:catwalks";

    private CatwalkSemantics() {}

    public static Set<String> identities() {
        return CatwalkState.identities();
    }

    public static void install() {
        CatwalkSemantics rules = new CatwalkSemantics();
        for (String identity : identities()) {
            ContentSemantics.register(identity, PROVIDER, null, rules);
        }
    }

    @Override
    public long interpretationWorkspaceBytes(ContentSemantics context, ContentRecord record) {
        return maximumInterpretationBytes();
    }

    @Override
    public Interpretation interpret(ContentRecord record) throws IOException {
        CatwalkState state = CatwalkState.decode(record.contract, record.value);
        String problem = SemanticFields.text(record.value, "semantic_gap");
        if (state == null && (problem == null || problem.isEmpty())) {
            problem = "走道构件带有未知的姿态或附件：" + record.contract;
        }
        return new Interpretation(record.contract, record.value, false,
            state == null ? Collections.emptyList() : state.products, Collections.emptyList(), null,
            null, false, state == null ? problem : "", record.value, new int[] { 1, 2, 3 },
            ContentSemantics.components(record), SemanticValue.properties(), state != null);
    }

    @Override
    public SemanticValue fitOrientation(ContentSemantics context, String identity, SemanticValue source,
        SpatialTransform transform, SemanticValue exact) {
        if (exact != null) return null;
        CatwalkState state = CatwalkState.decode(identity, source);
        if (state == null || state.column) return null;
        return transform(identity, source, transform.uprightOrientation());
    }

    @Override
    public SemanticValue transform(String identity, SemanticValue value, SpatialTransform transform) {
        if (transform.isTranslation() || CatwalkState.decode(identity, value) == null) return value;
        SemanticValue moved = SpatialState.transform(value, transform);
        return CatwalkState.decode(identity, moved) == null ? null : moved;
    }
}
