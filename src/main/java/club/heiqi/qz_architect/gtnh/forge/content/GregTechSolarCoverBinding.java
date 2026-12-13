package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Collections;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagInt;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechSolarCoverProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 固定材料电压沿共同构造与回证；恢复只写污垢，不回放产能、天气或增污tick。 */
public final class GregTechSolarCoverBinding {
    private static final String SOLAR = "gregtech.common.covers.CoverSolarPanel", LEGACY = "gregtech.common.covers.CoverLegacyData",
        COVER = "gregtech.common.covers.Cover", VOLTAGE = "mVoltage",
        HOST = "gregtech.api.interfaces.tileentity.ICoverable", ENERGY = "gregtech.api.interfaces.tileentity.IEnergyConnected";

    private GregTechSolarCoverBinding() {}

    public static GregTechCoverBindings.Binding binding() { return new SolarBinding(); }

    private static final class SolarBinding implements GregTechCoverBindings.Binding {
        @Override public String implementation() { return SOLAR; }
        @Override public GregTechCoverBindings.RegistrationFacts capture(GregTechCoverBindings.RegistrationFacts facts, Object cover) throws IOException {
            if (!SOLAR.equals(facts.implementation) || cover == null || cover.getClass() != facts.nativeType)
                throw gap("太阳能盖板发布观察的确切实现不符");
            try {
                int voltage = voltageField(facts.nativeType).getInt(cover);
                if (voltage <= 0) throw gap("太阳能盖板注册电压须为正INT");
                return facts.withConstructorIntegers(Collections.singletonMap(VOLTAGE, voltage));
            } catch (ReflectiveOperationException failure) { throw new IOException("太阳能盖板固定材料电压不可读", failure); }
        }
        @Override public GregTechCoverBindings.Prepared prepare(GregTechCoverBindings.RegistrationFacts facts) throws IOException {
            if (!SOLAR.equals(facts.implementation) || facts.minimumTickRate != 1 || facts.defaultTickRate != 1
                || !facts.allowsAddition || !facts.builtinPlacer) return null;
            Integer voltage = facts.constructorIntegers.get(VOLTAGE);
            if (facts.constructorIntegers.size() != 1 || voltage == null || voltage <= 0) throw gap("太阳能盖板缺少固定材料电压");
            try {
                requireNativeAbi(facts.nativeType);
                MachineCarrier carrier = new MachineCarrier(facts.nativeType.getClassLoader());
                GregTechCoverBindings.Prepared prepared = GregTechCoverBindings.standard(SOLAR, 1, voltageField(facts.nativeType), voltage,
                    new SolarData(), carrier).prepare(facts);
                if (prepared == null) return null;
                // Legacy只保存一个INT，解码只构造一个平面INT属性，沿共同有界保存与解释包络。
                return new SolarPrepared(prepared, facts.nativeType, carrier);
            } catch (ReflectiveOperationException failure) { throw new IOException("太阳能盖板原生ABI不可用", failure); }
        }
    }

    static final class SolarPrepared extends GregTechCoverObservation.Observed {
        private final Method detach;

        SolarPrepared(GregTechCoverBindings.Prepared prepared, Class<?> type, MachineCarrier carrier)
            throws ReflectiveOperationException, IOException {
            super(prepared, new GregTechCoverObservation.Fixed(type, LEGACY, -1, 0, 1, 0, null, null));
            detach = method(carrier.hostType, "detachCover", "gregtech.api.metatileentity.CoverableTileEntity",
                ItemStack.class, ForgeDirection.class);
        }

        void finishIntermediate(Object host) throws IOException {
            // 首阶段已经回证完整配置。只撤下临时主体上的发电板，最终主体由同份蓝图重新装入。
            // 若让它跨 tick 发电，新增 EU 会阻止最终替换；外部注入的电量仍由正常拆机预检保护。
            if (!(call(detach, host, ForgeDirection.UP) instanceof ItemStack)
                || GregTechCoverContent.validCoverAt(host, ForgeDirection.UP) != null)
                throw new IOException("太阳能盖板未从中间载体卸下");
        }
    }

    private static Field voltageField(Class<?> type) throws ReflectiveOperationException, IOException {
        Field field = type.getDeclaredField(VOLTAGE);
        int modifiers = field.getModifiers();
        if (field.getType() != int.class || !Modifier.isPrivate(modifiers) || !Modifier.isFinal(modifiers) || Modifier.isStatic(modifiers))
            throw gap("太阳能盖板固定电压字段声明变化");
        field.setAccessible(true);
        return field;
    }

