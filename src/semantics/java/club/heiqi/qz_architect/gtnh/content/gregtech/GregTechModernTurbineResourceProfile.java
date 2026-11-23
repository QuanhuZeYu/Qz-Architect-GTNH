package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Collections;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 现代 XL 独立转子容器的完整 typed NBT 资源；普通两槽库存仍归原 owner。 */
public final class GregTechModernTurbineResourceProfile implements ResourceOnlyProfile {
    public static final String ID = "gregtech:modern_turbine_resources", HOLDER = "turbineHolder";
    public static final GregTechModernTurbineResourceProfile INSTANCE = new GregTechModernTurbineResourceProfile();
    private GregTechModernTurbineResourceProfile() {}
    // 仅投影原资源引用，无派生材料或负载复制；宿主容器保存另行计费。
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return Collections.emptySet(); }
    @Override public Set<String> resourceSourceFields() { return Collections.singleton(HOLDER); }
    @Override public Set<String> resourceKeys() { return Collections.singleton(HOLDER); }
    @Override public String validate(SemanticValue value) { return "独立转子资源没有可写的配置 profile"; }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return value; }
    // 合法空态由宿主按原生默认规范为 Size=INT12、Items=空 LIST；原始 root 保留在 properties。
    // 非空或畸形资源值是完整来源证据；恢复资格由固定 Binding 单独裁决。
    // 此处返回布局错误会让共同捕获丢弃 resources，不能把尚无供取能力误判为资源编码非法。
    @Override public String resourceProblem(SemanticValue resources) { return ""; }
    public static SemanticValue resources(SemanticValue holder) {
        return SemanticValue.properties(SemanticValue.property(HOLDER, holder));
    }
}
