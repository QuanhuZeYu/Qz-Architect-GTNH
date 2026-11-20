package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.ref.WeakReference;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagByteArray;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagIntArray;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.ForgeDirection;
import cpw.mods.fml.common.eventhandler.Event;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.instance.MaterialContainer;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetricsCoverProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.instance.ForgeStoredItems;

/** GT265 指标盖板配对与退役。蓝图只持正式调度与盖板物品，频率由现场生命周期持有。 */
final class GregTechMetricsCoverBinding {
    private static final String TYPE = "gregtech.common.covers.CoverMetricsTransmitter";
    private static final String COVER = "gregtech.common.covers.Cover";
    private static final String CARRIER = "gregtech.api.metatileentity.BaseMetaTileEntity";
    private static final String COMMON = "gregtech.api.metatileentity.CommonBaseMetaTileEntity";
    private static final String COVERABLE = "gregtech.api.metatileentity.CoverableTileEntity";
    private static final String HOST = "gregtech.api.interfaces.tileentity.ICoverable";
    private static final String PROTOTYPE = "gregtech.api.interfaces.metatileentity.IMetaTileEntity";
    private static final String DEVICE = "gregtech.api.interfaces.tileentity.IGregTechDeviceInformation";
    private static final String PLACER = "gregtech.api.covers.CoverPlacer";
    private static final String ITEM_LIST = "gregtech.api.enums.ItemList";
    private static final String COVER_ITEM = "gregtech:gt.metaitem.03";
    private static final String CARD = "gregtech.common.items.ItemAdvancedSensorCard";
    private static final String DATABASE = "gregtech.common.misc.GlobalMetricsCoverDatabase";
    private static final String RETIRE_EVENT = "gregtech.common.events.MetricsCoverSelfDestructEvent";
    private static final String MSB = "gt.metricscover.freq_msb", LSB = "gt.metricscover.freq_lsb";
    private static final String MACHINE = "machine_name", CARD_STATE = "card_state";
    private static final int PERIOD = 20, MAX_ATTEMPTS = 8;

    private GregTechMetricsCoverBinding() {}

    /** 未知子类也标记为有频率现场，供共有生命周期在缺少固定绑定时阻止离场。 */
    static boolean isMetricsType(Class<?> type) {
        for (Class<?> current = type; current != null; current = current.getSuperclass())
            if (TYPE.equals(current.getName())) return true;
        return false;
    }

    static boolean matchesRegistration(ItemStack item, Object placer) throws IOException {
        if (item == null || item.getItem() == null || !COVER_ITEM.equals(Item.itemRegistry.getNameForObject(item.getItem()))
            || placer == null || !PLACER.equals(placer.getClass().getName())) return false;
        try {
            Class<?> list = nativeClass(ITEM_LIST), type = placer.getClass();
            Method get = method(list, "get", ITEM_LIST, ItemStack.class, long.class, Object[].class);
            ItemStack expected = itemListStack(list, get, "Cover_Metrics_Transmitter");
            return expected != null && expected.getItem() == item.getItem() && expected.getItemDamage() == item.getItemDamage()
                && !expected.hasTagCompound() && !item.hasTagCompound()
                && !(Boolean) call(method(type, "allowOnPrimitiveBlock", PLACER, boolean.class), placer)
                && (Boolean) call(method(type, "isGuiClickable", PLACER, boolean.class), placer);
        } catch (ReflectiveOperationException failure) { throw expectedGap("指标发射器物品或专用placer ABI不可用", failure); }
    }

