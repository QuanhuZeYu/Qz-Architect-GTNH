package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Collections;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.IFluidHandler;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechTecTechCoverProfiles;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 固定 GT265 的 TecTech 原生构造、正文及局部生命周期。 */
final class GregTechTecTechCoverBindings {
    private static final String TEC_COVER = "tectech.thing.cover.";
    private static final String TEC_ITEM = "tectech.thing.item.";
    private static final String TESLA = TEC_COVER + "CoverTeslaCoil";
    private static final String COVER = "gregtech.common.covers.Cover";
    private static final String COVERABLE = "gregtech.api.interfaces.tileentity.ICoverable";
    private static final String COVER_HOST = "gregtech.api.metatileentity.CoverableTileEntity";
    private static final String GT_HOST = "gregtech.api.interfaces.tileentity.IGregTechTileEntity";
    private static final String BASE = "gregtech.api.metatileentity.BaseMetaTileEntity";
    private static final String META = "gregtech.api.interfaces.metatileentity.IMetaTileEntity";
    private static final String TT_MULTI = "tectech.thing.metaTileEntity.multi.base.TTMultiblockBase";
    private static final String REGISTERED_DAMAGE = "registered_damage";

    private enum Kind {
        TESLA_NORMAL(TESLA, "ItemTeslaCoilCover", 0, 10, 2),
        TESLA_ULTIMATE(TESLA + "Ultimate", "ItemTeslaCoilCover", 1, 10, 1),
        ENDER(TEC_COVER + "CoverEnderFluidLink", "ItemEnderFluidLinkCover", 0, 1, 0),
        POWER_PASS(TEC_COVER + "CoverPowerPassUpgrade", "ItemPowerPassUpgradeCover", 0, 0, 0);

        final String type, item;
        final int damage, period, reception;

        Kind(String type, String item, int damage, int period, int reception) {
            this.type = type;
            this.item = TEC_ITEM + item;
            this.damage = damage;
            this.period = period;
            this.reception = reception;
        }
    }

    private GregTechTecTechCoverBindings() {}
    static GregTechCoverBindings.Binding teslaCoil() { return binding(Kind.TESLA_NORMAL); }
    static GregTechCoverBindings.Binding teslaCoilUltimate() { return binding(Kind.TESLA_ULTIMATE); }
    static GregTechCoverBindings.Binding enderFluidLink() { return binding(Kind.ENDER); }
    static boolean isEnderFluidLink(Class<?> type) { return Kind.ENDER.type.equals(type.getName()); }
    static GregTechCoverBindings.Binding powerPassUpgrade() { return binding(Kind.POWER_PASS); }

    private static GregTechCoverBindings.Binding binding(Kind kind) {
        return new GregTechCoverBindings.Binding() {
            @Override public String implementation() { return kind.type; }

            @Override public GregTechCoverBindings.RegistrationFacts capture(GregTechCoverBindings.RegistrationFacts facts,
                Object nativeCover) throws IOException {
                try {
                    Class<?> type = facts.nativeType;
                    ItemStack item = (ItemStack) call(method(type, "asItemStack", COVER, ItemStack.class), nativeCover);
                    if (item == null || item.getItem() == null || !kind.item.equals(item.getItem().getClass().getName())
                        || item.getItemDamage() != kind.damage) return facts;
                    Class<?> itemType = item.getItem().getClass();
                    Item singleton = (Item) read(staticField(itemType, "INSTANCE", kind.item, itemType), null);
                    if (item.getItem() != singleton) return facts;
                    if (kind.reception != 0 && (Byte) call(method(type, "getTeslaReceptionCapability", kind.type, byte.class), nativeCover)
                        != kind.reception) return facts;
                    return facts.withConstructorIntegers(Collections.singletonMap(REGISTERED_DAMAGE, kind.damage));
                } catch (ReflectiveOperationException missing) {
                    throw gap("TecTech 盖板真实注册物品不可读", missing);
                }
            }

            @Override public GregTechCoverBindings.Prepared prepare(GregTechCoverBindings.RegistrationFacts facts) throws IOException {
                if (!kind.type.equals(facts.implementation) || facts.minimumTickRate != kind.period
                    || facts.defaultTickRate != kind.period || !facts.allowsAddition
                    || facts.builtinPlacer == (kind == Kind.POWER_PASS)
                    || !Integer.valueOf(kind.damage).equals(facts.constructorIntegers.get(REGISTERED_DAMAGE))) return null;
                try {
                    verifyCommonAbi(facts.nativeType, kind);
                    if (kind == Kind.ENDER) {
                        EnderCarrier carrier = new EnderCarrier(facts.nativeType);
                        return GregTechCoverObservation.attachMeasured(prepareNative(facts, kind, new EnderData(), carrier),
                            facts, kind.type, 3, 0, 3, 0, null, carrier::frequencyLength);
                    }
                    if (kind == Kind.POWER_PASS) {
                        PowerPassCarrier carrier = new PowerPassCarrier(facts.nativeType);
                        return new PowerPassPrepared(observeEmpty(facts, kind, carrier), carrier);
                    }
                    return observeEmpty(facts, kind, new TeslaCarrier(facts.nativeType, kind));
                } catch (ReflectiveOperationException missing) {
                    throw gap("GT265 TecTech 盖板 ABI 缺席：" + kind.type, missing);
                }
            }
        };
    }

