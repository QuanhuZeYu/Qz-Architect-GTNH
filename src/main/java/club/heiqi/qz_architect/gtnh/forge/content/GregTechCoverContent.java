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
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.event.FMLModIdMappingEvent;
import cpw.mods.fml.common.ModContainer;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.material.MaterialDemand;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCoverProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCoverControlProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCoverState;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeInventoryMaterialItems;

/** GT265准入仅在loadComplete探测一次；后台新捕获解析保存数据，不调用工厂或接触世界。 */
public final class GregTechCoverContent {
    private static final String REGISTRY = "gregtech.api.covers.CoverRegistry", COVER = "gregtech.common.covers.Cover", HOST = "gregtech.api.interfaces.tileentity.ICoverable";
    private static long revision;
    private static volatile long mappingGeneration;
    private static Snapshot eventSnapshot;
    private static java.util.function.Consumer<Snapshot> publication;
    private GregTechCoverContent() {}
    public static final class Snapshot {
        public final GregTechCoverProfiles.Snapshot profiles;
        public final long revision, mappingGeneration;
        public final String problem;
        private final long nativeRevision;
        private final GregTechCoverBindings.Snapshot bindings;
        private final Map<String, Registration> registrations;
        private final Map<String, Bound> entries;
        private final Map<Integer, String> names;
        // 同次FML数字映射发布闭包：机器与盖板共同固定此表，不限于盖板物品。
        private final GregTechItemNames itemNames;
        GregTechItemNames itemNames() { return itemNames; }
        private final GregTechFluidFacts fluidFacts;
        GregTechFluidFacts fluidFacts() { return fluidFacts; }
        private Snapshot(GregTechCoverProfiles.Snapshot profiles, long nativeRevision, long generation, String problem,
            GregTechCoverBindings.Snapshot bindings, Map<String, Registration> registrations, Map<String, Bound> entries, Map<Integer, String> names, GregTechItemNames items, GregTechFluidFacts fluids) {
            this.profiles = profiles; this.nativeRevision = nativeRevision; this.mappingGeneration = generation; this.problem = problem;
            this.bindings = bindings; this.revision = Math.addExact(nativeRevision, bindings.revision());
            this.itemNames = java.util.Objects.requireNonNull(items);
            this.fluidFacts = java.util.Objects.requireNonNull(fluids);
            this.registrations = Collections.unmodifiableMap(new HashMap<>(registrations));
            this.entries = Collections.unmodifiableMap(new HashMap<>(entries)); this.names = Collections.unmodifiableMap(new HashMap<>(names));
        }
        private Snapshot(Snapshot previous, GregTechCoverProfiles.Snapshot profiles) {
            this.profiles = profiles; this.nativeRevision = previous.nativeRevision; this.revision = previous.revision;
            this.mappingGeneration = previous.mappingGeneration; this.problem = previous.problem; this.bindings = previous.bindings;
            this.registrations = previous.registrations; this.entries = previous.entries; this.names = previous.names; this.itemNames = previous.itemNames; this.fluidFacts = previous.fluidFacts;
        }
        private Bound find(String name, int damage) {
            String exact = key(name, damage);
            return entries.containsKey(exact) ? entries.get(exact) : entries.get(key(name, 32767));
        }
        private Bound find(int id) { return find(names.get(id & 65535), id >>> 16); }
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
        ModContainer mod = Loader.instance().getIndexedModList().get("gregtech");
        return mod != null && "5.09.54.265".equals(mod.getVersion());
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
            if (!targetVersion()) return remember(compose(profiles, next, mappingGeneration, "当前宿主缺少GT5.09.54.265盖板ABI", bindings, registrations, names, items, fluids));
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
                return remember(compose(profiles, next, mappingGeneration, "GT265盖板注册表ABI不可用：" + missing.getClass().getSimpleName(), bindings, Collections.emptyMap(), Collections.emptyMap(), items, fluids));
            }
        }
    }
    private static Snapshot compose(GregTechCoverProfiles.Snapshot profiles, long nativeRevision, long generation, String problem,
        GregTechCoverBindings.Snapshot bindings, Map<String, Registration> registrations, Map<Integer, String> names, GregTechItemNames items, GregTechFluidFacts fluids) throws IOException {
        Map<String, Bound> entries = new HashMap<>();
        for (Map.Entry<String, Registration> raw : registrations.entrySet()) {
            Registration registration = raw.getValue(); entries.put(raw.getKey(), null);
            if (registration.facts == null) continue;
            GregTechCoverBindings.Entry prepared = bindings.prepare(registration.facts.withResources(items, fluids));
            if (prepared != null) entries.put(raw.getKey(), new Bound(registration, prepared));
        }
        return new Snapshot(profiles, nativeRevision, generation, problem, bindings, registrations, entries, names, items, fluids);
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
    /** 新捕获使用当前发布表；旧SOURCE即使数字恰好相同，也不能解释为当前物品。 */
    public static SemanticValue captureInput(NBTTagCompound source, boolean captured, Snapshot snapshot) throws IOException {
        if (!captured) {
            if (!source.hasKey("gt.covers")) return null;
            if (!source.hasKey("gt.covers", 9) || ((NBTTagList) source.getTag("gt.covers")).tagCount() != 0)
                throw gap("旧GT盖板数字来源缺少捕获时命名事实");
            return SemanticValue.properties();
        }
        return captureFresh(source, snapshot);
    }
    /** 捕获能力缺口保留在当前记录；来源由原链独立留存，不用异常中止整批内容。 */
    public static SemanticValue captureState(SemanticValue state, NBTTagCompound source, boolean captured, Snapshot snapshot) throws IOException {
        try {
            if (!captured && SemanticFields.get(state, "covers") != null) {
                // 历史SOURCE仅作备份；已有正式盖板无论合法与否，都不能被原始列表覆盖或洗白。
                String problem = GregTechCoverState.problem(state, snapshot.profiles);
                if (!problem.isEmpty()) throw gap(problem);
                return state;
            }
            SemanticValue values = captureInput(source, captured, snapshot);
            return values == null ? state : GregTechCoverState.normalize(SemanticFields.with(state, "covers", values));
        } catch (ForgeBlockContent.HostEncodingGap gap) {
            return SemanticFields.with(state, "semantic_gap", SemanticValue.text(gap.getMessage()));
        }
    }
    public static SemanticValue captureFresh(NBTTagCompound source, Snapshot snapshot) throws IOException {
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
            SemanticValue item = namedItem(binding.registration.identity, tag.getInteger("id") >>> 16);
            covers = SemanticFields.with(covers, GregTechCoverState.SIDES.get(side), decode(binding, item, tag));
        }
        return covers;
    }
    /** 现场读取限宿主线程；保存方法只对当前固定Prepared已准入的确切类调用。 */
    public static SemanticValue observe(TileEntity tile, Snapshot snapshot) throws IOException {
        requireAvailable(snapshot);
        if (!isCarrier(tile)) throw gap("当前TileEntity不提供GT盖板载体");
        Object host = tile;
        SemanticValue result = SemanticValue.properties();
        for (int side = 0; side < 6; side++) {
            Object cover = invoke(host, "getCoverAtSide", new Class<?>[] { ForgeDirection.class }, ForgeDirection.getOrientation(side));
            if (cover == null || !(Boolean) invoke(cover, "isValid", new Class<?>[0])) continue;
            int nativeId = ((Number) invoke(cover, "getCoverID", new Class<?>[0])).intValue();
            Bound binding = snapshot.find(nativeId);
            if (binding == null || !exactClass(cover, binding)) throw gap("现场盖板不在当前固定准入快照内");
            // 固定Prepared同时核载体刷新能力；未知管道不能借现场观察绕过准入。
            binding.prepared.preflightCarrier(tile);
            NBTTagCompound saved = (NBTTagCompound) invoke(cover, "writeToNBT", new Class<?>[] { NBTTagCompound.class }, new NBTTagCompound());
            SemanticValue item = namedItem(binding.registration.identity, nativeId >>> 16);
            result = SemanticFields.with(result, GregTechCoverState.SIDES.get(side), decode(binding, item, saved));
        }
        return result;
    }
    private static SemanticValue decode(Bound binding, SemanticValue item, NBTTagCompound tag) throws IOException {
        if (!tag.hasKey("tra", 3) || !tag.hasKey("d")) throw gap("GT来源盖板缺少明确调度或配置数据");
        int addition = tag.getInteger("tra");
        if (addition < 0 || addition > 1200) throw gap("GT盖板调度会被原生裁剪");
        int interval = Math.addExact(binding.prepared.minimumTickRate(), addition);
        SemanticValue configuration = binding.prepared.decode(tag.getTag("d"));
        return SemanticValue.properties(SemanticValue.property("item", item), SemanticValue.property("profile", SemanticValue.text(binding.profile)),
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
        if (covers != null) for (SemanticValue cover : covers.propertyValues().values()) result.add(material(SemanticFields.get(cover, "item")));
        return Collections.unmodifiableList(result);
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
        SemanticValue covers = covers(state, table);
        if (covers == null) return null;
        NBTTagList result = encode(state, table);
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
    static void checkReplacementRemoval(ForgeBlockContent.RestoreContext context, Snapshot snapshot) throws IOException {
        preflightRetainedCarrier(context.previous, snapshot);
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
            Object cover = invoke(tile, "getCoverAtSide", new Class<?>[] {ForgeDirection.class}, ForgeDirection.getOrientation(side));
            if (cover == null || !(Boolean) invoke(cover, "isValid", new Class<?>[0])) continue;
            boolean shutterType = false;
            for (Class<?> type = cover.getClass(); type != null; type = type.getSuperclass())
                if (NATIVE_SHUTTER.equals(type.getName())) shutterType = true;
            if (!shutterType) continue;
            Bound bound = snapshot.find(((Number) invoke(cover, "getCoverID", new Class<?>[0])).intValue());
            if (bound == null || !exactClass(cover, bound) || !NATIVE_SHUTTER.equals(bound.prepared.implementation()))
                throw gap("现场管道快门不属于当前固定绑定");
            return true;
        }
        return false;
    }

    /** 固定Prepared先授予保存/原decode包络，取得共同工作区资格后才执行原生保存。 */
    private static SemanticValue replacementCovers(TileEntity tile, Snapshot snapshot) throws IOException {
        requireAvailable(snapshot);
        if (!GregTechPipeCoverHandling.isPipe(tile) || !isCarrier(tile)) throw gap("管道替换盖板观察需要原管道载体");
        SemanticValue result = SemanticValue.properties();
        for (int side = 0; side < 6; side++) {
            Object cover = invoke(tile, "getCoverAtSide", new Class<?>[] {ForgeDirection.class}, ForgeDirection.getOrientation(side));
            if (cover == null || !(Boolean) invoke(cover, "isValid", new Class<?>[0])) continue;
            int id = ((Number) invoke(cover, "getCoverID", new Class<?>[0])).intValue();
            Bound bound = snapshot.find(id);
            if (bound == null || !exactClass(cover, bound)) throw gap("管道替换含未知盖板实现");
            bound.prepared.preflightCarrier(tile);
            GregTechCoverObservation.Fixed observation = GregTechCoverObservation.require(bound.prepared);
            observation.preflight(cover);
            // namedItem只新增identity的TEXT引用；按原语义计量先报价，未知provider不借类名取得资格。
            long itemBytes = Math.addExact(namedItem("", id >>> 16).memoryBytes(), Math.multiplyExact(2L, bound.registration.identity.length()));
            if (itemBytes > 65536 || SemanticValue.text(bound.profile).memoryBytes() > 65536)
                throw gap("管道替换盖板物品或profile身份超过64KiB");
            SemanticValue item = namedItem(bound.registration.identity, id >>> 16);
            long maximum = observation.maximumCover(item, bound.profile).memoryBytes();
            String sideName = GregTechCoverState.SIDES.get(side);
            long entryBytes = Math.addExact(maximum, Math.addExact(128L, Math.multiplyExact(2L, sideName.length())));
            if (entryBytes > COVER_WINDOW_BYTES - result.memoryBytes()) throw gap("管道替换盖板观察报价超过512KiB");
            // token旧/目标与当前观察各留一窗口；with的旧Map、Property数组和新Map再各按完整窗口保守计入scratch。
            long workspace = Math.addExact(observation.workspaceBytes(maximum), Math.multiplyExact(COVER_WINDOW_BYTES, 3L));
            if (workspace > REPLACEMENT_WORKSPACE_BYTES - Math.multiplyExact(COVER_WINDOW_BYTES, 3L))
                throw gap("管道替换盖板保存与解码报价超过共同4MiB工作区");
            NBTTagCompound saved = observation.save(cover);
            SemanticValue decoded = decode(bound, item, saved);
            if (decoded.memoryBytes() > maximum) throw gap("盖板原decode偏离所属观察包络");
            result = SemanticFields.with(result, sideName, decoded);
            if (result.memoryBytes() > COVER_WINDOW_BYTES) throw gap("管道替换盖板观察超过512KiB");
        }
        return result;
    }
    /** 完整恢复也先消费已知固定模块的载体准入；仅看六面身份，不保存或推进原生盖板。 */
    private static SemanticValue preflightRetainedCarrier(Object host, Snapshot snapshot) throws IOException {
        SemanticValue retained = SemanticValue.properties();
        if (!isCarrier(host)) return retained;
        requireAvailable(snapshot);
        for (int side = 0; side < 6; side++) {
            Object cover = invoke(host, "getCoverAtSide", new Class<?>[] {ForgeDirection.class}, ForgeDirection.getOrientation(side));
            if (cover == null || !(Boolean) invoke(cover, "isValid", new Class<?>[0])) continue;
            Bound bound = snapshot.find(((Number) invoke(cover, "getCoverID", new Class<?>[0])).intValue());
            if (bound == null) continue; // 未知实现仍沿原有完整恢复能力判定，不在此增设通用准入。
            if (!exactClass(cover, bound)) throw gap("保留盖板确切实现偏离固定注册");
            bound.prepared.preflightCarrier(host);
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
        int damage = SemanticFields.integer(SemanticFields.get(cover, "item"), "damage", -1);
        return binding.registration.itemId | (damage << 16);
    }
    public static NBTTagCompound configuration(SemanticValue cover, Snapshot snapshot) throws IOException {
        Bound binding = binding(cover, snapshot);
        NBTTagCompound tag = new NBTTagCompound();
        int interval = SemanticFields.integer(cover, "tick_interval", -1);
        long addition = (long) interval - binding.prepared.minimumTickRate();
        if (addition < 0 || addition > 1200) throw gap("盖板实际调度间隔超出GT265有限精确编码范围");
        tag.setInteger("tra", (int) addition);
        tag.setTag("d", binding.prepared.encode(SemanticFields.get(cover, "configuration")));
        return tag;
    }
    private static Bound binding(SemanticValue cover, Snapshot snapshot) throws IOException {
        requireAvailable(snapshot);
        SemanticValue state = SemanticValue.properties(SemanticValue.property("covers", SemanticValue.properties(SemanticValue.property("down", cover))));
        String problem = GregTechCoverState.problem(state, snapshot.profiles);
        if (!problem.isEmpty()) throw gap(problem);
        SemanticValue item = SemanticFields.get(cover, "item"); Material material = material(item);
        // 原生ID只保留item/damage，完整标签仍参与材料键；不能以安装剥标签伪装成功。
        if (material.data() != null || material.damage > 32767) throw gap("GT原生盖板存储不能完整表达该物品标签或damage");
        Bound binding = snapshot.find(material.identity, material.damage);
        if (binding == null || !binding.profile.equals(SemanticFields.text(cover, "profile"))) throw gap("命名盖板物品与固定配置族准入不符");
        // 宿主codec独立验证其无损范围，纯profile合法不代表当前原生编码能表达。
        binding.prepared.encode(SemanticFields.get(cover, "configuration"));
        return binding;
    }
    public static Object texture(SemanticValue cover, boolean pipe, Snapshot snapshot) throws IOException {
        Bound binding = binding(cover, snapshot);
        return pipe ? binding.registration.pipeTexture : binding.registration.tileTexture;
    }
    /** 固定绑定只表达已核行为，原生现场许可仍在preflight实时检查。 */
    public enum SidePolicy { COMMON, BASIC, BRONZE, NON_FRONT, NONE, UNAVAILABLE }
    static SidePolicy bindCommonSidePolicy(Object prototype) {
        String owner = sidePermissionOwner(prototype);
        if (owner.equals("gregtech.api.metatileentity.CommonMetaTileEntity")) return SidePolicy.COMMON;
        if (owner.equals("gregtech.api.metatileentity.implementations.MTEBasicMachine")) return SidePolicy.BASIC;
        if (owner.equals("gregtech.api.metatileentity.implementations.MTEBasicMachineBronze")) return SidePolicy.BRONZE;
        return SidePolicy.UNAVAILABLE;
    }
    static SidePolicy standardControllerSidePolicy(Object prototype) {
        return sidePermissionOwner(prototype).equals("gregtech.api.metatileentity.implementations.MTEMultiBlockBase")
            ? SidePolicy.NON_FRONT : SidePolicy.UNAVAILABLE;
    }
    private static String sidePermissionOwner(Object prototype) {
        try {
            java.lang.reflect.Method permission = prototype.getClass().getMethod("allowCoverOnSide", ForgeDirection.class, ItemStack.class);
            return permission.getReturnType() == boolean.class && !java.lang.reflect.Modifier.isStatic(permission.getModifiers())
                ? permission.getDeclaringClass().getName() : "";
        } catch (ReflectiveOperationException missing) { return ""; }
    }
    public static void preflightInstallation(ForgeGregTechMachines.Definition definition, SemanticValue state, Snapshot snapshot) throws IOException {
        preflightInstallation(definition.prototype(), state, snapshot, definition.profiles.coverSidePolicy);
    }
    /** 通用载体沿已核基类事实；机器用途沿固定Binding策略，按目标朝向预检。 */
    public static void preflightInstallation(Object prototype, SemanticValue state, Snapshot snapshot) throws IOException {
        preflightInstallation(prototype, state, snapshot, bindCommonSidePolicy(prototype));
    }
    private static void preflightInstallation(Object prototype, SemanticValue state, Snapshot snapshot, SidePolicy policy) throws IOException {
        SemanticValue values = covers(state, snapshot);
        if (values == null || values.propertyValues().isEmpty()) return;
        if (policy == SidePolicy.UNAVAILABLE) throw gap("机器自定义盖板侧许可尚未准入");
        if (policy == SidePolicy.NONE) throw gap("该机器禁止安装盖板");
        boolean basic = policy == SidePolicy.BASIC, bronze = policy == SidePolicy.BRONZE;
        String main = policy == SidePolicy.NON_FRONT
            ? SemanticFields.text(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles.values(state,
                club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAlignmentProfile.ID), "forward")
            : SemanticFields.text(state, "main_facing");
        if ((basic || bronze || policy == SidePolicy.NON_FRONT) && !GregTechCoverState.SIDES.contains(main)) throw gap("机器盖板侧许可需要明确目标朝向");
        for (Map.Entry<String, SemanticValue> side : values.propertyValues().entrySet()) {
            Bound binding = binding(side.getValue(), snapshot);
            configuration(side.getValue(), snapshot);
            binding.prepared.preflightPrototype(prototype);
            if (policy == SidePolicy.NON_FRONT && side.getKey().equals(main)
                || bronze && !binding.registration.primitive || (basic || bronze) && side.getKey().equals(main) && !binding.registration.guiClickable) throw gap("该盖板不允许安装在目标机器侧面：" + side.getKey());
        }
    }
    /** covers缺席保留附件；首写前核原始请求，不让归一剥离掩盖相互冲突的明确意图。 */
    static void preflightDerivedConfiguration(Object host, SemanticValue state, Snapshot snapshot) throws IOException {
        SemanticValue retained = preflightRetainedCarrier(host, snapshot);
        if (SemanticFields.get(state, "covers") != null) return;
        SemanticValue ownership = SemanticValue.properties(SemanticValue.property("covers", retained));
        if (GregTechCoverState.hasWorkController(ownership) && (SemanticFields.get(state, "work_allowed") != null
            || SemanticFields.get(SemanticFields.get(state, "properties"), "mWorks") != null))
            throw gap("目标未声明covers，将保留现场工作控制盖板；不能同时声明work_allowed，请明确盖板目标");
        String conflict = GregTechCoverState.retainedOutputProblem(state, ownership);
        if (!conflict.isEmpty()) throw gap(conflict);
    }
    public static void preflight(Object host, int side, SemanticValue cover, Snapshot snapshot) throws IOException {
        Bound binding = binding(cover, snapshot);
        configuration(cover, snapshot);
        ForgeDirection direction = ForgeDirection.getOrientation(side);
        binding.prepared.preflightCarrier(host);
        ItemStack item = stack(cover, binding);
        if (!isCarrier(host)) throw gap("GT盖板当前载体无效");
        Object current = invoke(host, "getCoverAtSide", new Class<?>[] { ForgeDirection.class }, direction);
        boolean existing = current != null && (Boolean) invoke(current, "isValid", new Class<?>[0]);
        if (existing && (((Number) invoke(current, "getCoverID", new Class<?>[0])).intValue() != nativeId(cover, snapshot) || !exactClass(current, binding)))
            throw gap("现场已有异类盖板，保留原附件");
        try {
            if (type(REGISTRY).getMethod("getCoverPlacer", ItemStack.class).invoke(null, item) != binding.registration.placer) throw gap("盖板放置注册已变化，旧作业保留固定能力缺口");
        } catch (ReflectiveOperationException missing) { throw gap("盖板放置注册ABI不可读"); }
        // 同件配置仍重核注册身份和侧许可；新增predicate会把自身也计入唯一性，只在真正新增时执行。
        if (!(Boolean) invoke(host, "allowCoverOnSide", new Class<?>[] { ForgeDirection.class, ItemStack.class }, direction, item)
            || !existing && !(Boolean) invoke(binding.registration.placer, "isCoverPlaceable", new Class<?>[] { ForgeDirection.class, ItemStack.class, type(HOST) }, direction, item, host))
            throw gap("GT盖板当前不允许安装于该机器侧面");
    }
    /** 与官方CoverPlacer相同的attach+onPlayerAttach；由固定Prepared构造，不调用后续未知注册工厂。 */
    public static void apply(Object host, int side, SemanticValue cover, Snapshot snapshot, net.minecraft.entity.player.EntityPlayer actor) throws IOException {
        Bound binding = binding(cover, snapshot);
        ForgeDirection direction = ForgeDirection.getOrientation(side);
        Object current = invoke(host, "getCoverAtSide", new Class<?>[] { ForgeDirection.class }, direction);
        if (current == null || !(Boolean) invoke(current, "isValid", new Class<?>[0])) {
            ItemStack item = stack(cover, binding);
            current = binding.prepared.create(item, direction, host);
            invoke(current, "readFromNbt", new Class<?>[] { NBTTagCompound.class }, configuration(cover, snapshot));
            invoke(host, "attachCover", new Class<?>[] { type(COVER) }, current);
            invoke(current, "onPlayerAttach", new Class<?>[] { net.minecraft.entity.player.EntityPlayer.class, ItemStack.class }, actor, item);
        } else {
            if (((Number) invoke(current, "getCoverID", new Class<?>[0])).intValue() != nativeId(cover, snapshot) || !exactClass(current, binding)) throw gap("现场盖板在应用前发生变化");
            invoke(current, "readFromNbt", new Class<?>[] { NBTTagCompound.class }, configuration(cover, snapshot));
        }
        binding.prepared.afterApply(host);
        invoke(host, "issueCoverUpdate", new Class<?>[] { ForgeDirection.class }, direction);
        invoke(host, "issueTileUpdate", new Class<?>[0]);
        invoke(host, "issueBlockUpdate", new Class<?>[0]);
    }
    private static ItemStack stack(SemanticValue cover, Bound binding) { return new ItemStack(binding.registration.item, 1, SemanticFields.integer(SemanticFields.get(cover, "item"), "damage", -1)); }
    private static boolean exactClass(Object cover, Bound binding) {
        return cover.getClass().getName().equals(binding.prepared.implementation());
    }
    public static boolean isCarrier(Object host) {
        if (host == null) return false;
        for (Class<?> type = host.getClass(); type != null; type = type.getSuperclass())
            if (type.getName().equals("gregtech.api.metatileentity.CoverableTileEntity")) return true;
        return false;
    }
    private static Class<?> type(String name) throws IOException {
        try { return Class.forName(name); } catch (ClassNotFoundException missing) { throw gap("GT265盖板ABI类型缺席：" + name); }
    }
    private static Object invoke(Object target, String name, Class<?>[] arguments, Object... values) throws IOException {
        try { return target.getClass().getMethod(name, arguments).invoke(target, values); }
        catch (java.lang.reflect.InvocationTargetException failure) { throw new IOException("GT盖板公开方法执行失败：" + name, failure.getCause()); }
        catch (ReflectiveOperationException missing) { throw gap("GT265盖板公开ABI缺席：" + name); }
    }
    private static String key(String name, int damage) { return name + "#" + damage; }
    private static void requireAvailable(Snapshot snapshot) throws IOException {
        if (!snapshot.problem.isEmpty()) throw gap(snapshot.problem);
        if (snapshot.mappingGeneration != mappingGeneration) throw gap("GT盖板捕获物品映射已失效，旧作业保留命名语义并反馈宿主缺口");
    }
    private static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
