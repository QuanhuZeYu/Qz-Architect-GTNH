package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fluids.FluidStack;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 单格传感器共享配置流程；叶决定身份、编码和原setter，额外现场/保留资料门禁由各自Facts补足。 */
public abstract class GregTechSensorBindingBase<F extends GregTechSensorBindingBase.Facts> implements GregTechMetaBindings.Binding {
    static final String HATCH = "gregtech.api.metatileentity.implementations.MTEHatch";
    static final String TANK = "gregtech.api.metatileentity.implementations.MTEBasicTank";
    static final String TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock";
    static final String META = "gregtech.api.metatileentity.MetaTileEntity", COMMON = "gregtech.api.metatileentity.CommonMetaTileEntity";
    final Sensor sensor;
    private final String[] configurationRoots;
    private volatile Map<Object, SourceState> sources = Collections.emptyMap();

    GregTechSensorBindingBase(Sensor sensor, String... configurationRoots) {
        this.sensor = sensor; this.configurationRoots = configurationRoots.clone();
    }
    protected abstract boolean available(ForgeGregTechMachines.Definition definition);
    protected abstract String requiredState(ForgeGregTechMachines.Definition definition, SemanticValue state);
    protected abstract F facts(ForgeGregTechMachines.Definition definition) throws IOException;
    protected abstract SemanticValue decode(F facts, NBTTagCompound source) throws IOException;
    protected abstract void configure(F facts, SemanticValue value, Object meta) throws IOException;
    protected abstract boolean configurationMatches(F facts, SemanticValue value, Object meta) throws IOException;
    protected abstract void encode(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException;
    protected boolean hasFacts(ForgeGregTechMachines.Definition definition) { return true; }
    @Override public final boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) { return available(definition); }
    @Override public final String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        if (!hasFacts(definition)) return sensor.label + "缺少固定操作事实";
        return requiredState(definition, state);
    }
    @Override public final boolean permitsLocalDefaultModes(ForgeGregTechMachines.Definition definition, String declaringOwner) {
        return sensor.type.equals(declaringOwner) && available(definition) && definition.profiles.binding(sensor.profileId) == this && hasFacts(definition);
    }
    @Override public final SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound source, NBTTagCompound physical, int slots) throws IOException {
        F fixed = facts(definition); fixed.source(source, slots); return decode(fixed, source);
    }
    @Override public final void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        String problem = sensor.profile.validate(value); if (!problem.isEmpty()) throw gap(problem);
        facts(definition).shape(meta == null ? definition.prototype() : meta, meta == null);
    }
    @Override public final void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        preflight(definition, value, meta); F fixed = facts(definition);
        ApplyGuard guard = fixed.beforeApply(meta);
        configure(fixed, value, meta);
        if (!configurationMatches(fixed, value, meta)) throw new IOException(sensor.label + "原配置公开读回不符");
        guard.verify();
    }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {
        // 这里只清叶声明的玩家配置根；读数/输出原raw由原机维护，不借sourceFields一起清掉。
        for (String root : configurationRoots) tag.removeTag(root);
    }
    @Override public final void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        preflight(definition, value, null); encode(definition, value, tag);
    }
    interface ApplyGuard { void verify() throws IOException; }

    /** 认领与操作准入分开；失败状态同原型一起固定，profile不会因setter或库存ABI缺口消失。 */
    abstract static class Probed<P extends Facts> extends GregTechSensorBindingBase<P> {
        private volatile Map<Object, Operation<P>> published = Collections.emptyMap();
        Probed(Sensor sensor, String... roots) { super(sensor, roots); }
        protected abstract P bindPrototype(Source source) throws ReflectiveOperationException, IOException;
        @Override public final boolean probe(Object prototype) {
            if (!sensor.supported(prototype)) return false;
            synchronized (this) {
                if (!published.containsKey(prototype)) {
                    SourceState entry = sourceEntry(prototype);
                    P fixed = null; Throwable failure = entry.failure;
                    if (entry.source != null) {
                        try { fixed = bindPrototype(entry.source); }
                        catch (ReflectiveOperationException | IOException | LinkageError unavailable) {
                            failure = expectedFailure(unavailable);
                            org.apache.logging.log4j.LogManager.getLogger(getClass()).warn(sensor.label + "固定操作ABI缺口", unavailable);
                        }
                    }
                    Map<Object, Operation<P>> next = new IdentityHashMap<>(published);
                    next.put(prototype, new Operation<>(fixed, failure)); published = Collections.unmodifiableMap(next);
                }
            }
            return true;
        }
        @Override protected final boolean available(ForgeGregTechMachines.Definition definition) {
            return sensor.available(definition) && definition.profiles.binding(sensor.profileId) == this && hasFacts(definition);
        }
        /** 只比较已固定的用途资格；原型或现场形状仍由消费边界核对。 */
        protected boolean factsMatchDefinition(ForgeGregTechMachines.Definition definition, P fixed) { return true; }
        @Override protected final boolean hasFacts(ForgeGregTechMachines.Definition definition) {
            Operation<P> entry = definition == null ? null : published.get(definition.prototype());
            return entry != null && entry.facts != null && factsMatchDefinition(definition, entry.facts);
        }
        protected final P cachedFacts(ForgeGregTechMachines.Definition definition) throws IOException {
            Operation<P> entry = published.get(definition.prototype());
            if (entry == null) throw gap(sensor.label + "缺少固定操作准入状态");
            if (entry.facts == null) throw expectedGap(sensor.label + "固定操作ABI不可用", entry.failure);
            return entry.facts;
        }
        @Override protected P facts(ForgeGregTechMachines.Definition definition) throws IOException {
            source(definition);
            P fixed = cachedFacts(definition);
            fixed.shape(definition.prototype(), true); return fixed;
        }
    }
    private static final class Operation<P> {
        final P facts; final Throwable failure;
        Operation(P facts, Throwable failure) { this.facts = facts; this.failure = failure; }
    }
    private static final class SourceState {
        final Source source; final Throwable failure;
        SourceState(Source source, Throwable failure) { this.source = source; this.failure = failure; }
    }
    final synchronized SourceState sourceEntry(Object prototype) {
        SourceState entry = sources.get(prototype);
        if (entry != null) return entry;
        Source fixed = null; Throwable failure = null;
        try { fixed = new Source(sensor, prototype); }
        catch (ReflectiveOperationException | IOException | LinkageError unavailable) {
            failure = expectedFailure(unavailable);
            org.apache.logging.log4j.LogManager.getLogger(getClass()).warn(sensor.label + "固定来源ABI缺口", unavailable);
        }
        entry = new SourceState(fixed, failure);
        Map<Object, SourceState> next = new IdentityHashMap<>(sources); next.put(prototype, entry);
        sources = Collections.unmodifiableMap(next); return entry;
    }
    /** 只从本次Definition固定Binding取来源；客户端与操作Facts共用这一个已发布对象。 */
    final Source source(ForgeGregTechMachines.Definition definition) throws IOException {
        if (!sensor.available(definition) || definition.profiles.binding(sensor.profileId) != this)
            throw gap(sensor.label + "Definition不属于本次固定Binding");
        Source fixed = preparedSource(definition.prototype());
        fixed.definition(definition); return fixed;
    }
    final Source preparedSource(Object prototype) throws IOException {
        SourceState entry = sources.get(prototype);
        if (entry == null) throw gap(sensor.label + "缺少固定来源准入状态");
        if (entry.source == null) throw expectedGap(sensor.label + "固定来源ABI不可用", entry.failure);
        return entry.source;
    }
    /** 最小注册、等级与成品来源；不解析setter、库存、载体、world或客户端图标。 */
    public static final class Source {
        private final Sensor sensor;
        final Object prototype;
        final Object[] registry;
        public final Class<?> type;
        public final int tierValue;
        final Field registryField, tier;
        final Method name;
        final Item item;
        final String itemName;
        final int itemId;
        Source(Sensor sensor, Object prototype) throws ReflectiveOperationException, IOException {
            this.sensor = sensor; this.prototype = prototype; type = prototype.getClass(); tierValue = sensor.tier;
            if (!sensor.supported(prototype)) throw gap(sensor.label + "来源exact类型变化");
            registryField = registryField(type); registry = (Object[]) registryField.get(null);
            tier = field(type, "mTier", TIERED, byte.class);
            if (!Modifier.isFinal(tier.getModifiers())) throw gap(sensor.label + "等级字段不再为final");
            name = method(type, "getMetaName", COMMON, String.class);
            Method stack = method(type, "getStackForm", META, ItemStack.class, long.class);
            ItemStack product = (ItemStack) call(stack, prototype, 1L);
            if (product == null || product.stackSize != 1 || product.getItemDamage() != sensor.id || product.getTagCompound() != null
                || product.getItem() == null || product.getItem().getClass() != Class.forName("gregtech.common.blocks.ItemMachines", false, type.getClassLoader()))
                throw gap(sensor.label + "成品不是原机器物品");
            item = product.getItem(); itemName = Item.itemRegistry.getNameForObject(item); itemId = Item.getIdFromItem(item);
            published();
        }
        void published() throws IOException {
            try {
                if (registryField.get(null) != registry || registry == null || registry.length <= sensor.id || registry[sensor.id] != prototype
                    || prototype.getClass() != type || tier.getByte(prototype) != tierValue || !sensor.canonical.equals(call(name, prototype))
                    || itemName == null || Item.itemRegistry.getObject(itemName) != item || Item.getItemById(itemId) != item
                    || !itemName.equals(Item.itemRegistry.getNameForObject(item)))
                    throw gap(sensor.label + "固定注册、原型、等级或成品引用变化");
            } catch (IllegalAccessException failure) { throw new IOException(sensor.label + "来源事实读取失败", failure); }
        }
        void definition(ForgeGregTechMachines.Definition definition) throws IOException {
            published();
            if (!sensor.available(definition) || definition.prototype() != prototype) throw gap(sensor.label + "Definition来源不符");
            ItemStack product = definition.stack();
            if (product.getItem() != item || product.getItemDamage() != sensor.id || product.stackSize != 1 || product.getTagCompound() != null)
                throw gap(sensor.label + "Definition成品身份变化");
        }
    }
    static final class Sensor {
        final String type, canonical, profileId, label;
        final int id, tier;
        final GregTechMetaProfiles.Profile profile;
        Sensor(String type, int id, String canonical, int tier, String profileId, GregTechMetaProfiles.Profile profile, String label) {
            this.type = type; this.id = id; this.canonical = canonical; this.tier = tier; this.profileId = profileId; this.profile = profile; this.label = label;
        }
        boolean supported(Object prototype) { return prototype != null && type.equals(prototype.getClass().getName()); }
        boolean available(ForgeGregTechMachines.Definition definition) {
            return definition != null && supported(definition.prototype()) && definition.id == id && !definition.pipe
                && canonical.equals(definition.nativeCanonical) && definition.profiles.has(profileId);
        }
        String required(ForgeGregTechMachines.Definition definition, SemanticValue state) {
            if (definition == null || !supported(definition.prototype())) return "";
            if (!available(definition)) return label + "缺少本次固定配置能力";
            state = definition.profiles.normalize(state);
            String problem = profile.validate(SemanticFields.get(SemanticFields.get(state, "profiles"), profileId));
            return problem.isEmpty() ? inventoryProblem(state, label) : problem;
        }
    }
    static String inventoryProblem(SemanticValue state, String label) {
        SemanticValue inventory = SemanticFields.get(state, "inventory"), items = SemanticFields.get(inventory, "items");
        return inventory != null && (SemanticFields.integer(inventory, "slots", -1) != 0 || items == null
            || items.type != SemanticValue.Type.LIST || !items.list().isEmpty()) ? label + "只拥有原生零槽空库存" : "";
    }

    /** 原型/ABI/零槽与载体引用的共同事实；不会查询运行读数、目标对象或形成进度。 */
    static class Facts {
        final Sensor sensor;
        final Object prototype;
        final Object[] registry;
        final Class<?> type, baseType;
        final Field registryField, tier;
        final Method name, size, real, base, baseMeta, baseId;
        final Source source;
        Facts(Source source) throws ReflectiveOperationException, IOException {
            this.source = source; sensor = source.sensor; prototype = source.prototype; registry = source.registry; type = source.type;
            registryField = source.registryField; tier = source.tier; name = source.name;
            ClassLoader loader = type.getClassLoader();
            size = GregTechInventoryAbi.size(type, COMMON);
            real = method(type, "getRealInventory", COMMON, ItemStack[].class);
            base = method(type, "getBaseMetaTileEntity", META, Class.forName("gregtech.api.interfaces.tileentity.IGregTechTileEntity", false, loader));
            baseType = Class.forName("gregtech.api.metatileentity.BaseMetaTileEntity", false, loader);
            baseMeta = method(baseType, "getMetaTileEntity", baseType.getName(), Class.forName("gregtech.api.interfaces.metatileentity.IMetaTileEntity", false, loader));
            baseId = method(baseType, "getMetaTileID", baseType.getName(), int.class);
        }
        void published() throws IOException { source.published(); }
        void resources(Object meta) throws IOException {}
        void carrier(Object meta, Object carrier, boolean detached) throws IOException {
            if (carrier == null || call(baseMeta, carrier) != meta || (Integer) call(baseId, carrier) != sensor.id)
                throw gap(sensor.label + "原MTE与载体身份变化");
        }
        final void shape(Object meta, boolean detached) throws IOException {
            published();
            try {
                if (registry == null || registry.length <= sensor.id || registry[sensor.id] != prototype || meta == null || meta.getClass() != type
                    || tier.getByte(meta) != sensor.tier || !sensor.canonical.equals(call(name, meta)) || (Integer) call(size, meta) != 0)
                    throw gap(sensor.label + "固定注册/身份/tier或零槽声明变化");
                ItemStack[] inventory = (ItemStack[]) call(real, meta);
                if (inventory == null || inventory.length != 0) throw gap(sensor.label + "底层原库存不再是零槽");
                resources(meta); carrier(meta, call(base, meta), detached);
            } catch (IllegalAccessException failure) { throw new IOException(sensor.label + "固定事实读取失败", failure); }
        }
        void source(NBTTagCompound source, int slots) throws IOException {
            if (slots != 0) throw gap(sensor.label + "捕获须为原生零槽");
        }
        ApplyGuard beforeApply(Object meta) throws IOException {
            if (meta == null) throw gap(sensor.label + "配置缺少当前MTE");
            Object inventory = call(real, meta);
            return () -> {
                if (call(real, meta) != inventory) throw new IOException(sensor.label + "配置改变了原库存引用");
                shape(meta, false);
            };
        }
    }
    /** 只由原先具备这些门禁的叶组合；不把其它型号升级为未验证的零资源/world合同。 */
    static final class ZeroResources {
        private final Sensor sensor;
        private final Field fluid;
        private final Method capacity, euCapacity, steamCapacity, energy, steam;
        private final Method[] containerModes;
        ZeroResources(Sensor sensor, Class<?> type) throws ReflectiveOperationException, IOException {
            this.sensor = sensor; fluid = type.getField("mFluid");
            if (!fluid.getDeclaringClass().getName().equals(TANK) || fluid.getType() != FluidStack.class
                || Modifier.isStatic(fluid.getModifiers()) || Modifier.isFinal(fluid.getModifiers())) throw gap(sensor.label + "原流体字段声明变化");
            capacity = method(type, "getCapacity", COMMON, int.class); euCapacity = method(type, "maxEUStore", META, long.class);
            steamCapacity = method(type, "maxSteamStore", META, long.class); energy = method(type, "getEUVar", META, long.class); steam = method(type, "getSteamVar", META, long.class);
            containerModes = new Method[] {method(type, "doesFillContainers", HATCH, boolean.class), method(type, "doesEmptyContainers", HATCH, boolean.class),
                method(type, "canTankBeFilled", HATCH, boolean.class), method(type, "canTankBeEmptied", HATCH, boolean.class)};
        }
        void verify(Object meta) throws IOException {
            try {
                if (fluid.get(meta) != null || (Integer) call(capacity, meta) != 0 || (Long) call(euCapacity, meta) != 0
                    || (Long) call(steamCapacity, meta) != 0 || (Long) call(energy, meta) != 0 || (Long) call(steam, meta) != 0)
                    throw gap(sensor.label + "原零流体/EU/steam本地资源能力变化");
                for (Method mode : containerModes) if (!Boolean.FALSE.equals(call(mode, meta))) throw gap(sensor.label + "原容器/流体接受能力变化");
            } catch (IllegalAccessException failure) { throw new IOException(sensor.label + "零资源读取失败", failure); }
        }
    }
    private static Field registryField(Class<?> type) throws ReflectiveOperationException, IOException {
        Class<?> api = Class.forName("gregtech.api.GregTechAPI", false, type.getClassLoader());
        return staticField(api, "METATILEENTITIES", api.getName(), Class.forName("[Lgregtech.api.interfaces.metatileentity.IMetaTileEntity;", false, type.getClassLoader()));
    }
    static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
