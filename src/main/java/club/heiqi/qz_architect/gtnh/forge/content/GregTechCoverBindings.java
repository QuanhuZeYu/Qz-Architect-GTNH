package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagInt;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.core.content.ContentRegistry;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCoverProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCoverControlProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechFluidTransferCoverProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechVentCoverProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCoverTransportProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCoverState;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 宿主binding与纯profile分别注册；已发布表只持固定Prepared，不在后台探测原生factory。 */
public final class GregTechCoverBindings {
    public interface Binding {
        String implementation();
        Prepared prepare(RegistrationFacts facts) throws IOException;
        /** 仅原生注册发布时观察一次；返回的事实不得持有cover、factory、world或tile。 */
        default RegistrationFacts capture(RegistrationFacts facts, Object observedNative) throws IOException { return facts; }
    }
    public interface Data {
        SemanticValue decode(NBTBase data) throws IOException;
        NBTBase encode(SemanticValue configuration) throws IOException;
    }
    /** 盖板周期在正式层只有tick_interval；所属codec解释原生tra与已校验正文的关系。 */
    interface Timing {
        int interval(int addition, NBTBase body, SemanticValue configuration) throws IOException;
        // body为本次encode新建的正文，可写入该实现自有的原生调度字段。
        int addition(int interval, NBTBase body, SemanticValue configuration) throws IOException;
    }
    /** 所有刷新仅处理载体自身派生状态，不推进tick、触邻格或写机器工作许可。 */
    public interface Hooks {
        default void preflightPrototype(Object prototype) throws IOException {}
        default void preflightCarrier(Object host) throws IOException {}
        default boolean requiresInstanceFacts() { return false; }
        default boolean requiresRestoreSideCheck() { return false; }
        default void preflightObserved(Object cover) throws IOException {}
        /** 正式配置写入前核对实际载体的本地布局；不推进tick或触邻格。 */
        default void preflightConfiguration(Object host, SemanticValue configuration) throws IOException {}
        default void preflightRemoval(Object host) throws IOException { preflightCarrier(host); }
        default void afterApply(Object host) throws IOException {}
        /** 原生正文生效后同步该实例的本地派生缓存；不推进tick、访问邻格或代替正式配置。 */
        default void afterApplyCover(Object host, Object cover, SemanticValue configuration) throws IOException {}
        default boolean requiresAfterReload() { return false; }
        /** 只在实际载体提交后应用有网络副作用的原生正文。 */
        default boolean defersNativeBodyOnCandidate() { return false; }
        default void writeDeferredBody(Object cover, SemanticValue values, boolean reconfigure) throws IOException {
            throw new IOException("盖板未提供延后写入正文的能力");
        }
        /** 同侧同件重载时，保留本地原生Legacy标记。 */
        default boolean retainsBinaryLegacyMarker() { return false; }
        /** 仅已核原生地址注销者声明；回调位于实际主体替换之后，失败沿写后回执返回。 */
        default boolean hasNativeRemoval() { return false; }
        default void afterRemoval(Object host, Object cover) throws IOException {}
    }
    public interface Prepared {
        String implementation();
        // 发布时原生默认实例的最低周期，仅用于核对固定注册事实。
        int minimumTickRate();
        default int decodeInterval(int addition, NBTBase body, SemanticValue configuration) throws IOException {
            return Math.addExact(minimumTickRate(), addition);
        }
        default int encodeAddition(int interval, NBTBase body, SemanticValue configuration) throws IOException {
            return Math.subtractExact(interval, minimumTickRate());
        }
        SemanticValue decode(NBTBase data) throws IOException;
        NBTBase encode(SemanticValue configuration) throws IOException;
        default SemanticValue decodeItem(SemanticValue registeredItem, NBTBase body) throws IOException { return registeredItem; }
        default NBTBase encode(SemanticValue item, SemanticValue configuration) throws IOException {
            if (GregTechCoverContent.material(item).data() != null) throw gap("固定盖板能力不接受带标签的成品");
            return encode(configuration);
        }
        default ItemStack stack(Item nativeItem, SemanticValue item) throws IOException {
            if (GregTechCoverContent.material(item).data() != null) throw gap("固定盖板不能恢复成品标签");
            return new ItemStack(nativeItem, 1, SemanticFields.integer(item, "damage", -1));
        }
        Object create(ItemStack item, ForgeDirection side, Object host) throws IOException;
        void preflightPrototype(Object prototype) throws IOException;
        void preflightCarrier(Object host) throws IOException;
        default boolean requiresInstanceFacts() { return false; }
        default boolean requiresRestoreSideCheck() { return false; }
        default void preflightObserved(Object cover) throws IOException {}
        /** 正式配置写入前核对实际载体的本地布局；不推进tick或触邻格。 */
        default void preflightConfiguration(Object host, SemanticValue configuration) throws IOException {}
        default void preflightRemoval(Object host) throws IOException { preflightCarrier(host); }
        void afterApply(Object host) throws IOException;
        /** 与Hooks同一声明：原生load后同步本地实例缓存，不推进运行行为。 */
        default void afterApplyCover(Object host, Object cover, SemanticValue configuration) throws IOException {}
        default boolean requiresAfterReload() { return false; }
        /** 只在实际载体提交后应用有网络副作用的原生正文。 */
        default boolean defersNativeBodyOnCandidate() { return false; }
        default void writeDeferredBody(Object cover, SemanticValue values, boolean reconfigure) throws IOException {
            throw new IOException("盖板未提供延后写入正文的能力");
        }
        /** 同侧同件重载时，保留本地原生Legacy标记。 */
        default boolean retainsBinaryLegacyMarker() { return false; }
        /** 仅已核原生地址注销者声明；回调位于实际主体替换之后，失败沿写后回执返回。 */
        default boolean hasNativeRemoval() { return false; }
        default void afterRemoval(Object host, Object cover) throws IOException {}
    }
    /** loadComplete唯一工厂探测所得事实；不保留可变cover对象、NBT或world/tile。 */
    public static final class RegistrationFacts {
        public final String implementation;
        public final Class<?> nativeType;
        public final int minimumTickRate, defaultTickRate;
        public final boolean allowsAddition, builtinPlacer;
        public final Object overlay;
        public final Map<String, Integer> constructorIntegers;
        // compose注入同次发布资源；capture只观察原生构造事实。
        final GregTechItemNames itemNames;
        final GregTechFluidFacts fluidFacts;
        RegistrationFacts(Class<?> type, int minimum, int initial, boolean allowsAddition, boolean builtinPlacer, Object overlay) {
            this(type, minimum, initial, allowsAddition, builtinPlacer, overlay, Collections.emptyMap(), null, null);
        }
        private RegistrationFacts(Class<?> type, int minimum, int initial, boolean allowsAddition, boolean builtinPlacer, Object overlay, Map<String, Integer> integers, GregTechItemNames items, GregTechFluidFacts fluids) {
            if (integers.size() > 16) throw new IllegalArgumentException("盖板构造整数事实超过16项");
            Map<String, Integer> copy = new LinkedHashMap<>();
            for (Map.Entry<String, Integer> entry : integers.entrySet()) {
                String key = Objects.requireNonNull(entry.getKey());
                if (key.isEmpty() || key.length() > 64) throw new IllegalArgumentException("盖板构造事实键超过有限命名合同");
                copy.put(key, Objects.requireNonNull(entry.getValue()));
            }
            constructorIntegers = Collections.unmodifiableMap(copy);
            itemNames = items; fluidFacts = fluids;
            this.nativeType = type; this.implementation = type.getName(); this.minimumTickRate = minimum;
            this.defaultTickRate = initial; this.allowsAddition = allowsAddition; this.builtinPlacer = builtinPlacer; this.overlay = overlay;
        }
        RegistrationFacts withResources(GregTechItemNames items, GregTechFluidFacts fluids) {
            return new RegistrationFacts(nativeType, minimumTickRate, defaultTickRate, allowsAddition, builtinPlacer, overlay, constructorIntegers,
                Objects.requireNonNull(items), Objects.requireNonNull(fluids));
        }
        public RegistrationFacts withConstructorIntegers(Map<String, Integer> integers) throws IOException {
            if (integers == null || integers.size() > 16) throw gap("盖板构造整数事实须为至多16项的命名表");
            for (Map.Entry<String, Integer> entry : integers.entrySet())
                if (entry.getKey() == null || entry.getKey().isEmpty() || entry.getKey().length() > 64 || entry.getValue() == null)
                    throw gap("盖板构造事实键值须非空且命名有界");
            return new RegistrationFacts(nativeType, minimumTickRate, defaultTickRate, allowsAddition, builtinPlacer, overlay, integers, itemNames, fluidFacts);
        }
    }
    public static final class Entry {
        public final String profile;
        public final Prepared prepared;
        private Entry(String profile, Prepared prepared) { this.profile = profile; this.prepared = prepared; }
    }
    public static final class Snapshot {
        private final ContentRegistry<Binding> registry;
        private final Map<String, String> implementations;
        private Snapshot(ContentRegistry<Binding> registry, Set<String> names) {
            this.registry = registry.snapshot();
            Map<String, String> classes = new LinkedHashMap<>();
            for (String name : names) {
                String implementation = Objects.requireNonNull(registry.find(name).implementation());
                if (classes.put(implementation, name) != null) throw new IllegalArgumentException("多个盖板binding认领同一确切实现：" + implementation);
            }
            this.implementations = Collections.unmodifiableMap(classes);
        }
        public long revision() { return registry.revision(); }
        public RegistrationFacts capture(RegistrationFacts facts, Object observedNative) throws IOException {
            if (observedNative == null || observedNative.getClass() != facts.nativeType) throw gap("盖板发布观察类型与注册事实不符");
            String profile = implementations.get(facts.implementation);
            if (profile == null) return facts;
            final RegistrationFacts captured;
            try { captured = registry.find(profile).capture(facts, observedNative); }
            catch (IllegalArgumentException | SecurityException invalid) { throw new IOException("盖板所属构造事实不可用：" + profile, invalid); }
            if (captured == null || captured.nativeType != facts.nativeType || !captured.implementation.equals(facts.implementation)
                || captured.minimumTickRate != facts.minimumTickRate || captured.defaultTickRate != facts.defaultTickRate
                || captured.allowsAddition != facts.allowsAddition || captured.builtinPlacer != facts.builtinPlacer || captured.overlay != facts.overlay)
                throw gap("盖板所属capture改变共同注册事实：" + profile);
            return captured;
        }
        public Entry prepare(RegistrationFacts facts) throws IOException {
            String profile = implementations.get(facts.implementation);
            if (profile == null) return null;
            Prepared prepared = registry.find(profile).prepare(facts);
            if (prepared == null) return null;
            if (!facts.implementation.equals(prepared.implementation()) || prepared.minimumTickRate() != facts.minimumTickRate
                || prepared.minimumTickRate() < 0 || prepared.minimumTickRate() > Integer.MAX_VALUE - 1200)
                throw new IllegalArgumentException("盖板Prepared违反已发现的确切实现或调度事实：" + profile);
            return new Entry(profile, prepared);
        }
    }
    private static ContentRegistry<Binding> registry = new ContentRegistry<>("gregtech:cover_host_binding");
    private static Set<String> names = new LinkedHashSet<>();
    private static Function<Snapshot, Runnable> publication;
    private static boolean published;
    private static final Hooks NO_HOOKS = new Hooks() {};
    static {
        // 静态内建装配不获取外部锁、不发回调；动态注册才沿唯一宿主外锁。
        builtin(GregTechCoverProfiles.DECORATIVE, GregTechCoverObservation.fixed(standard("gregtech.common.covers.CoverDecorative", 0, false, new PassageData(), NO_HOOKS),
            "gregtech.common.covers.CoverLegacyData", -1, 0, 4, 0));
        builtin(GregTechCoverProfiles.CRAFTING, GregTechCoverObservation.fixed(standard("gregtech.common.covers.CoverCrafting", 0, true, new EmptyData(), NO_HOOKS),
            "gregtech.common.covers.Cover", 0, 0, 0, 0));
        builtin(GregTechCoverControlProfiles.WORK_CONTROLLER, GregTechControlCoverBindings.workController());
        builtin(GregTechCoverControlProfiles.SHUTTER, GregTechControlCoverBindings.shutter());
        builtin(GregTechCoverControlProfiles.ACTIVITY_DETECTOR, GregTechControlCoverBindings.activityDetector());
        builtin(GregTechCoverControlProfiles.PLAYER_DETECTOR, GregTechControlCoverBindings.playerDetector());
        builtin(GregTechCoverControlProfiles.LIQUID_METER, GregTechControlCoverBindings.liquidMeter());
        builtin(GregTechCoverControlProfiles.ITEM_METER, GregTechControlCoverBindings.itemMeter());
        builtin(GregTechCoverControlProfiles.ENERGY_METER, GregTechControlCoverBindings.energyMeter());
        builtin(GregTechCoverControlProfiles.MAINTENANCE_DETECTOR, GregTechControlCoverBindings.maintenanceDetector());
        builtin(GregTechCoverTransportProfiles.CONVEYOR, GregTechTransportCoverBindings.conveyor());
        builtin(GregTechCoverTransportProfiles.PUMP, GregTechTransportCoverBindings.pump());
        builtin(GregTechCoverTransportProfiles.STEAM_VALVE, GregTechTransportCoverBindings.steamValve());
        builtin(GregTechCoverTransportProfiles.ARM, GregTechTransportCoverBindings.robotArm());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCoverFluidProfiles.LIMITER, GregTechFluidCoverBindings.limiter());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCoverFluidProfiles.OVERFLOW_VALVE, GregTechFluidCoverBindings.overflowValve());
        builtin(GregTechFluidTransferCoverProfiles.DRAIN, GregTechFluidTransferCoverBindings.drain());
        builtin(GregTechFluidTransferCoverProfiles.REGULATOR, GregTechFluidTransferCoverBindings.regulator());
        builtin(GregTechFluidTransferCoverProfiles.STEAM_REGULATOR, GregTechFluidTransferCoverBindings.steamRegulator());
        builtin(GregTechVentCoverProfile.ID, GregTechVentCoverBinding.binding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechSolarCoverProfile.ID, GregTechSolarCoverBinding.binding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechFluidMonitorCoverProfile.ID, GregTechFluidMonitorCoverBinding.binding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechTecTechCoverProfiles.TESLA_COIL, GregTechTecTechCoverBindings.teslaCoil());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechTecTechCoverProfiles.TESLA_COIL_ULTIMATE, GregTechTecTechCoverBindings.teslaCoilUltimate());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechTecTechCoverProfiles.ENDER_FLUID_LINK, GregTechTecTechCoverBindings.enderFluidLink());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechTecTechCoverProfiles.POWER_PASS_UPGRADE, GregTechTecTechCoverBindings.powerPassUpgrade());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechFacadeCoverProfile.ID, GregTechFacadeCoverBinding.binding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechLegacyWirelessCoverProfiles.RECEIVER_EXTERNAL, GregTechLegacyWirelessCoverBinding.receiverExternal());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechLegacyWirelessCoverProfiles.TRANSMITTER_EXTERNAL, GregTechLegacyWirelessCoverBinding.transmitterExternal());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechLegacyWirelessCoverProfiles.TRANSMITTER_INTERNAL, GregTechLegacyWirelessCoverBinding.transmitterInternal());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechWirelessCoverProfiles.RECEIVER_EXTERNAL, GregTechWirelessCoverBindings.receiverExternal());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechWirelessCoverProfiles.RECEIVER_INTERNAL, GregTechWirelessCoverBindings.receiverInternal());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechWirelessCoverProfiles.CONTROLLER, GregTechWirelessCoverBindings.controller());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechWirelessCoverProfiles.ADVANCED_CONTROLLER, GregTechWirelessCoverBindings.advancedController());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDebugEnergyCoverProfile.ID, GregTechDebugEnergyCoverBinding.binding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechWirelessEnergyCoverProfile.ID, GregTechWirelessEnergyCoverBinding.binding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechChestCoverProfile.ID, GregTechChestCoverBinding.binding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetricsCoverProfile.ID, GregTechMetricsCoverBinding.binding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechToggleVisualCoverProfile.ID, GregTechToggleVisualCoverBinding.binding());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechWirelessTransmitterCoverProfiles.EXTERNAL, GregTechWirelessTransmitterCoverBindings.external());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechWirelessTransmitterCoverProfiles.INTERNAL, GregTechWirelessTransmitterCoverBindings.internal());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechWirelessTransmitterCoverProfiles.ACTIVITY, GregTechWirelessTransmitterCoverBindings.activity());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechWirelessTransmitterCoverProfiles.FLUID, GregTechWirelessTransmitterCoverBindings.fluid());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechWirelessTransmitterCoverProfiles.ITEM, GregTechWirelessTransmitterCoverBindings.item());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechWirelessTransmitterCoverProfiles.MAINTENANCE, GregTechWirelessTransmitterCoverBindings.maintenance());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCoverFilterProfiles.ITEM, GregTechFilterCoverBindings.item());
        builtin(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCoverFilterProfiles.FLUID, GregTechFilterCoverBindings.fluid());
    }
    private GregTechCoverBindings() {}
    private static void builtin(String profile, Binding binding) { registry.register(profile, "qz:gregtech", null, binding); names.add(profile); }
    public static Snapshot snapshot() { synchronized (ForgeBlockContent.class) { return new Snapshot(registry, names); } }
    /** 仅宿主绑定变化使用；prepare从固定RegistrationFacts重组并校验owner，提交只重发已准备宿主能力。 */
    public static void coordinatePublication(Function<Snapshot, Runnable> publisher) {
        synchronized (ForgeBlockContent.class) { publication = Objects.requireNonNull(publisher); }
    }
    static void markPublished() { published = true; }
    public static void register(String identity, String provider, String replaces, Binding binding) {
        synchronized (ForgeBlockContent.class) {
            ContentRegistry<Binding> next = registry.snapshot(); next.register(identity, provider, replaces, binding);
            Set<String> nextNames = new LinkedHashSet<>(names); nextNames.add(identity);
            Snapshot candidate = new Snapshot(next, nextNames);
            if (published && publication == null) throw new IllegalStateException("发布后替换盖板宿主binding须先绑定宿主重发入口");
            Runnable commit = publication == null ? null : Objects.requireNonNull(publication.apply(candidate));
            if (commit != null) commit.run();
            registry = next; names = nextNames;
        }
    }
    /** 既有默认间隔等于最低间隔的族沿用此入口。 */
    public static Binding standard(String implementation, int minimum, boolean textureArgument, Data data, Hooks hooks) {
        return standard(implementation, minimum, minimum, textureArgument, data, hooks);
    }
    enum PlacerAdmission { BUILTIN_ONLY, FIXED_REGISTERED }
    /** 共同构造分别核对最低与默认调度；默认增量仍由注册事实和正式tick_interval无损表达。 */
    public static Binding standard(String implementation, int minimum, int initial, boolean textureArgument, Data data, Hooks hooks) {
        return standard(implementation, minimum, initial, textureArgument, PlacerAdmission.BUILTIN_ONLY, data, hooks);
    }
    /** 仅明确核过专用predicate的binding准入固定placer；执行仍重核注册身份及新增许可。 */
    static Binding standard(String implementation, int minimum, int initial, boolean textureArgument, PlacerAdmission placerAdmission, Data data, Hooks hooks) {
        return standard(implementation, minimum, initial, textureArgument, placerAdmission, null, 0, data, hooks);
    }
    /** 包内已核构造规格：固定整数来自同次发布事实，仍沿共同Prepared与安装回证。 */
    static Binding standard(String implementation, int minimum, Field parameter, int value, Data data, Hooks hooks) {
        Objects.requireNonNull(parameter);
        return standard(implementation, minimum, minimum, false, PlacerAdmission.BUILTIN_ONLY, parameter, value, data, hooks);
    }
    private static Binding standard(String implementation, int minimum, int initial, boolean textureArgument, PlacerAdmission placerAdmission,
        Field parameter, int value, Data data, Hooks hooks) {
        return standard(implementation, minimum, initial, true, textureArgument, placerAdmission, parameter, parameter == null ? null : value, data, hooks, null);
    }
    /** 配置拥有原生周期的已核族仍沿共同构造、安装与回读；整数参数可与纹理一起使用。 */
    static Binding configured(String implementation, int minimum, int initial, boolean allowsAddition, boolean textureArgument,
        Field parameter, int value, Data data, Hooks hooks, Timing timing) {
        return standard(implementation, minimum, initial, allowsAddition, textureArgument, PlacerAdmission.BUILTIN_ONLY,
            parameter, parameter == null ? null : value, data, hooks, Objects.requireNonNull(timing));
    }
    /** 构造整数与实例字段形状不同时，所属Hook负责核对构造结果。 */
    static Binding configuredInteger(String implementation, int minimum, int initial, boolean allowsAddition,
        int value, Data data, Hooks hooks, Timing timing) {
        return standard(implementation, minimum, initial, allowsAddition, false, PlacerAdmission.BUILTIN_ONLY,
            null, value, data, hooks, Objects.requireNonNull(timing));
    }
    private static Binding standard(String implementation, int minimum, int initial, boolean allowsAddition, boolean textureArgument,
        PlacerAdmission placerAdmission, Field parameter, Integer value, Data data, Hooks hooks, Timing timing) {
        Objects.requireNonNull(placerAdmission);
        return new Binding() {
            @Override public String implementation() { return implementation; }
            @Override public Prepared prepare(RegistrationFacts facts) throws IOException {
                if (!implementation.equals(facts.implementation) || facts.minimumTickRate != minimum || facts.defaultTickRate != initial
                    || facts.allowsAddition != allowsAddition || placerAdmission == PlacerAdmission.BUILTIN_ONLY && !facts.builtinPlacer) return null;
                try {
                    Class<?> contextType = Class.forName("gregtech.api.covers.CoverContext"), hostType = Class.forName("gregtech.api.interfaces.tileentity.ICoverable");
                    Constructor<?> context = contextType.getConstructor(ItemStack.class, ForgeDirection.class, hostType);
                    Class<?> texture = textureArgument ? Class.forName("gregtech.api.interfaces.ITexture") : null;
                    Constructor<?> constructor = value != null
                        ? textureArgument ? facts.nativeType.getConstructor(contextType, int.class, texture) : facts.nativeType.getConstructor(contextType, int.class)
                        : textureArgument ? facts.nativeType.getConstructor(contextType, texture) : facts.nativeType.getConstructor(contextType);
                    return new NativePrepared(facts, constructor, context, textureArgument, parameter, value, data, hooks, timing);
                } catch (ReflectiveOperationException missing) { throw gap("GT265盖板构造ABI缺席：" + implementation); }
            }
        };
    }
    private static final class NativePrepared implements Prepared {
        private final String implementation;
        private final int minimum;
        private final Constructor<?> constructor, context;
        private final boolean textureArgument;
        private final Object overlay;
        private final Field parameter;
        private final Integer fixedInteger;
        private final Data data;
        private final Hooks hooks;
        private final Timing timing;
        NativePrepared(RegistrationFacts facts, Constructor<?> constructor, Constructor<?> context,
            boolean textureArgument, Field parameter, Integer fixedInteger, Data data, Hooks hooks, Timing timing) {
            this.implementation = facts.implementation; this.minimum = facts.minimumTickRate; this.overlay = facts.overlay;
            this.constructor = constructor; this.context = context;
            this.textureArgument = textureArgument; this.parameter = parameter; this.fixedInteger = fixedInteger; this.data = data; this.hooks = hooks; this.timing = timing;
        }
        @Override public String implementation() { return implementation; }
        @Override public int minimumTickRate() { return minimum; }
        @Override public int decodeInterval(int addition, NBTBase body, SemanticValue configuration) throws IOException {
            return timing == null ? Prepared.super.decodeInterval(addition, body, configuration) : timing.interval(addition, body, configuration);
        }
        @Override public int encodeAddition(int interval, NBTBase body, SemanticValue configuration) throws IOException {
            return timing == null ? Prepared.super.encodeAddition(interval, body, configuration) : timing.addition(interval, body, configuration);
        }
        @Override public SemanticValue decode(NBTBase value) throws IOException { return data.decode(value); }
        @Override public NBTBase encode(SemanticValue configuration) throws IOException { return data.encode(configuration); }
        @Override public Object create(ItemStack item, ForgeDirection side, Object host) throws IOException {
            try {
                Object nativeContext = context.newInstance(item, side, host);
                Object cover = fixedInteger != null
                    ? textureArgument ? constructor.newInstance(nativeContext, fixedInteger, overlay) : constructor.newInstance(nativeContext, fixedInteger)
                    : textureArgument ? constructor.newInstance(nativeContext, overlay) : constructor.newInstance(nativeContext);
                preflightObserved(cover);
                return cover;
            } catch (InvocationTargetException failure) { throw new IOException("已准入盖板构造执行失败：" + implementation, failure.getCause()); }
            catch (ReflectiveOperationException failure) { throw new IOException("已准入盖板构造失败：" + implementation, failure); }
        }
        @Override public void preflightPrototype(Object prototype) throws IOException { hooks.preflightPrototype(prototype); }
        @Override public void preflightCarrier(Object host) throws IOException { hooks.preflightCarrier(host); }
        @Override public boolean requiresInstanceFacts() { return parameter != null && timing != null || hooks.requiresInstanceFacts(); }
        @Override public boolean requiresRestoreSideCheck() { return hooks.requiresRestoreSideCheck(); }
        @Override public void preflightObserved(Object cover) throws IOException {
            if (cover == null || cover.getClass() != constructor.getDeclaringClass()
                || parameter != null && !fixedInteger.equals(read(parameter, cover)))
                throw gap("盖板实例偏离固定类型或构造整数");
            hooks.preflightObserved(cover);
        }
        @Override public void preflightConfiguration(Object host, SemanticValue configuration) throws IOException { hooks.preflightConfiguration(host, configuration); }
        @Override public void preflightRemoval(Object host) throws IOException { hooks.preflightRemoval(host); }
        @Override public void afterApply(Object host) throws IOException { hooks.afterApply(host); }
        @Override public void afterApplyCover(Object host, Object cover, SemanticValue configuration) throws IOException { hooks.afterApplyCover(host, cover, configuration); }
        @Override public boolean requiresAfterReload() { return hooks.requiresAfterReload(); }
        @Override public boolean retainsBinaryLegacyMarker() { return hooks.retainsBinaryLegacyMarker(); }
        @Override public boolean defersNativeBodyOnCandidate() { return hooks.defersNativeBodyOnCandidate(); }
        @Override public void writeDeferredBody(Object cover, SemanticValue values, boolean reconfigure) throws IOException { hooks.writeDeferredBody(cover, values, reconfigure); }
        @Override public boolean hasNativeRemoval() { return hooks.hasNativeRemoval(); }
        @Override public void afterRemoval(Object host, Object cover) throws IOException { hooks.afterRemoval(host, cover); }
    }
    private static final class PassageData implements Data {
        private static final String[] FIELDS = { "redstone", "energy", "fluids", "items" };
        @Override public SemanticValue decode(NBTBase data) throws IOException {
            if (!(data instanceof NBTTagInt)) throw gap("装饰盖板来源配置需要INT");
            int flags = ((NBTTagInt) data).func_150287_d();
            if (flags < 0 || flags > 15) throw gap("装饰盖板包含四项通行以外的行为位");
            SemanticValue result = SemanticValue.properties();
            for (int i = 0; i < FIELDS.length; i++) result = SemanticFields.with(result, FIELDS[i], SemanticValue.bool((flags & (1 << i)) != 0));
            return result;
        }
        @Override public NBTBase encode(SemanticValue values) throws IOException {
            if (!GregTechCoverState.only(values, FIELDS) || values.propertyValues().size() != 4) throw gap("装饰盖板配置超出原生四项通行范围");
            int flags = 0;
            for (int i = 0; i < FIELDS.length; i++) {
                SemanticValue value = SemanticFields.get(values, FIELDS[i]);
                if (value == null || value.type != SemanticValue.Type.BOOLEAN) throw gap("原生通行配置需要BOOLEAN");
                if (value.bits() != 0) flags |= 1 << i;
            }
            return new NBTTagInt(flags);
        }
    }
    private static final class EmptyData implements Data {
        @Override public SemanticValue decode(NBTBase data) throws IOException {
            if (!(data instanceof NBTTagCompound) || !((NBTTagCompound) data).hasNoTags()) throw gap("工作台盖板来源含未知配置");
            return SemanticValue.properties();
        }
        @Override public NBTBase encode(SemanticValue values) throws IOException {
            if (values == null || values.type != SemanticValue.Type.PROPERTIES || !values.propertyValues().isEmpty()) throw gap("盖板配置缺少原生无损编码");
            return new NBTTagCompound();
        }
    }
    private static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
