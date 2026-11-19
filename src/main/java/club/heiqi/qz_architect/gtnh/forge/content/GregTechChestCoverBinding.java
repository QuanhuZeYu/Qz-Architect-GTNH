package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Collections;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechChestCoverProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** GT265 箱盖的空库存子集。先核槽占用，再调用原生保存。 */
final class GregTechChestCoverBinding {
    private static final String TYPE = "gregtech.common.covers.CoverChest", COVER = "gregtech.common.covers.Cover";
    private static final String HANDLER = TYPE + "$LegacyLimitingItemStackHandler";
    private static final String HANDLER_BASE = "com.gtnewhorizons.modularui.api.forge.ItemStackHandler";
    private static final String ITEM = "gregtech:gt.metaitem.01", SLOTS = "slots";
    private static final int PERIOD = 0, SLOT_LIMIT = 1;
    private static final ClassValue<Access> ACCESS = new ClassValue<Access>() {
        @Override protected Access computeValue(Class<?> type) {
            try { return new Access(type); }
            catch (ReflectiveOperationException | IOException unavailable) {
                throw new UncheckedIOException(expectedGap("箱盖原生ABI不可用", unavailable));
            }
        }
    };

    private GregTechChestCoverBinding() {}

    static GregTechCoverBindings.Binding binding() {
        return new GregTechCoverBindings.Binding() {
            @Override public String implementation() { return TYPE; }
            @Override public GregTechCoverBindings.RegistrationFacts capture(GregTechCoverBindings.RegistrationFacts facts,
                Object cover) throws IOException {
                Access access = access(facts.nativeType);
                int nativeId = (Integer) call(access.id, cover);
                int slots = registeredSlots(nativeId);
                if (slots == 0 || !facts.builtinPlacer || !hasPrimitivePlacer(facts.nativeType, nativeId)) return facts;
                access.requireEmpty(cover, slots);
                return facts.withConstructorIntegers(Collections.singletonMap(SLOTS, slots));
            }
            @Override public GregTechCoverBindings.Prepared prepare(GregTechCoverBindings.RegistrationFacts facts) throws IOException {
                if (!TYPE.equals(facts.implementation) || facts.minimumTickRate != PERIOD || facts.defaultTickRate != PERIOD
                    || facts.allowsAddition || !facts.builtinPlacer || facts.overlay == null || facts.constructorIntegers.size() != 1) return null;
                Integer slots = facts.constructorIntegers.get(SLOTS);
                if (slots == null || slots != 9 && slots != 12 && slots != 15) return null;
                Access access = access(facts.nativeType);
                GregTechCoverBindings.Hooks hooks = new GregTechCoverBindings.Hooks() {
                    @Override public boolean requiresRestoreSideCheck() { return true; }
                    @Override public void preflightObserved(Object cover) throws IOException { access.requireEmpty(cover, slots); }
                };
                GregTechCoverBindings.Prepared prepared = GregTechCoverBindings.configured(TYPE, PERIOD, PERIOD, false, true,
                    access.slots, slots, new EmptyData(slots), hooks, new FixedTiming()).prepare(facts);
                // 核空后正文只分配一层compound、一个INT和一个空LIST。观察报价的两个固定TEXT字段覆盖这些空容器和节点。
                return GregTechCoverObservation.attach(prepared, facts, TYPE, 2, 0, 0, 0, null);
            }
        };
    }

    /** 也识别未知子类，使旧载体检查在任何原生保存或覆盖前拒绝未知箱盖。 */
    static boolean isChest(Object cover) {
        for (Class<?> type = cover == null ? null : cover.getClass(); type != null; type = type.getSuperclass())
            if (TYPE.equals(type.getName())) return true;
        return false;
    }

    /** 只读箱盖的有限槽占用。调用者须在宿主线程保证检查与写入间的现场身份。 */
    static void requireEmpty(Object cover) throws IOException {
        if (cover == null || !TYPE.equals(cover.getClass().getName())) throw gap("现场箱盖确切实现不可用");
        Access access = access(cover.getClass());
        int slots = registeredSlots((Integer) call(access.id, cover));
        if (slots == 0) throw gap("现场箱盖物品不属于已核三档");
        access.requireEmpty(cover, slots);
    }

    private static Access access(Class<?> type) throws IOException {
        try { return ACCESS.get(type); }
        catch (UncheckedIOException unavailable) { throw unavailable.getCause(); }
    }

    private static int registeredSlots(int nativeId) {
        Item item = Item.getItemById(nativeId & 65535);
        if (item == null || !ITEM.equals(Item.itemRegistry.getNameForObject(item))) return 0;
        switch (nativeId >>> 16) {
            case 32380: return 9;
            case 32381: return 12;
            case 32382: return 15;
            default: return 0;
        }
    }

    private static boolean hasPrimitivePlacer(Class<?> type, int nativeId) throws IOException {
        String registryName = "gregtech.api.covers.CoverRegistry";
        try {
            ClassLoader loader = type.getClassLoader();
            Class<?> registry = nativeClass(registryName, loader);
            Class<?> placer = nativeClass("gregtech.api.covers.CoverPlacer", loader);
            Object primitive = read(staticField(registry, "PRIMITIVE_COVER_PLACER", registryName, placer), null);
            ItemStack item = new ItemStack(Item.getItemById(nativeId & 65535), 1, nativeId >>> 16);
            return primitive != null && primitive == call(staticMethod(registry, "getCoverPlacer", registryName, placer, ItemStack.class), null, item);
        } catch (ReflectiveOperationException unavailable) {
            throw expectedGap("箱盖原生放置注册不可用", unavailable);
        }
    }

