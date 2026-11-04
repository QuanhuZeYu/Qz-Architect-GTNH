package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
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

/** 普通方块只保存命名部件、材料和矿石事实；物品形式与世界编码由宿主发布。 */
public final class GregTechBlockSemantics implements ContentSemanticsProvider {
    private static final Set<String> IDENTITIES = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(
        "gregtech:gt.blockglass1", "gregtech:gt.blocktintedglass", "gregtech:gt.block.longdistancepipe",
        "gregtech:gt.blockmetal1", "gregtech:gt.blockmetal2", "gregtech:gt.blockmetal3",
        "gregtech:gt.blockmetal4", "gregtech:gt.blockmetal5", "gregtech:gt.blockmetal6",
        "gregtech:gt.blockmetal7", "gregtech:gt.blockmetal8", "gregtech:gt.blockmetal9", "gregtech:gt.blockmetal10",
        "gregtech:gt.blockgem1", "gregtech:gt.blockgem2", "gregtech:gt.blockgem3",
        "gregtech:gt.blockstones", "gregtech:gt.blockgranites", "gregtech:gt.blockconcretes",
        "gregtech:gt.blockreinforced",
        "gregtech:gt.blockcasings8", "gregtech:gt.blockcasings11", "gregtech:gt.blockcasings13",
        "gregtech:gt.blockcasings.bec")));

    public static Set<String> identities() { return IDENTITIES; }

    public void install() {
        ContentSemantics.Capability capability = new ContentSemantics.Capability() {
            public Interpretation interpret(ContentRecord record) throws IOException { return resolve(record); }
            public SemanticValue transform(ContentSemantics context, String identity, SemanticValue state,
                SpatialTransform transform) throws IOException {
                return SpatialState.transform(state, transform);
            }
        };
        for (String identity : IDENTITIES) ContentSemantics.register(identity, "qz:gregtech-block", null, capability);
    }

    /** 命名空间与原作者内部名构成开放词汇，便于缺模组和新增材料的已存记录继续解释。 */
    public static String problem(String identity, SemanticValue state) {
        if (!IDENTITIES.contains(identity)) return "未声明的GT普通方块合同";
        if (state == null || state.type != SemanticValue.Type.PROPERTIES) return "GT普通方块缺少正式状态";
        String variant = SemanticFields.text(state, "variant");
        if (variant == null || !variant.matches("[A-Za-z_][A-Za-z0-9_.:/-]*")) return "GT普通方块缺少命名部件或材料";
        if (SemanticFields.flag(state, "block_entity")) return "普通方块合同不承载块实体配置";
        if (SemanticFields.get(state, "semantic_complete") != null && !SemanticFields.flag(state, "semantic_complete"))
            return "GT普通方块正式状态明确不完整";
        String gap = SemanticFields.text(state, "semantic_gap");
        if (gap != null) return gap;
        for (java.util.Map.Entry<String, SemanticValue> field : state.propertyValues().entrySet()) {
            String key = field.getKey();
            if (key.equals("variant") || key.equals("semantic_gap")) continue;
            if (key.equals("block_entity") || key.equals("semantic_complete")) {
                if (field.getValue().type != SemanticValue.Type.BOOLEAN) return "GT普通方块布尔字段类型不符：" + key;
                continue;
            }
            return "GT普通方块尚未声明字段：" + key;
        }
        return "";
    }

    private static Interpretation resolve(ContentRecord record) throws IOException {
        SemanticValue state = record.value;
        String problem = problem(record.contract, state);
        String variant = SemanticFields.text(state, "variant");
        String material = record.contract + "/" + (variant == null ? "unknown" : variant);
        return new Interpretation(record.contract, state, false,
            variant == null ? Collections.emptyList() : Collections.singletonList(new Material(material, 0, 1)),
            Collections.emptyList(), null, null, false, problem, state, new int[] { 1, 2, 3 },
            ContentSemantics.components(record), SemanticValue.properties(), problem.isEmpty());
    }
}
