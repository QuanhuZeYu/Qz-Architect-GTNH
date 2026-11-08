package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialState;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** GT 六侧状态使用命名方向；world NBT 编码仅归宿主。 */
public final class GregTechMetaState {
    public static final List<String> SIDES = Arrays.asList("down", "up", "north", "south", "west", "east");
    public static final String[][] FLAGS = {{"work_allowed", "mWorks"}, {"auto_output_items", "mItemTransfer"},
        {"auto_output_fluids", "mFluidTransfer"}, {"input_from_output_side", "mAllowInputFromOutputSide"},
        {"filter_disabled", "mDisableFilter"}, {"multi_stack_disabled", "mDisableMultiStack"}};
    /** 载体机器的自动传输门与消音；管线 input_disabled 继续表示六面集合。 */
    public static final String[][] MACHINE_FLAGS = {{"machine_input_disabled", "mInputDisabled"},
        {"machine_output_disabled", "mOutputDisabled"}, {"machine_muffled", "mMuffler"}};
    /** 包含三个新增布尔属性及规范化/变换暂存，随既有共同配置工作区在准入前报价。 */
    public static final long MACHINE_CONFIGURATION_WORKSPACE_BYTES = 4096;
    private GregTechMetaState() {}

    /** 旧basic只从未被本用途合法profile认领的来源提升共同配置，原properties树保持原样。 */
    public static SemanticValue normalize(SemanticValue state) { return normalize(state, GregTechMetaProfiles.defaults()); }

    public static SemanticValue normalize(SemanticValue state, club.heiqi.qz_architect.core.content.ContentRegistry<GregTechMetaProfiles.Profile> profiles) {
        // 只正规化旧profile形状；此入口不回调MetaState，避免来源认领与共同提升互相递归。
        state = GregTechMetaProfiles.normalize(state, profiles);
        // 仅原所属管族的旧接收历史退出正式语义；其它族/错族仍按未知正式字段拒绝。
        // properties来源原样保留，不随空间变换或目标回放。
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
        SemanticValue raw = SemanticFields.get(state, "properties");
        for (String[] flag : FLAGS) {
            if (claimed.contains(flag[1])) continue;
            SemanticValue value = SemanticFields.get(raw, flag[1]);
            if (SemanticFields.get(state, flag[0]) == null && value != null && value.type == SemanticValue.Type.BYTE
                && (value.bits() == 0 || value.bits() == 1))
                state = SemanticFields.with(state, flag[0], SemanticValue.bool((value.bits() != 0) ^ flag[0].equals("work_allowed")));
        }
        if (machine) for (String[] flag : MACHINE_FLAGS) {
            if (claimed.contains(flag[1]) || SemanticFields.get(state, flag[0]) != null) continue;
            SemanticValue value = SemanticFields.get(raw, flag[1]);
            // 旧卡缺省与原生load一致为false；损坏来源保raw交由类型边界拒绝。
            if (value == null || value.type == SemanticValue.Type.BYTE && (value.bits() == 0 || value.bits() == 1))
                state = SemanticFields.with(state, flag[0], SemanticValue.bool(value != null && value.bits() != 0));
        }
        SemanticValue color = SemanticFields.get(raw, "mColor");
        if (!claimed.contains("mColor") && SemanticFields.get(state, "color") == null && color != null && color.type == SemanticValue.Type.BYTE)
            state = SemanticFields.with(state, "color", SemanticValue.intValue((int) color.bits() - 1));
        SemanticValue redstone = machine ? null : SemanticFields.get(raw, "mRedstoneSided");
        if (!claimed.contains("mRedstoneSided") && SemanticFields.get(state, "redstone_outputs") == null && redstone != null && redstone.type == SemanticValue.Type.BYTES && redstone.bytes().length == 6) {
            List<SemanticValue.Property> fields = new ArrayList<>();
            byte[] values = redstone.bytes();
            for (int i = 0; i < 6; i++) fields.add(SemanticValue.property(SIDES.get(i), SemanticValue.intValue(values[i])));
            state = SemanticFields.with(state, "redstone_outputs", SemanticValue.properties(fields.toArray(new SemanticValue.Property[0])));
        }
        for (String[] mapping : new String[][] {{"strong_redstone", "mStrongRedstone"}, {"connections", "mConnections"}, {"input_disabled", "mDisableInput"}}) {
            if (mapping[0].equals("connections") && GregTechFluidPipeProfile.automaticTopology(state)) continue;
            if (claimed.contains(mapping[1])) continue;
            SemanticValue value = SemanticFields.get(raw, mapping[1]);
            if (SemanticFields.get(state, mapping[0]) == null && value != null && value.type == SemanticValue.Type.BYTE)
                state = SemanticFields.with(state, mapping[0], mask((int) value.bits() & 63));
        }
        return GregTechCoverState.normalize(GregTechMetaResources.normalize(state,profiles));
    }

