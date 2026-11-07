package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMonsterRepellentProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 零槽来源身份独立于正常现场ABI；mRange和mPowered不持久，不成为玩家配置。 */
final class GregTechMonsterRepellentCodec {
    static final String TYPE = "gregtech.common.tileentities.machines.basic.MTEMonsterRepellent",
        TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock",
        COMMON = GregTechMetaFacts.COMMON, META = GregTechMetaFacts.META;
    private GregTechMonsterRepellentCodec() {}
    static final class SourceFacts {
        final Object prototype; final Class<?> type; final int id, tierValue, metadata; final String machine;
        final GregTechMetaFacts.Registry registry; final GregTechMetaFacts.Carrier carrier;
        final Field tier, inventory; final Method name, size, real, baseType;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; type = prototype.getClass();
            name = method(type, "getMetaName", COMMON, String.class); machine = (String) call(name, prototype);
            id = GregTechMonsterRepellentProfile.nativeId(machine); tierValue = GregTechMonsterRepellentProfile.tier(id);
            registry = GregTechMetaFacts.registry(prototype, TYPE, id, machine, "驱怪器"); carrier = GregTechMetaFacts.carrier(type);
            tier = field(type, "mTier", TIERED, byte.class); inventory = field(type, "mInventory", COMMON, ItemStack[].class);
            size = GregTechInventoryAbi.size(type, COMMON); real = method(type, "getRealInventory", COMMON, ItemStack[].class);
            baseType = method(type, "getTileEntityBaseType", TIERED, byte.class); metadata = ((Byte) call(baseType, prototype)).intValue();
            shape(prototype);
        }
        void definition(ForgeGregTechMachines.Definition definition) throws IOException {
            registry.published("驱怪器");
            if (definition == null || definition.prototype() != prototype || definition.id != id || definition.pipe || definition.baseType != metadata
                || definition.circuitSlot != -1 || !machine.equals(definition.nativeCanonical)) throw gap("驱怪器固定用途或零槽身份变化");
        }
        void shape(Object meta) throws IOException {
            registry.published("驱怪器");
            if (meta == null || meta.getClass() != type || !(meta instanceof IInventory) || !machine.equals(call(name, meta))
                || ((Byte) read(tier, meta)).intValue() != tierValue || ((Byte) call(baseType, meta)).intValue() != metadata
                || !Integer.valueOf(0).equals(call(size, meta))) throw gap("驱怪器精确身份、等级或零槽布局变化");
            Object items = read(inventory, meta);
            if (!(items instanceof ItemStack[]) || ((ItemStack[]) items).length != 0 || call(real, meta) != items) throw gap("驱怪器backing不再是原生零槽");
            // 创造恢复写世界前读取离线replacement；正常操作另核live。
            carrier.present(meta, id, metadata, true, "驱怪器");
        }
        void resources(NBTTagCompound raw) throws IOException {
            registry.published("驱怪器");
            // LONG EU由固定EnergyContent Store承担，此处只守非所属资源。
            if (raw.hasKey("mStoredSteam") && (!raw.hasKey("mStoredSteam", 4) || raw.getLong("mStoredSteam") != 0)) throw gap("驱怪器来源含未承担的蒸汽");
            if (raw.hasKey("mFluid") || raw.hasKey("mFluidOut")) throw gap("驱怪器来源含未承担的流体身份");
        }
        void source(NBTTagCompound raw, int slots) throws IOException {
            resources(raw); if (slots != 0) throw gap("驱怪器来源须为零槽");
            if (raw.hasKey("Inventory") && !raw.hasKey("Inventory", 9)) throw gap("驱怪器来源Inventory不是列表");
            if (raw.hasKey("Inventory", 9) && ((NBTTagList) raw.getTag("Inventory")).tagCount() != 0) throw gap("驱怪器零槽来源含异常库存，保留原资料");
        }
    }
    static final class OperationFacts {
        final SourceFacts source; final Method electric, steam, capacity, steamCapacity, steamAmount, enetInput;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source; Class<?> type = source.type;
            electric = method(type, "isElectric", META, boolean.class); steam = method(type, "isSteampowered", META, boolean.class);
            capacity = method(type, "getCapacity", COMMON, int.class); steamCapacity = method(type, "maxSteamStore", META, long.class);
            steamAmount = method(type, "getSteamVar", META, long.class); enetInput = method(type, "isEnetInput", TYPE, boolean.class);
            // 叶load/save为空：运行范围与powered只由原生tick建立，不反射或复原私有派生字段。
            method(type, "loadNBTData", TYPE, void.class, NBTTagCompound.class); method(type, "saveNBTData", TYPE, void.class, NBTTagCompound.class);
            shape(source.prototype);
        }
        void shape(Object meta) throws IOException {
            source.shape(meta);
            if (!Boolean.TRUE.equals(call(electric, meta)) || !Boolean.TRUE.equals(call(enetInput, meta)) || !Boolean.FALSE.equals(call(steam, meta))
                || !Integer.valueOf(0).equals(call(capacity, meta)) || !Long.valueOf(0).equals(call(steamCapacity, meta))
                || !Long.valueOf(0).equals(call(steamAmount, meta))) throw gap("驱怪器电气或零蒸汽零流体资格变化");
            source.carrier.live(meta, source.id, source.metadata, meta == source.prototype, "驱怪器");
        }
    }
    static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
