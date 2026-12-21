package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.ChunkPosition;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.util.ForgeDirection;
import cpw.mods.fml.common.event.FMLModIdMappingEvent;
import club.heiqi.qz_architect.gtnh.forge.ContentMod;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.capture.CaptureRequest;
import club.heiqi.qz_architect.core.instance.InstanceFacts;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechChannel;
import club.heiqi.qz_architect.platform.forge.ForgeCaptureSource;
import club.heiqi.qz_architect.core.material.MaterialDemand;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCoverProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCoverControlProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechSolarCoverProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCoverState;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeInventoryMaterialItems;

/** GT准入仅在loadComplete探测一次；后台新捕获解析保存数据，不调用工厂或接触世界。 */
public final class GregTechCoverContent {
    private static final String REGISTRY = "gregtech.api.covers.CoverRegistry", COVER = "gregtech.common.covers.Cover", HOST = "gregtech.api.interfaces.tileentity.ICoverable";
    private static long revision;
    private static volatile long mappingGeneration;
    private static Snapshot eventSnapshot;
    private static java.util.function.Consumer<Snapshot> publication;
    private GregTechCoverContent() {}
    public static final class Snapshot implements ForgeCaptureSource.ConnectionFactory, ForgeBlockContent.ConnectionDomain {
        public final GregTechCoverProfiles.Snapshot profiles;
        public final long revision, mappingGeneration;
        public final String problem;
        private final long nativeRevision;
        private final GregTechCoverBindings.Snapshot bindings;
        private final Map<String, Registration> registrations;
        private final Map<String, Bound> entries;
        private final Map<String, String> unavailable;
        private final Map<Integer, String> names;
        // 同次FML数字映射发布闭包：机器与盖板共同固定此表，不限于盖板物品。
        private final GregTechItemNames itemNames;
        GregTechItemNames itemNames() { return itemNames; }
        private final GregTechFluidFacts fluidFacts;
        GregTechFluidFacts fluidFacts() { return fluidFacts; }
        private Snapshot(GregTechCoverProfiles.Snapshot profiles, long nativeRevision, long generation, String problem,
            GregTechCoverBindings.Snapshot bindings, Map<String, Registration> registrations, Map<String, Bound> entries,
            Map<String, String> unavailable, Map<Integer, String> names, GregTechItemNames items, GregTechFluidFacts fluids) {
            this.profiles = profiles; this.nativeRevision = nativeRevision; this.mappingGeneration = generation; this.problem = problem;
            this.bindings = bindings; this.revision = Math.addExact(nativeRevision, bindings.revision());
            this.itemNames = java.util.Objects.requireNonNull(items);
            this.fluidFacts = java.util.Objects.requireNonNull(fluids);
            this.registrations = Collections.unmodifiableMap(new HashMap<>(registrations));
            this.unavailable = Collections.unmodifiableMap(new HashMap<>(unavailable));
            this.entries = Collections.unmodifiableMap(new HashMap<>(entries)); this.names = Collections.unmodifiableMap(new HashMap<>(names));
        }
        private Snapshot(Snapshot previous, GregTechCoverProfiles.Snapshot profiles) {
            this.profiles = profiles; this.nativeRevision = previous.nativeRevision; this.revision = previous.revision;
            this.mappingGeneration = previous.mappingGeneration; this.problem = previous.problem; this.bindings = previous.bindings;
            this.unavailable = previous.unavailable;
            this.registrations = previous.registrations; this.entries = previous.entries; this.names = previous.names; this.itemNames = previous.itemNames; this.fluidFacts = previous.fluidFacts;
        }
        private String registrationKey(String name, int damage) {
            String exact = key(name, damage);
            return entries.containsKey(exact) ? exact : key(name, 32767);
        }
        // 调查和采集只访问可用绑定。正式解码、计料和原生拆换均须保留单件缺口。
        private Bound available(int id) {
            return entries.get(registrationKey(names.get(id & 65535), id >>> 16));
        }
        private Bound find(String name, int damage) throws ForgeBlockContent.HostEncodingGap {
            String selected = registrationKey(name, damage);
            Bound bound = entries.get(selected);
            if (bound == null) {
                String problem = unavailable.get(selected);
                if (problem != null) throw gap(problem);
            }
            return bound;
        }
        private Bound find(int id) throws ForgeBlockContent.HostEncodingGap {
            return find(names.get(id & 65535), id >>> 16);
        }
        private Bound findOnCarrier(int id, Object cover) throws ForgeBlockContent.HostEncodingGap {
            Bound bound = find(id);
            // 第三方绑定可能未接管这件盖板，现场仍可能持有会随拆盖注销的整格流体地址。
            if (bound == null && GregTechTecTechCoverBindings.isEnderFluidLink(cover.getClass()))
                throw gap("现场 TecTech 末影流体盖板缺少频道迁移绑定，须保留原载体");
            return bound;
        }

        @Override public ForgeCaptureSource.Connections open(WorldServer world, CaptureRequest request) {
            return new GregTechChannelSurvey(this, world, request);
        }

        @Override public ForgeBlockContent.ConnectionCheck open(WorldServer world, InstanceFacts instance) {
            return new GregTechLegacyChannels(this, world);
        }

        String channelProfile(int id) {
            Bound bound = available(id);
            return bound == null || GregTechChannel.network(bound.profile) == null ? null : bound.profile;
        }

        SemanticValue channelConfiguration(int id, NBTBase data) throws IOException {
            return find(id).prepared.decode(data);
        }

