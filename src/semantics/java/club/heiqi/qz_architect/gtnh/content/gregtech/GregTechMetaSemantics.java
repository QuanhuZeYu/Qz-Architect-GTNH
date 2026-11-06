package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.ContentSemantics;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 无 GT/Minecraft 仍可解释、变换和列出命名原型材料。 */
public final class GregTechMetaSemantics implements ContentSemantics.Capability {
    private final club.heiqi.qz_architect.core.content.ContentRegistry<GregTechMetaProfiles.Profile> profiles;
    private static final GregTechCoverProfiles.Snapshot DEFAULT_COVERS = GregTechCoverProfiles.defaults();
    private final GregTechCoverProfiles.Snapshot covers;
    private final GregTechProfileBudget profileBudget;
    private static volatile GregTechMetaSemantics published;
    private GregTechMetaSemantics(club.heiqi.qz_architect.core.content.ContentRegistry<GregTechMetaProfiles.Profile> profiles, GregTechCoverProfiles.Snapshot covers) {
        this.profiles = profiles.snapshot();
        this.covers = covers;
        this.profileBudget = GregTechMetaProfiles.budget(this.profiles);
        maximumInterpretationBytes();
    }

    @Override public SemanticValue constructionState(ContentSemantics context, String identity, SemanticValue state,
        club.heiqi.qz_architect.core.construction.ConstructionConfig.InitialContents contents) throws java.io.IOException {
        return GregTechInitialContents.project(state, profiles, contents);
    }

    @Override public long maximumInterpretationBytes() {
        return Math.addExact(Math.addExact(ContentSemantics.Capability.super.maximumInterpretationBytes(), GregTechMetaState.MACHINE_CONFIGURATION_WORKSPACE_BYTES),
            Math.addExact(profileBudget.maximumBytes(), covers.budget().maximumBytes()));
    }

    // 常规状态仅在本地变换；配置与盖板开放子能力的全部额外费用由固定快照负责。
    @Override public long interpretationWorkspaceBytes(ContentSemantics context, ContentRecord record) {
        return profileBudget.fullyQuoted() && covers.budget().fullyQuoted()
            ? maximumInterpretationBytes() : context.maximumInterpretationBytes();
    }

    /** 在既有 GtnhContentSemantics.install 之后安装；显式接管旧 basic 合同。 */
    public static void install() {
        synchronized (ContentSemantics.class) {
            if (published == null) {
                publish(GregTechMetaProfiles.snapshot(), GregTechCoverProfiles.snapshot());
                GregTechCoverProfiles.registerDependent("gregtech:meta_covers", "qz:gregtech-meta", null, next -> {
                    validatePublication();
                    club.heiqi.qz_architect.core.content.ContentRegistry<GregTechMetaProfiles.Profile> fixedProfiles = published.profiles;
                    return () -> publish(fixedProfiles, next);
                });
            }
        }
    }
    /** 调用方持有Core类锁，三个owner预验与随后提交之间不会插入其他注册。 */
    static void validatePublication() {
        if (published == null) return;
        for (String contract : Arrays.asList(GregTechContracts.BASIC_MACHINE, GregTechContracts.META_TILE, GregTechContracts.META_PIPE))
            if (!"qz:gregtech-meta".equals(ContentSemantics.provider(contract)))
                throw new IllegalStateException("GT配置重发布不能覆盖已接管纯语义能力：" + contract);
    }

    static void validateProfileBudget(long bytes) {
        validatePublication();
        Math.addExact(Math.addExact(65536, GregTechMetaState.MACHINE_CONFIGURATION_WORKSPACE_BYTES), Math.addExact(bytes, published == null ? 0 : published.covers.budget().maximumBytes()));
    }

    static void profilesChanged(club.heiqi.qz_architect.core.content.ContentRegistry<GregTechMetaProfiles.Profile> profiles) {
        if (published != null) publish(profiles, published.covers);
    }
    public club.heiqi.qz_architect.core.content.ContentRegistry<GregTechMetaProfiles.Profile> profiles() { return profiles.snapshot(); }
    public GregTechCoverProfiles.Snapshot coverProfiles() { return covers; }
    public static GregTechCoverProfiles.Snapshot defaultCoverProfiles() { return DEFAULT_COVERS; }

