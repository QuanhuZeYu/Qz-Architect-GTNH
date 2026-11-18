package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCoverProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechWirelessCoverProfiles;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 接收器只读取既有原生无线网络；网络清理随正式INSTALL原生读入，不回放tick或另建网络。 */
public final class GregTechWirelessCoverBindings {
    private static final String ROOT = "gregtech.common.covers.", REDSTONE = ROOT + "redstone.", COVER = ROOT + "Cover",
        WIRELESS = REDSTONE + "CoverAdvancedWirelessRedstoneBase", RECEIVER = REDSTONE + "CoverAdvancedRedstoneReceiverBase",
        CONTROLLER = ROOT + "CoverWirelessController", ADVANCED = ROOT + "CoverAdvancedWirelessController",
        EXTERNAL = REDSTONE + "CoverAdvancedRedstoneReceiverExternal", INTERNAL = REDSTONE + "CoverAdvancedRedstoneReceiverInternal",
        PROGRESS = "gregtech.api.interfaces.tileentity.IMachineProgress", COVERABLE = "gregtech.api.metatileentity.CoverableTileEntity";

    private GregTechWirelessCoverBindings() {}
    public static GregTechCoverBindings.Binding receiverExternal() { return binding(EXTERNAL, false, false); }
    public static GregTechCoverBindings.Binding receiverInternal() { return binding(INTERNAL, false, true); }
    public static GregTechCoverBindings.Binding controller() { return binding(CONTROLLER, true, true); }
    public static GregTechCoverBindings.Binding advancedController() { return binding(ADVANCED, true, true); }