    private static GregTechCoverBindings.Prepared observeEmpty(GregTechCoverBindings.RegistrationFacts facts, Kind kind,
        GregTechCoverBindings.Hooks hooks) throws IOException {
        return GregTechCoverObservation.attach(prepareNative(facts, kind, new EmptyData(), hooks), facts, COVER, 0, 0, 0, 0, null);
    }

    private static GregTechCoverBindings.Prepared prepareNative(GregTechCoverBindings.RegistrationFacts facts, Kind kind,
        GregTechCoverBindings.Data data, GregTechCoverBindings.Hooks hooks) throws IOException {
        GregTechCoverBindings.PlacerAdmission placer = kind == Kind.POWER_PASS
            ? GregTechCoverBindings.PlacerAdmission.FIXED_REGISTERED : GregTechCoverBindings.PlacerAdmission.BUILTIN_ONLY;
        return GregTechCoverBindings.standard(kind.type, kind.period, kind.period, kind == Kind.ENDER, placer, data, hooks).prepare(facts);
    }

    private static void verifyCommonAbi(Class<?> type, Kind kind) throws ReflectiveOperationException, IOException {
        String parent = kind == Kind.TESLA_ULTIMATE ? TESLA : COVER;
        if (!parent.equals(type.getSuperclass().getName())) throw gap("TecTech 盖板继承声明变化");
        method(type, "getMinimumTickRate", kind == Kind.TESLA_ULTIMATE ? TESLA : kind.type, int.class);
        method(type, "getDefaultTickRate", COVER, int.class);
        method(type, "allowsTickRateAddition", COVER, boolean.class);
        if (!Modifier.isFinal(method(type, "readFromNbt", COVER, void.class, NBTTagCompound.class).getModifiers()))
            throw gap("TecTech 盖板原生读取需要 final 入口");
        Class<?> readerOwner = type;
        while (!declaresReader(readerOwner)) readerOwner = readerOwner.getSuperclass();
        String expectedReader = kind == Kind.ENDER ? kind.type : COVER;
        if (!expectedReader.equals(readerOwner.getName())) throw gap("TecTech 盖板正文读取声明变化");
    }

    private static boolean declaresReader(Class<?> type) throws IOException {
        try {
            Method method = type.getDeclaredMethod("readDataFromNbt", NBTBase.class);
            int modifiers = method.getModifiers();
            if (method.getReturnType() != void.class || !Modifier.isProtected(modifiers) || Modifier.isStatic(modifiers))
                throw gap("TecTech 盖板正文读取签名变化");
            return true;
        } catch (NoSuchMethodException absent) { return false; }
    }

    private static final class EmptyData implements GregTechCoverBindings.Data {
        @Override public SemanticValue decode(NBTBase body) throws IOException {
            if (!(body instanceof NBTTagCompound) || !((NBTTagCompound) body).hasNoTags()) throw gap("TecTech 盖板原生正文需要空 COMPOUND");
            return SemanticValue.properties();
        }
        @Override public NBTBase encode(SemanticValue value) throws IOException {
            String problem = GregTechTecTechCoverProfiles.teslaCoil().problem(value);
            if (!problem.isEmpty()) throw gap(problem);
            return new NBTTagCompound();
        }
    }