    public static club.heiqi.qz_architect.core.content.ContentRegistry<GregTechMetaProfiles.Profile> profilesSnapshot() {
        GregTechMetaSemantics value = published;
        return value == null ? GregTechMetaProfiles.snapshot() : value.profiles.snapshot();
    }
    private static void publish(club.heiqi.qz_architect.core.content.ContentRegistry<GregTechMetaProfiles.Profile> profiles, GregTechCoverProfiles.Snapshot covers) {
        boolean first = published == null;
        GregTechMetaSemantics value = new GregTechMetaSemantics(profiles, covers);
        ContentSemantics.register(GregTechContracts.BASIC_MACHINE, "qz:gregtech-meta", first ? "qz:gregtech" : "qz:gregtech-meta", value);
        ContentSemantics.register(GregTechContracts.META_TILE, "qz:gregtech-meta", first ? null : "qz:gregtech-meta", value);
        ContentSemantics.register(GregTechContracts.META_PIPE, "qz:gregtech-meta", first ? null : "qz:gregtech-meta", value);
        published = value;
    }

    public static boolean supports(String identity) {
        return Arrays.asList(GregTechContracts.BASIC_MACHINE, GregTechContracts.META_TILE, GregTechContracts.META_PIPE).contains(identity);
    }

    @Override public SemanticValue transform(String identity, SemanticValue state, SpatialTransform transform) {
        return GregTechMetaState.transform(state, transform, profiles, covers);
    }

    @Override public Interpretation interpret(ContentRecord record) {
        SemanticValue state = GregTechMetaState.normalize(record.value, profiles);
        String problem = GregTechContracts.BASIC_MACHINE.equals(record.contract) ? GregTechMachines.problem(state, profiles, covers) : problem(state, profiles, covers);
        String gap = SemanticFields.text(state, "semantic_gap");
        if (gap != null) problem = gap;
        String machine = SemanticFields.text(state, "machine");
        java.util.List<Material> materials = new java.util.ArrayList<>();
        if (machine != null) materials.add(new Material("gregtech:machine/" + machine, 0, 1));
        SemanticValue attachments = SemanticFields.get(state, "covers");
        if (GregTechCoverState.problem(state, covers).isEmpty() && attachments != null)
            for (SemanticValue cover : attachments.propertyValues().values()) {
                SemanticValue item = SemanticFields.get(cover, "item");
                materials.add(new Material(SemanticFields.text(item, "identity"), SemanticFields.integer(item, "damage", 0), 1));
            }
        try {
            materials.addAll(GregTechFluidMaterials.materials(state));
            materials.addAll(GregTechEnergyMaterials.materials(state));
            materials.addAll(GregTechMetaResources.materials(state, profiles));
        }
        catch (java.io.IOException invalid) { if (problem.isEmpty()) problem = invalid.getMessage(); }
        return new Interpretation(record.contract, state, true,
            materials,
            Collections.emptyList(), "", null, false, problem, state, new int[] {1, 2, 3}, Collections.emptyList(),
            SemanticValue.properties(), gap == null && GregTechCoverState.problem(state, covers).isEmpty() && GregTechMetaProfiles.problem(state, profiles).isEmpty()
                && (SemanticFields.get(state, "properties") == null || sourceProblem(state, profiles, covers).isEmpty()));
    }

    public static String problem(SemanticValue state, club.heiqi.qz_architect.core.content.ContentRegistry<GregTechMetaProfiles.Profile> profiles, GregTechCoverProfiles.Snapshot covers) {
        state = GregTechMetaState.normalize(state, profiles);
        String name = SemanticFields.text(state, "machine");
        if (name == null || name.isEmpty()) return "GT缺少命名MTE原型身份";
        for (String key : state.propertyValues().keySet())
            if (!Arrays.asList("machine", "family", "machine_input_disabled", "machine_output_disabled", "machine_muffled", "facing", "work_allowed", "color", "redstone_outputs", "strong_redstone", "connections", "connection_flags", "input_disabled", "inventory", "resources", "profiles", "covers", "properties", "block_entity", "semantic_complete", "semantic_gap", "source").contains(key)) return "GT含未声明的正式扩展配置：" + key;
        String common = GregTechMetaState.commonProblem(state, profiles, covers);
        if (!common.isEmpty()) return common;
        String family = SemanticFields.text(state, "family");
        if (!Arrays.asList("machine", "pipe", "fluid_pipe", "item_pipe", "cable", "frame").contains(family)) return "GT缺少明确MTE能力族";
        boolean pipe = !family.equals("machine");
        for (String key : Arrays.asList("connections", "connection_flags", "input_disabled"))
            if (!pipe && SemanticFields.get(state, key) != null) return "GT正式配置超出当前能力族：" + family + "/" + key;
        if (pipe && SemanticFields.get(state, "facing") != null) return "GT管线不支持主体朝向";
        for (String key : Arrays.asList("stored_energy", "stored_steam"))
            if (pipe && GregTechMetaResources.resource(state, key) != null) return "GT正式资源超出当前能力族：" + family + "/" + key;
        for (String key : Arrays.asList("input_disabled"))
            if (!family.equals("fluid_pipe") && SemanticFields.get(state, key) != null) return "GT正式配置需要流体管能力：" + key;
        SemanticValue connectionFlags = SemanticFields.get(state, "connection_flags");
        if (connectionFlags != null && (connectionFlags.type != SemanticValue.Type.INT || (connectionFlags.bits() & ~192L) != 0)) return "GT管线非方向标志无效";
        SemanticValue work = SemanticFields.get(state, "work_allowed");
        if (work != null && work.type != SemanticValue.Type.BOOLEAN) return "GT工作许可不是BOOLEAN";
        SemanticValue facing = SemanticFields.get(state, "facing");
        if (facing != null && (facing.type != SemanticValue.Type.TEXT || !GregTechMetaState.SIDES.contains(facing.text()))) return "GT朝向不可表达";
        SemanticValue fluids = GregTechMetaResources.resource(state, "fluids");
        String fluidProblem = GregTechMetaResources.fluidsProblem(fluids);
        if (!fluidProblem.isEmpty()) return fluidProblem;
        return sourceProblem(state, profiles, covers);
    }

