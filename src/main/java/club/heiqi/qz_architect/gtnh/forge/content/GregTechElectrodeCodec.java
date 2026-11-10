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
import net.minecraftforge.fluids.FluidStack;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechElectrodeProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeInventoryCodec;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 原生265电极舱：最小外观来源、完整库存布局与正常操作分别固定。 */
final class GregTechElectrodeCodec {
    static final String TYPE = "kubatech.tileentity.gregtech.hatch.MTEHatchElectrode";
    static final String INPUT = GregTechMetaInputBusBinding.TYPE, HATCH = "gregtech.api.metatileentity.implementations.MTEHatch",
        TANK = "gregtech.api.metatileentity.implementations.MTEBasicTank", TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock",
        COMMON = GregTechMetaFacts.COMMON, META = GregTechMetaFacts.META;
    private static final String LOADER = "kubatech.loaders.ArcFurnaceLoader", ELECTRODE = "kubatech.loaders.item.arcfurnace.ElectrodeItem";
    private GregTechElectrodeCodec() {}
    static final class SourceFacts {
        final Object prototype; final Class<?> type; final GregTechMetaFacts.Registry registry;
        final Field tier; final Method baseType; final int metadata;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; type = prototype.getClass();
            registry = GregTechMetaFacts.registry(prototype, TYPE, GregTechElectrodeProfile.NATIVE_ID, GregTechElectrodeProfile.CANONICAL, "电极舱");
            if (type.getSuperclass() != nativeClass(INPUT)) throw gap("电极舱直接父类变化");
            tier = field(type, "mTier", TIERED, byte.class);
            if (!Modifier.isFinal(tier.getModifiers())) throw gap("电极舱等级不是固定来源事实");
            baseType = method(type, "getTileEntityBaseType", TIERED, byte.class);
            metadata = ((Byte) call(baseType, prototype)).intValue(); identity(prototype);
        }
        void identity(Object value) throws IOException {
            if (value == null || value.getClass() != type || ((Byte) read(tier, value)).intValue() != GregTechElectrodeProfile.TIER
                || ((Byte) call(baseType, value)).intValue() != metadata || !registry.canonical.equals(call(registry.name, value)))
                throw gap("电极舱精确身份、等级或底座变化");
        }
        void definition(ForgeGregTechMachines.Definition definition) throws IOException {
            registry.published("电极舱"); identity(prototype);
            if (definition == null || definition.prototype() != prototype || definition.pipe || definition.id != registry.id
                || definition.baseType != metadata || definition.circuitSlot != -1 || !registry.canonical.equals(definition.nativeCanonical))
                throw gap("电极舱来源与固定用途不符");
        }
    }
    /** 逻辑槽始终为1；原型backing1与运行backing37分别检查，隐藏资源不会被单槽视图吞掉。 */
    static final class InventoryFacts {
        final SourceFacts source; final Field backing, electrodeField; final Item electrode;
        final Method real, size, get, circuit, select; final int prototypeSlots, runtimeSlots;
        InventoryFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source; Class<?> type = source.type;
            backing = field(type, "mInventory", COMMON, ItemStack[].class);
            real = method(type, "getRealInventory", COMMON, ItemStack[].class);
            size = GregTechInventoryAbi.size(type, TYPE); get = GregTechInventoryAbi.get(type, COMMON);
            circuit = method(type, "getCircuitSlot", TYPE, int.class); select = method(type, "allowSelectCircuit", TYPE, boolean.class);
            Method slots = staticMethod(type, "getSlots", HATCH, int.class, int.class);
            // 与已核父构造的getSlots(tier)+1一致；精确版本公式为(tier+1)^2。
            prototypeSlots = 1; runtimeSlots = Math.addExact((Integer) call(slots, null, GregTechElectrodeProfile.TIER), 1);
            if (runtimeSlots != 37) throw gap("电极舱运行backing公式变化");
            electrodeField = staticField(nativeClass(LOADER), "ARC_FURNACE_ELECTRODE", LOADER, nativeClass(ELECTRODE));
            if (!Modifier.isFinal(electrodeField.getModifiers())) throw gap("电极舱原电极引用不是固定资料");
            Object item = read(electrodeField, null);
            if (!(item instanceof Item) || item.getClass() != nativeClass(ELECTRODE)) throw gap("电极舱原电极物品缺席");
            electrode = (Item) item; layout(source.prototype);
        }
        void itemIdentity() throws IOException {
            if (read(electrodeField, null) != electrode || new ItemStack(electrode).getMaxStackSize() != 1) throw gap("电极舱原电极身份或物品数量上限变化");
        }
        boolean itemAllowed(ItemStack item) throws IOException {
            itemIdentity(); return item == null || item.getItem() == electrode && item.stackSize > 0 && item.stackSize <= item.getMaxStackSize();
        }
        ItemStack[] layout(Object value) throws IOException {
            source.identity(value); itemIdentity();
            if (!(value instanceof IInventory)) throw gap("电极舱缺少真实库存接口");
            Object raw = read(backing, value);
            if (!(raw instanceof ItemStack[]) || ((ItemStack[]) raw).length != (value == source.prototype ? prototypeSlots : runtimeSlots)
                || call(real, value) != raw || !Integer.valueOf(1).equals(call(size, value))
                || !Integer.valueOf(-1).equals(call(circuit, value)) || !Boolean.FALSE.equals(call(select, value))) throw gap("电极舱公开单槽与backing布局不符");
            ItemStack[] items = (ItemStack[]) raw;
            for (int slot = 1; slot < items.length; slot++) if (items[slot] != null) throw gap("电极舱隐藏尾槽含未知资源：" + slot);
            if (call(get, value, 0) != items[0] || !itemAllowed(items[0])) throw gap("电极舱真实槽含非原电极或非法数量");
            return items;
        }
        void target(SemanticValue state) throws IOException {
            SemanticValue target = SemanticFields.get(state, "inventory");
            String invalid = GregTechElectrodeProfile.inventoryProblem(target); if (!invalid.isEmpty()) throw gap(invalid);
            if (target == null) return;
            for (SemanticValue entry : SemanticFields.get(target, "items").list())
                if (!itemAllowed(ForgeInventoryCodec.stack(SemanticFields.get(entry, "item")))) throw gap("电极舱目标库存不属于原生电极物品域");
        }
        void source(NBTTagCompound raw, int slots) throws IOException {
            if (slots != GregTechElectrodeProfile.SLOTS) throw gap("电极舱来源必须保持唯一逻辑槽");
            sourceResources(raw);
            if (!raw.hasKey("Inventory")) return;
            if (!raw.hasKey("Inventory", 9)) throw gap("电极舱来源Inventory须为list");
            NBTTagList list = (NBTTagList) raw.getTag("Inventory");
            if (list.tagCount() > 1 || list.tagCount() != 0 && list.func_150303_d() != 10) throw gap("电极舱来源含隐藏、重复或非compound库存");
            for (int at = 0; at < list.tagCount(); at++) {
                NBTTagCompound entry = list.getCompoundTagAt(at);
                if (!entry.hasKey("IntSlot", 3) || entry.getInteger("IntSlot") != 0) throw gap("电极舱来源隐藏库存没有所属资源能力");
                ItemStack item = ItemStack.loadItemStackFromNBT(entry);
                if (item == null || !itemAllowed(item)) throw gap("电极舱来源真实槽不属于正常电极域");
            }
            // 不改写Inventory；Host保留完整物品数量、metadata和损耗NBT，并独占材料与回执。
        }
    }
    static final class OperationFacts {
        final InventoryFacts inventory; final SourceFacts source; final GregTechMetaFacts.Carrier carrier;
        final Method setter, valid, limit, slotLimit, stackLimit, capacity, euCapacity, steamCapacity, energy, steam;
        final Field fluid; final Method[] disabled;
        OperationFacts(InventoryFacts inventory) throws ReflectiveOperationException, IOException {
            this.inventory = inventory; source = inventory.source; Class<?> type = source.type;
            carrier = GregTechMetaFacts.carrier(type);
            setter = GregTechInventoryAbi.set(type, META);
            valid = mapped(type, "isItemValidForSlot", "func_94041_b", TYPE, boolean.class, int.class, ItemStack.class);
            limit = mapped(type, "getInventoryStackLimit", "func_70297_j_", COMMON, int.class);
            slotLimit = method(type, "getSlotLimit", GregTechMetaFacts.MTE, int.class, int.class);
            stackLimit = method(type, "getStackSizeLimit", GregTechMetaFacts.MTE, int.class, int.class, ItemStack.class);
            // 原setter经Meta调用本叶onContentsChanged；不读取破坏性的hasJustBeenUpdated。
            method(type, "onContentsChanged", TYPE, void.class, int.class);
            method(type, "saveNBTData", INPUT, void.class, NBTTagCompound.class);
            method(type, "loadNBTData", INPUT, void.class, NBTTagCompound.class);
            // 仅核声明。正常物品放置读取owner偏好；完整恢复无world时不执行此回调。
            method(type, "initDefaultModes", INPUT, void.class, NBTTagCompound.class);
            method(type, "onRemoval", COMMON, void.class); method(type, "onBlockDestroyed", META, void.class);
            fluid = field(type, "mFluid", TANK, FluidStack.class);
            capacity = method(type, "getCapacity", COMMON, int.class);
            euCapacity = method(type, "maxEUStore", META, long.class); steamCapacity = method(type, "maxSteamStore", META, long.class);
            energy = method(type, "getEUVar", META, long.class); steam = method(type, "getSteamVar", META, long.class);
            disabled = new Method[] {method(type, "canTankBeFilled", HATCH, boolean.class), method(type, "canTankBeEmptied", HATCH, boolean.class),
                method(type, "doesFillContainers", HATCH, boolean.class), method(type, "doesEmptyContainers", HATCH, boolean.class),
                method(type, "isEnetInput", META, boolean.class), method(type, "isEnetOutput", META, boolean.class)};
            Method create = method(type, "newMetaEntity", TYPE, nativeClass(META), nativeClass(GregTechMetaFacts.TILE));
            Object fresh = call(create, source.prototype, (Object) null);
            if (fresh == null || fresh == source.prototype || fresh.getClass() != type) throw gap("电极舱正常工厂没有返回精确新本体");
            if (inventory.layout(fresh)[0] != null) throw gap("电极舱正常新机真实槽不为空");
            resourceShape(fresh); shape(source.prototype, true);
        }
        void resourceShape(Object value) throws IOException {
            if (read(fluid, value) != null || !Integer.valueOf(0).equals(call(capacity, value))
                || !Long.valueOf(0).equals(call(euCapacity, value)) || !Long.valueOf(0).equals(call(steamCapacity, value))) throw gap("电极舱原生零流体、能源或蒸汽容量变化");
            for (Method mode : disabled) if (!Boolean.FALSE.equals(call(mode, value))) throw gap("电极舱原生资源开关变化：" + mode.getName());
        }
        ItemStack[] shape(Object value, boolean detached) throws IOException {
            source.registry.published("电极舱"); ItemStack[] items = inventory.layout(value);
            carrier.live(value, source.registry.id, source.metadata, detached, "电极舱"); resourceShape(value);
            if (!Long.valueOf(0).equals(call(energy, value)) || !Long.valueOf(0).equals(call(steam, value))) throw gap("电极舱现场含无所属能源或蒸汽余额");
            if (!Integer.valueOf(64).equals(call(limit, value)) || !Integer.valueOf(64).equals(call(slotLimit, value, 0))) throw gap("电极舱普通库存数量上限变化");
            return items;
        }
        ItemStack[] current(ForgeGregTechMachines.Definition definition, Object value, TileEntity tile) throws IOException {
            source.definition(definition); ItemStack[] items = shape(value, false);
            if (carrier.live(value, source.registry.id, source.metadata, false, "电极舱") != tile) throw gap("电极舱库存载体不是目标TE");
            return items;
        }
        int limit(Object value, ItemStack item) throws IOException {
            int nativeLimit = (Integer) call(stackLimit, value, 0, item == null ? null : item.copy());
            return Math.min((Integer) call(limit, value), Math.min(nativeLimit, item == null ? 64 : item.getMaxStackSize()));
        }
        boolean accepts(Object value, ItemStack item) throws IOException {
            return inventory.itemAllowed(item) && (item == null || item.stackSize <= limit(value, item)
                && Boolean.TRUE.equals(call(valid, value, 0, item.copy())));
        }
    }
    static void sourceResources(NBTTagCompound raw) throws IOException {
        GregTechMetaFacts.zeroSteamNoFluid(raw, "电极舱");
        if (raw.hasKey("mStoredEnergy") && (!raw.hasKey("mStoredEnergy", 4) || raw.getLong("mStoredEnergy") != 0)) throw gap("电极舱来源能源须为LONG0");
    }
    static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
