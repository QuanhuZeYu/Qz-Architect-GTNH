package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagInt;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechWirelessEnergyCoverProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 仅适配无线能源盖板的安装、调度和现场标记。正常供能源于原生tick。 */
final class GregTechWirelessEnergyCoverBinding {
    private static final String TYPE = "gregtech.common.covers.CoverEnergyWireless",
        LEGACY = "gregtech.common.covers.CoverLegacyData", COVER = "gregtech.common.covers.Cover",
        NETWORK = "gregtech.common.misc.WirelessNetworkManager", VALUES = "gregtech.api.enums.GTValues",
        VOLTAGE = "voltage", CYCLE = "energy_cycle", AMOUNT = "transferred_energy_per_operation";
    private static final int PERIOD = 20, FIRST_DAMAGE = 32383, LAST_DAMAGE = 32395;

    private GregTechWirelessEnergyCoverBinding() {}

    static GregTechCoverBindings.Binding binding() {
        return new GregTechCoverBindings.Binding() {
            @Override public String implementation() { return TYPE; }
            @Override public GregTechCoverBindings.RegistrationFacts capture(GregTechCoverBindings.RegistrationFacts facts,
                Object observed) throws IOException {
                try {
                    Class<?> type = facts.nativeType;
                    int id = (Integer) call(method(type, "getCoverID", COVER, int.class), observed);
                    int damage = id >>> 16;
                    if (damage < FIRST_DAMAGE || damage > LAST_DAMAGE) return facts;
                    ClassLoader loader = type.getClassLoader();
                    long cycle = (Long) read(staticField(nativeClass(NETWORK, loader), "ticks_between_energy_addition", NETWORK, long.class), null);
                    long amount = (Long) read(amountField(type), observed);
                    if (cycle < 1 || cycle > Integer.MAX_VALUE || amount <= 0 || amount % (2 * cycle) != 0) return facts;
                    long voltage = amount / (2 * cycle);
                    // 原生先以int计算2*voltage。MAX档在此处溢出，保留宿主能力缺口。
                    if (voltage < 1 || voltage > Integer.MAX_VALUE / 2 || !matchesTier(loader, damage, voltage)) return facts;
                    Map<String, Integer> integers = new LinkedHashMap<>();
                    integers.put(VOLTAGE, (int) voltage);
                    integers.put(CYCLE, (int) cycle);
                    return facts.withConstructorIntegers(integers);
                } catch (ReflectiveOperationException failure) { throw gap("无线能源盖板无法读取固定构造事实", failure); }
            }
            @Override public GregTechCoverBindings.Prepared prepare(GregTechCoverBindings.RegistrationFacts facts) throws IOException {
                if (!TYPE.equals(facts.implementation) || facts.minimumTickRate != PERIOD || facts.defaultTickRate != PERIOD
                    || facts.allowsAddition || !facts.builtinPlacer || facts.constructorIntegers.size() != 2) return null;
                Integer voltage = facts.constructorIntegers.get(VOLTAGE), cycle = facts.constructorIntegers.get(CYCLE);
                if (voltage == null || voltage < 1 || voltage > Integer.MAX_VALUE / 2 || cycle == null || cycle < 1) return null;
                try {
                    Class<?> type = facts.nativeType;
                    requireNativeAbi(type);
                    long amount = 2L * voltage * cycle;
                    GregTechCoverBindings.Prepared prepared = GregTechCoverBindings.configuredInteger(TYPE, PERIOD, PERIOD, false,
                        voltage, new EmptyData(), new Carrier(type, amount), new FixedTiming()).prepare(facts);
                    return GregTechCoverObservation.attach(prepared, facts, LEGACY, -1, 0, 0, 0, null);
                } catch (ReflectiveOperationException failure) { throw gap("无线能源盖板原生ABI不可用", failure); }
            }
        };
    }

    private static boolean matchesTier(ClassLoader loader, int damage, long voltage) throws ReflectiveOperationException, IOException {
        long[] tiers = (long[]) read(staticField(nativeClass(VALUES, loader), "V", VALUES, long[].class), null);
        int tier = damage - FIRST_DAMAGE + 1;
        if (tiers == null || tiers.length != 16 || tiers[tier] != voltage) return false;
        for (int index = 1; index <= LAST_DAMAGE - FIRST_DAMAGE + 1; index++)
            if (index != tier && tiers[index] == voltage) return false;
        return true;
    }

    private static Field amountField(Class<?> type) throws ReflectiveOperationException, IOException {
        Field field = type.getDeclaredField(AMOUNT);
        int modifiers = field.getModifiers();
        if (field.getType() != long.class || !Modifier.isPrivate(modifiers) || !Modifier.isFinal(modifiers) || Modifier.isStatic(modifiers))
            throw gap("无线能源盖板原生构造字段声明变化");
        field.setAccessible(true);
        return field;
    }

