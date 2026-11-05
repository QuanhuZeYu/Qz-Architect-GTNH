package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.ContentRegistry;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 配置profile只依赖核心；稳定命名负载直接表达配置，不使用原生位域。 */
public final class GregTechMetaProfiles {
    public static final String CIRCUIT = "gregtech:configuration_circuit", INPUT_BUS = "gregtech:input_bus";
    public interface Profile {
        String validate(SemanticValue values);
        SemanticValue transform(SemanticValue values, SpatialTransform transform);
        /** 局部旋转依赖共同front时，仍由所属profile消费同一原状态。 */
        default SemanticValue transform(SemanticValue values, SpatialTransform transform, SemanticValue state) { return transform(values, transform); }
        Set<String> sourceFields();
        String sourceProblem(SemanticValue source);
        /** 完整调用额外工作区上界，含保留输出；-1表示旧扩展未报价，沿 Core 全局保守额度。 */
        default long maximumInterpretationBytes() { return -1; }
        /** 同一固定profile声明其成品资源；旧配置默认不拥有资源。 */
        default Set<String> resourceKeys() { return Collections.emptySet(); }
        default String resourceProblem(SemanticValue resources) { return ""; }
        default java.util.List<club.heiqi.qz_architect.core.construction.ConstructionData.Material> resourceMaterials(SemanticValue resources) { return Collections.emptyList(); }
    }
    private static final ContentRegistry<Profile> REGISTRY = new ContentRegistry<>("gregtech:configuration_semantics");
    private static final ContentRegistry<Profile> DEFAULTS;
    private static volatile Set<String> PROFILE_NAMES = new LinkedHashSet<>(Arrays.asList(CIRCUIT, INPUT_BUS,
        GregTechAlignmentProfile.ID, GregTechMultiblockProfile.ID, GregTechHatchProfiles.APPEARANCE_ID,
        GregTechHatchProfiles.FLUID_OUTPUT_ID, GregTechHatchProfiles.ITEM_OUTPUT_ID, GregTechHatchProfiles.FLUID_INPUT_ID, GregTechDigitalTankProfile.ID, GregTechDigitalChestProfile.ID, GregTechBufferProfile.ID, GregTechDistributorProfile.ID, GregTechRegulatorProfile.ID, GregTechEnergyModeProfiles.WET_ID, GregTechEnergyModeProfiles.BUFFER_ID, GregTechMultiInputProfile.ID, GregTechCompressedInputProfile.ID, GregTechAutomationFilterProfiles.FILTER_ID, GregTechAutomationFilterProfiles.TYPE_ID, GregTechAutomationFilterProfiles.RECIPE_ID, GregTechDroneProfiles.CENTRE_ID, GregTechDroneProfiles.DOWNLINK_ID));
    static {
        REGISTRY.register(CIRCUIT, "qz:gregtech", null, new Circuit());
        REGISTRY.register(INPUT_BUS, "qz:gregtech", null, new InputBus());
        REGISTRY.register(GregTechAlignmentProfile.ID, "qz:gregtech", null, new GregTechAlignmentProfile());
        REGISTRY.register(GregTechMultiblockProfile.ID, "qz:gregtech", null, new GregTechMultiblockProfile());
        REGISTRY.register(GregTechHatchProfiles.APPEARANCE_ID, "qz:gregtech", null, GregTechHatchProfiles.APPEARANCE);
        REGISTRY.register(GregTechHatchProfiles.FLUID_OUTPUT_ID, "qz:gregtech", null, GregTechHatchProfiles.FLUID_OUTPUT);
        REGISTRY.register(GregTechHatchProfiles.ITEM_OUTPUT_ID, "qz:gregtech", null, GregTechHatchProfiles.ITEM_OUTPUT);
        REGISTRY.register(GregTechHatchProfiles.FLUID_INPUT_ID, "qz:gregtech", null, GregTechHatchProfiles.FLUID_INPUT);
        REGISTRY.register(GregTechBufferProfile.ID, "qz:gregtech", null, GregTechBufferProfile.INSTANCE);
        REGISTRY.register(GregTechDistributorProfile.ID, "qz:gregtech", null, GregTechDistributorProfile.INSTANCE);
        REGISTRY.register(GregTechRegulatorProfile.ID, "qz:gregtech", null, GregTechRegulatorProfile.INSTANCE);
        REGISTRY.register(GregTechCompressedInputProfile.ID, "qz:gregtech", null, GregTechCompressedInputProfile.INSTANCE);
        REGISTRY.register(GregTechMultiInputProfile.ID, "qz:gregtech", null, GregTechMultiInputProfile.INSTANCE);
        REGISTRY.register(GregTechEnergyModeProfiles.WET_ID, "qz:gregtech", null, GregTechEnergyModeProfiles.WET);
        REGISTRY.register(GregTechEnergyModeProfiles.BUFFER_ID, "qz:gregtech", null, GregTechEnergyModeProfiles.BUFFER);
        REGISTRY.register(GregTechAutomationFilterProfiles.FILTER_ID, "qz:gregtech", null, GregTechAutomationFilterProfiles.FILTER);
        REGISTRY.register(GregTechAutomationFilterProfiles.TYPE_ID, "qz:gregtech", null, GregTechAutomationFilterProfiles.TYPE);
        REGISTRY.register(GregTechAutomationFilterProfiles.RECIPE_ID, "qz:gregtech", null, GregTechAutomationFilterProfiles.RECIPE);
        REGISTRY.register(GregTechDigitalChestProfile.ID, "qz:gregtech", null, new GregTechDigitalChestProfile());
        REGISTRY.register(GregTechDigitalTankProfile.ID, "qz:gregtech", null, new GregTechDigitalTankProfile());
        REGISTRY.register(GregTechDroneProfiles.CENTRE_ID, "qz:gregtech", null, GregTechDroneProfiles.CENTRE);
        REGISTRY.register(GregTechDroneProfiles.DOWNLINK_ID, "qz:gregtech", null, GregTechDroneProfiles.DOWNLINK);
        DEFAULTS = REGISTRY.snapshot();
    }
    private GregTechMetaProfiles() {}
    /** 纯注册只消费Core类锁，合法Provider装配期间也不会反向调用Forge。 */
    public static void register(String id, String provider, String replaces, Profile profile) {
        synchronized (club.heiqi.qz_architect.core.content.ContentSemantics.class) {
            ContentRegistry<Profile> next = REGISTRY.snapshot();
            next.register(id, provider, replaces, profile);
            Set<String> names = new LinkedHashSet<>(PROFILE_NAMES);
            names.add(id);
            // 新费用与全部owner在发布前验证，溢出或非法声明保持旧能力有效。
            GregTechMetaSemantics.validateProfileBudget(budget(next, names).maximumBytes());
            REGISTRY.register(id, provider, replaces, profile);
            PROFILE_NAMES = Collections.unmodifiableSet(names);
            GregTechMetaSemantics.profilesChanged(next);
        }
    }
    /** 历史便捷入口使用固定内建语义，正式消费者显式传入所属能力快照。 */
    public static ContentRegistry<Profile> defaults() { return DEFAULTS.snapshot(); }
    public static ContentRegistry<Profile> snapshot() { return REGISTRY.snapshot(); }
    public static long revision() { return REGISTRY.revision(); }

