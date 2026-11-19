package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechWirelessTransmitterCoverProfiles.Kind;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 仅编码发布策略；安装中的原生read清旧频道，信号发布与物理输出留给自然tick。 */
public final class GregTechWirelessTransmitterCoverBindings {
    private static final String ROOT = "gregtech.common.covers.", COVER = ROOT + "Cover", REDSTONE = ROOT + "redstone.",
        WIRELESS = REDSTONE + "CoverAdvancedWirelessRedstoneBase", TRANSMITTER = REDSTONE + "CoverAdvancedRedstoneTransmitterBase",
        EXTERNAL = REDSTONE + "CoverAdvancedRedstoneTransmitterExternal", INTERNAL = REDSTONE + "CoverAdvancedRedstoneTransmitterInternal",
        ACTIVITY = REDSTONE + "CoverWirelessDoesWorkDetector", FLUID = REDSTONE + "CoverWirelessFluidDetector",
        ITEM = REDSTONE + "CoverWirelessItemDetector", MAINTENANCE = REDSTONE + "CoverWirelessMaintenanceDetector",
        COVERABLE = "gregtech.api.metatileentity.CoverableTileEntity";

    private GregTechWirelessTransmitterCoverBindings() {}
    public static GregTechCoverBindings.Binding external() { return binding(EXTERNAL, Kind.TRANSMITTER); }
    public static GregTechCoverBindings.Binding internal() { return binding(INTERNAL, Kind.TRANSMITTER); }
    public static GregTechCoverBindings.Binding activity() { return binding(ACTIVITY, Kind.ACTIVITY); }
    public static GregTechCoverBindings.Binding fluid() { return binding(FLUID, Kind.FLUID); }
    public static GregTechCoverBindings.Binding item() { return binding(ITEM, Kind.ITEM); }
    public static GregTechCoverBindings.Binding maintenance() { return binding(MAINTENANCE, Kind.MAINTENANCE); }

    private static GregTechCoverBindings.Binding binding(String implementation, Kind kind) {
        return new GregTechCoverBindings.Binding() {
            @Override public String implementation() { return implementation; }
            @Override public GregTechCoverBindings.Prepared prepare(GregTechCoverBindings.RegistrationFacts facts) throws IOException {
                int minimum = kind == Kind.MAINTENANCE ? 60 : 1;
                if (!implementation.equals(facts.implementation) || facts.minimumTickRate != minimum || facts.defaultTickRate != 5
                    || !facts.allowsAddition || !facts.builtinPlacer) return null;
                try {
                    Field frequency = requireAbi(facts.nativeType, kind);
                    GregTechCoverBindings.Prepared prepared = GregTechCoverBindings.standard(implementation, minimum, 5, true,
                        new WirelessData(kind), new MachineCarrier(facts.nativeType.getClassLoader(), frequency, kind)).prepare(facts);
                    // UUID最长36字符；频道原样保留，长度沿既有Fixed/Observed先计量后保存。
                    return GregTechCoverObservation.attachMeasured(prepared, facts, kind.detector() ? implementation : TRANSMITTER,
                        kind.fields, 36, kind.fields, 36, null, cover -> channel(frequency, cover).length());
                } catch (ReflectiveOperationException failure) { throw new IOException("无线发布盖板原生ABI不可用", failure); }
            }
        };
    }

