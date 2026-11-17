package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.List;

import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 普通单方块机以构造名、朝向和公开配置自足表达；库存、流体和能源沿所属资源能力施工。 */
public final class GregTechMachines {
    public static final List<String> CONFIGURATION = Arrays.asList("facing", "main_facing", "work_allowed",
        "auto_output_items", "auto_output_fluids", "input_from_output_side", "filter_disabled", "multi_stack_disabled",
        "machine_input_disabled", "machine_output_disabled", "machine_muffled");
    private static final List<String> DIRECTIONS = Arrays.asList("down", "up", "north", "south", "west", "east");

    private GregTechMachines() {}

    public static String problem(SemanticValue state) { return problem(state, GregTechMetaProfiles.defaults()); }

    public static String problem(SemanticValue state, club.heiqi.qz_architect.core.content.ContentRegistry<GregTechMetaProfiles.Profile> profiles) { return problem(state, profiles, GregTechMetaSemantics.defaultCoverProfiles()); }

    public static String problem(SemanticValue state, club.heiqi.qz_architect.core.content.ContentRegistry<GregTechMetaProfiles.Profile> profiles, GregTechCoverProfiles.Snapshot covers) {
        return problem(new GregTechMetaState.Checks(state, profiles, covers));
    }

    static String problem(GregTechMetaState.Checks checks) {
        SemanticValue state = checks.state;
        String common = checks.commonProblem();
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

        return "";
    }

    /** 旧记录未声明的配置维度保持原生默认，现场比较只消费同一已声明维度。 */
    public static SemanticValue observation(SemanticValue observed, SemanticValue target) {
        return observation(observed, target, GregTechMetaProfiles.defaults());
    }
    public static SemanticValue observation(SemanticValue observed, SemanticValue target, club.heiqi.qz_architect.core.content.ContentRegistry<GregTechMetaProfiles.Profile> profiles) {
        target = GregTechMetaState.normalize(target, profiles);
        // 公共入口先完成旧配置和资源迁移；仅在target接管之前按actual自身归一，稀疏比较图不再回送解释。
        observed = GregTechMetaState.normalize(observed, profiles);
        observed = GregTechCoverState.observation(observed, target);
        for (String key : Arrays.asList("facing", "main_facing", "work_allowed", "auto_output_items", "auto_output_fluids",
            "input_from_output_side", "filter_disabled", "multi_stack_disabled", "machine_input_disabled",
            "machine_output_disabled", "machine_muffled", "color", "redstone_outputs",
            "strong_redstone", "covers"))
            if (SemanticFields.get(target, key) == null) observed = SemanticFields.without(observed, key);
        return GregTechMetaProfiles.observation(GregTechMetaResources.observationNormalized(observed, target), target);
    }
}
