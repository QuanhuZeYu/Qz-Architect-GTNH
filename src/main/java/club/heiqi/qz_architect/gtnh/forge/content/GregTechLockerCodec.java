package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechLockerProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 固定来源布局与正常操作ABI分开；不读取充电进度、机器EU或玩家穿戴库存来门禁目标。 */
final class GregTechLockerCodec {
    static final String TYPE = "gregtech.common.tileentities.storage.MTELocker", TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock",
        META = "gregtech.api.metatileentity.MetaTileEntity", COMMON = "gregtech.api.metatileentity.CommonMetaTileEntity", BASE = "gregtech.api.metatileentity.BaseMetaTileEntity",
        TILE = "gregtech.api.interfaces.tileentity.IGregTechTileEntity", MTE = "gregtech.api.interfaces.metatileentity.IMetaTileEntity";
    private GregTechLockerCodec() {}
    static byte style(SemanticValue values) throws IOException {
        String invalid = GregTechLockerProfile.INSTANCE.validate(values); if (!invalid.isEmpty()) throw gap(invalid);
        return (byte) SemanticFields.get(values, "style").bits();
    }
    static boolean armor(ItemStack stack, int slot, EntityPlayerMP player) {
        return stack == null || stack.stackSize == 1 && stack.getItem() != null && stack.getItem().isValidArmor(stack.copy(), 3 - slot, player);
    }
    static final class SourceFacts {
        final Object prototype; final Class<?> type; final GregTechMetaFacts.Registry registry; final Field tierField; final Method name;
        final int id, tier; final String canonical;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; type = prototype.getClass();
            tierField = field(type, "mTier", TIERED, byte.class); tier = ((Byte) read(tierField, prototype)).intValue();
            id = 150 + tier; canonical = GregTechLockerProfile.canonical(id);
            if (canonical == null) throw gap("盔甲柜不属于已核注册成品");
            registry = GregTechMetaFacts.registry(prototype, TYPE, id, canonical, "盔甲柜"); name = registry.name;
        }
        void published() throws IOException {
            registry.published("盔甲柜");
            if (((Byte) read(tierField, prototype)).intValue() != tier) throw gap("盔甲柜固定来源事实失效");
        }
        void definition(ForgeGregTechMachines.Definition definition, Object binding) throws IOException {
            published();
            if (definition == null || definition.prototype() != prototype || definition.id != id || !canonical.equals(definition.nativeCanonical) || definition.pipe || definition.circuitSlot != -1 || definition.profiles.binding(GregTechLockerProfile.ID) != binding) throw gap("盔甲柜不属于本用途固定Definition");
        }
        void layout(Object value) throws IOException {
            if (value == null || value.getClass() != type || !(value instanceof IInventory) || ((IInventory) value).getSizeInventory() != GregTechLockerProfile.SLOTS || !canonical.equals(call(name, value))) throw gap("盔甲柜来源不是四个真实槽");
        }
    }
    static final class OperationFacts {
        final SourceFacts source; final Field style, inventory; final Method base, front, setter, getter, size, real, stack, baseType, screw;
        final GregTechMetaFacts.Carrier carrier; final Item product; final int metadata, productId; final String productName;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source; Class<?> type = source.type;
            style = field(type, "mType", TYPE, byte.class); inventory = field(type, "mInventory", COMMON, ItemStack[].class);
            carrier = GregTechMetaFacts.carrier(type); base = carrier.base;
            front = method(carrier.carrierType, "getFrontFacing", BASE, ForgeDirection.class);
            setter = GregTechInventoryAbi.set(type, META); getter = GregTechInventoryAbi.get(type, COMMON); size = GregTechInventoryAbi.size(type, COMMON);
            real = method(type, "getRealInventory", COMMON, ItemStack[].class);
            stack = method(type, "getStackForm", META, ItemStack.class, long.class); baseType = method(type, "getTileEntityBaseType", TIERED, byte.class);
            screw = method(type, "onScrewdriverRightClick", TYPE, void.class, ForgeDirection.class, EntityPlayer.class, float.class, float.class, float.class, ItemStack.class);
            ItemStack item = (ItemStack) call(stack, source.prototype, 1L);
            if (item == null || item.stackSize != 1 || item.getItemDamage() != source.id || item.hasTagCompound() || item.getItem() == null || item.getItem().getClass() != nativeClass("gregtech.common.blocks.ItemMachines")) throw gap("盔甲柜缺少原注册成品");
            product = item.getItem(); productId = Item.getIdFromItem(product); productName = (String) Item.itemRegistry.getNameForObject(product);
            metadata = ((Byte) call(baseType, source.prototype)).intValue(); shape(source.prototype, true);
            if (currentStyle(source.prototype) != 0) throw gap("盔甲柜原型不再为正常初始style0");
        }
        void shape(Object value, boolean detached) throws IOException {
            source.published(); source.layout(value);
            if (productName == null || Item.itemRegistry.getObject(productName) != product || Item.getItemById(productId) != product) throw gap("盔甲柜成品物品注册变化");
            Object array = read(inventory, value);
            if (!(array instanceof ItemStack[]) || ((ItemStack[]) array).length != GregTechLockerProfile.SLOTS || call(real, value) != array || ((Byte) read(source.tierField, value)).intValue() != source.tier || ((Byte) call(baseType, value)).intValue() != metadata) throw gap("盔甲柜固定tier或四槽backing变化");
            if (((Integer) call(size, value)).intValue() != GregTechLockerProfile.SLOTS) throw gap("盔甲柜可见库存槽数变化");
            for (int slot = 0; slot < GregTechLockerProfile.SLOTS; slot++) if (call(getter, value, slot) != ((ItemStack[]) array)[slot]) throw gap("盔甲柜本地槽getter与backing不一致");
            carrier.live(value, source.id, metadata, detached, "盔甲柜");
            ItemStack item = (ItemStack) call(stack, value, 1L);
            if (item == null || item.getItem() != product || item.stackSize != 1 || item.getItemDamage() != source.id || item.hasTagCompound()) throw gap("盔甲柜成品材料身份变化");
        }
        byte currentStyle(Object value) throws IOException { return (Byte) read(style, value); }
        void actor(Object value, EntityPlayer actor) throws IOException {
            World world = value == null ? actor == null ? null : actor.worldObj : ((TileEntity) carrier.tile(value)).getWorldObj();
            GregTechActors.require(world, actor);
        }
        void apply(Object value, SemanticValue target, EntityPlayer actor) throws IOException {
            shape(value, false); byte wanted = style(target); if (currentStyle(value) == wanted) return; actor(value, actor);
            ForgeDirection facing = (ForgeDirection) call(front, carrier.tile(value));
            if (facing == ForgeDirection.UNKNOWN) throw gap("盔甲柜缺少正常正面");
            ItemStack[] held = new ItemStack[GregTechLockerProfile.SLOTS];
            ItemStack[] original = (ItemStack[]) read(inventory, value);
            for (int slot = 0; slot < held.length; slot++) held[slot] = original[slot] == null ? null : original[slot].copy();
            for (int step = 0; step < 256 && currentStyle(value) != wanted; step++) {
                byte previous = currentStyle(value);
                call(screw, value, facing, actor, .5F, .5F, .5F, null);
                if (currentStyle(value) != (byte) (previous + 1)) throw gap("盔甲柜正常正面工具循环未推进");
            }
            if (currentStyle(value) != wanted) throw gap("盔甲柜工具循环未到目标style");
            shape(value, false); ItemStack[] after = (ItemStack[]) read(inventory, value);
            for (int slot = 0; slot < held.length; slot++) if (!ItemStack.areItemStacksEqual(held[slot], after[slot])) throw gap("盔甲柜外观工具回调改变了真实库存");
            ((IInventory) value).markDirty();
        }
    }
    static ForgeBlockContent.HostEncodingGap gap(String detail) { return new ForgeBlockContent.HostEncodingGap(detail); }
}
