package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.fluids.FluidStack;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.instance.MaterialContainer;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMEOutputResources;
import club.heiqi.qz_architect.platform.forge.instance.ForgeMaterialItems;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMEOutputProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources;
import club.heiqi.qz_architect.gtnh.forge.ContentMod;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** ME输出玩家配置与唯一drive库存；真实产出cache由所属资源Store独立负责。 */
public final class GregTechMEOutputBinding implements GregTechMetaBindings.UseBinding, GregTechMEOutputStore.Access {
    public static final String ITEM_TYPE = "gregtech.common.tileentities.machines.outputme.MTEHatchOutputBusME";
    public static final String FLUID_TYPE = "gregtech.common.tileentities.machines.outputme.MTEHatchOutputME";
    static final String PROVIDER = "gregtech.common.tileentities.machines.outputme.base.MTEHatchOutputMEBase";
    private static final String ROOT = "gregtech.api.metatileentity.", COMMON = ROOT + "CommonMetaTileEntity", META = ROOT + "MetaTileEntity";
    private static final String TIERED = ROOT + "implementations.MTETieredMachineBlock", TANK = ROOT + "implementations.MTEBasicTank", HATCH = ROOT + "implementations.MTEHatch";
    private static final String OUTPUT = HATCH + "Output";
    private final boolean item;
    private final GregTechMEOutputProfile profile;
    private volatile Map<Object, Admission> published = Collections.emptyMap();
    // 派生用途直接持有原型事实与Store，不再从共享原型缓存查询资源owner。
    private final Object usePrototype;
    private final Admission useAdmission;
    private final GregTechMEOutputStore store;
    public GregTechMEOutputBinding(boolean item) { this(item, null, null, null); }
    private GregTechMEOutputBinding(boolean item, Object prototype, Admission admission, GregTechMEOutputStore store) {
        this.item = item; profile = item ? GregTechMEOutputProfile.ITEM : GregTechMEOutputProfile.FLUID;
        usePrototype = prototype; useAdmission = admission; this.store = store;
    }
    private Admission admission(Object prototype) {
        return usePrototype == null ? published.get(prototype) : usePrototype == prototype ? useAdmission : null;
    }
    @Override public GregTechMetaBindings.Binding bindUse(Object prototype, GregTechFluidFacts fluids, GregTechItemNames items) {
        Admission fixed = admission(prototype);
        if (!owns(prototype) || fixed == null) throw new IllegalArgumentException("ME输出用途缺少已发布原型事实");
        GregTechMEOutputStore selected = fixed.resources == null ? null : fixed.resources.withFacts(fluids, items);
        return new GregTechMEOutputBinding(item, prototype, fixed, selected);
    }
    public static boolean supported(Object value) { return value != null && (ITEM_TYPE.equals(value.getClass().getName()) || FLUID_TYPE.equals(value.getClass().getName())); }
    private boolean owns(Object value) { return value != null && (item ? ITEM_TYPE : FLUID_TYPE).equals(value.getClass().getName()); }
    @Override public boolean probe(Object prototype) {
        if (!owns(prototype)) return false;
        if (usePrototype != null) return usePrototype == prototype;
        synchronized (this) {
            if (!published.containsKey(prototype)) {
                AppearanceFacts appearance = null;
                try { appearance = new AppearanceFacts(prototype, item); }
                catch (ReflectiveOperationException | IOException | LinkageError unavailable) {
                    GregTechAbi.expectedFailure(unavailable);
                    org.apache.logging.log4j.LogManager.getLogger(GregTechMEOutputBinding.class).warn("ME输出固定外观事实缺口", unavailable);
                }
                Facts facts = null;
                try { if (appearance != null) facts = new Facts(appearance); }
                catch (ReflectiveOperationException | IOException | LinkageError unavailable) {
                    GregTechAbi.expectedFailure(unavailable);
                    org.apache.logging.log4j.LogManager.getLogger(GregTechMEOutputBinding.class).warn("ME输出固定原型能力缺口", unavailable);
                }
                GregTechMEOutputStore.Publication resources = null;
                try { resources = GregTechMEOutputStore.publish(prototype, item, materialKey(prototype, item)); }
                catch (ReflectiveOperationException | IOException | LinkageError unavailable) {
                    GregTechAbi.expectedFailure(unavailable);
                    org.apache.logging.log4j.LogManager.getLogger(GregTechMEOutputBinding.class).warn("ME输出固定资源能力缺口", unavailable);
                }
                Map<Object, Admission> next = new IdentityHashMap<>(published);
                next.put(prototype, new Admission(appearance, facts, resources)); published = Collections.unmodifiableMap(next);
            }
        }
        return true;
    }
    @Override public GregTechMEOutputStore resourceStore(ForgeGregTechMachines.Definition definition) throws IOException {
        if (definition == null || !owns(definition.prototype()) || definition.profiles.binding(profile.id()) != this
            || usePrototype != definition.prototype() || definition.pipe || definition.id != (item ? 2710 : 2713)
            || !(item ? "hatch.output_bus.me" : "hatch.output.me").equals(definition.nativeCanonical))
            throw gap("ME输出资源不属于本次固定Binding");
        if (store == null) throw gap("ME输出缺少固定资源Store能力");
        return store;
    }
    // 两种媒介的decoder均拒绝这三种旧缓存根；保留原文供原机迁移，不扩展资源writer的根。
    @Override public boolean retainsSourceEvidence(String root) {
        return "cachedStack".equals(root) || "cachedItems".equals(root) || "cachedFluids".equals(root);
    }
    @Override public GregTechResourceOperations resourceOperations(ForgeGregTechMachines.Definition definition) throws IOException { return resourceStore(definition); }
    @Override public SemanticValue captureResources(ForgeGregTechMachines.Definition definition, NBTTagCompound source) throws IOException {
        return resourceValue(resourceStore(definition).decode(source).value);
    }
    @Override public GregTechMetaBindings.ResourceCapture captureResourceResult(ForgeGregTechMachines.Definition definition, NBTTagCompound source) throws IOException {
        GregTechMEOutputStore.Decoded decoded = resourceStore(definition).decode(source);
        return new GregTechMetaBindings.ResourceCapture(resourceValue(decoded.value), decoded.problem);
    }
    @Override public SemanticValue captureLiveResources(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        return resourceValue(resourceStore(definition).read(meta));
    }
    @Override public void preflightResources(ForgeGregTechMachines.Definition definition, SemanticValue resources) throws IOException {
        resourceStore(definition).requireResource(SemanticFields.get(resources, GregTechMEOutputResources.resourceKey(item)));
    }
    @Override public void writeResources(ForgeGregTechMachines.Definition definition, SemanticValue resources, NBTTagCompound tag) throws IOException {
        // 新机产物由有料安装/明确恢复角色供给；原位保有资源，编码不注入任何目标cache。
        preflightResources(definition, resources);
    }
    private SemanticValue resourceValue(SemanticValue cache) {
        return SemanticValue.properties(SemanticValue.property(GregTechMEOutputResources.resourceKey(item), cache));
    }
    /** 静态类型标志消费所属固定事实，缓存与网络活动不参与外观。 */
    public static int requireAppearance(ForgeGregTechMachines.Definition definition, boolean item) throws IOException {
        GregTechMetaBindings.Binding binding = definition.profiles.binding((item ? GregTechMEOutputProfile.ITEM : GregTechMEOutputProfile.FLUID).id());
        if (!(binding instanceof GregTechMEOutputBinding) || ((GregTechMEOutputBinding) binding).item != item)
            throw gap("ME输出外观缺少本用途固定Binding");
        Admission admission = ((GregTechMEOutputBinding) binding).admission(definition.prototype());
        AppearanceFacts fixed = admission == null ? null : admission.appearance;
        if (fixed == null) throw gap("ME输出缺少固定外观事实");
        fixed.definition(definition); return fixed.tierValue;
    }
    Facts facts(ForgeGregTechMachines.Definition definition) throws IOException {
        if (definition == null || !owns(definition.prototype()) || definition.profiles.binding(profile.id()) != this)
            throw gap("ME输出Definition不属于本次固定模块");
        Admission admission = admission(definition.prototype());
        Facts facts = admission == null ? null : admission.facts;
        if (facts == null || definition.pipe || definition.id != facts.id || definition.baseType != facts.metadata || !facts.canonical.equals(definition.nativeCanonical))
            throw gap("ME输出缺少固定注册身份或原型ABI事实");
        facts.shape(definition.prototype(), true);
        ItemStack product = definition.stack();
        if (product.getItem() != facts.product || product.getItemDamage() != facts.id || product.stackSize != 1 || product.getTagCompound() != null)
            throw gap("ME输出成品与本次固定原型不符");
        return facts;
    }
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) {
        if (definition == null || !owns(definition.prototype())) return false;
        Admission admission = admission(definition.prototype());
        return admission != null && admission.facts != null && definition.profiles.binding(profile.id()) == this;
    }
    @Override public boolean permitsLocalDefaultModes(ForgeGregTechMachines.Definition definition, String owner) {
        return supportsLocalConfiguration(definition) && COMMON.equals(owner);
    }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try {
            Facts facts = facts(definition);
            GregTechMEOutputStore store = resourceStore(definition);
            // 初始内容投影可以省略cache目标；缺席保持现场，显式资源仍由所属Store完整校验。
            if (store.resource(state) != null) store.require(state);
            String problem = facts.codec.configurationProblem(GregTechMetaProfiles.values(state, profile.id()));
            if (!problem.isEmpty()) return problem;
            SemanticValue inventory = SemanticFields.get(state, "inventory");
            if (inventory != null && SemanticFields.integer(inventory, "slots", -1) != 1) return "ME输出只声明原生唯一drive槽";
            SemanticValue fluids = GregTechMetaResources.resource(state, "fluids");
            if (fluids != null && (fluids.type != SemanticValue.Type.PROPERTIES || !fluids.propertyValues().isEmpty())) return "ME输出继承流体缺少正常本地恢复入口";
            for (String key : new String[] {"stored_energy", "stored_steam"}) {
                SemanticValue amount = GregTechMetaResources.resource(state, key);
                if (amount != null && (amount.type != SemanticValue.Type.LONG || amount.bits() != 0)) return "ME输出raw能源缺少正常恢复入口：" + key;
            }
            return "";
        } catch (IOException failure) { return failure.getMessage(); }
    }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        Facts facts = facts(definition); return meta == null ? 1 : facts.shape(meta, true).length;
    }
    @Override public boolean localFluidSource(ForgeGregTechMachines.Definition definition, String root) { return "mFluid".equals(root); }
    @Override public ForgeInventoryConstruction.Access localInventory(final ForgeGregTechMachines.Definition definition, SemanticValue state,
        TileEntity tile, final Object meta) throws IOException {
        final Facts facts = facts(definition); facts.shape(meta, false);
        if (call(facts.base, meta) != tile) throw gap("ME输出drive载体不是目标TE");
        return new ForgeInventoryConstruction.Access() {
            private ItemStack[] slots() {
                try { return facts.shape(meta, false); }
                catch (IOException failure) { throw new IllegalStateException("ME输出本地drive事实变化", failure); }
            }
            public int size() { slots(); return 1; }
            public ItemStack get(int slot) { if (slot != 0) throw new IndexOutOfBoundsException("ME drive slot"); return slots()[0]; }
            public boolean accepts(int slot, ItemStack stack) {
                if (slot != 0 || stack == null) return false; slots();
                try { return Boolean.TRUE.equals(call(facts.accepts, meta, slot, stack)); }
                catch (IOException failure) { throw new IllegalStateException("ME输出原生drive受理能力变化", failure); }
            }
            public int limit(int slot, ItemStack stack) { return accepts(slot, stack) ? Math.min(((IInventory) meta).getInventoryStackLimit(), stack.getMaxStackSize()) : 0; }
            public void set(int slot, ItemStack stack) {
                if (slot != 0 || stack != null && (!accepts(slot, stack) || stack.stackSize < 1 || stack.stackSize > limit(slot, stack)))
                    throw new IllegalStateException("ME输出drive超出原生槽受理范围");
                slots(); ItemStack expected = stack == null ? null : stack.copy();
                ((IInventory) meta).setInventorySlotContents(slot, expected == null ? null : expected.copy());
                if (!ItemStack.areItemStacksEqual(expected, slots()[slot])) throw new IllegalStateException("ME输出drive setter未保留完整物品键/数量");
            }
            public void dirty() { ((IInventory) meta).markDirty(); }
        };
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound source, NBTTagCompound physical, int slots) throws IOException {
        Facts facts = facts(definition);
        if (slots != 1) throw gap("ME输出捕获缺固定drive布局");
        // 缺口由配置捕获交付；资源owner已先交付cache及公共本地实物报价。
        if (source.hasKey("mFluid")) throw gap("ME输出继承mFluid缺少正常本地恢复入口");
        for (String key : new String[] {"mStoredEnergy", "mStoredSteam"})
            if (source.hasKey(key) && (!source.hasKey(key, 4) || source.getLong(key) != 0)) throw gap("ME输出raw能源缺少正常恢复入口：" + key);
        return facts.codec.read(source);
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        checkedFacts(definition, value, meta);
    }
    private Facts checkedFacts(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        Facts facts = facts(definition);
        String problem = facts.codec.configurationProblem(value);
        if (!problem.isEmpty()) throw gap(problem);
        Object target = meta == null ? definition.prototype() : meta;
        facts.shape(target, meta == null);
        facts.inheritedResources(target);
        return facts;
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        Facts facts = checkedFacts(definition, value, meta);
        if (meta == null) throw gap("ME 输出配置缺少现场设备");
        Object provider = facts.provider(meta); LocalGuard guard = new LocalGuard(facts, meta);
        GregTechMEOutputStore.Guard resourceGuard = resourceStore(definition).guard(meta);
        SemanticValue current = facts.configuration(meta);
        if (SemanticFields.flag(current, "cache_enabled") != SemanticFields.flag(value, "cache_enabled"))
            call(facts.setCache, provider, SemanticFields.flag(value, "cache_enabled"));
        if (SemanticFields.flag(current, "check_enabled") != SemanticFields.flag(value, "check_enabled"))
            call(facts.setCheck, provider, SemanticFields.flag(value, "check_enabled"));
        if (SemanticFields.integer(current, "priority", 0) != SemanticFields.integer(value, "priority", 0))
            call(facts.setPriority, provider, SemanticFields.integer(value, "priority", 0));
        if (facts.setRefresh != null && SemanticFields.integer(current, "refresh_ticks", -1) != SemanticFields.integer(value, "refresh_ticks", -1))
            call(facts.setRefresh, provider, SemanticFields.integer(value, "refresh_ticks", -1));
        if (SemanticFields.flag(current, "all_sides") != SemanticFields.flag(value, "all_sides"))
            call(facts.setAllSides, provider, SemanticFields.flag(value, "all_sides"));
        if (!value.equals(facts.configuration(meta))) throw gap("ME输出正常配置setter读回与目标不符");
        guard.verify(facts, meta); resourceGuard.verify();
    }
    @Override public void clearSource(GregTechMetaProfiles.Profile owner, NBTTagCompound tag) {
        // 新建由共同清源骨架负责；原位保原配置，after.apply才触发正常setter生命周期。
    }
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        checkedFacts(definition, value, null).codec.write(value, tag);
    }
    @Override public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        // 同TE原生load会新建provider；保留fresh缓存供其加载，目标正差在所属finishRestore中补齐。
        preflight(definition, value, null);
    }
    /** 同一原型的外观、操作与独立资源探测结果共同发布。 */
    private static final class Admission {
        final AppearanceFacts appearance; final Facts facts; final GregTechMEOutputStore.Publication resources;
        Admission(AppearanceFacts appearance, Facts facts, GregTechMEOutputStore.Publication resources) {
            this.appearance = appearance; this.facts = facts; this.resources = resources;
        }
    }
    /** 外观身份独立固定，provider、缓存和配置 setter 缺口归操作能力。 */
    private static class AppearanceFacts {
        final Object prototype; final Object[] registry; final Field registryField, tier;
        final Class<?> type; final int id, metadata, tierValue = 4; final boolean item; final String canonical;
        final Item product; final String productName; final int productId; final Method name;
        AppearanceFacts(Object prototype, boolean item) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; this.item = item; type = prototype.getClass(); ClassLoader loader = type.getClassLoader();
            Class<?> api = Class.forName("gregtech.api.GregTechAPI", false, loader); registryField = api.getField("METATILEENTITIES");
            if (registryField.getDeclaringClass() != api || !Modifier.isStatic(registryField.getModifiers()) || !Modifier.isFinal(registryField.getModifiers())) throw gap("ME输出注册表声明变化");
            registry = (Object[]) registryField.get(null); id = item ? 2710 : 2713; canonical = item ? "hatch.output_bus.me" : "hatch.output.me";
            if (registry.length <= id || registry[id] != prototype) throw gap("ME输出原型不属于固定成品注册");
            tier = field(type, "mTier", TIERED, byte.class);
            if (!Modifier.isFinal(tier.getModifiers())) throw gap("ME输出等级不是 final 事实");
            metadata = ((Byte) call(method(type, "getTileEntityBaseType", TIERED, byte.class), prototype)).intValue();
            name = method(type, "getMetaName", COMMON, String.class);
            ItemStack stack = (ItemStack) call(method(type, "getStackForm", META, ItemStack.class, long.class), prototype, 1L);
            if (stack == null || stack.getItem() == null || stack.stackSize != 1 || stack.getItemDamage() != id || stack.getTagCompound() != null
                || stack.getItem().getClass() != Class.forName("gregtech.common.blocks.ItemMachines", false, loader)) throw gap("ME输出成品不符");
            product = stack.getItem(); productName = (String) Item.itemRegistry.getNameForObject(product); productId = Item.getIdFromItem(product);
            if (productName == null) throw gap("ME输出成品无注册名"); identity(prototype);
        }
        AppearanceFacts(AppearanceFacts fixed) {
            prototype = fixed.prototype; registry = fixed.registry; registryField = fixed.registryField; tier = fixed.tier; type = fixed.type;
            id = fixed.id; metadata = fixed.metadata; item = fixed.item; canonical = fixed.canonical;
            product = fixed.product; productName = fixed.productName; productId = fixed.productId; name = fixed.name;
        }
        void identity(Object meta) throws IOException {
            try {
                if (registryField.get(null) != registry || registry.length <= id || registry[id] != prototype || meta == null || meta.getClass() != type
                    || tier.getByte(meta) != tierValue || !canonical.equals(call(name, meta)) || Item.itemRegistry.getObject(productName) != product || Item.getItemById(productId) != product)
                    throw gap("ME输出固定注册/原型/成品身份变化");
            } catch (IllegalAccessException failure) { throw new IOException("ME输出固定外观事实读取失败", failure); }
        }
        void definition(ForgeGregTechMachines.Definition definition) throws IOException {
            if (definition.prototype() != prototype || definition.pipe || definition.id != id || definition.baseType != metadata || !canonical.equals(definition.nativeCanonical))
                throw gap("ME输出外观与固定型号不符");
            identity(prototype); ItemStack stack = definition.stack();
            if (stack.getItem() != product || stack.getItemDamage() != id || stack.stackSize != 1 || stack.getTagCompound() != null) throw gap("ME输出固定成品引用变化");
        }
    }

    static final class Facts extends AppearanceFacts {
        final GregTechMEOutputCodec codec;
        final Field providerField, environment, fluid; final Class<?> baseType, providerType;
        final Method real, base, baseMeta, baseId, getProvider, getCell, energy, steam, accepts;
        final Method getCache, setCache, getCheck, setCheck, getPriority, setPriority, getRefresh, setRefresh, getAllSides, setAllSides;
        Facts(AppearanceFacts fixed) throws ReflectiveOperationException, IOException {
            super(fixed); ClassLoader loader = type.getClassLoader(); String owner = item ? ITEM_TYPE : FLUID_TYPE;
            fluid = field(type, "mFluid", TANK, FluidStack.class);
            Class<?> providerBase = Class.forName(PROVIDER, false, loader);
            if (providerBase != Class.forName(PROVIDER, false, GregTechMEOutputBinding.class.getClassLoader())) throw gap("ME输出provider classSpace变化");
            providerType = Class.forName(owner + "$1", false, loader);
            if (providerType.getSuperclass() != providerBase) throw gap("ME输出provider原型派生变化");
            providerField = type.getDeclaredField("provider"); checkPrivateField(providerField, owner, providerBase); providerField.setAccessible(true);
            environment = providerBase.getDeclaredField("env"); checkPrivateField(environment, PROVIDER, Class.forName(PROVIDER + "$Environment", false, loader)); environment.setAccessible(true);
            real = method(type, "getRealInventory", COMMON, ItemStack[].class);

            accepts = mapped(type, "isItemValidForSlot", "func_94041_b", owner, boolean.class, int.class, ItemStack.class);

            Class<?> tile = Class.forName("gregtech.api.interfaces.tileentity.IGregTechTileEntity", false, loader);
            base = method(type, "getBaseMetaTileEntity", META, tile); baseType = Class.forName(ROOT + "BaseMetaTileEntity", false, loader);
            baseMeta = method(baseType, "getMetaTileEntity", baseType.getName(), Class.forName("gregtech.api.interfaces.metatileentity.IMetaTileEntity", false, loader));
            baseId = method(baseType, "getMetaTileID", baseType.getName(), int.class);
            getProvider = method(type, "getProvider", owner, providerBase); getCell = method(type, "getCellStack", owner, ItemStack.class);
            energy = method(type, "getEUVar", META, long.class); steam = method(type, "getSteamVar", META, long.class);

            getCache = method(providerBase, "getCacheMode", PROVIDER, boolean.class); setCache = method(providerBase, "setCacheMode", PROVIDER, void.class, boolean.class);
            getCheck = method(providerBase, "getCheckMode", PROVIDER, boolean.class); setCheck = method(providerBase, "setCheckMode", PROVIDER, void.class, boolean.class);
            getPriority = method(providerBase, "getPriority", PROVIDER, int.class); setPriority = method(providerBase, "setPriority", PROVIDER, void.class, int.class);
            if (ContentMod.fixedMeOutputRefresh()) {
                // 只接受已核对的固定间隔实现。缺失半套读写方法不能当作正常的旧宿主。
                for (Method member : providerBase.getMethods()) {
                    if ("getRefreshTime".equals(member.getName()) || "setRefreshTime".equals(member.getName())) {
                        throw gap("ME 输出刷新接口与固定间隔版本不符");
                    }
                }
                for (Field field : providerBase.getDeclaredFields()) {
                    if ("refreshTime".equals(field.getName())) throw gap("固定间隔的 ME 输出存在额外刷新字段");
                }
                getRefresh = null;
                setRefresh = null;
            } else {
                getRefresh = method(providerBase, "getRefreshTime", PROVIDER, int.class);
                setRefresh = method(providerBase, "setRefreshTime", PROVIDER, void.class, int.class);
            }
            codec = new GregTechMEOutputCodec(item, getRefresh == null);
            getAllSides = method(providerBase, "getAdditionalConnection", PROVIDER, boolean.class); setAllSides = method(providerBase, "setAdditionalConnection", PROVIDER, void.class, boolean.class);
            shape(prototype, true);
        }
        Object provider(Object meta) throws IOException {
            try {
                Object value = call(getProvider, meta);
                if (value == null || value.getClass() != providerType || providerField.get(meta) != value || environment.get(value) != meta)
                    throw gap("ME输出所属provider引用变化");
                return value;
            } catch (IllegalAccessException failure) { throw new IOException("ME输出provider固定事实读取失败", failure); }
        }
        ItemStack[] shape(Object meta, boolean detached) throws IOException {
            identity(meta);
            ItemStack[] slots = (ItemStack[]) call(real, meta);
            if (slots == null || slots.length != 1 || call(getCell, meta) != slots[0]) throw gap("ME输出唯一真实drive布局变化");
            provider(meta); Object carrier = call(base, meta);
            if (carrier == null || carrier.getClass() != baseType || call(baseMeta, carrier) != meta || (Integer) call(baseId, carrier) != id) throw gap("ME输出原MTE与载体引用变化");
            TileEntity tile = (TileEntity) carrier;
            if (tile.getWorldObj() == null) { if (!detached) throw gap("ME输出现场缺服务端世界"); }
            else if (tile.getWorldObj().isRemote || tile.getWorldObj().getTileEntity(tile.xCoord, tile.yCoord, tile.zCoord) != tile
                || tile.getWorldObj().getBlockMetadata(tile.xCoord, tile.yCoord, tile.zCoord) != metadata) throw gap("ME输出现场world/metadata引用变化");
            return slots;
        }
        SemanticValue configuration(Object meta) throws IOException {
            Object provider = provider(meta);
            int refresh = getRefresh == null ? GregTechMEOutputCodec.FIXED_REFRESH_TICKS : (Integer) call(getRefresh, provider);
            return codec.value((Boolean) call(getCache, provider), (Boolean) call(getCheck, provider),
                (Integer) call(getPriority, provider), refresh, (Boolean) call(getAllSides, provider));
        }
        void inheritedResources(Object meta) throws IOException {
            try {
                if (fluid.get(meta) != null || (Long) call(energy, meta) != 0 || (Long) call(steam, meta) != 0)
                    throw gap("ME输出继承本地流体/能源缺少正常恢复入口");
            } catch (IllegalAccessException failure) { throw new IOException("ME输出继承资源读取失败", failure); }
        }
    }
    private static MaterialContainer.Key materialKey(Object prototype, boolean item) throws ReflectiveOperationException, IOException {
        Class<?> type = prototype.getClass();
        ItemStack stack = (ItemStack) call(method(type, "getStackForm", META, ItemStack.class, long.class), prototype, 1L);
        int id = item ? 2710 : 2713;
        if (stack == null || stack.getItem() == null || stack.stackSize != 1 || stack.getItemDamage() != id || stack.getTagCompound() != null
            || stack.getItem().getClass() != Class.forName("gregtech.common.blocks.ItemMachines", false, type.getClassLoader()))
            throw gap("ME输出资源缺原生完整成品键");
        String name = (String) Item.itemRegistry.getNameForObject(stack.getItem());
        if (name == null || Item.itemRegistry.getObject(name) != stack.getItem()) throw gap("ME输出成品注册键失效");
        return new MaterialContainer.Key(ForgeMaterialItems.key(name, id, null), name, id, null);
    }
    private static final class LocalGuard {
        final ItemStack drive;
        LocalGuard(Facts facts, Object meta) throws IOException { ItemStack held = facts.shape(meta, false)[0]; drive = held == null ? null : held.copy(); }
        void verify(Facts facts, Object meta) throws IOException {
            if (!ItemStack.areItemStacksEqual(drive, facts.shape(meta, false)[0])) throw gap("ME输出配置改变真实drive完整键/数量");
            facts.inheritedResources(meta);
        }
    }
    private static void checkPrivateField(Field field, String owner, Class<?> type) throws IOException {
        int flags = field.getModifiers();
        if (!owner.equals(field.getDeclaringClass().getName()) || field.getType() != type || Modifier.isStatic(flags) || !Modifier.isPrivate(flags)) throw gap("ME输出私有字段声明变化：" + field.getName());
    }
    private static ForgeBlockContent.HostEncodingGap gap(String message) { return GregTechMEOutputCodec.gap(message); }
}
