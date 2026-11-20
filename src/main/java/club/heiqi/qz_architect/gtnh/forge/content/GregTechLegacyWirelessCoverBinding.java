package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Map;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagInt;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechLegacyWirelessCoverProfiles;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 正式配置沿原生载体读入，离场沿原生注销，信号和输出由GT正常调度。 */
public final class GregTechLegacyWirelessCoverBinding {
    private static final String ROOT = "gregtech.common.covers.", COVER = ROOT + "Cover",
        WIRELESS = ROOT + "CoverRedstoneWirelessBase", TRANSMITTER_EXTERNAL = ROOT + "CoverRedstoneTransmitterExternal",
        TRANSMITTER_INTERNAL = ROOT + "CoverRedstoneTransmitterInternal", RECEIVER_EXTERNAL = ROOT + "CoverRedstoneReceiverExternal",
        COVERABLE = "gregtech.api.metatileentity.CoverableTileEntity", ICOVERABLE = "gregtech.api.interfaces.tileentity.ICoverable",
        GT_API = "gregtech.api.GregTechAPI";
    private static final int CHANNEL_MASK = 0x0000ffff, PRIVATE_BIT = 0x00010000;
    private static final GregTechCoverBindings.Data DATA = new WirelessData();

    private GregTechLegacyWirelessCoverBinding() {}
    public static GregTechCoverBindings.Binding transmitterExternal() { return binding(TRANSMITTER_EXTERNAL); }
    public static GregTechCoverBindings.Binding transmitterInternal() { return binding(TRANSMITTER_INTERNAL); }
    public static GregTechCoverBindings.Binding receiverExternal() { return binding(RECEIVER_EXTERNAL); }

    private static GregTechCoverBindings.Binding binding(String implementation) {
        return GregTechCoverObservation.fixed(new GregTechCoverBindings.Binding() {
            @Override public String implementation() { return implementation; }
            @Override public GregTechCoverBindings.Prepared prepare(GregTechCoverBindings.RegistrationFacts facts) throws IOException {
                if (!implementation.equals(facts.implementation) || facts.minimumTickRate != 1 || facts.defaultTickRate != 1
                    || !facts.allowsAddition || !facts.builtinPlacer) return null;
                try {
                    return GregTechCoverBindings.standard(implementation, 1, true, DATA, new Carrier(facts.nativeType)).prepare(facts);
                } catch (ReflectiveOperationException failure) {
                    throw new IOException("传统无线盖板原生ABI不可用", failure);
                }
            }
        }, WIRELESS, 2, 0, 2, 0);
    }

    private static final class Carrier implements GregTechCoverBindings.Hooks {
        private final Class<?> nativeType, prototypeType, hostType;
        private final Method frequency, tile, side, removal;
        private final Field channelFrequency, channelPrivacy;