    private static void requireNativeAbi(Class<?> type) throws ReflectiveOperationException, IOException {
        Class<?> legacy = type.getSuperclass();
        if (legacy == null || !LEGACY.equals(legacy.getName()) || legacy.getSuperclass() == null || !COVER.equals(legacy.getSuperclass().getName()))
            throw gap("无线能源盖板原生继承链变化");
        method(type, "getMinimumTickRate", TYPE, int.class);
        method(type, "getDefaultTickRate", COVER, int.class);
        method(type, "allowsTickRateAddition", TYPE, boolean.class);
        method(type, "getTickRateAddition", COVER, int.class);
        method(type, "allowsCopyPasteTool", TYPE, boolean.class);
        method(type, "alwaysLookConnected", TYPE, boolean.class);
        method(type, "getVariable", LEGACY, int.class);
        method(type, "onPlayerAttach", COVER, void.class, EntityPlayer.class, ItemStack.class);
        for (String name : new String[] { "onCoverRemoval", "onCoverUnload", "onBaseTEDestroyed" }) method(type, name, COVER, void.class);
        if (!Modifier.isFinal(method(type, "readFromNbt", COVER, void.class, NBTTagCompound.class).getModifiers())
            || !Modifier.isFinal(method(type, "setTickRateAddition", COVER, void.class, int.class).getModifiers()))
            throw gap("无线能源盖板原生读取或周期声明变化");
        Method reader = legacy.getDeclaredMethod("readDataFromNbt", NBTBase.class);
        if (reader.getReturnType() != void.class || !Modifier.isProtected(reader.getModifiers()) || Modifier.isStatic(reader.getModifiers()))
            throw gap("无线能源盖板Legacy读取声明变化");
        try {
            type.getDeclaredMethod("readDataFromNbt", NBTBase.class);
            throw gap("无线能源盖板Legacy读取被覆盖");
        } catch (NoSuchMethodException absent) { /* 沿已核Legacy整数读取。 */ }
    }

    private static final class Carrier extends GregTechDebugEnergyCoverBinding.BasicEuCarrier {
        private final Field amount;
        private final Method variable, addition;
        private final long expectedAmount;
        Carrier(Class<?> type, long expectedAmount) throws ReflectiveOperationException, IOException {
            super(type.getClassLoader());
            this.amount = amountField(type);
            this.variable = method(type, "getVariable", LEGACY, int.class);
            this.addition = method(type, "getTickRateAddition", COVER, int.class);
            this.expectedAmount = expectedAmount;
        }
        @Override public void preflightObserved(Object cover) throws IOException {
            if ((Long) read(amount, cover) != expectedAmount) throw gap("无线能源盖板实例供能量偏离固定构造");
            checkMarker((Integer) call(variable, cover));
            if ((Integer) call(addition, cover) != 0) throw gap("无线能源盖板原生调度增量必须为0");
        }
        @Override public boolean retainsBinaryLegacyMarker() { return true; }
    }

    private static void checkMarker(NBTBase body) throws IOException {
        if (!(body instanceof NBTTagInt)) throw gap("无线能源盖板原生正文需要INT");
        checkMarker(((NBTTagInt) body).func_150287_d());
    }
    private static void checkMarker(int value) throws IOException {
        if (value != 0 && value != 1) throw gap("无线能源盖板原生调度标记必须为0或1");
    }

    private static final class EmptyData implements GregTechCoverBindings.Data {
        @Override public SemanticValue decode(NBTBase body) throws IOException {
            checkMarker(body);
            return SemanticValue.properties();
        }
        @Override public NBTBase encode(SemanticValue configuration) throws IOException {
            String problem = GregTechWirelessEnergyCoverProfile.profile().problem(configuration);
            if (!problem.isEmpty()) throw gap(problem);
            return new NBTTagInt(0);
        }
    }

    private static final class FixedTiming implements GregTechCoverBindings.Timing {
        @Override public int interval(int addition, NBTBase body, SemanticValue configuration) throws IOException {
            if (addition != 0) throw gap("无线能源盖板原生调度增量必须为0");
            return PERIOD;
        }
        @Override public int addition(int interval, NBTBase body, SemanticValue configuration) throws IOException {
            if (interval != PERIOD) throw gap("无线能源盖板正式周期必须为20");
            return 0;
        }
    }

    private static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
    private static ForgeBlockContent.HostEncodingGap gap(String message, ReflectiveOperationException cause) {
        return expectedGap(message, cause);
    }
}
