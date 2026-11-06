package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 多方块只声明玩家六项配置；运行、诊断与维修资料保留raw，待产物由资源边界拒绝丢弃。 */
public final class GregTechMultiblockProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:multiblock_standard";
    @Override public long maximumInterpretationBytes() { return 0; }
    private static final String[] OUTPUT_LENGTHS = {"mOutputItemsLength", "mOutputFluidsLength"};
    private static final Set<String> SOURCE;
    static {
        Set<String> source = new LinkedHashSet<>(Arrays.asList("inputSeparation", "batchMode", "mLockedToSingleRecipe", "voidingMode", "voidExcess",
            "alwaysMaxParallel", "powerPanelMaxParallel", "makePowerfailEvents"));
        // 这些根只归属原机运行资料，不读取格式/数值，也不把它们变为免费可写配置。
        source.addAll(Arrays.asList("mEUt", "mProgresstime", "mMaxProgresstime", "mEfficiencyIncrease", "mEfficiency", "mPollution", "mRuntime", "lastParallel",
            "mTotalRunTime", "mLastWorkingTick", "recipesDone", "checkRecipeResultID", "checkRecipeResult", "usesTurbine", "canBeMuffled", "mSingleRecipeCheck",
            "mWrench", "mScrewdriver", "mSoftMallet", "mSoftHammer", "mHardHammer", "mSolderingTool", "mCrowbar"));
        source.addAll(Arrays.asList(OUTPUT_LENGTHS));
        SOURCE = Collections.unmodifiableSet(source);
    }
    @Override public String validate(SemanticValue value) {
        if (value == null || value.type != SemanticValue.Type.PROPERTIES || value.propertyValues().size() != 6) return "GT标准多方块配置需要完整六项";
        for (String key : Arrays.asList("input_separation", "batch", "powerfail_events")) {
            SemanticValue flag = SemanticFields.get(value, key);
            if (flag == null || flag.type != SemanticValue.Type.BOOLEAN) return "GT多方块开关不是BOOLEAN：" + key;
        }
        if (!Arrays.asList("disabled", "next_recipe").contains(SemanticFields.text(value, "recipe_lock"))) return "GT首批配方锁仅支持未锁定或等待下一配方";
        if (!Arrays.asList("none", "item", "fluid", "all").contains(SemanticFields.text(value, "voiding"))) return "GT多方块voiding缺少稳定模式名";
        SemanticValue parallel = SemanticFields.get(value, "parallel"), maximum = SemanticFields.get(parallel, "use_maximum"), limit = SemanticFields.get(parallel, "limit");
        return parallel != null && parallel.type == SemanticValue.Type.PROPERTIES && parallel.propertyValues().size() == 2
            && maximum != null && maximum.type == SemanticValue.Type.BOOLEAN && limit != null && limit.type == SemanticValue.Type.INT && limit.bits() >= 1
            ? "" : "GT并行配置需要use_maximum与正INT limit";
    }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return validate(value).isEmpty() ? value : null; }
    @Override public Set<String> sourceFields() { return SOURCE; }
    /** 只从门禁视图移除本角色的动态待产物根；原properties继续保留完整来源，现场资源保护仍由宿主负责。 */
    public static SemanticValue remainingRuntimeSource(SemanticValue state, SemanticValue source,
        club.heiqi.qz_architect.core.content.ContentRegistry<GregTechMetaProfiles.Profile> snapshot) {
        GregTechMetaProfiles.Profile profile = snapshot.find(ID);
        if (source == null || source.type != SemanticValue.Type.PROPERTIES || !(profile instanceof GregTechMultiblockProfile)
            || !profile.validate(GregTechMetaProfiles.values(state, ID), state).isEmpty()
            || !profile.sourceProblem(GregTechHatchObservation.nativeSource(SemanticFields.get(state, "properties"))).isEmpty()) return source;
        return withoutPendingSource(source);
    }
    /** 包装标准模式的所属profile在核同固定身份后复用同一动态根规则。 */
    static SemanticValue withoutPendingSource(SemanticValue source) {
        java.util.Map<String, SemanticValue> remaining = null;
        for (String key : source.propertyValues().keySet()) if (key.startsWith("mOutputItem") || key.startsWith("mOutputFluid")) {
            if (remaining == null) remaining = new java.util.TreeMap<>(source.propertyValues());
            remaining.remove(key);
        }
        return remaining == null ? source : SemanticFields.value(remaining);
    }
    /** 中心的周期、维修与诊断同样属于原运行资料，不构造专用诊断树。 */
    public String centreSourceProblem(SemanticValue source) { return sourceProblem(source); }
    @Override public String sourceProblem(SemanticValue source) {
        if (source == null) return "";
        if (source.type != SemanticValue.Type.PROPERTIES) return "GT多方块来源不是compound";
        // 记忆配方与待产物属于运行过程；机器专属模式由其所属profile认领。
        for (String key : Arrays.asList("inputSeparation", "batchMode", "mLockedToSingleRecipe", "alwaysMaxParallel", "makePowerfailEvents", "voidExcess")) {
            SemanticValue value = SemanticFields.get(source, key);
            if (value != null && (value.type != SemanticValue.Type.BYTE || value.bits() < 0 || value.bits() > 1)) return "GT多方块来源开关编码无效：" + key;
        }
        SemanticValue parallel = SemanticFields.get(source, "powerPanelMaxParallel");
        if (parallel != null && (parallel.type != SemanticValue.Type.INT || parallel.bits() < 1)) return "GT来源并行上限不是正INT";
        SemanticValue mode = SemanticFields.get(source, "voidingMode"), legacy = SemanticFields.get(source, "voidExcess");
        if (mode != null && (mode.type != SemanticValue.Type.TEXT || !Arrays.asList("none", "item", "fluid", "all").contains(mode.text()))) return "GT来源voiding模式未知";
        if (mode != null && legacy != null && !mode.text().equals(legacy.bits() == 0 ? "none" : "all")) return "GT新旧voiding来源冲突";
        return "";
    }
}