    private static void requireNativeAbi(Class<?> type) throws ReflectiveOperationException, IOException {
        Class<?> legacy = type.getSuperclass();
        if (legacy == null || !LEGACY.equals(legacy.getName()) || legacy.getSuperclass() == null || !COVER.equals(legacy.getSuperclass().getName()))
            throw gap("太阳能盖板原生继承链变化");
        method(type, "getMinimumTickRate", SOLAR, int.class);
        method(type, "getDefaultTickRate", COVER, int.class);
        method(type, "allowsTickRateAddition", COVER, boolean.class);
        method(type, "doCoverThings", SOLAR, void.class, byte.class, long.class);
        method(type, "onCoverRightClick", SOLAR, boolean.class, EntityPlayer.class, float.class, float.class, float.class);
        method(type, "onPlayerAttach", COVER, void.class, EntityPlayer.class, ItemStack.class);
        method(type, "onCoverRemoval", COVER, void.class);
        if (!Modifier.isFinal(method(type, "readFromNbt", COVER, void.class, NBTTagCompound.class).getModifiers())
            || !Modifier.isFinal(method(type, "setTickRateAddition", COVER, void.class, int.class).getModifiers())
            || staticField(type, "MAX_TICK_RATE_ADDITION", COVER, int.class).getInt(null) != 1200)
            throw gap("太阳能盖板原生读入或周期增量声明变化");
        Method reader = legacy.getDeclaredMethod("readDataFromNbt", NBTBase.class);
        if (reader.getReturnType() != void.class || !Modifier.isProtected(reader.getModifiers()) || Modifier.isStatic(reader.getModifiers()))
            throw gap("太阳能盖板原生INT正文读取声明变化");
        try {
            type.getDeclaredMethod("readDataFromNbt", NBTBase.class);
            throw gap("太阳能盖板原生INT正文读取被覆盖");
        } catch (NoSuchMethodException absent) { /* 使用已核Legacy读取。 */ }
    }

    private static final class MachineCarrier implements GregTechCoverBindings.Hooks {
        private final Class<?> prototypeType, hostType, coverableType, energyType;
        MachineCarrier(ClassLoader loader) throws ReflectiveOperationException, IOException {
            prototypeType = nativeClass(GregTechMetaFacts.META, loader);
            hostType = nativeClass(GregTechMetaFacts.BASE, loader);
            coverableType = nativeClass(HOST, loader);
            energyType = nativeClass(ENERGY, loader);
            // CoverSolarPanel通过ICoverable调用继承的能源接口，UNKNOWN绕过物理输入侧判定。
            method(coverableType, "injectEnergyUnits", ENERGY, long.class, ForgeDirection.class, long.class, long.class);
            method(hostType, "injectEnergyUnits", GregTechMetaFacts.BASE, long.class, ForgeDirection.class, long.class, long.class);
            method(hostType, "inputEnergyFrom", GregTechMetaFacts.BASE, boolean.class, ForgeDirection.class);
            if (!coverableType.isAssignableFrom(hostType) || !energyType.isAssignableFrom(hostType))
                throw gap("太阳能盖板标准机器缺少原生能源注入接口");
        }
        @Override public void preflightPrototype(Object prototype) throws IOException {
            if (!prototypeType.isInstance(prototype)) throw gap("太阳能盖板需要标准MetaTileEntity原型");
        }
        @Override public void preflightCarrier(Object host) throws IOException {
            // 电缆有CoverSolarPanel专属连通分支；本族仅接管标准机器，不接管管道网络。
            if (host == null || host.getClass() != hostType || !coverableType.isInstance(host) || !energyType.isInstance(host))
                throw gap("太阳能盖板需要标准BaseMetaTileEntity载体与能源接口");
        }
        @Override public void preflightRemoval(Object host) { /* 没有额外离场状态，旧载体可随主体移除。 */ }
        @Override public boolean requiresInstanceFacts() { return true; }
        @Override public boolean requiresRestoreSideCheck() { return true; }
    }

    private static final class SolarData implements GregTechCoverBindings.Data {
        @Override public SemanticValue decode(NBTBase body) throws IOException {
            if (!(body instanceof NBTTagInt)) throw gap("太阳能盖板原生正文需要INT");
            int dirt = ((NBTTagInt) body).func_150287_d() >> 2;
            if (dirt < 0 || dirt > 100) throw gap("太阳能盖板污垢超出原生0到100范围");
            // 低两位是0/1/2天气缓存；整个低位掩码丢弃，后续自然执行再观测世界。
            return SemanticValue.properties(SemanticValue.property("dirt", SemanticValue.intValue(dirt)));
        }
        @Override public NBTBase encode(SemanticValue configuration) throws IOException {
            String problem = GregTechSolarCoverProfile.profile().problem(configuration);
            if (!problem.isEmpty()) throw gap(problem);
            return new NBTTagInt((int) SemanticFields.get(configuration, "dirt").bits() << 2);
        }
    }

    private static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
