package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.ContentSemantics;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.instance.InstanceFacts;
import club.heiqi.qz_architect.core.space.SpatialState;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 无 GT/Minecraft 仍可解释、变换和列出命名原型材料。 */
public final class GregTechMetaSemantics implements ContentSemantics.Capability {
    private final club.heiqi.qz_architect.core.content.ContentRegistry<GregTechMetaProfiles.Profile> profiles;
    private static final GregTechCoverProfiles.Snapshot DEFAULT_COVERS = GregTechCoverProfiles.defaults();
    private final GregTechCoverProfiles.Snapshot covers;
    private final GregTechProfileBudget profileBudget, unconditionalBudget;
    private final GregTechMetaResources.Owners resourceOwners;
    private static volatile GregTechMetaSemantics published;
    private GregTechMetaSemantics(club.heiqi.qz_architect.core.content.ContentRegistry<GregTechMetaProfiles.Profile> profiles, GregTechCoverProfiles.Snapshot covers) {
        this.profiles = profiles.snapshot();
        this.covers = covers;
        this.profileBudget = GregTechMetaProfiles.budget(this.profiles);
        this.unconditionalBudget = GregTechMetaProfiles.unconditionalBudget(this.profiles);
        this.resourceOwners = new GregTechMetaResources.Owners(this.profiles);
        maximumInterpretationBytes();
    }

    @Override public SemanticValue projectConnections(ContentRecord record, InstanceFacts instance) {
        return GregTechChannel.project(record, instance, covers);
    }

    @Override public SemanticValue constructionState(ContentSemantics context, String identity, SemanticValue state,
        club.heiqi.qz_architect.core.construction.ConstructionConfig.InitialContents contents) throws java.io.IOException {
        // 错型主体保留给正式解释报告单项问题，不能在初装投影中重建成合法容器。
        if (state.type != SemanticValue.Type.PROPERTIES) return state;
        return GregTechInitialContents.project(state, profiles, resourceOwners, contents);
    }

    @Override public long maximumInterpretationBytes() {
        return Math.addExact(Math.addExact(ContentSemantics.Capability.super.maximumInterpretationBytes(), GregTechMetaState.MACHINE_CONFIGURATION_WORKSPACE_BYTES),
            Math.addExact(profileBudget.maximumBytes(), covers.budget().maximumBytes()));
    }

