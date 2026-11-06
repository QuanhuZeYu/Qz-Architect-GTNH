package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.List;

import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 普通单方块机以构造名、朝向和公开配置自足表达；库存独立施工，流体尚无安装工作。 */
public final class GregTechMachines {
    public static final List<String> CONFIGURATION = Arrays.asList("facing", "main_facing", "work_allowed",
        "auto_output_items", "auto_output_fluids", "input_from_output_side", "filter_disabled", "multi_stack_disabled",
        "machine_input_disabled", "machine_output_disabled", "machine_muffled");
    private static final List<String> DIRECTIONS = Arrays.asList("down", "up", "north", "south", "west", "east");

    private GregTechMachines() {}

    public static String problem(SemanticValue state) { return problem(state, GregTechMetaProfiles.defaults()); }

    public static String problem(SemanticValue state, club.heiqi.qz_architect.core.content.ContentRegistry<GregTechMetaProfiles.Profile> profiles) { return problem(state, profiles, GregTechMetaSemantics.defaultCoverProfiles()); }

    public static String problem(SemanticValue state, club.heiqi.qz_architect.core.content.ContentRegistry<GregTechMetaProfiles.Profile> profiles, GregTechCoverProfiles.Snapshot covers) {
        state = GregTechMetaState.normalize(state, profiles);
        String common = GregTechMetaState.commonProblem(state, profiles, covers);
        if (!common.isEmpty()) return common;
        for (String field : state.propertyValues().keySet())
            if (!CONFIGURATION.contains(field) && !Arrays.asList("machine", "inventory", "resources", "properties",
                "block_entity", "semantic_complete", "semantic_gap", "material_gap", "source", "color", "redstone_outputs",
                "strong_redstone", "profiles", "covers").contains(field))
                return "GT含未声明的正式扩展配置：" + field;
        String machine = SemanticFields.text(state, "machine");
        if (machine == null || machine.isEmpty()) return "GT机器缺少命名构造身份";
        for (String key : CONFIGURATION) {
            SemanticValue value = SemanticFields.get(state, key);
            if (value == null) continue;
            if (key.equals("facing") || key.equals("main_facing")) {
                if (value.type != SemanticValue.Type.TEXT || !DIRECTIONS.contains(value.text())) return "GT机器朝向不可表达：" + key;
            } else if (value.type != SemanticValue.Type.BOOLEAN) return "GT机器配置不是BOOLEAN：" + key;
        }
        if (SemanticFields.get(state, "facing") == null) return "GT机器缺少正式输出朝向";

        SemanticValue fluids = GregTechMetaResources.resource(state, "fluids");
        if (fluids == null) return "GT机器尚未声明流体状态";
        String fluidProblem = GregTechMetaResources.fluidsProblem(fluids);
        if (!fluidProblem.isEmpty()) return fluidProblem;
        return sourceProblem(GregTechCoverState.remainingSource(state, GregTechMetaProfiles.remainingSource(state, profiles), covers),
            SemanticFields.text(state, "family") == null || "machine".equals(SemanticFields.text(state, "family")));
    }