        SemanticValue observeChannel(TileEntity tile, ForgeDirection side) throws IOException {
            Object current = validCoverAt(tile, side);
            if (current == null || channelProfile(readNativeId(current)) == null) return null;
            String name = GregTechCoverState.SIDES.get(side.ordinal());
            return SemanticFields.get(observeCover(tile, current, name, this, SemanticValue.properties(), true), name);
        }
    }
    /** 固定原生注册事实；未知exact仍占位遮蔽wildcard，后续binding替换不重跑factory。 */
    private static final class Registration {
        final String identity;
        final Item item;
        final int itemId;
        final Object tileTexture, pipeTexture, placer;
        final boolean guiClickable, primitive;
        final GregTechCoverBindings.RegistrationFacts facts;
        Registration(String identity, Item item, int itemId, Object tileTexture, Object pipeTexture, Object placer,
            boolean guiClickable, boolean primitive, GregTechCoverBindings.RegistrationFacts facts) {
            this.identity = identity; this.item = item; this.itemId = itemId; this.tileTexture = tileTexture; this.pipeTexture = pipeTexture;
            this.placer = placer; this.guiClickable = guiClickable; this.primitive = primitive; this.facts = facts;
        }
        Registration remapped(int nextId) { return new Registration(identity, item, nextId, tileTexture, pipeTexture, placer, guiClickable, primitive, facts); }
    }
    private static final class Bound {
        final Registration registration;
        final String profile;
        final GregTechCoverBindings.Prepared prepared;
        Bound(Registration registration, GregTechCoverBindings.Entry entry) { this.registration = registration; this.profile = entry.profile; this.prepared = entry.prepared; }
    }
    public static boolean targetVersion() {
        return ContentMod.GREG_TECH.supportedHost();
    }
    /** 只供宿主原生表重发，纯profile变更只由fixed capability→rebind取得，不反调Forge。 */
    public static void coordinatePublication(java.util.function.Consumer<Snapshot> publisher) {
        synchronized (ForgeBlockContent.class) {
            publication = java.util.Objects.requireNonNull(publisher);
            GregTechCoverBindings.coordinatePublication(bindings -> {
                if (eventSnapshot == null) return () -> {};
                requireCurrentMapping(eventSnapshot);
                final Snapshot next;
                try { next = reprepare(eventSnapshot, bindings); }
                catch (IOException failure) { throw new IllegalStateException("GT盖板宿主binding重组失败", failure); }
                return () -> { publication.accept(next); acceptPublication(next); };
            });
        }
    }
    public static void onIdMapping(FMLModIdMappingEvent event) {
        synchronized (ForgeBlockContent.class) {
            // revertToFrozen正常退出发送空remaps；每次真实事件均比较完整注册事实。
            final GregTechItemNames items;
            try { items = GregTechItemNames.capture(); }
            catch (IOException failure) {
                mappingGeneration = Math.incrementExact(mappingGeneration);
                throw new IllegalStateException("GT物品映射事实不可用，旧数字解释已失效", failure);
            }
            if (eventSnapshot == null) return;
            boolean changed = !eventSnapshot.itemNames.sameFacts(items);
            if (!changed && eventSnapshot.mappingGeneration == mappingGeneration) return;
            // 原生映射已经改变；准备或发布失败也不能恢复旧代际。
            if (changed) mappingGeneration = Math.incrementExact(mappingGeneration);
            if (publication == null) throw new IllegalStateException("盖板物品映射变化前必须绑定内容发布回调");
            try {
                Snapshot next = remap(eventSnapshot, items);
                publication.accept(next);
                acceptPublication(next);
            } catch (IOException failure) { throw new IllegalStateException("GT盖板物品ID重映射失败", failure); }
        }
    }
    private static Snapshot remember(Snapshot snapshot) { eventSnapshot = snapshot; return snapshot; }
    /** loadComplete唯一factory探测；后续binding替换只重组RegistrationFacts。 */
    public static Snapshot publish(GregTechCoverProfiles.Snapshot profiles) throws IOException {
        synchronized (ForgeBlockContent.class) {
            long next = revision = Math.incrementExact(revision);
            GregTechItemNames items = GregTechItemNames.capture();
            GregTechFluidContent.install();
            GregTechFluidFacts fluids = GregTechFluidContent.facts();
            GregTechCoverBindings.Snapshot bindings = GregTechCoverBindings.snapshot();
            Map<String, Registration> registrations = new HashMap<>(); Map<Integer, String> names = new HashMap<>();
            GregTechCoverBindings.markPublished();
            if (!targetVersion()) return remember(compose(profiles, next, mappingGeneration, "当前宿主缺少GT盖板ABI", bindings, registrations, names, items, fluids));
            try {
                Class<?> registryType = Class.forName(REGISTRY), hostType = Class.forName(HOST);
                Field defaultPlacer = registryType.getDeclaredField("DEFAULT_COVER_PLACER"); defaultPlacer.setAccessible(true);
                Object defaultPlacement = defaultPlacer.get(null), primitivePlacement = registryType.getField("PRIMITIVE_COVER_PLACER").get(null),
                    interceptPlacement = registryType.getField("INTERCEPTS_RIGHT_CLICK_COVER_PLACER").get(null);
                Field table = registryType.getDeclaredField("covers"); table.setAccessible(true);
                Map<?, ?> source = new LinkedHashMap<>((Map<?, ?>) table.get(null));
                if (source.size() > 65536) throw new IOException("GT盖板注册表超过65536项准入额度");
                for (Map.Entry<?, ?> raw : source.entrySet()) {
                    if (!raw.getKey().getClass().getName().equals("gregtech.api.objects.GTItemStack")) continue;
                    ItemStack item = (ItemStack) raw.getKey().getClass().getMethod("toStack").invoke(raw.getKey());
                    if (item == null || item.getItem() == null || item.getItemDamage() < 0) continue;
                    String name = (String) Item.itemRegistry.getNameForObject(item.getItem()); int numeric = Item.getIdFromItem(item.getItem());
                    if (name == null || numeric <= 0 || numeric > 65535) continue;
                    names.put(numeric, name);
                    String key = key(name, item.getItemDamage());
                    registrations.put(key, new Registration(name, item.getItem(), numeric, null, null, null, false, false, null));
                    Object cover;
                    try { cover = registryType.getMethod("buildCover", ItemStack.class, ForgeDirection.class, hostType).invoke(null, item, ForgeDirection.DOWN, null); }
                    catch (java.lang.reflect.InvocationTargetException | LinkageError unprobeable) { continue; }
                    if (cover == null) continue;
                    try {
                        Object registration = raw.getValue(); Field texture = registration.getClass().getDeclaredField("coverTexture"); texture.setAccessible(true);
                        Object base = texture.get(registration), overlay = invoke(cover, "getOverlayTexture", new Class<?>[0]), pipe = invoke(cover, "getSpecialFaceTexture", new Class<?>[0]);
                        Object placer = registryType.getMethod("getCoverPlacer", ItemStack.class).invoke(null, item);
                        if ("gregtech.common.covers.CoverFacadeAE".equals(cover.getClass().getName())
                            && !GregTechFacadeCoverBinding.matchesRegistration(item, placer)) continue;
                        if (GregTechMetricsCoverBinding.isMetricsType(cover.getClass())
                            && !GregTechMetricsCoverBinding.matchesRegistration(item, placer)) continue;
                        boolean builtin = placer == defaultPlacement || placer == primitivePlacement || placer == interceptPlacement;
                        GregTechCoverBindings.RegistrationFacts facts = new GregTechCoverBindings.RegistrationFacts(cover.getClass(),
                            ((Number) invoke(cover, "getMinimumTickRate", new Class<?>[0])).intValue(), ((Number) invoke(cover, "getDefaultTickRate", new Class<?>[0])).intValue(),
                            (Boolean) invoke(cover, "allowsTickRateAddition", new Class<?>[0]), builtin, overlay);
                        facts = bindings.capture(facts, cover);
                        registrations.put(key, new Registration(name, item.getItem(), numeric, overlay == null ? base : overlay, pipe == null ? base : pipe, placer,
                            (Boolean) invoke(placer, "isGuiClickable", new Class<?>[0]), (Boolean) invoke(placer, "allowOnPrimitiveBlock", new Class<?>[0]), facts));
                    } catch (IOException | LinkageError unprobeable) { /* 生命周期探测不到事实的exact仍保留阻断项。 */ }
                }
                return remember(compose(profiles, next, mappingGeneration, "", bindings, registrations, names, items, fluids));
            } catch (ReflectiveOperationException missing) {
                return remember(compose(profiles, next, mappingGeneration, "GT盖板注册表ABI不可用：" + missing.getClass().getSimpleName(), bindings, Collections.emptyMap(), Collections.emptyMap(), items, fluids));
            }
        }
    }
    private static Snapshot compose(GregTechCoverProfiles.Snapshot profiles, long nativeRevision, long generation, String problem,
        GregTechCoverBindings.Snapshot bindings, Map<String, Registration> registrations, Map<Integer, String> names, GregTechItemNames items, GregTechFluidFacts fluids) throws IOException {
        Map<String, Bound> entries = new HashMap<>();
        Map<String, String> unavailable = new HashMap<>();
        for (Map.Entry<String, Registration> raw : registrations.entrySet()) {
            Registration registration = raw.getValue();
            entries.put(raw.getKey(), null);
            if (registration.facts == null) continue;
            try {
                GregTechCoverBindings.Entry prepared = bindings.prepare(registration.facts.withResources(items, fluids));
                if (prepared != null) entries.put(raw.getKey(), new Bound(registration, prepared));
            } catch (ForgeBlockContent.HostEncodingGap | LinkageError missing) {
                // 保留精确键，不能让通配成品接管。重发时仍从原生事实重新准备该件。
                expectedFailure(missing);
                unavailable.put(raw.getKey(), "GT盖板不可用：" + raw.getKey() + "，" + missing.getMessage());
            }
        }
        return new Snapshot(profiles, nativeRevision, generation, problem, bindings, registrations, entries, unavailable,
            names, items, fluids);
    }
    /** 无锁、无发布副作用；旧Job和事件基表都不会被纯profile更新污染。 */
    public static Snapshot rebind(Snapshot previous, GregTechCoverProfiles.Snapshot profiles) { return new Snapshot(previous, profiles); }
    /** binding注册的宿主prepare阶段调用，重用固定原生事实，不构造cover或读world。 */
    public static Snapshot reprepare(Snapshot previous, GregTechCoverBindings.Snapshot bindings) throws IOException {
        return compose(previous.profiles, previous.nativeRevision, previous.mappingGeneration, previous.problem, bindings, previous.registrations, previous.names, previous.itemNames, previous.fluidFacts);
    }
    /** 流体注册变化沿同一协调发布通道更新机器和框架；旧用途继续保留原表。 */
    static void republishFluids(GregTechFluidFacts fluids) throws IOException {
        synchronized (ForgeBlockContent.class) {
            if (eventSnapshot == null) return;
            requireCurrentMapping(eventSnapshot);
            if (publication == null) throw new IllegalStateException("流体事实变化前必须绑定盖板协调发布回调");
            Snapshot previous = eventSnapshot;
            Snapshot next = compose(previous.profiles, Math.incrementExact(revision), previous.mappingGeneration, previous.problem,
                previous.bindings, previous.registrations, previous.names, previous.itemNames, fluids);
            publication.accept(next);
            acceptPublication(next);
        }
    }
    /** 主控已准备宿主publisher提交时更新事件基表；自身不反向触发任何pure注册。 */
    public static void acceptPublication(Snapshot next) {
        synchronized (ForgeBlockContent.class) {
            requireCurrentMapping(next);
            remember(next); revision = next.nativeRevision;
        }
    }
    /** 准备后的发布仍需持有当前原生映射代际，失败候选不能被普通重组重新接受。 */
    static void requireCurrentMapping(Snapshot snapshot) {
        if (snapshot.mappingGeneration != mappingGeneration) throw new IllegalStateException("不能发布已失效盖板ID映射");
    }
    private static Snapshot remap(Snapshot previous, GregTechItemNames items) throws IOException {
        synchronized (ForgeBlockContent.class) {
            Map<String, Registration> registrations = new HashMap<>(); Map<Integer, String> names = new HashMap<>();
            for (Map.Entry<String, Registration> raw : previous.registrations.entrySet()) {
                Registration registration = raw.getValue(); String name = registration.identity;
                int numeric = items.id(name);
                if (items.require(name) != registration.item || numeric <= 0 || numeric > 65535) throw gap("盖板物品重映射后命名身份不可用");
                names.put(numeric, name); registrations.put(raw.getKey(), registration.remapped(numeric));
            }
            return compose(previous.profiles, Math.incrementExact(revision), mappingGeneration, previous.problem, previous.bindings, registrations, names, items, previous.fluidFacts);
        }
    }
    private static final String INSTANCE_FACTS = "gregtech:cover_instance_facts";