    // 保留固定快照的全部已报价上界；仅当前记录可达的未报价回调需要 Core 全局兜底。
    // 报价阶段只读字段与能力声明，不能先调用 normalize/validate/transform 再申请其费用。
    @Override public long interpretationWorkspaceBytes(ContentSemantics context, ContentRecord record) {
        // 错型主体只返回本能力的单项问题，不调用配置、资源或盖板扩展，无需整快照回退。
        if (record.value.type != SemanticValue.Type.PROPERTIES) return maximumInterpretationBytes();
        if (profileBudget.fullyQuoted() && covers.budget().fullyQuoted()) return maximumInterpretationBytes();
        // 纯资源缺席的记录保持原固定快路；显式资源或错误配置值仍进入完整逐项报价。
        if (unconditionalBudget.fullyQuoted() && covers.budget().fullyQuoted() && !resourceOnlyReached(record.value))
            return maximumInterpretationBytes();
        SemanticValue state = record.value;
        // 逐项查询可达回调是否已报价；固定快照已经持有数值上界，继续查询以保留全部回调。
        GregTechProfileBudget variable = new GregTechProfileBudget();
        SemanticValue configured = SemanticFields.get(state, "profiles");
        boolean quoted = configured == null || configured.type == SemanticValue.Type.PROPERTIES;
        // 坏配置仍可能进入资源材料回调；继续收集所属费用，不能提前丢回全局额度。
        if (configured != null && configured.type == SemanticValue.Type.PROPERTIES)
            for (String id : configured.propertyValues().keySet()) quoted &= profileQuoted(profiles.find(id), state, variable);
        // 旧输入可在正规化中新增正式配置；始终执行的资源 owner 初装策略也属于完整调用。
        if (SemanticFields.get(state, "ghost_circuit") != null) quoted &= profileQuoted(profiles.find(GregTechMetaProfiles.CIRCUIT), state, variable);
        if ("fluid_pipe".equals(SemanticFields.text(state, "family"))) quoted &= profileQuoted(profiles.find(GregTechFluidPipeProfile.ID), state, variable);
        SemanticValue raw = SemanticFields.get(state, "properties");
        if (SemanticFields.get(configured, GregTechBaseFacingProfile.ID) != null) quoted &= profileQuoted(profiles.find(GregTechBaseFacingProfile.ID), state, variable);
        else if (SemanticFields.get(raw, "eRotation") != null || SemanticFields.get(raw, "eFlip") != null
            || SemanticFields.get(configured, GregTechMultiblockProfile.ID) != null) quoted &= profileQuoted(profiles.find(GregTechAlignmentProfile.ID), state, variable);
        SemanticValue observations = SemanticFields.get(raw, "qz:observations");
        if (SemanticFields.get(observations, GregTechHatchProfiles.APPEARANCE_ID) != null
            || SemanticFields.get(SemanticFields.get(configured, GregTechMetaProfiles.INPUT_BUS), "hatch_appearance") != null)
            quoted &= profileQuoted(profiles.find(GregTechHatchProfiles.APPEARANCE_ID), state, variable);
        for (GregTechMetaProfiles.Profile owner : resourceOwners.profiles)
            if (resourceOwners.reachable(owner, state)) quoted &= profileQuoted(owner, state, variable);
        SemanticValue attachments = SemanticFields.get(state, "covers");
        if (attachments != null && attachments.type == SemanticValue.Type.PROPERTIES) {
            for (SemanticValue cover : attachments.propertyValues().values()) {
                GregTechCoverProfiles.Profile profile = covers.find(SemanticFields.text(cover, "profile"));
                if (profile != null) quoted &= profile.maximumInterpretationBytes() >= 0;
            }
        }
        // 未知扩展仍保留整快照回退，已知资源副本另外收费，避免被回退分支吞掉。
        return Math.addExact(quoted ? maximumInterpretationBytes() : context.maximumInterpretationBytes(), variable.maximumBytes());
    }

    private boolean resourceOnlyReached(SemanticValue state) {
        for (GregTechMetaProfiles.Profile owner : resourceOwners.profiles)
            if (owner instanceof ResourceOnlyProfile && resourceOwners.reachable(owner, state)) return true;
        SemanticValue configured = SemanticFields.get(state, "profiles");
        if (configured != null && configured.type == SemanticValue.Type.PROPERTIES)
            for (String id : configured.propertyValues().keySet()) if (profiles.find(id) instanceof ResourceOnlyProfile) return true;
        return false;
    }
    private boolean profileQuoted(GregTechMetaProfiles.Profile profile, SemanticValue state, GregTechProfileBudget variable) {
        if (profile == null || profile.maximumInterpretationBytes() >= 0) return true;
        if (!(profile instanceof RecordWorkspaceProfile)) return false;
        long bytes = ((RecordWorkspaceProfile) profile).interpretationWorkspaceBytes(state);
        variable.include(bytes);
        return bytes >= 0;
    }

