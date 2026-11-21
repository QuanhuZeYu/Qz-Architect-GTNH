package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import static club.heiqi.qz_architect.gtnh.content.gregtech.GregTechTurbineHousingProfile.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.material.MaterialDemand;
import club.heiqi.qz_architect.platform.forge.content.ForgeInventoryMaterialItems;
import club.heiqi.qz_architect.platform.forge.content.InventoryCapture;
import club.heiqi.qz_architect.platform.forge.instance.ForgeStoredItems;

/** 只认原生补给仓本地布局；mParent 和 recipeMap 不作为新载体目标。 */
final class GregTechTurbineHousingCodec {
    static final String TYPE = "gtPlusPlus.xmod.gregtech.api.metatileentity.implementations.MTEHatchTurbineProvider";
    static final String ROOT = "gregtech.api.metatileentity.implementations.", BUS = ROOT + "MTEHatchInputBus", HATCH = ROOT + "MTEHatch";
    static final String LABEL = "涡轮补给仓";
    private static final String TIERED = ROOT + "MTETieredMachineBlock";
    private static final String COMMON = GregTechMetaFacts.COMMON;
    private static final String REFRESH = "mRefreshTime", DESCENDING = "mDescending";

    final Object prototype;
    final int metadata;
    final GregTechMetaFacts.Registry registry;
    final GregTechMetaFacts.Carrier carrier;
    private final Class<?> type;
    private final Field tier, backing;
    private final Method size, real, circuit, selectsCircuit, validSlot, save, baseType;
    final Method isTurbine, isItemValid, limit, setter;

    GregTechTurbineHousingCodec(Object prototype) throws ReflectiveOperationException, IOException {
        this.prototype = prototype;
        type = prototype.getClass();
        Class<?> parent = type.getSuperclass();
        for (String owner : new String[] {BUS, HATCH, ROOT + "MTEBasicTank", TIERED, GregTechMetaFacts.META, COMMON}) {
            if (parent != nativeClass(owner, type.getClassLoader())) throw gap("原生父链变化");
            parent = parent.getSuperclass();
        }
        registry = GregTechMetaFacts.registry(prototype, TYPE, NATIVE_ID, MACHINE, LABEL);
        carrier = GregTechMetaFacts.carrier(type);
        tier = field(type, "mTier", TIERED, byte.class);
        backing = field(type, "mInventory", COMMON, ItemStack[].class);
        size = GregTechInventoryAbi.size(type, COMMON);
        real = method(type, "getRealInventory", COMMON, ItemStack[].class);
        circuit = method(type, "getCircuitSlot", BUS, int.class);
        selectsCircuit = method(type, "allowSelectCircuit", TYPE, boolean.class);
        validSlot = method(type, "isValidSlot", BUS, boolean.class, int.class);
        isTurbine = method(type, "isItemStackTurbine", TYPE, boolean.class, ItemStack.class);
        isItemValid = mapped(type, "isItemValidForSlot", "func_94041_b", TYPE, boolean.class, int.class, ItemStack.class);
        limit = mapped(type, "getInventoryStackLimit", "func_70297_j_", COMMON, int.class);
        setter = GregTechInventoryAbi.set(type, GregTechMetaFacts.META);
        save = method(type, "saveNBTData", TYPE, void.class, NBTTagCompound.class);
        method(type, "loadNBTData", TYPE, void.class, NBTTagCompound.class);
        method(type, "initDefaultModes", BUS, void.class, NBTTagCompound.class);
        method(type, "newMetaEntity", TYPE, nativeClass(GregTechMetaFacts.META), nativeClass(GregTechMetaFacts.TILE));
        baseType = method(type, "getTileEntityBaseType", TIERED, byte.class);
        metadata = ((Byte) call(baseType, prototype)).intValue();
        if (!defaults().equals(configuration(prototype, true))) throw gap("原生构造缺省变化");
    }

    void definition(ForgeGregTechMachines.Definition definition) throws IOException {
        registry.published(LABEL);
        if (definition == null || definition.prototype() != prototype || definition.pipe || definition.id != NATIVE_ID
            || definition.baseType != metadata || definition.circuitSlot != -1 || !MACHINE.equals(definition.nativeCanonical))
            throw gap("固定原型、成品或禁用电路身份变化");
    }

    ItemStack[] shape(Object meta, boolean detached) throws IOException {
        ItemStack[] items = layout(meta, detached);
        if (items[REAL_SLOTS] != null) throw gap("禁用电路位被占用");
        return items;
    }

    ItemStack[] layout(Object meta, boolean detached) throws IOException {
        registry.published(LABEL);
        if (meta == null || meta.getClass() != type || !MACHINE.equals(call(registry.name, meta))
            || !Byte.valueOf((byte) TIER).equals(read(tier, meta)) || !Byte.valueOf((byte) metadata).equals(call(baseType, meta))
            || !Integer.valueOf(BACKING_SLOTS).equals(call(size, meta)) || !Integer.valueOf(REAL_SLOTS).equals(call(circuit, meta))
            || !Boolean.FALSE.equals(call(selectsCircuit, meta)) || !Boolean.FALSE.equals(call(validSlot, meta, REAL_SLOTS))
            || !Boolean.TRUE.equals(call(validSlot, meta, REAL_SLOTS - 1))) throw gap("原生等级或 81+1 布局变化");
        carrier.present(meta, NATIVE_ID, metadata, detached, LABEL);
        ItemStack[] items = (ItemStack[]) call(real, meta);
        if (items == null || items != read(backing, meta) || items.length != BACKING_SLOTS) throw gap("真实库存布局变化");
        return items;
    }

