package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagByteArray;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagIntArray;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.material.MaterialDemand;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechChestCoverProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeInventoryMaterialItems;
import club.heiqi.qz_architect.platform.forge.content.InventoryCapture;
import club.heiqi.qz_architect.platform.forge.instance.ForgeStoredItems;

/** GT265 箱盖的固定容量库存。安装只向核准空槽插入实物。 */
final class GregTechChestCoverBinding {
    private static final String TYPE = "gregtech.common.covers.CoverChest", COVER = "gregtech.common.covers.Cover";
    private static final String HANDLER = TYPE + "$LegacyLimitingItemStackHandler";
    private static final String HANDLER_BASE = "com.gtnewhorizons.modularui.api.forge.ItemStackHandler";
    private static final String ITEM = "gregtech:gt.metaitem.01", SLOTS = "slots";
    private static final int PERIOD = 0, SLOT_LIMIT = 1;
    private static final long TAG_BYTES = 24L * 1024L, BODY_BYTES = 48L * 1024L;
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
                if (slots == null || !GregTechChestCoverProfile.capacity(slots) || facts.itemNames == null) return null;
                Access access = access(facts.nativeType);
                GregTechCoverBindings.Hooks hooks = new GregTechCoverBindings.Hooks() {
                    @Override public boolean requiresRestoreSideCheck() { return true; }
                    @Override public boolean requiresInstanceFacts() { return true; }
                    @Override public void preflightObserved(Object cover) throws IOException { access.checkSlots(cover, slots, facts.itemNames); }
                };
                GregTechCoverBindings.Prepared prepared = GregTechCoverBindings.configured(TYPE, PERIOD, PERIOD, false, true,
                    access.slots, slots, new InventoryData(slots, facts.itemNames), hooks, new FixedTiming()).prepare(facts);
                return GregTechCoverObservation.attachBounded(prepared, facts, TYPE, 0, GregTechChestCoverProfile.MAX_CONFIGURATION_BYTES, BODY_BYTES);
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

    static SemanticValue inventory(SemanticValue coverState) {
        return GregTechChestCoverProfile.ID.equals(SemanticFields.text(coverState, "profile"))
            ? GregTechChestCoverProfile.inventory(SemanticFields.get(coverState, "configuration")) : null;
    }

    static List<MaterialDemand.Row> materials(SemanticValue coverState) throws IOException {
        return additions(null, coverState);
    }

    /** 静态报价取完整货物。原位报价只计缺货槽，并拒绝影响既有实物的目标。 */
    static List<MaterialDemand.Row> additions(SemanticValue before, SemanticValue wanted) throws IOException {
        int damage = damage(wanted);
        int slots = slotsForDamage(damage);
        MaterialDemand.Row[] target = rows(SemanticFields.get(wanted, "configuration"), slots);
        MaterialDemand.Row[] baseline = new MaterialDemand.Row[slots];
        if (before != null) {
            if (damage(before) != damage) throw gap("现场箱盖档位已变化");
            baseline = rows(SemanticFields.get(before, "configuration"), slots);
        }
        List<MaterialDemand.Row> needed = new ArrayList<>();
        for (int slot = 0; slot < slots; slot++) {
            if (baseline[slot] != null) {
                if (target[slot] == null || baseline[slot].compareItem(target[slot]) != 0) throw conflict(slot);
            } else if (target[slot] != null) {
                needed.add(target[slot]);
            }
        }
        return Collections.unmodifiableList(needed);
    }

