package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 四项真实持久模块与渲染偏好；结构tier和GUI临时计算器不归该配置。 */
public final class GregTechExoFoundryProfile implements GregTechInvariantProfile {
    public static final String ID="gregtech:exofoundry_configuration";
    public static final GregTechExoFoundryProfile INSTANCE=new GregTechExoFoundryProfile();
    public static final Set<String> ROOTS=Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("module1OR","module2OR","module3OR","module4OR","shouldRender")));
    private GregTechExoFoundryProfile() {}
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return ROOTS; }
    @Override public String validate(SemanticValue value) {
        if(value==null||value.type!=SemanticValue.Type.PROPERTIES||!value.propertyValues().keySet().equals(ROOTS)) return "铸造厂配置需要四模块与渲染偏好";
        for(String root:ROOTS) { SemanticValue v=SemanticFields.get(value,root); if(root.equals("shouldRender")) { if(v.type!=SemanticValue.Type.BYTE||(v.bits()!=0&&v.bits()!=1)) return "渲染偏好需要BYTE布尔"; } else if(v.type!=SemanticValue.Type.INT||v.bits()<0||v.bits()>7) return "模块序号需要INT 0..7"; }
        return "";
    }
    @Override public String validate(SemanticValue value,SemanticValue state) { String p=validate(value); return p.isEmpty()&&!"multimachine.exofoundry".equals(SemanticFields.text(state,"machine"))?"铸造厂配置型号不符":p; }

    /** 已付配方与非持久冷却权益单独owner；配置读失败也不丢原始资源。 */
    public static final class Processing implements ResourceOnlyProfile {
        public static final String ID="gregtech:exofoundry_processing",KEY="exofoundry_processing_raw",LIVE_KEY="exofoundry_processing_live";
        public static final Processing INSTANCE=new Processing();
        public static final Set<String> ROOTS=Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("multiTier","mProgresstime","mMaxProgresstime","mOutputItemsLength","mOutputFluidsLength","mActive","liveCooling","additionalOverclocks","derived")));
        private Processing() {}
        @Override public Set<String> sourceFields() { return Collections.emptySet(); }
        @Override public Set<String> resourceSourceFields() { return ROOTS; }
        @Override public Set<String> resourceKeys() { return Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(KEY,LIVE_KEY))); }
        @Override public String validate(SemanticValue value) { return "铸造厂处理权益不是配置"; }
        @Override public SemanticValue transform(SemanticValue value,club.heiqi.qz_architect.core.space.SpatialTransform transform) { return value; }
        @Override public String resourceProblem(SemanticValue value) { return ""; }
    }
}