    SemanticValue configuration(Object meta, boolean detached) throws IOException {
        shape(meta, detached);
        NBTTagCompound tag = new NBTTagCompound();
        call(save, meta, tag);
        return decode(tag);
    }

    void requireDetached(Object meta, TileEntity tile) throws IOException {
        if (meta == null || meta == prototype || tile == null || tile.getWorldObj() != null || carrier.tile(meta) != tile)
            throw gap("完整恢复候选须属于本次未挂载的新载体");
    }

    boolean permits(Object meta, int slot, ItemStack item, boolean live) throws IOException {
        return slot >= 0 && slot < REAL_SLOTS && item != null && item.stackSize > 0
            && item.stackSize <= max(meta, item) && Boolean.TRUE.equals(call(isTurbine, meta, item))
            && (!live || Boolean.TRUE.equals(call(isItemValid, meta, slot, item)));
    }

    int max(Object meta, ItemStack item) throws IOException { return Math.min((Integer) call(limit, meta), item.getMaxStackSize()); }

    void physicalSource(NBTTagCompound source) throws IOException {
        GregTechMetaFacts.zeroSteamNoFluid(source, LABEL);
        if (source.hasKey("mStoredEnergy") && (!source.hasKey("mStoredEnergy", 4) || source.getLong("mStoredEnergy") != 0))
            throw gap("不接受无所属能源载荷");
        if (!source.hasKey("Inventory")) return;
        if (!source.hasKey("Inventory", 9)) throw gap("Inventory 须为列表");
        NBTTagList inventory = (NBTTagList) source.getTag("Inventory");
        boolean[] seen = new boolean[REAL_SLOTS];
        for (int i = 0; i < inventory.tagCount(); i++) {
            NBTTagCompound entry = inventory.getCompoundTagAt(i);
            int slot = entry.getInteger("IntSlot");
            if (!entry.hasKey("IntSlot", 3) || slot < 0 || slot >= REAL_SLOTS || seen[slot])
                throw gap("原始实物槽越界、重复或占用禁用电路位");
            seen[slot] = true;
            NBTTagCompound item = (NBTTagCompound) entry.copy();
            item.removeTag("IntSlot");
            if (!permits(prototype, slot, restore(InventoryCapture.item(item)), false)) throw gap("原库存含非合法 GT 转子");
        }
    }

    void targetInventory(SemanticValue inventory) throws IOException {
        String problem = inventoryProblem(inventory);
        if (!problem.isEmpty()) throw gap(problem);
        if (inventory == null) return;
        for (SemanticValue entry : SemanticFields.get(inventory, "items").list())
            if (!permits(prototype, SemanticFields.integer(entry, "slot", -1), restore(SemanticFields.get(entry, "item")), false))
                throw gap("目标库存只接受合法 GT 转子");
    }

    private static ItemStack restore(SemanticValue item) throws IOException {
        MaterialDemand.Row row = item == null ? null : ForgeInventoryMaterialItems.resolve(item);
        return row == null ? null : ForgeStoredItems.restore(row);
    }

    static SemanticValue decode(NBTTagCompound tag) throws IOException {
        if (!tag.hasKey(REFRESH, 3) || !safePeriod(tag.getInteger(REFRESH)))
            throw gap("补给周期须为安全的 1 至 1200 tick；零值会使原生 tick 取模失败");
        boolean descending = flag(tag, DESCENDING);
        // 新装时父类可按真实操作者偏好设 disableFilter；叶插入回调只核转子，完全不读该标志。
        flag(tag, "disableFilter");
        if (flag(tag, "disableSort") || !flag(tag, "disableLimited")) throw gap("原生固定的输入总线排序或限堆状态不符");
        return values(tag.getInteger(REFRESH), descending);
    }

    static void encode(SemanticValue values, NBTTagCompound tag) {
        tag.setInteger(REFRESH, SemanticFields.integer(values, "refresh_ticks", DEFAULT_TICKS));
        tag.setBoolean(DESCENDING, SemanticFields.flag(values, "descending"));
        tag.setBoolean("disableSort", false);
        tag.setBoolean("disableFilter", true);
        tag.setBoolean("disableLimited", true);
        tag.setBoolean("migrationCircuitSlot", true);
    }

    private static boolean flag(NBTTagCompound tag, String key) throws IOException {
        if (!tag.hasKey(key, 1) || tag.getByte(key) < 0 || tag.getByte(key) > 1) throw gap(key + " 须为 BOOLEAN BYTE");
        return tag.getBoolean(key);
    }

    static IOException gap(String reason) { return GregTechMetaFacts.gap(LABEL + "：" + reason); }
}