    private static final class EnderData implements GregTechCoverBindings.Data {
        private static final String PRIVATE_NBT = "privateChannel";

        @Override public SemanticValue decode(NBTBase body) throws IOException {
            if (!(body instanceof NBTTagCompound)) throw gap("Ender Fluid Link 旧端点须先由原生世界迁移");
            NBTTagCompound tag = (NBTTagCompound) body;
            if (!tag.hasKey(GregTechTecTechCoverProfiles.FREQUENCY, 8)) throw gap("Ender Fluid Link 缺少已迁移频率字段");
            if (tag.func_150296_c().size() != 3 || !isBoolean(tag, GregTechTecTechCoverProfiles.EXPORT) || !isBoolean(tag, PRIVATE_NBT))
                throw gap("Ender Fluid Link 原生正文需要两个布尔字段与频率文本");
            String frequency = tag.getString(GregTechTecTechCoverProfiles.FREQUENCY);
            requireFrequency(frequency);
            return SemanticValue.properties(
                SemanticValue.property(GregTechTecTechCoverProfiles.EXPORT, SemanticValue.bool(tag.getBoolean(GregTechTecTechCoverProfiles.EXPORT))),
                SemanticValue.property(GregTechTecTechCoverProfiles.PRIVATE_CHANNEL, SemanticValue.bool(tag.getBoolean(PRIVATE_NBT))),
                SemanticValue.property(GregTechTecTechCoverProfiles.FREQUENCY, SemanticValue.text(frequency)));
        }

        @Override public NBTBase encode(SemanticValue configuration) throws IOException {
            String problem = GregTechTecTechCoverProfiles.enderFluidLink().problem(configuration);
            if (!problem.isEmpty()) throw gap(problem);
            String frequency = SemanticFields.text(configuration, GregTechTecTechCoverProfiles.FREQUENCY);
            requireFrequency(frequency);
            NBTTagCompound tag = new NBTTagCompound();
            tag.setBoolean(GregTechTecTechCoverProfiles.EXPORT, enabled(configuration, GregTechTecTechCoverProfiles.EXPORT));
            tag.setBoolean(PRIVATE_NBT, enabled(configuration, GregTechTecTechCoverProfiles.PRIVATE_CHANNEL));
            tag.setString(GregTechTecTechCoverProfiles.FREQUENCY, frequency);
            return tag;
        }

        private static boolean isBoolean(NBTTagCompound tag, String field) {
            return tag.hasKey(field, 1) && (tag.getByte(field) == 0 || tag.getByte(field) == 1);
        }
    }

    private static boolean enabled(SemanticValue configuration, String key) {
        SemanticValue flag = SemanticFields.get(configuration, key);
        return flag != null && flag.type == SemanticValue.Type.BOOLEAN && flag.bits() != 0;
    }

    /** GT265 的 NBT String 使用 DataOutput.writeUTF，保留可编码的原始字符。 */
    private static void requireFrequency(String frequency) throws IOException {
        final int limit = 65_535;
        if (frequency.length() <= limit / 3) return;
        if (frequency.length() > limit) throw gap("Ender Fluid Link 频率超出 NBT 字符串字节范围");
        int bytes = 0;
        for (int index = 0; index < frequency.length(); index++) {
            char value = frequency.charAt(index);
            bytes += value >= 1 && value <= 0x7f ? 1 : value <= 0x7ff ? 2 : 3;
            if (bytes > limit) throw gap("Ender Fluid Link 频率超出 NBT 字符串字节范围");
        }
    }

    private static class AttachedCover {
        private final Method tile, side, atSide;
        AttachedCover(Class<?> type) throws ReflectiveOperationException, IOException {
            ClassLoader loader = type.getClassLoader();
            tile = method(type, "getTile", COVER, nativeClass(COVERABLE, loader));
            side = method(type, "getSide", COVER, ForgeDirection.class);
            atSide = method(nativeClass(COVER_HOST, loader), "getCoverAtSide", COVER_HOST,
                nativeClass(COVER, loader), ForgeDirection.class);
        }
        Object host(Object cover) throws IOException { return call(tile, cover); }
        boolean attached(Object host, Object cover) throws IOException {
            return host instanceof TileEntity && call(atSide, host, call(side, cover)) == cover;
        }
        Object atSide(Object host, ForgeDirection direction) throws IOException { return call(atSide, host, direction); }
    }