    /** 在既有 GtnhContentSemantics.install 之后安装；显式接管旧 basic 合同。 */
    public static void install() {
        synchronized (ContentSemantics.class) {
            if (published == null) {
                publish(GregTechMetaProfiles.snapshot(), GregTechCoverProfiles.snapshot());
                GregTechCoverProfiles.registerDependent("gregtech:meta_covers", "qz:gregtech-meta", null, next -> {
                    validatePublication();
                    GregTechMetaSemantics prepared = new GregTechMetaSemantics(published.profiles, next);
                    return () -> publish(prepared);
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
        publish(new GregTechMetaSemantics(profiles, covers));
    }
    private static void publish(GregTechMetaSemantics value) {
        boolean first = published == null;
        ContentSemantics.register(GregTechContracts.BASIC_MACHINE, "qz:gregtech-meta", first ? "qz:gregtech" : "qz:gregtech-meta", value);
        ContentSemantics.register(GregTechContracts.META_TILE, "qz:gregtech-meta", first ? null : "qz:gregtech-meta", value);
        ContentSemantics.register(GregTechContracts.META_PIPE, "qz:gregtech-meta", first ? null : "qz:gregtech-meta", value);
        published = value;
    }

    public static boolean supports(String identity) {
        return Arrays.asList(GregTechContracts.BASIC_MACHINE, GregTechContracts.META_TILE, GregTechContracts.META_PIPE).contains(identity);
    }

    @Override public SemanticValue transform(String identity, SemanticValue state, SpatialTransform transform) {
        // 不给坏主体添加姿态字段；保留原值及解释阶段的问题。
        if (state.type != SemanticValue.Type.PROPERTIES) return state;
        return GregTechMetaState.transform(state, transform, profiles, covers);
    }

    @Override
    public SemanticValue fitOrientation(ContentSemantics context, String identity, SemanticValue source,
        SpatialTransform transform, SemanticValue exact) {
        if (!GregTechContracts.BASIC_MACHINE.equals(identity) || exact == null) {
            return null;
        }
        String target = SemanticFields.text(exact, "main_facing");
        if (!"up".equals(target) && !"down".equals(target)) {
            return null;
        }
        String main = SemanticFields.text(source, "main_facing");
        if (!GregTechBaseFacingProfile.DIRECTIONS.contains(main) || main.equals(SemanticFields.text(source, "facing"))
            || SemanticFields.get(source, "semantic_gap") != null || SemanticFields.get(source, "material_gap") != null
            || (SemanticFields.get(source, "semantic_complete") != null && !SemanticFields.flag(source, "semantic_complete"))) {
            return null;
        }
        if (!GregTechMachines.problem(new GregTechMetaState.Checks(source, profiles, covers, resourceOwners)).isEmpty()) {
            return null;
        }
        // 输出、盖板和红石保留精确六面。主面转平后若撞上输出，沿同一水平轴反向。
        String upright = SpatialState.direction(main, transform.uprightOrientation());
        if (upright.equals(SemanticFields.text(exact, "facing"))) {
            int side = GregTechMetaState.SIDES.indexOf(upright);
            upright = GregTechMetaState.SIDES.get(side ^ 1);
        }
        return SemanticFields.with(exact, "main_facing", SemanticValue.text(upright));
    }

    @Override public Interpretation interpret(ContentRecord record) {
        if (record.value.type != SemanticValue.Type.PROPERTIES)
            return new Interpretation(record.contract, record.value, false, Collections.emptyList(),
                Collections.emptyList(), "", null, false, "GT状态不是属性容器：" + record.value.type,
                record.value, new int[] {1, 2, 3}, Collections.emptyList(), SemanticValue.properties(), false);
        GregTechMetaState.Checks checks = new GregTechMetaState.Checks(record.value, profiles, covers, resourceOwners);
        SemanticValue state = checks.state;
        String problem = GregTechContracts.BASIC_MACHINE.equals(record.contract) ? GregTechMachines.problem(checks) : problem(checks);
        String gap = SemanticFields.text(state, "semantic_gap");
        if (gap != null) problem = gap;
        String machine = SemanticFields.text(state, "machine");
        java.util.List<Material> materials = new java.util.ArrayList<>();
        if (machine != null) materials.add(new Material("gregtech:machine/" + machine, 0, 1));
        SemanticValue attachments = SemanticFields.get(state, "covers");
        if (checks.coverProblem().isEmpty() && attachments != null)
            for (SemanticValue cover : attachments.propertyValues().values()) {
                SemanticValue item = SemanticFields.get(cover, "item");
                materials.add(new Material(SemanticFields.text(item, "identity"), SemanticFields.integer(item, "damage", 0), 1));
            }
        try {
            materials.addAll(GregTechFluidMaterials.materialsNormalized(state));
            materials.addAll(GregTechEnergyMaterials.materialsNormalized(state));
            materials.addAll(GregTechMetaResources.materialsNormalized(state, resourceOwners));
        }
        catch (java.io.IOException invalid) { if (problem.isEmpty()) problem = invalid.getMessage(); }
        return new Interpretation(record.contract, state, true,
            materials,
            Collections.emptyList(), "", null, false, problem, state, new int[] {1, 2, 3}, Collections.emptyList(),
            SemanticValue.properties(), gap == null && checks.coverProblem().isEmpty() && checks.profileProblem().isEmpty());
    }

    public static String problem(SemanticValue state, club.heiqi.qz_architect.core.content.ContentRegistry<GregTechMetaProfiles.Profile> profiles, GregTechCoverProfiles.Snapshot covers) {
        return problem(new GregTechMetaState.Checks(state, profiles, covers));
    }

    private static String problem(GregTechMetaState.Checks checks) {
        SemanticValue state = checks.state;
        String name = SemanticFields.text(state, "machine");
        if (name == null || name.isEmpty()) return "GT缺少命名MTE原型身份";
        for (String key : state.propertyValues().keySet())
            if (!Arrays.asList("machine", "family", "machine_input_disabled", "machine_output_disabled", "machine_muffled", "facing", "work_allowed", "color", "redstone_outputs", "strong_redstone", "connections", "connection_flags", "input_disabled", "inventory", "resources", "profiles", "covers", "properties", "block_entity", "semantic_complete", "semantic_gap", "source").contains(key)) return "GT含未声明的正式扩展配置：" + key;
        String common = checks.commonProblem();
        if (!common.isEmpty()) return common;
        String family = SemanticFields.text(state, "family");
        if (!Arrays.asList("machine", "pipe", "fluid_pipe", "item_pipe", "cable", "frame").contains(family)) return "GT缺少明确MTE能力族";
        boolean pipe = !family.equals("machine");
        for (String key : Arrays.asList("connections", "connection_flags", "input_disabled"))
            if (!pipe && SemanticFields.get(state, key) != null) return "GT正式配置超出当前能力族：" + family + "/" + key;
        if (pipe && SemanticFields.get(state, "facing") != null) return "GT管线不支持主体朝向";
        for (String key : Arrays.asList("stored_energy", "stored_steam"))
            if (pipe && SemanticFields.get(SemanticFields.get(state, "resources"), key) != null) return "GT正式资源超出当前能力族：" + family + "/" + key;
        for (String key : Arrays.asList("input_disabled"))
            if (!family.equals("fluid_pipe") && SemanticFields.get(state, key) != null) return "GT正式配置需要流体管能力：" + key;
        SemanticValue connectionFlags = SemanticFields.get(state, "connection_flags");
        if (connectionFlags != null && (connectionFlags.type != SemanticValue.Type.INT || (connectionFlags.bits() & ~192L) != 0)) return "GT管线非方向标志无效";
        SemanticValue work = SemanticFields.get(state, "work_allowed");
        if (work != null && work.type != SemanticValue.Type.BOOLEAN) return "GT工作许可不是BOOLEAN";
        SemanticValue facing = SemanticFields.get(state, "facing");
        if (facing != null && (facing.type != SemanticValue.Type.TEXT || !GregTechMetaState.SIDES.contains(facing.text()))) return "GT朝向不可表达";
        // 旧记录的 properties 可能含更早版本捕获的运行根；它们不属于目标语义，按有界边界忽略，不回放也不猜测。
        return "";
    }
}