    private static final class Access {
        final Class<?> type, handler;
        final Field slots, slotLimit;
        final Method id, addition, items, size, slot;

        Access(Class<?> type) throws ReflectiveOperationException, IOException {
            this.type = type;
            if (!TYPE.equals(type.getName()) || !COVER.equals(type.getSuperclass().getName())) throw gap("箱盖直接原生父类变化");
            Class<?> context = nativeClass("gregtech.api.covers.CoverContext", type.getClassLoader());
            Class<?> texture = nativeClass("gregtech.api.interfaces.ITexture", type.getClassLoader());
            type.getConstructor(context, int.class, texture);
            slots = fixedInt(type, SLOTS);
            id = method(type, "getCoverID", COVER, int.class);
            addition = method(type, "getTickRateAddition", COVER, int.class);
            method(type, "getMinimumTickRate", TYPE, int.class);
            method(type, "getDefaultTickRate", COVER, int.class);
            method(type, "allowsTickRateAddition", TYPE, boolean.class);
            method(type, "doCoverThings", TYPE, void.class, byte.class, long.class);
            method(type, "onCoverRemoval", TYPE, void.class);
            method(type, "onPlayerAttach", COVER, void.class, EntityPlayer.class, ItemStack.class);
            Method reader = type.getDeclaredMethod("readDataFromNbt", NBTBase.class);
            if (reader.getReturnType() != void.class || !Modifier.isProtected(reader.getModifiers()) || Modifier.isStatic(reader.getModifiers())
                || !Modifier.isFinal(method(type, "readFromNbt", COVER, void.class, NBTTagCompound.class).getModifiers()))
                throw gap("箱盖原生读取声明变化");
            handler = nativeClass(HANDLER, type.getClassLoader());
            if (!HANDLER_BASE.equals(handler.getSuperclass().getName())) throw gap("箱盖库存处理器直接父类变化");
            slotLimit = fixedInt(handler, "slotLimit");
            items = method(type, "getItems", TYPE, handler);
            size = method(handler, "getSlots", HANDLER_BASE, int.class);
            slot = method(handler, "getStackInSlot", HANDLER_BASE, ItemStack.class, int.class);
            method(handler, "serializeNBT", HANDLER_BASE, NBTTagCompound.class);
            method(handler, "deserializeNBT", HANDLER_BASE, void.class, NBTTagCompound.class);
        }

        void requireEmpty(Object cover, int expectedSlots) throws IOException {
            if (cover == null || cover.getClass() != type || (Integer) read(slots, cover) != expectedSlots)
                throw gap("箱盖实例偏离固定构造容量");
            if ((Integer) call(addition, cover) != 0) throw gap("空箱盖原生调度增量必须为0");
            Object inventory = call(items, cover);
            if (inventory == null || inventory.getClass() != handler || (Integer) read(slotLimit, inventory) != SLOT_LIMIT
                || (Integer) call(size, inventory) != expectedSlots) throw gap("箱盖库存处理器未达到固定容量与单件槽限制");
            // getStackInSlot直接返回槽引用。只判空，不读栈字段、标签或复制物品。
            for (int index = 0; index < expectedSlots; index++)
                if (call(slot, inventory, index) != null) throw gap("箱盖库存有物品，仅支持空箱盖");
        }
    }

    private static Field fixedInt(Class<?> type, String name) throws ReflectiveOperationException, IOException {
        Field field = type.getDeclaredField(name);
        int modifiers = field.getModifiers();
        if (field.getType() != int.class || !Modifier.isPrivate(modifiers) || !Modifier.isFinal(modifiers) || Modifier.isStatic(modifiers))
            throw gap("箱盖固定字段声明变化：" + name);
        field.setAccessible(true);
        return field;
    }

    private static final class EmptyData implements GregTechCoverBindings.Data {
        private final int slots;
        EmptyData(int slots) { this.slots = slots; }

        @Override public SemanticValue decode(NBTBase body) throws IOException {
            if (!(body instanceof NBTTagCompound)) throw gap("箱盖原生正文必须为compound");
            NBTTagCompound root = (NBTTagCompound) body;
            if (root.func_150296_c().size() != 2 || !root.hasKey("Size", 3) || root.getInteger("Size") != slots
                || !root.hasKey("Items", 9)) throw gap("箱盖原生正文缺少确切固定尺寸或槽清单");
            NBTTagList items = (NBTTagList) root.getTag("Items");
            if (items.tagCount() != 0) throw gap("箱盖库存有物品，仅支持空箱盖");
            if (items.func_150303_d() != 0 && items.func_150303_d() != 10) throw gap("箱盖空槽清单元素类型无效");
            return SemanticValue.properties();
        }

        @Override public NBTBase encode(SemanticValue configuration) throws IOException {
            String problem = GregTechChestCoverProfile.profile().problem(configuration);
            if (!problem.isEmpty()) throw gap(problem);
            NBTTagCompound root = new NBTTagCompound();
            root.setTag("Items", new NBTTagList());
            root.setInteger("Size", slots);
            // 交回正确的空库存尺寸，原生firstTick只清理装载标记，不调整槽或产生掉落。
            return root;
        }
    }

    private static final class FixedTiming implements GregTechCoverBindings.Timing {
        @Override public int interval(int addition, NBTBase body, SemanticValue configuration) throws IOException {
            if (addition != 0) throw gap("空箱盖原生调度增量必须为0");
            return PERIOD;
        }
        @Override public int addition(int interval, NBTBase body, SemanticValue configuration) throws IOException {
            if (interval != PERIOD) throw gap("空箱盖正式周期必须为0");
            return 0;
        }
    }

    private static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