    static GregTechProfileBudget budget(ContentRegistry<Profile> profiles) { return budget(profiles, PROFILE_NAMES); }
    private static GregTechProfileBudget budget(ContentRegistry<Profile> profiles, Set<String> names) {
        resourceOwners(profiles, names);
        GregTechProfileBudget budget = new GregTechProfileBudget();
        for (String name : names) {
            Profile profile = profiles.find(name);
            if (profile != null) budget.include(profile.maximumInterpretationBytes());
        }
        return budget;
    }

    /** 名称目录只增不减且copy-on-write；能力事实只来自传入快照，新目录名在旧快照中为null。 */
    public static java.util.Map<String, Profile> resourceOwners(ContentRegistry<Profile> profiles) { return resourceOwners(profiles, PROFILE_NAMES); }
    private static java.util.Map<String, Profile> resourceOwners(ContentRegistry<Profile> profiles, Set<String> names) {
        java.util.Map<String, Profile> owners = new java.util.LinkedHashMap<>();
        for (String id : names) {
            Profile profile = profiles.find(id); if (profile == null) continue;
            for (String key : profile.resourceKeys()) {
                if (Arrays.asList("fluids", "stored_energy", "stored_steam").contains(key) || owners.put(key, profile) != null)
                    throw new IllegalStateException("GT正式资源owner重复声明：" + key);
            }
        }
        return Collections.unmodifiableMap(owners);
    }
    public static SemanticValue normalize(SemanticValue state) {
        SemanticValue legacy = SemanticFields.get(state, "ghost_circuit");
        if (legacy == null) return GregTechAlignmentProfile.normalize(state);
        SemanticValue profiles = SemanticFields.get(state, "profiles");
        if (profiles != null && profiles.type != SemanticValue.Type.PROPERTIES)
            return SemanticFields.with(state, "semantic_gap", SemanticValue.text("GT配置profiles不是compound"));
        SemanticValue current = SemanticFields.get(profiles, CIRCUIT);
        if (current != null && !current.equals(legacy))
            state = SemanticFields.with(state, "semantic_gap", SemanticValue.text("GT新旧电路配置冲突"));
        if (current == null) profiles = SemanticFields.with(profiles, CIRCUIT, legacy);
        return GregTechAlignmentProfile.normalize(SemanticFields.with(SemanticFields.without(state, "ghost_circuit"), "profiles", profiles));
    }
    public static SemanticValue values(SemanticValue state, String id) { return SemanticFields.get(SemanticFields.get(normalize(state), "profiles"), id); }