    private static Field requireAbi(Class<?> type, Kind kind) throws ReflectiveOperationException, IOException {
        ClassLoader loader = type.getClassLoader();
        Class<?> wireless = nativeClass(WIRELESS, loader), transmitter = nativeClass(TRANSMITTER, loader);
        if (type.getSuperclass() != transmitter || transmitter.getSuperclass() != wireless || wireless.getSuperclass() == null
            || !COVER.equals(wireless.getSuperclass().getName())) throw gap("无线发布盖板继承链变化");
        Field frequency = declaredField(wireless, "frequency", String.class, true);
        frequency.setAccessible(true);
        declaredField(wireless, "uuid", UUID.class, true);
        declaredField(transmitter, "invert", boolean.class, true);
        method(type, "getFrequency", WIRELESS, String.class);
        method(type, "getUuid", WIRELESS, UUID.class);
        method(type, "isInverted", TRANSMITTER, boolean.class);
        method(type, "setInverted", TRANSMITTER, transmitter, boolean.class);
        method(type, "getMinimumTickRate", kind == Kind.MAINTENANCE ? MAINTENANCE : WIRELESS, int.class);
        method(type, "getDefaultTickRate", WIRELESS, int.class);
        method(type, "allowsTickRateAddition", COVER, boolean.class);
        method(type, "onPlayerAttach", COVER, void.class, EntityPlayer.class, ItemStack.class);
        method(type, "onCoverRemoval", TRANSMITTER, void.class);
        method(type, "onBaseTEDestroyed", TRANSMITTER, void.class);
        method(type, "onCoverUnload", COVER, void.class);
        method(type, "doCoverThings", type.getName(), void.class, byte.class, long.class);
        method(type, "isRedstoneSensitive", EXTERNAL.equals(type.getName()) ? EXTERNAL : COVER, boolean.class, long.class);
        String outputOwner = kind.detector() || INTERNAL.equals(type.getName()) ? type.getName() : COVER;
        method(type, "letsRedstoneGoOut", outputOwner, boolean.class);
        method(type, "manipulatesSidedRedstoneOutput", outputOwner, boolean.class);
        if (!Modifier.isFinal(method(type, "readFromNbt", COVER, void.class, NBTTagCompound.class).getModifiers())
            || !Modifier.isFinal(method(type, "setTickRateAddition", COVER, void.class, int.class).getModifiers())
            || staticField(type, "MAX_TICK_RATE_ADDITION", COVER, int.class).getInt(null) != 1200)
            throw gap("无线发布盖板原生读取或周期声明变化");
        requireReader(wireless, WIRELESS);
        requireReader(transmitter, TRANSMITTER);
        requireReader(type, kind.detector() ? type.getName() : TRANSMITTER);
        if (kind.detector()) {
            declaredField(type, "physical", boolean.class, false);
            method(type, "isPhysical", type.getName(), boolean.class);
            method(type, "setPhysical", type.getName(), type, boolean.class);
        }
        if (kind.quantity()) {
            declaredField(type, "threshold", int.class, false);
            method(type, "getThreshold", type.getName(), int.class);
            method(type, "setThreshold", type.getName(), type, int.class);
        }
        if (kind == Kind.ITEM) {
            declaredField(type, "slot", int.class, false);
            method(type, "getSlot", type.getName(), int.class);
            method(type, "setSlot", type.getName(), type, int.class);
        }
        if (!kind.modes.isEmpty()) {
            Class<?> mode = nativeClass(type.getName() + (kind == Kind.ACTIVITY ? "$ActivityMode" : "$MaintenanceMode"), loader);
            Object[] constants = mode.getEnumConstants();
            if (constants == null || constants.length != kind.modes.size()) throw gap("无线检测模式范围变化");
            for (int i = 0; i < constants.length; i++) if (!kind.modes.get(i).equals(((Enum<?>) constants[i]).name().toLowerCase(Locale.ROOT)))
                throw gap("无线检测模式顺序变化");
            declaredField(type, "mode", mode, false);
            method(type, "getMode", type.getName(), mode);
            method(type, "setMode", type.getName(), type, mode);
        }
        return frequency;
    }

