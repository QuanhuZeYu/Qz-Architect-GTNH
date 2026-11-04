package club.heiqi.qz_architect.gtnh.forge.content;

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
        private Snapshot(GregTechCoverProfiles.Snapshot profiles, long nativeRevision, long generation, String problem,
            GregTechCoverBindings.Snapshot bindings, Map<String, Registration> registrations, Map<String, Bound> entries, Map<Integer, String> names) {
            this.profiles = profiles; this.nativeRevision = nativeRevision; this.mappingGeneration = generation; this.problem = problem;
            this.bindings = bindings; this.revision = Math.addExact(nativeRevision, bindings.revision());
            this.registrations = Collections.unmodifiableMap(new HashMap<>(registrations));
            this.entries = Collections.unmodifiableMap(new HashMap<>(entries)); this.names = Collections.unmodifiableMap(new HashMap<>(names));
        }
        private Snapshot(Snapshot previous, GregTechCoverProfiles.Snapshot profiles) {
            this.profiles = profiles; this.nativeRevision = previous.nativeRevision; this.revision = previous.revision;
            this.mappingGeneration = previous.mappingGeneration; this.problem = previous.problem; this.bindings = previous.bindings;
            this.registrations = previous.registrations; this.entries = previous.entries; this.names = previous.names;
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
                final Snapshot next;
                try { next = reprepare(eventSnapshot, bindings); }
                catch (IOException failure) { throw new IllegalStateException("GT盖板宿主binding重组失败", failure); }
                return () -> { publication.accept(next); acceptPublication(next); };
            });
        }
    }
    public static void onIdMapping(FMLModIdMappingEvent event) {
        synchronized (ForgeBlockContent.class) {
            boolean itemsChanged = false;
            for (FMLModIdMappingEvent.ModRemapping mapping : event.remappedIds)
                if (mapping.remapTarget == FMLModIdMappingEvent.RemapTarget.ITEM) itemsChanged = true;
            if (!itemsChanged) return;
            mappingGeneration = Math.incrementExact(mappingGeneration);
            if (eventSnapshot == null) return;
            if (publication == null) throw new IllegalStateException("盖板物品映射变化前必须绑定内容发布回调");
            try { publication.accept(remap(eventSnapshot)); }
            catch (IOException failure) { throw new IllegalStateException("GT盖板物品ID重映射失败", failure); }
        }
    }
    private static Snapshot remember(Snapshot snapshot) { eventSnapshot = snapshot; return snapshot; }
    /** loadComplete唯一factory探测；后续binding替换只重组RegistrationFacts。 */
    public static Snapshot publish(GregTechCoverProfiles.Snapshot profiles) throws IOException {
        synchronized (ForgeBlockContent.class) {
            long next = revision = Math.incrementExact(revision);
            GregTechCoverBindings.Snapshot bindings = GregTechCoverBindings.snapshot();
            Map<String, Registration> registrations = new HashMap<>(); Map<Integer, String> names = new HashMap<>();
            GregTechCoverBindings.markPublished();
            if (!targetVersion()) return remember(compose(profiles, next, mappingGeneration, "当前宿主缺少GT5.09.54.265盖板ABI", bindings, registrations, names));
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
                        registrations.put(key, new Registration(name, item.getItem(), numeric, overlay == null ? base : overlay, pipe == null ? base : pipe, placer,
                            (Boolean) invoke(placer, "isGuiClickable", new Class<?>[0]), (Boolean) invoke(placer, "allowOnPrimitiveBlock", new Class<?>[0]), facts));
                    } catch (IOException | LinkageError unprobeable) { /* 生命周期探测不到事实的exact仍保留阻断项。 */ }
                }
                return remember(compose(profiles, next, mappingGeneration, "", bindings, registrations, names));
            } catch (ReflectiveOperationException missing) {
                return remember(compose(profiles, next, mappingGeneration, "GT265盖板注册表ABI不可用：" + missing.getClass().getSimpleName(), bindings, Collections.emptyMap(), Collections.emptyMap()));
            }
        }
    }
    private static Snapshot compose(GregTechCoverProfiles.Snapshot profiles, long nativeRevision, long generation, String problem,
        GregTechCoverBindings.Snapshot bindings, Map<String, Registration> registrations, Map<Integer, String> names) throws IOException {
        Map<String, Bound> entries = new HashMap<>();
        for (Map.Entry<String, Registration> raw : registrations.entrySet()) {
            Registration registration = raw.getValue(); entries.put(raw.getKey(), null);
            if (registration.facts == null) continue;
            GregTechCoverBindings.Entry prepared = bindings.prepare(registration.facts);
            if (prepared != null) entries.put(raw.getKey(), new Bound(registration, prepared));
        }
        return new Snapshot(profiles, nativeRevision, generation, problem, bindings, registrations, entries, names);
    }
    /** 无锁、无发布副作用；旧Job和事件基表都不会被纯profile更新污染。 */
    public static Snapshot rebind(Snapshot previous, GregTechCoverProfiles.Snapshot profiles) { return new Snapshot(previous, profiles); }
    /** binding注册的宿主prepare阶段调用，重用固定原生事实，不构造cover或读world。 */
    public static Snapshot reprepare(Snapshot previous, GregTechCoverBindings.Snapshot bindings) throws IOException {
        return compose(previous.profiles, previous.nativeRevision, previous.mappingGeneration, previous.problem, bindings, previous.registrations, previous.names);
    }
    /** 主控已准备宿主publisher提交时更新事件基表；自身不反向触发任何pure注册。 */
    public static void acceptPublication(Snapshot next) {
        synchronized (ForgeBlockContent.class) {
            if (next.mappingGeneration != mappingGeneration) throw new IllegalStateException("不能发布已失效盖板ID映射");
            remember(next);
        }
    }
    public static Snapshot remap(Snapshot previous) throws IOException {
        synchronized (ForgeBlockContent.class) {
            Map<String, Registration> registrations = new HashMap<>(); Map<Integer, String> names = new HashMap<>();
            for (Map.Entry<String, Registration> raw : previous.registrations.entrySet()) {
                Registration registration = raw.getValue(); String name = (String) Item.itemRegistry.getNameForObject(registration.item);
                int numeric = Item.getIdFromItem(registration.item);
                if (!registration.identity.equals(name) || numeric <= 0 || numeric > 65535) throw gap("盖板物品重映射后命名身份不可用");
                names.put(numeric, name); registrations.put(raw.getKey(), registration.remapped(numeric));
            }
            return remember(compose(previous.profiles, revision = Math.incrementExact(revision), mappingGeneration, previous.problem, previous.bindings, registrations, names));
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
    /** 完整替换尚未接通旧新TE生命周期；按固定Prepared实现身份拒绝管道快门目标。 */
    static void preflightPipeReplacement(SemanticValue state, Snapshot snapshot) throws IOException {
        SemanticValue values = covers(state, snapshot);
        if (values != null) for (SemanticValue cover : values.propertyValues().values())
            if ("gregtech.common.covers.CoverShutter".equals(binding(cover, snapshot).prepared.implementation()))
                throw gap("管道快门完整替换恢复尚缺原生写前与写后刷新生命周期");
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
        if (!GregTechPipeCoverHandling.isPipe(tile)) return null;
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
    /** 首批只接受已知侧许可实现，按目标main_facing预检，不读原型的旧方向。 */
    public static void preflightInstallation(Object prototype, SemanticValue state, Snapshot snapshot) throws IOException {
        SemanticValue values = covers(state, snapshot);
        if (values == null || values.propertyValues().isEmpty()) return;
        String owner;
        try { owner = prototype.getClass().getMethod("allowCoverOnSide", ForgeDirection.class, ItemStack.class).getDeclaringClass().getName(); }
        catch (ReflectiveOperationException missing) { throw gap("机器原型缺少盖板侧许可ABI"); }
        boolean basic = owner.equals("gregtech.api.metatileentity.implementations.MTEBasicMachine"),
            bronze = owner.equals("gregtech.api.metatileentity.implementations.MTEBasicMachineBronze");
        if (!basic && !bronze && !owner.equals("gregtech.api.metatileentity.CommonMetaTileEntity")) throw gap("机器自定义盖板侧许可尚未准入");
        String main = SemanticFields.text(state, "main_facing");
        if ((basic || bronze) && !GregTechCoverState.SIDES.contains(main)) throw gap("机器盖板侧许可需要明确主面");
        for (Map.Entry<String, SemanticValue> side : values.propertyValues().entrySet()) {
            Bound binding = binding(side.getValue(), snapshot);
            configuration(side.getValue(), snapshot);
            binding.prepared.preflightPrototype(prototype);
            if (bronze && !binding.registration.primitive || (basic || bronze) && side.getKey().equals(main) && !binding.registration.guiClickable) throw gap("该盖板不允许安装在目标机器侧面：" + side.getKey());
        }
    }
    public static void preflight(Object host, int side, SemanticValue cover, Snapshot snapshot) throws IOException {
        Bound binding = binding(cover, snapshot);
        configuration(cover, snapshot);
        ForgeDirection direction = ForgeDirection.getOrientation(side);
        binding.prepared.preflightCarrier(host);
        ItemStack item = stack(cover, binding);
        try {
            if (type(REGISTRY).getMethod("getCoverPlacer", ItemStack.class).invoke(null, item) != binding.registration.placer) throw gap("盖板放置注册已变化，旧作业保留固定能力缺口");
        } catch (ReflectiveOperationException missing) { throw gap("盖板放置注册ABI不可读"); }
        if (!isCarrier(host) || !(Boolean) invoke(binding.registration.placer, "isCoverPlaceable", new Class<?>[] { ForgeDirection.class, ItemStack.class, type(HOST) }, direction, item, host)
            || !(Boolean) invoke(host, "allowCoverOnSide", new Class<?>[] { ForgeDirection.class, ItemStack.class }, direction, item)) throw gap("GT盖板当前不允许安装于该机器侧面");
        Object current = invoke(host, "getCoverAtSide", new Class<?>[] { ForgeDirection.class }, direction);
        if (current != null && (Boolean) invoke(current, "isValid", new Class<?>[0])
            && (((Number) invoke(current, "getCoverID", new Class<?>[0])).intValue() != nativeId(cover, snapshot) || !exactClass(current, binding)))
            throw gap("现场已有异类盖板，保留原附件");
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
