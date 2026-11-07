package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechChargingProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 来源事实独立于normal能力；真实库存交Host通用IInventory，tick派生字段留给原生重算。 */
final class GregTechChargingCodec {
    private static final String COMMON = GregTechMetaFacts.COMMON, META = GregTechMetaFacts.META,
        TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock",
        BUFFER = GregTechChargingBinding.BUFFER;
    private GregTechChargingCodec() {}

    static final class SourceFacts {
        final Object prototype; final Class<?> type; final int id, tierValue, metadata, slots; final String machine;
        final GregTechMetaFacts.Registry registry; final GregTechMetaFacts.Carrier carrier;
        final Field tier, inventory; final Method name, size, real, baseType;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; type = prototype.getClass();
            name = method(type, "getMetaName", COMMON, String.class); machine = (String) call(name, prototype);
            id = GregTechChargingProfile.nativeId(machine); tierValue = GregTechChargingProfile.tier(id);
            slots = GregTechChargingProfile.slots(id);
            String exact = GregTechChargingProfile.buffer(id) ? BUFFER
                : GregTechChargingProfile.turbo(id) ? GregTechChargingBinding.TURBO : GregTechChargingBinding.CHARGER;
            registry = GregTechMetaFacts.registry(prototype, exact, id, machine, "电池充放设备");
            if (!IInventory.class.isAssignableFrom(type)) throw gap("电池充放设备缺少真实IInventory");
            tier = field(type, "mTier", TIERED, byte.class);
            inventory = field(type, "mInventory", COMMON, ItemStack[].class);
            size = GregTechInventoryAbi.size(type, COMMON);
            real = method(type, "getRealInventory", COMMON, ItemStack[].class);
            baseType = method(type, "getTileEntityBaseType", TIERED, byte.class);
            metadata = tierValue == 0 ? 0 : tierValue <= 4 ? 1 : tierValue <= 8 ? 2 : 3;
            carrier = GregTechMetaFacts.carrier(type); shape(prototype);
        }
        void definition(ForgeGregTechMachines.Definition definition) throws IOException {
            registry.published("电池充放设备");
            if (definition == null || definition.prototype() != prototype || definition.id != id || definition.pipe
                || definition.baseType != metadata || definition.circuitSlot != -1 || !machine.equals(definition.nativeCanonical))
                throw gap("电池充放设备固定用途或成品身份变化");
        }
        void shape(Object meta) throws IOException {
            registry.published("电池充放设备");
            // Charger的.16命名实际4槽；Buffer按固定型号1/4/9/16槽核真实布局。
            if (meta == null || meta.getClass() != type || !machine.equals(call(name, meta))
                || !Integer.valueOf(slots).equals(call(size, meta))
                || ((Byte) read(tier, meta)).intValue() != tierValue || ((Byte) call(baseType, meta)).intValue() != metadata)
                throw gap("电池充放设备精确身份、等级或真实槽布局变化");
            Object items = read(inventory, meta);
            if (!(items instanceof ItemStack[]) || ((ItemStack[]) items).length != slots || call(real, meta) != items)
                throw gap("电池充放设备真实槽backing变化");
            // 离线replacement可在写世界前读回；现场metadata与反向carrier仍由共同事实核检查。
            carrier.present(meta, id, metadata, true, "电池充放设备");
        }
        void resources(NBTTagCompound raw) throws IOException {
            registry.published("电池充放设备"); GregTechMetaFacts.zeroSteamNoFluid(raw, "电池充放设备");
        }
        void source(NBTTagCompound raw, int slots) throws IOException {
            resources(raw);
            if (slots != this.slots) throw gap("电池充放设备来源槽数与固定成品不符");
            // 非空真实Inventory由共同物品通道完整消费；此处仅拒绝损坏的根类型。
            if (raw.hasKey("Inventory") && !raw.hasKey("Inventory", 9)) throw gap("电池充放设备来源Inventory不是列表");
        }
    }
    static final class OperationFacts {
        final SourceFacts source; final Method electric, steam, capacity, steamCapacity, steamAmount, enetInput, inventoryLimit;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source; Class<?> type = source.type;
            electric = method(type, "isElectric", META, boolean.class); steam = method(type, "isSteampowered", META, boolean.class);
            capacity = method(type, "getCapacity", COMMON, int.class); steamCapacity = method(type, "maxSteamStore", META, long.class);
            steamAmount = method(type, "getSteamVar", META, long.class); enetInput = method(type, "isEnetInput", BUFFER, boolean.class);
            // 空load/save与item NBT属于正常操作资格；缺口保留来源捕获能力。
            inventoryLimit = mapped(type, "getInventoryStackLimit", "func_70297_j_", BUFFER, int.class);
            method(type, "setItemNBT", COMMON, void.class, NBTTagCompound.class);
            // mCharge、mDecharge与所有计数由tick建立。
            method(type, "loadNBTData", BUFFER, void.class, NBTTagCompound.class);
            method(type, "saveNBTData", BUFFER, void.class, NBTTagCompound.class);
            shape(source.prototype);
        }
        void shape(Object meta) throws IOException {
            source.shape(meta);
            if (!Boolean.TRUE.equals(call(electric, meta)) || !Boolean.TRUE.equals(call(enetInput, meta)) || !Boolean.FALSE.equals(call(steam, meta))
                || !Integer.valueOf(0).equals(call(capacity, meta)) || !Long.valueOf(0).equals(call(steamCapacity, meta))
                || !Long.valueOf(0).equals(call(steamAmount, meta)) || !Integer.valueOf(1).equals(call(inventoryLimit, meta)))
                throw gap("电池充放设备电气、单件限堆或零蒸汽零流体资格变化");
            source.carrier.live(meta, source.id, source.metadata, meta == source.prototype, "电池充放设备");
        }
    }
    static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
