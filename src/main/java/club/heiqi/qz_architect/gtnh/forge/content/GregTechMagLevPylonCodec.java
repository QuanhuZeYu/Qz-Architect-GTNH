package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMagLevPylonProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 原生叶的保存与加载为空；范围、连接玩家和 tether 注册仅由正常生命周期维护。 */
final class GregTechMagLevPylonCodec {
    static final String TYPE = "gregtech.common.tileentities.machines.basic.MTEMagLevPylon";
    private static final String COMMON = GregTechMetaFacts.COMMON, META = GregTechMetaFacts.META;
    private GregTechMagLevPylonCodec() {}

    /** 捕获与外观只要求来源身份和真实零槽布局，独立于正常写操作是否可用。 */
    static final class SourceFacts {
        final Object prototype; final Class<?> type; final int id, tier, metadata; final String machine;
        final GregTechMetaFacts.Registry registry; final GregTechMetaFacts.Carrier carrier;
        final GregTechMetaFacts.ZeroSlotTiered layout; final Method name;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; type = prototype.getClass();
            name = method(type, "getMetaName", COMMON, String.class); machine = (String) call(name, prototype);
            id = GregTechMagLevPylonProfile.nativeId(machine); tier = GregTechMagLevPylonProfile.tier(id);
            registry = GregTechMetaFacts.registry(prototype, TYPE, id, machine, "MagLev");
            carrier = GregTechMetaFacts.carrier(type); layout = new GregTechMetaFacts.ZeroSlotTiered(prototype); metadata = layout.metadata;
            shape(prototype);
        }
        void definition(ForgeGregTechMachines.Definition definition) throws IOException {
            registry.published("MagLev");
            if (definition == null || definition.prototype() != prototype || definition.id != id || definition.pipe
                || !machine.equals(definition.nativeCanonical) || !layout.matchesDefinition(definition.baseType, definition.circuitSlot))
                throw gap("MagLev 固定用途或零槽身份变化");
        }
        void shape(Object meta) throws IOException {
            registry.published("MagLev");
            if (meta == null || meta.getClass() != type || !machine.equals(call(name, meta))) throw gap("MagLev 精确身份变化");
            layout.shape(meta, tier, "MagLev");
            carrier.present(meta, id, metadata, true, "MagLev");
        }
        void resources(NBTTagCompound raw) throws IOException {
            registry.published("MagLev"); GregTechMetaFacts.zeroSteamNoFluid(raw, "MagLev");
        }
        void source(NBTTagCompound raw, int slots) throws IOException {
            resources(raw); if (slots != 0) throw gap("MagLev 来源须为零槽");
            GregTechMetaFacts.emptyInventory(raw, "MagLev 来源 Inventory 不是列表", "MagLev 零槽来源含异常库存，保留原资料");
        }
    }

    static final class OperationFacts {
        final SourceFacts source; final Method electric, steam, capacity, steamCapacity, steamAmount, enetInput, unregister;
        final Field proxy, tetherManager; final Class<?> proxyType, managerType;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source; Class<?> type = source.type;
            electric = method(type, "isElectric", META, boolean.class); steam = method(type, "isSteampowered", META, boolean.class);
            capacity = method(type, "getCapacity", COMMON, int.class); steamCapacity = method(type, "maxSteamStore", META, long.class);
            steamAmount = method(type, "getSteamVar", META, long.class); enetInput = method(type, "isEnetInput", TYPE, boolean.class);
            method(type, "loadNBTData", TYPE, void.class, NBTTagCompound.class);
            method(type, "saveNBTData", TYPE, void.class, NBTTagCompound.class);
            proxyType = nativeClass("gregtech.common.GTProxy"); managerType = nativeClass("gregtech.common.data.maglev.TetherManager");
            proxy = staticField(nativeClass("gregtech.GTMod"), "proxy", "gregtech.GTMod", proxyType);
            tetherManager = field(proxyType, "tetherManager", "gregtech.common.GTProxy", managerType);
            unregister = method(managerType, "unregisterPylon", "gregtech.common.data.maglev.TetherManager", void.class, nativeClass(GregTechMetaFacts.TILE));
            shape(source.prototype);
        }
        /** 原生 readFromNBT 已替换并断开旧 MTE 后，按同一坐标退订旧 tether；下一 tick 注册新实例。 */
        void afterReload(Object previous, Object current) throws IOException {
            if (previous.getClass() != source.type || previous == source.prototype || source.carrier.tile(previous) != null
                || current == source.prototype) throw gap("MagLev 重载清理须为已断开的旧实例与真实新实例");
            shape(current);
            TileEntity tile = source.carrier.live(current, source.id, source.metadata, false, "MagLev");
            Object currentProxy = read(proxy, null);
            if (!proxyType.isInstance(currentProxy)) throw gap("MagLev 原生 proxy 尚未就绪");
            Object manager = read(tetherManager, currentProxy);
            if (manager == null || manager.getClass() != managerType) throw gap("MagLev 原生 tether 管理器身份变化");
            // 旧 onRemoval 会解引用已断开的载体；复用其原生退订动作，不重新挂接旧实例。
            call(unregister, manager, tile);
        }
        void shape(Object meta) throws IOException {
            source.shape(meta);
            if (!Boolean.TRUE.equals(call(electric, meta)) || !Boolean.TRUE.equals(call(enetInput, meta)) || !Boolean.FALSE.equals(call(steam, meta))
                || !Integer.valueOf(0).equals(call(capacity, meta)) || !Long.valueOf(0).equals(call(steamCapacity, meta))
                || !Long.valueOf(0).equals(call(steamAmount, meta))) throw gap("MagLev 电气或零蒸汽零流体资格变化");
            source.carrier.live(meta, source.id, source.metadata, meta == source.prototype, "MagLev");
        }
    }
    static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
