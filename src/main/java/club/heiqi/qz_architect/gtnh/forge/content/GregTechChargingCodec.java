package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechChargingProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 来源事实独立于normal能力；真实库存交Host通用IInventory，tick派生字段留给原生重算。 */
final class GregTechChargingCodec {
    private static final String COMMON = GregTechMetaFacts.COMMON, META = GregTechMetaFacts.META,
        TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock",
        BUFFER = GregTechChargingBinding.BUFFER, HATCH = "gregtech.api.metatileentity.implementations.MTEHatch";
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
            String exact = GregTechChargingProfile.batteryHatch(id) ? GregTechChargingProfile.inputBattery(id) ? GregTechChargingBinding.INPUT_BATTERY : GregTechChargingBinding.OUTPUT_BATTERY
                : GregTechChargingProfile.buffer(id) ? BUFFER
                : GregTechChargingProfile.turbo(id) ? GregTechChargingBinding.TURBO : GregTechChargingBinding.CHARGER;
            registry = GregTechMetaFacts.registry(prototype, exact, id, machine, "电池充放设备");
            if (GregTechChargingProfile.batteryHatch(id)) {
                Class<?> parent = type.getSuperclass();
                for (String expected : new String[] {HATCH, "gregtech.api.metatileentity.implementations.MTEBasicTank", TIERED, META, COMMON}) {
                    if (parent != nativeClass(expected, type.getClassLoader())) throw gap("充放电舱精确父链变化");
                    parent = parent.getSuperclass();
                }
            }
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
            // 电池舱注册原型按tier方阵构造，String工厂的现场布局须单独核验。
            int expectedSlots = meta == prototype ? GregTechChargingProfile.prototypeSlots(id) : slots;
            // Charger的.16命名实际4槽；Buffer按固定型号1/4/9/16槽核真实布局。
            if (meta == null || meta.getClass() != type || !machine.equals(call(name, meta))
                || !Integer.valueOf(expectedSlots).equals(call(size, meta))
                || ((Byte) read(tier, meta)).intValue() != tierValue || ((Byte) call(baseType, meta)).intValue() != metadata)
                throw gap("电池充放设备精确身份、等级或真实槽布局变化");
            Object items = read(inventory, meta);
            if (!(items instanceof ItemStack[]) || ((ItemStack[]) items).length != expectedSlots || call(real, meta) != items)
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
        final SourceFacts source; final Method electric, steam, capacity, steamCapacity, steamAmount, enetInput, enetOutput, inventoryLimit;
        final Method channelCount, channelStart, facingValid, portFacing, frontFacing; final Field fluid;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source; Class<?> type = source.type; boolean hatch = GregTechChargingProfile.batteryHatch(source.id);
            boolean input = GregTechChargingProfile.inputBattery(source.id);
            electric = method(type, "isElectric", META, boolean.class); steam = method(type, "isSteampowered", META, boolean.class);
            capacity = method(type, "getCapacity", COMMON, int.class); steamCapacity = method(type, "maxSteamStore", META, long.class);
            steamAmount = method(type, "getSteamVar", META, long.class);
            enetInput = method(type, "isEnetInput", hatch ? input ? type.getName() : META : BUFFER, boolean.class);
            enetOutput = hatch ? method(type, "isEnetOutput", input ? META : type.getName(), boolean.class) : null;
            inventoryLimit = mapped(type, "getInventoryStackLimit", "func_70297_j_", hatch ? COMMON : BUFFER, int.class);
            method(type, "setItemNBT", COMMON, void.class, NBTTagCompound.class);
            method(type, "loadNBTData", hatch ? HATCH : BUFFER, void.class, NBTTagCompound.class);
            method(type, "saveNBTData", hatch ? HATCH : BUFFER, void.class, NBTTagCompound.class);
            if (hatch) {
                frontFacing = method(source.carrier.carrierType, "getFrontFacing", GregTechMetaFacts.BASE, ForgeDirection.class);
                channelCount = method(type, input ? "rechargerSlotCount" : "dechargerSlotCount", type.getName(), int.class);
                channelStart = method(type, input ? "rechargerSlotStartIndex" : "dechargerSlotStartIndex", META, int.class);
                facingValid = method(type, "isFacingValid", type.getName(), boolean.class, ForgeDirection.class);
                portFacing = method(type, input ? "isInputFacing" : "isOutputFacing", type.getName(), boolean.class, ForgeDirection.class);
                Class<?> tile = nativeClass("gregtech.api.interfaces.tileentity.IGregTechTileEntity", type.getClassLoader());
                for (String name : new String[] {"allowPutStack", "allowPullStack"}) method(type, name, type.getName(), boolean.class, tile, int.class, ForgeDirection.class, ItemStack.class);
                method(type, "isValidSlot", type.getName(), boolean.class, int.class);
                fluid = field(type, "mFluid", "gregtech.api.metatileentity.implementations.MTEBasicTank", net.minecraftforge.fluids.FluidStack.class);
            } else { channelCount = channelStart = facingValid = portFacing = frontFacing = null; fluid = null; }
            shape(source.prototype);
        }
        void shape(Object meta) throws IOException {
            source.shape(meta); boolean hatch = GregTechChargingProfile.batteryHatch(source.id);
            boolean input = !hatch || GregTechChargingProfile.inputBattery(source.id);
            if (!Boolean.TRUE.equals(call(electric, meta)) || !Boolean.valueOf(input).equals(call(enetInput, meta)) || !Boolean.FALSE.equals(call(steam, meta))
                || !Integer.valueOf(0).equals(call(capacity, meta)) || !Long.valueOf(0).equals(call(steamCapacity, meta))
                || !Long.valueOf(0).equals(call(steamAmount, meta)) || !Integer.valueOf(hatch ? 64 : 1).equals(call(inventoryLimit, meta)))
                throw gap("电池充放设备电气、限堆或零蒸汽零流体资格变化");
            if (hatch) {
                // MV输出舱有9个普通槽，但仅前4槽参与放电；两种合同不能互相代替。
                if (!Boolean.valueOf(!input).equals(call(enetOutput, meta)) || read(fluid, meta) != null
                    || !Integer.valueOf(0).equals(call(channelStart, meta))
                    || !Integer.valueOf(source.tierValue == 2 ? 4 : 16).equals(call(channelCount, meta))) throw gap("充放电舱能源通道或单罐零资源变化");
                Object tile = source.carrier.tile(meta);
                ForgeDirection front = (ForgeDirection) call(frontFacing, tile);
                for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS)
                    if (!Boolean.TRUE.equals(call(facingValid, meta, side)) || !Boolean.valueOf(side == front).equals(call(portFacing, meta, side))) throw gap("充放电舱六向或正面能源端口变化");
            }
            source.carrier.live(meta, source.id, source.metadata, meta == source.prototype, "电池充放设备");
        }
    }
    static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
