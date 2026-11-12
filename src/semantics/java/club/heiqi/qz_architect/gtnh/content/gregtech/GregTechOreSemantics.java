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
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** MIT；矿石以材料、基底、小矿与天然状态自足表达，宿主数字编码只归安装边界。 */
public final class GregTechOreSemantics implements ContentSemanticsProvider {
    private static final java.util.regex.Pattern MATERIAL_PATTERN =
        java.util.regex.Pattern.compile("gregtech:[A-Za-z_][A-Za-z0-9_]*");
    public static final String PROVIDER = "qz:gregtech-ore";
    public static final String LEGACY = "gregtech:gt.blockores";
    private static final Set<String> IDENTITIES = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(
        "gregtech:gt.blockores2", "gregtech:gt.blockores3", "gregtech:gt.blockores4",
        "gregtech:gt.blockores5", "gregtech:gt.blockores6", "gregtech:gt.blockores7")));

    public static Set<String> identities() { return IDENTITIES; }

    public void install() {
        ContentSemantics.Capability capability = new ContentSemantics.Capability() {
            // 矿石解释与各向同性变换闭合，不调用其他语义能力。
            @Override public long interpretationWorkspaceBytes(ContentSemantics context, ContentRecord record) {
                return maximumInterpretationBytes();
            }
            public Interpretation interpret(ContentRecord record) throws IOException { return resolve(record); }
            public SemanticValue transform(ContentSemantics context, String identity, SemanticValue state,
                SpatialTransform transform) {
                // 原生矿石为无固有轴的完整立方体；旋镜不改变材料、基底、矿粒或天然资格。
                return state;
            }
        };
        for (String identity : IDENTITIES) ContentSemantics.register(identity, PROVIDER, null, capability);
    }

    public static SemanticValue state(String material, String substrate, boolean small, boolean natural) {
        return SemanticValue.properties(
            SemanticValue.property("material", SemanticValue.text(material)),
            SemanticValue.property("substrate", SemanticValue.text(substrate)),
            SemanticValue.property("small", SemanticValue.bool(small)),
            SemanticValue.property("natural", SemanticValue.bool(natural)),
            SemanticValue.property("block_entity", SemanticValue.bool(false)),
            SemanticValue.property("semantic_complete", SemanticValue.bool(true)));
    }

    public static SemanticValue gap(String reason) {
        return SemanticValue.properties(
            SemanticValue.property("block_entity", SemanticValue.bool(false)),
            SemanticValue.property("semantic_complete", SemanticValue.bool(false)),
            SemanticValue.property("semantic_gap", SemanticValue.text(reason)));
    }

    public static String problem(String identity, SemanticValue state) {
        if (!IDENTITIES.contains(identity)) return "未声明的GT矿石合同";
        if (state == null || state.type != SemanticValue.Type.PROPERTIES) return "GT矿石缺少正式状态";
        SemanticValue gap = SemanticFields.get(state, "semantic_gap");
        if (gap != null) {
            if (gap.type != SemanticValue.Type.TEXT) return "GT矿石缺口不是TEXT";
            if (!gap.text().isEmpty()) return gap.text();
        }
        if (!named(SemanticFields.get(state, "material"))) return "GT矿石缺少捕获时的命名材料";
        if (!named(SemanticFields.get(state, "substrate"))) return "GT矿石缺少命名基底";
        for (String key : Arrays.asList("small", "natural")) {
            SemanticValue value = SemanticFields.get(state, key);
            if (value == null || value.type != SemanticValue.Type.BOOLEAN) return "GT矿石布尔事实缺失或类型不符：" + key;
        }
        for (Map.Entry<String, SemanticValue> field : state.propertyValues().entrySet()) {
            String key = field.getKey();
            if (Arrays.asList("material", "substrate", "small", "natural", "semantic_gap").contains(key)) continue;
            if (key.equals("block_entity") && field.getValue().type == SemanticValue.Type.BOOLEAN) {
                if (field.getValue().bits() != 0) return "GT新矿石不承载旧矿石块实体";
                continue;
            }
            if (key.equals("semantic_complete") && field.getValue().type == SemanticValue.Type.BOOLEAN) {
                if (field.getValue().bits() == 0) return "GT矿石正式状态明确不完整";
                continue;
            }
            return "GT矿石尚未声明字段或类型：" + key;
        }
        return "";
    }

    private static boolean named(SemanticValue value) {
        return value != null && value.type == SemanticValue.Type.TEXT
            && MATERIAL_PATTERN.matcher(value.text()).matches();
    }

    private static Interpretation resolve(ContentRecord record) throws IOException {
        String problem = problem(record.contract, record.value);
        String material = SemanticFields.text(record.value, "material"), substrate = SemanticFields.text(record.value, "substrate");
        String resource = record.contract + "/" + material + "/" + substrate + "/"
            + (SemanticFields.flag(record.value, "small") ? "small" : "ore") + "/"
            + (SemanticFields.flag(record.value, "natural") ? "natural" : "placed");
        return new Interpretation(record.contract, record.value, false,
            problem.isEmpty() ? Collections.singletonList(new Material(resource, 0, 1)) : Collections.emptyList(),
            Collections.emptyList(), null, null, false, problem, record.value, new int[] {1, 2, 3},
            ContentSemantics.components(record), SemanticValue.properties(), problem.isEmpty());
    }
}