    private static final class TeslaCarrier implements GregTechCoverBindings.Hooks {
        private final Class<?> meta, gtHost;
        private final Method coverHost, remove, capability;
        private final int reception;

        TeslaCarrier(Class<?> type, Kind kind) throws ReflectiveOperationException, IOException {
            ClassLoader loader = type.getClassLoader();
            meta = nativeClass(META, loader);
            gtHost = nativeClass(GT_HOST, loader);
            coverHost = method(type, "getTile", COVER, nativeClass(COVERABLE, loader));
            remove = method(type, "onCoverRemoval", TESLA, void.class);
            capability = method(type, "getTeslaReceptionCapability", kind.type, byte.class);
            reception = kind.reception;
            method(type, "onCoverUnload", TESLA, void.class);
            method(type, "onBaseTEDestroyed", TESLA, void.class);
            method(type, "onPlayerAttach", COVER, void.class, EntityPlayer.class, ItemStack.class);
        }

        @Override public void preflightPrototype(Object prototype) throws IOException {
            if (!meta.isInstance(prototype)) throw gap("Tesla 线圈需要 GT MetaTileEntity 原型");
        }
        @Override public void preflightCarrier(Object host) throws IOException {
            if (!gtHost.isInstance(host)) throw gap("Tesla 线圈需要原生 GT 宿主");
        }
        @Override public void preflightObserved(Object cover) throws IOException {
            if ((Byte) call(capability, cover) != reception) throw gap("Tesla 线圈接收能力偏离固定档位");
        }
        @Override public boolean requiresInstanceFacts() { return true; }
        @Override public boolean requiresRestoreSideCheck() { return true; }
        @Override public boolean hasNativeRemoval() { return true; }
        @Override public void afterRemoval(Object host, Object cover) throws IOException {
            if (call(coverHost, cover) != host) throw gap("Tesla 线圈移除时原生宿主已变化");
            call(remove, cover);
        }
    }

    private static final class EnderCarrier extends AttachedCover implements GregTechCoverBindings.Hooks {
        private final Class<?> meta, gtHost;
        private final Method frequency, privateChannel, owner, base;
        private final Field checkedLegacy;

        EnderCarrier(Class<?> type) throws ReflectiveOperationException, IOException {
            super(type);
            ClassLoader loader = type.getClassLoader();
            meta = nativeClass(META, loader);
            gtHost = nativeClass(GT_HOST, loader);
            base = method(meta, "getBaseMetaTileEntity", META, gtHost);
            try {
                frequency = method(type, "getFrequency", Kind.ENDER.type, String.class);
            } catch (NoSuchMethodException missing) {
                // 早期版本按整格流体宿主保存地址，拆盖还会注销它。不能把缺失字段当成空频率。
                throw gap("当前 TecTech 末影流体盖板未按面保存频率，无法安全迁移频道", missing);
            }
            privateChannel = method(type, "isPrivateChannel", Kind.ENDER.type, boolean.class);
            owner = staticMethod(type, "getOwner", Kind.ENDER.type, UUID.class, Object.class);
            checkedLegacy = type.getDeclaredField("checkedLegacyBinding");
            if (checkedLegacy.getType() != boolean.class || !Modifier.isPrivate(checkedLegacy.getModifiers())
                || Modifier.isStatic(checkedLegacy.getModifiers())) throw gap("Ender Fluid Link 旧端点迁移标记声明变化");
            checkedLegacy.setAccessible(true);
            method(type, "onCoverRemoval", COVER, void.class);
            method(type, "onPlayerAttach", COVER, void.class, EntityPlayer.class, ItemStack.class);
        }

