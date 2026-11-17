package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagInt;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCoverTransportProfiles;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 原生发布时冻结有限构造整数；重组与施工只消费固定事实，不缓存原生cover或注册factory。 */
public final class GregTechTransportCoverBindings {
    private static final String CONVEYOR = "gregtech.common.covers.CoverConveyor", PUMP = "gregtech.common.covers.CoverPump",
        STEAM_VALVE = "gregtech.common.covers.CoverSteamValve", ARM = "gregtech.common.covers.CoverArm",
        COVER = "gregtech.common.covers.Cover", LEGACY = "gregtech.common.covers.CoverLegacyData", IO = "gregtech.common.covers.CoverIOBase";
    private static final GregTechCoverBindings.Data DATA = new TransportData(), ARM_DATA = new ArmData();
    private GregTechTransportCoverBindings() {}
    public static GregTechCoverBindings.Binding conveyor() { return new TransportBinding(CONVEYOR); }
    public static GregTechCoverBindings.Binding pump() { return new TransportBinding(PUMP); }
    public static GregTechCoverBindings.Binding steamValve() { return new TransportBinding(STEAM_VALVE); }
    public static GregTechCoverBindings.Binding robotArm() { return new TransportBinding(ARM); }
    // SteamValve仅把原生流体predicate收窄为蒸汽，固定速率、调度和十二态配置仍属于Pump。
    private static String constructorOwner(String type) { return STEAM_VALVE.equals(type) ? PUMP : type; }
    private static String[] constructorFields(String type) {
        return CONVEYOR.equals(type) ? new String[] {"tickRate", "stacksPerTransfer", "itemsPerStack"}
            : new String[] {ARM.equals(type) ? "mTickRate" : "mTransferRate"};
    }
    private static final class TransportBinding implements GregTechCoverBindings.Binding {
        private final String implementation;
        TransportBinding(String implementation) { this.implementation = implementation; }
        @Override public String implementation() { return implementation; }
        @Override public GregTechCoverBindings.RegistrationFacts capture(GregTechCoverBindings.RegistrationFacts facts, Object cover) throws IOException {
            if (!implementation.equals(facts.implementation) || cover == null || cover.getClass() != facts.nativeType) throw gap("发布原生类型不符");
            Map<String, Integer> integers = new LinkedHashMap<>();
            try {
                for (String name : constructorFields(implementation)) {
                    Field field = constructorField(facts.nativeType, constructorOwner(implementation), name);
                    int value = field.getInt(cover); if (value <= 0) throw gap("构造整数须为正INT：" + name);
                    integers.put(name, value);
                }
            } catch (ReflectiveOperationException | SecurityException failure) { throw new IOException("传输盖板发布构造事实不可读", failure); }
            return facts.withConstructorIntegers(integers);
        }
        @Override public GregTechCoverBindings.Prepared prepare(GregTechCoverBindings.RegistrationFacts facts) throws IOException {
            if (!implementation.equals(facts.implementation) || !facts.allowsAddition || !facts.builtinPlacer) return null;
            String[] names = constructorFields(implementation);
            if (facts.constructorIntegers.size() != names.length) throw gap("缺固定原生构造整数事实");
            int[] values = new int[names.length];
            for (int i = 0; i < names.length; i++) {
                Integer value = facts.constructorIntegers.get(names[i]);
                if (value == null || value <= 0) throw gap("固定构造整数缺席或越域：" + names[i]); values[i] = value;
            }
            int minimum = PUMP.equals(constructorOwner(implementation)) ? 1 : values[0];
            if (facts.minimumTickRate != minimum || facts.defaultTickRate != minimum) throw gap("发布调度与固定构造事实不符");
            try {
                GregTechCoverBindings.Prepared prepared = new TransportPrepared(facts, names, values);
                // GT265机械臂原生保存仅export BYTE和两个INT槽；原decode生成方向TEXT与两个INT。
                return GregTechCoverObservation.attach(prepared, facts, ARM.equals(implementation) ? ARM : LEGACY,
                    ARM.equals(implementation) ? 3 : -1, 0, 3, ARM.equals(implementation) ? "export".length()
                        : Math.max(GregTechCoverObservation.longest(GregTechCoverTransportProfiles.DIRECTIONS),
                            Math.max(GregTechCoverObservation.longest(GregTechCoverTransportProfiles.CONDITIONS),
                                GregTechCoverObservation.longest(GregTechCoverTransportProfiles.OPPOSITE_FLOWS))), null);
            }
            catch (ReflectiveOperationException | SecurityException failure) { throw new IOException("传输盖板固定构造ABI不可用", failure); }
        }
    }
    private static Field constructorField(Class<?> type, String owner, String name) throws ReflectiveOperationException, IOException {
        // 不在子类盲查继承字段；SteamValve的声明类必须是直接父类CoverPump。
        Class<?> declaration = STEAM_VALVE.equals(type.getName()) ? type.getSuperclass() : type;
        if (declaration == null || !owner.equals(declaration.getName())) throw gap("构造字段父类owner不符：" + name);
        Field field = declaration.getDeclaredField(name); int modifiers = field.getModifiers();
        if (field.getDeclaringClass() != declaration || field.getType() != int.class || !Modifier.isFinal(modifiers) || Modifier.isStatic(modifiers)
            || PUMP.equals(owner) && !Modifier.isPublic(modifiers))
            throw gap("构造字段owner、类型或final资格不符：" + name);
        try { field.setAccessible(true); }
        catch (RuntimeException denied) { throw new IOException("传输盖板构造字段不可访问：" + name, denied); }
        return field;
    }
    /** 只核最近声明及真实owner，不调用原生读取、tick或传输。 */
    private static void inheritedBody(Class<?> type, String name, String owner, Class<?> result, Class<?>... arguments)
        throws ReflectiveOperationException, IOException {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            final Method body;
            try { body = current.getDeclaredMethod(name, arguments); }
            catch (NoSuchMethodException absent) { continue; }
            int modifiers = body.getModifiers();
            if (!owner.equals(current.getName()) || body.getReturnType() != result || !Modifier.isProtected(modifiers) || Modifier.isStatic(modifiers))
                throw gap("继承方法owner或签名不符：" + name);
            return;
        }
        throw new NoSuchMethodException(name);
    }
    private static final class TransportPrepared implements GregTechCoverBindings.Prepared {
        private final GregTechCoverBindings.RegistrationFacts facts;
        private final Constructor<?> constructor, context;
        private final Field[] parameters;
        private final int[] values;
        private final GregTechCoverBindings.Data data;
        TransportPrepared(GregTechCoverBindings.RegistrationFacts facts, String[] names, int[] values) throws ReflectiveOperationException, IOException {
            this.facts = facts; this.values = values.clone(); parameters = new Field[names.length];
            data = ARM.equals(facts.implementation) ? ARM_DATA : DATA;
            Class<?> type = facts.nativeType;
            String owner = constructorOwner(facts.implementation);
            for (int i = 0; i < names.length; i++) parameters[i] = constructorField(type, owner, names[i]);
            Class<?> contextType = nativeClass("gregtech.api.covers.CoverContext"), host = nativeClass("gregtech.api.interfaces.tileentity.ICoverable");
            context = contextType.getConstructor(ItemStack.class, ForgeDirection.class, host);
            Class<?>[] arguments = new Class<?>[values.length + 2]; arguments[0] = contextType;
            for (int i = 1; i < arguments.length - 1; i++) arguments[i] = int.class;
            arguments[arguments.length - 1] = nativeClass("gregtech.api.interfaces.ITexture");
            constructor = type.getConstructor(arguments);
            method(type, "getMinimumTickRate", owner, int.class);
            method(type, "getDefaultTickRate", COVER, int.class); method(type, "allowsTickRateAddition", COVER, boolean.class);
            if (!ARM.equals(facts.implementation)) method(type, "getVariable", LEGACY, int.class);
            method(type, "readFromNbt", COVER, void.class, NBTTagCompound.class);
            method(type, "onPlayerAttach", COVER, void.class, net.minecraft.entity.player.EntityPlayer.class, ItemStack.class);
            method(type, "onCoverRemoval", COVER, void.class);
            method(type, "onCoverScrewdriverClick", ARM.equals(facts.implementation) ? ARM : IO, void.class, net.minecraft.entity.player.EntityPlayer.class, float.class, float.class, float.class);
            method(type, "letsEnergyIn", owner, boolean.class); method(type, "letsEnergyOut", owner, boolean.class);
            if (PUMP.equals(owner)) {
                method(type, "doCoverThings", IO, void.class, byte.class, long.class);
                inheritedBody(type, "readDataFromNbt", LEGACY, void.class, NBTBase.class);
                inheritedBody(type, "doTransfer", PUMP, void.class, host);
                inheritedBody(type, "canTransferFluid", facts.implementation, boolean.class, net.minecraftforge.fluids.FluidStack.class);
            }
        }
        @Override public String implementation() { return facts.implementation; }
        @Override public int minimumTickRate() { return facts.minimumTickRate; }
        @Override public SemanticValue decode(NBTBase data) throws IOException { return this.data.decode(data); }
        @Override public NBTBase encode(SemanticValue configuration) throws IOException { return data.encode(configuration); }
        @Override public Object create(ItemStack item, ForgeDirection side, Object host) throws IOException {
            try {
                Object[] arguments = new Object[values.length + 2]; arguments[0] = context.newInstance(item.copy(), side, host);
                for (int i = 0; i < values.length; i++) arguments[i + 1] = values[i]; arguments[arguments.length - 1] = facts.overlay;
                Object cover = constructor.newInstance(arguments);
                if (cover.getClass() != facts.nativeType) throw gap("构造结果确切类型不符");
                for (int i = 0; i < parameters.length; i++) if (parameters[i].getInt(cover) != values[i]) throw gap("构造结果参数与发布事实不符");
                if (!Integer.valueOf(facts.minimumTickRate).equals(call(facts.nativeType.getMethod("getMinimumTickRate"), cover))
                    || !Integer.valueOf(facts.defaultTickRate).equals(call(facts.nativeType.getMethod("getDefaultTickRate"), cover))
                    || !Boolean.valueOf(facts.allowsAddition).equals(call(facts.nativeType.getMethod("allowsTickRateAddition"), cover)))
                    throw gap("构造结果调度与发布事实不符");
                return cover;
            } catch (InvocationTargetException failure) { throw new IOException("传输盖板正常构造失败", failure.getCause()); }
            catch (ReflectiveOperationException failure) { throw new IOException("传输盖板构造ABI不可调用", failure); }
        }
        // 265的电缆reloadLocks只看letsEnergyIn/Out；传输族都恒true，配置不改变电缆锁。
        // Item/FluidPipe沿MetaPipe空reloadLocks，传输现场直接读取letsItems/letsFluid；无需借快门专属刷新。
        @Override public void preflightPrototype(Object prototype) {}
        @Override public void preflightCarrier(Object host) {}
        @Override public void afterApply(Object host) {}
    }
    private static final class ArmData implements GregTechCoverBindings.Data {
        @Override public SemanticValue decode(NBTBase data) throws IOException {
            if (!(data instanceof NBTTagCompound)) throw gap("机械臂来源需要正常保存的三字段COMPOUND");
            NBTTagCompound tag = (NBTTagCompound) data;
            if (tag.func_150296_c().size() != 3 || !tag.hasKey("export", 1) || tag.getByte("export") < 0 || tag.getByte("export") > 1
                || !tag.hasKey("internalSlotId", 3) || !tag.hasKey("externalSlotId", 3)
                || tag.getInteger("internalSlotId") < 0 || tag.getInteger("externalSlotId") < 0)
                throw gap("机械臂来源需要唯一BOOLEAN export与非负INT内外槽");
            return SemanticValue.properties(
                SemanticValue.property("direction", SemanticValue.text(tag.getBoolean("export") ? "export" : "import")),
                SemanticValue.property("self_slot", SemanticValue.intValue(tag.getInteger("internalSlotId") - 1)),
                SemanticValue.property("neighbor_slot", SemanticValue.intValue(tag.getInteger("externalSlotId") - 1)));
        }
        @Override public NBTBase encode(SemanticValue values) throws IOException {
            String problem = GregTechCoverTransportProfiles.robotArm().problem(values); if (!problem.isEmpty()) throw gap(problem);
            NBTTagCompound tag = new NBTTagCompound();
            tag.setBoolean("export", "export".equals(SemanticFields.text(values, "direction")));
            tag.setInteger("internalSlotId", (int) (SemanticFields.get(values, "self_slot").bits() + 1));
            tag.setInteger("externalSlotId", (int) (SemanticFields.get(values, "neighbor_slot").bits() + 1));
            return tag;
        }
    }
    private static final class TransportData implements GregTechCoverBindings.Data {
        @Override public SemanticValue decode(NBTBase data) throws IOException {
            if (!(data instanceof NBTTagInt)) throw gap("来源d需要INT");
            int value = ((NBTTagInt) data).func_150287_d(); if (value < 0 || value > 11) throw gap("来源d超出十二项正常策略，保留原资料");
            return SemanticValue.properties(
                SemanticValue.property("direction", SemanticValue.text(GregTechCoverTransportProfiles.DIRECTIONS.get(value % 2))),
                SemanticValue.property("condition", SemanticValue.text(GregTechCoverTransportProfiles.CONDITIONS.get(value % 6 / 2))),
                SemanticValue.property("opposite_flow", SemanticValue.text(GregTechCoverTransportProfiles.OPPOSITE_FLOWS.get(value / 6))));
        }
        @Override public NBTBase encode(SemanticValue configuration) throws IOException {
            String problem = GregTechCoverTransportProfiles.transport().problem(configuration); if (!problem.isEmpty()) throw gap(problem);
            int direction = GregTechCoverTransportProfiles.DIRECTIONS.indexOf(SemanticFields.text(configuration, "direction"));
            int condition = GregTechCoverTransportProfiles.CONDITIONS.indexOf(SemanticFields.text(configuration, "condition"));
            int opposite = GregTechCoverTransportProfiles.OPPOSITE_FLOWS.indexOf(SemanticFields.text(configuration, "opposite_flow"));
            return new NBTTagInt(direction + condition * 2 + opposite * 6);
        }
    }
    private static ForgeBlockContent.HostEncodingGap gap(String problem) { return new ForgeBlockContent.HostEncodingGap("GT传输盖板：" + problem); }
}
