package club.heiqi.qz_architect.building.binnie;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.ContentSemantics;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 成品按纹样与两种材质计件；安装方向只参与现场比较。 */
public final class BinnieSemantics implements ContentSemantics.Capability {
    public static final String PROVIDER = "qz:binnie-design";
    public static final String WOOD = "ExtraTrees:carpentry";
    public static final String PANEL = "ExtraTrees:panel";
    public static final String GLASS = "ExtraTrees:stainedglass";
    public static final String CERAMIC = "Botany:ceramic";
    public static final String STAINED = "Botany:stained";
    public static final String PATTERN = "Botany:ceramicPattern";
    public static final String BRICK = "Botany:ceramicBrick";
    private static final List<String> BLOCKS = Collections.unmodifiableList(Arrays.asList(
        WOOD, PANEL, GLASS, CERAMIC, STAINED, PATTERN, BRICK));

    private BinnieSemantics() {}

    public static List<String> identities() {
        return BLOCKS;
    }

    public static boolean designed(String identity) {
        return WOOD.equals(identity) || PANEL.equals(identity) || GLASS.equals(identity) || PATTERN.equals(identity);
    }

    public static void install() {
        BinnieSemantics rules = new BinnieSemantics();
        for (String identity : BLOCKS) {
            ContentSemantics.register(identity, PROVIDER, null, rules);
        }
    }

    @Override
    public long interpretationWorkspaceBytes(ContentSemantics context, ContentRecord record) {
        return maximumInterpretationBytes();
    }

    @Override
    public Interpretation interpret(ContentRecord record) {
        BinnieState state = BinnieState.decode(record.contract, record.value);
        String problem = "";
        List<Material> products = Collections.emptyList();
        if (state == null) {
            problem = SemanticFields.text(record.value, "semantic_gap");
            if (problem == null || problem.isEmpty()) {
                problem = "Binnie 材质、纹样或安装方向无法表达";
            }
        } else {
            String name = record.contract + "/" + state.primary;
            if (!state.pattern.isEmpty()) {
                name += "/" + state.secondary + "/" + state.pattern;
            }
            products = Collections.singletonList(new Material(name, 0, 1));
        }
        return new Interpretation(record.contract, record.value, true, products, Collections.emptyList(), "",
            null, false, problem, record.value, new int[] { 1, 2, 3 }, Collections.emptyList(),
            SemanticValue.properties(), problem.isEmpty());
    }

    @Override
    public SemanticValue fitOrientation(ContentSemantics context, String identity, SemanticValue source,
        SpatialTransform transform, SemanticValue exact) {
        if (exact != null || !designed(identity)) return null;
        BinnieState state = BinnieState.decode(identity, source);
        return state == null ? null : state.fit(transform);
    }

    @Override
    public SemanticValue transform(String identity, SemanticValue value, SpatialTransform transform) {
        if (transform.isTranslation()) return value;
        BinnieState state = BinnieState.decode(identity, value);
        if (state == null || !designed(identity)) return value;
        return state.transform(transform);
    }
}
