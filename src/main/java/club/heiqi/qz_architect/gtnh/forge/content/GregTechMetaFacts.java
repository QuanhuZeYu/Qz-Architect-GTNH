package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;

/** 原生MTE共同事实：注册身份与载体；各族只保留自己的字段与GUI差异。 */
final class GregTechMetaFacts {
    static final String COMMON = "gregtech.api.metatileentity.CommonMetaTileEntity",
        META = "gregtech.api.metatileentity.MetaTileEntity", BASE = "gregtech.api.metatileentity.BaseMetaTileEntity",
        TILE = "gregtech.api.interfaces.tileentity.IGregTechTileEntity",
        MTE = "gregtech.api.interfaces.metatileentity.IMetaTileEntity", GT = "gregtech.api.GregTechAPI";
    private GregTechMetaFacts() {}

    /** 固定注册代次：原型在GregTechAPI表中的已知位置与命名目录。 */
    static final class Registry {
        final Field field; final Object[] table; final Object prototype; final Method name; final int id; final String canonical;
        private Registry(Field field, Object[] table, Object prototype, Method name, int id, String canonical) {
            this.field = field; this.table = table; this.prototype = prototype; this.name = name; this.id = id; this.canonical = canonical;
        }
        void published(String label) throws IOException {
            if (read(field, null) != table || id < 0 || id >= table.length || table[id] != prototype) throw gap(label + "固定注册代次变化");
            if (!canonical.equals(call(name, prototype))) throw gap(label + "命名目录变化");
        }
    }
    static Registry registry(Object prototype, String nativeType, int nativeId, String canonical, String label)
        throws ReflectiveOperationException, IOException {
        Class<?> type = prototype.getClass();
        if (type != nativeClass(nativeType)) throw gap(label + "来源classSpace不符");
        Field registry = staticField(nativeClass(GT), "METATILEENTITIES", GT, nativeClass("[Lgregtech.api.interfaces.metatileentity.IMetaTileEntity;"));
        Object[] table = (Object[]) read(registry, null);
        if (table == null) throw gap(label + "注册表尚未发布");
        return registry(prototype, registry, table, nativeId, canonical, label);
    }

    /** 能源族沿原型classSpace核精确数组类型；此入口保持原static规则，不额外要求final。 */
    static Registry energyRegistry(Object prototype, Object[] table, int id, String canonical)
        throws ReflectiveOperationException, IOException {
        ClassLoader loader = prototype.getClass().getClassLoader(); Class<?> api = nativeClass(GT, loader);
        Field registry = staticField(api, "METATILEENTITIES", GT, nativeClass("[Lgregtech.api.interfaces.metatileentity.IMetaTileEntity;", loader));
        return registry(prototype, registry, table, id, canonical, "EU");
    }
    /** 模式族保留owner类身份与static final检查；数组成员仍按原ABI核名称。 */
    static Registry energyModeRegistry(Object prototype, Object[] table, int id, String canonical)
        throws ReflectiveOperationException, IOException {
        Class<?> api = nativeClass(GT, prototype.getClass().getClassLoader()); Field registry = api.getField("METATILEENTITIES");
        if (registry.getDeclaringClass() != api || !Modifier.isStatic(registry.getModifiers()) || !Modifier.isFinal(registry.getModifiers())
            || !registry.getType().isArray() || !registry.getType().getComponentType().getName().equals(MTE)) throw gap("能源模式原生注册表ABI不符");
        return registry(prototype, registry, table, id, canonical, "能源模式");
    }
    private static Registry registry(Object prototype, Field field, Object[] table, int id, String canonical, String label)
        throws ReflectiveOperationException, IOException {
        Method name = method(prototype.getClass(), "getMetaName", COMMON, String.class);
        if (table == null || read(field, null) != table || id < 0 || id >= table.length || table[id] != prototype
            || !canonical.equals(call(name, prototype))) throw gap(label + "固定原型或注册引用不符");
        return new Registry(field, table, prototype, name, id, canonical);
    }

