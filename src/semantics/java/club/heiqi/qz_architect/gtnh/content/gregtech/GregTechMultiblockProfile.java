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
            "mTotalRunTime", "mLastWorkingTick", "recipesDone", "checkRecipeResultID", "checkRecipeResult", "usesTurbine", "canBeMuffled",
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
    /** 中心的周期、维修与诊断同样属于原运行资料，不构造专用诊断树。 */
    public String centreSourceProblem(SemanticValue source) { return sourceProblem(source); }
    @Override public String sourceProblem(SemanticValue source) {
        if (source == null) return "";
        if (source.type != SemanticValue.Type.PROPERTIES) return "GT多方块来源不是compound";
        if (SemanticFields.get(source, "machineMode") != null) return "GT机器专用模式尚未声明命名合同";
        if (SemanticFields.get(source, "mSingleRecipeCheck") != null) return "GT已记忆配方缺少独立命名配置能力";
        // 待产物可能已经消耗输入；不能和周期/历史一同视作可丢弃运行缓存。
        for (String key : OUTPUT_LENGTHS) {
            SemanticValue value = SemanticFields.get(source, key);
            if (value != null && (value.type != SemanticValue.Type.INT || value.bits() != 0)) return "GT控制器待产物尚无完整资源恢复能力：" + key;
        }
        for (String key : source.propertyValues().keySet())
            if (!Arrays.asList(OUTPUT_LENGTHS).contains(key) && (key.startsWith("mOutputItem") || key.startsWith("mOutputFluid")))
                return "GT控制器待产物来源尚无完整资源恢复能力：" + key;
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