    static GregTechCoverBindings.Binding binding() {
        return new GregTechCoverBindings.Binding() {
            @Override public String implementation() { return TYPE; }
            @Override public GregTechCoverBindings.Prepared prepare(GregTechCoverBindings.RegistrationFacts facts) throws IOException {
                if (facts.builtinPlacer || facts.itemNames == null || facts.overlay == null) return null;
                try {
                    Native nativeState = new Native(facts);
                    GregTechCoverBindings.Prepared construct = GregTechCoverBindings.standard(TYPE, PERIOD, PERIOD, true,
                        GregTechCoverBindings.PlacerAdmission.FIXED_REGISTERED, new Data(), nativeState).prepare(facts);
                    if (construct == null) return null;
                    // 固定保存正文只含两个长整型，补足两个实际 NBT 键名超过共同平面模型的空间。
                    GregTechCoverObservation.Fixed observation = GregTechCoverObservation.require(
                        GregTechCoverObservation.attachBounded(construct, facts, TYPE, 0, 0, 1024));
                    return new Prepared(construct, nativeState, observation);
                } catch (ReflectiveOperationException failure) { throw expectedGap("指标发射器原生ABI不可用", failure); }
            }
        };
    }

    static Prepared metrics(GregTechCoverBindings.Prepared prepared) {
        return prepared instanceof Prepared ? (Prepared) prepared : null;
    }

    private static final class Data implements GregTechCoverBindings.Data {
        @Override public SemanticValue decode(NBTBase value) throws IOException {
            if (!(value instanceof NBTTagCompound)) throw gap("指标发射器原生正文需要频率compound");
            NBTTagCompound body = (NBTTagCompound) value;
            if (body.func_150296_c().size() != 2 || !body.hasKey(MSB, 4) || !body.hasKey(LSB, 4)
                || body.getLong(MSB) == 0 && body.getLong(LSB) == 0) throw gap("指标发射器原生正文需要两个有效频率LONG");
            return SemanticValue.properties();
        }

        @Override public NBTBase encode(SemanticValue value) throws IOException {
            checkConfiguration(value);
            // 只作共同编码的占位正文，原生写入前一律剥离。
            return new NBTTagCompound();
        }
    }

    static final class Installation {
        private final Object host, cover;
        private final UUID before, frequency;
        private final MaterialContainer.Key key;
        private boolean attempted;

        private Installation(Object host, Object cover, UUID before, UUID frequency, MaterialContainer.Key key) {
            this.host = host;
            this.cover = cover;
            this.before = before;
            this.frequency = frequency;
            this.key = key;
        }
    }

    static final class Prepared implements GregTechCoverObservation.Qualified {
        private final GregTechCoverBindings.Prepared construct;
        private final Native nativeState;
        private final GregTechCoverObservation.Fixed observation;

        Prepared(GregTechCoverBindings.Prepared construct, Native nativeState, GregTechCoverObservation.Fixed observation) {
            this.construct = construct;
            this.nativeState = nativeState;
            this.observation = observation;
        }

        @Override public GregTechCoverObservation.Fixed observation() { return observation; }
        @Override public String implementation() { return construct.implementation(); }
        @Override public int minimumTickRate() { return construct.minimumTickRate(); }
        @Override public SemanticValue decode(NBTBase data) throws IOException { return construct.decode(data); }
        @Override public NBTBase encode(SemanticValue value) throws IOException { return construct.encode(value); }
        @Override public Object create(ItemStack item, ForgeDirection side, Object host) throws IOException { return construct.create(item, side, host); }
        @Override public void preflightPrototype(Object prototype) throws IOException { nativeState.preflightPrototype(prototype); }
        @Override public void preflightCarrier(Object host) throws IOException { nativeState.preflightCarrier(host); }
        @Override public void preflightObserved(Object cover) throws IOException { frequency(cover); observation.preflight(cover); }
        @Override public void preflightConfiguration(Object host, SemanticValue value) throws IOException {
            checkConfiguration(value);
            nativeState.preflightConfiguration(host);
        }
        @Override public boolean requiresRestoreSideCheck() { return true; }
        @Override public boolean defersNativeBodyOnCandidate() { return true; }
        @Override public void writeDeferredBody(Object cover, SemanticValue value, boolean reconfigure) throws IOException {
            checkConfiguration(value);
            frequency(cover);
        }
        @Override public void afterApply(Object host) {}
        @Override public boolean hasNativeRemoval() { return true; }
        @Override public void afterRemoval(Object host, Object cover) throws IOException {
            // 调用方已重核离场前凭据。旧实例仍可读，但不再占有世界位置。
            retire(frequency(cover));
        }

