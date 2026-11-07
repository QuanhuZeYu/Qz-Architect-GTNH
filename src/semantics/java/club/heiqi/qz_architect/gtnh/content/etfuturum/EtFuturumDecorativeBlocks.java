package club.heiqi.qz_architect.gtnh.content.etfuturum;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.ContentSemantics;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 各向同性装饰成品的命名种类；各面共用贴图，不携带固有轴或上方。 */
public final class EtFuturumDecorativeBlocks {
    public static final String PROVIDER = "qz:etfuturum-decorative";
    public static final Map<String, List<String>> VARIANTS;
    static {
        Map<String, List<String>> names = new LinkedHashMap<>();
        names.put("etfuturum:cobbled_deepslate", Collections.singletonList("etfuturum:cobbled_deepslate"));
        names.put("etfuturum:polished_deepslate", Collections.singletonList("etfuturum:polished_deepslate"));
        names.put("etfuturum:deepslate_bricks", Collections.unmodifiableList(Arrays.asList(
            "etfuturum:deepslate_bricks", "etfuturum:cracked_deepslate_bricks", "etfuturum:deepslate_tiles",
            "etfuturum:cracked_deepslate_tiles", "etfuturum:chiseled_deepslate")));
        names.put("etfuturum:calcite", Collections.singletonList("etfuturum:calcite"));
        names.put("etfuturum:smooth_basalt", Collections.singletonList("etfuturum:smooth_basalt"));
        names.put("etfuturum:tuff", Collections.unmodifiableList(Arrays.asList(
            "etfuturum:tuff", "etfuturum:polished_tuff", "etfuturum:tuff_bricks")));
        names.put("etfuturum:blackstone", Collections.unmodifiableList(Arrays.asList(
            "etfuturum:polished_blackstone", "etfuturum:polished_blackstone_bricks",
            "etfuturum:cracked_polished_blackstone_bricks", "etfuturum:chiseled_polished_blackstone")));
        // 三种下界砖共用 red_netherbrick 注册身份；列表中的命名只表示成品种类。
        names.put("etfuturum:red_netherbrick", Collections.unmodifiableList(Arrays.asList(
            "etfuturum:red_nether_bricks", "etfuturum:cracked_nether_bricks", "etfuturum:chiseled_nether_bricks")));
        names.put("etfuturum:end_bricks", Collections.singletonList("etfuturum:end_bricks"));
        names.put("etfuturum:purpur_block", Collections.singletonList("etfuturum:purpur_block"));
        names.put("etfuturum:quartz_bricks", Collections.singletonList("etfuturum:quartz_bricks"));
        VARIANTS = Collections.unmodifiableMap(names);
    }
    private EtFuturumDecorativeBlocks() {}
    public static SemanticValue state(String variant) {
        return SemanticValue.properties(SemanticValue.property("variant", SemanticValue.text(variant)),
            SemanticValue.property("block_entity", SemanticValue.bool(false)),
            SemanticValue.property("semantic_complete", SemanticValue.bool(true)));
    }
    public static String problem(String identity, SemanticValue state) {
        if (state == null || state.type != SemanticValue.Type.PROPERTIES) return "EtF装饰块缺少正式状态";
        List<String> variants = VARIANTS.get(identity);
        if (variants == null || !variants.contains(SemanticFields.text(state, "variant"))) return "EtF装饰块缺少已声明的命名种类";
        for (Map.Entry<String, SemanticValue> field : state.propertyValues().entrySet()) {
            String key = field.getKey();
            SemanticValue value = field.getValue();
            if (key.equals("variant")) continue;
            if (key.equals("block_entity") && value.type == SemanticValue.Type.BOOLEAN && value.bits() == 0) continue;
            if (key.equals("semantic_complete") && value.type == SemanticValue.Type.BOOLEAN && value.bits() != 0) continue;
            if (key.equals("semantic_gap") && value.type == SemanticValue.Type.TEXT && value.text().isEmpty()) continue;
            return "EtF装饰块未声明的字段或配置：" + key;
        }
        return "";
    }
    public static void install() {
        ContentSemantics.Capability capability = new ContentSemantics.Capability() {
            @Override public long interpretationWorkspaceBytes(ContentSemantics context, ContentRecord record) {
                return maximumInterpretationBytes();
            }
            public Interpretation interpret(ContentRecord record) throws IOException {
                String problem = problem(record.contract, record.value);
                String variant = SemanticFields.text(record.value, "variant");
                return new Interpretation(record.contract, record.value, false,
                    problem.isEmpty() ? Collections.singletonList(new Material(variant, 0, 1)) : Collections.emptyList(),
                    Collections.emptyList(), null, null, false, problem, record.value, new int[] {1, 2, 3},
                    ContentSemantics.components(record), SemanticValue.properties(), problem.isEmpty());
            }
        };
        for (String identity : VARIANTS.keySet()) ContentSemantics.register(identity, PROVIDER, null, capability);
    }
}
