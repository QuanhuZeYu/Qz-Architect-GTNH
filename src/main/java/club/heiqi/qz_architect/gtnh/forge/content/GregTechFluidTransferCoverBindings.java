package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.content.gregtech.GregTechFluidTransferCoverProfiles.*;
import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Collections;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagInt;
import net.minecraftforge.fluids.IFluidHandler;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechFluidTransferCoverProfiles;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 调度和材料界限归固定Prepared；还原只写盖板状态，不推进流体传输。 */
public final class GregTechFluidTransferCoverBindings {
    private static final String COVER = "gregtech.common.covers.Cover", LEGACY = "gregtech.common.covers.CoverLegacyData",
        DRAIN_TYPE = "gregtech.common.covers.CoverDrain", REGULATOR_TYPE = "gregtech.common.covers.CoverFluidRegulator",
        STEAM_TYPE = "gregtech.common.covers.CoverSteamRegulator", TRANSFER_RATE = "mTransferRate";
    private static final int IMPORT_MINIMUM = 50, NO_FLUID_MINIMUM = 1, MAX_ADDITION = 1200;
    private static final int MIN_PERIOD = 1, MAX_PERIOD = 2048;
    private static final DrainData DRAIN_DATA = new DrainData();
    private GregTechFluidTransferCoverBindings() {}

    public static GregTechCoverBindings.Binding drain() {
        return GregTechCoverObservation.fixed(new GregTechCoverBindings.Binding() {
            @Override public String implementation() { return DRAIN_TYPE; }
            @Override public GregTechCoverBindings.Prepared prepare(GregTechCoverBindings.RegistrationFacts facts) throws IOException {
                if (!DRAIN_TYPE.equals(facts.implementation)) return null;
                try {
                    requireNativeAbi(facts.nativeType, LEGACY, DRAIN_TYPE, COVER);
                    return GregTechCoverBindings.configured(DRAIN_TYPE, IMPORT_MINIMUM, IMPORT_MINIMUM, true, true, null, 0,
                        DRAIN_DATA, new MachineOnly(facts.nativeType.getClassLoader()), DRAIN_DATA).prepare(facts);
                } catch (ReflectiveOperationException failure) { throw new IOException("排液盖板原生ABI不可用", failure); }
            }
        }, LEGACY, -1, 0, 2, Math.max(GregTechCoverObservation.longest(DRAIN_MODES), GregTechCoverObservation.longest(DRAIN_CONDITIONS)));
    }

    public static GregTechCoverBindings.Binding regulator() { return new RegulatorBinding(REGULATOR_TYPE); }
    public static GregTechCoverBindings.Binding steamRegulator() { return new RegulatorBinding(STEAM_TYPE); }

    private static final class RegulatorBinding implements GregTechCoverBindings.Binding {
        private final String implementation;
        RegulatorBinding(String implementation) { this.implementation = implementation; }
        @Override public String implementation() { return implementation; }
        @Override public GregTechCoverBindings.RegistrationFacts capture(GregTechCoverBindings.RegistrationFacts facts, Object cover) throws IOException {
            if (!implementation.equals(facts.implementation) || cover == null || cover.getClass() != facts.nativeType)
                throw gap("调节器发布观察的确切实现不符");
            try {
                int rate = transferRate(facts.nativeType).getInt(cover);
                if (rate <= 0) throw gap("调节器材料速率须为正INT");
                return facts.withConstructorIntegers(Collections.singletonMap(TRANSFER_RATE, rate));
            } catch (ReflectiveOperationException failure) { throw new IOException("调节器材料速率不可读", failure); }
        }
        @Override public GregTechCoverBindings.Prepared prepare(GregTechCoverBindings.RegistrationFacts facts) throws IOException {
            if (!implementation.equals(facts.implementation)) return null;
            Integer rate = facts.constructorIntegers.get(TRANSFER_RATE);
            if (facts.constructorIntegers.size() != 1 || rate == null || rate <= 0) throw gap("调节器缺少所属材料的固定正INT速率");
            try {
                Class<?> type = facts.nativeType;
                requireNativeAbi(type, REGULATOR_TYPE, REGULATOR_TYPE, REGULATOR_TYPE);
                ClassLoader loader = type.getClassLoader();
                requireRegulatorDomain(type, loader);
                RegulatorData data = new RegulatorData(rate);
                GregTechCoverBindings.Prepared prepared = GregTechCoverBindings.configured(implementation, MIN_PERIOD, MIN_PERIOD, false, true,
                    transferRate(type), rate, data, new MachineOnly(loader), data).prepare(facts);
                // 蒸汽调节器仅收窄传输流体，原生读写和三个保存标量都由流体调节器父类提供。
                return GregTechCoverObservation.attach(prepared, facts, REGULATOR_TYPE, 3, 0, 2,
                    GregTechCoverObservation.longest(REGULATOR_CONDITIONS), null);
            } catch (ReflectiveOperationException failure) { throw new IOException("调节器原生ABI不可用", failure); }
        }
    }