        Carrier(Class<?> type) throws ReflectiveOperationException, IOException {
            nativeType = type;
            String implementation = type.getName();
            boolean receiver = RECEIVER_EXTERNAL.equals(implementation), externalSender = TRANSMITTER_EXTERNAL.equals(implementation);
            ClassLoader loader = type.getClassLoader();
            Class<?> wireless = nativeClass(WIRELESS, loader), cover = nativeClass(COVER, loader),
                coverable = nativeClass(ICOVERABLE, loader), api = nativeClass(GT_API, loader);
            if (type.getSuperclass() != wireless || wireless.getSuperclass() != cover)
                throw gap("传统无线盖板继承链变化");
            if (staticField(wireless, "MAX_CHANNEL", WIRELESS, int.class).getInt(null) != GregTechLegacyWirelessCoverProfiles.MAX_FREQUENCY
                || staticField(wireless, "CHANNEL_MASK", WIRELESS, int.class).getInt(null) != CHANNEL_MASK
                || staticField(wireless, "CHECKBOX_MASK", WIRELESS, int.class).getInt(null) != PRIVATE_BIT
                || !Modifier.isFinal(staticField(api, "sWirelessRedstone", GT_API, Map.class).getModifiers()))
                throw gap("传统无线频率布局或网络声明变化");
            channelFrequency = requirePrivateField(wireless, "frequency", int.class);
            channelPrivacy = requirePrivateField(wireless, "privateChannel", boolean.class);
            requireProtected(wireless, "readDataFromNbt", void.class, NBTBase.class);
            requireProtected(wireless, "processCoverData", void.class, int.class, boolean.class);
            requireProtected(wireless, "getMapFrequency", int.class);
            if (!receiver) requireProtected(type, "readDataFromNbt", void.class, NBTBase.class);
            else {
                try {
                    type.getDeclaredMethod("readDataFromNbt", NBTBase.class);
                    throw gap("传统无线接收正文读取owner变化");
                } catch (NoSuchMethodException inherited) {
                    // 接收器沿已核传统基类读取正文。
                }
            }

            frequency = method(type, "getFrequency", WIRELESS, int.class);
            method(type, "isPrivateChannel", WIRELESS, boolean.class);
            method(type, "getMinimumTickRate", WIRELESS, int.class);
            method(type, "getDefaultTickRate", COVER, int.class);
            method(type, "allowsTickRateAddition", COVER, boolean.class);
            method(type, "onPlayerAttach", COVER, void.class, EntityPlayer.class, ItemStack.class);
            method(type, "onCoverUnload", COVER, void.class);
            method(type, "onBaseTEDestroyed", receiver ? COVER : implementation, void.class);
            method(type, "doCoverThings", implementation, void.class, byte.class, long.class);
            method(type, "isRedstoneSensitive", externalSender ? WIRELESS : implementation, boolean.class, long.class);
            method(type, "letsRedstoneGoOut", receiver || externalSender ? COVER : implementation, boolean.class);
            method(type, "manipulatesSidedRedstoneOutput", externalSender ? COVER : implementation, boolean.class);
            removal = method(type, "onCoverRemoval", receiver ? COVER : implementation, void.class);
            tile = method(type, "getTile", COVER, coverable);
            side = method(type, "getSide", COVER, ForgeDirection.class);
            if (!Modifier.isFinal(method(type, "readFromNbt", COVER, void.class, NBTTagCompound.class).getModifiers())
                || !Modifier.isFinal(method(type, "setTickRateAddition", COVER, void.class, int.class).getModifiers())
                || staticField(type, "MAX_TICK_RATE_ADDITION", COVER, int.class).getInt(null) != 1200)
                throw gap("传统无线盖板原生读入或周期声明变化");

            prototypeType = nativeClass(GregTechMetaFacts.META, loader);
            hostType = nativeClass(GregTechMetaFacts.BASE, loader);
            if (!coverable.isAssignableFrom(hostType)) throw gap("传统无线盖板载体缺少ICoverable");
            method(hostType, "getOutputRedstoneSignal", COVERABLE, byte.class, ForgeDirection.class);
            if (receiver) method(hostType, "setOutputRedstoneSignal", COVERABLE, void.class, ForgeDirection.class, byte.class);
        }

        @Override public void preflightPrototype(Object prototype) throws IOException {
            if (!prototypeType.isInstance(prototype)) throw gap("传统无线盖板需要标准MetaTileEntity原型");
        }
        @Override public void preflightCarrier(Object host) throws IOException {
            if (host == null || host.getClass() != hostType) throw gap("传统无线盖板需要标准BaseMetaTileEntity载体");
        }
        @Override public void preflightObserved(Object cover) throws IOException {
            if (cover == null || cover.getClass() != nativeType) throw gap("传统无线现场盖板确切类型变化");
            if (!GregTechLegacyWirelessCoverProfiles.validFrequency((Integer) call(frequency, cover)))
                throw gap("传统无线现场频率超出原生界面范围");
        }
        @Override public boolean requiresInstanceFacts() { return true; }
        @Override public boolean requiresRestoreSideCheck() { return true; }
        @Override public boolean defersNativeBodyOnCandidate() { return true; }
        @Override public boolean hasNativeRemoval() { return removal.getDeclaringClass() == nativeType; }
        @Override public void writeDeferredBody(Object cover, SemanticValue values, boolean reconfigure) throws IOException {
            preflightObserved(cover);
            String problem = GregTechLegacyWirelessCoverProfiles.profile().problem(values);
            if (!problem.isEmpty()) throw gap(problem);
            int nextFrequency = SemanticFields.integer(values, "frequency", 0);
            boolean nextPrivacy = SemanticFields.flag(values, "private_channel");
            if ((Integer) read(channelFrequency, cover) == nextFrequency && (Boolean) read(channelPrivacy, cover) == nextPrivacy) return;
            // 原生read会清除默认频道并写入当前红石。新盖板只写私有配置，发布由发送器下次tick负责。
            if (reconfigure && hasNativeRemoval()) call(removal, cover);
            try {
                channelFrequency.setInt(cover, nextFrequency);
                channelPrivacy.setBoolean(cover, nextPrivacy);
            } catch (IllegalAccessException failure) { throw new IOException("绑定后的传统无线频道字段不可写", failure); }
        }
        @Override public void afterRemoval(Object host, Object cover) throws IOException {
            if (!hasNativeRemoval() || host == null || host.getClass() != hostType || !(host instanceof TileEntity))
                throw new IOException("传统无线离场需要原生发送器及旧载体");
            World world = ((TileEntity) host).getWorldObj();
            if (world == null || world.isRemote || world.provider == null)
                throw new IOException("传统无线离场旧载体缺少服务器世界或维度");
            preflightObserved(cover);
            if (call(tile, cover) != host) throw new IOException("传统无线离场盖板不属于本次旧载体");
            ForgeDirection direction = (ForgeDirection) call(side, cover);
            if (direction == null || direction == ForgeDirection.UNKNOWN) throw new IOException("传统无线离场盖板侧面变化");
            call(removal, cover);
        }
    }

