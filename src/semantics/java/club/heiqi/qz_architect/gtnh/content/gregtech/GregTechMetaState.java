package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialState;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** GT 六侧状态使用命名方向；world NBT 编码仅归宿主。 */
public final class GregTechMetaState {
    public static final List<String> SIDES = java.util.Collections.unmodifiableList(Arrays.asList("down", "up", "north", "south", "west", "east"));
    public static final java.util.Map<String, String> FLAGS = flagMappings("work_allowed", "mWorks", "auto_output_items", "mItemTransfer",
        "auto_output_fluids", "mFluidTransfer", "input_from_output_side", "mAllowInputFromOutputSide",
        "filter_disabled", "mDisableFilter", "multi_stack_disabled", "mDisableMultiStack");
    /** 载体机器的自动传输门与消音；管线 input_disabled 继续表示六面集合。 */
    public static final java.util.Map<String, String> MACHINE_FLAGS = flagMappings("machine_input_disabled", "mInputDisabled",
        "machine_output_disabled", "mOutputDisabled", "machine_muffled", "mMuffler");
    private static final Map<String, String> SIDE_FIELDS = flagMappings("strong_redstone", "mStrongRedstone",
        "connections", "mConnections", "input_disabled", "mDisableInput");
    private static final Map<String, String> COMMON_SOURCE_FIELDS = commonSourceFields();
    /** 包含三个新增布尔属性及规范化/变换暂存，随既有共同配置工作区在准入前报价。 */
    public static final long MACHINE_CONFIGURATION_WORKSPACE_BYTES = 4096;
    private GregTechMetaState() {}

    // 顺序与字段身份均为固定合同，映射和entry都不提供外部写通道。
    static java.util.Map<String, String> flagMappings(String... fields) {
        java.util.Map<String, String> mappings = new java.util.LinkedHashMap<>();
        for (int index = 0; index < fields.length; index += 2) mappings.put(fields[index], fields[index + 1]);
        return java.util.Collections.unmodifiableMap(mappings);
    }

    private static Map<String, String> commonSourceFields() {
        Map<String, String> fields = new java.util.LinkedHashMap<>();
        fields.put("color", "mColor");
        fields.put("redstone_outputs", "mRedstoneSided");
        fields.putAll(SIDE_FIELDS);
        return java.util.Collections.unmodifiableMap(fields);
    }

    /** 旧basic只从未被本用途合法profile认领的来源提升共同配置，原properties树保持原样。 */
    public static SemanticValue normalize(SemanticValue state) { return normalize(state, GregTechMetaProfiles.defaults()); }

    public static SemanticValue normalize(SemanticValue state, club.heiqi.qz_architect.core.content.ContentRegistry<GregTechMetaProfiles.Profile> profiles) {
        // 只正规化旧profile形状；此入口不回调MetaState，避免来源认领与共同提升互相递归。
        // 盖板派生许可先退出正式值与旧来源，再做profile来源认领和共同配置提升。
        state = GregTechMetaProfiles.normalize(GregTechCoverState.normalize(state), profiles);
        // 仅原所属管族的旧接收历史退出正式语义；其它族/错族仍按未知正式字段拒绝。
        // 其余properties来源原样保留，不随空间变换或目标回放。
        String family = SemanticFields.text(state, "family");
        if ("item_pipe".equals(family)) state = SemanticFields.without(state, "last_received_facing");
        else if ("fluid_pipe".equals(family)) state = SemanticFields.without(state, "last_received_sides");
        // 机器的瞬时红石输出由传感器、盖板和原生运行形成；旧记录也只还原玩家配置。
        boolean machine = SemanticFields.get(state, "family") == null || "machine".equals(SemanticFields.text(state, "family"));
        if (machine) state = SemanticFields.without(state, "redstone_outputs");
        GregTechMetaProfiles.SourceClaims claims = GregTechMetaProfiles.claimedSourceFieldsNormalized(state, profiles);
        java.util.Set<String> claimed = claims.fields;
        String conflict = claims.problem.isEmpty() ? commonOwnerProblem(state, claimed) : claims.problem;
        if (!conflict.isEmpty()) {
            String previous = SemanticFields.text(state, "semantic_gap");
            if (previous == null || !previous.contains(conflict))
                state = SemanticFields.with(state, "semantic_gap", SemanticValue.text(previous == null || previous.isEmpty() ? conflict : previous + ";" + conflict));
        }
        state = promoteSourceConfiguration(state, claimed, machine);
        return GregTechMetaResources.normalize(state,profiles);
    }