    /** MTE↔BaseMetaTileEntity 双向引用与mID；现场存活只在所属边界执行。 */
    static final class Carrier {
        final Class<?> carrierType; final Method base, meta, id;
        private Carrier(Class<?> carrierType, Method base, Method meta, Method id) {
            this.carrierType = carrierType; this.base = base; this.meta = meta; this.id = id;
        }
        Object tile(Object value) throws IOException { return call(base, value); }
        boolean identity(Object value, Object linked, int nativeId) throws IOException {
            return linked != null && linked.getClass() == carrierType && linked instanceof TileEntity
                && call(meta, linked) == value && ((Number) call(id, linked)).intValue() == nativeId;
        }
        /** 现场或原型载体：world为空只允许原型；本地存活、座标与metadata由同一处核对。 */
        TileEntity present(Object value, int nativeId, int metadata, boolean detached, String label) throws IOException {
            Object linked = call(base, value);
            if (!identity(value, linked, nativeId)) throw gap(label + "载体身份变化");
            TileEntity tile = (TileEntity) linked; World world = tile.getWorldObj();
            if (world == null) { if (!detached) throw gap(label + "现场缺少世界"); }
            else if (tile.isInvalid() || world.getTileEntity(tile.xCoord, tile.yCoord, tile.zCoord) != tile
                || world.getBlockMetadata(tile.xCoord, tile.yCoord, tile.zCoord) != metadata) throw gap(label + "现场或metadata变化");
            return tile;
        }
        /** 写操作在同一真实现场核对后，再要求服务端权限；来源只读可消费present。 */
        TileEntity live(Object value, int nativeId, int metadata, boolean detached, String label) throws IOException {
            TileEntity tile = present(value, nativeId, metadata, detached, label);
            if (tile.getWorldObj() != null && tile.getWorldObj().isRemote) throw gap(label + "现场或metadata变化");
            return tile;
        }
    }
    static Carrier carrier(Class<?> type) throws ReflectiveOperationException, IOException {
        Class<?> tile = nativeClass(TILE), carrier = nativeClass(BASE), mte = nativeClass(MTE);
        Method base = method(type, "getBaseMetaTileEntity", META, tile);
        Method meta = method(carrier, "getMetaTileEntity", BASE, mte);
        Method id = method(carrier, "getMetaTileID", BASE, int.class);
        return new Carrier(carrier, base, meta, id);
    }
    /** 正常操作独立固定原注册成品；来源捕获不依赖这些方法。 */
    static final class RegisteredProduct {
        private final Registry registry; private final Method stack, baseType;
        private final String name; private final int itemId;
        final Item item; final int metadata;
        RegisteredProduct(Registry registry, String baseTypeOwner, String label) throws ReflectiveOperationException, IOException {
            this.registry = registry; Class<?> type = registry.prototype.getClass();
            stack = method(type, "getStackForm", META, ItemStack.class, long.class);
            baseType = method(type, "getTileEntityBaseType", baseTypeOwner, byte.class);
            ItemStack product = (ItemStack) call(stack, registry.prototype, 1L);
            if (product == null || product.stackSize != 1 || product.getItemDamage() != registry.id || product.hasTagCompound()
                || product.getItem() == null || product.getItem().getClass() != nativeClass("gregtech.common.blocks.ItemMachines"))
                throw gap(label + "缺少原注册成品");
            item = product.getItem(); name = (String) Item.itemRegistry.getNameForObject(item);
            itemId = Item.getIdFromItem(item);
            metadata = ((Byte) call(baseType, registry.prototype)).intValue();
        }
        void shape(Object value, Method limit, Carrier carrier, boolean detached, String label) throws IOException {
            if (name == null || Item.itemRegistry.getObject(name) != item || Item.getItemById(itemId) != item
                || ((Byte) call(baseType, value)).intValue() != metadata || ((Integer) call(limit, value)).intValue() != 1)
                throw gap(label + "成品注册、metadata或单件上限变化");
            carrier.live(value, registry.id, metadata, detached, label);
            ItemStack product = (ItemStack) call(stack, value, 1L);
            if (product == null || product.getItem() != item || product.stackSize != 1
                || product.getItemDamage() != registry.id || product.hasTagCompound()) throw gap(label + "原成品身份变化");
        }
    }
    /** 叶保留真实布局、槽号与动态准入；共同Access负责完整副本和正常setter前后回证。 */
    interface SingleItemSlots {
        ItemStack[] current() throws IOException;
        void slot(int slot);
        boolean allowed(ItemStack item) throws IOException;
    }
    static ForgeInventoryConstruction.Access singleItemAccess(final SingleItemSlots source, final Method setter, final Object meta, final String label) {
        return new ForgeInventoryConstruction.Access() {
            private ItemStack[] slots() {
                try { return source.current(); }
                catch (IOException unavailable) { throw new IllegalStateException(label + "固定库存事实变化", unavailable); }
            }
            private boolean allowed(ItemStack item) {
                try { return source.allowed(item); }
                catch (IOException unavailable) { throw new IllegalStateException(label + "正常物品准入不可用", unavailable); }
            }
            public int size() { return slots().length; }
            public ItemStack get(int slot) { source.slot(slot); ItemStack item = slots()[slot]; return item == null ? null : item.copy(); }
            public boolean accepts(int slot, ItemStack item) { source.slot(slot); ItemStack before = slots()[slot]; return ItemStack.areItemStacksEqual(before, item) || allowed(item); }
            public int limit(int slot, ItemStack item) { source.slot(slot); slots(); return 1; }
            public void set(int slot, ItemStack item) {
                source.slot(slot); ItemStack before = slots()[slot];
                if (ItemStack.areItemStacksEqual(before, item)) return;
                ItemStack expected = item == null ? null : item.copy();
                if (!allowed(expected)) throw new IllegalArgumentException(label + "仅接受正常GUI物品域的单件实物");
                slots();
                try { call(setter, meta, slot, expected == null ? null : expected.copy()); }
                catch (IOException unavailable) { throw new IllegalStateException(label + "原库存setter失败", unavailable); }
                if (!ItemStack.areItemStacksEqual(expected, slots()[slot])) throw new IllegalStateException(label + "原库存setter完整物品读回不符");
            }
        };
    }
    /** 来源与独立构造的正常操作共用零槽布局事实；注册身份、载体存活、玩家权限与电气资格仍由所属边界核对。 */
    static final class ZeroSlotTiered {
        private static final String TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock";
        private final Field tier, inventory; private final Method size, real, baseType; final int level, metadata;
        ZeroSlotTiered(Object prototype) throws ReflectiveOperationException, IOException { this(prototype, COMMON); }
        ZeroSlotTiered(Object prototype, String sizeOwner) throws ReflectiveOperationException, IOException {
            Class<?> type = prototype.getClass();
            tier = field(type, "mTier", TIERED, byte.class);
            inventory = field(type, "mInventory", COMMON, ItemStack[].class);
            size = GregTechInventoryAbi.size(type, sizeOwner);
            real = method(type, "getRealInventory", COMMON, ItemStack[].class);
            baseType = method(type, "getTileEntityBaseType", TIERED, byte.class);
            level = ((Byte) read(tier, prototype)).intValue(); metadata = ((Byte) call(baseType, prototype)).intValue();
        }
        interface Current { void require() throws IOException; }
        /** 空inventory仍通过配对Access读回；零槽没有有效slot，slot 0同样越界。 */
        ForgeInventoryConstruction.Access access(final Current current, final String label) throws IOException {
            current.require();
            return new ForgeInventoryConstruction.Access() {
                private void present() {
                    try { current.require(); }
                    catch (IOException unavailable) { throw new IllegalStateException(label + "零槽库存事实变化", unavailable); }
                }
                private IndexOutOfBoundsException absent() { present(); return new IndexOutOfBoundsException(label + "没有本地物品槽"); }
                public int size() { present(); return 0; }
                public ItemStack get(int slot) { throw absent(); }
                public void set(int slot, ItemStack item) { throw absent(); }
                public boolean accepts(int slot, ItemStack item) { present(); return false; }
                public int limit(int slot, ItemStack item) { present(); return 0; }
            };
        }
        // 只认零槽布局与无CIRCUIT；精确id、canonical与固定用途仍由叶判定。
        boolean matchesDefinition(int baseType, int circuitSlot) { return baseType == metadata && circuitSlot == -1; }
        void shape(Object meta, int expectedTier, String label) throws IOException {
            if (!(meta instanceof IInventory) || ((Byte) read(tier, meta)).intValue() != expectedTier
                || ((Byte) call(baseType, meta)).intValue() != metadata || !Integer.valueOf(0).equals(call(size, meta)))
                throw gap(label + "等级或零槽布局变化");
            Object items = read(inventory, meta);
            if (!(items instanceof ItemStack[]) || ((ItemStack[]) items).length != 0 || call(real, meta) != items)
                throw gap(label + "零槽backing变化");
        }
    }
    /** 仅检查原始零槽库存；调用位置由各叶原有入口负责，资源移除资格不会因此扩大。 */
    static void emptyInventory(NBTTagCompound raw, String invalidType, String nonempty) throws IOException {
        if (raw.hasKey("Inventory")) {
            if (!raw.hasKey("Inventory", 9)) throw gap(invalidType);
            if (((NBTTagList) raw.getTag("Inventory")).tagCount() != 0) throw gap(nonempty);
        }
    }
    /** 完整原始EU余额（含合法raw overcap）由EnergyStore承担；这里只约束零蒸汽与无流体身份。 */
    static void zeroSteamNoFluid(NBTTagCompound raw, String label) throws IOException {
        if (raw.hasKey("mStoredSteam") && (!raw.hasKey("mStoredSteam", 4) || raw.getLong("mStoredSteam") != 0))
            throw gap(label + "来源含未承担的蒸汽");
        if (raw.hasKey("mFluid") || raw.hasKey("mFluidOut")) throw gap(label + "来源含未承担的流体身份");
    }
    static ForgeBlockContent.HostEncodingGap gap(String detail) { return new ForgeBlockContent.HostEncodingGap(detail); }
}