    /** 采集线程只传固定版本和通过实例复核的面掩码，后台继续沿同一正文codec解码。 */
    static SemanticValue captureInstanceFacts(Chunk chunk, int x, int y, int z, Snapshot snapshot, long maximumBytes) throws IOException {
        TileEntity tile = chunk.chunkTileEntityMap.get(new ChunkPosition(x & 15, y, z & 15));
        if (!isCarrier(tile)) return null;
        int verified = 0;
        for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
            Object cover = validCoverAt(tile, side);
            if (cover == null) continue;
            Bound bound = snapshot.available(readNativeId(cover));
            if (bound == null || !bound.prepared.requiresInstanceFacts()) continue;
            try {
                preflightObservedBinding(tile, cover, bound, "现场盖板确切实现偏离固定注册");
                verified |= side.flag;
            } catch (ForgeBlockContent.HostEncodingGap unavailable) {
                // 未通过的面在后台按单项能力缺口交付，原始来源照常保留。
            }
        }
        if (verified == 0) return null;
        SemanticValue facts = SemanticValue.properties(SemanticValue.property(INSTANCE_FACTS, SemanticValue.properties(
            SemanticValue.property("revision", SemanticValue.longValue(snapshot.revision)),
            SemanticValue.property("verified", SemanticValue.intValue(verified)))));
        if (facts.memoryBytes() > maximumBytes)
            throw new club.heiqi.qz_architect.core.capture.CaptureJob.SnapshotSpaceException("GT盖板实例事实超过本格字节预算");
        return facts;
    }

    static SemanticValue validateCaptureInstanceFacts(SemanticValue state, SemanticValue observations, Snapshot snapshot) throws IOException {
        if (SemanticFields.get(state, "semantic_gap") != null) return state;
        SemanticValue values = SemanticFields.get(state, "covers");
        if (values == null) return state;
        SemanticValue facts = SemanticFields.get(observations, INSTANCE_FACTS), revision = SemanticFields.get(facts, "revision");
        int verified = revision != null && revision.type == SemanticValue.Type.LONG && revision.bits() == snapshot.revision
            ? SemanticFields.integer(facts, "verified", 0) : 0;
        try {
            for (Map.Entry<String, SemanticValue> side : values.propertyValues().entrySet()) {
                Bound bound = resolveBinding(side.getValue(), snapshot);
                if (bound.prepared.requiresInstanceFacts() && (verified & (1 << GregTechCoverState.SIDES.indexOf(side.getKey()))) == 0)
                    throw gap("现场盖板实例缺少同一固定版本的构造事实：" + side.getKey());
            }
            return state;
        } catch (ForgeBlockContent.HostEncodingGap unavailable) {
            return SemanticFields.with(state, "semantic_gap", SemanticValue.text(unavailable.getMessage()));
        }
    }

    /** 新捕获使用当前发布表；旧SOURCE即使数字恰好相同，也不能解释为当前物品。 */
    private static SemanticValue captureInput(NBTTagCompound source, boolean captured, Object prototype, Snapshot snapshot) throws IOException {
        if (!captured) {
            if (!source.hasKey("gt.covers")) return null;
            if (!source.hasKey("gt.covers", 9) || ((NBTTagList) source.getTag("gt.covers")).tagCount() != 0)
                throw gap("旧GT盖板数字来源缺少捕获时命名事实");
            return SemanticValue.properties();
        }
        return captureFresh(source, prototype, snapshot);
    }
    /** 捕获能力缺口保留在当前记录；来源由原链独立留存，不用异常中止整批内容。 */
    static SemanticValue captureState(SemanticValue state, NBTTagCompound source, boolean captured, Object prototype, Snapshot snapshot) throws IOException {
        try {
            if (!captured && SemanticFields.get(state, "covers") != null) {
                // 历史SOURCE仅作备份；已有正式盖板无论合法与否，都不能被原始列表覆盖或洗白。
                String problem = GregTechCoverState.problem(state, snapshot.profiles);
                if (!problem.isEmpty()) throw gap(problem);
                return state;
            }
            SemanticValue values = captureInput(source, captured, prototype, snapshot);
            if (values == null) return state;
            state = GregTechCoverState.normalize(SemanticFields.with(state, "covers", values));
            String problem = GregTechCoverState.problem(state, snapshot.profiles);
            if (!problem.isEmpty()) throw gap(problem);
            return state;
        } catch (ForgeBlockContent.HostEncodingGap gap) {
            return SemanticFields.with(state, "semantic_gap", SemanticValue.text(gap.getMessage()));
        }
    }
    private static SemanticValue captureFresh(NBTTagCompound source, Object prototype, Snapshot snapshot) throws IOException {
        requireAvailable(snapshot);
        if (!source.hasKey("gt.covers")) return SemanticValue.properties();
        if (!source.hasKey("gt.covers", 9)) throw gap("GT来源gt.covers不是LIST");
        NBTTagList list = (NBTTagList) source.getTag("gt.covers");
        if (list.tagCount() > 6 || list.func_150303_d() != 10 && list.tagCount() != 0)
            throw gap("GT来源盖板列表类型或数量无效");
        SemanticValue covers = SemanticValue.properties();
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound tag = list.getCompoundTagAt(i);
            if (!tag.hasKey("s", 1) || !tag.hasKey("id", 3)) throw gap("GT来源盖板缺少BYTE世界侧面或INT运行ID");
            int side = tag.getByte("s");
            if (side < 0 || side >= 6 || SemanticFields.get(covers, GregTechCoverState.SIDES.get(side)) != null) throw gap("GT来源盖板侧面非法或重复");
            for (Object field : tag.func_150296_c()) if (!java.util.Arrays.asList("s", "id", "tra", "d").contains(field)) throw gap("GT来源盖板字段未知：" + field);
            Bound binding = snapshot.find(tag.getInteger("id"));
            if (binding == null) throw gap("GT来源盖板缺少已准入的命名配置族");
            binding.prepared.preflightPrototype(prototype);
            SemanticValue item = namedItem(binding.registration.identity, tag.getInteger("id") >>> 16);
            covers = SemanticFields.with(covers, GregTechCoverState.SIDES.get(side), decode(binding, item, tag));
        }
        return covers;
    }
    /** 现场读取限宿主线程；保存方法只对当前固定Prepared已准入的确切类调用。 */
    public static SemanticValue observe(TileEntity tile, Snapshot snapshot) throws IOException {
        return observeCarrier(tile, snapshot, false);
    }
    private static SemanticValue observeCarrier(TileEntity tile, Snapshot snapshot, boolean boundedRequired) throws IOException {
        requireAvailable(snapshot);
        if (!isCarrier(tile)) throw gap("当前TileEntity不提供GT盖板载体");
        SemanticValue result = SemanticValue.properties();
        for (int side = 0; side < 6; side++) {
            Object cover = validCoverAt(tile, ForgeDirection.getOrientation(side));
            if (cover == null) continue;
            result = observeCover(tile, cover, GregTechCoverState.SIDES.get(side), snapshot, result, boundedRequired);
        }
        return result;
    }
    private static SemanticValue decode(Bound binding, SemanticValue item, NBTTagCompound tag) throws IOException {
        if (!tag.hasKey("tra", 3) || !tag.hasKey("d")) throw gap("GT来源盖板缺少明确调度或配置数据");
        int addition = tag.getInteger("tra");
        if (addition < 0 || addition > 1200) throw gap("GT盖板调度会被原生裁剪");
        NBTBase body = tag.getTag("d");
        SemanticValue configuration = binding.prepared.decode(body);
        int interval = binding.prepared.decodeInterval(addition, body, configuration);
        if (interval < 0) throw gap("盖板实际调度间隔非法");
        return SemanticValue.properties(SemanticValue.property("item", binding.prepared.decodeItem(item, body)), SemanticValue.property("profile", SemanticValue.text(binding.profile)),
            SemanticValue.property("configuration", configuration), SemanticValue.property("tick_interval", SemanticValue.intValue(interval)));
    }
    public static SemanticValue namedItem(String name, int damage) {
        return SemanticValue.properties(SemanticValue.property("identity", SemanticValue.text(name)), SemanticValue.property("count", SemanticValue.intValue(1)),
            SemanticValue.property("damage", SemanticValue.intValue(damage)), SemanticValue.property("has_nbt", SemanticValue.bool(false)), SemanticValue.property("properties", SemanticValue.properties()));
    }
    public static Material material(SemanticValue item) throws IOException {
        String problem = GregTechCoverState.itemProblem(item);
        if (!problem.isEmpty()) throw gap(problem);
        MaterialDemand.Row row = ForgeInventoryMaterialItems.resolve(item);
        if (row == null) throw gap("盖板完整物品当前无法编码为材料键");
        return new Material(row.identity, row.damage, row.count, row.data());
    }
    public static List<Material> materials(SemanticValue state, Snapshot snapshot) throws IOException {
        SemanticValue covers = covers(state, snapshot);
        List<Material> result = new ArrayList<>();
        if (covers != null) for (SemanticValue cover : covers.propertyValues().values()) {
            binding(cover, snapshot);
            result.add(material(SemanticFields.get(cover, "item")));
            result.addAll(coverInventoryAdditions(null, cover));
        }
        return Collections.unmodifiableList(result);
    }
    public static List<Material> coverInventoryAdditions(SemanticValue before, SemanticValue wanted) throws IOException {
        if (!club.heiqi.qz_architect.gtnh.content.gregtech.GregTechChestCoverProfile.ID.equals(SemanticFields.text(wanted, "profile")))
            return Collections.emptyList();
        List<Material> materials = new ArrayList<>();
        for (MaterialDemand.Row row : GregTechChestCoverBinding.additions(before, wanted))
            materials.add(new Material(row.identity, row.damage, row.count, row.data()));
        return materials;
    }
    public static SemanticValue covers(SemanticValue state, Snapshot snapshot) throws IOException {
        String problem = GregTechCoverState.problem(state, snapshot.profiles);
        if (!problem.isEmpty()) throw gap(problem);
        return SemanticFields.get(GregTechCoverState.normalize(state), "covers");
    }
    public static NBTTagList encode(SemanticValue state, Snapshot snapshot) throws IOException {
        SemanticValue covers = covers(state, snapshot);
        NBTTagList result = new NBTTagList();
        if (covers != null) for (Map.Entry<String, SemanticValue> side : covers.propertyValues().entrySet()) {
            NBTTagCompound tag = configuration(side.getValue(), snapshot);
            tag.setByte("s", (byte) GregTechCoverState.SIDES.indexOf(side.getKey()));
            tag.setInteger("id", nativeId(side.getValue(), snapshot));
            result.appendTag(tag);
        }
        return result;
    }
    /**
     * 创作恢复从正式目标补齐六侧。原生applyCovers只更新出现侧，空列表不会清除现场；
     * CoverNone按context侧面覆盖，后续保存跳过该无效盖板，不触发掉落或退料。
     * 正式covers未声明时返回null，调用者保留不写入约定。
     */
    public static NBTTagList encodeForRestore(SemanticValue state, Snapshot table) throws IOException {
        return encodeForRestore(state, table, null);
    }

    /** fresh只来自同一载体的现场保存。按确切侧面和运行ID保留所属绑定已准入的标记。 */
    static NBTTagList encodeForRestore(SemanticValue state, Snapshot table, NBTTagCompound fresh) throws IOException {
        SemanticValue covers = covers(state, table);
        if (covers == null) {
            if (fresh != null && fresh.hasKey("gt.covers")) {
                for (NBTTagCompound old : retainedCoverTags(fresh)) {
                    if (old == null) continue;
                    Bound bound = table.find(old.getInteger("id"));
                    if (bound != null && bound.prepared.defersNativeBodyOnCandidate()) old.removeTag("d");
                }
            }
            return null;
        }
        for (SemanticValue cover : covers.propertyValues().values())
            if (GregTechChestCoverBinding.inventory(cover) != null) throw gap("有货箱盖需走付费槽位交付，不能随原生载体正文重载");
        NBTTagList result = encode(state, table);
        NBTTagCompound[] previous = null;
        for (int index = 0; index < result.tagCount(); index++) {
            NBTTagCompound next = result.getCompoundTagAt(index);
            int id = next.getInteger("id");
            Bound bound = table.find(id);
            if (bound == null) continue;
            // 候选TE会执行原生读入。未提交的盖板只重建身份和周期。
            if (bound.prepared.defersNativeBodyOnCandidate()) next.removeTag("d");
            if (fresh == null || !fresh.hasKey("gt.covers") || !bound.prepared.retainsBinaryLegacyMarker()) continue;
            if (previous == null) previous = retainedCoverTags(fresh);
            NBTTagCompound old = previous[next.getByte("s")];
            if (old != null && old.getInteger("id") == id) retainLegacyMarker(old, next);
        }
        for (int side = 0; side < GregTechCoverState.SIDES.size(); side++) {
            if (SemanticFields.get(covers, GregTechCoverState.SIDES.get(side)) != null) continue;
            NBTTagCompound empty = new NBTTagCompound();
            empty.setByte("s", (byte) side);
            empty.setInteger("id", 0);
            empty.setInteger("tra", 0);
            empty.setTag("d", new NBTTagCompound());
            result.appendTag(empty);
        }
        return result;
    }
    private static NBTTagCompound[] retainedCoverTags(NBTTagCompound fresh) throws IOException {
        NBTBase value = fresh.getTag("gt.covers");
        if (!(value instanceof NBTTagList)) throw gap("GT现场gt.covers不是LIST");
        NBTTagList list = (NBTTagList) value;
        if (list.tagCount() > 6 || list.tagCount() != 0 && list.func_150303_d() != 10)
            throw gap("GT现场盖板列表类型或数量无效");
        NBTTagCompound[] sides = new NBTTagCompound[6];
        for (int index = 0; index < list.tagCount(); index++) {
            NBTTagCompound cover = list.getCompoundTagAt(index);
            if (!cover.hasKey("s", 1) || !cover.hasKey("id", 3)) throw gap("GT现场盖板缺少BYTE侧面或INT运行ID");
            int side = cover.getByte("s");
            if (side < 0 || side >= sides.length || sides[side] != null) throw gap("GT现场盖板侧面非法或重复");
            sides[side] = cover;
        }
        return sides;
    }

    private static void retainLegacyMarker(NBTTagCompound old, NBTTagCompound next) throws IOException {
        if (!old.hasKey("tra", 3) || old.getInteger("tra") != 0) throw gap("保留Legacy标记需要现场调度增量为INT 0");
        if (!old.hasKey("d", 3)) throw gap("保留Legacy标记需要现场正文为INT");
        int marker = old.getInteger("d");
        if (marker != 0 && marker != 1) throw gap("Legacy标记必须为0或1");
        next.setInteger("d", marker);
    }

    // 两次有限观察、token和写后回读共享此纯工作区声明，不复制整个TE或任意盖板NBT。
    static final long REPLACEMENT_WORKSPACE_BYTES = 4L * 1024 * 1024;
    private static final long COVER_WINDOW_BYTES = 512L * 1024;
    private static final String NATIVE_SHUTTER = "gregtech.common.covers.CoverShutter";

    /** 完整替换的双接收者凭据；与同TE RestoreToken完全分开，不保存旧MTE或网络图。 */
    static final class ReplacementToken {
        final Object owner, prototype;
        final ForgeBlockContent.RestoreContext context;
        final Snapshot snapshot;
        final SemanticValue previousCovers, expectedCovers;
        final GregTechCoverBindings.Prepared prepared;
        final GregTechPipeCoverHandling pipes;
        boolean attempted;
        ReplacementToken(Object owner, Object prototype, ForgeBlockContent.RestoreContext context, Snapshot snapshot,
            SemanticValue previousCovers, SemanticValue expectedCovers, GregTechCoverBindings.Prepared prepared, GregTechPipeCoverHandling pipes) {
            this.owner = owner; this.prototype = prototype; this.context = context; this.snapshot = snapshot;
            this.previousCovers = previousCovers; this.expectedCovers = expectedCovers; this.prepared = prepared; this.pipes = pipes;
        }
    }

    /** 旧主体先核所属盖板离开资格；已有管道快门另拒移除或主体替换。 */
    static void checkReplacementRemoval(Object owner, ForgeBlockContent.RestoreContext context, Snapshot snapshot) throws IOException {
        preflightCarrierRemoval(owner, context, snapshot);
        GregTechRegulatorConnections.check(context.world, context.x, context.y, context.z, nativeRegulatorSides(context.previous));
        if (!GregTechPipeCoverHandling.isPipe(context.previous) || !hasNativeShutter(context.previous, snapshot)) return;
        replacementContext(context, false);
        if (!GregTechPipeCoverHandling.isPipe(context.replacement)
            || context.previousBlock != context.targetBlock || context.previousMetadata != context.targetMetadata)
            throw gap("已有管道快门不能通过完整替换移除或更换主体");
        SemanticValue old = replacementCovers(context.previous, snapshot), next = replacementCovers(context.replacement, snapshot);
        guardReplacementSides(old, next, snapshot);
        GregTechCoverBindings.Prepared prepared = shutterBinding(old, snapshot);
        GregTechPipeCoverHandling pipes = GregTechControlCoverBindings.pipes(prepared);
        // 这里的旧MTE仅作本次只读命名/类型比较，不进入任何token或异步工作。
        pipes.beforeReplacement(context, pipes.carrier(context.previous, false));
    }

    static ReplacementToken prepareReplacement(Object owner, ForgeBlockContent.RestoreContext context,
        Object prototype, Snapshot snapshot) throws IOException {
        // 目标与候选所属准入先于快门专属早返；缺席covers仍检查候选保留的已知盖板。
        preflightInstallation(prototype, context.target.state, snapshot);
        preflightDerivedConfiguration(context.replacement, context.target.state, snapshot);
        if (!GregTechPipeCoverHandling.isPipe(prototype)) return null;
        SemanticValue formal = covers(context.target.state, snapshot);
        GregTechCoverBindings.Prepared target = shutterBinding(formal, snapshot);
        if (target == null && !hasNativeShutter(context.previous, snapshot) && !hasNativeShutter(context.replacement, snapshot)) return null;
        replacementContext(context, false);
        if (context.content.adapter(context.target.semanticIdentity) != owner) throw gap("管道完整替换未使用同一固定目标适配器");
        SemanticValue old = context.previous == null ? SemanticValue.properties() : replacementCovers(context.previous, snapshot),
            next = replacementCovers(context.replacement, snapshot);
        guardReplacementSides(old, next, snapshot);
        // 完整替换的covers缺席只保留已编码candidate事实，不能从旧TE的fresh规则伪造保留。
        if (formal != null && !formal.equals(next)) throw gap("管道替换候选盖板与正式目标不符");
        GregTechCoverBindings.Prepared selected = shutterBinding(next, snapshot);
        if (selected == null) throw gap("管道快门完整替换候选缺少固定刷新绑定");
        selected.preflightPrototype(prototype);
        GregTechPipeCoverHandling pipes = GregTechControlCoverBindings.pipes(selected);
        pipes.beforeReplacement(context, prototype);
        return new ReplacementToken(owner, prototype, context, snapshot, old, next, selected, pipes);
    }

    static void afterReplacement(Object owner, ForgeBlockContent.RestoreContext context, Object prototype,
        Snapshot snapshot, Object value) throws IOException {
        if (value == null) return;
        if (!(value instanceof ReplacementToken)) throw gap("管道完整替换token类型不符");
        ReplacementToken token = (ReplacementToken) value;
        if (token.owner != owner || token.prototype != prototype || token.context != context || token.snapshot != snapshot
            || context.content.adapter(context.target.semanticIdentity) != owner || token.attempted)
            throw gap("管道完整替换token或固定上下文不符，不能重放");
        token.attempted = true;
        replacementContext(context, true);
        token.pipes.afterRestore(context.replacement, prototype, context.target.state);
        if (!token.expectedCovers.equals(replacementCovers(context.replacement, snapshot)))
            throw gap("管道完整替换写后的盖板正式状态不符");
        token.prepared.afterApply(context.replacement);
        token.pipes.submitReplacement(context.replacement);
        // 返回只证明语义读回和原更新提交；自然tick完成建图/EU通断另行实测，不以scanner读取修锁。
    }

    private static void replacementContext(ForgeBlockContent.RestoreContext context, boolean installed) throws IOException {
        if (context.phase != 0 && context.phase != 1 || context.world.isRemote || !context.target.tileEntity
            || context.replacement == null || context.previous == context.replacement
            || !context.world.getChunkProvider().chunkExists(context.x >> 4, context.z >> 4))
            throw gap("管道完整替换缺少已持有格子、真实新载体或合法阶段");
        TileEntity expected = installed ? context.replacement : context.previous;
        net.minecraft.block.Block block = installed ? context.targetBlock : context.previousBlock;
        int metadata = installed ? context.targetMetadata : context.previousMetadata;
        if (context.world.getTileEntity(context.x, context.y, context.z) != expected
            || context.world.getBlock(context.x, context.y, context.z) != block
            || context.world.getBlockMetadata(context.x, context.y, context.z) != metadata)
            throw gap("管道完整替换的世界格子或载体已变化");
        if (installed && (expected.getWorldObj() != context.world || expected.xCoord != context.x
            || expected.yCoord != context.y || expected.zCoord != context.z)) throw gap("管道新载体未恢复原世界引用");
        if (!installed && context.replacement.getWorldObj() != null && context.replacement.getWorldObj() != context.world)
            throw gap("管道候选已属于其它世界");
    }

    private static void guardReplacementSides(SemanticValue old, SemanticValue next, Snapshot snapshot) throws IOException {
        for (String side : GregTechCoverState.SIDES) {
            SemanticValue previous = SemanticFields.get(old, side), desired = SemanticFields.get(next, side);
            boolean was = nativeShutter(previous, snapshot), will = nativeShutter(desired, snapshot);
            if ((was || will) && previous != null && (!was || !will
                || !SemanticFields.get(previous, "item").equals(SemanticFields.get(desired, "item"))))
                throw gap("管道快门移除或异类替换尚未准入完整恢复");
        }
    }
    private static boolean nativeShutter(SemanticValue cover, Snapshot snapshot) throws IOException {
        return cover != null && NATIVE_SHUTTER.equals(binding(cover, snapshot).prepared.implementation());
    }
    private static GregTechCoverBindings.Prepared shutterBinding(SemanticValue values, Snapshot snapshot) throws IOException {
        if (values != null) for (SemanticValue cover : values.propertyValues().values()) {
            Bound selected = binding(cover, snapshot);
            if (NATIVE_SHUTTER.equals(selected.prepared.implementation())) return selected.prepared;
        }
        return null;
    }
    private static boolean hasNativeShutter(TileEntity tile, Snapshot snapshot) throws IOException {
        if (tile == null || !GregTechPipeCoverHandling.isPipe(tile)) return false;
        requireAvailable(snapshot);
        for (int side = 0; side < 6; side++) {
            Object cover = validCoverAt(tile, ForgeDirection.getOrientation(side));
            if (cover == null) continue;
            boolean shutterType = false;
            for (Class<?> type = cover.getClass(); type != null; type = type.getSuperclass())
                if (NATIVE_SHUTTER.equals(type.getName())) shutterType = true;
            if (!shutterType) continue;
            Bound bound = snapshot.find(readNativeId(cover));
            if (bound == null || !exactClass(cover, bound) || !NATIVE_SHUTTER.equals(bound.prepared.implementation()))
                throw gap("现场管道快门不属于当前固定绑定");
            return true;
        }
        return false;
    }

    /** 固定Prepared先授予保存/原decode包络，取得共同工作区资格后才执行原生保存。 */
    private static SemanticValue replacementCovers(TileEntity tile, Snapshot snapshot) throws IOException {
        if (!GregTechPipeCoverHandling.isPipe(tile)) throw gap("管道替换盖板观察需要原管道载体");
        return observeCarrier(tile, snapshot, true);
    }
    /** 普通现场与完整替换共用保存前报价；自定义provider仍保留自身观察资格，不借内建类名获权。 */
    private static SemanticValue observeCover(Object host, Object cover, String sideName, Snapshot snapshot,
        SemanticValue result, boolean boundedRequired) throws IOException {
        int id = readNativeId(cover);
        Bound bound = snapshot.find(id);
        preflightObservedBinding(host, cover, bound, "现场盖板不在当前固定准入快照内");
        GregTechCoverObservation.Fixed observation = bound.prepared instanceof GregTechCoverObservation.Qualified
            ? GregTechCoverObservation.require(bound.prepared) : null;
        if (boundedRequired && observation == null) throw gap("替换盖板尚未声明有界保存与解码资格");
        long itemBytes = Math.addExact(namedItem("", id >>> 16).memoryBytes(), Math.multiplyExact(2L, bound.registration.identity.length()));
        if (itemBytes > 65536 || SemanticValue.text(bound.profile).memoryBytes() > 65536)
            throw gap("盖板物品或profile身份超过64KiB");
        SemanticValue item = namedItem(bound.registration.identity, id >>> 16);
        long maximum = COVER_WINDOW_BYTES;
        if (observation != null) {
            observation.preflight(cover);
            GregTechCoverObservation.Quote quote = observation.quote(cover, item, bound.profile);
            maximum = quote.maximumCoverBytes;
            long entryBytes = Math.addExact(maximum, Math.addExact(128L, Math.multiplyExact(2L, sideName.length())));
            if (entryBytes > COVER_WINDOW_BYTES - result.memoryBytes()) throw gap("盖板观察报价超过512KiB");
            // 与替换token共享六个固定窗口的保守持有量；with临时Map与调用外壳先计后分配。
            long workspace = Math.addExact(quote.workspaceBytes, Math.multiplyExact(COVER_WINDOW_BYTES, 3L));
            if (workspace > REPLACEMENT_WORKSPACE_BYTES - Math.multiplyExact(COVER_WINDOW_BYTES, 3L))
                throw gap("盖板保存与解码报价超过共同4MiB工作区");
        }
        NBTTagCompound saved = observation == null
            ? (NBTTagCompound) invoke(cover, "writeToNBT", new Class<?>[] { NBTTagCompound.class }, new NBTTagCompound()) : observation.save(cover);
        SemanticValue decoded = decode(bound, item, saved);
        if (decoded.memoryBytes() > maximum) throw gap("盖板原decode偏离所属观察包络");
        result = SemanticFields.with(result, sideName, decoded);
        if (result.memoryBytes() > COVER_WINDOW_BYTES) throw gap("盖板观察超过512KiB");
        return result;
    }
    private static void preflightCarrierRemoval(Object owner, ForgeBlockContent.RestoreContext context, Snapshot snapshot) throws IOException {
        Object host = context.previous;
        if (!isCarrier(host)) return;
        requireAvailable(snapshot);
        boolean retainCovers = context.content.adapter(context.target.semanticIdentity) == owner
            && isCarrier(context.replacement) && SemanticFields.get(context.target.state, "covers") == null;
        SemanticValue retained = null;
        for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
            Object cover = validCoverAt(host, side);
            if (cover == null) continue;
            // 缺省是保留。独立候选没有旧侧面的原生对象，不能把重建当成显式清空。
            if (retainCovers) throw gap("目标没有声明盖板，完整替换须保留现场盖板，请明确盖板目标");
            requireEmptyChest(cover);
            boolean positionState = GregTechMetricsCoverBinding.isMetricsType(cover.getClass())
                || GregTechWirelessCoverBindings.publishesSignal(cover.getClass())
                || "gtPlusPlus.xmod.gregtech.common.covers.CoverToggleVisual".equals(cover.getClass().getName());
            Bound bound = snapshot.findOnCarrier(readNativeId(cover), cover);
            // 写后回调按目标adapter分派；跨适配器替换不能仅凭旧方声明放行注销义务。
            if (bound != null && bound.prepared.hasNativeRemoval()
                && (context.content.adapter(context.target.semanticIdentity) != owner || !isCarrier(context.replacement)))
                throw gap("盖板原生注销需要同一固定适配器的目标载体写后回调");
            if (positionState && (bound == null || !bound.prepared.hasNativeRemoval()
                && !bound.prepared.defersNativeBodyOnCandidate())) {
                // 最终TE替换仍占用同一原生地址：不离开频道/位置，也没有第二份发布归属。
                // 初放阶段或任何配置差异仍须原生注销，不能借相同方块绕过离场义务。
                if (context.phase != 1 || bound == null || context.replacement == null
                    || host.getClass() != context.replacement.getClass()
                    || !(host instanceof IInventory) || !(context.replacement instanceof IInventory)
                    || !((IInventory) host).getInventoryName().equals(((IInventory) context.replacement).getInventoryName()))
                    throw gap("位置状态需要原生注销，当前完整替换保留该载体");
                if (retained == null) retained = observeCarrier((TileEntity) host, snapshot, true);
                String sideName = GregTechCoverState.SIDES.get(side.ordinal());
                SemanticValue actual = SemanticFields.get(retained, sideName), desired = SemanticFields.get(covers(context.target.state, snapshot), sideName);
                if (actual == null || !actual.equals(desired))
                    throw gap("最终替换不能改变现有发布或连接状态的原生地址与配置");
                bound.prepared.preflightCarrier(host);
                continue;
            }
            if (bound == null) continue;
            if (bound.prepared.hasNativeRemoval())
                preflightObservedBinding(host, cover, bound, "离开载体的盖板确切实现偏离固定注册");
            else checkObservedType(cover, bound, "离开载体的盖板确切实现偏离固定注册");
            GregTechMetricsCoverBinding.Prepared metrics = GregTechMetricsCoverBinding.metrics(bound.prepared);
            if (metrics != null) metrics.preflightRetire(host, cover);
            bound.prepared.preflightRemoval(host);
        }
    }

    /** 同一载体原生重读会替换附件数组，写后按写前固定的六面旧对象注销地址。 */
    private static final class NativeReloadToken {
        final Object owner, delegate;
        final TileEntity host;
        final SemanticValue state;
        final Snapshot snapshot;
        final World world;
        final int x, y, z, metadata;
        final Object[] previous = new Object[6];
        final Bound[] bindings = new Bound[6];
        final SemanticValue[] deferredRetained = new SemanticValue[6];
        Boolean retainedPowerPass;
        boolean attempted;

        NativeReloadToken(Object owner, TileEntity host, SemanticValue state, int metadata, Snapshot snapshot, Object delegate) {
            this.owner = owner;
            this.delegate = delegate;
            this.host = host;
            this.state = state;
            this.snapshot = snapshot;
            this.metadata = metadata;
            world = host.getWorldObj();
            x = host.xCoord;
            y = host.yCoord;
            z = host.zCoord;
        }
    }

    static Object prepareNativeReload(Object owner, TileEntity host, SemanticValue state, int metadata,
        Snapshot snapshot, Object delegate) throws IOException {
        if (!isCarrier(host)) return delegate;
        SemanticValue wanted = SemanticFields.get(state, "covers");
        NativeReloadToken token = null;
        for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
            Object cover = validCoverAt(host, side);
            if (cover == null) continue;
            requireEmptyChest(cover);
            int id = readNativeId(cover), index = side.ordinal();
            Bound bound = snapshot.findOnCarrier(id, cover);
            if (bound == null) continue;
            if (GregTechMetricsCoverBinding.isMetricsType(cover.getClass()))
                throw gap("原位原生重载须保留指标发射器的现场频率，请走同载体配置");
            GregTechTecTechCoverBindings.PowerPassLifecycle powerPass = GregTechTecTechCoverBindings.powerPassLifecycle(bound.prepared);
            if (powerPass != null) {
                if (token == null) token = new NativeReloadToken(owner, host, state, metadata, snapshot, delegate);
                token.retainedPowerPass = powerPass.operating(host, cover);
                token.previous[index] = cover;
                token.bindings[index] = bound;
                continue;
            }
            if (bound.prepared.requiresAfterReload() && wanted != null) {
                SemanticValue next = SemanticFields.get(wanted, GregTechCoverState.SIDES.get(index));
                if (next == null || nativeId(next, snapshot) != id || !exactClass(cover, binding(next, snapshot)))
                    throw gap("原位重载尚不能移除或换面此位置缓存盖板");
            }
            if (bound.prepared.defersNativeBodyOnCandidate() && wanted == null) {
                if (token == null) token = new NativeReloadToken(owner, host, state, metadata, snapshot, delegate);
                String sideName = GregTechCoverState.SIDES.get(index);
                SemanticValue observed = observeCover(host, cover, sideName, snapshot, SemanticValue.properties(), true);
                token.deferredRetained[index] = SemanticFields.get(observed, sideName);
            }
            if (!bound.prepared.hasNativeRemoval()) continue;
            preflightObservedBinding(host, cover, bound, "原位重载旧盖板偏离固定注册");
            bound.prepared.preflightRemoval(host);
            if (token == null) token = new NativeReloadToken(owner, host, state, metadata, snapshot, delegate);
            token.previous[index] = cover;
            token.bindings[index] = bound;
        }
        return token == null ? delegate : token;
    }

    /** 两条写后入口均先注销旧地址，再刷新当前附件，最后交还各载体自己的配置凭据。 */
    static Object afterConfigurationReload(Object owner, TileEntity host, SemanticValue state, int metadata,
        Snapshot snapshot, Object token) throws IOException {
        Object delegate = token instanceof NativeReloadToken
            ? removeReplacedCovers(owner, host, state, metadata, snapshot, (NativeReloadToken) token) : token;
        if (token instanceof NativeReloadToken && SemanticFields.get(state, "covers") == null) {
            NativeReloadToken reload = (NativeReloadToken) token;
            for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
                SemanticValue retained = reload.deferredRetained[side.ordinal()];
                if (retained != null) writeDeferredBody(host, side, retained, snapshot);
            }
        } else restoreDeferredBodies(host, state, snapshot);
        restorePowerPass(host, state, snapshot, token instanceof NativeReloadToken ? ((NativeReloadToken) token).retainedPowerPass : null);
        refreshReloadedCovers(host, state, snapshot);
        return delegate;
    }

    private static Object removeReplacedCovers(Object owner, TileEntity host, SemanticValue state, int metadata,
        Snapshot snapshot, NativeReloadToken token) throws IOException {
        if (token.attempted) throw new IOException("原位重载注销token不能重复消费");
        token.attempted = true;
        if (token.owner != owner || token.host != host || token.snapshot != snapshot || token.metadata != metadata || !token.state.equals(state))
            throw new IOException("原位重载注销token与本次固定目标不符");
        World world = token.world;
        if (world == null || host.getWorldObj() != world || host.xCoord != token.x || host.yCoord != token.y || host.zCoord != token.z
            || world.getTileEntity(token.x, token.y, token.z) != host || world.getBlockMetadata(token.x, token.y, token.z) != metadata)
            throw new IOException("原位重载注销的世界或坐标已变化");
        for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
            Object cover = token.previous[side.ordinal()];
            if (cover == null) continue;
            Bound bound = token.bindings[side.ordinal()];
            checkObservedType(cover, bound, "原位重载旧盖板确切实现变化");
            if (invoke(cover, "getSide", new Class<?>[0]) != side) throw new IOException("原位重载注销的旧盖板侧面变化");
            GregTechTecTechCoverBindings.PowerPassLifecycle powerPass = GregTechTecTechCoverBindings.powerPassLifecycle(bound.prepared);
            if (powerPass != null) {
                SemanticValue next = covers(state, snapshot);
                if (next != null && next.propertyValues().values().stream().noneMatch(value ->
                    club.heiqi.qz_architect.gtnh.content.gregtech.GregTechTecTechCoverProfiles.POWER_PASS_UPGRADE.equals(SemanticFields.text(value, "profile"))))
                    powerPass.afterNativeRemoval(host, cover);
                continue;
            }
            if (!bound.prepared.defersNativeBodyOnCandidate() || !retainsWirelessSender(state, cover, snapshot))
                bound.prepared.afterRemoval(host, cover);
        }
        return token.delegate;
    }

    /** 同格同型同侧继承现场频率，在候选阶段完成。创造恢复没有新增配对卡的交付通道。 */
    static void prepareMetricsReplacement(ForgeBlockContent.RestoreContext context, Snapshot snapshot) throws IOException {
        if (!isCarrier(context.replacement)) return;
        TileEntity previous = context.previous, next = context.replacement;
        boolean retainCovers = SemanticFields.get(context.target.state, "covers") == null;
        for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
            Object candidate = validCoverAt(next, side);
            Object live = isCarrier(previous) ? validCoverAt(previous, side) : null;
            if (candidate == null || !GregTechMetricsCoverBinding.isMetricsType(candidate.getClass())) {
                if (retainCovers && live != null && GregTechMetricsCoverBinding.isMetricsType(live.getClass()))
                    throw gap("目标没有声明盖板，完整替换必须保留现场指标发射器");
                continue;
            }
            Bound bound = snapshot.find(readNativeId(candidate));
            GregTechMetricsCoverBinding.Prepared metrics = bound == null ? null : GregTechMetricsCoverBinding.metrics(bound.prepared);
            if (metrics == null || live == null || !exactClass(live, bound) || readNativeId(live) != readNativeId(candidate)
                || previous.getClass() != next.getClass() || context.previousBlock != context.targetBlock
                || context.previousMetadata != context.targetMetadata
                || !java.util.Objects.equals(GregTechCapture.basicMachineName(previous), GregTechCapture.basicMachineName(next)))
                throw gap("指标发射器的创造载体恢复只能保留同格同型同侧的配对");
            metrics.retainCandidate(next, candidate, metrics.preflightRetire(previous, live));
        }
    }

    static void finishIntermediateSolar(ForgeBlockContent.RestoreContext context, Snapshot snapshot) throws IOException {
        SemanticValue desired = SemanticFields.get(context.target.state, "covers");
        if (desired == null) return;
        SemanticValue top = SemanticFields.get(desired, "up");
        if (top == null || !GregTechSolarCoverProfile.ID.equals(SemanticFields.text(top, "profile"))) return;
        Bound bound = resolveBinding(top, snapshot);
        if (!(bound.prepared instanceof GregTechSolarCoverBinding.SolarPrepared)) return;
        Object current = validCoverAt(context.replacement, ForgeDirection.UP);
        if (current == null || readNativeId(current) != nativeId(top, bound))
            throw new IOException("中间载体顶面太阳能盖板与目标不符");
        preflightObservedBinding(context.replacement, current, bound, "中间载体太阳能盖板偏离固定注册");
        ((GregTechSolarCoverBinding.SolarPrepared) bound.prepared).finishIntermediate(context.replacement);
    }

    static void afterReplacementReload(ForgeBlockContent.RestoreContext context, Snapshot snapshot, Boolean powerPass) throws IOException {
        removePreviousCarrierCovers(context, snapshot);
        restoreDeferredBodies(context.replacement, context.target.state, snapshot);
        restorePowerPass(context.replacement, context.target.state, snapshot, powerPass);
        refreshReloadedCovers(context.replacement, context.target.state, snapshot);
    }

    static Boolean powerPassOperating(Object host, Snapshot snapshot) throws IOException {
        if (!isCarrier(host)) return null;
        for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
            Object cover = validCoverAt(host, side);
            if (cover == null) continue;
            Bound bound = snapshot.find(readNativeId(cover));
            if (bound == null) continue;
            GregTechTecTechCoverBindings.PowerPassLifecycle owner = GregTechTecTechCoverBindings.powerPassLifecycle(bound.prepared);
            if (owner != null) return owner.operating(host, cover);
        }
        return null;
    }

    private static void restorePowerPass(Object host, SemanticValue state, Snapshot snapshot, Boolean retained) throws IOException {
        if (!isCarrier(host)) return;
        SemanticValue desired = covers(state, snapshot);
        for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
            Object cover = validCoverAt(host, side);
            if (cover == null) continue;
            Bound bound = snapshot.find(readNativeId(cover));
            if (bound == null) continue;
            GregTechTecTechCoverBindings.PowerPassLifecycle owner = GregTechTecTechCoverBindings.powerPassLifecycle(bound.prepared);
            if (owner == null) continue;
            checkObservedType(cover, bound, "PowerPass 恢复偏离固定实现");
            if (desired != null) owner.afterNativeAttach(host, cover);
            if (retained != null) owner.restoreOperating(host, cover, retained);
            else owner.verify(host, cover);
        }
    }

    private static boolean retainsWirelessSender(SemanticValue state, Object old, Snapshot snapshot) throws IOException {
        SemanticValue desired = covers(state, snapshot);
        if (desired == null) return true; // 缺席表示保留现场附件。
        int frequency = (Integer) invoke(old, "getFrequency", new Class<?>[0]);
        boolean privateChannel = (Boolean) invoke(old, "isPrivateChannel", new Class<?>[0]);
        for (SemanticValue target : desired.propertyValues().values()) {
            Bound bound = resolveBinding(target, snapshot);
            if (!bound.prepared.defersNativeBodyOnCandidate() || !bound.prepared.hasNativeRemoval()) continue;
            SemanticValue values = SemanticFields.get(target, "configuration");
            if (frequency == SemanticFields.integer(values, "frequency", -1)
                && privateChannel == SemanticFields.flag(values, "private_channel")) return true;
        }
        return false;
    }

    private static void restoreDeferredBodies(Object host, SemanticValue state, Snapshot snapshot) throws IOException {
        SemanticValue desired = covers(state, snapshot);
        if (desired == null || !isCarrier(host)) return;
        for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
            String name = GregTechCoverState.SIDES.get(side.ordinal());
            SemanticValue target = SemanticFields.get(desired, name);
            if (target == null) continue;
            writeDeferredBody(host, side, target, snapshot);
        }
    }

    private static void writeDeferredBody(Object host, ForgeDirection side, SemanticValue target, Snapshot snapshot) throws IOException {
        Bound bound = resolveBinding(target, snapshot);
        if (!bound.prepared.defersNativeBodyOnCandidate()) return;
        Object current = validCoverAt(host, side);
        if (current == null || nativeId(target, bound) != readNativeId(current)) throw new IOException("提交后缺少待恢复正文的盖板：" + side);
        checkObservedType(current, bound, "待恢复正文的盖板确切类型变化");
        bound.prepared.writeDeferredBody(current, SemanticFields.get(target, "configuration"), false);
    }

    /** 使用RestoreContext强持有的旧主体注销地址，新格位只用于后续缓存刷新。 */
    private static void removePreviousCarrierCovers(ForgeBlockContent.RestoreContext context, Snapshot snapshot) throws IOException {
        TileEntity previous = context.previous;
        if (!isCarrier(previous)) return;
        if (previous == context.replacement || previous.getWorldObj() != context.world
            || previous.xCoord != context.x || previous.yCoord != context.y || previous.zCoord != context.z)
            throw new IOException("盖板写后注销的旧主体上下文已变化");
        for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
            Object cover = validCoverAt(previous, side);
            if (cover == null) continue;
            Bound bound = snapshot.find(readNativeId(cover));
            if (bound == null || !bound.prepared.hasNativeRemoval()) continue;
            checkObservedType(cover, bound, "盖板写后注销偏离固定确切实现");
            GregTechMetricsCoverBinding.Prepared metrics = GregTechMetricsCoverBinding.metrics(bound.prepared);
            if (metrics != null) {
                Object next = isCarrier(context.replacement) ? validCoverAt(context.replacement, side) : null;
                if (next != null && exactClass(next, bound) && readNativeId(next) == readNativeId(cover)) {
                    if (!metrics.frequency(next).equals(metrics.frequency(cover))) throw new IOException("指标发射器完整替换频率不符");
                    continue;
                }
            } else if (context.phase == 1 && SemanticFields.get(context.target.state, "covers") != null
                && bound.prepared.defersNativeBodyOnCandidate() && retainsWirelessSender(context.target.state, cover, snapshot)) continue;
            bound.prepared.afterRemoval(previous, cover);
        }
    }
    /** 完整恢复也先消费已知固定模块的载体准入；仅看六面身份，不保存或推进原生盖板。 */
    private static SemanticValue preflightRetainedCarrier(Object host, Snapshot snapshot) throws IOException {
        SemanticValue retained = SemanticValue.properties();
        if (!isCarrier(host)) return retained;
        requireAvailable(snapshot);
        for (int side = 0; side < 6; side++) {
            Object cover = validCoverAt(host, ForgeDirection.getOrientation(side));
            if (cover == null) continue;
            requireEmptyChest(cover);
            Bound bound = snapshot.findOnCarrier(readNativeId(cover), cover);
            if (bound == null) continue; // 未知实现仍沿原有完整恢复能力判定，不在此增设通用准入。
            preflightObservedBinding(host, cover, bound, "保留盖板确切实现偏离固定注册");
            retained = SemanticFields.with(retained, GregTechCoverState.SIDES.get(side),
                SemanticValue.properties(SemanticValue.property("profile", SemanticValue.text(bound.profile))));
        }
        return retained;
    }

    /** 仅同TE配置：原生NBT读取会替换内部MTE；token不用于正式UI的跨TE完整替换。 */
    static final class RestoreToken {
        final Object owner, prototype;
        final TileEntity tile;
        final net.minecraft.world.World world;
        final net.minecraft.block.Block block;
        final int x, y, z, metadata;
        final Snapshot snapshot;
        final SemanticValue state, expectedCovers;
        final GregTechCoverBindings.Prepared prepared;
        final GregTechPipeCoverHandling pipes;
        RestoreToken(Object owner, TileEntity tile, Object prototype, SemanticValue state, int metadata,
            Snapshot snapshot, SemanticValue expectedCovers, GregTechCoverBindings.Prepared prepared, GregTechPipeCoverHandling pipes) {
            this.owner = owner; this.tile = tile; this.prototype = prototype; this.state = state; this.metadata = metadata;
            this.snapshot = snapshot; this.expectedCovers = expectedCovers; this.prepared = prepared; this.pipes = pipes;
            world = tile.getWorldObj(); x = tile.xCoord; y = tile.yCoord; z = tile.zCoord; block = world.getBlock(x, y, z);
        }
    }
    static RestoreToken prepareRestore(Object owner, TileEntity tile, Object prototype, SemanticValue state,
        int metadata, Snapshot snapshot) throws IOException {
        preflightDerivedConfiguration(tile, state, snapshot);
        if (!GregTechPipeCoverHandling.isPipe(tile)) return null;
        preflightInstallation(prototype, state, snapshot);
        SemanticValue desired = covers(state, snapshot), before = observe(tile, snapshot);
        // covers缺席表示保留fresh中的现场附件；显式空covers才是清除意图。
        SemanticValue expected = desired == null ? before : desired;
        GregTechCoverBindings.Prepared selected = null;
        for (String side : GregTechCoverState.SIDES) {
            SemanticValue old = SemanticFields.get(before, side), next = SemanticFields.get(expected, side);
            boolean wasShutter = shutter(old), willShutter = shutter(next);
            if (wasShutter && (!willShutter || !SemanticFields.get(old, "item").equals(SemanticFields.get(next, "item"))))
                throw gap("管道快门移除或异类替换尚无单格图恢复合同");
            if (willShutter) {
                if (old != null && (!wasShutter || !SemanticFields.get(old, "item").equals(SemanticFields.get(next, "item"))))
                    throw gap("管道现场异类盖板不能替换为快门");
                Bound binding = binding(next, snapshot);
                binding.prepared.preflightPrototype(prototype);
                selected = binding.prepared;
            }
        }
        if (selected == null) return null;
        GregTechPipeCoverHandling pipes = GregTechControlCoverBindings.pipes(selected);
        pipes.beforeRestore(tile, prototype, state);
        if (tile.getWorldObj().getBlockMetadata(tile.xCoord, tile.yCoord, tile.zCoord) != metadata)
            throw gap("管道配置前现场metadata与目标不符");
        return new RestoreToken(owner, tile, prototype, state, metadata, snapshot, expected, selected, pipes);
    }
    static void afterRestore(Object owner, TileEntity tile, Object prototype, SemanticValue state,
        int metadata, Snapshot snapshot, RestoreToken token) throws IOException {
        if (token == null) return;
        if (token.owner != owner || token.tile != tile || token.prototype != prototype || token.snapshot != snapshot
            || token.metadata != metadata || !token.state.equals(state) || token.world != tile.getWorldObj()
            || token.x != tile.xCoord || token.y != tile.yCoord || token.z != tile.zCoord
            || token.world.getBlock(token.x, token.y, token.z) != token.block
            || token.world.getBlockMetadata(token.x, token.y, token.z) != metadata)
            throw gap("管道恢复token、目标或原世界格子已变化");
        token.pipes.afterRestore(tile, prototype, state);
        if (!token.expectedCovers.equals(observe(tile, snapshot))) throw gap("管道原生读取后的盖板正式状态不符");
        // 生存与创造共用固定Prepared的写后入口；不扫描getInfoData来修复或验证锁。
        token.prepared.afterApply(tile);
    }
    private static boolean shutter(SemanticValue value) {
        return value != null && GregTechCoverControlProfiles.SHUTTER.equals(SemanticFields.text(value, "profile"));
    }

    public static int nativeId(SemanticValue cover, Snapshot snapshot) throws IOException {
        Bound binding = binding(cover, snapshot);
        return nativeId(cover, binding);
    }
    private static int nativeId(SemanticValue cover, Bound binding) {
        int damage = SemanticFields.integer(SemanticFields.get(cover, "item"), "damage", -1);
        return binding.registration.itemId | (damage << 16);
    }
    public static NBTTagCompound configuration(SemanticValue cover, Snapshot snapshot) throws IOException {
        return encodeConfiguration(cover, resolveBinding(cover, snapshot));
    }
    private static NBTTagCompound encodeConfiguration(SemanticValue cover, Bound binding) throws IOException {
        SemanticValue configuration = SemanticFields.get(cover, "configuration");
        NBTBase body = binding.prepared.encode(SemanticFields.get(cover, "item"), configuration);
        int interval = SemanticFields.integer(cover, "tick_interval", -1);
        int addition = binding.prepared.encodeAddition(interval, body, configuration);
        if (addition < 0 || addition > 1200) throw gap("盖板实际调度间隔超出GT有限精确编码范围");
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger("tra", addition);
        tag.setTag("d", body);
        return tag;
    }
    private static Bound binding(SemanticValue cover, Snapshot snapshot) throws IOException {
        Bound binding = resolveBinding(cover, snapshot);
        // 宿主codec共同验证正文及调度的无损范围。
        encodeConfiguration(cover, binding);
        return binding;
    }
    private static Bound resolveBinding(SemanticValue cover, Snapshot snapshot) throws IOException {
        requireAvailable(snapshot);
        String problem = GregTechCoverState.entryProblem(cover, snapshot.profiles);
        if (!problem.isEmpty()) throw gap(problem);
        SemanticValue item = SemanticFields.get(cover, "item"); Material material = material(item);
        // 原生ID只保留item/damage，是否有独立正文承载标签由固定能力验证。
        if (material.damage > 32767) throw gap("GT原生盖板不能精确编码该damage");
        Bound binding = snapshot.find(material.identity, material.damage);
        if (binding == null || !binding.profile.equals(SemanticFields.text(cover, "profile"))) throw gap("命名盖板物品与固定配置族准入不符");
        return binding;
    }
    public static GregTechFacadeCoverBinding.Resolved facadeTarget(SemanticValue cover, Snapshot snapshot) throws IOException {
        Bound bound = binding(cover, snapshot);
        return GregTechFacadeCoverBinding.facadeTarget(bound.prepared, SemanticFields.get(cover, "item"));
    }
    public static Object texture(SemanticValue cover, boolean pipe, Snapshot snapshot) throws IOException {
        Bound binding = binding(cover, snapshot);
        return pipe ? binding.registration.pipeTexture : binding.registration.tileTexture;
    }
    /** 固定绑定只表达已核行为，原生现场许可仍在preflight实时检查。 */
    public enum SidePolicy { COMMON, BASIC, BRONZE, NON_FRONT, TRANSFORMER_NON_FRONT, NONE, UNAVAILABLE }
    static SidePolicy bindCommonSidePolicy(Object prototype) {
        String owner = sidePermissionOwner(prototype);
        if (owner.equals("gregtech.api.metatileentity.CommonMetaTileEntity")) return SidePolicy.COMMON;
        if (owner.equals("gregtech.api.metatileentity.implementations.MTEBasicMachine")) return SidePolicy.BASIC;
        if (owner.equals("gregtech.api.metatileentity.implementations.MTEBasicMachineBronze")) return SidePolicy.BRONZE;
        if (standardControllerSidePolicy(prototype) == SidePolicy.NON_FRONT
            && prototype.getClass().getName().equals("tectech.thing.metaTileEntity.multi.MTEActiveTransformer")) {
            try {
                GregTechMetaFacts.registry(prototype, "tectech.thing.metaTileEntity.multi.MTEActiveTransformer", 15300,
                    "multimachine.em.transformer", "主动变压器侧许可");
                return SidePolicy.TRANSFORMER_NON_FRONT;
            } catch (ReflectiveOperationException | IOException unavailable) {
                return SidePolicy.UNAVAILABLE;
            }
        }
        return SidePolicy.UNAVAILABLE;
    }
    static SidePolicy standardControllerSidePolicy(Object prototype) {
        return sidePermissionOwner(prototype).equals("gregtech.api.metatileentity.implementations.MTEMultiBlockBase")
            ? SidePolicy.NON_FRONT : SidePolicy.UNAVAILABLE;
    }
    private static String sidePermissionOwner(Object prototype) {
        try {
            return GregTechAbi.virtualOwner(prototype.getClass(), "allowCoverOnSide", boolean.class,
                ForgeDirection.class, ItemStack.class);
        } catch (ReflectiveOperationException missing) { return ""; }
    }
    public static void preflightInstallation(ForgeGregTechMachines.Definition definition, SemanticValue state, Snapshot snapshot) throws IOException {
        preflightInstallation(definition.prototype(), state, snapshot, definition.profiles.coverSidePolicy);
    }
    /** 原位配置只检查即将成为正面的世界侧。目标省略covers时使用完整现场附件。 */
    public static String retainedFrontProblem(ForgeGregTechMachines.Definition definition, SemanticValue before,
        SemanticValue target) {
        if (!excludesFront(definition.profiles.coverSidePolicy)) return "";
        String previous = controllerFront(before, definition.profiles.coverSidePolicy), next = controllerFront(target, definition.profiles.coverSidePolicy);
        if (next == null || next.equals(previous)) return "";
        SemanticValue covers = SemanticFields.get(target, "covers");
        if (covers == null) covers = SemanticFields.get(before, "covers");
        return SemanticFields.get(covers, next) == null ? "" : controllerFrontProblem(next);
    }

    /** 完整替换时无正式附件目标可写回，不能借原生重建悄悄删掉同机新正面的现场附件。 */
    static void preflightRetainedFrontOnReplacement(TileEntity previous, ForgeGregTechMachines.Definition definition,
        SemanticValue target) throws IOException {
        if (!excludesFront(definition.profiles.coverSidePolicy) || SemanticFields.get(target, "covers") != null) return;
        String next = controllerFront(target, definition.profiles.coverSidePolicy);
        int side = GregTechCoverState.SIDES.indexOf(next);
        if (side < 0) throw gap("GT控制器缺少合法目标正面");
        ForgeDirection direction = ForgeDirection.getOrientation(side);
        Object current = invoke(previous, "getFrontFacing", new Class<?>[0]);
        if (!(current instanceof ForgeDirection) || current == ForgeDirection.UNKNOWN) throw gap("GT控制器现场正面无效");
        if (current != direction && validCoverAt(previous, direction) != null) throw gap(controllerFrontProblem(next));
    }

    private static String controllerFrontProblem(String side) { return "GT控制器的新正面不能保留盖板：" + side; }

    private static boolean excludesFront(SidePolicy policy) {
        return policy == SidePolicy.NON_FRONT || policy == SidePolicy.TRANSFORMER_NON_FRONT;
    }
    private static String controllerFront(SemanticValue state, SidePolicy policy) {
        if (policy == SidePolicy.TRANSFORMER_NON_FRONT) return SemanticFields.text(state, "facing");
        return SemanticFields.text(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles.values(state,
            club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAlignmentProfile.ID), "forward");
    }

    /** 通用载体沿已核基类事实；机器用途沿固定Binding策略，按目标朝向预检。 */
    public static void preflightInstallation(Object prototype, SemanticValue state, Snapshot snapshot) throws IOException {
        preflightInstallation(prototype, state, snapshot, bindCommonSidePolicy(prototype));
    }
    private static void preflightInstallation(Object prototype, SemanticValue state, Snapshot snapshot, SidePolicy policy) throws IOException {
        SemanticValue values = covers(state, snapshot);
        if (values == null || values.propertyValues().isEmpty()) return;
        for (Map.Entry<String, SemanticValue> side : values.propertyValues().entrySet())
            preflightSide(prototype, state, side.getKey(), binding(side.getValue(), snapshot), policy);
    }
    private static void preflightSide(Object prototype, SemanticValue state, String side, Bound binding, SidePolicy policy) throws IOException {
        if (policy == SidePolicy.UNAVAILABLE) throw gap("机器自定义盖板侧许可尚未准入");
        if (policy == SidePolicy.NONE) throw gap("该机器禁止安装盖板");
        boolean basic = policy == SidePolicy.BASIC, bronze = policy == SidePolicy.BRONZE;
        String main = excludesFront(policy)
            ? controllerFront(state, policy)
            : SemanticFields.text(state, "main_facing");
        if ((basic || bronze || excludesFront(policy)) && !GregTechCoverState.SIDES.contains(main)) throw gap("机器盖板侧许可需要明确目标朝向");
        binding.prepared.preflightPrototype(prototype);
        if (excludesFront(policy) && side.equals(main)
            || bronze && !binding.registration.primitive || (basic || bronze) && side.equals(main) && !binding.registration.guiClickable)
            throw gap("该盖板不允许安装在目标机器侧面：" + side);
    }
    /** covers缺席保留附件；首写前核原始请求，不让归一剥离掩盖相互冲突的明确意图。 */
    static void preflightDerivedConfiguration(Object host, SemanticValue state, Snapshot snapshot) throws IOException {
        SemanticValue retained = preflightRetainedCarrier(host, snapshot);
        SemanticValue wanted = SemanticFields.get(state, "covers");
        if (wanted != null) {
            SemanticValue values = covers(state, snapshot);
            for (SemanticValue next : values.propertyValues().values())
                resolveBinding(next, snapshot).prepared.preflightConfiguration(host, SemanticFields.get(next, "configuration"));
        if (host instanceof TileEntity && GregTechLoadedTiles.installed((TileEntity) host)) {
                TileEntity tile = (TileEntity) host;
                GregTechRegulatorConnections.check(tile.getWorldObj(), tile.xCoord, tile.yCoord, tile.zCoord,
                    nativeRegulatorSides(host) | boundRegulatorSides(covers(state, snapshot), snapshot));
            }
            return;
        }
        SemanticValue ownership = SemanticValue.properties(SemanticValue.property("covers", retained));
        if (GregTechCoverState.hasWorkController(ownership) && (SemanticFields.get(state, "work_allowed") != null
            || SemanticFields.get(SemanticFields.get(state, "properties"), "mWorks") != null))
            throw gap("目标未声明covers，将保留现场工作控制盖板；不能同时声明work_allowed，请明确盖板目标");
        String conflict = GregTechCoverState.retainedOutputProblem(state, ownership);
        if (!conflict.isEmpty()) throw gap(conflict);
    }
    /** 完整恢复候选由宿主先原生构造；安装前用固定绑定核对显式目标与六面的实际附件。 */
    static void preflightReplacementCandidate(Object host, SemanticValue state, ForgeGregTechMachines.Definition definition) throws IOException {
        Snapshot snapshot = definition.covers;
        SemanticValue wanted = covers(state, snapshot);
        if (wanted == null) {
            preflightRetainedCarrier(host, snapshot);
            return;
        }
        if (!isCarrier(host)) throw gap("GT盖板完整恢复缺少正确候选载体");
        if (excludesFront(definition.profiles.coverSidePolicy)) {
            String front = controllerFront(state, definition.profiles.coverSidePolicy);
            if (definition.profiles.coverSidePolicy == SidePolicy.TRANSFORMER_NON_FRONT) {
                int expectedFront = GregTechCoverState.SIDES.indexOf(front);
                if (expectedFront < 0 || invoke(host, "getFrontFacing", new Class<?>[0]) != ForgeDirection.getOrientation(expectedFront))
                    throw gap("主动变压器候选原生正面与目标不符");
            }
            if (SemanticFields.get(wanted, front) != null) throw gap(controllerFrontProblem(front));
        }
        for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
            Object current = validCoverAt(host, side);
            String sideName = GregTechCoverState.SIDES.get(side.ordinal());
            SemanticValue expected = SemanticFields.get(wanted, sideName);
            if (expected == null) {
                if (current != null) throw gap("完整恢复候选出现目标未声明的盖板：" + side);
                continue;
            }
            Bound binding = resolveBinding(expected, snapshot);
            if (binding.prepared.requiresRestoreSideCheck())
                preflightSide(definition.prototype(), state, sideName, binding, definition.profiles.coverSidePolicy);
            if (current == null || readNativeId(current) != nativeId(expected, binding))
                throw gap("完整恢复候选缺少目标盖板：" + side);
            if (definition.profiles.coverSidePolicy == SidePolicy.TRANSFORMER_NON_FRONT
                && !(Boolean) invoke(host, "allowCoverOnSide", new Class<?>[] { ForgeDirection.class, ItemStack.class }, side, stack(expected, binding)))
                throw gap("主动变压器候选拒绝目标侧盖板");
            preflightObservedBinding(host, current, binding, "完整恢复候选盖板的确切实现偏离固定注册");
            binding.prepared.preflightConfiguration(host, SemanticFields.get(expected, "configuration"));
        }
    }

    /** 新机器首写前用真实安装格核对；不加载邻区块，不修改原生管道。 */
    public static void preflightPlacement(World world, int x, int y, int z, SemanticValue state, Snapshot snapshot) throws IOException {
        GregTechRegulatorConnections.check(world, x, y, z, boundRegulatorSides(covers(state, snapshot), snapshot));
    }
    private static int boundRegulatorSides(SemanticValue values, Snapshot snapshot) throws IOException {
        if (values == null) return 0;
        int sides = 0;
        for (Map.Entry<String, SemanticValue> side : values.propertyValues().entrySet()) {
            Bound bound = resolveBinding(side.getValue(), snapshot);
            if (GregTechRegulatorConnections.regulator(bound.registration.facts.nativeType))
                sides |= 1 << GregTechCoverState.SIDES.indexOf(side.getKey());
        }
        return sides;
    }
    private static int nativeRegulatorSides(Object host) throws IOException {
        if (!isCarrier(host)) return 0;
        int sides = 0;
        for (int side = 0; side < GregTechCoverState.SIDES.size(); side++) {
            Object cover = validCoverAt(host, ForgeDirection.getOrientation(side));
            if (cover != null && GregTechRegulatorConnections.regulator(cover.getClass())) sides |= 1 << side;
        }
        return sides;
    }

    /** 单格生存动作只拆除已证实的原生快门，并以实物核对退料。 */
    public static boolean removableShutter(SemanticValue cover, Snapshot snapshot) throws IOException {
        return nativeShutter(cover, snapshot);
    }

    public static final class ShutterRemoval {
        private final GregTechPipeCoverHandling pipes;
        private final TileEntity tile;
        private final ForgeDirection side;
        private final Object cover;
        private final SemanticValue target;
        private final ItemStack stack;
        private final Material material;

        private ShutterRemoval(GregTechPipeCoverHandling pipes, TileEntity tile, ForgeDirection side, Object cover,
            SemanticValue target, ItemStack stack, Material material) {
            this.pipes = pipes;
            this.tile = tile;
            this.side = side;
            this.cover = cover;
            this.target = target;
            this.stack = stack;
            this.material = material;
        }

        public Material detach() throws IOException {
            pipes.detachShutter(tile, side, cover, target, stack);
            return material;
        }

        public void finish() throws IOException { pipes.finishShutterRemoval(tile, side, target); }
    }

    public static ShutterRemoval prepareShutterRemoval(TileEntity tile, int side, SemanticValue old, SemanticValue target,
        Snapshot snapshot) throws IOException {
        Bound bound = binding(old, snapshot);
        if (!NATIVE_SHUTTER.equals(bound.prepared.implementation())) throw gap("局部动作只能拆除固定快门");
        ForgeDirection direction = ForgeDirection.getOrientation(side);
        Object current = validCoverAt(tile, direction);
        if (current == null || readNativeId(current) != nativeId(old, bound)) throw gap("待拆快门与现场身份不符");
        preflightObservedBinding(tile, current, bound, "待拆快门与固定注册不符");
        ItemStack expected = stack(old, bound);
        GregTechPipeCoverHandling pipes = GregTechControlCoverBindings.pipes(bound.prepared);
        pipes.preflightShutterRemoval(tile, direction, current, target, expected);
        return new ShutterRemoval(pipes, tile, direction, current, target, expected, material(SemanticFields.get(old, "item")));
    }

    public static void preflight(Object host, int side, SemanticValue cover, Snapshot snapshot) throws IOException {
        preflight(host, side, cover, snapshot, null);
    }

    public static void preflight(Object host, int side, SemanticValue cover, Snapshot snapshot, ShutterRemoval removal) throws IOException {
        Bound binding = binding(cover, snapshot);
        ForgeDirection direction = ForgeDirection.getOrientation(side);
        binding.prepared.preflightCarrier(host);
        binding.prepared.preflightConfiguration(host, SemanticFields.get(cover, "configuration"));
        ItemStack item = stack(cover, binding);
        if (!isCarrier(host)) throw gap("GT盖板当前载体无效");
        Object current = validCoverAt(host, direction);
        if (removal != null && (removal.tile != host || removal.side != direction || removal.cover != current))
            throw gap("快门预检目标已经改变");
        boolean existing = current != null && removal == null;
        if (existing && (readNativeId(current) != nativeId(cover, snapshot) || !exactClass(current, binding)))
            throw gap("现场已有异类盖板，保留原附件");
        if (existing) binding.prepared.preflightObserved(current);
        if (isChestBinding(binding)) GregTechChestCoverBinding.plan(existing ? current : null, cover, snapshot.itemNames);
        GregTechMetricsCoverBinding.Prepared metrics = GregTechMetricsCoverBinding.metrics(binding.prepared);
        if (!existing && metrics != null && !metrics.canPlace(host, direction, item)) throw gap("指标发射器需要允许监控的现场机器");
        if (!existing && host instanceof TileEntity && GregTechRegulatorConnections.regulator(binding.registration.facts.nativeType)) {
            TileEntity tile = (TileEntity) host;
            GregTechRegulatorConnections.checkSide(tile.getWorldObj(), tile.xCoord, tile.yCoord, tile.zCoord, direction);
        }
        try {
            if (type(REGISTRY).getMethod("getCoverPlacer", ItemStack.class).invoke(null, item) != binding.registration.placer) throw gap("盖板放置注册已变化，旧作业保留固定能力缺口");
        } catch (ReflectiveOperationException missing) { throw gap("盖板放置注册ABI不可读"); }
        // 同件配置仍重核注册身份和侧许可；新增predicate会把自身也计入唯一性，只在真正新增时执行。
        if (!(Boolean) invoke(host, "allowCoverOnSide", new Class<?>[] { ForgeDirection.class, ItemStack.class }, direction, item)
            || !existing && !(Boolean) invoke(binding.registration.placer, "isCoverPlaceable", new Class<?>[] { ForgeDirection.class, ItemStack.class, type(HOST) }, direction, item, host))
            throw gap("GT盖板当前不允许安装于该机器侧面");
    }
    /** 与官方CoverPlacer相同的attach+onPlayerAttach；由固定Prepared构造，不调用后续未知注册工厂。 */
    public static void apply(Object host, int side, SemanticValue cover, Snapshot snapshot, net.minecraft.entity.player.EntityPlayer actor,
        List<Material> returned) throws IOException {
        Bound binding = binding(cover, snapshot);
        ForgeDirection direction = ForgeDirection.getOrientation(side);
        binding.prepared.preflightConfiguration(host, SemanticFields.get(cover, "configuration"));
        Object current = validCoverAt(host, direction);
        GregTechChestCoverBinding.Fill cargo = isChestBinding(binding) ? GregTechChestCoverBinding.plan(current, cover, snapshot.itemNames) : null;
        GregTechMetricsCoverBinding.Prepared metrics = GregTechMetricsCoverBinding.metrics(binding.prepared);
        if (current == null) {
            ItemStack item = stack(cover, binding);
            current = binding.prepared.create(item, direction, host);
            if (metrics != null) {
                GregTechMetricsCoverBinding.Installation installation = metrics.prepareInstall(host, current);
                invoke(host, "attachCover", new Class<?>[] { type(COVER) }, current);
                club.heiqi.qz_architect.core.instance.MaterialContainer.Key card = metrics.apply(host, current, installation);
                returned.add(new Material(card.identity, card.damage, 1, card.tag()));
                applyCoverConfiguration(current, binding, cover, configuration(cover, snapshot), true);
            } else {
                if (cargo == null) applyCoverConfiguration(current, binding, cover, configuration(cover, snapshot), false);
                invoke(host, "attachCover", new Class<?>[] { type(COVER) }, current);
                invoke(current, "onPlayerAttach", new Class<?>[] { net.minecraft.entity.player.EntityPlayer.class, ItemStack.class }, actor, item);
            }
        } else {
            if (readNativeId(current) != nativeId(cover, snapshot) || !exactClass(current, binding)) throw gap("现场盖板在应用前发生变化");
            binding.prepared.preflightObserved(current);
            if (cargo == null) {
                NBTTagCompound next = configuration(cover, snapshot);
                if (binding.prepared.retainsBinaryLegacyMarker())
                    retainLegacyMarker(GregTechCoverObservation.require(binding.prepared).save(current), next);
                applyCoverConfiguration(current, binding, cover, next, true);
            }
        }
        if (cargo != null) GregTechChestCoverBinding.fill(current, cargo);
        binding.prepared.afterApplyCover(host, current, SemanticFields.get(cover, "configuration"));
        binding.prepared.afterApply(host);
        invoke(host, "issueCoverUpdate", new Class<?>[] { ForgeDirection.class }, direction);
        invoke(host, "issueTileUpdate", new Class<?>[0]);
        invoke(host, "issueBlockUpdate", new Class<?>[0]);
    }
    private static void applyCoverConfiguration(Object cover, Bound binding, SemanticValue state, NBTTagCompound tag, boolean existing) throws IOException {
        if (binding.prepared.defersNativeBodyOnCandidate()) {
            tag.removeTag("d");
            binding.prepared.writeDeferredBody(cover, SemanticFields.get(state, "configuration"), existing);
        }
        invoke(cover, "readFromNbt", new Class<?>[] { NBTTagCompound.class }, tag);
    }
    /** 所有原生load之后、正式回证之前同步本地实例缓存；缺席covers沿保留语义读现有正文。 */
    private static void refreshReloadedCovers(Object host, SemanticValue state, Snapshot snapshot) throws IOException {
        if (!isCarrier(host)) return;
        SemanticValue desired = covers(state, snapshot);
        for (int side = 0; side < GregTechCoverState.SIDES.size(); side++) {
            Object current = validCoverAt(host, ForgeDirection.getOrientation(side));
            if (current == null) continue;
            Bound bound = snapshot.find(readNativeId(current));
            if (bound == null || !bound.prepared.requiresAfterReload()) continue;
            preflightObservedBinding(host, current, bound, "原生load后盖板实现偏离固定注册");
            SemanticValue wanted = SemanticFields.get(desired, GregTechCoverState.SIDES.get(side));
            if (wanted != null && (nativeId(wanted, snapshot) != readNativeId(current) || !exactClass(current, binding(wanted, snapshot))))
                throw new IOException("原生load后盖板身份与正式目标不符");
            // 未声明覆盖的正文属于现场；仍由固定观察保存/解码，不从缓存推断正式配置。
            SemanticValue configuration = wanted == null ? SemanticFields.get(
                observeCover(host, current, GregTechCoverState.SIDES.get(side), snapshot, SemanticValue.properties(), true), GregTechCoverState.SIDES.get(side)) : wanted;
            bound.prepared.afterApplyCover(host, current, SemanticFields.get(configuration, "configuration"));
        }
    }
    private static boolean isChestBinding(Bound bound) {
        return club.heiqi.qz_architect.gtnh.content.gregtech.GregTechChestCoverProfile.ID.equals(bound.profile);
    }
    private static ItemStack stack(SemanticValue cover, Bound binding) throws IOException {
        return binding.prepared.stack(binding.registration.item, SemanticFields.get(cover, "item"));
    }
    static Object validCoverAt(Object host, ForgeDirection side) throws IOException {
        Object cover = invoke(host, "getCoverAtSide", new Class<?>[] { ForgeDirection.class }, side);
        return cover != null && (Boolean) invoke(cover, "isValid", new Class<?>[0]) ? cover : null;
    }
    // 有货盖板保留在现场。蓝图捕获仍沿既有原始来源合同，由正式空箱解码单独报告能力缺口。
    private static void requireEmptyChest(Object cover) throws IOException {
        if (GregTechChestCoverBinding.isChest(cover)) GregTechChestCoverBinding.requireEmpty(cover);
    }

    private static int readNativeId(Object cover) throws IOException {
        return ((Number) invoke(cover, "getCoverID", new Class<?>[0])).intValue();
    }
    // 读取方按各自合同决定是否查绑定、跳过未知项或保存正文；已选择的绑定仍先核载体刷新能力。
    private static void preflightObservedBinding(Object host, Object cover, Bound bound, String problem) throws IOException {
        checkObservedType(cover, bound, problem);
        bound.prepared.preflightCarrier(host);
        bound.prepared.preflightObserved(cover);
    }
    private static void checkObservedType(Object cover, Bound bound, String problem) throws IOException {
        if (bound == null || !exactClass(cover, bound)) throw gap(problem);
    }
    private static boolean exactClass(Object cover, Bound binding) {
        return cover.getClass() == binding.registration.facts.nativeType;
    }
    public static boolean isCarrier(Object host) {
        if (host == null) return false;
        for (Class<?> type = host.getClass(); type != null; type = type.getSuperclass())
            if (type.getName().equals("gregtech.api.metatileentity.CoverableTileEntity")) return true;
        return false;
    }
    private static Class<?> type(String name) throws IOException {
        try { return Class.forName(name); } catch (ClassNotFoundException missing) { throw gap("GT盖板ABI类型缺席：" + name); }
    }
    static Object invoke(Object target, String name, Class<?>[] arguments, Object... values) throws IOException {
        try { return target.getClass().getMethod(name, arguments).invoke(target, values); }
        catch (java.lang.reflect.InvocationTargetException failure) { throw new IOException("GT盖板公开方法执行失败：" + name, failure.getCause()); }
        catch (ReflectiveOperationException missing) { throw gap("GT盖板公开ABI缺席：" + name); }
    }
    private static String key(String name, int damage) { return name + "#" + damage; }
    private static void requireAvailable(Snapshot snapshot) throws IOException {
        if (!snapshot.problem.isEmpty()) throw gap(snapshot.problem);
        if (snapshot.mappingGeneration != mappingGeneration) throw gap("GT盖板捕获物品映射已失效，旧作业保留命名语义并反馈宿主缺口");
    }
    private static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
