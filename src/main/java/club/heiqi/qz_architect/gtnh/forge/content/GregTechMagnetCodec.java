package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidStack;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMagnetProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 原生265磁体舱的最小外观来源、真实库存来源与正常操作分别固定。 */
final class GregTechMagnetCodec {
    static final String TYPE = "gregtech.api.metatileentity.implementations.MTEHatchMagnet";
    static final String HATCH = "gregtech.api.metatileentity.implementations.MTEHatch", TANK = "gregtech.api.metatileentity.implementations.MTEBasicTank",
        TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock", COMMON = GregTechMetaFacts.COMMON, META = GregTechMetaFacts.META;
    private static final String SEPARATOR = "gregtech.common.tileentities.machines.multi.MTEIndustrialElectromagneticSeparator";
    private GregTechMagnetCodec() {}
    static final class SourceFacts {
        final Object prototype; final Class<?> type; final GregTechMetaFacts.Registry registry;
        final Field tier; final Method baseType; final int metadata;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; type = prototype.getClass();
            registry = GregTechMetaFacts.registry(prototype, TYPE, GregTechMagnetProfile.NATIVE_ID, GregTechMagnetProfile.CANONICAL, "磁体舱");
            tier = field(type, "mTier", TIERED, byte.class);
            if (!Modifier.isFinal(tier.getModifiers())) throw gap("磁体舱等级不是固定来源事实");
            baseType = method(type, "getTileEntityBaseType", TIERED, byte.class);
            metadata = ((Byte) call(baseType, prototype)).intValue(); identity(prototype);
        }
        void identity(Object value) throws IOException {
            if (value == null || value.getClass() != type || ((Byte) read(tier, value)).intValue() != GregTechMagnetProfile.TIER
                || ((Byte) call(baseType, value)).intValue() != metadata || !GregTechMagnetProfile.CANONICAL.equals(call(registry.name, value)))
                throw gap("磁体舱原生身份、等级或底座变化");
        }
        void definition(ForgeGregTechMachines.Definition definition) throws IOException {
            registry.published("磁体舱"); identity(prototype);
            if (definition == null || definition.prototype() != prototype || definition.pipe || definition.id != registry.id
                || definition.baseType != metadata || definition.circuitSlot != -1 || !registry.canonical.equals(definition.nativeCanonical))
                throw gap("磁体舱来源与固定用途不符");
        }
    }
    /** 捕获只依赖真实布局；setter或新机工厂缺口不抹掉已知附件及其完整NBT。 */
    static final class InventoryFacts {
        final SourceFacts source; final Field backing; final Method real, size, get;
        InventoryFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source; Class<?> type = source.type;
            backing = field(type, "mInventory", COMMON, ItemStack[].class);
            real = method(type, "getRealInventory", COMMON, ItemStack[].class);
            size = GregTechInventoryAbi.size(type, COMMON); get = GregTechInventoryAbi.get(type, COMMON);
            layout(source.prototype);
        }
        ItemStack[] layout(Object value) throws IOException {
            source.identity(value);
            if (!(value instanceof IInventory)) throw gap("磁体舱缺少真实库存接口");
            Object items = read(backing, value);
            if (!(items instanceof ItemStack[]) || ((ItemStack[]) items).length != GregTechMagnetProfile.SLOTS
                || call(real, value) != items || ((Integer) call(size, value)).intValue() != GregTechMagnetProfile.SLOTS
                || call(get, value, 0) != ((ItemStack[]) items)[0]) throw gap("磁体舱公开库存与真实单槽backing不符");
            return (ItemStack[]) items;
        }
    }
    static final class OperationFacts {
        final InventoryFacts inventory; final SourceFacts source; final GregTechMetaFacts.Carrier carrier;
        final GregTechMetaFacts.RegisteredProduct product;
        final Method setter, valid, electromagnet, limit, slotLimit, stackLimit, capacity, euCapacity, steamCapacity, energy, steam;
        final Method[] disabled; final Field fluid;
        OperationFacts(InventoryFacts inventory) throws ReflectiveOperationException, IOException {
            this.inventory = inventory; source = inventory.source; Class<?> type = source.type;
            carrier = GregTechMetaFacts.carrier(type);
            product = new GregTechMetaFacts.RegisteredProduct(source.registry, TIERED, "磁体舱");
            setter = GregTechInventoryAbi.set(type, META);
            method(type, "onContentsChanged", META, void.class, int.class);
            valid = mapped(type, "isItemValidForSlot", "func_94041_b", TYPE, boolean.class, int.class, ItemStack.class);
            electromagnet = staticMethod(nativeClass(SEPARATOR), "isValidElectromagnet", SEPARATOR, boolean.class, ItemStack.class);
            limit = mapped(type, "getInventoryStackLimit", "func_70297_j_", TYPE, int.class);
            slotLimit = method(type, "getSlotLimit", GregTechMetaFacts.MTE, int.class, int.class);
            stackLimit = method(type, "getStackSizeLimit", GregTechMetaFacts.MTE, int.class, int.class, ItemStack.class);
            capacity = method(type, "getCapacity", COMMON, int.class);
            euCapacity = method(type, "maxEUStore", META, long.class); steamCapacity = method(type, "maxSteamStore", META, long.class);
            energy = method(type, "getEUVar", META, long.class); steam = method(type, "getSteamVar", META, long.class);
            fluid = field(type, "mFluid", TANK, FluidStack.class);
            disabled = new Method[] {method(type, "canTankBeFilled", HATCH, boolean.class), method(type, "canTankBeEmptied", HATCH, boolean.class),
                method(type, "doesFillContainers", HATCH, boolean.class), method(type, "doesEmptyContainers", HATCH, boolean.class),
                method(type, "isEnetInput", META, boolean.class), method(type, "isEnetOutput", META, boolean.class)};
            method(type, "isValidSlot", TANK, boolean.class, int.class);
            Class<?> tile = nativeClass(GregTechMetaFacts.TILE);
            method(type, "allowPutStack", TANK, boolean.class, tile, int.class, ForgeDirection.class, ItemStack.class);
            method(type, "allowPullStack", TANK, boolean.class, tile, int.class, ForgeDirection.class, ItemStack.class);
            // exact本类无网络/控制器关系；Common移除为空，Meta销毁只对隧道接口执行动作。
            method(type, "onRemoval", COMMON, void.class); method(type, "onBlockDestroyed", META, void.class);
            method(type, "initDefaultModes", COMMON, void.class, NBTTagCompound.class);
            Method create = method(type, "newMetaEntity", TYPE, nativeClass(GregTechMetaFacts.MTE), tile);
            Object fresh = call(create, source.prototype, (Object) null);
            if (fresh == null || fresh.getClass() != type) throw gap("磁体舱正常工厂没有返回精确本体");
            inventory.layout(fresh); resourceShape(fresh);
            if (inventory.layout(fresh)[0] != null || ((Integer) call(limit, fresh)).intValue() != 1) throw gap("磁体舱正常新机不是空单件槽");
            shape(source.prototype, true);
        }
        void resourceShape(Object value) throws IOException {
            if (read(fluid, value) != null || ((Integer) call(capacity, value)).intValue() != 0
                || ((Long) call(euCapacity, value)).longValue() != 0 || ((Long) call(steamCapacity, value)).longValue() != 0)
                throw gap("磁体舱须保持零液体、零能源及零蒸汽容量");
            for (Method mode : disabled) if (!Boolean.FALSE.equals(call(mode, value))) throw gap("磁体舱原生资源开关变化：" + mode.getName());
        }
        void resources(Object value) throws IOException {
            resourceShape(value);
            // EU/Steam余额属于Base；仅在shape已确认双向载体身份后读取，空fresh工厂只核容量。
            if (((Long) call(energy, value)).longValue() != 0 || ((Long) call(steam, value)).longValue() != 0)
                throw gap("磁体舱现场含无所属能源或蒸汽余额");
        }
        ItemStack[] shape(Object value, boolean detached) throws IOException {
            source.registry.published("磁体舱"); ItemStack[] items = inventory.layout(value);
            product.shape(value, limit, carrier, detached, "磁体舱"); resources(value);
            if (((Integer) call(slotLimit, value, 0)).intValue() != 1 || ((Integer) call(stackLimit, value, 0, null)).intValue() != 1)
                throw gap("磁体舱正常槽上限变化");
            return items;
        }
        ItemStack[] current(ForgeGregTechMachines.Definition definition, Object value, TileEntity tile) throws IOException {
            source.definition(definition); ItemStack[] items = shape(value, false);
            if (carrier.live(value, source.registry.id, source.metadata, false, "磁体舱") != tile) throw gap("磁体舱库存载体不是目标TE");
            return items;
        }
        boolean accepts(Object value, ItemStack item) throws IOException {
            if (item == null) return true;
            if (item.getItem() == null || item.stackSize != 1 || item.getMaxStackSize() < 1) return false;
            // 必须先核原生电磁铁域，再让super经当前Base判定有效真实槽；完整NBT始终保留。
            return Boolean.TRUE.equals(call(electromagnet, null, item.copy())) && Boolean.TRUE.equals(call(valid, value, 0, item.copy()))
                && ((Integer) call(stackLimit, value, 0, item.copy())).intValue() == 1;
        }
    }
    static void sourceResources(NBTTagCompound raw) throws IOException {
        GregTechMetaFacts.zeroSteamNoFluid(raw, "磁体舱");
        if (raw.hasKey("mStoredEnergy") && (!raw.hasKey("mStoredEnergy", 4) || raw.getLong("mStoredEnergy") != 0)) throw gap("磁体舱来源能源须为LONG0");
    }
    static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