    private static Field transferRate(Class<?> type) throws ReflectiveOperationException, IOException {
        Field field = field(type, TRANSFER_RATE, REGULATOR_TYPE, int.class);
        if (!Modifier.isFinal(field.getModifiers())) throw gap("调节器材料速率声明须为final");
        return field;
    }

    private static void requireNativeAbi(Class<?> type, String readOwner, String minimumOwner, String additionOwner)
        throws ReflectiveOperationException, IOException {
        method(type, "getMinimumTickRate", minimumOwner, int.class);
        method(type, "getDefaultTickRate", COVER, int.class);
        method(type, "allowsTickRateAddition", additionOwner, boolean.class);
        if (!Modifier.isFinal(method(type, "readFromNbt", COVER, void.class, NBTTagCompound.class).getModifiers())
            || !Modifier.isFinal(method(type, "setTickRateAddition", COVER, void.class, int.class).getModifiers()))
            throw gap("原生读入和周期增量入口须为final");
        // 共同入口先设置tra，再分派d；核验最近声明，避免子类覆盖固定正文读取。
        for (Class<?> owner = type; owner != null; owner = owner.getSuperclass()) {
            final Method read;
            try { read = owner.getDeclaredMethod("readDataFromNbt", NBTBase.class); }
            catch (NoSuchMethodException absent) { continue; }
            if (!readOwner.equals(owner.getName()) || read.getReturnType() != void.class
                || !Modifier.isProtected(read.getModifiers()) || Modifier.isStatic(read.getModifiers()))
                throw gap("原生正文读取声明变化");
            return;
        }
        throw new NoSuchMethodException("readDataFromNbt");
    }

    private static void requireRegulatorDomain(Class<?> type, ClassLoader loader) throws ReflectiveOperationException, IOException {
        if (staticField(type, "TICK_RATE_MIN", REGULATOR_TYPE, int.class).getInt(null) != MIN_PERIOD
            || staticField(type, "TICK_RATE_MAX", REGULATOR_TYPE, int.class).getInt(null) != MAX_PERIOD)
            throw gap("调节器原生周期范围变化");
        Object[] conditions = nativeClass(REGULATOR_TYPE + "$Conditional", loader).getEnumConstants();
        if (conditions == null || conditions.length != 3 || !"Always".equals(((Enum<?>) conditions[0]).name())
            || !"Conditional".equals(((Enum<?>) conditions[1]).name()) || !"Inverted".equals(((Enum<?>) conditions[2]).name()))
            throw gap("调节器原生条件顺序变化");
    }

    static GregTechCoverBindings.Hooks machineOnly(ClassLoader loader) throws ClassNotFoundException { return new MachineOnly(loader); }

    private static final class MachineOnly implements GregTechCoverBindings.Hooks {
        private final Class<?> prototypeType, hostType;
        MachineOnly(ClassLoader loader) throws ClassNotFoundException {
            prototypeType = nativeClass(GregTechMetaFacts.META, loader);
            hostType = nativeClass(GregTechMetaFacts.BASE, loader);
        }
        // 没有额外离场义务；原生已存在的管道盖板允许随旧主体移除。
        @Override public void preflightRemoval(Object host) {}
        @Override public boolean requiresRestoreSideCheck() { return true; }
        // MetaPipeEntity（含框架）不属于MetaTileEntity；暂不接管管道连通性。
        @Override public void preflightPrototype(Object prototype) throws IOException {
            if (!prototypeType.isInstance(prototype) || !IFluidHandler.class.isAssignableFrom(hostType))
                throw gap("流体传输盖板需要标准MetaTileEntity原型与流体接口");
        }
        @Override public void preflightCarrier(Object host) throws IOException {
            if (host == null || host.getClass() != hostType || !(host instanceof IFluidHandler))
                throw gap("流体传输盖板需要标准BaseMetaTileEntity载体与流体接口");
        }
    }

