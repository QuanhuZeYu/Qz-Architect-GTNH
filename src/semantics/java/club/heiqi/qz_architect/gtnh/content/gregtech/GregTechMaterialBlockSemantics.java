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

/** MIT；材料块保存作者内部材料名。各向同性的材质立方体不承载框架交互、盖板或块实体配置。 */
public final class GregTechMaterialBlockSemantics implements ContentSemanticsProvider {
    public static final String PROVIDER = "qz:gregtech-material-block";
    public static final String GT_SHEET = "gregtech:gt.sheetmetal";
    public static final String BW_SHEET = "gregtech:bw.sheetmetal";
    public static final String BW_FRAME = "gregtech:bw.frames";
    private static final Set<String> IDENTITIES = Collections.unmodifiableSet(new LinkedHashSet<>(
        Arrays.asList(GT_SHEET, BW_SHEET, BW_FRAME)));

    public static Set<String> identities() { return IDENTITIES; }
    public static String materialNamespace(String identity) { return GT_SHEET.equals(identity) ? "gregtech:" : "bartworks:"; }

    /** Werkstoff内部名仅移除默认名中的空格，保留大小写与标点；不把本地化文本或数值ID变成身份。 */
    public static boolean validMaterial(String identity, String material) {
        if (!IDENTITIES.contains(identity) || material == null) return false;
        String namespace = materialNamespace(identity);
        if (!material.startsWith(namespace) || material.length() == namespace.length()) return false;
        for (int i = namespace.length(); i < material.length(); i++)
            if (Character.isISOControl(material.charAt(i))) return false;
        return true;
    }

    public static SemanticValue state(String material) {
        return SemanticValue.properties(
            SemanticValue.property("material", SemanticValue.text(material)),
            SemanticValue.property("block_entity", SemanticValue.bool(false)),
            SemanticValue.property("semantic_complete", SemanticValue.bool(true)));
    }

    public void install() {
        ContentSemantics.Capability capability = new ContentSemantics.Capability() {
            // 材料块解释与各向同性变换闭合，不调用其他语义能力。
            @Override public long interpretationWorkspaceBytes(ContentSemantics context, ContentRecord record) {
                return maximumInterpretationBytes();
            }
            public Interpretation interpret(ContentRecord record) throws IOException { return resolve(record); }
            public SemanticValue transform(ContentSemantics context, String identity, SemanticValue state,
                SpatialTransform transform) { return state; }
        };
        for (String identity : IDENTITIES) ContentSemantics.register(identity, PROVIDER, null, capability);
    }

    public static String problem(String identity, SemanticValue state) {
        if (!IDENTITIES.contains(identity)) return "未声明的GT材料块合同";
        if (state == null || state.type != SemanticValue.Type.PROPERTIES) return "GT材料块缺少正式状态";
        SemanticValue gap = SemanticFields.get(state, "semantic_gap");
        if (gap != null) {
            if (gap.type != SemanticValue.Type.TEXT) return "GT材料块缺口字段类型不符";
            if (!gap.text().isEmpty()) return gap.text();
        }
        SemanticValue complete = SemanticFields.get(state, "semantic_complete");
        if (complete == null || complete.type != SemanticValue.Type.BOOLEAN || complete.bits() == 0)
            return "GT材料块未声明完整正式状态";
        SemanticValue blockEntity = SemanticFields.get(state, "block_entity");
        if (blockEntity == null || blockEntity.type != SemanticValue.Type.BOOLEAN || blockEntity.bits() != 0)
            return "GT材料块仅声明无块实体形态";
        if (!validMaterial(identity, SemanticFields.text(state, "material"))) return "GT材料块缺少所属材料系统的稳定命名身份";
        for (Map.Entry<String, SemanticValue> field : state.propertyValues().entrySet()) {
            String key = field.getKey();
            if (Arrays.asList("material", "block_entity", "semantic_complete", "semantic_gap").contains(key)) continue;
            return "GT材料块含未声明的正式配置或来源资料：" + key;
        }
        return "";
    }

    private static Interpretation resolve(ContentRecord record) throws IOException {
        String problem = problem(record.contract, record.value);
        String material = SemanticFields.text(record.value, "material");
        return new Interpretation(record.contract, record.value, false,
            validMaterial(record.contract, material)
                ? Collections.singletonList(new Material(record.contract + "/" + material, 0, 1)) : Collections.emptyList(),
            Collections.emptyList(), null, null, false, problem, record.value, new int[] {1, 2, 3},
            ContentSemantics.components(record), SemanticValue.properties(), problem.isEmpty());
    }
}
