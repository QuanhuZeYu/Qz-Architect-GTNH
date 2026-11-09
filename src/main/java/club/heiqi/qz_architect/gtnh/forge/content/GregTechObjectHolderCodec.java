package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechObjectHolderProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 物品容器固定来源与真实库存操作分离；运行缓存不读取、不恢复、不作资格门槛。 */
final class GregTechObjectHolderCodec {
    static final String TYPE = "tectech.thing.metaTileEntity.hatch.MTEHatchObjectHolder", HATCH = "gregtech.api.metatileentity.implementations.MTEHatch",
        TANK = "gregtech.api.metatileentity.implementations.MTEBasicTank", TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock",
        META = GregTechMetaFacts.META, COMMON = GregTechMetaFacts.COMMON;
    private GregTechObjectHolderCodec() {}
    static final class SourceFacts {
        final Object prototype; final Class<?> type; final GregTechMetaFacts.Registry registry;
        final Field tier, inventory; final Method name, real, getter, size;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; type = prototype.getClass();
            registry = GregTechMetaFacts.registry(prototype, TYPE, GregTechObjectHolderProfile.NATIVE_ID, GregTechObjectHolderProfile.CANONICAL, "物品容器");
            name = registry.name;
            tier = field(type, "mTier", TIERED, byte.class); inventory = field(type, "mInventory", COMMON, ItemStack[].class);
            real = method(type, "getRealInventory", COMMON, ItemStack[].class);
            getter = GregTechInventoryAbi.get(type, COMMON); size = GregTechInventoryAbi.size(type, COMMON);
            layout(prototype);
        }
        void published() throws IOException { registry.published("物品容器"); layout(prototype); }
        void definition(ForgeGregTechMachines.Definition definition, Object binding) throws IOException {
            published();
            if (definition == null || definition.prototype() != prototype || definition.id != GregTechObjectHolderProfile.NATIVE_ID
                || !GregTechObjectHolderProfile.CANONICAL.equals(definition.nativeCanonical) || definition.pipe || definition.circuitSlot != -1
                || definition.profiles.binding(GregTechObjectHolderProfile.ID) != binding) throw gap("物品容器不属于本用途固定Definition");
        }
        ItemStack[] layout(Object value) throws IOException {
            if (value == null || value.getClass() != type || !(value instanceof IInventory)
                || !GregTechObjectHolderProfile.CANONICAL.equals(call(name, value)) || ((Byte) read(tier, value)).intValue() != GregTechObjectHolderProfile.TIER)
                throw gap("物品容器来源身份或tier变化");
            Object array = read(inventory, value);
            if (!(array instanceof ItemStack[]) || ((ItemStack[]) array).length != GregTechObjectHolderProfile.SLOTS || call(real, value) != array)
                throw gap("物品容器真实backing布局变化");
            if (((Integer) call(size, value)).intValue() != GregTechObjectHolderProfile.SLOTS) throw gap("物品容器可见槽布局变化");
            for (int slot = 0; slot < GregTechObjectHolderProfile.SLOTS; slot++)
                if (call(getter, value, slot) != ((ItemStack[]) array)[slot]) throw gap("物品容器正常getter与真实backing不符");
            return (ItemStack[]) array;
        }
    }
    static final class OperationFacts {
        final SourceFacts source; final GregTechMetaFacts.Carrier carrier;
        final Method base, setter, limit;
        final GregTechMetaFacts.RegisteredProduct product;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source; Class<?> type = source.type;
            carrier = GregTechMetaFacts.carrier(type); base = carrier.base;
            setter = GregTechInventoryAbi.set(type, META);
            limit = mapped(type, "getInventoryStackLimit", "func_70297_j_", TYPE, int.class);
            product = new GregTechMetaFacts.RegisteredProduct(source.registry, TIERED, "物品容器");
            shape(source.prototype, true);
        }
        void shape(Object value, boolean detached) throws IOException {
            source.published(); source.layout(value);
            product.shape(value, limit, carrier, detached, "物品容器");
        }
        boolean accepts(Object value, ItemStack item) throws IOException {
            return item == null || item.getItem() != null && item.stackSize == 1 && item.getMaxStackSize() >= 1;
        }
    }
    static ForgeBlockContent.HostEncodingGap gap(String detail) { return new ForgeBlockContent.HostEncodingGap(detail); }
}
