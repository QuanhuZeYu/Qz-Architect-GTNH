package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 首批空闲控制器配置；运行中配方、已维修状态和未知子类字段不转为免费配置。 */
public final class GregTechMultiblockProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:multiblock_standard";
    @Override public long maximumInterpretationBytes() { return 0; }
    private static final String[] ZERO_INTS = {"mProgresstime", "mMaxProgresstime", "mEfficiencyIncrease", "mEfficiency", "mPollution", "mRuntime", "lastParallel", "mOutputItemsLength", "mOutputFluidsLength"};
    private static final String[] MAINTENANCE = {"mWrench", "mScrewdriver", "mSoftMallet", "mSoftHammer", "mHardHammer", "mSolderingTool", "mCrowbar"};
    private static final Set<String> SOURCE;
    static {
        Set<String> source = new LinkedHashSet<>(Arrays.asList("inputSeparation", "batchMode", "mLockedToSingleRecipe", "voidingMode", "voidExcess",
            "alwaysMaxParallel", "powerPanelMaxParallel", "makePowerfailEvents", "usesTurbine", "canBeMuffled", "mEUt", "mTotalRunTime", "mLastWorkingTick", "recipesDone", "checkRecipeResultID", "checkRecipeResult"));
        source.addAll(Arrays.asList(ZERO_INTS)); source.addAll(Arrays.asList(MAINTENANCE));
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
    /** 中心循环和免维护位是精确原型的派生事实，复用共有字段检查但不复制生产维修规则。 */
    public String centreSourceProblem(SemanticValue source) {
        if (source == null) return "";
        if (source.type != SemanticValue.Type.PROPERTIES) return "GT中心来源不是compound";
        SemanticValue checked = source;
        int grade = SemanticFields.integer(source, "drone", -1);
        if (grade < 0 || grade > 4) return "GT中心Drone来源等级超出固定物品域";
        int maximum = SemanticFields.integer(source, "mMaxProgresstime", 0), progress = SemanticFields.integer(source, "mProgresstime", 0);
        if (maximum != 0 && maximum != 200 * grade || progress < 0 || progress > maximum) return "GT中心派生周期与等级不符";
        for (String key : Arrays.asList("mProgresstime", "mMaxProgresstime", "mEfficiencyIncrease", "mEfficiency", "mRuntime")) {
            SemanticValue value = SemanticFields.get(source, key);
            if (value != null && (value.type != SemanticValue.Type.INT || value.bits() < 0
                || ((key.equals("mEfficiency") || key.equals("mEfficiencyIncrease")) && value.bits() > 10000))) return "GT中心派生运行量无效：" + key;
            if (value != null) checked = SemanticFields.with(checked, key, SemanticValue.intValue(0));
        }
        for (String key : MAINTENANCE) {
            SemanticValue value = SemanticFields.get(source, key);
            if (value != null && (value.type != SemanticValue.Type.BYTE || value.bits() != 1)) return "GT中心免维护派生位不符：" + key;
            if (value != null) checked = SemanticFields.with(checked, key, SemanticValue.byteValue((byte) 0));
        }
        SemanticValue recipes = SemanticFields.get(source, "recipesDone");
        if (recipes != null && (recipes.type != SemanticValue.Type.LONG || recipes.bits() < 0)) return "GT中心周期计数无效";
        if (recipes != null) checked = SemanticFields.with(checked, "recipesDone", SemanticValue.longValue(0));
        SemanticValue result = SemanticFields.get(source, "checkRecipeResult");
        String key = SemanticFields.text(result, "key");
        if ("drone_operating".equals(key) || "drone_noDrone".equals(key)) {
            SemanticValue success = SemanticFields.get(result, "success"), persists = SemanticFields.get(result, "persistsOnShutdown");
            if (result.propertyValues().size() != 3 || success == null || success.type != SemanticValue.Type.BYTE
                || success.bits() != (key.equals("drone_operating") ? 1 : 0) || persists == null || persists.type != SemanticValue.Type.BYTE || persists.bits() != 0)
                return "GT中心原生周期诊断格式无效";
            checked = SemanticFields.with(checked, "checkRecipeResult", SemanticValue.properties(
                SemanticValue.property("key", SemanticValue.text("none")), SemanticValue.property("success", SemanticValue.byteValue((byte) 0)),
                SemanticValue.property("persistsOnShutdown", SemanticValue.byteValue((byte) 0))));
        }
        return sourceProblem(checked);
    }
    @Override public String sourceProblem(SemanticValue source) {
        if (source == null) return "";
        if (source.type != SemanticValue.Type.PROPERTIES) return "GT多方块来源不是compound";
        if (SemanticFields.get(source, "machineMode") != null) return "GT机器专用模式尚未声明命名合同";
        if (SemanticFields.get(source, "mSingleRecipeCheck") != null) return "GT已记忆配方缺少独立命名配置能力";
        for (String key : ZERO_INTS) {
            SemanticValue value = SemanticFields.get(source, key);
            if (value != null && (value.type != SemanticValue.Type.INT || value.bits() != 0)) return "GT首批控制器要求空闲且没有待产出或损耗：" + key;
        }
        for (String key : MAINTENANCE) {
            SemanticValue value = SemanticFields.get(source, key);
            if (value != null && (value.type != SemanticValue.Type.BYTE || value.bits() != 0)) return "GT首批不免费恢复已维修状态：" + key;
        }
        SemanticValue eut = SemanticFields.get(source, "mEUt");
        if (eut != null && ((eut.type != SemanticValue.Type.INT && eut.type != SemanticValue.Type.LONG) || eut.bits() != 0)) return "GT首批不恢复运行中配方EU/t";
        SemanticValue recipes = SemanticFields.get(source, "recipesDone");
        if (recipes != null && (recipes.type != SemanticValue.Type.LONG || recipes.bits() != 0))
            return "GT首批控制器含非默认工作历史：recipesDone";
        // 未形成结构的stopMachine也会更新last；两时钟只留properties供观察，不是配方完成量。
        // 共同comparisonState排除properties，安装由binding写零时钟，不复制来源的调度相位。
        SemanticValue total = SemanticFields.get(source, "mTotalRunTime"), last = SemanticFields.get(source, "mLastWorkingTick");
        if (total != null || last != null) {
            if (total == null || last == null || total.type != SemanticValue.Type.LONG || last.type != SemanticValue.Type.LONG
                || total.bits() < 0 || last.bits() < 0 || last.bits() > total.bits()) return "GT控制器调度时钟需要0≤last≤total的完整LONG对";
        }
        for (String key : Arrays.asList("inputSeparation", "batchMode", "mLockedToSingleRecipe", "alwaysMaxParallel", "makePowerfailEvents", "voidExcess")) {
            SemanticValue value = SemanticFields.get(source, key);
            if (value != null && (value.type != SemanticValue.Type.BYTE || value.bits() < 0 || value.bits() > 1)) return "GT多方块来源开关编码无效：" + key;
        }
        for (String key : Arrays.asList("usesTurbine", "canBeMuffled")) {
            SemanticValue value = SemanticFields.get(source, key);
            if (value != null && (value.type != SemanticValue.Type.BYTE || value.bits() != (key.equals("canBeMuffled") ? 1 : 0))) return "GT控制器能力事实超出首批默认：" + key;
        }
        SemanticValue parallel = SemanticFields.get(source, "powerPanelMaxParallel");
        if (parallel != null && (parallel.type != SemanticValue.Type.INT || parallel.bits() < 1)) return "GT来源并行上限不是正INT";
        SemanticValue mode = SemanticFields.get(source, "voidingMode"), legacy = SemanticFields.get(source, "voidExcess");
        if (mode != null && (mode.type != SemanticValue.Type.TEXT || !Arrays.asList("none", "item", "fluid", "all").contains(mode.text()))) return "GT来源voiding模式未知";
        if (mode != null && legacy != null && !mode.text().equals(legacy.bits() == 0 ? "none" : "all")) return "GT新旧voiding来源冲突";
        SemanticValue resultId = SemanticFields.get(source, "checkRecipeResultID"), result = SemanticFields.get(source, "checkRecipeResult");
        if (resultId != null || result != null) {
            if (resultId == null || resultId.type != SemanticValue.Type.TEXT || !resultId.text().equals("simple_result")
                || result == null || result.type != SemanticValue.Type.PROPERTIES || result.propertyValues().size() != 3
                || !Arrays.asList("none", "no_recipe").contains(SemanticFields.text(result, "key"))) return "GT空闲诊断含未知配方结果";
            for (String key : Arrays.asList("success", "persistsOnShutdown")) {
                SemanticValue flag = SemanticFields.get(result, key);
                if (flag == null || flag.type != SemanticValue.Type.BYTE || flag.bits() != 0) return "GT空闲诊断含运行或持久失败状态";
            }
        }
        // 未声明的输出槽、子类字段继续留给来源总校验，绝不按前缀删掉。
        return "";
    }
}