    public static String problem(SemanticValue state, ContentRegistry<Profile> snapshot) {
        SemanticValue profiles = SemanticFields.get(state, "profiles");
        if (profiles == null) return "";
        if (profiles.type != SemanticValue.Type.PROPERTIES) return "GT配置profiles不是compound";
        for (String id : profiles.propertyValues().keySet()) {
            Profile profile = snapshot.find(id);
            if (profile == null) return "GT未知配置profile：" + id;
            String problem = profile.validate(SemanticFields.get(profiles, id));
            if (!problem.isEmpty()) return id + ":" + problem;
            problem = profile.sourceProblem(SemanticFields.get(state, "properties"));
            if (!problem.isEmpty()) return id + ":" + problem;
        }
        return "";
    }
    /** 历史直接调用把输入state同时作为来源上下文；MetaState明确分开原始来源与已变换输出。 */
    public static SemanticValue transform(SemanticValue state, SpatialTransform transform, ContentRegistry<Profile> snapshot) {
        return transform(state, transform, snapshot, state);
    }
    public static SemanticValue transform(SemanticValue state, SpatialTransform transform, ContentRegistry<Profile> snapshot, SemanticValue sourceState) {
        SemanticValue values = SemanticFields.get(state, "profiles");
        if (values == null) return state;
        for (String id : values.propertyValues().keySet()) {
            Profile profile = snapshot.find(id);
            if (profile == null) return null;
            SemanticValue next = profile.transform(SemanticFields.get(values, id), transform, sourceState);
            if (next == null) return null;
            values = SemanticFields.with(values, id, next);
        }
        return SemanticFields.with(state, "profiles", values);
    }
    /** 只按本次固定快照及完整原来源判定owner，不把前一个profile删减后的树交给后一个profile校验。 */
    static Set<String> claimedSourceFields(SemanticValue state, ContentRegistry<Profile> snapshot) {
        SemanticValue source = SemanticFields.get(state, "properties"), profiles = SemanticFields.get(state, "profiles");
        if ((source != null && source.type != SemanticValue.Type.PROPERTIES) || profiles == null || profiles.type != SemanticValue.Type.PROPERTIES)
            return Collections.emptySet();
        Set<String> claimed = new LinkedHashSet<>();
        for (String id : profiles.propertyValues().keySet()) {
            Profile profile = snapshot.find(id);
            if (profile == null || !profile.validate(SemanticFields.get(profiles, id)).isEmpty() || !profile.sourceProblem(source).isEmpty()) continue;
            for (String field : profile.sourceFields())
                if (!claimed.add(field)) throw new IllegalStateException("GT profile来源字段重复认领：" + field);
        }
        return claimed;
    }
    public static SemanticValue remainingSource(SemanticValue state, ContentRegistry<Profile> snapshot) {
        SemanticValue source = SemanticFields.get(state, "properties");
        if (source == null || source.type != SemanticValue.Type.PROPERTIES) return source;
        for (String field : claimedSourceFields(state, snapshot)) source = SemanticFields.without(source, field);
        return source;
    }
    public static SemanticValue observation(SemanticValue observed, SemanticValue target) {
        SemanticValue current = SemanticFields.get(observed, "profiles"), wanted = SemanticFields.get(target, "profiles");
        if (wanted == null) return SemanticFields.without(observed, "profiles");
        if (current == null || current.type != SemanticValue.Type.PROPERTIES) return observed;
        java.util.Map<String, SemanticValue> fields = new java.util.TreeMap<>(current.propertyValues());
        fields.keySet().retainAll(wanted.propertyValues().keySet());
        return SemanticFields.with(observed, "profiles", SemanticFields.value(fields));
    }