    static Fill plan(Object current, SemanticValue coverState, GregTechItemNames names) throws IOException {
        int damage = damage(coverState), slots = slotsForDamage(damage);
        int nativeId = names.id(ITEM) | damage << 16;
        if (registeredSlots(nativeId) != slots) throw gap("箱盖原生档位不在固定注册内");
        MaterialDemand.Row[] rows = rows(SemanticFields.get(coverState, "configuration"), slots);
        ItemStack[] baseline = new ItemStack[slots], pending = new ItemStack[slots];
        List<MaterialDemand.Row> needed = new ArrayList<>();
        Access access = current == null ? null : access(current.getClass());
        Object actual = current == null ? null : checked(access, current, nativeId, slots, names);
        TagBudget budget = new TagBudget();
        for (int slot = 0; slot < slots; slot++) {
            ItemStack target = rows[slot] == null ? null : restore(rows[slot], names);
            if (target != null && target.hasTagCompound()) budget.visit(target.getTagCompound(), 0);
            ItemStack existing = actual == null ? null : access.stack(actual, slot);
            if (existing != null) {
                if (!ItemStack.areItemStacksEqual(target, existing)) throw conflict(slot);
                baseline[slot] = existing.copy();
            } else if (target != null) {
                if (actual != null && !access.canInsert(actual, slot, target)) throw gap("箱盖拒绝补料槽 " + slot);
                pending[slot] = target;
                needed.add(rows[slot]);
            }
        }
        return new Fill(current, actual, names, nativeId, baseline, pending, needed);
    }

    /** 必须在宿主线程、现场与授权重核后调用。部分写入失败沿调用者写后异常回执处理。 */
    static void fill(Object cover, Fill plan) throws IOException {
        if (cover == null || plan.cover != null && plan.cover != cover) throw gap("箱盖补料前实例变化");
        Access access = access(cover.getClass());
        int slots = plan.before.length;
        Object actual = checked(access, cover, plan.nativeId, slots, plan.names);
        if (plan.inventory != null && plan.inventory != actual) throw gap("箱盖补料前库存处理器变化");
        // 全部前置条件通过后再写第一槽。既有占槽从不交给原生插入入口。
        for (int slot = 0; slot < slots; slot++) {
            if (!ItemStack.areItemStacksEqual(plan.before[slot], access.stack(actual, slot))) throw conflict(slot);
            if (plan.pending[slot] != null && !access.canInsert(actual, slot, plan.pending[slot])) throw gap("箱盖拒绝补料槽 " + slot);
        }
        for (int slot = 0; slot < slots; slot++) {
            ItemStack target = plan.pending[slot];
            if (target == null) continue;
            if (access.stack(actual, slot) != null) throw new IOException("箱盖待补槽在写入前被占用 " + slot);
            Object remainder = call(access.insert, actual, slot, target.copy(), false);
            if (remainder != null || !ItemStack.areItemStacksEqual(target, access.stack(actual, slot)))
                throw new IOException("箱盖槽写入或精确读回不符 " + slot);
        }
        if (access.inventory(cover, slots) != actual) throw new IOException("箱盖写后库存处理器变化");
        for (int slot = 0; slot < slots; slot++) {
            ItemStack expected = plan.pending[slot] == null ? plan.before[slot] : plan.pending[slot];
            if (!ItemStack.areItemStacksEqual(expected, access.stack(actual, slot))) throw new IOException("箱盖最终槽读回不符 " + slot);
        }
    }

    static final class Fill {
        private final Object cover, inventory;
        private final GregTechItemNames names;
        private final int nativeId;
        private final ItemStack[] before, pending;
        private final List<MaterialDemand.Row> materials;

        private Fill(Object cover, Object inventory, GregTechItemNames names, int nativeId, ItemStack[] before,
            ItemStack[] pending, List<MaterialDemand.Row> materials) {
            this.cover = cover;
            this.inventory = inventory;
            this.names = names;
            this.nativeId = nativeId;
            this.before = before;
            this.pending = pending;
            this.materials = Collections.unmodifiableList(materials);
        }

        List<MaterialDemand.Row> materials() { return materials; }
    }

    private static Object checked(Access access, Object cover, int nativeId, int slots, GregTechItemNames names) throws IOException {
        if ((Integer) call(access.id, cover) != nativeId) throw gap("现场箱盖物品偏离固定注册");
        return access.checkSlots(cover, slots, names);
    }

    private static int damage(SemanticValue cover) throws IOException {
        SemanticValue item = SemanticFields.get(cover, "item");
        int damage = SemanticFields.integer(item, "damage", -1);
        if (!GregTechChestCoverProfile.ID.equals(SemanticFields.text(cover, "profile"))
            || !ITEM.equals(SemanticFields.text(item, "identity")) || slotsForDamage(damage) == 0)
            throw gap("箱盖物品不属于已核三档");
        return damage;
    }