    private static String commonOwnerProblem(SemanticValue state, java.util.Set<String> claimed) {
        for (String[] flag : MACHINE_FLAGS) if (claimed.contains(flag[1]))
            return "GT机器共同配置来源被profile重复认领：" + flag[0] + "/" + flag[1];
        for (String[] flag : FLAGS) if (claimed.contains(flag[1]) && SemanticFields.get(state, flag[0]) != null)
            return "GT共同配置与profile重复声明同一来源：" + flag[0] + "/" + flag[1];
        for (String[] field : new String[][] {{"color", "mColor"}, {"redstone_outputs", "mRedstoneSided"},
            {"strong_redstone", "mStrongRedstone"}, {"connections", "mConnections"}, {"input_disabled", "mDisableInput"}})
            if (claimed.contains(field[1]) && SemanticFields.get(state, field[0]) != null)
                return "GT共同配置与profile重复声明同一来源：" + field[0] + "/" + field[1];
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
        for (String[] flag : MACHINE_FLAGS) {
            SemanticValue value = SemanticFields.get(state, flag[0]);
            if (value == null) continue;
            if (!machine) return "GT机器共同配置超出当前能力族：" + family + "/" + flag[0];
            if (value.type != SemanticValue.Type.BOOLEAN) return "GT机器共同配置不是BOOLEAN：" + flag[0];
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
            List<SemanticValue> values = new ArrayList<>();
            for (SemanticValue side : sides.list()) {
                String target = SpatialState.direction(side.text(), transform);
                if (target == null) return null;
                values.add(SemanticValue.text(target));
            }
            values.sort((a, b) -> Integer.compare(SIDES.indexOf(a.text()), SIDES.indexOf(b.text())));
            next = SemanticFields.with(next, key, SemanticValue.list(values));
        }
        SemanticValue redstone = SemanticFields.get(state, "redstone_outputs");
        if (redstone != null) {
            List<SemanticValue.Property> values = new ArrayList<>();
            for (String side : redstone.propertyValues().keySet()) {
                String target = SpatialState.direction(side, transform);
                if (target == null) return null;
                values.add(SemanticValue.property(target, SemanticFields.get(redstone, side)));
            }
            next = SemanticFields.with(next, "redstone_outputs", SemanticValue.properties(values.toArray(new SemanticValue.Property[0])));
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
            if (redstone.type != SemanticValue.Type.PROPERTIES || redstone.propertyValues().size() != 6) return "GT六侧红石状态不完整";
            for (String side : SIDES) {
                SemanticValue strength = SemanticFields.get(redstone, side);
                if (strength == null || strength.type != SemanticValue.Type.INT || strength.bits() < 0 || strength.bits() > 15) return "GT红石强度无效：" + side;
            }
        }
        for (String key : Arrays.asList("connections", "strong_redstone", "input_disabled")) {
            SemanticValue sides = SemanticFields.get(state, key);
            if (sides == null) continue;
            if (sides.type != SemanticValue.Type.LIST) return "GT侧面集合无效：" + key;
            java.util.Set<String> seen = new java.util.HashSet<>();
            for (SemanticValue side : sides.list())
                if (side.type != SemanticValue.Type.TEXT || !SIDES.contains(side.text()) || !seen.add(side.text())) return "GT侧面集合重复或未知：" + key;
        }
        return "";
    }
}
