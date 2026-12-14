package club.heiqi.qz_architect.building.lighting;

import java.io.IOException;
import java.util.Collections;

import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.ContentSemantics;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialState;
import club.heiqi.qz_architect.core.space.SpatialTransform;

public final class LightingSemantics implements ContentSemantics.Capability {
    public static final String PROVIDER = "qz:lighting";
    private final Lamp lamp;

    private LightingSemantics(Lamp lamp) {
        this.lamp = lamp;
    }

    public static void install() {
        for (Lamp lamp : Lamp.values()) {
            ContentSemantics.register(lamp.identity, PROVIDER, null, new LightingSemantics(lamp));
        }
    }

    @Override
    public long interpretationWorkspaceBytes(ContentSemantics context, ContentRecord record) {
        return maximumInterpretationBytes();
    }

    @Override
    public Interpretation interpret(ContentRecord record) throws IOException {
        Lamp.State state = lamp.decode(record.value);
        String problem = SemanticFields.text(record.value, "semantic_gap");
        if (state == null && (problem == null || problem.isEmpty())) {
            problem = "未知灯具型号、染色或安装方向：" + lamp.identity;
        }
        return new Interpretation(record.contract, record.value, true,
            state == null ? Collections.emptyList() : state.products(), Collections.emptyList(), "", null, false,
            state == null ? problem : "", record.value, new int[] { 1, 2, 3 }, ContentSemantics.components(record),
            SemanticValue.properties(), state != null);
    }

    @Override
    public SemanticValue fitOrientation(ContentSemantics context, String identity, SemanticValue source,
        SpatialTransform transform, SemanticValue exact) {
        if (exact != null || lamp != Lamp.TORCH && lamp != Lamp.CHANDELIER) return null;
        // 两种灯体只记录固有上方，没有可独立旋转的出光面。
        return lamp.decode(source) == null ? null : source;
    }

    @Override
    public SemanticValue transform(String identity, SemanticValue value, SpatialTransform transform) {
        if (transform.isTranslation() || lamp.decode(value) == null) return value;
        SemanticValue moved = SpatialState.transform(value, transform);
        return lamp.decode(moved) == null ? null : moved;
    }
}