    private static MaterialDemand.Row[] rows(SemanticValue configuration, int slots) throws IOException {
        String problem = GregTechChestCoverProfile.profile().problem(configuration);
        if (!problem.isEmpty()) throw gap(problem);
        MaterialDemand.Row[] rows = new MaterialDemand.Row[slots];
        SemanticValue inventory = GregTechChestCoverProfile.inventory(configuration);
        if (inventory == null) return rows;
        if (SemanticFields.integer(inventory, "slots", -1) != slots) throw gap("箱盖正式容量与成品档位不符");
        for (SemanticValue entry : SemanticFields.get(inventory, "items").list()) {
            MaterialDemand.Row row = ForgeInventoryMaterialItems.resolve(SemanticFields.get(entry, "item"));
            if (row == null || row.count != SLOT_LIMIT) throw gap("箱盖槽缺少完整单件材料等同性");
            rows[SemanticFields.integer(entry, "slot", -1)] = row;
        }
        return rows;
    }

    private static SemanticValue formal(NBTTagCompound stack, GregTechItemNames names) throws IOException {
        SemanticValue item = InventoryCapture.item(stack, true);
        if (item == null) throw gap("箱盖槽物品无法命名");
        names.require(SemanticFields.text(item, "identity"));
        // 正式属性已包含完整剩余根，原方块来源保留完整 NBT。
        return SemanticFields.without(item, "source");
    }

    private static ItemStack restore(MaterialDemand.Row row, GregTechItemNames names) throws IOException {
        Item expected = names.require(row.identity);
        ItemStack stack = ForgeStoredItems.restore(row);
        if (stack == null || stack.getItem() != expected || (Integer) read(StackData.DAMAGE, stack) != row.damage)
            throw gap("箱盖材料不能恢复固定单件物品");
        checkStack(stack, names);
        return stack;
    }

    private static String checkStack(ItemStack stack, GregTechItemNames names) throws IOException {
        Item item = stack.getItem();
        String name = item == null ? null : (String) Item.itemRegistry.getNameForObject(item);
        int damage = (Integer) read(StackData.DAMAGE, stack);
        if (stack.stackSize != SLOT_LIMIT || damage < 0 || damage > Short.MAX_VALUE || name == null
            || name.length() > MaterialDemand.MAX_IDENTITY_LENGTH || names.require(name) != item
            || Item.getIdFromItem(item) <= 0 || Item.getIdFromItem(item) > Short.MAX_VALUE)
            throw gap("现场箱盖槽不具备固定单件物品身份");
        return name;
    }

    private static final class StackData {
        // 公共 getItemDamage 可委托物品回调，原生 NBT 序列化则直接读取此字段。
        private static final Field DAMAGE = cpw.mods.fml.relauncher.ReflectionHelper
            .findField(ItemStack.class, "itemDamage", "field_77991_e");
    }

    private static ForgeBlockContent.HostEncodingGap conflict(int slot) { return gap("箱盖槽目标与原有货物冲突 " + slot); }

    private static Access access(Class<?> type) throws IOException {
        try { return ACCESS.get(type); }
        catch (UncheckedIOException unavailable) { throw unavailable.getCause(); }
    }

    private static int registeredSlots(int nativeId) {
        Item item = Item.getItemById(nativeId & 65535);
        if (item == null || !ITEM.equals(Item.itemRegistry.getNameForObject(item))) return 0;
        return slotsForDamage(nativeId >>> 16);
    }