    private static final class Circuit implements Profile {
        // 内建配置校验只读、变换复用值；已有父固定项及 Core 线性包络覆盖包装。
        @Override public long maximumInterpretationBytes() { return 0; }
        public String validate(SemanticValue value) {
            if (value == null || value.type != SemanticValue.Type.PROPERTIES) return "电路配置不是compound";
            if (value.propertyValues().isEmpty()) return "";
            SemanticValue item = SemanticFields.get(value, "item"), slot = SemanticFields.get(value, "slot");
            return value.propertyValues().size() == 2 && slot != null && slot.type == SemanticValue.Type.INT && slot.bits() >= 0
                && item != null && SemanticFields.text(item, "identity") != null && SemanticFields.integer(item, "count", -1) == 1
                ? "" : "电路配置必须为明确槽位和单件命名物品";
        }
        public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return validate(value).isEmpty() ? value : null; }
        public Set<String> sourceFields() { return Collections.emptySet(); }
        public String sourceProblem(SemanticValue source) { return ""; }
    }
    private static final class InputBus implements Profile {
        @Override public long maximumInterpretationBytes() { return 0; }
        private static final Set<String> SOURCE = GregTechHatchAppearance.withSourceFields("disableSort", "disableFilter", "disableLimited", "recipeMap", "migrationCircuitSlot");
        public String validate(SemanticValue value) {
            if (value == null || value.type != SemanticValue.Type.PROPERTIES || value.propertyValues().size() != 5) return "输入总线配置必须完整声明三个开关、配方表和机壳上下文";
            for (String key : Arrays.asList("sorting_enabled", "filter_enabled", "stack_limit_enabled")) {
                SemanticValue flag = SemanticFields.get(value, key);
                if (flag == null || flag.type != SemanticValue.Type.BOOLEAN) return "输入总线开关不是BOOLEAN：" + key;
            }
            if (SemanticFields.text(value, "recipe_map") == null) return "输入总线缺少命名配方表，空文本表示未绑定";
            SemanticValue appearance = SemanticFields.get(value, "hatch_appearance");
            // InputBus默认捕获仍为旧TEXT，compound仅准入共同命名casing。
            if (appearance != null && appearance.type == SemanticValue.Type.PROPERTIES
                && !GregTechHatchAppearance.CASING.equals(SemanticFields.text(appearance, "context")))
                return "输入总线默认机壳背景必须为TEXT tier_default";
            return GregTechHatchAppearance.validate(appearance);
        }
        public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return validate(value).isEmpty() ? value : null; }
        public Set<String> sourceFields() { return SOURCE; }
        public String sourceProblem(SemanticValue source) {
            if (source == null) return "";
            for (String key : Arrays.asList("disableSort", "disableFilter", "disableLimited")) {
                SemanticValue flag = SemanticFields.get(source, key);
                if (flag != null && (flag.type != SemanticValue.Type.BYTE || flag.bits() < 0 || flag.bits() > 1)) return "输入总线来源布尔无效：" + key;
            }
            SemanticValue migration = SemanticFields.get(source, "migrationCircuitSlot");
            if (migration == null || migration.type != SemanticValue.Type.BYTE || migration.bits() != 1) return "输入总线旧电路槽编码尚未迁移";
            String appearance = GregTechHatchAppearance.sourceProblem(source);
            if (!appearance.isEmpty()) return appearance;
            SemanticValue recipe = SemanticFields.get(source, "recipeMap");
            return recipe == null || recipe.type == SemanticValue.Type.TEXT ? "" : "输入总线来源配方表不是TEXT";
        }
    }
}