    private static SemanticValue promoteSourceConfiguration(SemanticValue state, java.util.Set<String> claimed, boolean machine) {
        // 各组目标键互不重叠，判缺始终读取原state；提升不改profiles，自动拓扑判定也保持原值。
        Map<String, SemanticValue> promoted = null;
        SemanticValue raw = SemanticFields.get(state, "properties");
        for (java.util.Map.Entry<String, String> flag : FLAGS.entrySet()) {
            if (claimed.contains(flag.getValue())) continue;
            SemanticValue value = SemanticFields.get(raw, flag.getValue());
            if (SemanticFields.get(state, flag.getKey()) == null && value != null && value.type == SemanticValue.Type.BYTE
                && (value.bits() == 0 || value.bits() == 1))
                promoted = putPromoted(promoted, state, flag.getKey(), SemanticValue.bool((value.bits() != 0) ^ flag.getKey().equals("work_allowed")));
        }
        if (machine) for (java.util.Map.Entry<String, String> flag : MACHINE_FLAGS.entrySet()) {
            if (claimed.contains(flag.getValue()) || SemanticFields.get(state, flag.getKey()) != null) continue;
            SemanticValue value = SemanticFields.get(raw, flag.getValue());
            // 旧卡缺省与原生load一致为false；损坏来源保raw交由类型边界拒绝。
            if (value == null || value.type == SemanticValue.Type.BYTE && (value.bits() == 0 || value.bits() == 1))
                promoted = putPromoted(promoted, state, flag.getKey(), SemanticValue.bool(value != null && value.bits() != 0));
        }
        SemanticValue color = SemanticFields.get(raw, "mColor");
        if (!claimed.contains("mColor") && SemanticFields.get(state, "color") == null && color != null && color.type == SemanticValue.Type.BYTE)
            promoted = putPromoted(promoted, state, "color", SemanticValue.intValue((int) color.bits() - 1));
        SemanticValue redstone = machine ? null : SemanticFields.get(raw, "mRedstoneSided");
        if (!claimed.contains("mRedstoneSided") && SemanticFields.get(state, "redstone_outputs") == null && redstone != null && redstone.type == SemanticValue.Type.BYTES && redstone.bytes().length == 6) {
            List<SemanticValue.Property> fields = new ArrayList<>();
            byte[] values = redstone.bytes();
            for (int i = 0; i < 6; i++) fields.add(SemanticValue.property(SIDES.get(i), SemanticValue.intValue(values[i])));
            promoted = putPromoted(promoted, state, "redstone_outputs", SemanticValue.properties(fields.toArray(new SemanticValue.Property[0])));
        }
        for (Map.Entry<String, String> sideField : SIDE_FIELDS.entrySet()) {
            if (sideField.getKey().equals("connections") && GregTechFluidPipeProfile.automaticTopology(state)) continue;
            if (claimed.contains(sideField.getValue())) continue;
            SemanticValue value = SemanticFields.get(raw, sideField.getValue());
            if (SemanticFields.get(state, sideField.getKey()) == null && value != null && value.type == SemanticValue.Type.BYTE)
                promoted = putPromoted(promoted, state, sideField.getKey(), mask((int) value.bits() & 63));
        }
        return promoted == null ? state : SemanticFields.value(promoted);
    }

    private static Map<String, SemanticValue> putPromoted(Map<String, SemanticValue> promoted, SemanticValue state, String key, SemanticValue value) {
        if (promoted == null) {
            promoted = new TreeMap<>();
            if (state != null && state.type == SemanticValue.Type.PROPERTIES) promoted.putAll(state.propertyValues());
        }
        promoted.put(key, value);
        return promoted;
    }

