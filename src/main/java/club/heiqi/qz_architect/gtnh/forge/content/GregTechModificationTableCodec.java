package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechModificationTableProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 265改装台：armor是实物权威，公共Inventory[0]仅为原生保存与掉落的镜像。 */
final class GregTechModificationTableCodec {
    static final String TYPE = "gregtech.common.tileentities.machines.basic.MTEModificationTable";
    private static final String HANDLER = "com.cleanroommc.modularui.utils.item.LimitingItemStackHandler",
        STACK_HANDLER = "com.cleanroommc.modularui.utils.item.ItemStackHandler";
    static final int BACKING_SLOTS = 23, METADATA = 2;
    private GregTechModificationTableCodec() {}

    /** 只冻结可读布局与来源，不因正常写操作不可用而抹掉一件完整装甲。 */
    static final class SourceFacts {
        final Object prototype; final Class<?> type, handlerType, armorType;
        final GregTechMetaFacts.Registry registry; final GregTechMetaFacts.Carrier carrier;
        final Field armorHandler, augmentsHandler, inventory; final Method name, size, real, baseType, get, handlerSize, handlerLimit, facingValid;
        final int augmentSlots;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; type = prototype.getClass();
            registry = GregTechMetaFacts.registry(prototype, TYPE, GregTechModificationTableProfile.NATIVE_ID, GregTechModificationTableProfile.MACHINE, "改装台");
            carrier = GregTechMetaFacts.carrier(type); name = method(type, "getMetaName", GregTechMetaFacts.COMMON, String.class);
            handlerType = nativeClass(HANDLER); armorType = nativeClass("gregtech.common.items.armor.MechArmorBase");
            armorHandler = handlerField(type, "armorSlotHandler", handlerType); augmentsHandler = handlerField(type, "augmentsSlotHandler", handlerType);
            inventory = field(type, "mInventory", GregTechMetaFacts.COMMON, ItemStack[].class);
            size = GregTechInventoryAbi.size(type, GregTechMetaFacts.COMMON);
            real = method(type, "getRealInventory", GregTechMetaFacts.COMMON, ItemStack[].class);
            baseType = method(type, "getTileEntityBaseType", TYPE, byte.class);
            facingValid = method(type, "isFacingValid", GregTechMetaFacts.COMMON, boolean.class, ForgeDirection.class);
            get = method(handlerType, "getStackInSlot", STACK_HANDLER, ItemStack.class, int.class);
            handlerSize = method(handlerType, "getSlots", STACK_HANDLER, int.class);
            handlerLimit = method(handlerType, "getSlotLimit", HANDLER, int.class, int.class);
            Field categoryCount = staticField(type, "AUGMENT_CATEGORY_COUNT", TYPE, int.class);
            Field largest = staticField(type, "LARGEST_FRAME", TYPE, int.class);
            if (!Modifier.isFinal(categoryCount.getModifiers()) || !Modifier.isFinal(largest.getModifiers())
                || !Integer.valueOf(5).equals(read(largest, null))) throw gap("改装台固定部件布局变化");
            int categories = ((Integer) read(categoryCount, null)).intValue();
            if (categories <= 0 || categories > BACKING_SLOTS) throw gap("改装台分类布局越界");
            augmentSlots = Math.multiplyExact(categories, 5);
            shape(prototype);
        }
        void definition(ForgeGregTechMachines.Definition definition) throws IOException {
            registry.published("改装台");
            if (definition == null || definition.prototype() != prototype || definition.id != GregTechModificationTableProfile.NATIVE_ID
                || definition.pipe || definition.baseType != METADATA || definition.circuitSlot != -1
                || !GregTechModificationTableProfile.MACHINE.equals(definition.nativeCanonical)) throw gap("改装台固定用途身份变化");
        }
        Object handler(Object meta, Field field, int slots) throws IOException {
            Object handler = read(field, meta);
            if (handler == null || handler.getClass() != handlerType || !Integer.valueOf(slots).equals(call(handlerSize, handler))) throw gap("改装台原生handler布局变化");
            for (int slot = 0; slot < slots; slot++) if (!Integer.valueOf(1).equals(call(handlerLimit, handler, slot))) throw gap("改装台handler单件上限变化");
            return handler;
        }
        void layout(Object meta) throws IOException {
            if (meta == null || meta.getClass() != type || !GregTechModificationTableProfile.MACHINE.equals(call(name, meta))
                || !Byte.valueOf((byte) METADATA).equals(call(baseType, meta)) || !Integer.valueOf(BACKING_SLOTS).equals(call(size, meta))) throw gap("改装台精确类或backing布局变化");
            ItemStack[] items = (ItemStack[]) read(inventory, meta);
            if (items == null || items.length != BACKING_SLOTS || call(real, meta) != items) throw gap("改装台公共库存backing变化");
            for (int slot = 1; slot < items.length; slot++) if (items[slot] != null) throw gap("改装台非权威backing槽含实物，保留现场库存");
            Object handler = handler(meta, armorHandler, 3); handler(meta, augmentsHandler, augmentSlots);
            ItemStack current = (ItemStack) call(get, handler, 0);
            if (!allowed(current)) throw gap("改装台权威槽含非正常单件装甲");
            if (!ItemStack.areItemStacksEqual(current, items[0])) throw gap("改装台armor权威与backing镜像冲突，保留实物："
                + (meta == prototype ? "原型" : carrier.tile(meta) == null ? "独立实例" : "载体实例")
                + " handler=" + itemSummary(current) + " mirror=" + itemSummary(items[0]));
        }
        void shape(Object meta) throws IOException {
            registry.published("改装台"); layout(meta);
            for (ForgeDirection direction : ForgeDirection.VALID_DIRECTIONS)
                if (!Boolean.FALSE.equals(call(facingValid, meta, direction))) throw gap("改装台无可调正面资格变化：" + direction);
            // Host恢复候选已有双向载体与mID，挂入世界前仍须允许来源只读和预检。
            if (carrier.present(meta, GregTechModificationTableProfile.NATIVE_ID, METADATA, true, "改装台").isInvalid())
                throw gap("改装台只读载体已失效");
        }
        ItemStack current(Object meta) throws IOException { return (ItemStack) call(get, handler(meta, armorHandler, 3), 0); }
        boolean allowed(ItemStack stack) { return stack == null || stack.stackSize == 1 && stack.getItem() != null && armorType.isInstance(stack.getItem()); }
        ItemStack serialized(NBTTagCompound tag) throws IOException {
            if (!tag.hasKey("id", 2) || !tag.hasKey("Count", 1) || tag.getByte("Count") != 1 || !tag.hasKey("Damage", 2)
                || tag.hasKey("tag") && !tag.hasKey("tag", 10)) throw gap("改装台装甲物品编码不完整");
            ItemStack stack = ItemStack.loadItemStackFromNBT(tag);
            if (stack == null || !allowed(stack) || !tag.equals(stack.writeToNBT(new NBTTagCompound()))) throw gap("改装台来源不是可完整保真的单件MechArmorBase");
            return stack;
        }
        void resources(NBTTagCompound raw) throws IOException {
            registry.published("改装台"); GregTechMetaFacts.zeroSteamNoFluid(raw, "改装台");
            if (raw.hasKey("mStoredEnergy") && (!raw.hasKey("mStoredEnergy", 4) || raw.getLong("mStoredEnergy") != 0)) throw gap("改装台没有独立EU容器");
        }
        void project(NBTTagCompound raw, NBTTagCompound physical, int slots) throws IOException {
            resources(raw); if (slots != GregTechModificationTableProfile.SLOTS) throw gap("改装台来源须为单件装甲一槽");
            ItemStack armor = null, mirror = null;
            if (raw.hasKey("armor")) {
                if (!raw.hasKey("armor", 10)) throw gap("改装台armor来源不是compound");
                armor = serialized(raw.getCompoundTag("armor"));
            }
            if (raw.hasKey("Inventory")) {
                if (!raw.hasKey("Inventory", 9)) throw gap("改装台Inventory来源不是列表");
                NBTTagList list = (NBTTagList) raw.getTag("Inventory");
                if (list.tagCount() > 1 || list.func_150303_d() != 0 && list.func_150303_d() != 10) throw gap("改装台来源含额外backing实物或非法库存项");
                if (list.tagCount() == 1) {
                    NBTTagCompound item = (NBTTagCompound) list.getCompoundTagAt(0).copy();
                    if (!item.hasKey("IntSlot", 3) || item.getInteger("IntSlot") != 0) throw gap("改装台来源含非权威backing槽实物");
                    item.removeTag("IntSlot"); mirror = serialized(item);
                }
                if (!ItemStack.areItemStacksEqual(armor, mirror)) throw gap("改装台armor权威与Inventory镜像冲突，保留原资料");
            }
            NBTTagList projected = new NBTTagList();
            if (armor != null) { NBTTagCompound item = armor.writeToNBT(new NBTTagCompound()); item.setInteger("IntSlot", 0); projected.appendTag(item); }
            physical.setTag("Inventory", projected);
        }
    }

    /** 正常handler写入和GUI原变更回调独立冻结；不打开、关闭GUI或重放来源NBT。 */
    static final class OperationFacts {
        final SourceFacts source; final Method setter, changed, valid; final Constructor<?> constructor;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source;
            setter = method(source.handlerType, "setStackInSlot", STACK_HANDLER, void.class, int.class, ItemStack.class);
            changed = source.type.getDeclaredMethod("lambda$buildUI$2", ItemStack.class, boolean.class, boolean.class, boolean.class);
            valid = source.type.getDeclaredMethod("lambda$buildUI$1", ItemStack.class);
            if (changed.getReturnType() != void.class || !Modifier.isPrivate(changed.getModifiers()) || Modifier.isStatic(changed.getModifiers())
                || valid.getReturnType() != boolean.class || !Modifier.isPrivate(valid.getModifiers()) || !Modifier.isStatic(valid.getModifiers())) throw gap("改装台正常GUI装甲回调ABI变化");
            changed.setAccessible(true); valid.setAccessible(true);
            constructor = source.type.getConstructor(String.class);
            method(source.type, "loadNBTData", TYPE, void.class, NBTTagCompound.class);
            method(source.type, "saveNBTData", TYPE, void.class, NBTTagCompound.class);
            method(source.type, "setItemNBT", TYPE, void.class, NBTTagCompound.class);
        }
        /** Host先从正式inventory写Inventory；新载体还须有条件加载的armor权威根。 */
        void encodeArmor(NBTTagCompound tag) throws IOException {
            NBTTagCompound armor = null;
            if (tag.hasKey("Inventory")) {
                if (!tag.hasKey("Inventory", 9)) throw gap("改装台正式Inventory不是列表");
                NBTTagList items = (NBTTagList) tag.getTag("Inventory");
                if (items.tagCount() > 1 || items.func_150303_d() != 0 && items.func_150303_d() != 10) throw gap("改装台正式Inventory须为单槽compound列表");
                if (items.tagCount() == 1) {
                    armor = (NBTTagCompound) items.getCompoundTagAt(0).copy();
                    if (!armor.hasKey("IntSlot", 3) || armor.getInteger("IntSlot") != 0) throw gap("改装台正式Inventory含非装甲槽");
                    armor.removeTag("IntSlot");
                    preflightItem(source.serialized(armor));
                }
            }
            // 只从本次Host正式槽生成，空与缺席均不借properties回填旧装甲。
            if (armor == null) tag.removeTag("armor");
            else tag.setTag("armor", armor);
        }
        void shape(Object meta) throws IOException { source.shape(meta); }
        /** 只有实际写槽及派生回调要求已挂入服务端世界；不能把原型或独立候选当现场。 */
        void live(Object meta) throws IOException {
            source.shape(meta);
            if (meta == source.prototype) throw gap("改装台写操作不能消费原型");
            source.carrier.live(meta, GregTechModificationTableProfile.NATIVE_ID, METADATA, false, "改装台");
        }
        boolean allowed(ItemStack item) throws IOException { return item == null || source.allowed(item) && Boolean.TRUE.equals(call(valid, null, item)); }
        /** 用正常独立构造与同一回调核对完整物品；无世界载体、GUI或玩家退还动作。 */
        void preflightItem(ItemStack item) throws IOException {
            if (!allowed(item)) throw gap("改装台仅接受正常GUI域内的单件MechArmorBase");
            Object scratch;
            try { scratch = constructor.newInstance(GregTechModificationTableProfile.MACHINE); }
            catch (ReflectiveOperationException invalid) { throw gap("改装台正常独立构造失败：" + ForgeGregTechMachines.cause(invalid)); }
            source.layout(scratch); update(scratch, item); verify(scratch, item);
        }
        private void update(Object meta, ItemStack item) throws IOException {
            call(setter, source.handler(meta, source.armorHandler, 3), 0, item == null ? null : item.copy());
            call(changed, meta, item == null ? null : item.copy(), false, false, false);
        }
        private void verify(Object meta, ItemStack expected) throws IOException {
            source.layout(meta);
            ItemStack[] backing = (ItemStack[]) read(source.inventory, meta);
            if (!ItemStack.areItemStacksEqual(expected, source.current(meta)) || !ItemStack.areItemStacksEqual(expected, backing[0])) throw gap("改装台正常回调未保持完整装甲与库存镜像");
        }
        void refresh(Object meta) throws IOException {
            live(meta);
            ItemStack current = source.current(meta); ItemStack expected = current == null ? null : current.copy();
            preflightItem(expected); live(meta);
            call(changed, meta, expected == null ? null : expected.copy(), false, false, false); verify(meta, expected);
        }
        void set(Object meta, ItemStack item) throws IOException {
            live(meta);
            ItemStack expected = item == null ? null : item.copy(); preflightItem(expected);
            ItemStack current = source.current(meta); ItemStack previous = current == null ? null : current.copy();
            live(meta);
            try { update(meta, expected); verify(meta, expected); }
            catch (IOException | RuntimeException failure) {
                try { update(meta, previous); verify(meta, previous); }
                catch (IOException | RuntimeException rollback) { failure.addSuppressed(rollback); }
                throw failure;
            }
            source.carrier.live(meta, GregTechModificationTableProfile.NATIVE_ID, METADATA, false, "改装台").markDirty();
        }
    }
    private static String itemSummary(ItemStack item) {
        return item == null ? "empty" : item.getItem() + " count=" + item.stackSize + " tag=" + item.writeToNBT(new NBTTagCompound());
    }
    private static Field handlerField(Class<?> type, String name, Class<?> handler) throws ReflectiveOperationException, IOException {
        Field field = type.getDeclaredField(name); int flags = field.getModifiers();
        if (field.getType() != handler || Modifier.isStatic(flags) || Modifier.isFinal(flags) || Modifier.isPublic(flags)
            || Modifier.isPrivate(flags) || Modifier.isProtected(flags)) throw gap("改装台包可见handler字段ABI变化：" + name);
        field.setAccessible(true); return field;
    }
    static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
