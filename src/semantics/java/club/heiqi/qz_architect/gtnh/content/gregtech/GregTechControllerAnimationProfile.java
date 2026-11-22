package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 控制器自身的动画许可；运行中的渲染实体、结构等级和动画进度不属于施工配置。 */
public final class GregTechControllerAnimationProfile implements GregTechInvariantProfile {
    public static final String ID = "gregtech:controller_animation";
    public static final GregTechControllerAnimationProfile INSTANCE = new GregTechControllerAnimationProfile();
    private static final Set<String> SOURCE = Collections.unmodifiableSet(new LinkedHashSet<>(
        Arrays.asList("stopAllRendering", "renderDisabled", "mIsAnimated")));
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return SOURCE; }
    @Override public String validate(SemanticValue value) {
        if (value == null || value.type != SemanticValue.Type.PROPERTIES
            || !value.propertyValues().keySet().equals(Collections.singleton("disabled"))) return "GT控制器动画配置需要单一disabled开关";
        SemanticValue disabled = SemanticFields.get(value, "disabled");
        return disabled != null && disabled.type == SemanticValue.Type.BOOLEAN ? "" : "GT控制器动画disabled需要BOOLEAN";
    }
    public static SemanticValue values(boolean disabled) {
        return SemanticValue.properties(SemanticValue.property("disabled", SemanticValue.bool(disabled)));
    }
}