        UUID frequency(Object cover) throws IOException { return nativeState.frequency(cover); }

        /** 专用注册谓词与原生静态入口在实际现场分别重核。 */
        boolean canPlace(Object host, ForgeDirection side, ItemStack item) throws IOException {
            return (Boolean) call(nativeState.placeable, null, side, item, host);
        }

        /** 构造并往返验证回执的完整材料键，尚不更动世界或盖板。 */
        Installation prepareInstall(Object host, Object cover) throws IOException {
            nativeState.requireLive(host);
            nativeState.preflightConfiguration(host);
            ForgeDirection side = nativeState.side(host, cover);
            Object current = call(nativeState.coverAt, host, side);
            if (current != cover && current != null && (Boolean) call(nativeState.valid, current))
                throw gap("指标发射器安装侧面已被占用");
            nativeState.requireDatabase();
            UUID before = frequency(cover);
            for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
                UUID next = UUID.randomUUID();
                if (!next.equals(before) && nativeState.available(host, cover, next))
                    return new Installation(host, cover, before, next, nativeState.cardKey(host, next));
            }
            throw gap("指标发射器无法分配现场唯一频率");
        }

        /** 仅实际附着后调用。写前重核令牌并在发布回执前读回频率。 */
        MaterialContainer.Key apply(Object host, Object cover, Installation install) throws IOException {
            nativeState.requireAttached(host, cover);
            if (install == null || install.attempted || install.host != host || install.cover != cover
                || !frequency(cover).equals(install.before) || !nativeState.available(host, cover, install.frequency))
                throw new IOException("指标发射器安装频率凭据已失效");
            install.attempted = true;
            nativeState.write(cover, install.frequency);
            return install.key;
        }

        void retain(Object host, Object cover, UUID previous) throws IOException {
            nativeState.requireAttached(host, cover);
            if (!validFrequency(previous) || nativeState.usedOnHost(host, cover, previous))
                throw new IOException("同址指标发射器频率无效或在载体上重复");
            nativeState.write(cover, previous);
        }

        void retainCandidate(Object host, Object cover, UUID frequency) throws IOException {
            nativeState.preflightConfiguration(host);
            if (((TileEntity) host).getWorldObj() != null || call(nativeState.coverAt, host, nativeState.side(host, cover)) != cover
                || !validFrequency(frequency) || nativeState.usedOnHost(host, cover, frequency))
                throw gap("指标发射器候选附着或保留频率不符");
            nativeState.write(cover, frequency);
        }

        UUID preflightRetire(Object host, Object cover) throws IOException {
            nativeState.requireAttached(host, cover);
            nativeState.requireDatabase();
            UUID frequency = frequency(cover);
            if (nativeState.usedOnHost(host, cover, frequency)) throw gap("载体存在重复指标频率，无法安全退役");
            nativeState.requireCurrentLocation((TileEntity) host, frequency);
            return frequency;
        }