    public static String sourceProblem(SemanticValue state, club.heiqi.qz_architect.core.content.ContentRegistry<GregTechMetaProfiles.Profile> profiles, GregTechCoverProfiles.Snapshot covers) {
        state = GregTechMetaState.normalize(state, profiles);
        String profileProblem = GregTechMetaProfiles.problem(state, profiles);
        if (!profileProblem.isEmpty()) return profileProblem;
        String coverProblem = GregTechCoverState.problem(state, covers);
        if (!coverProblem.isEmpty()) return coverProblem;
        SemanticValue raw = GregTechCoverState.remainingSource(state, GregTechMetaProfiles.remainingSource(state, profiles), covers);
        if (raw == null) return "";
        if (raw.type != SemanticValue.Type.PROPERTIES) return "GT来源属性不是compound";
        String family = SemanticFields.text(state, "family");
        // 旧 basic 合同省略 family；它的专属字段由原合同完整校验。
        if (family == null) return GregTechMachines.sourceProblem(raw);
        boolean pipe = Arrays.asList("cable", "fluid_pipe", "item_pipe", "frame", "pipe").contains(family);
        java.util.Set<String> allowed = new java.util.HashSet<>(Arrays.asList("id", "x", "y", "z", "mID", "nbtVersion",
            "Inventory", "mColor", "mWorks", "mRedstoneSided", "mStrongRedstone", "gt.covers"));
        if (pipe) {
            allowed.add("mConnections");
            if (family.equals("fluid_pipe")) allowed.addAll(Arrays.asList("mDisableInput", "mLastReceivedFrom", "mFluid"));
            if (family.equals("item_pipe")) allowed.add("mLastReceivedFrom");
        } else if (family.equals("machine")) allowed.addAll(Arrays.asList("mOwnerName", "mOwnerUuid", "mWasShutdown",
            "mStoredEnergy", "mStoredSteam", "mLightValue", "mOtherUpgrades", "mFacing", "mLockUpgrade", "mMuffler",
            "mActive", "mRedstone", "mInputDisabled", "mOutputDisabled", "shutDownReasonID", "shutDownReason"));
        else return "GT来源缺少明确MTE能力族";
        for (String key : raw.propertyValues().keySet())
            if (!allowed.contains(key)) return "GT来源含当前能力族未声明的扩展配置：" + family + "/" + key;
        // 仅已核两种管线认领此运行根，值不作配置解释；陌生root仍先经过上面的所属门禁。
        SemanticValue reduced = family.equals("item_pipe") || family.equals("fluid_pipe") ? SemanticFields.without(raw, "mLastReceivedFrom") : raw;
        if (pipe) for (String key : Arrays.asList("mConnections", "mDisableInput")) {
            SemanticValue value = SemanticFields.get(raw, key);
            if (value == null) continue;
            if (value.type != SemanticValue.Type.BYTE) return "GT管线侧面编码不是BYTE：" + key;
            if (key.equals("mDisableInput") && (value.bits() < 0 || value.bits() > 63))
                return "GT管线侧面编码超出当前能力族范围：" + key;
            reduced = SemanticFields.without(reduced, key);
        }
        return GregTechMachines.sourceProblem(reduced, "machine".equals(family));
    }
}