    /** 来源只校验已声明的持久字段；运行量不作为可免费安装资源，未知配置不能借原生默认洗白。 */
    public static String sourceProblem(SemanticValue properties) { return sourceProblem(properties, true); }
    /** 机器运行输出只保留raw；管线调用显式false，继续核原红石配置来源。 */
    public static String sourceProblem(SemanticValue properties, boolean machineRuntime) {
        if (properties == null) return "";
        if (properties.type != SemanticValue.Type.PROPERTIES) return "GT来源属性不是compound";
        for (java.util.Map.Entry<String, SemanticValue> field : properties.propertyValues().entrySet()) {
            String key = field.getKey();
            SemanticValue value = field.getValue();
            if (machineRuntime && (key.equals("mOutputFluid") || key.startsWith("mOutputItem"))) continue;
            if (machineRuntime && Arrays.asList("mEUt", "mProgresstime", "mMaxProgresstime", "mWasShutdown", "mActive",
                "shutDownReasonID", "shutDownReason", "mRedstone", "mRedstoneSided", "mNeedsSteamVenting").contains(key)) continue;
            if (Arrays.asList("id", "mOwnerName", "mOwnerUuid", "shutDownReasonID").contains(key)) {
                if (value.type != SemanticValue.Type.TEXT) return "GT来源文本类型错误：" + key;
            } else if (Arrays.asList("x", "y", "z", "mID", "nbtVersion", "mMainFacing").contains(key)) {
                if (value.type != SemanticValue.Type.INT) return "GT来源整数类型错误：" + key;
            } else if (key.equals("mFacing")) {
                if (value.type != SemanticValue.Type.SHORT) return "GT来源mFacing不是SHORT";
            } else if (key.equals("mStoredEnergy") || key.equals("mStoredSteam")) {
                if (value.type != SemanticValue.Type.LONG || value.bits() < 0) return "GT来源能量类型或数量错误：" + key;
            } else if (key.equals("mColor") || key.equals("mStrongRedstone")) {
                if (value.type != SemanticValue.Type.BYTE || (key.equals("mColor") ? value.bits() < 0 || value.bits() > 16 : value.bits() < 0 || value.bits() > 63)) return "GT侧面或染色编码无效：" + key;
            } else if (Arrays.asList("mOtherUpgrades", "mLockUpgrade", "mBatteries", "mLiBatteries").contains(key)) {
                if (value.type != SemanticValue.Type.BYTE || value.bits() != 0) return "GT未支持的非默认配置或类型：" + key;
            } else if (Arrays.asList("mInputDisabled", "mOutputDisabled", "mMuffler").contains(key)) {
                if (!machineRuntime) return "GT机器共同配置来源超出当前能力族：" + key;
                if (value.type != SemanticValue.Type.BYTE || value.bits() != 0 && value.bits() != 1) return "GT来源布尔类型错误：" + key;
            // 过滤与多堆叠已提升为正式配置，并由施工及读回共同消费。
            } else if (Arrays.asList("mWasShutdown", "mActive", "mWorks", "mRedstone", "mFluidTransfer", "mItemTransfer",
                "mAllowInputFromOutputSide", "mDisableFilter", "mDisableMultiStack").contains(key)) {
                if (value.type != SemanticValue.Type.BYTE || value.bits() != 0 && value.bits() != 1) return "GT来源布尔类型错误：" + key;
            } else if (key.equals("mLightValue")) {
                if (value.type != SemanticValue.Type.BYTE) return "GT来源亮度不是BYTE";
            } else if (key.equals("mRedstoneSided")) {
                if (value.type != SemanticValue.Type.BYTES || value.bytes().length != 6) return "GT来源红石输出形状错误";
            } else if (key.equals("Inventory") || key.equals("gt.covers")) {
                SemanticValue values = SemanticFields.get(value, "values");
                SemanticValue element = SemanticFields.get(value, "element_type");
                if (!"list".equals(SemanticFields.text(value, "qz:nbt_kind")) || value.propertyValues().size() != 3
                    || values == null || values.type != SemanticValue.Type.LIST || element == null || element.type != SemanticValue.Type.INT
                    || element.bits() != 10 && (element.bits() != 0 || !values.list().isEmpty()))
                    return "GT来源列表类型错误：" + key;
                if (key.equals("gt.covers") && !values.list().isEmpty()) return "GT盖板安装尚未支持";
            } else if (Arrays.asList("mFluid", "mOutputFluid", "mFluidOut").contains(key)) {
                if (value.type != SemanticValue.Type.PROPERTIES) return "GT来源流体不是compound";
                if (!value.propertyValues().isEmpty()) {
                    String fluidProblem = GregTechMetaResources.legacyFluidProblem(value);
                    if (!fluidProblem.isEmpty()) return fluidProblem;
                }
            } else if (key.equals("shutDownReason")) {
                if (value.type != SemanticValue.Type.PROPERTIES) return "GT停机原因属性类型错误";
            } else return "GT来源含未声明的扩展配置：" + key;
        }
        return "";
    }

    /** 旧记录未声明的配置维度保持原生默认，现场比较只消费同一已声明维度。 */
    public static SemanticValue observation(SemanticValue observed, SemanticValue target) {
        return observation(observed, target, GregTechMetaProfiles.defaults());
    }
    public static SemanticValue observation(SemanticValue observed, SemanticValue target, club.heiqi.qz_architect.core.content.ContentRegistry<GregTechMetaProfiles.Profile> profiles) {
        observed = GregTechMetaState.normalize(observed, profiles);
        target = GregTechMetaState.normalize(target, profiles);
        for (String key : Arrays.asList("facing", "main_facing", "work_allowed", "auto_output_items", "auto_output_fluids",
            "input_from_output_side", "filter_disabled", "multi_stack_disabled", "machine_input_disabled",
            "machine_output_disabled", "machine_muffled", "color", "redstone_outputs",
            "strong_redstone", "covers"))
            if (SemanticFields.get(target, key) == null) observed = SemanticFields.without(observed, key);
        return GregTechMetaProfiles.observation(GregTechMetaResources.observation(observed, target), target);
    }
}