        void retire(UUID frequency) throws IOException { nativeState.retire(frequency); }
    }

    private static final class Native implements GregTechCoverBindings.Hooks {
        private final GregTechItemNames items;
        private final Class<?> type, carrier, prototypeType, cardType;
        private final Method getFrequency, getSide, valid, coverAt, readNbt, givingInformation, givesInformation, placeable,
            getStack, makeCard, cardRegistered, databaseData, dataState, dataCoordinates, coordX, coordY, coordZ, coordDimension;
        private final Field coveredTile, databaseInstance;
        private final Object cardEntry, destroyed;
        private final Constructor<?> event;
        private final int operational;

        Native(GregTechCoverBindings.RegistrationFacts facts) throws ReflectiveOperationException, IOException {
            items = facts.itemNames;
            type = facts.nativeType;
            ClassLoader loader = type.getClassLoader();
            Class<?> cover = nativeClass(COVER, loader), host = nativeClass(HOST, loader);
            if (type.getSuperclass() != cover) throw gap("指标发射器原生继承链变化");
            carrier = nativeClass(CARRIER, loader);
            prototypeType = nativeClass(PROTOTYPE, loader);
            getFrequency = method(type, "getFrequency", TYPE, UUID.class);
            getSide = method(cover, "getSide", COVER, ForgeDirection.class);
            valid = method(cover, "isValid", COVER, boolean.class);
            coverAt = method(carrier, "getCoverAtSide", COVERABLE, cover, ForgeDirection.class);
            readNbt = method(type, "readFromNbt", COVER, void.class, NBTTagCompound.class);
            coveredTile = cover.getDeclaredField("coveredTile");
            int fieldModifiers = coveredTile.getModifiers();
            if (!Modifier.isFinal(readNbt.getModifiers()) || coveredTile.getType() != WeakReference.class
                || !Modifier.isProtected(fieldModifiers) || !Modifier.isFinal(fieldModifiers) || Modifier.isStatic(fieldModifiers))
                throw gap("指标发射器原生正文或载体声明变化");
            coveredTile.setAccessible(true);
            givingInformation = method(carrier, "isGivingInformation", CARRIER, boolean.class);
            givesInformation = method(prototypeType, "isGivingInformation", DEVICE, boolean.class);
            placeable = staticMethod(type, "isCoverPlaceable", TYPE, boolean.class, ForgeDirection.class, ItemStack.class, host);
            getStack = method(carrier, "getStackForm", COMMON, ItemStack.class, long.class);
            Class<?> list = nativeClass(ITEM_LIST, loader);
            cardType = nativeClass(CARD, loader);
            makeCard = method(list, "get", ITEM_LIST, ItemStack.class, long.class, Object[].class);
            cardEntry = read(staticField(list, "NC_AdvancedSensorCard", ITEM_LIST, list), null);
            cardRegistered = method(list, "hasBeenSet", ITEM_LIST, boolean.class);
            Class<?> database = nativeClass(DATABASE, loader), state = nativeClass(DATABASE + "$State", loader),
                data = nativeClass(DATABASE + "$Data", loader), coordinates = nativeClass(DATABASE + "$Coordinates", loader);
            databaseInstance = database.getDeclaredField("INSTANCE");
            if (databaseInstance.getType() != database || !Modifier.isStatic(databaseInstance.getModifiers()))
                throw gap("指标发射器数据库实例声明变化");
            databaseInstance.setAccessible(true);
            Method cardStateType = method(state, "getType", state.getName(), int.class);
            operational = (Integer) call(cardStateType, read(staticField(state, "OPERATIONAL", state.getName(), state), null));
            destroyed = read(staticField(state, "SELF_DESTRUCTED", state.getName(), state), null);
            databaseData = staticMethod(database, "getData", DATABASE, Optional.class, UUID.class);
            dataState = method(data, "getState", data.getName(), state);
            dataCoordinates = method(data, "getCoordinates", data.getName(), Optional.class);
            coordX = method(coordinates, "getX", coordinates.getName(), int.class);
            coordY = method(coordinates, "getY", coordinates.getName(), int.class);
            coordZ = method(coordinates, "getZ", coordinates.getName(), int.class);
            coordDimension = method(coordinates, "getDimension", coordinates.getName(), String.class);
            Class<?> retired = nativeClass(RETIRE_EVENT, loader);
            if (!Event.class.isAssignableFrom(retired)) throw gap("指标发射器原生离场事件类型变化");
            event = retired.getConstructor(UUID.class);
        }

        @Override public void preflightPrototype(Object prototype) throws IOException {
            if (prototypeType.isInstance(prototype)) {
                if (!(Boolean) call(givesInformation, prototype)) throw gap("指标发射器目标机器不提供原生设备信息");
            } else preflightConfiguration(prototype);
        }

        @Override public void preflightCarrier(Object host) throws IOException {
            if (!carrier.isInstance(host)) throw gap("指标发射器仅支持GT265机器载体");
        }

        void preflightConfiguration(Object host) throws IOException {
            preflightCarrier(host);
            if (!(Boolean) call(givingInformation, host)) throw gap("指标发射器现场机器不提供原生设备信息");
        }

        void requireLive(Object host) throws IOException {
            preflightCarrier(host);
            TileEntity tile = (TileEntity) host;
            if (!(tile.getWorldObj() instanceof WorldServer) || tile.isInvalid()
                || !tile.getWorldObj().blockExists(tile.xCoord, tile.yCoord, tile.zCoord)
                || tile.getWorldObj().getTileEntity(tile.xCoord, tile.yCoord, tile.zCoord) != tile)
                throw gap("指标发射器配对要求已提交的服务端载体");
        }

        ForgeDirection side(Object host, Object cover) throws IOException {
            frequency(cover);
            ForgeDirection side = (ForgeDirection) call(getSide, cover);
            WeakReference<?> owner = (WeakReference<?>) read(coveredTile, cover);
            if (owner == null || owner.get() != host || side == null || side == ForgeDirection.UNKNOWN)
                throw gap("指标发射器实例不属于该现场侧面");
            return side;
        }

        void requireAttached(Object host, Object cover) throws IOException {
            requireLive(host);
            if (call(coverAt, host, side(host, cover)) != cover)
                throw gap("指标发射器实际附着实例已变化");
        }

        UUID frequency(Object cover) throws IOException {
            if (cover == null || cover.getClass() != type) throw gap("指标发射器实例偏离固定原生类型");
            UUID result = (UUID) call(getFrequency, cover);
            if (!validFrequency(result)) throw gap("指标发射器原生频率无效");
            return result;
        }

        void write(Object cover, UUID value) throws IOException {
            NBTTagCompound root = new NBTTagCompound();
            root.setTag("d", frequencyTag(value));
            call(readNbt, cover, root);
            if (!value.equals(frequency(cover))) throw new IOException("指标发射器原生频率写回不符");
        }

        boolean available(Object host, Object cover, UUID value) throws IOException {
            return !data(value).isPresent() && !usedOnHost(host, cover, value);
        }

        boolean usedOnHost(Object host, Object current, UUID value) throws IOException {
            for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
                Object other = call(coverAt, host, side);
                if (other != null && other != current && isMetricsType(other.getClass()) && value.equals(frequency(other))) return true;
            }
            return false;
        }

        MaterialContainer.Key cardKey(Object host, UUID value) throws IOException {
            if (!(Boolean) call(cardRegistered, cardEntry)) throw gap("GT265 指标配对卡尚未注册");
            ItemStack card = (ItemStack) call(makeCard, cardEntry, 1L, new Object[0]);
            checkStack(card, cardType);
            NBTTagCompound tag = frequencyTag(value);
            tag.setInteger(CARD_STATE, operational);
            ItemStack machine = (ItemStack) call(getStack, host, 1L);
            if (machine != null) {
                checkStack(machine, null);
                if (machine.hasTagCompound()) new MachineTagBudget().visit(machine.getTagCompound(), 0);
                tag.setTag(MACHINE, machine.writeToNBT(new NBTTagCompound()));
            }
            card.setTagCompound(tag);
            MaterialContainer.Key key = ForgeStoredItems.key(card);
            ItemStack restored = key == null ? null : ForgeStoredItems.restore(key, 1);
            if (restored == null || !ItemStack.areItemStacksEqual(card, restored)) throw gap("指标配对卡精确材料键无法往返");
            return key;
        }

        private void checkStack(ItemStack stack, Class<?> exactType) throws IOException {
            Item item = stack == null ? null : stack.getItem();
            if (item == null || stack.stackSize != 1 || exactType != null && item.getClass() != exactType)
                throw gap("指标配对卡或机器显示物品缺少确切注册实例");
            String name = (String) Item.itemRegistry.getNameForObject(item);
            if (name == null || items.require(name) != item) throw gap("指标配对卡物品身份已偏离固定注册");
        }

        void requireDatabase() throws IOException {
            if (read(databaseInstance, null) == null) throw gap("指标发射器数据库尚未加载");
        }

        Optional<?> data(UUID frequency) throws IOException { return (Optional<?>) call(databaseData, null, frequency); }

        void requireCurrentLocation(TileEntity host, UUID frequency) throws IOException {
            Object entry = data(frequency).orElse(null);
            if (entry == null) return;
            Object position = ((Optional<?>) call(dataCoordinates, entry)).orElse(null);
            if (position != null && ((Integer) call(coordX, position) != host.xCoord || (Integer) call(coordY, position) != host.yCoord
                || (Integer) call(coordZ, position) != host.zCoord || !host.getWorldObj().provider.getDimensionName().equals(call(coordDimension, position))))
                throw gap("指标发射器数据库频率属于另一位置");
        }

        void retire(UUID frequency) throws IOException {
            requireDatabase();
            if (!validFrequency(frequency)) throw gap("指标发射器待退役频率无效");
            if (isRetired(frequency)) return;
            try { MinecraftForge.EVENT_BUS.post((Event) event.newInstance(frequency)); }
            catch (ReflectiveOperationException failure) { throw new IOException("指标发射器离场事件构造失败", failure); }
            if (!isRetired(frequency)) throw new IOException("指标发射器离场后数据库状态读回不符");
        }

        private boolean isRetired(UUID frequency) throws IOException {
            Object entry = data(frequency).orElse(null);
            return entry != null && call(dataState, entry) == destroyed;
        }
    }

    /** 机器显示物品是原生返回的扩展标签。在材料入口复制整个树前按原始引用计量。 */
    private static final class MachineTagBudget {
        private static final Field LIST_MEMBERS = cpw.mods.fml.relauncher.ReflectionHelper
            .findField(NBTTagList.class, "tagList", "field_74747_a");
        private long remaining = 8192;

        void visit(NBTBase tag, int depth) throws IOException {
            if (tag == null || depth > 16) throw gap("指标配对卡机器显示物品标签深度超限");
            take(128);
            switch (tag.getId()) {
                case 1: case 2: case 3: case 4: case 5: case 6: return;
                case 7: take(((NBTTagByteArray) tag).func_150292_c().length); return;
                case 8: take(3L * ((NBTTagString) tag).func_150285_a_().length()); return;
                case 9:
                    List<?> values = (List<?>) read(LIST_MEMBERS, tag);
                    take(8L * values.size());
                    for (Object value : values) {
                        if (!(value instanceof NBTBase)) throw gap("指标配对卡机器显示物品标签列表无效");
                        visit((NBTBase) value, depth + 1);
                    }
                    return;
                case 10:
                    NBTTagCompound compound = (NBTTagCompound) tag;
                    for (String key : compound.func_150296_c()) {
                        take(128L + 3L * key.length());
                        visit(compound.getTag(key), depth + 1);
                    }
                    return;
                case 11: take(96L * ((NBTTagIntArray) tag).func_150302_c().length); return;
                default: throw gap("指标配对卡机器显示物品标签类型无效");
            }
        }

        private void take(long bytes) throws IOException {
            if (bytes > remaining) throw gap("指标配对卡机器显示物品标签超出有界额度");
            remaining -= bytes;
        }
    }

    private static ItemStack itemListStack(Class<?> list, Method get, String field) throws ReflectiveOperationException, IOException {
        Object entry = read(staticField(list, field, ITEM_LIST, list), null);
        if (!(Boolean) call(method(list, "hasBeenSet", ITEM_LIST, boolean.class), entry)) return null;
        return (ItemStack) call(get, entry, 1L, new Object[0]);
    }

    private static void checkConfiguration(SemanticValue value) throws IOException {
        String problem = GregTechMetricsCoverProfile.profile().problem(value);
        if (!problem.isEmpty()) throw gap(problem);
    }

    private static boolean validFrequency(UUID frequency) {
        return frequency != null && (frequency.getMostSignificantBits() != 0 || frequency.getLeastSignificantBits() != 0);
    }

    private static NBTTagCompound frequencyTag(UUID frequency) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setLong(MSB, frequency.getMostSignificantBits());
        tag.setLong(LSB, frequency.getLeastSignificantBits());
        return tag;
    }

    private static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
