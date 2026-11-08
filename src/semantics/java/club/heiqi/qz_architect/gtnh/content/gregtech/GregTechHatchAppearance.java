package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 仓室背景是控制器提供的命名观测；原纹理页只用于来源合法性。 */
public final class GregTechHatchAppearance {
    public static final String TIER_DEFAULT = "tier_default", CASING = "casing";
    public static final Set<String> SOURCE_FIELDS = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("texturePage", "textureIndex")));
    private static final SemanticValue DEFAULT = SemanticValue.properties(SemanticValue.property("context", SemanticValue.text(TIER_DEFAULT)));
    private GregTechHatchAppearance() {}
    public static SemanticValue tierDefault() { return DEFAULT; }
    /** 只读当前及旧记录，不查询全局注册表；正式迁移使用所属固定profile能力。 */
    public static SemanticValue observed(SemanticValue state) { return GregTechHatchObservation.observed(state); }
    public static SemanticValue normalize(SemanticValue state, club.heiqi.qz_architect.core.content.ContentRegistry<GregTechMetaProfiles.Profile> profiles) {
        return GregTechHatchObservation.normalize(state, profiles);
    }
    public static boolean hasObserved(SemanticValue state, club.heiqi.qz_architect.core.content.ContentRegistry<GregTechMetaProfiles.Profile> profiles) {
        return GregTechHatchObservation.hasObserved(state, profiles);
    }
    public static String problem(SemanticValue state, club.heiqi.qz_architect.core.content.ContentRegistry<GregTechMetaProfiles.Profile> profiles) {
        return problemNormalized(normalize(state, profiles), profiles);
    }
    /** 内部校验复用所属用途已经迁移的观察状态。 */
    static String problemNormalized(SemanticValue state, club.heiqi.qz_architect.core.content.ContentRegistry<GregTechMetaProfiles.Profile> profiles) {
        String gap = SemanticFields.text(state, "semantic_gap");
        return gap == null ? GregTechHatchObservation.problem(state, profiles) : gap;
    }
    public static SemanticValue casing(String identity, String variant) {
        return SemanticValue.properties(SemanticValue.property("context", SemanticValue.text(CASING)),
            SemanticValue.property("identity", SemanticValue.text(identity)), SemanticValue.property("variant", SemanticValue.text(variant)));
    }
    /** 旧InputBus的TEXT别名只在解释时迁为共同观察，持久记录保持原形状。 */
    public static SemanticValue normalize(SemanticValue value) {
        return value != null && value.type == SemanticValue.Type.TEXT && TIER_DEFAULT.equals(value.text()) ? DEFAULT : value;
    }
    public static SemanticValue inputBusValue(SemanticValue value) {
        return DEFAULT.equals(value) ? SemanticValue.text(TIER_DEFAULT) : value;
    }
    public static String validate(SemanticValue value) {
        value = normalize(value);
        if (DEFAULT.equals(value)) return "";
        if (value == null || value.type != SemanticValue.Type.PROPERTIES || value.propertyValues().size() != 3
            || !CASING.equals(SemanticFields.text(value, "context"))) return "GT仓背景需要tier_default或完整命名机壳";
        String identity = SemanticFields.text(value, "identity");
        SemanticValue variant = SemanticFields.get(value, "variant");
        if (variant == null) return "GT仓背景缺少命名机壳变体";
        SemanticValue state=SemanticValue.properties(SemanticValue.property("variant",variant));
        if(GregTechActiveCasingSemantics.CASING.equals(identity))
            return GregTechActiveCasingSemantics.problem(identity,GregTechActiveCasingSemantics.defaults(identity,state));
        return GregTechBlockSemantics.problem(identity,state);
    }
    public static Set<String> withSourceFields(String... names) {
        Set<String> fields = new LinkedHashSet<>(Arrays.asList(names)); fields.addAll(SOURCE_FIELDS);
        return Collections.unmodifiableSet(fields);
    }
    public static boolean sourceIndex(long value) { return value >= 0 && value < 128; }
    public static String sourceProblem(SemanticValue source) {
        if (source == null) return "";
        if (source.type != SemanticValue.Type.PROPERTIES) return "GT仓机壳来源不是compound";
        for (String name : SOURCE_FIELDS) {
            SemanticValue value = SemanticFields.get(source, name);
            if (value == null || value.type != SemanticValue.Type.INT || !sourceIndex(value.bits()))
                return "GT仓机壳来源需要合法INT页和页内编号：" + name;
        }
        return "";
    }
}
