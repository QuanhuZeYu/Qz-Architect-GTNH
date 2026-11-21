package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Method;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechWirelessChargerProfile;

/** 无线充电器只持久化模式和锁定，原生 tick 持有充电对象和索引。 */
final class GregTechWirelessChargerCodec {
    static final String TYPE = "gtPlusPlus.xmod.gregtech.common.tileentities.machines.basic.MTEWirelessCharger";
    static final String LABEL = "无线充电器";
    private static final String MODE = "mMode", LOCKED = "mLocked";
    private static final String TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock";

    final Object prototype;
    final GregTechMetaFacts.Registry registry;
    final GregTechMetaFacts.Carrier carrier;
    final GregTechMetaFacts.ZeroSlotTiered layout;
    final int tier;
    final long capacity;
    private final Class<?> type;
    private final Method save, euCapacity, euInput, electric, steam, enetInput, fluidCapacity;

    GregTechWirelessChargerCodec(Object prototype) throws ReflectiveOperationException, IOException {
        this.prototype = prototype;
        type = prototype.getClass();
        Class<?> parent = type.getSuperclass();
        for (String owner : new String[] {TIERED, GregTechMetaFacts.META, GregTechMetaFacts.COMMON}) {
            if (parent != nativeClass(owner)) throw gap("原生父链变化");
            parent = parent.getSuperclass();
        }
        String machine = (String) call(method(type, "getMetaName", GregTechMetaFacts.COMMON, String.class), prototype);
        int id = GregTechWirelessChargerProfile.nativeId(machine);
        tier = GregTechWirelessChargerProfile.tier(id);
        registry = GregTechMetaFacts.registry(prototype, TYPE, id, machine, LABEL);
        carrier = GregTechMetaFacts.carrier(type);
        layout = new GregTechMetaFacts.ZeroSlotTiered(prototype);
        save = method(type, "saveNBTData", TYPE, void.class, NBTTagCompound.class);
        method(type, "loadNBTData", TYPE, void.class, NBTTagCompound.class);
        method(type, "newMetaEntity", TYPE, nativeClass(GregTechMetaFacts.MTE), nativeClass(GregTechMetaFacts.TILE));
        method(type, "onRemoval", TYPE, void.class);
        method(type, "onUnload", TYPE, void.class);
        euCapacity = method(type, "maxEUStore", TYPE, long.class);
        euInput = method(type, "maxEUInput", TYPE, long.class);
        enetInput = method(type, "isEnetInput", TYPE, boolean.class);
        electric = method(type, "isElectric", GregTechMetaFacts.META, boolean.class);
        steam = method(type, "isSteampowered", GregTechMetaFacts.META, boolean.class);
        fluidCapacity = method(type, "getCapacity", GregTechMetaFacts.COMMON, int.class);
        long[] voltages = (long[]) read(staticField(nativeClass("gregtech.api.enums.GTValues"), "V", "gregtech.api.enums.GTValues", long[].class), null);
        if (tier < 1 || voltages == null || tier >= voltages.length || voltages[tier] <= 0 || voltages[tier] > Long.MAX_VALUE / 128)
            throw gap("原生等级电压不可用");
        capacity = voltages[tier] * 128;
        if (!Long.valueOf(voltages[tier]).equals(call(euInput, prototype)) || !GregTechWirelessChargerProfile.defaults().equals(configuration(prototype)))
            throw gap("原生额定电压或构造配置变化");
    }

    void definition(ForgeGregTechMachines.Definition definition) throws IOException {
        registry.published(LABEL);
        if (definition == null || definition.prototype() != prototype || definition.pipe || definition.id != registry.id
            || !registry.canonical.equals(definition.nativeCanonical) || !layout.matchesDefinition(definition.baseType, definition.circuitSlot))
            throw gap("固定原型或零槽用途变化");
    }

    void shape(Object value) throws IOException { shape(value, value == prototype); }

    private void shape(Object value, boolean detached) throws IOException {
        registry.published(LABEL);
        if (value == null || value.getClass() != type || !registry.canonical.equals(call(registry.name, value)))
            throw gap("精确运行类或注册名变化");
        layout.shape(value, tier, LABEL);
        carrier.present(value, registry.id, layout.metadata, detached, LABEL);
        if (!Long.valueOf(capacity).equals(call(euCapacity, value)) || !Boolean.TRUE.equals(call(electric, value))
            || !Boolean.TRUE.equals(call(enetInput, value)) || !Boolean.FALSE.equals(call(steam, value))
            || !Integer.valueOf(0).equals(call(fluidCapacity, value)))
            throw gap("原生储能或无流体介质约定变化");
    }

    SemanticValue configuration(Object value) throws IOException { return configuration(value, value == prototype); }

    private SemanticValue configuration(Object value, boolean detached) throws IOException {
        shape(value, detached);
        NBTTagCompound tag = new NBTTagCompound();
        call(save, value, tag);
        return decode(tag);
    }

    SemanticValue candidate(Object value, TileEntity tile) throws IOException {
        if (value == null || value == prototype || tile == null || tile.getWorldObj() != null || carrier.tile(value) != tile)
            throw gap("完整恢复候选须属于本次未挂载的新载体");
        return configuration(value, true);
    }

    static void checkNoMaterials(NBTTagCompound tag) throws IOException {
        GregTechMetaFacts.zeroSteamNoFluid(tag, LABEL);
        GregTechMetaFacts.emptyInventory(tag, "无线充电器 Inventory 不是列表", "无线充电器零槽来源含物品");
    }

    static SemanticValue decode(NBTTagCompound tag) throws IOException {
        if (!tag.hasKey(MODE, 3)) throw gap("mMode 须为 INT");
        int mode = tag.getInteger(MODE);
        if (mode < 0 || mode > 2) throw gap("mMode 超出原生模式");
        if (!tag.hasKey(LOCKED, 1) || tag.getByte(LOCKED) < 0 || tag.getByte(LOCKED) > 1)
            throw gap("mLocked 须为 BOOLEAN BYTE");
        return GregTechWirelessChargerProfile.values(mode, tag.getBoolean(LOCKED));
    }

    static void encode(SemanticValue values, NBTTagCompound tag) {
        tag.setInteger(MODE, GregTechWirelessChargerProfile.mode(values));
        tag.setBoolean(LOCKED, SemanticFields.flag(values, "locked"));
    }

    static IOException gap(String detail) { return GregTechMetaFacts.gap(LABEL + "：" + detail); }
}
