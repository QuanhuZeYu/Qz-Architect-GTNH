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

/** 活跃是观测，构造部件和姿态才是安装目标；缺少观测不降低纯结构完整性。 */
public final class GregTechActiveCasingSemantics implements ContentSemanticsProvider, ContentSemantics.Capability {
    public static final String PROVIDER = "qz:gregtech-active-casing", OBSERVATIONS = "qz:observations", ACTIVE = "gregtech:coil_active";
    public static final String CASING = "gregtech:gt.blockcasings", COIL = "gregtech:gt.blockcasings5", FOUNDRY = "gregtech:gt.foundrycasings";
    private static final java.util.regex.Pattern VARIANT_PATTERN = java.util.regex.Pattern.compile("gregtech:[A-Za-z_][A-Za-z0-9_]*");
    private static final Set<String> IDENTITIES = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(CASING, COIL, FOUNDRY)));
    public static Set<String> identities() { return IDENTITIES; }
    @Override public void install() { for (String identity : IDENTITIES) ContentSemantics.register(identity, PROVIDER, null, this); }
    public static boolean upright(String identity, String variant) {
        return CASING.equals(identity) && Arrays.asList("gregtech:Casing_ULV", "gregtech:Casing_LV", "gregtech:Casing_MV",
            "gregtech:Casing_HV", "gregtech:Casing_EV", "gregtech:Casing_IV", "gregtech:Casing_LuV", "gregtech:Casing_ZPM",
            "gregtech:Casing_UV", "gregtech:Casing_MAX").contains(variant);
    }
    public static boolean axial(String identity, String variant) {
        return FOUNDRY.equals(identity) && Arrays.asList("gregtech:Magnetic_Chassis_T1_ExoFoundry", "gregtech:Magnetic_Chassis_T2_ExoFoundry",
            "gregtech:Magnetic_Chassis_T3_ExoFoundry", "gregtech:Central_Casing_ExoFoundry").contains(variant);
    }
    public static SemanticValue defaults(String identity, SemanticValue state) {
        if (state == null || state.type != SemanticValue.Type.PROPERTIES) return state;
        String variant = SemanticFields.text(state, "variant");
        if (upright(identity, variant) && SemanticFields.get(state, "up") == null) state = SemanticFields.with(state, "up", SemanticValue.text("up"));
        if (axial(identity, variant) && SemanticFields.get(state, "axis") == null) state = SemanticFields.with(state, "axis", SemanticValue.text("y"));
        if (SemanticFields.get(state, "block_entity") == null) state = SemanticFields.with(state, "block_entity", SemanticValue.bool(false));
        return state;
    }
    public static String factsProblem(SemanticValue facts) {
        if (facts == null) return "";
        if (facts.type != SemanticValue.Type.PROPERTIES) return "GT机壳观测必须是命名properties";
        for (Map.Entry<String, SemanticValue> fact : facts.propertyValues().entrySet())
            if (!fact.getKey().equals(ACTIVE) || fact.getValue().type != SemanticValue.Type.BOOLEAN)
                return "GT机壳观测含未知命名空间、字段或非BOOLEAN：" + fact.getKey();
        return "";
    }
    /** 正式观测优先；SOURCE只能补充尚未声明的观测，不能把非法正式事实重洗成false。 */
    public static SemanticValue observations(SemanticValue state, SemanticValue facts) {
        if (state == null || state.type != SemanticValue.Type.PROPERTIES) return state;
        SemanticValue properties = SemanticFields.get(state, "properties");
        if (SemanticFields.get(properties, OBSERVATIONS) != null || facts == null) return state;
        if (properties != null && properties.type != SemanticValue.Type.PROPERTIES) return state;
        if (properties == null) properties = SemanticValue.properties();
        return SemanticFields.with(state, "properties", SemanticFields.with(properties, OBSERVATIONS, facts));
    }
    public static Boolean active(SemanticValue state) {
        SemanticValue fact = SemanticFields.get(SemanticFields.get(SemanticFields.get(state, "properties"), OBSERVATIONS), ACTIVE);
        return fact != null && fact.type == SemanticValue.Type.BOOLEAN ? fact.bits() != 0 : null;
    }
    public static String problem(String identity, SemanticValue state) {
        return problemNormalized(identity, defaults(identity, state));
    }
    // 解释与公共校验入口共用一次默认值归一后的状态。
    private static String problemNormalized(String identity, SemanticValue state) {
        if (!IDENTITIES.contains(identity)) return "未声明的GT活跃机壳合同";
        if (state == null || state.type != SemanticValue.Type.PROPERTIES) return "GT机壳缺少正式状态";
        String variant = SemanticFields.text(state, "variant");
        if (variant == null || !VARIANT_PATTERN.matcher(variant).matches()) return "GT机壳缺少ItemList命名部件";
        for (Map.Entry<String, SemanticValue> field : state.propertyValues().entrySet()) {
            String invalid = fieldProblem(identity, variant, field.getKey(), field.getValue());
            if (!invalid.isEmpty()) return invalid;
        }
        return "";
    }
    /** 单字段沿正式映射顺序校验，合同头与默认值只由外层解释一次。 */
    private static String fieldProblem(String identity, String variant, String key, SemanticValue value) {
        if (key.equals("variant")) return "";
        if (key.equals("block_entity") && value.type == SemanticValue.Type.BOOLEAN) {
            if (value.bits() != 0) return "GT活跃机壳不承载TE配置";
        } else if (key.equals("semantic_complete") && value.type == SemanticValue.Type.BOOLEAN) {
            if (value.bits() == 0) return "GT机壳正式状态明确不完整";
        } else if (key.equals("semantic_gap") && value.type == SemanticValue.Type.TEXT) {
            if (!value.text().isEmpty()) return value.text();
        } else if (key.equals("up") && upright(identity, variant) && value.type == SemanticValue.Type.TEXT) {
            if (!Arrays.asList("up", "down", "north", "south", "west", "east").contains(value.text())) return "GT机壳固有上方无效";
        } else if (key.equals("axis") && axial(identity, variant) && value.type == SemanticValue.Type.TEXT) {
            if (!Arrays.asList("x", "y", "z").contains(value.text())) return "GT机壳固有轴无效";
        } else if (key.equals("properties")) return propertiesProblem(value);
        else return "GT机壳含未声明字段或类型：" + key;
        return "";
    }
    private static String propertiesProblem(SemanticValue value) {
        if (value.type != SemanticValue.Type.PROPERTIES) return "GT机壳附加属性必须是properties";
        for (String property : value.propertyValues().keySet()) if (!property.equals(OBSERVATIONS)) return "GT机壳含未解释原生NBT属性：" + property;
        return factsProblem(SemanticFields.get(value, OBSERVATIONS));
    }
    // 机壳解释与姿态变换闭合；观测属性复用不可变树，线性资料归 Core 包络。
    @Override public long interpretationWorkspaceBytes(ContentSemantics context, ContentRecord record) {
        return maximumInterpretationBytes();
    }

    @Override public Interpretation interpret(ContentRecord record) throws IOException {
        SemanticValue state = defaults(record.contract, record.value);
        String invalid = problemNormalized(record.contract, state), variant = SemanticFields.text(state, "variant");
        return new Interpretation(record.contract, state, false,
            variant == null ? Collections.emptyList() : Collections.singletonList(new Material(record.contract + "/" + variant, 0, 1)),
            Collections.emptyList(), null, null, false, invalid, state, new int[] {1, 2, 3},
            ContentSemantics.components(record), SemanticValue.properties(), invalid.isEmpty());
    }
    @Override public SemanticValue transform(String identity, SemanticValue state, SpatialTransform transform) {
        return SpatialState.transform(defaults(identity, state), transform);
    }
}
