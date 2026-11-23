package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 多方块只声明玩家六项配置；运行、诊断与维修资料保留raw，待产物由资源边界拒绝丢弃。 */
public final class GregTechMultiblockProfile implements GregTechInvariantProfile {
    public static final String ID = "gregtech:multiblock_standard";
    @Override public long maximumInterpretationBytes() { return GregTechRecipeLockProfile.MAXIMUM_INTERPRETATION_BYTES; }
    /** 只声明玩家可配置项；进度、配额、记忆与维修资料交原生命周期。 */
    private static final Set<String> SOURCE = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(
        "inputSeparation", "batchMode", "mLockedToSingleRecipe", "voidingMode", "voidExcess",
        "alwaysMaxParallel", "powerPanelMaxParallel", "makePowerfailEvents", "isBussesSeparate", "mSeparate", "separateBusses", "mVoidExcess", "mUseMultiparallelMode", GregTechRecipeLockProfile.SOURCE_CHECK)));
    @Override public String validate(SemanticValue value) {
        if (value == null || value.type != SemanticValue.Type.PROPERTIES || value.propertyValues().size() != 6) return "GT标准多方块配置需要完整六项";
        for (String key : Arrays.asList("input_separation", "batch", "powerfail_events")) {
            SemanticValue flag = SemanticFields.get(value, key);
            if (flag == null || flag.type != SemanticValue.Type.BOOLEAN) return "GT多方块开关不是BOOLEAN：" + key;
        }
        String lock = GregTechRecipeLockProfile.validate(SemanticFields.get(value, "recipe_lock"));
        if (!lock.isEmpty()) return lock;
        if (!Arrays.asList("none", "item", "fluid", "all").contains(SemanticFields.text(value, "voiding"))) return "GT多方块voiding缺少稳定模式名";
        SemanticValue parallel = SemanticFields.get(value, "parallel"), maximum = SemanticFields.get(parallel, "use_maximum"), limit = SemanticFields.get(parallel, "limit");
        return parallel != null && parallel.type == SemanticValue.Type.PROPERTIES && parallel.propertyValues().size() == 2
            && maximum != null && maximum.type == SemanticValue.Type.BOOLEAN && limit != null && limit.type == SemanticValue.Type.INT && limit.bits() >= 1
            ? "" : "GT并行配置需要use_maximum与正INT limit";
    }
    @Override public String validate(SemanticValue value, SemanticValue state) {
        String problem = validate(value); if (!problem.isEmpty()) return problem;
        SemanticValue profiles = SemanticFields.get(state, "profiles");
        boolean extended = SemanticFields.get(profiles, GregTechAlignmentProfile.ID) != null,
            base = SemanticFields.get(profiles, GregTechBaseFacingProfile.ID) != null;
        return extended == base ? "GT标准控制器需要唯一的extended姿态或普通front声明" : "";
    }
    @Override public Set<String> sourceFields() { return SOURCE; }
}