        @Override public void preflightPrototype(Object prototype) throws IOException {
            if (!meta.isInstance(prototype)) throw gap("Ender Fluid Link 需要 GT MetaTileEntity 原型");
            Object carrier = call(base, prototype);
            if (carrier != null) preflightCarrier(carrier);
        }
        @Override public void preflightCarrier(Object host) throws IOException {
            if (!(host instanceof IFluidHandler) || !gtHost.isInstance(host)) throw gap("Ender Fluid Link 需要 GT 流体宿主");
        }
        @Override public void preflightConfiguration(Object host, SemanticValue configuration) throws IOException {
            if (enabled(configuration, GregTechTecTechCoverProfiles.PRIVATE_CHANNEL)) requireOwner(host);
        }
        @Override public void preflightObserved(Object cover) throws IOException {
            Object host = host(cover);
            if (!attached(host, cover)) return;
            if (!(Boolean) read(checkedLegacy, cover)) throw gap("Ender Fluid Link 现场旧端点须先由原生 tick 完成迁移");
            if ((Boolean) call(privateChannel, cover)) requireOwner(host);
        }
        @Override public void preflightRemoval(Object host) throws IOException {
            preflightCarrier(host);
            // 避免替换待迁移的坐标归属。这里只读盖板的本地标记，迁移仍由原生 tick 执行。
            for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
                Object cover = atSide(host, side);
                if (cover != null && cover.getClass() == checkedLegacy.getDeclaringClass() && !(Boolean) read(checkedLegacy, cover))
                    throw gap("Ender Fluid Link 离场前需由原生 tick 完成该格旧端点迁移");
            }
        }
        @Override public boolean requiresInstanceFacts() { return true; }
        @Override public boolean requiresRestoreSideCheck() { return true; }
        int frequencyLength(Object cover) throws IOException {
            String current = (String) call(frequency, cover);
            if (current == null) throw gap("Ender Fluid Link 原生频率为空引用");
            requireFrequency(current);
            return current.length();
        }
        private void requireOwner(Object host) throws IOException {
            if (!gtHost.isInstance(host) || call(owner, null, host) == null) throw gap("Ender Fluid Link 私有频道需要当前 GT 宿主的原生产权");
        }
    }

    /** 整格恢复时旧 PowerPass 回调会按坐标找到新宿主。仅原位离开时调用旧盖板回调。 */
    interface PowerPassLifecycle {
        void afterNativeAttach(Object host, Object cover) throws IOException;
        void afterNativeRemoval(Object host, Object cover) throws IOException;
        void verify(Object host, Object cover) throws IOException;
        boolean operating(Object host, Object cover) throws IOException;
        void restoreOperating(Object host, Object cover, boolean enabled) throws IOException;
    }

    static PowerPassLifecycle powerPassLifecycle(GregTechCoverBindings.Prepared prepared) {
        return prepared instanceof PowerPassPrepared ? ((PowerPassPrepared) prepared).carrier : null;
    }

    private static final class PowerPassPrepared implements GregTechCoverObservation.Qualified {
        private final GregTechCoverBindings.Prepared delegate;
        private final GregTechCoverObservation.Fixed observation;
        private final PowerPassCarrier carrier;

        PowerPassPrepared(GregTechCoverBindings.Prepared delegate, PowerPassCarrier carrier) throws IOException {
            this.delegate = delegate;
            this.carrier = carrier;
            this.observation = GregTechCoverObservation.require(delegate);
        }
        @Override public GregTechCoverObservation.Fixed observation() { return observation; }
        @Override public String implementation() { return delegate.implementation(); }
        @Override public int minimumTickRate() { return delegate.minimumTickRate(); }
        @Override public SemanticValue decode(NBTBase body) throws IOException { return delegate.decode(body); }
        @Override public NBTBase encode(SemanticValue value) throws IOException { return delegate.encode(value); }
        @Override public Object create(ItemStack item, ForgeDirection side, Object host) throws IOException { return delegate.create(item, side, host); }
        @Override public void preflightPrototype(Object prototype) throws IOException { delegate.preflightPrototype(prototype); }
        @Override public void preflightCarrier(Object host) throws IOException { delegate.preflightCarrier(host); }
        @Override public void preflightObserved(Object cover) throws IOException { delegate.preflightObserved(cover); }
        @Override public boolean requiresInstanceFacts() { return true; }
        @Override public boolean requiresRestoreSideCheck() { return true; }
        @Override public void afterApply(Object host) throws IOException { delegate.afterApply(host); }
        @Override public void afterApplyCover(Object host, Object cover, SemanticValue value) throws IOException { carrier.verify(host, cover); }
    }

    private static final class PowerPassCarrier extends AttachedCover implements GregTechCoverBindings.Hooks, PowerPassLifecycle {
        private final Class<?> base, multi;
        private final Method meta, asItem, attach, remove;
        private final Field present, operating;

        PowerPassCarrier(Class<?> type) throws ReflectiveOperationException, IOException {
            super(type);
            ClassLoader loader = type.getClassLoader();
            base = nativeClass(BASE, loader);
            multi = nativeClass(TT_MULTI, loader);
            meta = method(base, "getMetaTileEntity", BASE, nativeClass(META, loader));
            asItem = method(type, "asItemStack", COVER, ItemStack.class);
            attach = method(type, "onPlayerAttach", Kind.POWER_PASS.type, void.class, EntityPlayer.class, ItemStack.class);
            remove = method(type, "onCoverRemoval", Kind.POWER_PASS.type, void.class);
            present = field(multi, "ePowerPassCover", TT_MULTI, boolean.class);
            operating = field(multi, "ePowerPass", TT_MULTI, boolean.class);
            staticMethod(type, "isCoverPlaceable", Kind.POWER_PASS.type, boolean.class,
                ForgeDirection.class, ItemStack.class, nativeClass(COVERABLE, loader));
        }

        @Override public void preflightPrototype(Object prototype) throws IOException {
            if (!multi.isInstance(prototype)) throw gap("PowerPass Upgrade 需要 TTMultiblockBase 控制器");
        }
        @Override public void preflightCarrier(Object host) throws IOException { controller(host); }
        @Override public void preflightObserved(Object cover) throws IOException {
            Object host = host(cover);
            if (attached(host, cover) && live(host)) verify(host, cover);
        }
        @Override public void afterNativeAttach(Object host, Object cover) throws IOException {
            if (!live(host) || host(cover) != host || !attached(host, cover)) throw gap("PowerPass 安装回调缺少当前原生附件");
            Object controller = controller(host);
            // 该确切实现的 onPlayerAttach 只读取其宿主，恢复没有玩家参数时可沿相同原生回调。
            call(attach, cover, null, call(asItem, cover));
            verify(host, cover);
            if (!(Boolean) read(operating, controller)) throw gap("PowerPass 新装后原生启用状态不符");
        }
        @Override public void afterNativeRemoval(Object host, Object cover) throws IOException {
            if (!live(host) || host(cover) != host || attached(host, cover)) throw gap("PowerPass 移除回调缺少已离场的原生附件");
            Object controller = controller(host);
            call(remove, cover);
            if ((Boolean) read(present, controller) || (Boolean) read(operating, controller))
                throw gap("PowerPass 移除后原生宿主仍保有盖板或启用状态");
        }
        @Override public void verify(Object host, Object cover) throws IOException {
            if (host(cover) != host || !attached(host, cover) || !(Boolean) read(present, controller(host)))
                throw gap("PowerPass Upgrade 附件与宿主派生安装标记不一致");
        }
        @Override public boolean operating(Object host, Object cover) throws IOException {
            verify(host, cover);
            return (Boolean) read(operating, controller(host));
        }
        @Override public void restoreOperating(Object host, Object cover, boolean enabled) throws IOException {
            verify(host, cover);
            try { operating.setBoolean(controller(host), enabled); }
            catch (IllegalAccessException failure) { throw new IOException("无法保留 PowerPass 的原生启用状态", failure); }
            if (operating(host, cover) != enabled) throw new IOException("PowerPass 原生启用状态读回不符");
        }
        private Object controller(Object host) throws IOException {
            if (host == null || host.getClass() != base) throw gap("PowerPass Upgrade 需要 GT265 BaseMetaTileEntity 宿主");
            Object controller = call(meta, host);
            preflightPrototype(controller);
            return controller;
        }
        private static boolean live(Object host) {
            if (!(host instanceof TileEntity)) return false;
            TileEntity tile = (TileEntity) host;
            World world = tile.getWorldObj();
            return world != null && !world.isRemote && world.getChunkProvider().chunkExists(tile.xCoord >> 4, tile.zCoord >> 4)
                && world.getTileEntity(tile.xCoord, tile.yCoord, tile.zCoord) == tile;
        }
    }

    private static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
    private static ForgeBlockContent.HostEncodingGap gap(String message, Throwable cause) {
        return expectedGap(message, cause);
    }
}