    private static final class DrainData implements GregTechCoverBindings.Data, GregTechCoverBindings.Timing {
        @Override public SemanticValue decode(NBTBase body) throws IOException {
            if (!(body instanceof NBTTagInt)) throw gap("排液盖板正文需要INT");
            int state = ((NBTTagInt) body).func_150287_d();
            if (state < 0 || state >= 6) throw gap("排液盖板正文超出原生六态");
            return SemanticValue.properties(SemanticValue.property("mode", SemanticValue.text(DRAIN_MODES.get(state / 3))),
                SemanticValue.property("condition", SemanticValue.text(DRAIN_CONDITIONS.get(state % 3))));
        }
        @Override public NBTBase encode(SemanticValue configuration) throws IOException {
            validate(GregTechFluidTransferCoverProfiles.drain().problem(configuration));
            int mode = DRAIN_MODES.indexOf(SemanticFields.text(configuration, "mode"));
            int condition = DRAIN_CONDITIONS.indexOf(SemanticFields.text(configuration, "condition"));
            return new NBTTagInt(mode * 3 + condition);
        }
        @Override public int interval(int addition, NBTBase body, SemanticValue config) throws IOException {
            return minimum(config) + validAddition(addition);
        }
        @Override public int addition(int interval, NBTBase body, SemanticValue config) throws IOException {
            int minimum = minimum(config);
            if (interval < minimum || interval > minimum + MAX_ADDITION) throw gap("排液盖板周期超出所属模式的可用区间");
            return interval - minimum;
        }
        private static int minimum(SemanticValue config) {
            return DRAIN_MODES.get(0).equals(SemanticFields.text(config, "mode")) ? IMPORT_MINIMUM : NO_FLUID_MINIMUM;
        }
        private static int validAddition(int addition) throws IOException {
            if (addition < 0 || addition > MAX_ADDITION) throw gap("排液盖板原生tra须为0到1200");
            return addition;
        }
    }

    private static final class RegulatorData implements GregTechCoverBindings.Data, GregTechCoverBindings.Timing {
        private static final String SPEED = "mSpeed", PERIOD = "mTickRate", CONDITION = "mCondition";
        private final int rate;
        RegulatorData(int rate) { this.rate = rate; }
        @Override public SemanticValue decode(NBTBase body) throws IOException {
            if (!(body instanceof NBTTagCompound)) throw gap("调节器正文需要三个标量的COMPOUND");
            NBTTagCompound tag = (NBTTagCompound) body;
            if (tag.func_150296_c().size() != 3 || !tag.hasKey(SPEED, 3) || !tag.hasKey(PERIOD, 3) || !tag.hasKey(CONDITION, 1))
                throw gap("调节器正文需要INT mSpeed、INT mTickRate与BYTE mCondition");
            int condition = tag.getByte(CONDITION);
            if (condition < 0 || condition >= REGULATOR_CONDITIONS.size()) throw gap("调节器正文超出原生三态条件");
            int amount = tag.getInteger(SPEED);
            requireAmount(amount, tag.getInteger(PERIOD));
            return SemanticValue.properties(SemanticValue.property(AMOUNT_PER_CYCLE, SemanticValue.intValue(amount)),
                SemanticValue.property("condition", SemanticValue.text(REGULATOR_CONDITIONS.get(condition))));
        }
        @Override public NBTBase encode(SemanticValue configuration) throws IOException {
            validate(GregTechFluidTransferCoverProfiles.regulator().problem(configuration));
            NBTTagCompound tag = new NBTTagCompound();
            tag.setInteger(SPEED, (int) SemanticFields.get(configuration, AMOUNT_PER_CYCLE).bits());
            tag.setByte(CONDITION, (byte) REGULATOR_CONDITIONS.indexOf(SemanticFields.text(configuration, "condition")));
            return tag;
        }
        @Override public int interval(int addition, NBTBase body, SemanticValue config) throws IOException {
            // 原生通用setter仍可读入非零tra，但调节器UI禁止增加；不把两处周期压成有损正式配置。
            if (addition != 0) throw gap("调节器原生tra须为0，周期由mTickRate决定");
            return ((NBTTagCompound) body).getInteger(PERIOD);
        }
        @Override public int addition(int interval, NBTBase body, SemanticValue config) throws IOException {
            NBTTagCompound tag = (NBTTagCompound) body;
            requireAmount(tag.getInteger(SPEED), interval);
            tag.setInteger(PERIOD, interval);
            return 0;
        }
        private void requireAmount(int amount, int interval) throws IOException {
            if (interval < MIN_PERIOD || interval > MAX_PERIOD) throw gap("调节器周期须为1到2048");
            // 先用long乘法再封顶，保留正负对称范围；INT_MIN不在原生getMinSpeed范围内。
            long maximum = Math.min(Integer.MAX_VALUE, (long) rate * interval);
            if (amount < -maximum || amount > maximum) throw gap("调节器每周期传输量超出材料速率与周期上限");
        }
    }

    private static void validate(String problem) throws IOException { if (!problem.isEmpty()) throw gap(problem); }
    private static ForgeBlockContent.HostEncodingGap gap(String problem) { return new ForgeBlockContent.HostEncodingGap(problem); }
}