    private static String commonOwnerProblem(SemanticValue state, java.util.Set<String> claimed) {
        for (java.util.Map.Entry<String, String> flag : MACHINE_FLAGS.entrySet()) if (claimed.contains(flag.getValue()))
            return "GT机器共同配置来源被profile重复认领：" + flag.getKey() + "/" + flag.getValue();
        for (java.util.Map.Entry<String, String> flag : FLAGS.entrySet()) if (claimed.contains(flag.getValue()) && SemanticFields.get(state, flag.getKey()) != null)
            return "GT共同配置与profile重复声明同一来源：" + flag.getKey() + "/" + flag.getValue();
        for (Map.Entry<String, String> sourceField : COMMON_SOURCE_FIELDS.entrySet())
            if (claimed.contains(sourceField.getValue()) && SemanticFields.get(state, sourceField.getKey()) != null)
                return "GT共同配置与profile重复声明同一来源：" + sourceField.getKey() + "/" + sourceField.getValue();
        return "";
    }

    public static SemanticValue mask(int bits) {
        List<SemanticValue> sides = new ArrayList<>();
        for (int i = 0; i < 6; i++) if ((bits & (1 << i)) != 0) sides.add(SemanticValue.text(SIDES.get(i)));
        return SemanticValue.list(sides);
    }

    /** 三个共同机器开关只在旧basic或machine族准入，空间变换保留布尔值。 */
    public static String machineConfigurationProblem(SemanticValue state) {
        String family = SemanticFields.text(state, "family");
        boolean machine = SemanticFields.get(state, "family") == null || "machine".equals(family);
        for (java.util.Map.Entry<String, String> flag : MACHINE_FLAGS.entrySet()) {
            SemanticValue value = SemanticFields.get(state, flag.getKey());
            if (value == null) continue;
            if (!machine) return "GT机器共同配置超出当前能力族：" + family + "/" + flag.getKey();
            if (value.type != SemanticValue.Type.BOOLEAN) return "GT机器共同配置不是BOOLEAN：" + flag.getKey();
        }
        return "";
    }

    public static int bits(SemanticValue sides) {
        int bits = 0;
        if (sides != null) for (SemanticValue side : sides.list()) bits |= 1 << SIDES.indexOf(side.text());
        return bits;
    }

    public static SemanticValue transform(SemanticValue state, SpatialTransform transform) { return transform(state, transform, GregTechMetaProfiles.defaults()); }

    public static SemanticValue transform(SemanticValue state, SpatialTransform transform, club.heiqi.qz_architect.core.content.ContentRegistry<GregTechMetaProfiles.Profile> profiles) { return transform(state, transform, profiles, GregTechMetaSemantics.defaultCoverProfiles()); }

    public static SemanticValue transform(SemanticValue state, SpatialTransform transform, club.heiqi.qz_architect.core.content.ContentRegistry<GregTechMetaProfiles.Profile> profiles, GregTechCoverProfiles.Snapshot covers) {
        state = normalize(state, profiles);
        SemanticValue next = SpatialState.transform(state, transform);
        if (next == null) return null;
        for (String key : Arrays.asList("main_facing")) {
            String side = SemanticFields.text(state, key);
            if (side != null && !side.equals("none")) {
                String target = SpatialState.direction(side, transform);
                if (target == null) return null;
                next = SemanticFields.with(next, key, SemanticValue.text(target));
            }
        }
        for (String key : Arrays.asList("connections", "strong_redstone", "input_disabled")) {
            SemanticValue sides = SemanticFields.get(state, key);
            if (sides == null) continue;
            SemanticValue values = GregTechSides.transformSet(sides, transform);
            if (values == null) return null;
            next = SemanticFields.with(next, key, values);
        }
        SemanticValue redstone = SemanticFields.get(state, "redstone_outputs");
        if (redstone != null) {
            SemanticValue values = GregTechSides.transformValues(redstone, transform);
            if (values == null) return null;
            next = SemanticFields.with(next, "redstone_outputs", values);
        }
        // 来源中的六侧编码不参加正式回放；宿主从上面的已变换字段重建。
        next = GregTechMetaProfiles.transformNormalized(next, transform, profiles, state);
        if (next == null || !GregTechCoverState.problemNormalized(next, covers).isEmpty()) return null;
        return GregTechCoverState.transformValidated(next, transform, covers);
    }

