package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 付费燃料、待产物与TT参数运行证据；坏类型和非空资料也完整保留。 */
public final class GregTechTtFuelResourceProfile implements ResourceOnlyProfile {
    public static final String ID = "gregtech:tt_fuel_resources", KEY = "tt_fuel";
    public static final GregTechTtFuelResourceProfile INSTANCE = new GregTechTtFuelResourceProfile();
    public static final Set<String> ROOTS = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("mMaxProgresstime", "mProgresstime", "mActive", "eBoom", "mTimes", "mbasicOutput", "mLockedFluidName", "mLockedFluidAmount", "eParamsIn", "eParamsOut", "eParamsB", "eParamsInD", "eParamsOutD", "eParamsInS", "eParamsOutS", "parameters", "mOutputItemsLength", "mOutputFluidsLength")));
    private GregTechTtFuelResourceProfile() {}
    // 纯语义保留原资源引用，无负载复制或派生材料；宿主保存与恢复另行计费。
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return Collections.emptySet(); }
    @Override public Set<String> resourceSourceFields() { return ROOTS; }
    @Override public Set<String> resourceKeys() { return Collections.singleton(KEY); }
    @Override public String validate(SemanticValue value) { return "TT资源没有配置writer"; }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return value; }
    // 资源资格交固定Binding；这里返回错误会丢掉共同捕获中的完整资源证据。
    @Override public String resourceProblem(SemanticValue resources) { return ""; }
    public static SemanticValue resources(SemanticValue raw) { return SemanticValue.properties(SemanticValue.property(KEY, raw)); }
}
