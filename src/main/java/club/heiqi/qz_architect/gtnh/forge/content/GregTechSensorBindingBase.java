package club.heiqi.qz_architect.gtnh.forge.content;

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
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;

/** 单格传感器共享配置流程；叶决定身份、编码和原setter，额外现场/保留资料门禁由各自Facts补足。 */
abstract class GregTechSensorBindingBase<F extends GregTechSensorBindingBase.Facts> implements GregTechMetaBindings.Binding {
    static final String HATCH = "gregtech.api.metatileentity.implementations.MTEHatch";
    static final String TANK = "gregtech.api.metatileentity.implementations.MTEBasicTank";
    static final String TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock";
    static final String META = "gregtech.api.metatileentity.MetaTileEntity", COMMON = "gregtech.api.metatileentity.CommonMetaTileEntity";
    final Sensor sensor;
    private final String[] configurationRoots;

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
    @Override public final String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) { return requiredState(definition, state); }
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

    /** 三个原型probe型模块共用发布方式；identity复制后只读，已发布Facts从不替换。 */
    abstract static class Probed<P extends ProbedFacts> extends GregTechSensorBindingBase<P> {
        private volatile Map<Object, P> published = Collections.emptyMap();
        Probed(Sensor sensor, String... roots) { super(sensor, roots); }
        protected abstract P bindPrototype(Object prototype) throws ReflectiveOperationException, IOException;
        @Override public final boolean probe(Object prototype) {
            if (!sensor.supported(prototype)) return false;
            synchronized (this) {
                try {
                    P fixed = published.get(prototype);
                    if (fixed != null) { fixed.shape(prototype, true); return true; }
                    fixed = bindPrototype(prototype);
                    Map<Object, P> next = new IdentityHashMap<>(published); next.put(prototype, fixed);
                    published = Collections.unmodifiableMap(next); return true;
                } catch (ReflectiveOperationException | IOException | LinkageError unavailable) {
                    org.apache.logging.log4j.LogManager.getLogger(getClass()).warn(sensor.label + "固定原型ABI准入失败", unavailable); return false;
                }
            }
        }
        @Override protected final boolean available(ForgeGregTechMachines.Definition definition) { return sensor.available(definition); }
        @Override protected final boolean hasFacts(ForgeGregTechMachines.Definition definition) { return published.containsKey(definition.prototype()); }
        @Override protected final P facts(ForgeGregTechMachines.Definition definition) throws IOException {
            if (!available(definition) || definition.profiles.binding(sensor.profileId) != this) throw gap(sensor.label + "Definition不属于本次固定Binding");
            P fixed = published.get(definition.prototype()); if (fixed == null) throw gap(sensor.label + "缺少固定原型事实");
            fixed.shape(definition.prototype(), true);
            ItemStack item = definition.stack();
            if (item.getItem() != fixed.item || item.getItemDamage() != sensor.id || item.stackSize != 1 || item.getTagCompound() != null)
                throw gap(sensor.label + "原成品身份变化");
            return fixed;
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
        Facts(Sensor sensor, Object prototype) throws ReflectiveOperationException, IOException {
            this(sensor, prototype, (Object[]) registryField(prototype.getClass()).get(null));
        }
        Facts(Sensor sensor, Object prototype, Object[] registry) throws ReflectiveOperationException, IOException {
            this.sensor = sensor; this.prototype = prototype; this.registry = registry; type = prototype.getClass();
            ClassLoader loader = type.getClassLoader(); Class<?> ancestor = type;
            for (String owner : new String[] {sensor.type, HATCH, TANK, TIERED, META, COMMON}) {
                if (ancestor != Class.forName(owner, false, loader) || ancestor != Class.forName(owner, false, GregTechSensorBindingBase.class.getClassLoader()))
                    throw gap(sensor.label + "父链/classSpace不符：" + owner);
                ancestor = ancestor.getSuperclass();
            }
            registryField = registryField(type); tier = type.getField("mTier");
            if (tier.getType() != byte.class || !tier.getDeclaringClass().getName().equals(TIERED) || !Modifier.isPublic(tier.getModifiers())
                || !Modifier.isFinal(tier.getModifiers()) || Modifier.isStatic(tier.getModifiers())) throw gap(sensor.label + "tier声明变化");
            name = owned(type, "getMetaName", COMMON, String.class); size = GregTechInventoryAbi.size(type, COMMON);
            real = owned(type, "getRealInventory", COMMON, ItemStack[].class);
            base = owned(type, "getBaseMetaTileEntity", META, Class.forName("gregtech.api.interfaces.tileentity.IGregTechTileEntity", false, loader));
            baseType = Class.forName("gregtech.api.metatileentity.BaseMetaTileEntity", false, loader);
            baseMeta = owned(baseType, "getMetaTileEntity", baseType.getName(), Class.forName("gregtech.api.interfaces.metatileentity.IMetaTileEntity", false, loader));
            baseId = owned(baseType, "getMetaTileID", baseType.getName(), int.class);
        }
        void published() throws IOException {}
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
            String problem = sensor.profile.sourceProblem(ForgeSemanticNbt.project(source)); if (!problem.isEmpty()) throw gap(problem);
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
    static class ProbedFacts extends Facts {
        final Item item;
        ProbedFacts(Sensor sensor, Object prototype) throws ReflectiveOperationException, IOException {
            super(sensor, prototype);
            Method stack = owned(type, "getStackForm", META, ItemStack.class, long.class);
            ItemStack product = (ItemStack) call(stack, prototype, 1L);
            if (product == null || product.stackSize != 1 || product.getItemDamage() != sensor.id || product.getTagCompound() != null
                || product.getItem() == null || product.getItem().getClass() != Class.forName("gregtech.common.blocks.ItemMachines", false, type.getClassLoader()))
                throw gap(sensor.label + "成品不是原机器物品");
            item = product.getItem();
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
            if (!fluid.getDeclaringClass().getName().equals(TANK) || fluid.getType() != FluidStack.class || !Modifier.isPublic(fluid.getModifiers())
                || Modifier.isStatic(fluid.getModifiers()) || Modifier.isFinal(fluid.getModifiers())) throw gap(sensor.label + "原流体字段声明变化");
            capacity = owned(type, "getCapacity", COMMON, int.class); euCapacity = owned(type, "maxEUStore", META, long.class);
            steamCapacity = owned(type, "maxSteamStore", META, long.class); energy = owned(type, "getEUVar", META, long.class); steam = owned(type, "getSteamVar", META, long.class);
            containerModes = new Method[] {owned(type, "doesFillContainers", HATCH, boolean.class), owned(type, "doesEmptyContainers", HATCH, boolean.class),
                owned(type, "canTankBeFilled", HATCH, boolean.class), owned(type, "canTankBeEmptied", HATCH, boolean.class)};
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
        Class<?> api = Class.forName("gregtech.api.GregTechAPI", false, type.getClassLoader()); Field field = api.getField("METATILEENTITIES");
        int flags = field.getModifiers();
        if (field.getDeclaringClass() != api || !Modifier.isPublic(flags) || !Modifier.isStatic(flags) || !Modifier.isFinal(flags)
            || !field.getType().isArray() || !field.getType().getComponentType().getName().equals("gregtech.api.interfaces.metatileentity.IMetaTileEntity"))
            throw gap("传感器原注册表声明变化");
        return field;
    }
    static Method owned(Class<?> type, String method, String owner, Class<?> result, Class<?>... arguments) throws ReflectiveOperationException, IOException {
        Method value = type.getMethod(method, arguments);
        if (!value.getDeclaringClass().getName().equals(owner) || value.getReturnType() != result || !Modifier.isPublic(value.getModifiers()) || Modifier.isStatic(value.getModifiers()))
            throw gap("传感器公开ABI最近声明不符：" + method);
        return value;
    }
    static Object call(Method method, Object target, Object... arguments) throws IOException {
        try { return method.invoke(target, arguments); }
        catch (ReflectiveOperationException | RuntimeException failure) { throw new IOException("传感器原ABI调用失败：" + method.getName(), ForgeGregTechMachines.cause(failure)); }
    }
    static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