    private static Field declaredField(Class<?> owner, String name, Class<?> value, boolean inherited) throws ReflectiveOperationException, IOException {
        Field field = owner.getDeclaredField(name);
        if (field.getType() != value || Modifier.isStatic(field.getModifiers())
            || (inherited ? !Modifier.isProtected(field.getModifiers()) : !Modifier.isPrivate(field.getModifiers())))
            throw gap("无线发布字段声明变化：" + name);
        return field;
    }
    private static void requireReader(Class<?> type, String owner) throws ReflectiveOperationException, IOException {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            final Method reader;
            try { reader = current.getDeclaredMethod("readDataFromNbt", NBTBase.class); }
            catch (NoSuchMethodException absent) { continue; }
            if (!owner.equals(current.getName()) || reader.getReturnType() != void.class || Modifier.isStatic(reader.getModifiers())
                || !Modifier.isProtected(reader.getModifiers())) throw gap("无线发布正文读取owner变化");
            return;
        }
        throw new NoSuchMethodException("readDataFromNbt");
    }
    private static String channel(Field frequency, Object cover) throws IOException {
        String value = (String) read(frequency, cover);
        if (value == null) throw gap("无线发布频道为null");
        return value;
    }

    private static final class MachineCarrier implements GregTechCoverBindings.Hooks {
        private final Class<?> prototypeType, hostType;
        private final Field frequency;
        private final Method removal, tile, side, coverAt;
        MachineCarrier(ClassLoader loader, Field frequency, Kind kind) throws ReflectiveOperationException, IOException {
            this.frequency = frequency;
            prototypeType = nativeClass(GregTechMetaFacts.META, loader);
            hostType = nativeClass(GregTechMetaFacts.BASE, loader);
            removal = method(nativeClass(TRANSMITTER, loader), "onCoverRemoval", TRANSMITTER, void.class);
            Class<?> coverType = nativeClass(COVER, loader);
            tile = method(coverType, "getTile", COVER, nativeClass("gregtech.api.interfaces.tileentity.ICoverable", loader));
            side = method(coverType, "getSide", COVER, ForgeDirection.class);
            coverAt = method(hostType, "getCoverAtSide", COVERABLE, coverType, ForgeDirection.class);
            method(hostType, "getOutputRedstoneSignal", COVERABLE, byte.class, ForgeDirection.class);
            if (kind.detector()) method(hostType, "setOutputRedstoneSignal", COVERABLE, void.class, ForgeDirection.class, byte.class);
            String contract = kind == Kind.ACTIVITY ? "gregtech.api.interfaces.tileentity.IMachineProgress"
                : kind == Kind.FLUID ? "net.minecraftforge.fluids.IFluidHandler" : "gregtech.api.interfaces.tileentity.IGregTechTileEntity";
            if (!nativeClass(contract, loader).isAssignableFrom(hostType)) throw gap("无线发布标准机器载体缺少所属接口");
        }
        @Override public void preflightPrototype(Object prototype) throws IOException {
            if (!prototypeType.isInstance(prototype)) throw gap("无线发布盖板需要标准MetaTileEntity原型");
        }
        @Override public void preflightCarrier(Object host) throws IOException {
            if (host == null || host.getClass() != hostType) throw gap("无线发布盖板需要标准BaseMetaTileEntity载体");
        }
        @Override public void preflightObserved(Object cover) throws IOException { channel(frequency, cover); }
        @Override public boolean requiresInstanceFacts() { return true; }
        @Override public boolean requiresRestoreSideCheck() { return true; }
        @Override public boolean hasNativeRemoval() { return true; }
        @Override public void preflightRemoval(Object host) throws IOException { preflightCarrier(host); }
        @Override public void afterRemoval(Object host, Object cover) throws IOException {
            if (host == null || host.getClass() != hostType || !(host instanceof TileEntity))
                throw new IOException("无线发布离场旧载体不是固定BaseMetaTileEntity");
            World world = ((TileEntity) host).getWorldObj();
            if (world == null || world.provider == null) throw new IOException("无线发布离场旧载体缺少世界或维度");
            if (cover == null || !removal.getDeclaringClass().isInstance(cover) || call(tile, cover) != host)
                throw new IOException("无线发布离场盖板不属于本次旧载体");
            ForgeDirection direction = (ForgeDirection) call(side, cover);
            if (direction == null || direction == ForgeDirection.UNKNOWN)
                throw new IOException("无线发布离场盖板侧面变化");
            // 同TE重载已换成新附件数组；写前固定的旧引用与完整替换旧列表分别证明附件身份。
            // 共同Host写入后仍强持旧TE；按旧世界、坐标与侧注销，旧TE此时已不占据世界格位。
            call(removal, cover);
        }
    }

    private static final class WirelessData implements GregTechCoverBindings.Data {
        private final Kind kind;
        private final Set<String> keys = new LinkedHashSet<>(Arrays.asList("frequency", "uuid", "invert"));
        WirelessData(Kind kind) {
            this.kind = kind;
            if (kind.detector()) keys.add("physical");
            if (kind.quantity()) keys.add("threshold");
            if (kind == Kind.ITEM) keys.add("slot");
            if (!kind.modes.isEmpty()) keys.add("mode");
        }
        @Override public SemanticValue decode(NBTBase body) throws IOException {
            if (!(body instanceof NBTTagCompound)) throw gap("无线发布盖板需要COMPOUND正文");
            NBTTagCompound tag = (NBTTagCompound) body;
            for (Object key : tag.func_150296_c()) if (!keys.contains(key)) throw gap("无线发布正文包含未知字段");
            if (!tag.hasKey("frequency", 8) || !tag.hasKey("invert", 1) || tag.hasKey("uuid") && !tag.hasKey("uuid", 8)
                || kind.quantity() && !tag.hasKey("threshold", 3) || kind == Kind.ITEM && !tag.hasKey("slot", 3)
                || !kind.modes.isEmpty() && !tag.hasKey("mode", 3)) throw gap("无线发布正文字段类型不符");
            requireBoolean(tag, "invert", false);
            if (kind.detector()) requireBoolean(tag, "physical", true);
            String owner = "";
            if (tag.hasKey("uuid")) {
                try { owner = UUID.fromString(tag.getString("uuid")).toString(); }
                catch (IllegalArgumentException malformed) { throw gap("无线发布UUID不可解析"); }
            }
            SemanticValue result = SemanticValue.properties(
                SemanticValue.property("channel", SemanticValue.text(tag.getString("frequency"))),
                SemanticValue.property("owner", SemanticValue.text(owner)),
                SemanticValue.property("invert", SemanticValue.bool(tag.getBoolean("invert"))));
            // GT旧检测器正文未写physical时读false；正式encode总是写出该字段。
            if (kind.detector()) result = SemanticFields.with(result, "physical", SemanticValue.bool(tag.getBoolean("physical")));
            if (kind.quantity()) result = SemanticFields.with(result, "threshold", SemanticValue.intValue(tag.getInteger("threshold")));
            if (kind == Kind.ITEM) result = SemanticFields.with(result, "slot", SemanticValue.intValue(tag.getInteger("slot")));
            if (!kind.modes.isEmpty()) {
                int mode = tag.getInteger("mode");
                if (mode < 0 || mode >= kind.modes.size()) throw gap("无线检测模式超出原生枚举");
                result = SemanticFields.with(result, "mode", SemanticValue.text(kind.modes.get(mode)));
            }
            String problem = kind.problem(result);
            if (!problem.isEmpty()) throw gap(problem);
            return result;
        }
        @Override public NBTBase encode(SemanticValue configuration) throws IOException {
            String problem = kind.problem(configuration);
            if (!problem.isEmpty()) throw gap(problem);
            NBTTagCompound tag = new NBTTagCompound();
            tag.setString("frequency", SemanticFields.text(configuration, "channel"));
            String owner = SemanticFields.text(configuration, "owner");
            if (!owner.isEmpty()) tag.setString("uuid", owner);
            tag.setBoolean("invert", SemanticFields.get(configuration, "invert").bits() != 0);
            if (kind.detector()) tag.setBoolean("physical", SemanticFields.get(configuration, "physical").bits() != 0);
            if (kind.quantity()) tag.setInteger("threshold", SemanticFields.integer(configuration, "threshold", 0));
            if (kind == Kind.ITEM) tag.setInteger("slot", SemanticFields.integer(configuration, "slot", -1));
            if (!kind.modes.isEmpty()) tag.setInteger("mode", kind.modes.indexOf(SemanticFields.text(configuration, "mode")));
            return tag;
        }
        private static void requireBoolean(NBTTagCompound tag, String key, boolean optional) throws IOException {
            if (optional && !tag.hasKey(key)) return;
            if (!tag.hasKey(key, 1) || tag.getByte(key) < 0 || tag.getByte(key) > 1) throw gap("无线发布布尔字段不符：" + key);
        }
    }
    private static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
