package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Collections;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 高级消声器只声明所属宿主；真实滤芯及完整损耗标签归 Host 普通库存。 */
public final class GregTechAdvancedMufflerProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:advanced_muffler";
    public static final GregTechAdvancedMufflerProfile INSTANCE = new GregTechAdvancedMufflerProfile();
    private static final SemanticValue VALUE = SemanticValue.properties();
    private GregTechAdvancedMufflerProfile() {}
    public static SemanticValue values() { return VALUE; }
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return Collections.emptySet(); }
    @Override public boolean configurationInventory() { return true; }
    @Override public String validate(SemanticValue value) { return VALUE.equals(value) ? "" : "高级消声器宿主标记须为空配置"; }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return validate(value).isEmpty() ? value : null; }
    @Override public String sourceProblem(SemanticValue source) { return ""; }
}
