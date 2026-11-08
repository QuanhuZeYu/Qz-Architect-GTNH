package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.ContentSemantics;
import club.heiqi.qz_architect.core.content.ContentSemanticsProvider;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialState;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 薄垫以命名种类和固有上方表达；现场支撑、物品编码与交互效果归宿主。 */
public final class GregTechPadSemantics implements ContentSemanticsProvider {
    public static final String IDENTITY = "gregtech:gt.blockpad";
    public static final String PROVIDER = "qz:gregtech-pad";
    public static final String BOUNCY = "gregtech:PadBouncy";
    public static final String STICKY = "gregtech:PadSticky";
    private static final Set<String> VARIANTS = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(BOUNCY, STICKY)));

    public static Set<String> identities() { return Collections.singleton(IDENTITY); }
    public static Set<String> variants() { return VARIANTS; }
    public void install() {
        ContentSemantics.register(IDENTITY, PROVIDER, null, new ContentSemantics.Capability() {
            // 薄垫解释与固有上方变换闭合，不调用其他语义能力。
            @Override public long interpretationWorkspaceBytes(ContentSemantics context, ContentRecord record) {
                return maximumInterpretationBytes();
            }
            public Interpretation interpret(ContentRecord record) throws IOException { return resolve(record); }
            public SemanticValue transform(ContentSemantics context, String identity, SemanticValue state,
                SpatialTransform transform) { return SpatialState.transform(defaults(state), transform); }
        });
    }
    public static SemanticValue state(String variant) {
        return SemanticValue.properties(
            SemanticValue.property("variant", SemanticValue.text(variant)),
            SemanticValue.property("up", SemanticValue.text("up")),
            SemanticValue.property("block_entity", SemanticValue.bool(false)),
            SemanticValue.property("semantic_complete", SemanticValue.bool(true)));
    }
    /** 缺省上方和无块实体沿原生薄垫定义，显式保存的方向与字段类型保持原值。 */
    public static SemanticValue defaults(SemanticValue state) {
        if (state == null || state.type != SemanticValue.Type.PROPERTIES) return state;
        if (SemanticFields.get(state, "up") == null) state = SemanticFields.with(state, "up", SemanticValue.text("up"));
        if (SemanticFields.get(state, "block_entity") == null) state = SemanticFields.with(state, "block_entity", SemanticValue.bool(false));
        return state;
    }
    public static String problem(String identity, SemanticValue state) {
        return problemNormalized(identity, defaults(state));
    }
    // 解释与公共校验入口共用一次默认值归一后的状态。
    private static String problemNormalized(String identity, SemanticValue state) {
        if (!IDENTITY.equals(identity)) return "未声明的GT薄垫合同";
        if (state == null || state.type != SemanticValue.Type.PROPERTIES) return "GT薄垫缺少正式状态";
        SemanticValue variant = SemanticFields.get(state, "variant"), up = SemanticFields.get(state, "up");
        if (variant == null || variant.type != SemanticValue.Type.TEXT || !VARIANTS.contains(variant.text()))
            return "GT薄垫缺少已声明的命名种类";
        if (up.type != SemanticValue.Type.TEXT
            || !Arrays.asList("down", "up", "north", "south", "west", "east").contains(up.text()))
            return "GT薄垫固有上方缺少命名方向";
        for (Map.Entry<String, SemanticValue> field : state.propertyValues().entrySet()) {
            String key = field.getKey();
            if (key.equals("variant") || key.equals("up")) continue;
            if (key.equals("block_entity") && field.getValue().type == SemanticValue.Type.BOOLEAN) {
                if (field.getValue().bits() != 0) return "GT薄垫不承载块实体状态";
                continue;
            }
            if (key.equals("semantic_complete") && field.getValue().type == SemanticValue.Type.BOOLEAN) {
                if (field.getValue().bits() == 0) return "GT薄垫正式状态明确不完整";
                continue;
            }
            if (key.equals("semantic_gap") && field.getValue().type == SemanticValue.Type.TEXT) {
                if (!field.getValue().text().isEmpty()) return field.getValue().text();
                continue;
            }
            return "GT薄垫尚未声明字段或类型：" + key;
        }
        return "";
    }
    private static Interpretation resolve(ContentRecord record) throws IOException {
        SemanticValue state = defaults(record.value);
        String problem = problemNormalized(record.contract, state), variant = SemanticFields.text(state, "variant");
        return new Interpretation(record.contract, state, false,
            VARIANTS.contains(variant) ? Collections.singletonList(new Material(variant, 0, 1)) : Collections.emptyList(),
            Collections.emptyList(), null, null, false, problem, state, new int[] {1, 2, 3},
            ContentSemantics.components(record), SemanticValue.properties(), problem.isEmpty());
    }
}
