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
    private static final java.util.regex.Pattern VARIANT_PATTERN =
        java.util.regex.Pattern.compile("[A-Za-z_][A-Za-z0-9_.:/-]*");
    private static final Set<String> IDENTITIES = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(
        "gregtech:gt.blockglass1", "gregtech:gt.blocktintedglass", "gregtech:gt.block.longdistancepipe",
        "gregtech:gt.blockmetal1", "gregtech:gt.blockmetal2", "gregtech:gt.blockmetal3",
        "gregtech:gt.blockmetal4", "gregtech:gt.blockmetal5", "gregtech:gt.blockmetal6",
        "gregtech:gt.blockmetal7", "gregtech:gt.blockmetal8", "gregtech:gt.blockmetal9", "gregtech:gt.blockmetal10",
        "gregtech:gt.blockgem1", "gregtech:gt.blockgem2", "gregtech:gt.blockgem3",
        "gregtech:gt.blockstones", "gregtech:gt.blockgranites", "gregtech:gt.blockconcretes",
        "gregtech:gt.blockreinforced",
        "gregtech:gt.blockcasings8", "gregtech:gt.blockcasings11", "gregtech:gt.blockcasings13",
        "gregtech:gt.blockcasings.bec",
        "gregtech:gt.blockcasings2", "gregtech:gt.blockcasings3", "gregtech:gt.blockcasings4",
        "gregtech:gt.blockcasings9", "gregtech:gt.blockcasings10", "gregtech:gt.blockcasings12",
        "gregtech:gt.blockcasings.cyclotron_coils",
        "gregtech:gt.blockcasings6", "gregtech:gt.blockcasings14", "gregtech:gt.blockcasingsNH",
        "gregtech:gt.blockfencemetal")));

    public static Set<String> identities() { return IDENTITIES; }

    private static boolean axial(String identity, String variant) {
        if (identity.equals("gregtech:gt.blockcasings.cyclotron_coils")) return true;
        if (identity.equals("gregtech:gt.blockcasings3")) return Arrays.asList(
            "gregtech:Casing_Firebox_Bronze", "gregtech:Casing_Firebox_Steel",
            "gregtech:Casing_Firebox_TungstenSteel").contains(variant);
        if (identity.equals("gregtech:gt.blockcasings4")) return "gregtech:Casing_Firebox_Titanium".equals(variant);
        if (identity.equals("gregtech:gt.blockcasings9")) return "gregtech:WoodenCasing".equals(variant);
        if (identity.equals("gregtech:gt.blockcasings10")) return Arrays.asList(
            "gregtech:Compressor_Pipe_Casing", "gregtech:Casing_Reinforced_Wood").contains(variant);
        return identity.equals("gregtech:gt.blockcasings12") && "gregtech:FirewallProjectionNanochipCasing".equals(variant);
    }

    private static boolean upright(String identity, String variant) {
        if (identity.equals("gregtech:gt.blockcasings6") || identity.equals("gregtech:gt.blockfencemetal")) return true;
        if (identity.equals("gregtech:gt.blockcasings14")) return Arrays.asList(
            "gregtech:CasingHearth", "gregtech:CasingFridge").contains(variant);
        return identity.equals("gregtech:gt.blockcasingsNH") && Arrays.asList(
            "gregtech:Casing_UEV", "gregtech:Casing_UIV", "gregtech:Casing_UMV",
            "gregtech:Casing_UXV", "gregtech:Casing_MAXV").contains(variant);
    }

    /** 原生部件声明固有轴或上方，围栏连接由目标邻格重算；缺省记录与新捕获共用命名规则。 */
    public static SemanticValue defaults(String identity, SemanticValue state) {
        if (state == null || state.type != SemanticValue.Type.PROPERTIES) return state;
        String variant = SemanticFields.text(state, "variant");
        if (axial(identity, variant) && SemanticFields.get(state, "axis") == null)
            state = SemanticFields.with(state, "axis", SemanticValue.text("y"));
        if (upright(identity, variant) && SemanticFields.get(state, "up") == null)
            state = SemanticFields.with(state, "up", SemanticValue.text("up"));
        return state;
    }

    public void install() {
        ContentSemantics.Capability capability = new ContentSemantics.Capability() {
            // 本地解释只包装材料、组成与方向；线性资料由 Core 的8倍包络承担。
            @Override public long interpretationWorkspaceBytes(ContentSemantics context, ContentRecord record) {
                return maximumInterpretationBytes();
            }
            public Interpretation interpret(ContentRecord record) throws IOException { return resolve(record); }
            public SemanticValue transform(ContentSemantics context, String identity, SemanticValue state,
                SpatialTransform transform) throws IOException {
                return SpatialState.transform(defaults(identity, state), transform);
            }
        };
        for (String identity : IDENTITIES) ContentSemantics.register(identity, "qz:gregtech-block", null, capability);
    }

    /** 命名空间与原作者内部名构成开放词汇，便于缺模组和新增材料的已存记录继续解释。 */
    public static String problem(String identity, SemanticValue state) {
        if (!IDENTITIES.contains(identity)) return "未声明的GT普通方块合同";
        if (state == null || state.type != SemanticValue.Type.PROPERTIES) return "GT普通方块缺少正式状态";
        String variant = SemanticFields.text(state, "variant");
        if (variant == null || !VARIANT_PATTERN.matcher(variant).matches()) return "GT普通方块缺少命名部件或材料";
        if (SemanticFields.flag(state, "block_entity")) return "普通方块合同不承载块实体配置";
        if (SemanticFields.get(state, "semantic_complete") != null && !SemanticFields.flag(state, "semantic_complete"))
            return "GT普通方块正式状态明确不完整";
        SemanticValue gapValue = SemanticFields.get(state, "semantic_gap");
        if (gapValue != null && gapValue.type != SemanticValue.Type.TEXT) return "GT普通方块缺口字段类型不符";
        String gap = SemanticFields.text(state, "semantic_gap");
        if (gap != null && !gap.isEmpty()) return gap;
        for (java.util.Map.Entry<String, SemanticValue> field : state.propertyValues().entrySet()) {
            String key = field.getKey();
            if (key.equals("variant") || key.equals("semantic_gap")) continue;
            if (key.equals("axis") && axial(identity, variant)) {
                String axis = SemanticFields.text(state, "axis");
                if (!"x".equals(axis) && !"y".equals(axis) && !"z".equals(axis)) return "GT机壳固有轴缺少命名方向";
                continue;
            }
            if (key.equals("up") && upright(identity, variant)) {
                String up = SemanticFields.text(state, "up");
                if (!Arrays.asList("down", "up", "north", "south", "west", "east").contains(up))
                    return "GT普通方块固有上方缺少命名方向";
                continue;
            }
            if (key.equals("block_entity") || key.equals("semantic_complete")) {
                if (field.getValue().type != SemanticValue.Type.BOOLEAN) return "GT普通方块布尔字段类型不符：" + key;
                continue;
            }
            return "GT普通方块尚未声明字段：" + key;
        }
        return "";
    }

    private static Interpretation resolve(ContentRecord record) throws IOException {
        SemanticValue state = defaults(record.contract, record.value);
        String problem = problem(record.contract, state);
        String variant = SemanticFields.text(state, "variant");
        String material = record.contract + "/" + (variant == null ? "unknown" : variant);
        return new Interpretation(record.contract, state, false,
            variant == null ? Collections.emptyList() : Collections.singletonList(new Material(material, 0, 1)),
            Collections.emptyList(), null, null, false, problem, state, new int[] { 1, 2, 3 },
            ContentSemantics.components(record), SemanticValue.properties(), problem.isEmpty());
    }
}
