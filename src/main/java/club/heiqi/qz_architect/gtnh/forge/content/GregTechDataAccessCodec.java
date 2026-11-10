package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fluids.FluidStack;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 三款 Data Access 的原型、ABI 与本地布局事实；不读取配方、active 或 timeout。 */
final class GregTechDataAccessCodec {
    private static final String ROOT = "gregtech.api.metatileentity.", COMMON = ROOT + "CommonMetaTileEntity", META = ROOT + "MetaTileEntity";
    private static final String TANK = ROOT + "implementations.MTEBasicTank", TIERED = ROOT + "implementations.MTETieredMachineBlock";

    private GregTechDataAccessCodec() {}

    static void sourceResources(NBTTagCompound source) throws IOException {
        if (source.hasKey("mFluid")) throw gap("Data Access 继承持液缺少正常玩家恢复入口");
        for (String field : new String[] {"mStoredEnergy", "mStoredSteam"})
            if (source.hasKey(field) && (!source.hasKey(field, 4) || source.getLong(field) != 0)) throw gap("Data Access 原始能源须为 LONG0：" + field);
    }
    static String targetResources(SemanticValue state) {
        SemanticValue fluids = GregTechMetaResources.resource(state, "fluids");
        if (fluids != null && (fluids.type != SemanticValue.Type.PROPERTIES || !fluids.propertyValues().isEmpty())) return "Data Access 没有正常本地流体恢复入口";
        for (String key : new String[] {"stored_energy", "stored_steam"}) {
            SemanticValue amount = GregTechMetaResources.resource(state, key);
            if (amount != null && (amount.type != SemanticValue.Type.LONG || amount.bits() != 0)) return "Data Access 没有正常能源恢复入口：" + key;
        }
        return "";
    }
    /** 型号与成品事实独立于本地库存、资源和操作 ABI。 */
    static class AppearanceFacts {
        final Object prototype; final GregTechMetaFacts.Registry registry; final Class<?> type;
        final int id, tierValue, metadata, placedSlots, productId; final String canonical, productName;
        final Item product; final Field tier; final Method name;
        AppearanceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; type = prototype.getClass(); ClassLoader loader = type.getClassLoader();
            tier = field(type, "mTier", TIERED, byte.class);
            if (!java.lang.reflect.Modifier.isFinal(tier.getModifiers())) throw gap("Data Access 等级不是 final 事实");
            tierValue = tier.getByte(prototype);
            id = tierValue == 4 ? 145 : tierValue == 6 ? 146 : tierValue == 8 ? 147 : -1;
            if (id < 0) throw gap("Data Access 原型不属已核三款注册");
            canonical = id == 145 ? "hatch.dataaccess" : id == 146 ? "hatch.dataaccess.adv" : "hatch.dataaccess.auto";
            placedSlots = tierValue == 4 ? 4 : 16;
            registry = GregTechMetaFacts.registry(prototype, GregTechDataAccessBinding.TYPE, id, canonical, "Data Access"); name = registry.name;
            metadata = ((Byte) call(method(type, "getTileEntityBaseType", TIERED, byte.class), prototype)).intValue();
            ItemStack stack = (ItemStack) call(method(type, "getStackForm", META, ItemStack.class, long.class), prototype, 1L);
            if (stack == null || stack.stackSize != 1 || stack.getItemDamage() != id || stack.getTagCompound() != null || stack.getItem() == null
                || stack.getItem().getClass() != Class.forName("gregtech.common.blocks.ItemMachines", false, loader)) throw gap("Data Access 成品身份变化");
            product = stack.getItem(); productName = (String) Item.itemRegistry.getNameForObject(product); productId = Item.getIdFromItem(product);
            if (productName == null) throw gap("Data Access 成品缺少注册名"); identity(prototype);
        }
        AppearanceFacts(AppearanceFacts fixed) {
            prototype = fixed.prototype; registry = fixed.registry; type = fixed.type; id = fixed.id; tierValue = fixed.tierValue; metadata = fixed.metadata;
            placedSlots = fixed.placedSlots; productId = fixed.productId; canonical = fixed.canonical; productName = fixed.productName;
            product = fixed.product; tier = fixed.tier; name = fixed.name;
        }
        void identity(Object meta) throws IOException {
            registry.published("Data Access");
            try {
                if (meta == null || meta.getClass() != type || tier.getByte(meta) != tierValue || !canonical.equals(call(name, meta))
                    || Item.itemRegistry.getObject(productName) != product || Item.getItemById(productId) != product
                    || !productName.equals(Item.itemRegistry.getNameForObject(product))) throw gap("Data Access 固定原型、成品或现场身份变化");
            } catch (IllegalAccessException failure) { throw new IOException("Data Access 固定外观事实读取失败", failure); }
        }
        void definition(ForgeGregTechMachines.Definition definition) throws IOException {
            if (definition.prototype() != prototype || definition.pipe || definition.id != id || definition.baseType != metadata || !canonical.equals(definition.nativeCanonical))
                throw gap("Data Access Definition 与固定原型事实不符");
            identity(prototype); ItemStack stack = definition.stack();
            if (stack.getItem() != product || stack.getItemDamage() != id || stack.stackSize != 1 || stack.getTagCompound() != null) throw gap("Data Access 固定成品引用变化");
        }
    }

    static final class Facts extends AppearanceFacts {
        final GregTechMetaFacts.Carrier carrier; final Field fluid; final Method base, size, real, get, energy, steam;
        Facts(AppearanceFacts fixed) throws ReflectiveOperationException, IOException {
            super(fixed);
            if (!IInventory.class.isAssignableFrom(type)) throw gap("Data Access 缺少本地库存接口");
            fluid = field(type, "mFluid", TANK, FluidStack.class);
            size = GregTechInventoryAbi.size(type, COMMON); real = method(type, "getRealInventory", COMMON, ItemStack[].class); get = GregTechInventoryAbi.get(type, COMMON);
            carrier = GregTechMetaFacts.carrier(type); base = carrier.base;
            energy = method(type, "getEUVar", META, long.class); steam = method(type, "getSteamVar", META, long.class);
            shape(prototype, true);
        }
        @Override void definition(ForgeGregTechMachines.Definition definition) throws IOException {
            super.definition(definition); shape(prototype, true);
        }
        ItemStack[] shape(Object meta, boolean detached) throws IOException {
            identity(meta);
            // 注册构造器统一 16 槽；newMetaEntity 的 tier4 构造器才生成正常四槽。
            int expected = meta == prototype ? 16 : placedSlots;
            ItemStack[] slots = (ItemStack[]) call(real, meta);
            if (slots == null || slots.length != expected || (Integer) call(size, meta) != expected || ((IInventory) meta).getInventoryStackLimit() != 1)
                throw gap("Data Access 本地库存布局或单槽上限变化");
            for (int slot = 0; slot < slots.length; slot++) if (call(get, meta, slot) != slots[slot]) throw gap("Data Access 公开槽与本地 backing 引用变化");
            carrier.live(meta, id, metadata, detached, "Data Access");
            return slots;
        }
        void resources(Object meta) throws IOException {
            try { if (fluid.get(meta) != null) throw gap("Data Access 继承持液缺少正常玩家恢复入口"); }
            catch (IllegalAccessException failure) { throw new IOException("Data Access 继承持液读取失败", failure); }
            if ((Long) call(energy, meta) != 0 || (Long) call(steam, meta) != 0) throw gap("Data Access 原始能源缺少正常玩家恢复入口");
        }
        String target(SemanticValue state) {
            SemanticValue inventory = SemanticFields.get(state, "inventory"), items = SemanticFields.get(inventory, "items");
            if (inventory != null && (SemanticFields.integer(inventory, "slots", -1) != placedSlots || items == null || items.type != SemanticValue.Type.LIST))
                return "Data Access 正式库存须采用 newMetaEntity 的本地槽布局";
            return targetResources(state);
        }
    }
    static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
