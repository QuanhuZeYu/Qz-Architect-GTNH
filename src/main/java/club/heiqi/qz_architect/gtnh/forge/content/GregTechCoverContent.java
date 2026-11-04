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
import net.minecraft.nbt.NBTTagInt;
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
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCoverState;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeInventoryMaterialItems;

/** GT265准入仅在loadComplete探测一次；后台新捕获解析保存数据，不调用工厂或接触世界。 */
public final class GregTechCoverContent {
    private static final String REGISTRY = "gregtech.api.covers.CoverRegistry", COVER = "gregtech.common.covers.Cover",
        CONTEXT = "gregtech.api.covers.CoverContext", HOST = "gregtech.api.interfaces.tileentity.ICoverable",
        DECORATIVE = "gregtech.common.covers.CoverDecorative", CRAFTING = "gregtech.common.covers.CoverCrafting";
    private static long revision;
    private static volatile long mappingGeneration;
    private static Snapshot eventSnapshot;
    private static java.util.function.Consumer<Snapshot> publication;
    private GregTechCoverContent() {}
    public static final class Snapshot {
        public final GregTechCoverProfiles.Snapshot profiles;
        public final long revision, mappingGeneration;
        public final String problem;
        private final Map<String, Binding> entries;
        private final Map<Integer, String> names;
        private Snapshot(GregTechCoverProfiles.Snapshot profiles, long revision, String problem,
            Map<String, Binding> entries, Map<Integer, String> names) {
            this.profiles = profiles; this.revision = revision; this.problem = problem;
            this.mappingGeneration = GregTechCoverContent.mappingGeneration;
            this.entries = Collections.unmodifiableMap(new HashMap<>(entries));
            this.names = Collections.unmodifiableMap(new HashMap<>(names));
        }
        private Snapshot(Snapshot previous, GregTechCoverProfiles.Snapshot profiles) {
            this.profiles = profiles; this.revision = previous.revision; this.problem = previous.problem;
            this.mappingGeneration = previous.mappingGeneration;
            this.entries = previous.entries; this.names = previous.names;
        }
        private Binding find(String name, int damage) {
            String exact = key(name, damage);
            return entries.containsKey(exact) ? entries.get(exact) : entries.get(key(name, 32767));
        }
        private Binding find(int id) { return find(names.get(id & 65535), id >>> 16); }
    }
    /** 只保存固定注册事实；Item/texture/placer供对应宿主线程消费，不暴露可变原型或工厂。 */
    private static final class Binding {
        final String identity, profile;
        final Item item;
        final int itemId;
        final Object tileTexture, pipeTexture, overlay, placer;
        final boolean guiClickable, primitive;
        Binding(String identity, String profile, Item item, int itemId, Object tileTexture, Object pipeTexture, Object overlay, Object placer, boolean guiClickable, boolean primitive) {
            this.identity = identity; this.profile = profile; this.item = item; this.itemId = itemId;
            this.tileTexture = tileTexture; this.pipeTexture = pipeTexture; this.overlay = overlay; this.placer = placer;
            this.guiClickable = guiClickable; this.primitive = primitive;
        }
    }
    public static boolean targetVersion() {
        ModContainer mod = Loader.instance().getIndexedModList().get("gregtech");
        return mod != null && "5.09.54.265".equals(mod.getVersion());
    }
    /** 主控初始化绑定现有内容发布链；FMLModIdMappingEvent由Mod生命周期入口转发。 */
    public static synchronized void coordinatePublication(java.util.function.Consumer<Snapshot> publisher) {
        publication = java.util.Objects.requireNonNull(publisher);
    }
    public static synchronized void onIdMapping(FMLModIdMappingEvent event) {
        boolean itemsChanged = false;
        for (FMLModIdMappingEvent.ModRemapping mapping : event.remappedIds)
            if (mapping.remapTarget == FMLModIdMappingEvent.RemapTarget.ITEM) itemsChanged = true;
        if (!itemsChanged) return;
        // 先撤销旧捕获ID映射；重发失败也不能继续把旧数字当作当前命名事实。
        mappingGeneration = Math.incrementExact(mappingGeneration);
        if (eventSnapshot == null) return;
        if (publication == null) throw new IllegalStateException("盖板物品映射变化前必须绑定内容发布回调");
        try { publication.accept(remap(eventSnapshot)); }
        catch (IOException failure) { throw new IllegalStateException("GT盖板物品ID重映射失败", failure); }
    }
    private static Snapshot remember(Snapshot snapshot) { eventSnapshot = snapshot; return snapshot; }
    /** 唯一工厂探测入口，由主控loadComplete调用并将返回值固定到同轮机器host/semantics。 */
    public static synchronized Snapshot publish(GregTechCoverProfiles.Snapshot profiles) throws IOException {
        long next = Math.incrementExact(revision);
        revision = next;
        Map<String, Binding> entries = new HashMap<>();
        Map<Integer, String> names = new HashMap<>();
        if (!targetVersion()) return remember(new Snapshot(profiles, next, "当前宿主缺少GT5.09.54.265盖板ABI", entries, names));
        try {
            Class<?> registryType = Class.forName(REGISTRY);
            Class<?> hostType = Class.forName(HOST);
            Field defaultPlacer = registryType.getDeclaredField("DEFAULT_COVER_PLACER");
            defaultPlacer.setAccessible(true);
            Object defaultPlacement = defaultPlacer.get(null), primitivePlacement = registryType.getField("PRIMITIVE_COVER_PLACER").get(null),
                interceptPlacement = registryType.getField("INTERCEPTS_RIGHT_CLICK_COVER_PLACER").get(null);
            Field table = registryType.getDeclaredField("covers");
            table.setAccessible(true);
            Map<?, ?> registrations = new LinkedHashMap<>((Map<?, ?>) table.get(null));
            if (registrations.size() > 65536) throw new IOException("GT盖板注册表超过65536项准入额度");
            for (Map.Entry<?, ?> raw : registrations.entrySet()) {
                if (!raw.getKey().getClass().getName().equals("gregtech.api.objects.GTItemStack")) continue;
                ItemStack stack = (ItemStack) raw.getKey().getClass().getMethod("toStack").invoke(raw.getKey());
                if (stack == null || stack.getItem() == null || stack.getItemDamage() < 0) continue;
                String name = (String) Item.itemRegistry.getNameForObject(stack.getItem());
                int numeric = Item.getIdFromItem(stack.getItem());
                if (name == null || numeric <= 0 || numeric > 65535) continue;
                names.put(numeric, name);
                // 未准入的精确注册仍遮蔽通配注册，不能把另一族误解释为装饰盖板。
                entries.put(key(name, stack.getItemDamage()), null);
                Object cover;
                try { cover = registryType.getMethod("buildCover", ItemStack.class, ForgeDirection.class, hostType).invoke(null, stack, ForgeDirection.DOWN, null); }
                catch (java.lang.reflect.InvocationTargetException | LinkageError unprobeable) { continue; }
                String profile = cover != null && cover.getClass().getName().equals(DECORATIVE) ? GregTechCoverProfiles.DECORATIVE
                    : cover != null && cover.getClass().getName().equals(CRAFTING) ? GregTechCoverProfiles.CRAFTING : null;
                if (profile == null || profiles.find(profile) == null || ((Number) invoke(cover, "getMinimumTickRate", new Class<?>[0])).intValue() != 0) continue;
                Object registration = raw.getValue();
                Field textureField = registration.getClass().getDeclaredField("coverTexture");
                textureField.setAccessible(true);
                Object overlay = invoke(cover, "getOverlayTexture", new Class<?>[0]);
                Object pipe = invoke(cover, "getSpecialFaceTexture", new Class<?>[0]);
                Object baseTexture = textureField.get(registration);
                Object placer = registryType.getMethod("getCoverPlacer", ItemStack.class).invoke(null, stack);
                if (placer != defaultPlacement && placer != primitivePlacement && placer != interceptPlacement) continue;
                entries.put(key(name, stack.getItemDamage()), new Binding(name, profile, stack.getItem(), numeric,
                    overlay == null ? baseTexture : overlay, pipe == null ? baseTexture : pipe, overlay, placer,
                    (Boolean) invoke(placer, "isGuiClickable", new Class<?>[0]), (Boolean) invoke(placer, "allowOnPrimitiveBlock", new Class<?>[0])));
            }
            return remember(new Snapshot(profiles, next, "", entries, names));
        } catch (ReflectiveOperationException missing) {
            return remember(new Snapshot(profiles, next, "GT265盖板注册表ABI不可用：" + missing.getClass().getSimpleName(),
                Collections.emptyMap(), Collections.emptyMap()));
        }
    }
    /** 注册替换只重绑定固定语义快照；原生factory准入表沿已发布事实复用。 */
    public static Snapshot rebind(Snapshot previous, GregTechCoverProfiles.Snapshot profiles) {
        // 注册无效或ID表过期仍保留原状态，不能在重绑纯配置时把旧映射重新标为当前代。
        return new Snapshot(previous, profiles);
    }
    /** FML物品ID重映射事件的宿主线程调用，随后由原发布链重发内容；不重新探测factory。 */
    public static synchronized Snapshot remap(Snapshot previous) throws IOException {
        Map<String, Binding> entries = new HashMap<>();
        Map<Integer, String> names = new HashMap<>();
        for (Map.Entry<String, Binding> old : previous.entries.entrySet()) {
            Binding binding = old.getValue();
            if (binding == null) { entries.put(old.getKey(), null); continue; }
            String name = (String) Item.itemRegistry.getNameForObject(binding.item);
            int numeric = Item.getIdFromItem(binding.item);
            if (!binding.identity.equals(name) || numeric <= 0 || numeric > 65535) throw gap("盖板物品重映射后命名身份不可用");
            names.put(numeric, name);
            entries.put(old.getKey(), new Binding(name, binding.profile, binding.item, numeric, binding.tileTexture, binding.pipeTexture, binding.overlay, binding.placer, binding.guiClickable, binding.primitive));
        }
        return remember(new Snapshot(previous.profiles, revision = Math.incrementExact(revision), previous.problem, entries, names));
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
            Binding binding = snapshot.find(tag.getInteger("id"));
            if (binding == null) throw gap("GT来源盖板缺少已准入的命名配置族");
            SemanticValue item = namedItem(binding.identity, tag.getInteger("id") >>> 16);
            covers = SemanticFields.with(covers, GregTechCoverState.SIDES.get(side), decode(binding, item, tag));
        }
        return covers;
    }
    /** 现场读取限宿主线程；保存方法只对已准入的两个精确类调用。 */
    public static SemanticValue observe(TileEntity tile, Snapshot snapshot) throws IOException {
        requireAvailable(snapshot);
        if (!isCarrier(tile)) throw gap("当前TileEntity不提供GT盖板载体");
        Object host = tile;
        SemanticValue result = SemanticValue.properties();
        for (int side = 0; side < 6; side++) {
            Object cover = invoke(host, "getCoverAtSide", new Class<?>[] { ForgeDirection.class }, ForgeDirection.getOrientation(side));
            if (cover == null || !(Boolean) invoke(cover, "isValid", new Class<?>[0])) continue;
            int nativeId = ((Number) invoke(cover, "getCoverID", new Class<?>[0])).intValue();
            Binding binding = snapshot.find(nativeId);
            if (binding == null || !exactClass(cover, binding)) throw gap("现场盖板不在当前固定准入快照内");
            NBTTagCompound saved = (NBTTagCompound) invoke(cover, "writeToNBT", new Class<?>[] { NBTTagCompound.class }, new NBTTagCompound());
            SemanticValue item = namedItem(binding.identity, nativeId >>> 16);
            result = SemanticFields.with(result, GregTechCoverState.SIDES.get(side), decode(binding, item, saved));
        }
        return result;
    }
    private static SemanticValue decode(Binding binding, SemanticValue item, NBTTagCompound tag) throws IOException {
        if (!tag.hasKey("tra", 3) || !tag.hasKey("d")) throw gap("GT来源盖板缺少明确调度或配置数据");
        int interval = tag.getInteger("tra");
        if (interval < 0 || interval > 1200) throw gap("GT盖板调度会被原生裁剪");
        SemanticValue configuration = SemanticValue.properties();
        if (binding.profile.equals(GregTechCoverProfiles.DECORATIVE)) {
            if (!tag.hasKey("d", 3)) throw gap("装饰盖板来源配置需要INT");
            int flags = tag.getInteger("d");
            if (flags < 0 || flags > 15) throw gap("装饰盖板包含四项通行以外的行为位");
            String[] fields = { "redstone", "energy", "fluids", "items" };
            for (int i = 0; i < fields.length; i++) configuration = SemanticFields.with(configuration, fields[i], SemanticValue.bool((flags & (1 << i)) != 0));
        } else if (!tag.hasKey("d", 10) || !tag.getCompoundTag("d").hasNoTags()) throw gap("工作台盖板来源含未知配置");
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
    public static int nativeId(SemanticValue cover, Snapshot snapshot) throws IOException {
        Binding binding = binding(cover, snapshot);
        int damage = SemanticFields.integer(SemanticFields.get(cover, "item"), "damage", -1);
        return binding.itemId | (damage << 16);
    }
    public static NBTTagCompound configuration(SemanticValue cover, Snapshot snapshot) throws IOException {
        Binding binding = binding(cover, snapshot);
        NBTTagCompound tag = new NBTTagCompound();
        int interval = SemanticFields.integer(cover, "tick_interval", -1);
        if (interval < 0 || interval > 1200) throw gap("盖板实际调度间隔超出GT265有限精确编码范围");
        tag.setInteger("tra", interval);
        if (binding.profile.equals(GregTechCoverProfiles.DECORATIVE)) {
            int flags = 0;
            String[] fields = { "redstone", "energy", "fluids", "items" };
            SemanticValue config = SemanticFields.get(cover, "configuration");
            for (int i = 0; i < fields.length; i++) if (SemanticFields.flag(config, fields[i])) flags |= 1 << i;
            tag.setTag("d", new NBTTagInt(flags));
        } else tag.setTag("d", new NBTTagCompound());
        return tag;
    }
    private static Binding binding(SemanticValue cover, Snapshot snapshot) throws IOException {
        requireAvailable(snapshot);
        SemanticValue state = SemanticValue.properties(SemanticValue.property("covers", SemanticValue.properties(SemanticValue.property("down", cover))));
        String problem = GregTechCoverState.problem(state, snapshot.profiles);
        if (!problem.isEmpty()) throw gap(problem);
        String nativeProfile = SemanticFields.text(cover, "profile");
        SemanticValue values = SemanticFields.get(cover, "configuration");
        if (GregTechCoverProfiles.DECORATIVE.equals(nativeProfile)) {
            if (!GregTechCoverState.only(values, "redstone", "energy", "fluids", "items") || values.propertyValues().size() != 4) throw gap("装饰盖板配置超出原生四项通行范围");
            for (String field : new String[] { "redstone", "energy", "fluids", "items" })
                if (SemanticFields.get(values, field).type != SemanticValue.Type.BOOLEAN) throw gap("原生通行配置需要BOOLEAN");
        } else if (!GregTechCoverProfiles.CRAFTING.equals(nativeProfile) || values == null || values.type != SemanticValue.Type.PROPERTIES || !values.propertyValues().isEmpty()) throw gap("盖板配置缺少原生无损编码");
        SemanticValue item = SemanticFields.get(cover, "item");
        Material material = material(item);
        // 原生ID只保留item/damage，完整标签仍参与材料键；不能以安装剥标签伪装成功。
        if (material.data() != null || material.damage > 32767) throw gap("GT原生盖板存储不能完整表达该物品标签或damage");
        Binding binding = snapshot.find(material.identity, material.damage);
        if (binding == null || !binding.profile.equals(SemanticFields.text(cover, "profile"))) throw gap("命名盖板物品与固定配置族准入不符");
        return binding;
    }
    public static Object texture(SemanticValue cover, boolean pipe, Snapshot snapshot) throws IOException {
        Binding binding = binding(cover, snapshot);
        return pipe ? binding.pipeTexture : binding.tileTexture;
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
            Binding binding = binding(side.getValue(), snapshot);
            configuration(side.getValue(), snapshot);
            if (bronze && !binding.primitive || (basic || bronze) && side.getKey().equals(main) && !binding.guiClickable) throw gap("该盖板不允许安装在目标机器侧面：" + side.getKey());
        }
    }
    public static void preflight(Object host, int side, SemanticValue cover, Snapshot snapshot) throws IOException {
        Binding binding = binding(cover, snapshot);
        configuration(cover, snapshot);
        ForgeDirection direction = ForgeDirection.getOrientation(side);
        ItemStack item = stack(cover, binding);
        try {
            if (type(REGISTRY).getMethod("getCoverPlacer", ItemStack.class).invoke(null, item) != binding.placer) throw gap("盖板放置注册已变化，旧作业保留固定能力缺口");
        } catch (ReflectiveOperationException missing) { throw gap("盖板放置注册ABI不可读"); }
        if (!isCarrier(host) || !(Boolean) invoke(binding.placer, "isCoverPlaceable", new Class<?>[] { ForgeDirection.class, ItemStack.class, type(HOST) }, direction, item, host)
            || !(Boolean) invoke(host, "allowCoverOnSide", new Class<?>[] { ForgeDirection.class, ItemStack.class }, direction, item)) throw gap("GT盖板当前不允许安装于该机器侧面");
        Object current = invoke(host, "getCoverAtSide", new Class<?>[] { ForgeDirection.class }, direction);
        if (current != null && (Boolean) invoke(current, "isValid", new Class<?>[0])
            && (((Number) invoke(current, "getCoverID", new Class<?>[0])).intValue() != nativeId(cover, snapshot) || !exactClass(current, binding)))
            throw gap("现场已有异类盖板，保留原附件");
    }
    /** 与官方CoverPlacer相同的attach+onPlayerAttach；只构造已验证两族，不调用后续未知注册工厂。 */
    public static void apply(Object host, int side, SemanticValue cover, Snapshot snapshot, net.minecraft.entity.player.EntityPlayer actor) throws IOException {
        Binding binding = binding(cover, snapshot);
        ForgeDirection direction = ForgeDirection.getOrientation(side);
        Object current = invoke(host, "getCoverAtSide", new Class<?>[] { ForgeDirection.class }, direction);
        if (current == null || !(Boolean) invoke(current, "isValid", new Class<?>[0])) {
            ItemStack item = stack(cover, binding);
            try {
                Class<?> contextType = type(CONTEXT);
                Object context = contextType.getConstructor(ItemStack.class, ForgeDirection.class, type(HOST)).newInstance(item, direction, host);
                current = binding.profile.equals(GregTechCoverProfiles.DECORATIVE) ? type(DECORATIVE).getConstructor(contextType).newInstance(context)
                    : type(CRAFTING).getConstructor(contextType, type("gregtech.api.interfaces.ITexture")).newInstance(context, binding.overlay);
            } catch (ReflectiveOperationException failure) { throw new IOException("已准入盖板构造失败", failure); }
            invoke(current, "readFromNbt", new Class<?>[] { NBTTagCompound.class }, configuration(cover, snapshot));
            invoke(host, "attachCover", new Class<?>[] { type(COVER) }, current);
            invoke(current, "onPlayerAttach", new Class<?>[] { net.minecraft.entity.player.EntityPlayer.class, ItemStack.class }, actor, item);
        } else {
            if (((Number) invoke(current, "getCoverID", new Class<?>[0])).intValue() != nativeId(cover, snapshot) || !exactClass(current, binding)) throw gap("现场盖板在应用前发生变化");
            invoke(current, "readFromNbt", new Class<?>[] { NBTTagCompound.class }, configuration(cover, snapshot));
        }
        invoke(host, "issueCoverUpdate", new Class<?>[] { ForgeDirection.class }, direction);
        invoke(host, "issueTileUpdate", new Class<?>[0]);
        invoke(host, "issueBlockUpdate", new Class<?>[0]);
    }
    private static ItemStack stack(SemanticValue cover, Binding binding) { return new ItemStack(binding.item, 1, SemanticFields.integer(SemanticFields.get(cover, "item"), "damage", -1)); }
    private static boolean exactClass(Object cover, Binding binding) {
        return cover.getClass().getName().equals(binding.profile.equals(GregTechCoverProfiles.DECORATIVE) ? DECORATIVE : CRAFTING);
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