    private static Field requirePrivateField(Class<?> owner, String name, Class<?> type) throws ReflectiveOperationException, IOException {
        Field field = owner.getDeclaredField(name);
        if (field.getType() != type || !Modifier.isPrivate(field.getModifiers()) || Modifier.isStatic(field.getModifiers()))
            throw gap("传统无线字段声明变化：" + name);
        field.setAccessible(true);
        return field;
    }

    private static void requireProtected(Class<?> owner, String name, Class<?> result, Class<?>... arguments)
        throws ReflectiveOperationException, IOException {
        Method method = owner.getDeclaredMethod(name, arguments);
        if (method.getReturnType() != result || !Modifier.isProtected(method.getModifiers()) || Modifier.isStatic(method.getModifiers()))
            throw gap("传统无线方法声明变化：" + name);
    }

    private static final class WirelessData implements GregTechCoverBindings.Data {
        @Override public SemanticValue decode(NBTBase body) throws IOException {
            int frequency;
            boolean privacy;
            if (body instanceof NBTTagInt) {
                // GT265旧读取保留低16位频率与第17位私有标记，忽略其它历史位。
                int raw = ((NBTTagInt) body).func_150287_d();
                frequency = raw & CHANNEL_MASK;
                privacy = (raw & PRIVATE_BIT) != 0;
            } else if (body instanceof NBTTagCompound) {
                NBTTagCompound tag = (NBTTagCompound) body;
                if (tag.func_150296_c().size() != 2 || !tag.hasKey("frequency", 3) || !tag.hasKey("privateChannel", 1))
                    throw gap("传统无线正文需要INT frequency和BYTE privateChannel");
                frequency = tag.getInteger("frequency");
                byte flag = tag.getByte("privateChannel");
                if (flag != 0 && flag != 1) throw gap("传统无线私有标记需要BYTE 0或1");
                privacy = flag == 1;
            } else throw gap("传统无线正文需要旧INT或现代COMPOUND");
            SemanticValue values = SemanticValue.properties(SemanticValue.property("frequency", SemanticValue.intValue(frequency)),
                SemanticValue.property("private_channel", SemanticValue.bool(privacy)));
            String problem = GregTechLegacyWirelessCoverProfiles.profile().problem(values);
            if (!problem.isEmpty()) throw gap(problem);
            return values;
        }

        @Override public NBTBase encode(SemanticValue values) throws IOException {
            String problem = GregTechLegacyWirelessCoverProfiles.profile().problem(values);
            if (!problem.isEmpty()) throw gap(problem);
            NBTTagCompound tag = new NBTTagCompound();
            tag.setInteger("frequency", SemanticFields.integer(values, "frequency", 0));
            tag.setBoolean("privateChannel", SemanticFields.get(values, "private_channel").bits() != 0);
            return tag;
        }
    }

    private static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
