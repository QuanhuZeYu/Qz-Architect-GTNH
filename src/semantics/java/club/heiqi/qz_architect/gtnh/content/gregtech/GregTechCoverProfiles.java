package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import club.heiqi.qz_architect.core.content.ContentSemantics;
import club.heiqi.qz_architect.core.content.ContentRegistry;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 命名配置族解释盖板行为；旧作业只消费显式Snapshot，不读后续注册。 */
public final class GregTechCoverProfiles {
    public static final String DECORATIVE = "gregtech:decorative_passage", CRAFTING = "gregtech:crafting";
    public interface Profile {
        String problem(SemanticValue configuration);
        /** 通用物品校验之后补充所属配置族的成品资格。 */
        default String itemProblem(SemanticValue item) { return ""; }
        /** 配置自身合法后，核对其所在世界侧面；旋镜也消费同一资格。 */
        default String placementProblem(String side, SemanticValue configuration) { return ""; }
        SemanticValue transform(SemanticValue configuration, SpatialTransform transform);
        /** 完整调用额外工作区上界，含保留输出；-1表示旧扩展未报价，沿 Core 全局保守额度。 */
        default long maximumInterpretationBytes() { return -1; }
    }
    /** prepare只构造纯能力并校验全部owner；返回的提交仅发布已准备的纯注册，不进入Forge。 */
    public interface Dependent {
        Runnable prepare(Snapshot next);
    }
    public static final class Snapshot {
        private final ContentRegistry<Profile> profiles;
        private final GregTechProfileBudget budget;
        private Snapshot(ContentRegistry<Profile> profiles) { this(profiles, PROFILE_NAMES); }
        private Snapshot(ContentRegistry<Profile> profiles, Set<String> names) {
            this.profiles = profiles.snapshot();
            budget = new GregTechProfileBudget();
            for (String name : names) {
                Profile profile = this.profiles.find(name);
                if (profile != null) budget.includeCover(profile.maximumInterpretationBytes());
            }
        }
        GregTechProfileBudget budget() { return budget; }
        public Profile find(String identity) { return profiles.find(identity); }
        public long revision() { return profiles.revision(); }
    }
    private static ContentRegistry<Profile> registry = new ContentRegistry<>("gregtech:cover_configuration");
    private static final Set<String> PROFILE_NAMES = new LinkedHashSet<>();
    private static final Snapshot DEFAULTS;
    private static final ContentRegistry<Dependent> DEPENDENTS = new ContentRegistry<>("gregtech:cover_dependents");
    private static final Set<String> DEPENDENT_NAMES = new LinkedHashSet<>();
    private static Consumer<Snapshot> changeListener;
    static {
        builtin(DECORATIVE, new Passage());
        builtin(CRAFTING, new Empty());
        builtin(GregTechCoverControlProfiles.WORK_CONTROLLER, GregTechCoverControlProfiles.workController());
        builtin(GregTechCoverControlProfiles.SHUTTER, GregTechCoverControlProfiles.shutter());
        builtin(GregTechCoverControlProfiles.ACTIVITY_DETECTOR, GregTechCoverControlProfiles.activityDetector());
        builtin(GregTechCoverControlProfiles.PLAYER_DETECTOR, GregTechCoverControlProfiles.playerDetector());
        builtin(GregTechCoverControlProfiles.LIQUID_METER, GregTechCoverControlProfiles.liquidMeter());
        builtin(GregTechCoverControlProfiles.ITEM_METER, GregTechCoverControlProfiles.itemMeter());
        builtin(GregTechCoverControlProfiles.ENERGY_METER, GregTechCoverControlProfiles.energyMeter());
        builtin(GregTechCoverControlProfiles.MAINTENANCE_DETECTOR, GregTechCoverControlProfiles.maintenanceDetector());
        builtin(GregTechCoverTransportProfiles.CONVEYOR, GregTechCoverTransportProfiles.transport());
        Profile pump = GregTechCoverTransportProfiles.transport();
        builtin(GregTechCoverTransportProfiles.PUMP, pump);
        // 蒸汽阀的通流能力由原生类型决定；保存配置与Pump共用同一策略解释。
        builtin(GregTechCoverTransportProfiles.STEAM_VALVE, pump);
        builtin(GregTechCoverTransportProfiles.ARM, GregTechCoverTransportProfiles.robotArm());
        builtin(GregTechCoverFluidProfiles.LIMITER, GregTechCoverFluidProfiles.limiter());
        builtin(GregTechCoverFluidProfiles.OVERFLOW_VALVE, GregTechCoverFluidProfiles.overflowValve());
        builtin(GregTechFluidTransferCoverProfiles.DRAIN, GregTechFluidTransferCoverProfiles.drain());
        Profile regulator = GregTechFluidTransferCoverProfiles.regulator();
        builtin(GregTechFluidTransferCoverProfiles.REGULATOR, regulator);
        builtin(GregTechFluidTransferCoverProfiles.STEAM_REGULATOR, regulator);
        builtin(GregTechVentCoverProfile.ID, GregTechVentCoverProfile.profile());
        builtin(GregTechSolarCoverProfile.ID, GregTechSolarCoverProfile.profile());
        builtin(GregTechFluidMonitorCoverProfile.ID, GregTechFluidMonitorCoverProfile.profile());
        builtin(GregTechTecTechCoverProfiles.TESLA_COIL, GregTechTecTechCoverProfiles.teslaCoil());
        builtin(GregTechTecTechCoverProfiles.TESLA_COIL_ULTIMATE, GregTechTecTechCoverProfiles.teslaCoilUltimate());
        builtin(GregTechTecTechCoverProfiles.ENDER_FLUID_LINK, GregTechTecTechCoverProfiles.enderFluidLink());
        builtin(GregTechTecTechCoverProfiles.POWER_PASS_UPGRADE, GregTechTecTechCoverProfiles.powerPassUpgrade());
        builtin(GregTechFacadeCoverProfile.ID, GregTechFacadeCoverProfile.profile());
        builtin(GregTechLegacyWirelessCoverProfiles.RECEIVER_EXTERNAL, GregTechLegacyWirelessCoverProfiles.profile());
        builtin(GregTechLegacyWirelessCoverProfiles.TRANSMITTER_EXTERNAL, GregTechLegacyWirelessCoverProfiles.profile());
        builtin(GregTechLegacyWirelessCoverProfiles.TRANSMITTER_INTERNAL, GregTechLegacyWirelessCoverProfiles.profile());
        builtin(GregTechWirelessCoverProfiles.RECEIVER_EXTERNAL, GregTechWirelessCoverProfiles.receiver());
        builtin(GregTechWirelessCoverProfiles.RECEIVER_INTERNAL, GregTechWirelessCoverProfiles.receiver());
        builtin(GregTechWirelessCoverProfiles.CONTROLLER, GregTechWirelessCoverProfiles.controller());
        builtin(GregTechWirelessCoverProfiles.ADVANCED_CONTROLLER, GregTechWirelessCoverProfiles.controller());
        builtin(GregTechDebugEnergyCoverProfile.ID, GregTechDebugEnergyCoverProfile.profile());
        builtin(GregTechWirelessEnergyCoverProfile.ID, GregTechWirelessEnergyCoverProfile.profile());
        builtin(GregTechChestCoverProfile.ID, GregTechChestCoverProfile.profile());
        builtin(GregTechMetricsCoverProfile.ID, GregTechMetricsCoverProfile.profile());
        builtin(GregTechToggleVisualCoverProfile.ID, GregTechToggleVisualCoverProfile.profile());
        builtin(GregTechWirelessTransmitterCoverProfiles.EXTERNAL, GregTechWirelessTransmitterCoverProfiles.transmitter());
        builtin(GregTechWirelessTransmitterCoverProfiles.INTERNAL, GregTechWirelessTransmitterCoverProfiles.transmitter());
        builtin(GregTechWirelessTransmitterCoverProfiles.ACTIVITY, GregTechWirelessTransmitterCoverProfiles.activity());
        builtin(GregTechWirelessTransmitterCoverProfiles.FLUID, GregTechWirelessTransmitterCoverProfiles.fluid());
        builtin(GregTechWirelessTransmitterCoverProfiles.ITEM, GregTechWirelessTransmitterCoverProfiles.item());
        builtin(GregTechWirelessTransmitterCoverProfiles.MAINTENANCE, GregTechWirelessTransmitterCoverProfiles.maintenance());
        builtin(GregTechCoverFilterProfiles.ITEM, GregTechCoverFilterProfiles.item());
        builtin(GregTechCoverFilterProfiles.FLUID, GregTechCoverFilterProfiles.fluid());
        // 类初始化直接冻结内建配置，避免便捷默认入口与Core持锁安装形成锁环。
        DEFAULTS = new Snapshot(registry);
    }
    private GregTechCoverProfiles() {}
    private static void builtin(String identity, Profile profile) {
        registry.register(identity, "qz:gregtech", null, profile);
        PROFILE_NAMES.add(identity);
    }
    public static Snapshot defaults() { return DEFAULTS; }
    public static Snapshot snapshot() { synchronized (ContentSemantics.class) { return new Snapshot(registry); } }
    public static void registerDependent(String identity, String provider, String replaces, Dependent dependent) {
        synchronized (ContentSemantics.class) {
            DEPENDENTS.register(identity, provider, replaces, dependent);
            DEPENDENT_NAMES.add(identity);
        }
    }
    /** 兼容单个提交后通知；监听器抛错时注册已完成，异常向调用方传播，不回滚已发布状态。
     * 核心发布者使用named dependent，在prepare冻结全部能力，提交只执行已准备纯注册。 */
    public static void onChange(Consumer<Snapshot> listener) {
        Objects.requireNonNull(listener);
        synchronized (ContentSemantics.class) {
            changeListener = listener;
        }
    }
    public static void register(String identity, String provider, String replaces, Profile profile) {
        Snapshot committed;
        Consumer<Snapshot> listener;
        synchronized (ContentSemantics.class) {
            ContentRegistry<Profile> next = registry.snapshot();
            next.register(identity, provider, replaces, profile);
            Set<String> profileNames = new LinkedHashSet<>(PROFILE_NAMES);
            profileNames.add(identity);
            Snapshot candidate = new Snapshot(next, profileNames);
            ContentRegistry<Dependent> fixedDependents = DEPENDENTS.snapshot();
            List<String> names = new ArrayList<>(DEPENDENT_NAMES);
            List<Runnable> commits = new ArrayList<>(names.size());
            // 全部准备通过后才发布；预期owner冲突必须在prepare抛出，此时cap与profile均未变。
            for (String name : names) {
                Runnable commit = fixedDependents.find(name).prepare(candidate);
                if (commit != null) commits.add(commit);
            }
            for (Runnable commit : commits) commit.run();
            registry = next;
            PROFILE_NAMES.add(identity);
            committed = candidate;
            listener = changeListener;
        }
        // 外部回调只观察一致提交；不能参与核心commit，也不在Core锁内调用。
        if (listener != null) listener.accept(committed);
    }
    private static final class Empty implements Profile {
        // 校验只读；变换复用配置，父能力原有固定工作区已覆盖常量包装。
        @Override public long maximumInterpretationBytes() { return 0; }
        @Override public String problem(SemanticValue values) {
            return values != null && values.type == SemanticValue.Type.PROPERTIES && values.propertyValues().isEmpty()
                ? "" : "工作台盖板配置必须为空properties";
        }
        @Override public SemanticValue transform(SemanticValue values, SpatialTransform transform) { return values; }
    }
    private static final class Passage implements Profile {
        @Override public long maximumInterpretationBytes() { return 0; }
        @Override public String problem(SemanticValue values) {
            if (values == null || values.type != SemanticValue.Type.PROPERTIES || values.propertyValues().size() != 4)
                return "装饰盖板需要四项通行配置";
            for (String field : new String[] { "redstone", "energy", "fluids", "items" }) {
                SemanticValue value = values.propertyValues().get(field);
                if (value == null || value.type != SemanticValue.Type.BOOLEAN) return "盖板通行配置需要BOOLEAN：" + field;
            }
            return "";
        }
        @Override public SemanticValue transform(SemanticValue values, SpatialTransform transform) { return values; }
    }
}
