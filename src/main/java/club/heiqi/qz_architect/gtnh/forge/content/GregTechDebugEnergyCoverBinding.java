package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagInt;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDebugEnergyCoverProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 只安装原生调试盖板；适配层不补能、不推进tick，沿既有Basic EU合同保存超额raw能源。 */
public final class GregTechDebugEnergyCoverBinding {
    private static final String DEBUG = "gregtech.common.covers.CoverEnergyWirelessDebug",
        LEGACY = "gregtech.common.covers.CoverLegacyData", COVER = "gregtech.common.covers.Cover";
    private static final int PERIOD = 20;

    private GregTechDebugEnergyCoverBinding() {}

    public static GregTechCoverBindings.Binding binding() {
        return new GregTechCoverBindings.Binding() {
            @Override public String implementation() { return DEBUG; }
            @Override public GregTechCoverBindings.Prepared prepare(GregTechCoverBindings.RegistrationFacts facts) throws IOException {
                if (!DEBUG.equals(facts.implementation) || facts.minimumTickRate != PERIOD || facts.defaultTickRate != PERIOD
                    || facts.allowsAddition || !facts.builtinPlacer || !facts.constructorIntegers.isEmpty()) return null;
                try {
                    requireNativeAbi(facts.nativeType);
                    GregTechCoverBindings.Prepared prepared = GregTechCoverBindings.configured(DEBUG, PERIOD, PERIOD, false, false,
                        null, 0, new EmptyData(), new BasicEuCarrier(facts.nativeType.getClassLoader()), new FixedTiming()).prepare(facts);
                    return GregTechCoverObservation.attach(prepared, facts, LEGACY, -1, 0, 0, 0, null);
                } catch (ReflectiveOperationException failure) { throw new IOException("调试能源盖板原生ABI不可用", failure); }
            }
        };
    }

    private static void requireNativeAbi(Class<?> type) throws ReflectiveOperationException, IOException {
        Class<?> legacy = type.getSuperclass();
        if (legacy == null || !LEGACY.equals(legacy.getName()) || legacy.getSuperclass() == null || !COVER.equals(legacy.getSuperclass().getName()))
            throw gap("调试能源盖板原生继承链变化");
        method(type, "getMinimumTickRate", DEBUG, int.class);
        method(type, "getDefaultTickRate", COVER, int.class);
        method(type, "allowsTickRateAddition", DEBUG, boolean.class);
        method(type, "isRedstoneSensitive", DEBUG, boolean.class, long.class);
        method(type, "allowsCopyPasteTool", DEBUG, boolean.class);
        method(type, "alwaysLookConnected", DEBUG, boolean.class);
        method(type, "doCoverThings", DEBUG, void.class, byte.class, long.class);
        method(type, "onPlayerAttach", COVER, void.class, EntityPlayer.class, ItemStack.class);
        for (String name : new String[] { "onCoverRemoval", "onCoverUnload", "onBaseTEDestroyed" })
            method(type, name, COVER, void.class);
        if (!Modifier.isFinal(method(type, "readFromNbt", COVER, void.class, NBTTagCompound.class).getModifiers())
            || !Modifier.isFinal(method(type, "setTickRateAddition", COVER, void.class, int.class).getModifiers()))
            throw gap("调试能源盖板原生读取或周期声明变化");
        Method reader = legacy.getDeclaredMethod("readDataFromNbt", NBTBase.class);
        if (reader.getReturnType() != void.class || !Modifier.isProtected(reader.getModifiers()) || Modifier.isStatic(reader.getModifiers()))
            throw gap("调试能源盖板Legacy读取声明变化");
        try {
            type.getDeclaredMethod("readDataFromNbt", NBTBase.class);
            throw gap("调试能源盖板Legacy读取被覆盖");
        } catch (NoSuchMethodException absent) { /* 沿已核无副作用的Legacy INT读取。 */ }
        Class<?> base = nativeClass(GregTechMetaFacts.BASE, type.getClassLoader());
        method(base, "getStoredEUuncapped", GregTechMetaFacts.BASE, long.class);
        method(base, "increaseStoredEnergyUnits", GregTechMetaFacts.BASE, boolean.class, long.class, boolean.class);
    }

    private static final class BasicEuCarrier implements GregTechCoverBindings.Hooks {
        private final Class<?> basicType, hostType;
        private final Method meta;
        BasicEuCarrier(ClassLoader loader) throws ReflectiveOperationException, IOException {
            basicType = nativeClass(GregTechEnergyContentBasicEnergyBinding.BASIC, loader);
            hostType = nativeClass(GregTechMetaFacts.BASE, loader);
            meta = method(hostType, "getMetaTileEntity", GregTechMetaFacts.BASE, nativeClass(GregTechMetaFacts.MTE, loader));
        }
        @Override public void preflightPrototype(Object prototype) throws IOException { requireBasicEu(prototype); }
        @Override public void preflightCarrier(Object host) throws IOException {
            if (host == null || host.getClass() != hostType) throw gap("调试能源盖板需要标准BaseMetaTileEntity载体");
            requireBasicEu(call(meta, host));
        }
        private void requireBasicEu(Object prototype) throws IOException {
            if (prototype == null || !basicType.isInstance(prototype)) throw gap("调试能源盖板只接管既有BasicMachine EU机器");
            Class<?> type = prototype.getClass();
            String name = type.getName();
            if (GregTechEnergyContentBasicEnergyBinding.capacityOwner(name) == null || GregTechEnergyContentBasicEnergyBinding.steam(name))
                throw gap("调试能源盖板需要已核Basic EU原始能源合同");
            GregTechEnergyContentBasicEnergyBinding.ancestry(type, false);
            try {
                Method steam = method(type, "isSteampowered", GregTechMetaFacts.META, boolean.class);
                if ((Boolean) call(steam, prototype)) throw gap("调试能源盖板不接管蒸汽机器");
            } catch (ReflectiveOperationException failure) { throw new IOException("调试能源盖板原生能源介质不可核", failure); }
        }
        @Override public boolean requiresInstanceFacts() { return true; }
        @Override public boolean requiresRestoreSideCheck() { return true; }
        @Override public void preflightRemoval(Object host) { /* 无端点或全局登记；随原生载体正常离场。 */ }
    }

    private static final class EmptyData implements GregTechCoverBindings.Data {
        @Override public SemanticValue decode(NBTBase body) throws IOException {
            if (!(body instanceof NBTTagInt)) throw gap("调试能源盖板原生正文需要INT");
            // 原生tick从不读取该遗留整数，全部INT均投影为同一无配置状态。
            return SemanticValue.properties();
        }
        @Override public NBTBase encode(SemanticValue configuration) throws IOException {
            String problem = GregTechDebugEnergyCoverProfile.profile().problem(configuration);
            if (!problem.isEmpty()) throw gap(problem);
            return new NBTTagInt(0);
        }
    }

    private static final class FixedTiming implements GregTechCoverBindings.Timing {
        @Override public int interval(int addition, NBTBase body, SemanticValue configuration) throws IOException {
            if (addition != 0) throw gap("调试能源盖板原生调度增量必须为0");
            return PERIOD;
        }
        @Override public int addition(int interval, NBTBase body, SemanticValue configuration) throws IOException {
            if (interval != PERIOD) throw gap("调试能源盖板正式周期必须为20");
            return 0;
        }
    }

    private static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
