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
        /** 构造未检查为0；正常checkMachine先置-1，主结构失败便返回。两者仅在全默认冷态等价。 */
        public static boolean coldTier(int tier) { return tier == 0 || tier == -1; }

        /** 模块与OC派生统计不是可凭空恢复的权益；首版只声明逐typed字段的构造默认域。 */
        public static String coldDerivedProblem(SemanticValue value) {
            if (value == null || value.type != SemanticValue.Type.PROPERTIES) return "派生统计不是compound";
            Set<String> keys = new LinkedHashSet<>();
            for (String key : new String[] {"tier", "parallelScaleBase", "parallelScaleAdditive", "extraOverclocks"}) {
                keys.add(key); SemanticValue field = SemanticFields.get(value, key);
                if (field == null || field.type != SemanticValue.Type.INT
                    || (key.equals("tier") ? field.bits() != 0 && field.bits() != -1 : field.bits() != (key.equals("parallelScaleBase") ? 16 : 0))) return "派生整数不属默认冷态：" + key;
            }
            for (String key : new String[] {"speedModifierBase", "euEffBase", "ocFactorBase", "ocFactorAdditive", "speedAdditive", "speedMultiplier", "speedModifierAdj", "euEffAdditive", "euEffMultiplier", "euEffAdj", "parallelScaleMultiplier", "parallelScaleAdj"}) {
                keys.add(key); SemanticValue field = SemanticFields.get(value, key);
                float expected = key.equals("parallelScaleAdj") ? 16F : key.equals("ocFactorBase") ? 2F
                    : key.equals("speedModifierBase") || key.equals("speedModifierAdj") ? 1.5F
                    : key.equals("ocFactorAdditive") || key.equals("speedAdditive") || key.equals("euEffAdditive") ? 0F : 1F;
                if (field == null || field.type != SemanticValue.Type.FLOAT || field.bits() != Float.floatToRawIntBits(expected)) return "派生FLOAT不属默认冷态：" + key;
            }
            for (String key : new String[] {"moduleOnlyRecipesEnabled", "hypercoolerPresent", "universalCollapserPresent", "effOCPresent", "allowEternity", "isEfficiencyPairPresent", "isHRPairPresent", "isProductionPairPresent", "isEndPairPresent", "entropySuffixNull"}) {
                keys.add(key); SemanticValue field = SemanticFields.get(value, key);
                if (field == null || field.type != SemanticValue.Type.BYTE || field.bits() != 0) return "模块/OC派生标记不属默认冷态：" + key;
            }
            keys.add("entropySuffix"); SemanticValue suffix = SemanticFields.get(value, "entropySuffix");
            if (suffix == null || suffix.type != SemanticValue.Type.TEXT || !suffix.text().isEmpty()) return "模块配对后缀不属默认冷态";
            return value.propertyValues().keySet().equals(keys) ? "" : "派生统计含未知或缺席字段";
        }
        // 纯语义保留原资源引用，无负载复制或派生材料；宿主保存与恢复另行计费。
        @Override public long maximumInterpretationBytes() { return 0; }
        @Override public Set<String> sourceFields() { return Collections.emptySet(); }
        @Override public Set<String> resourceSourceFields() { return ROOTS; }
        @Override public Set<String> resourceKeys() { return Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(KEY,LIVE_KEY))); }
        @Override public String validate(SemanticValue value) { return "铸造厂处理权益不是配置"; }
        @Override public SemanticValue transform(SemanticValue value,club.heiqi.qz_architect.core.space.SpatialTransform transform) { return value; }
        @Override public String resourceProblem(SemanticValue value) { return ""; }
    }
}