    /** 两种原生网络的已核写入族；包含继承read/processCoverData会写传统网络的接收器。 */
    static boolean publishesSignal(Class<?> type) {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            String name = current.getName();
            if ((REDSTONE + "CoverAdvancedRedstoneTransmitterBase").equals(name) || (ROOT + "CoverRedstoneWirelessBase").equals(name)) return true;
        }
        return false;
    }

    private static GregTechCoverBindings.Binding binding(String implementation, boolean controller, boolean working) {
        return new GregTechCoverBindings.Binding() {
            @Override public String implementation() { return implementation; }
            @Override public GregTechCoverBindings.Prepared prepare(GregTechCoverBindings.RegistrationFacts facts) throws IOException {
                if (!implementation.equals(facts.implementation) || facts.minimumTickRate != 1 || facts.defaultTickRate != 5
                    || !facts.allowsAddition || !facts.builtinPlacer) return null;
                try {
                    Field frequency = requireAbi(facts.nativeType, controller);
                    GregTechCoverBindings.Prepared prepared = GregTechCoverBindings.standard(implementation, 1, 5, true,
                        new WirelessData(controller), new MachineCarrier(facts.nativeType.getClassLoader(), working)).prepare(facts);
                    // 私有UUID最多36字符；通道只读length后沿同一有界观察报价，不截断原生字符串。
                    return GregTechCoverObservation.attachMeasured(prepared, facts, controller ? CONTROLLER : RECEIVER,
                        controller ? 4 : 3, 36, controller ? 4 : 3, 36, null, cover -> {
                            String channel = (String) read(frequency, cover);
                            if (channel == null) throw gap("无线接收盖板频率为null");
                            return channel.length();
                        });
                } catch (ReflectiveOperationException failure) { throw new IOException("无线接收盖板原生ABI不可用", failure); }
            }
        };
    }

    private static Field requireAbi(Class<?> type, boolean controller) throws ReflectiveOperationException, IOException {
        ClassLoader loader = type.getClassLoader();
        Class<?> wireless = nativeClass(WIRELESS, loader), receiver = nativeClass(RECEIVER, loader);
        String parent = ADVANCED.equals(type.getName()) ? CONTROLLER : RECEIVER;
        if (type.getSuperclass() == null || !parent.equals(type.getSuperclass().getName()) || !receiver.isAssignableFrom(type)
            || receiver.getSuperclass() != wireless || wireless.getSuperclass() == null || !COVER.equals(wireless.getSuperclass().getName()))
            throw gap("无线接收盖板继承链变化");
        Field frequency = wireless.getDeclaredField("frequency");
        if (frequency.getType() != String.class || !Modifier.isProtected(frequency.getModifiers()) || Modifier.isStatic(frequency.getModifiers()))
            throw gap("无线频率字段声明变化");
        frequency.setAccessible(true);
        method(type, "getFrequency", WIRELESS, String.class);
        method(type, "getUuid", WIRELESS, UUID.class);
        method(type, "getMinimumTickRate", WIRELESS, int.class);
        method(type, "getDefaultTickRate", WIRELESS, int.class);
        method(type, "allowsTickRateAddition", COVER, boolean.class);
        method(type, "onPlayerAttach", COVER, void.class, EntityPlayer.class, ItemStack.class);
        method(type, "onCoverRemoval", COVER, void.class);
        method(type, "onBaseTEDestroyed", COVER, void.class);
        method(type, "onCoverUnload", COVER, void.class);
        method(type, "doCoverThings", controller ? CONTROLLER : type.getName(), void.class, byte.class, long.class);
        if (!Modifier.isFinal(method(type, "readFromNbt", COVER, void.class, NBTTagCompound.class).getModifiers())
            || !Modifier.isFinal(method(type, "setTickRateAddition", COVER, void.class, int.class).getModifiers())
            || staticField(type, "MAX_TICK_RATE_ADDITION", COVER, int.class).getInt(null) != 1200)
            throw gap("无线接收盖板原生读入或周期增量声明变化");
        requireReader(type, controller ? CONTROLLER : RECEIVER);
        requireReader(receiver, RECEIVER);
        requireReader(wireless, WIRELESS);
        Class<?> gate = nativeClass(RECEIVER + "$GateMode", loader);
        requireEnum(gate, GregTechWirelessCoverProfiles.GATES);
        method(type, "getGateMode", RECEIVER, gate);
        if (controller) {
            Class<?> control = nativeClass(CONTROLLER, loader);
            requireEnum(nativeClass(CONTROLLER + "$State", loader), GregTechWirelessCoverProfiles.STATES);
            Field cache = control.getDeclaredField("handledShutdown");
            if (cache.getType() != boolean.class || !Modifier.isPrivate(cache.getModifiers()) || Modifier.isStatic(cache.getModifiers()))
                throw gap("无线控制器运行缓存声明变化");
        }
        return frequency;
    }

    private static void requireReader(Class<?> type, String owner) throws ReflectiveOperationException, IOException {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            final Method method;
            try { method = current.getDeclaredMethod("readDataFromNbt", NBTBase.class); }
            catch (NoSuchMethodException absent) { continue; }
            if (!owner.equals(current.getName()) || method.getReturnType() != void.class
                || !Modifier.isProtected(method.getModifiers()) || Modifier.isStatic(method.getModifiers()))
                throw gap("无线接收盖板正文读取owner变化");
            return;
        }
        throw new NoSuchMethodException("readDataFromNbt");
    }

    private static void requireEnum(Class<?> type, List<String> names) throws IOException {
        Object[] constants = type.getEnumConstants();
        if (constants == null || constants.length != names.size()) throw gap("无线接收盖板枚举范围变化");
        for (int i = 0; i < constants.length; i++) if (!names.get(i).equals(((Enum<?>) constants[i]).name().toLowerCase(Locale.ROOT)))
            throw gap("无线接收盖板枚举顺序变化");
    }

    private static final class MachineCarrier implements GregTechCoverBindings.Hooks {
        private final Class<?> prototypeType, hostType, progressType;
        private final boolean working;
        MachineCarrier(ClassLoader loader, boolean working) throws ReflectiveOperationException, IOException {
            this.working = working;
            prototypeType = nativeClass(GregTechMetaFacts.META, loader);
            hostType = nativeClass(GregTechMetaFacts.BASE, loader);
            progressType = nativeClass(PROGRESS, loader);
            if (working) {
                if (!progressType.isAssignableFrom(hostType)) throw gap("无线控制标准机器缺少工作许可接口");
                method(hostType, "enableWorking", GregTechMetaFacts.BASE, void.class);
                method(hostType, "disableWorking", GregTechMetaFacts.BASE, void.class);
                method(hostType, "wasShutdown", GregTechMetaFacts.BASE, boolean.class);
                method(hostType, "getLastShutDownReason", GregTechMetaFacts.BASE, nativeClass("gregtech.api.util.shutdown.ShutDownReason", loader));
            } else method(hostType, "setOutputRedstoneSignal", COVERABLE, void.class, ForgeDirection.class, byte.class);
        }
        @Override public void preflightPrototype(Object prototype) throws IOException {
            if (!prototypeType.isInstance(prototype)) throw gap("无线接收盖板需要标准MetaTileEntity原型");
        }
        @Override public void preflightCarrier(Object host) throws IOException {
            if (host == null || host.getClass() != hostType || working && !progressType.isInstance(host))
                throw gap("无线接收盖板需要标准BaseMetaTileEntity载体及所属接口");
        }
        @Override public void preflightRemoval(Object host) { /* 接收器不发布位置signal，没有额外注销义务。 */ }
        @Override public boolean requiresInstanceFacts() { return true; }
        @Override public boolean requiresRestoreSideCheck() { return true; }
    }

    private static final class WirelessData implements GregTechCoverBindings.Data {
        private final boolean controller;
        private final GregTechCoverProfiles.Profile profile;
        WirelessData(boolean controller) {
            this.controller = controller; profile = controller ? GregTechWirelessCoverProfiles.controller() : GregTechWirelessCoverProfiles.receiver();
        }
        @Override public SemanticValue decode(NBTBase body) throws IOException {
            // 旧控制器INT依赖宿主owner迁移；正式保存已统一COMPOUND，纯codec不猜旧宿主身份。
            if (!(body instanceof NBTTagCompound)) throw gap("无线接收盖板需要现代COMPOUND正文");
            NBTTagCompound tag = (NBTTagCompound) body;
            for (Object key : tag.func_150296_c()) if (!"frequency".equals(key) && !"uuid".equals(key) && !"mode".equals(key)
                && !(controller && "state".equals(key))) throw gap("无线接收盖板正文包含未知字段");
            if (!tag.hasKey("frequency", 8) || !tag.hasKey("mode", 1) || controller && !tag.hasKey("state", 1)
                || tag.hasKey("uuid") && !tag.hasKey("uuid", 8)) throw gap("无线接收盖板正文字段类型不符");
            String owner = "";
            if (tag.hasKey("uuid")) {
                try { owner = UUID.fromString(tag.getString("uuid")).toString(); }
                catch (IllegalArgumentException malformed) { throw gap("无线接收盖板UUID不可解析"); }
            }
            int gate = tag.getByte("mode");
            if (gate < 0 || gate >= GregTechWirelessCoverProfiles.GATES.size()) throw gap("无线接收门控超出原生枚举");
            SemanticValue channel = SemanticValue.text(tag.getString("frequency")), ownerValue = SemanticValue.text(owner),
                gateValue = SemanticValue.text(GregTechWirelessCoverProfiles.GATES.get(gate));
            if (!controller) return SemanticValue.properties(SemanticValue.property("channel", channel), SemanticValue.property("owner", ownerValue),
                SemanticValue.property("gate", gateValue));
            int state = tag.getByte("state");
            if (state < 0 || state >= GregTechWirelessCoverProfiles.STATES.size()) throw gap("无线控制状态超出原生枚举");
            return SemanticValue.properties(SemanticValue.property("channel", channel), SemanticValue.property("owner", ownerValue),
                SemanticValue.property("gate", gateValue), SemanticValue.property("state", SemanticValue.text(GregTechWirelessCoverProfiles.STATES.get(state))));
        }
        @Override public NBTBase encode(SemanticValue configuration) throws IOException {
            String problem = profile.problem(configuration);
            if (!problem.isEmpty()) throw gap(problem);
            NBTTagCompound tag = new NBTTagCompound();
            tag.setString("frequency", SemanticFields.text(configuration, "channel"));
            String owner = SemanticFields.text(configuration, "owner");
            if (!owner.isEmpty()) tag.setString("uuid", owner);
            tag.setByte("mode", (byte) GregTechWirelessCoverProfiles.GATES.indexOf(SemanticFields.text(configuration, "gate")));
            if (controller) tag.setByte("state", (byte) GregTechWirelessCoverProfiles.STATES.indexOf(SemanticFields.text(configuration, "state")));
            return tag;
        }
    }

    private static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
