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
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidStack;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechToxicSensorProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;

/** exact ToxicSensor3019的免费GUI配置；固定原型事实随所属Binding快照持有，执行只调原公开setter。 */
public final class GregTechToxicSensorBinding implements GregTechMetaBindings.Binding {
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) { return configurationAvailable(definition); }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) { return required(definition, state); }
    public static final String TYPE = "gregtech.common.tileentities.machines.multi.MTEToxicResidueSensor";
    public static final int META_ID = 3019;
    private static final String CANONICAL = "hatch.toxicresiduesensor";
    private static final String HATCH = "gregtech.api.metatileentity.implementations.MTEHatch";
    private static final String TANK = "gregtech.api.metatileentity.implementations.MTEBasicTank";
    private static final String TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock";
    private static final String META = "gregtech.api.metatileentity.MetaTileEntity", COMMON = "gregtech.api.metatileentity.CommonMetaTileEntity";
    private volatile Map<Object, Facts> published = Collections.emptyMap();

    public static boolean supported(Object prototype) { return prototype != null && TYPE.equals(prototype.getClass().getName()); }
    @Override public boolean probe(Object prototype) {
        if (!supported(prototype)) return false;
        synchronized (this) {
            try {
                Facts facts = published.get(prototype);
                if (facts != null) { facts.shape(prototype); return true; }
                facts = new Facts(prototype);
                Map<Object, Facts> next = new IdentityHashMap<>(published);
                next.put(prototype, facts);
                published = Collections.unmodifiableMap(next);
                return true;
            } catch (ReflectiveOperationException | IOException | LinkageError unavailable) {
                org.apache.logging.log4j.LogManager.getLogger(GregTechToxicSensorBinding.class).warn("毒性残留传感器固定原型ABI准入失败", unavailable);
                return false;
            }
        }
    }
    public static boolean configurationAvailable(ForgeGregTechMachines.Definition definition) {
        return definition != null && supported(definition.prototype()) && definition.id == META_ID && !definition.pipe
            && CANONICAL.equals(definition.nativeCanonical) && definition.profiles.has(GregTechToxicSensorProfile.ID);
    }
    public static String required(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        if (definition == null || !supported(definition.prototype())) return "";
        if (!configurationAvailable(definition)) return "毒性残留传感器缺少本次固定配置能力";
        state = definition.profiles.normalize(state);
        String invalid = GregTechToxicSensorProfile.INSTANCE.validate(SemanticFields.get(SemanticFields.get(state, "profiles"), GregTechToxicSensorProfile.ID));
        if (!invalid.isEmpty()) return invalid;
        SemanticValue inventory = SemanticFields.get(state, "inventory"), items = SemanticFields.get(inventory, "items");
        if (inventory != null && (SemanticFields.integer(inventory, "slots", -1) != 0 || items == null
            || items.type != SemanticValue.Type.LIST || !items.list().isEmpty())) return "毒性残留传感器只拥有原生零槽空库存";
        return "";
    }
    @Override public boolean permitsLocalDefaultModes(ForgeGregTechMachines.Definition definition, String declaringOwner) {
        return TYPE.equals(declaringOwner) && configurationAvailable(definition)
            && definition.profiles.binding(GregTechToxicSensorProfile.ID) == this && published.containsKey(definition.prototype());
    }
    private Facts facts(ForgeGregTechMachines.Definition definition) throws IOException {
        if (!configurationAvailable(definition) || definition.profiles.binding(GregTechToxicSensorProfile.ID) != this)
            throw gap("毒性残留传感器Definition不属于本次固定Binding");
        Facts facts = published.get(definition.prototype());
        if (facts == null) throw gap("毒性残留传感器缺少固定原型事实");
        facts.shape(definition.prototype());
        ItemStack item = definition.stack();
        if (item.getItem() != facts.item || item.getItemDamage() != META_ID || item.stackSize != 1 || item.getTagCompound() != null)
            throw gap("毒性残留传感器原成品身份变化");
        return facts;
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound source, NBTTagCompound physical, int slots) throws IOException {
        Facts facts = facts(definition);
        if (slots != 0) throw gap("毒性残留传感器捕获须为原生零槽");
        String invalid = GregTechToxicSensorProfile.INSTANCE.sourceProblem(ForgeSemanticNbt.project(source));
        if (!invalid.isEmpty()) throw gap(invalid);
        return GregTechToxicSensorProfile.value(source.getInteger("mThreshold"), source.getBoolean("mInverted"),
            facts.semanticType(source.getInteger("thresholdType")));
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        String invalid = GregTechToxicSensorProfile.INSTANCE.validate(value);
        if (!invalid.isEmpty()) throw gap(invalid);
        Facts facts = facts(definition);
        facts.shape(meta == null ? definition.prototype() : meta);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        preflight(definition, value, meta);
        if (meta == null) throw gap("毒性残留传感器配置缺少当前MTE");
        Facts facts = facts(definition);
        Object inventory = call(facts.real, meta);
        // 类型setter会夹旧阈值；先切命名模式，再写目标阈值，等同原GUI允许的操作次序。
        Object mode = facts.nativeType(SemanticFields.text(value, "threshold_type"));
        call(facts.setThresholdType, meta, mode);
        call(facts.setThreshold, meta, GregTechToxicSensorProfile.threshold(value));
        call(facts.setInverted, meta, SemanticFields.flag(value, "inverted"));
        int threshold = (Integer) call(facts.getThreshold, meta);
        boolean inverted = (Boolean) call(facts.isInverted, meta);
        if (threshold != GregTechToxicSensorProfile.threshold(value) || inverted != SemanticFields.flag(value, "inverted")
            || call(facts.getThresholdType, meta) != mode || call(facts.real, meta) != inventory)
            throw new IOException("毒性残留传感器阈值/反转/命名模式或原库存引用读回不符");
        facts.shape(meta);
    }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {
        // isOn是原生输出状态；同TE只换玩家配置，保运行原值，不重放读数或红石。
        tag.removeTag("mThreshold");
        tag.removeTag("mInverted");
        tag.removeTag("thresholdType");
    }
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        preflight(definition, value, null);
        tag.setInteger("mThreshold", GregTechToxicSensorProfile.threshold(value));
        tag.setBoolean("mInverted", SemanticFields.flag(value, "inverted"));
        tag.setInteger("thresholdType", ((Enum<?>) facts(definition).nativeType(SemanticFields.text(value, "threshold_type"))).ordinal());
    }

    /** 只在固定probe中取得原表与原成品引用；热路径不重新查询全局GT注册表，不访问world或创建TE。 */
    private static final class Facts {
        final Object prototype;
        final Object[] registry;
        final Class<?> type;
        final Field tier, fluid;
        final Object flat, percentage;
        final Method name, size, real, base, baseMeta, baseId, getThreshold, setThreshold, isInverted, setInverted, getThresholdType, setThresholdType;
        final Method capacity, euCapacity, steamCapacity, energy, steam;
        final Method[] containerModes;
        final Item item;
        Facts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype;
            type = prototype.getClass();
            ClassLoader loader = type.getClassLoader();
            Class<?> ancestor = type;
            for (String owner : new String[] { TYPE, HATCH, TANK, TIERED, META, COMMON }) {
                if (ancestor != Class.forName(owner, false, loader) || ancestor != Class.forName(owner, false, GregTechToxicSensorBinding.class.getClassLoader()))
                    throw gap("毒性残留传感器父链/classSpace不符：" + owner);
                ancestor = ancestor.getSuperclass();
            }
            Class<?> api = Class.forName("gregtech.api.GregTechAPI", false, loader);
            Field registryField = api.getField("METATILEENTITIES");
            int flags = registryField.getModifiers();
            if (registryField.getDeclaringClass() != api || !Modifier.isPublic(flags) || !Modifier.isStatic(flags) || !Modifier.isFinal(flags)
                || !registryField.getType().isArray() || !registryField.getType().getComponentType().getName().equals("gregtech.api.interfaces.metatileentity.IMetaTileEntity"))
                throw gap("毒性残留传感器原注册表声明变化");
            registry = (Object[]) registryField.get(null);
            tier = type.getField("mTier");
            if (tier.getType() != byte.class || !tier.getDeclaringClass().getName().equals(TIERED) || !Modifier.isPublic(tier.getModifiers())
                || !Modifier.isFinal(tier.getModifiers()) || Modifier.isStatic(tier.getModifiers())) throw gap("毒性残留传感器tier声明变化");
            name = owned(type, "getMetaName", COMMON, String.class);
            size = GregTechInventoryAbi.size(type, COMMON);
            real = owned(type, "getRealInventory", COMMON, ItemStack[].class);
            getThreshold = owned(type, "getThreshold", TYPE, int.class);
            setThreshold = owned(type, "setThreshold", TYPE, void.class, int.class);
            isInverted = owned(type, "isInverted", TYPE, boolean.class);
            setInverted = owned(type, "setInverted", TYPE, void.class, boolean.class);
            owned(type, "initDefaultModes", TYPE, void.class, NBTTagCompound.class);
            owned(type, "isFacingValid", TYPE, boolean.class, ForgeDirection.class);
            owned(type, "isValidSlot", TYPE, boolean.class, int.class);
            owned(type, "saveNBTData", TYPE, void.class, NBTTagCompound.class);
            owned(type, "loadNBTData", TYPE, void.class, NBTTagCompound.class);
            Class<?> modeType = Class.forName(TYPE + "$ThresholdType", false, loader);
            if (!modeType.isEnum() || modeType.getDeclaringClass() != type || !Modifier.isPublic(modeType.getModifiers())
                || !Modifier.isStatic(modeType.getModifiers()) || !Modifier.isFinal(modeType.getModifiers())) throw gap("毒性残留传感器原枚举声明变化");
            Object[] modes = modeType.getEnumConstants();
            if (modes == null || modes.length != 2 || !"FLAT".equals(((Enum<?>) modes[0]).name())
                || !"PERCENTAGE".equals(((Enum<?>) modes[1]).name())) throw gap("毒性残留传感器原枚举名称或编码变化");
            flat = modes[0]; percentage = modes[1];
            Method maximum = owned(modeType, "getMaxCapacity", modeType.getName(), int.class);
            if ((Integer) call(maximum, flat) != Integer.MAX_VALUE || (Integer) call(maximum, percentage) != 100) throw gap("毒性残留传感器GUI枚举容量常量变化");
            getThresholdType = owned(type, "getThresholdType", TYPE, modeType);
            setThresholdType = owned(type, "setThresholdType", TYPE, void.class, modeType);
            Field threshold = type.getDeclaredField("threshold"), inverted = type.getDeclaredField("inverted"), mode = type.getDeclaredField("thresholdType");
            if (threshold.getType() != int.class || inverted.getType() != boolean.class || mode.getType() != modeType) throw gap("毒性残留传感器原配置字段类型变化");
            for (Field field : new Field[] {threshold, inverted, mode})
                if (!Modifier.isPrivate(field.getModifiers()) || Modifier.isStatic(field.getModifiers()) || Modifier.isFinal(field.getModifiers()))
                    throw gap("毒性残留传感器原配置字段声明变化");
            fluid = type.getField("mFluid");
            if (!fluid.getDeclaringClass().getName().equals(TANK) || fluid.getType() != FluidStack.class || !Modifier.isPublic(fluid.getModifiers())
                || Modifier.isStatic(fluid.getModifiers()) || Modifier.isFinal(fluid.getModifiers())) throw gap("毒性残留传感器原流体字段声明变化");
            capacity = owned(type, "getCapacity", COMMON, int.class);
            euCapacity = owned(type, "maxEUStore", META, long.class); steamCapacity = owned(type, "maxSteamStore", META, long.class);
            energy = owned(type, "getEUVar", META, long.class); steam = owned(type, "getSteamVar", META, long.class);
            containerModes = new Method[] {owned(type, "doesFillContainers", HATCH, boolean.class), owned(type, "doesEmptyContainers", HATCH, boolean.class),
                owned(type, "canTankBeFilled", HATCH, boolean.class), owned(type, "canTankBeEmptied", HATCH, boolean.class)};
            Class<?> tileInterface = Class.forName("gregtech.api.interfaces.tileentity.IGregTechTileEntity", false, loader);
            base = owned(type, "getBaseMetaTileEntity", META, tileInterface);
            Class<?> baseType = Class.forName("gregtech.api.metatileentity.BaseMetaTileEntity", false, loader);
            baseMeta = owned(baseType, "getMetaTileEntity", baseType.getName(), Class.forName("gregtech.api.interfaces.metatileentity.IMetaTileEntity", false, loader));
            baseId = owned(baseType, "getMetaTileID", baseType.getName(), int.class);
            Method stack = owned(type, "getStackForm", META, ItemStack.class, long.class);
            ItemStack product = (ItemStack) call(stack, prototype, 1L);
            if (product == null || product.stackSize != 1 || product.getItemDamage() != META_ID || product.getTagCompound() != null
                || product.getItem() == null || product.getItem().getClass() != Class.forName("gregtech.common.blocks.ItemMachines", false, loader))
                throw gap("毒性残留传感器成品不是原3019机器物品");
            item = product.getItem();
            shape(prototype);
        }
        Object nativeType(String name) throws IOException {
            if (GregTechToxicSensorProfile.FLAT.equals(name)) return flat;
            if (GregTechToxicSensorProfile.PERCENTAGE.equals(name)) return percentage;
            throw gap("毒性残留传感器命名模式没有固定原枚举");
        }
        String semanticType(int ordinal) throws IOException {
            if (ordinal == 0) return GregTechToxicSensorProfile.FLAT;
            if (ordinal == 1) return GregTechToxicSensorProfile.PERCENTAGE;
            throw gap("毒性残留传感器原模式不是已核编码0/1");
        }
        void shape(Object meta) throws IOException {
            try {
                if (registry == null || registry.length <= META_ID || registry[META_ID] != prototype || meta == null || meta.getClass() != type
                    || tier.getByte(meta) != 7 || !CANONICAL.equals(call(name, meta)) || (Integer) call(size, meta) != 0)
                    throw gap("毒性残留传感器固定注册/身份/tier或零槽声明变化");
                ItemStack[] inventory = (ItemStack[]) call(real, meta);
                if (inventory == null || inventory.length != 0) throw gap("毒性残留传感器底层原库存不再是零槽");
                if (fluid.get(meta) != null || (Integer) call(capacity, meta) != 0 || (Long) call(euCapacity, meta) != 0
                    || (Long) call(steamCapacity, meta) != 0 || (Long) call(energy, meta) != 0 || (Long) call(steam, meta) != 0)
                    throw gap("毒性残留传感器只拥有原零流体/EU/steam本地资源能力");
                for (Method mode : containerModes) if ((Boolean) call(mode, meta)) throw gap("毒性残留传感器原容器/流体接受能力变化");
                Object tile = call(base, meta);
                if (tile == null || call(baseMeta, tile) != meta || (Integer) call(baseId, tile) != META_ID)
                    throw gap("毒性残留传感器原MTE与载体身份变化");
            } catch (IllegalAccessException failure) { throw new IOException("毒性残留传感器固定事实读取失败", failure); }
        }
    }
    private static Method owned(Class<?> type, String method, String owner, Class<?> result, Class<?>... arguments) throws ReflectiveOperationException, IOException {
        Method value = type.getMethod(method, arguments);
        if (!value.getDeclaringClass().getName().equals(owner) || value.getReturnType() != result || !Modifier.isPublic(value.getModifiers()) || Modifier.isStatic(value.getModifiers()))
            throw gap("毒性残留传感器公开ABI最近声明不符：" + method);
        return value;
    }
    private static Object call(Method method, Object target, Object... arguments) throws IOException {
        try { return method.invoke(target, arguments); }
        catch (ReflectiveOperationException | RuntimeException failure) { throw new IOException("毒性残留传感器原ABI调用失败：" + method.getName(), ForgeGregTechMachines.cause(failure)); }
    }
    private static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
