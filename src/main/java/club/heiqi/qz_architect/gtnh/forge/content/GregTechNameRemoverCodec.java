package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.fluids.FluidStack;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechNameRemoverProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 非电资格与来源布局独立于正常库存操作ABI；不创建能源或流体Store。 */
final class GregTechNameRemoverCodec {
    static final String TYPE = "gregtech.common.tileentities.machines.basic.MTENameRemover",
        BASIC = "gregtech.api.metatileentity.implementations.MTEBasicMachine",
        TANK = "gregtech.api.metatileentity.implementations.MTEBasicTank",
        TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock",
        COMMON = GregTechMetaFacts.COMMON, META = GregTechMetaFacts.META, MTE = GregTechMetaFacts.MTE;
    private GregTechNameRemoverCodec() {}
    static final class SourceFacts {
        final Object prototype; final Class<?> type;
        final GregTechMetaFacts.Registry registry; final GregTechMetaFacts.Carrier carrier;
        final Field tier, inventory, inputs;
        final Method name, size, real, electric, steam, capacity, select, circuit, input, output, special, display, valid, baseType;
        final Method[] zeroEnergy;
        final int level, metadata;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; type = prototype.getClass();
            registry = GregTechMetaFacts.registry(prototype, TYPE, GregTechNameRemoverProfile.NATIVE_ID, GregTechNameRemoverProfile.MACHINE, "NameRemover");
            carrier = GregTechMetaFacts.carrier(type);
            tier = field(type, "mTier", TIERED, byte.class); inventory = field(type, "mInventory", COMMON, ItemStack[].class);
            inputs = field(type, "mInputSlotCount", BASIC, int.class);
            name = method(type, "getMetaName", COMMON, String.class);
            size = GregTechInventoryAbi.size(type, COMMON); real = method(type, "getRealInventory", COMMON, ItemStack[].class);
            electric = method(type, "isElectric", TYPE, boolean.class); steam = method(type, "isSteampowered", META, boolean.class);
            zeroEnergy = new Method[] {method(type, "maxEUStore", TYPE, long.class), method(type, "getMinimumStoredEU", TYPE, long.class),
                method(type, "maxAmperesIn", TYPE, long.class), method(type, "maxAmperesOut", TYPE, long.class), method(type, "maxSteamStore", META, long.class)};
            capacity = method(type, "getCapacity", COMMON, int.class);
            select = method(type, "allowSelectCircuit", BASIC, boolean.class); circuit = method(type, "getCircuitSlot", BASIC, int.class);
            input = method(type, "getInputSlot", BASIC, int.class); output = method(type, "getOutputSlot", BASIC, int.class);
            special = method(type, "getSpecialSlotIndex", BASIC, int.class); display = method(type, "getStackDisplaySlot", TANK, int.class);
            valid = method(type, "isValidSlot", BASIC, boolean.class, int.class);
            baseType = method(type, "getTileEntityBaseType", TIERED, byte.class);
            level = ((Byte) read(tier, prototype)).intValue(); metadata = ((Byte) call(baseType, prototype)).intValue(); shape(prototype);
        }
        void definition(ForgeGregTechMachines.Definition definition) throws IOException {
            registry.published("NameRemover");
            if (definition == null || definition.prototype() != prototype || definition.id != GregTechNameRemoverProfile.NATIVE_ID || definition.pipe
                || definition.baseType != metadata || definition.circuitSlot != -1 || !GregTechNameRemoverProfile.MACHINE.equals(definition.nativeCanonical)) throw gap("NameRemover固定用途或无ghost资格变化");
        }
        ItemStack[] shape(Object meta) throws IOException {
            registry.published("NameRemover");
            if (meta == null || meta.getClass() != type || !(meta instanceof IInventory) || !GregTechNameRemoverProfile.MACHINE.equals(call(name, meta))
                || ((Byte) read(tier, meta)).intValue() != level || ((Byte) call(baseType, meta)).intValue() != metadata || !Integer.valueOf(9).equals(call(size, meta)) || !Integer.valueOf(2).equals(read(inputs, meta))) throw gap("NameRemover精确身份、等级或九槽布局变化");
            Object items = read(inventory, meta);
            if (!(items instanceof ItemStack[]) || ((ItemStack[]) items).length != 9 || call(real, meta) != items) throw gap("NameRemover普通库存不再对应九槽backing");
            if (!Boolean.FALSE.equals(call(electric, meta)) || !Boolean.FALSE.equals(call(steam, meta)) || !Integer.valueOf(0).equals(call(capacity, meta))) throw gap("NameRemover非电非流体资格变化");
            for (Method method : zeroEnergy) if (!Long.valueOf(0).equals(call(method, meta))) throw gap("NameRemover零能源资格变化：" + method.getName());
            if (!Boolean.FALSE.equals(call(select, meta)) || !Integer.valueOf(4).equals(call(circuit, meta)) || !Integer.valueOf(5).equals(call(input, meta))
                || !Integer.valueOf(7).equals(call(output, meta)) || !Integer.valueOf(3).equals(call(special, meta)) || !Integer.valueOf(2).equals(call(display, meta))) throw gap("NameRemover普通输入、输出或电路选择布局变化");
            for (int slot = 0; slot < 9; slot++) if (!Boolean.valueOf(GregTechNameRemoverProfile.physicalSlot(slot)).equals(call(valid, meta, slot))) throw gap("NameRemover原生有效槽变化");
            // 创造恢复在写世界前以离线载体读回来源；真实写操作仍由OperationFacts核live。
            carrier.present(meta, registry.id, metadata, true, "NameRemover"); return (ItemStack[]) items;
        }
        void resources(NBTTagCompound raw) throws IOException {
            registry.published("NameRemover");
            for (String key : new String[] {"mStoredEnergy", "mStoredSteam"}) if (raw.hasKey(key) && (!raw.hasKey(key, 4) || raw.getLong(key) != 0)) throw gap("NameRemover来源含未承担的能源：" + key);
            if (raw.hasKey("mFluid") || raw.hasKey("mFluidOut")) throw gap("NameRemover来源含未承担的流体身份");
        }
        void source(NBTTagCompound raw, int slots) throws IOException {
            resources(raw); if (slots != 9) throw gap("NameRemover来源须保留九槽原下标");
            if (raw.hasKey("Inventory") && !raw.hasKey("Inventory", 9)) throw gap("NameRemover来源Inventory不是列表");
            NBTTagList items = raw.hasKey("Inventory", 9) ? (NBTTagList) raw.getTag("Inventory") : new NBTTagList();
            if (items.tagCount() > 0 && items.func_150303_d() != 10) throw gap("NameRemover来源库存含非compound项");
            boolean[] seen = new boolean[9];
            for (int i = 0; i < items.tagCount(); i++) {
                NBTTagCompound item = items.getCompoundTagAt(i);
                if (!item.hasKey("IntSlot", 3)) throw gap("NameRemover来源缺少INT槽号");
                int slot = item.getInteger("IntSlot");
                if (slot < 0 || slot >= 9 || seen[slot] || !GregTechNameRemoverProfile.physicalSlot(slot)) throw gap("NameRemover来源槽号重复、越界或保留位含真物");
                seen[slot] = true;
            }
        }
    }
    static final class OperationFacts {
        final SourceFacts source; final Method baseType, getter, setter, accepts, stackLimit, slotLimit, inventoryLimit, eu, steam, drain;
        final Field fluid; final int metadata; final Item product; final String productName; final int productId;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source; Class<?> type = source.type;
            baseType = source.baseType;
            getter = GregTechInventoryAbi.get(type, COMMON);
            // Meta覆写Common的setter；allowSelectCircuit=false使raw6始终写普通实物，不进入ghost分支。
            setter = GregTechInventoryAbi.set(type, META);
            accepts = mapped(type, "isItemValidForSlot", "func_94041_b", COMMON, boolean.class, int.class, ItemStack.class);
            stackLimit = method(type, "getStackSizeLimit", MTE, int.class, int.class, ItemStack.class);
            slotLimit = method(type, "getSlotLimit", MTE, int.class, int.class);
            inventoryLimit = mapped(type, "getInventoryStackLimit", "func_70297_j_", COMMON, int.class);
            method(type, "onContentsChanged", META, void.class, int.class);
            eu = method(type, "getEUVar", META, long.class); steam = method(type, "getSteamVar", META, long.class);
            fluid = field(type, "mFluid", TANK, FluidStack.class); drain = method(type, "getDrainableStack", BASIC, FluidStack.class);
            metadata = source.metadata;
            ItemStack stack = (ItemStack) call(method(type, "getStackForm", META, ItemStack.class, long.class), source.prototype, 1L);
            if (stack == null || stack.stackSize != 1 || stack.getItemDamage() != GregTechNameRemoverProfile.NATIVE_ID || stack.hasTagCompound()
                || stack.getItem() == null || stack.getItem().getClass() != nativeClass("gregtech.common.blocks.ItemMachines")) throw gap("NameRemover空机材料身份变化");
            product = stack.getItem(); productName = (String) Item.itemRegistry.getNameForObject(product); productId = Item.getIdFromItem(product);
            shape(source.prototype);
        }
        void definition(ForgeGregTechMachines.Definition definition) throws IOException {
            source.definition(definition); ItemStack item = definition.stack();
            if (definition.baseType != metadata || item.getItem() != product || item.getItemDamage() != GregTechNameRemoverProfile.NATIVE_ID || item.stackSize != 1 || item.hasTagCompound()) throw gap("NameRemover固定成品材料或metadata变化");
        }
        ItemStack[] shape(Object meta) throws IOException {
            ItemStack[] items = source.shape(meta);
            if (productName == null || Item.itemRegistry.getObject(productName) != product || Item.getItemById(productId) != product || ((Byte) call(baseType, meta)).intValue() != metadata) throw gap("NameRemover物品注册或metadata变化");
            for (int slot = 0; slot < 9; slot++) {
                if (call(getter, meta, slot) != items[slot]) throw gap("NameRemover普通getter不再对应backing");
                if (!GregTechNameRemoverProfile.physicalSlot(slot) && items[slot] != null) throw gap("NameRemover保留位含未解释真物");
            }
            if (!Long.valueOf(0).equals(call(eu, meta)) || !Long.valueOf(0).equals(call(steam, meta)) || read(fluid, meta) != null || call(drain, meta) != null) throw gap("NameRemover现场含未承担的能源或持液身份");
            source.carrier.live(meta, source.registry.id, metadata, meta == source.prototype, "NameRemover"); return items;
        }
        ItemStack[] inventory(ForgeGregTechMachines.Definition definition, Object meta, TileEntity tile) throws IOException {
            definition(definition); ItemStack[] items = shape(meta);
            if (source.carrier.tile(meta) != tile || meta == source.prototype) throw gap("NameRemover库存不属于目标现场载体"); return items;
        }
        boolean accepts(Object meta, int slot, ItemStack item) throws IOException {
            shape(meta); return GregTechNameRemoverProfile.physicalSlot(slot) && item != null && item.stackSize > 0 && Boolean.TRUE.equals(call(accepts, meta, slot, item.copy()));
        }
        int limit(Object meta, int slot, ItemStack item) throws IOException {
            shape(meta); int normal = ((Integer) call(stackLimit, meta, slot, item)).intValue();
            int expected = Math.min(((Integer) call(slotLimit, meta, slot)).intValue(), item == null ? 64 : item.getMaxStackSize());
            if (!Integer.valueOf(64).equals(call(inventoryLimit, meta)) || normal <= 0 || normal != expected || normal > Math.min(64, item == null ? 64 : item.getMaxStackSize())) throw gap("NameRemover普通库存限堆变化"); return normal;
        }
    }
    static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
