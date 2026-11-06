package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Collections;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** Data Access 只声明所属宿主；真实槽数与数据棒沿普通库存，配方缓存归原生运行。 */
public final class GregTechDataAccessProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:data_access";
    public static final GregTechDataAccessProfile INSTANCE = new GregTechDataAccessProfile();
    private static final SemanticValue VALUE = SemanticValue.properties();
    private GregTechDataAccessProfile() {}
    public static SemanticValue values() { return VALUE; }
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return Collections.emptySet(); }
    @Override public String validate(SemanticValue value) { return VALUE.equals(value) ? "" : "Data Access 宿主标记须为空配置"; }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return validate(value).isEmpty() ? value : null; }
    @Override public String sourceProblem(SemanticValue source) { return ""; }
}
