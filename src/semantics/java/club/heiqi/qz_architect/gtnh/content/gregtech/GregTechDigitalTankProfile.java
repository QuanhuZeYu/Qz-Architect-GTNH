package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 数字储罐的用户配置独立于mFluid资源；原tick暂态也保留为完整配置事实。 */
public final class GregTechDigitalTankProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:digital_tank";
    private static final String[] FLAGS = {"output", "void_partial", "void_all", "lock", "allow_input_output_side", "filter_enabled"};
    private static final Set<String> SOURCE = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(
        "mOutputFluid", "mVoidOverflow", "mVoidFluidFull", "mLockFluid", "mAllowInputFromOutputSide", "mDisableFilter", "lockedFluidName", "mFluid")));
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return SOURCE; }
    // mFluid 是真实持液；缺席初装目标时由 Snapshot 在清配置前保 fresh 原根。
    @Override public Set<String> resourceSourceFields() { return Collections.singleton("mFluid"); }
    @Override public String validate(SemanticValue values) {
        if (values == null || values.type != SemanticValue.Type.PROPERTIES || values.propertyValues().size() != 7)
            return "数字罐需要完整六开关与命名锁";
        for (String key : FLAGS) {
            SemanticValue value = SemanticFields.get(values, key);
            if (value == null || value.type != SemanticValue.Type.BOOLEAN) return "数字罐配置必须为BOOLEAN：" + key;
        }
        return SemanticFields.text(values, "locked_fluid") == null ? "数字罐锁定流体必须为TEXT，空文本表示未指定" : "";
    }
    @Override public String sourceProblem(SemanticValue source) {
        if (source == null) return "";
        if (source.type != SemanticValue.Type.PROPERTIES) return "数字罐来源不是compound";
        for (String key : SOURCE) {
            if (key.equals("mFluid") || key.equals("lockedFluidName")) continue;
            SemanticValue value = SemanticFields.get(source, key);
            if (value != null && (value.type != SemanticValue.Type.BYTE || value.bits() < 0 || value.bits() > 1))
                return "数字罐来源开关不是0/1 BYTE：" + key;
        }
        SemanticValue name = SemanticFields.get(source, "lockedFluidName");
        if (name != null && (name.type != SemanticValue.Type.TEXT || name.text().isEmpty())) return "数字罐来源锁名不是非空TEXT";
        SemanticValue fluid = SemanticFields.get(source, "mFluid");
        return fluid == null ? "" : GregTechMetaResources.legacyFluidProblem(fluid);
    }
    @Override public SemanticValue transform(SemanticValue values, SpatialTransform transform) { return validate(values).isEmpty() ? values : null; }
}