    public static String commonProblem(SemanticValue state, club.heiqi.qz_architect.core.content.ContentRegistry<GregTechMetaProfiles.Profile> profiles, GregTechCoverProfiles.Snapshot covers) {
        return new Checks(state, profiles, covers).commonProblem();
    }

    // 单次解释共用同一归一状态，按原校验顺序惰性取得所属能力结果。
    static final class Checks {
        final SemanticValue state;
        private final club.heiqi.qz_architect.core.content.ContentRegistry<GregTechMetaProfiles.Profile> profiles;
        private final GregTechCoverProfiles.Snapshot covers;
        private final GregTechMetaResources.Owners resourceOwners;
        private String coverProblem, profileProblem;

        Checks(SemanticValue state, club.heiqi.qz_architect.core.content.ContentRegistry<GregTechMetaProfiles.Profile> profiles, GregTechCoverProfiles.Snapshot covers) {
            this(state, profiles, covers, null);
        }

        Checks(SemanticValue state, club.heiqi.qz_architect.core.content.ContentRegistry<GregTechMetaProfiles.Profile> profiles, GregTechCoverProfiles.Snapshot covers, GregTechMetaResources.Owners resourceOwners) {
            this.state = normalize(state, profiles);
            this.profiles = profiles;
            this.covers = covers;
            this.resourceOwners = resourceOwners;
        }

        String coverProblem() {
            if (coverProblem == null) coverProblem = GregTechCoverState.problemNormalized(state, covers);
            return coverProblem;
        }

        String profileProblem() {
            if (profileProblem == null) profileProblem = GregTechMetaProfiles.problemNormalized(state, profiles);
            return profileProblem;
        }

        String commonProblem() {
            return GregTechMetaState.commonProblem(this);
        }
    }

    private static String commonProblem(Checks checks) {
        SemanticValue state = checks.state;
        String machineProblem = machineConfigurationProblem(state);
        if (!machineProblem.isEmpty()) return machineProblem;
        String coverProblem = checks.coverProblem();
        if (!coverProblem.isEmpty()) return coverProblem;
        String profileProblem = checks.profileProblem();
        if (!profileProblem.isEmpty()) return profileProblem;
        String resourceProblem = GregTechMetaResources.problem(state, checks.profiles, checks.resourceOwners);
        if (!resourceProblem.isEmpty()) return resourceProblem;
        String gap = SemanticFields.text(state, "semantic_gap");
        if (gap != null) return gap;
        SemanticValue color = SemanticFields.get(state, "color");
        if (color != null && (color.type != SemanticValue.Type.INT || color.bits() < -1 || color.bits() > 15)) return "GT染色索引无效";
        SemanticValue redstone = SemanticFields.get(state, "redstone_outputs");
        if (redstone != null) {
            // covers缺席沿Meta既有partial目标约定，只声明有限输出keys；现场归属由共同guard重核。
            String problem = SemanticFields.get(state, "covers") == null
                ? GregTechSides.redstoneValuesProblem(redstone, "GT红石输出需要侧面properties", "GT红石强度无效：")
                : GregTechSides.redstoneProblem(redstone, GregTechCoverState.derivedRedstoneSides(state), "GT独立侧红石状态不完整", "GT红石强度无效：");
            if (!problem.isEmpty()) return problem;
        }
        for (String key : Arrays.asList("connections", "strong_redstone", "input_disabled")) {
            SemanticValue sides = SemanticFields.get(state, key);
            if (sides == null) continue;
            String problem = GregTechSides.setProblem(sides, key, "GT侧面集合无效：", "GT侧面集合重复或未知：");
            if (!problem.isEmpty()) return problem;
        }
        return "";
    }
}