    private static int slotsForDamage(int damage) {
        switch (damage) {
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
        final Method id, addition, items, size, slot, limit, valid, insert;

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
            limit = method(handler, "getSlotLimit", HANDLER, int.class, int.class);
            limit.setAccessible(true);
            valid = method(handler, "isItemValid", HANDLER_BASE, boolean.class, int.class, ItemStack.class);
            insert = method(handler, "insertItem", HANDLER_BASE, ItemStack.class, int.class, ItemStack.class, boolean.class);
            method(handler, "serializeNBT", HANDLER_BASE, NBTTagCompound.class);
            method(handler, "deserializeNBT", HANDLER_BASE, void.class, NBTTagCompound.class);
        }

        Object inventory(Object cover, int expectedSlots) throws IOException {
            if (cover == null || cover.getClass() != type || (Integer) read(slots, cover) != expectedSlots)
                throw gap("箱盖实例偏离固定构造容量");
            if ((Integer) call(addition, cover) != 0) throw gap("箱盖原生调度增量必须为0");
            Object inventory = call(items, cover);
            if (inventory == null || inventory.getClass() != handler || (Integer) read(slotLimit, inventory) != SLOT_LIMIT
                || (Integer) call(size, inventory) != expectedSlots) throw gap("箱盖库存处理器未达到固定容量与单件槽限制");
            return inventory;
        }

        void requireEmpty(Object cover, int expectedSlots) throws IOException {
            Object inventory = inventory(cover, expectedSlots);
            for (int index = 0; index < expectedSlots; index++) {
                if (stack(inventory, index) != null) throw gap("现场箱盖有货物，保留原库存");
            }
        }

        Object checkSlots(Object cover, int expectedSlots, GregTechItemNames names) throws IOException {
            Object inventory = inventory(cover, expectedSlots);
            TagBudget budget = new TagBudget();
            for (int index = 0; index < expectedSlots; index++) {
                ItemStack stack = stack(inventory, index);
                if (stack != null) {
                    budget.item(checkStack(stack, names));
                    if (stack.hasTagCompound()) budget.visit(stack.getTagCompound(), 0);
                }
            }
            return inventory;
        }

        ItemStack stack(Object inventory, int index) throws IOException {
            return (ItemStack) call(slot, inventory, index);
        }

        boolean canInsert(Object inventory, int index, ItemStack item) throws IOException {
            ItemStack probe = item.copy();
            return (Integer) call(limit, inventory, index) == SLOT_LIMIT
                && (Boolean) call(valid, inventory, index, probe)
                && call(insert, inventory, index, probe, true) == null
                && ItemStack.areItemStacksEqual(item, probe);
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

    private static final class InventoryData implements GregTechCoverBindings.Data {
        private final int slots;
        private final GregTechItemNames names;

        InventoryData(int slots, GregTechItemNames names) {
            this.slots = slots;
            this.names = names;
        }

        @Override public SemanticValue decode(NBTBase body) throws IOException {
            if (!(body instanceof NBTTagCompound)) throw gap("箱盖原生正文必须为compound");
            NBTTagCompound root = (NBTTagCompound) body;
            if (root.func_150296_c().size() != 2 || !root.hasKey("Size", 3) || root.getInteger("Size") != slots
                || !root.hasKey("Items", 9)) throw gap("箱盖原生正文缺少确切固定尺寸或槽清单");
            NBTTagList items = (NBTTagList) root.getTag("Items");
            if (items.tagCount() > slots || items.func_150303_d() != 10 && (items.tagCount() != 0 || items.func_150303_d() != 0))
                throw gap("箱盖原生库存槽清单类型或长度无效");
            SemanticValue[] entries = new SemanticValue[slots];
            TagBudget budget = new TagBudget();
            for (int index = 0; index < items.tagCount(); index++) {
                NBTTagCompound raw = items.getCompoundTagAt(index);
                int slot = raw.getInteger("Slot");
                if (!raw.hasKey("Slot", 3) || slot < 0 || slot >= slots || entries[slot] != null)
                    throw gap("箱盖原生槽号无效或重复");
                boolean tagged = raw.hasKey("tag");
                if (raw.func_150296_c().size() != (tagged ? 5 : 4) || !raw.hasKey("id", 2)
                    || !raw.hasKey("Count", 3) || raw.getInteger("Count") != SLOT_LIMIT
                    || !raw.hasKey("Damage", 2) || raw.getShort("Damage") < 0 || tagged && !raw.hasKey("tag", 10))
                    throw gap("箱盖原生单件栈字段无法无损解释");
                Item registered = Item.getItemById(raw.getShort("id"));
                String name = registered == null ? null : (String) Item.itemRegistry.getNameForObject(registered);
                if (name == null || name.length() > MaterialDemand.MAX_IDENTITY_LENGTH || names.require(name) != registered)
                    throw gap("箱盖原生槽物品不在固定命名事实内");
                budget.item(name);
                if (tagged) budget.visit(raw.getTag("tag"), 0);
                NBTTagCompound stack = (NBTTagCompound) raw.copy();
                stack.removeTag("Slot");
                SemanticValue item = formal(stack, names);
                if (names.id(SemanticFields.text(item, "identity")) != raw.getShort("id"))
                    throw gap("箱盖原生物品数字ID偏离固定命名事实");
                entries[slot] = item;
            }
            SemanticValue configuration = GregTechChestCoverProfile.configuration(entries);
            String problem = GregTechChestCoverProfile.profile().problem(configuration);
            if (!problem.isEmpty()) throw gap(problem);
            return configuration;
        }

        @Override public NBTBase encode(SemanticValue configuration) throws IOException {
            MaterialDemand.Row[] rows = rows(configuration, slots);
            NBTTagCompound root = new NBTTagCompound();
            NBTTagList contents = new NBTTagList();
            TagBudget budget = new TagBudget();
            for (int slot = 0; slot < rows.length; slot++) {
                if (rows[slot] == null) continue;
                ItemStack item = restore(rows[slot], names);
                if (item.hasTagCompound()) budget.visit(item.getTagCompound(), 0);
                NBTTagCompound entry = item.writeToNBT(new NBTTagCompound());
                entry.setInteger("Slot", slot);
                entry.setInteger("Count", SLOT_LIMIT);
                contents.appendTag(entry);
            }
            root.setTag("Items", contents);
            root.setInteger("Size", slots);
            return root;
        }
    }

    /** 复制、保存及正式投影前遍历原始标签引用，深度和整箱工作量都受限。 */
    private static final class TagBudget {
        private static final Field LIST_MEMBERS = cpw.mods.fml.relauncher.ReflectionHelper
            .findField(NBTTagList.class, "tagList", "field_74747_a");
        private long remaining = TAG_BYTES;
        private long configurationRemaining = GregTechChestCoverProfile.MAX_CONFIGURATION_BYTES - 1024L;

        void item(String name) throws IOException {
            takeConfiguration(2176L + 2L * name.length());
        }

        void visit(NBTBase tag, int depth) throws IOException {
            if (depth > 32 || tag == null) throw gap("箱盖标签深度或结构超出有界观察");
            switch (tag.getId()) {
                case 1: case 2: case 3: case 4: case 5: case 6:
                    take(96);
                    break;
                case 7:
                    take(128L + ((NBTTagByteArray) tag).func_150292_c().length);
                    break;
                case 8:
                    take(144L + 3L * ((NBTTagString) tag).func_150285_a_().length());
                    break;
                case 9:
                    List<?> values = (List<?>) read(LIST_MEMBERS, tag);
                    take(1024L + 8L * values.size());
                    for (Object value : values) {
                        if (!(value instanceof NBTBase)) throw gap("箱盖标签列表元素无效");
                        visit((NBTBase) value, depth + 1);
                    }
                    break;
                case 10:
                    NBTTagCompound compound = (NBTTagCompound) tag;
                    take(compound.hasKey("qz:nbt_kind") ? 800 : 192);
                    for (String key : compound.func_150296_c()) {
                        take(144L + 3L * key.length());
                        visit(compound.getTag(key), depth + 1);
                    }
                    break;
                case 11:
                    take(768L + 96L * ((NBTTagIntArray) tag).func_150302_c().length);
                    break;
                default:
                    throw gap("箱盖标签类型超出固定 NBT 结构");
            }
        }

        private void take(long bytes) throws IOException {
            if (bytes > remaining) throw gap("箱盖整箱标签超过有界观察工作量");
            remaining -= bytes;
            takeConfiguration(bytes);
        }

        private void takeConfiguration(long bytes) throws IOException {
            if (bytes > configurationRemaining) throw gap("箱盖正式库存超过有界观察工作量");
            configurationRemaining -= bytes;
        }
    }

    private static final class FixedTiming implements GregTechCoverBindings.Timing {
        @Override public int interval(int addition, NBTBase body, SemanticValue configuration) throws IOException {
            if (addition != 0) throw gap("箱盖原生调度增量必须为0");
            return PERIOD;
        }
        @Override public int addition(int interval, NBTBase body, SemanticValue configuration) throws IOException {
            if (interval != PERIOD) throw gap("箱盖正式周期必须为0");
            return 0;
        }
    }

    private static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
