package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechLockerProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 固定来源布局与正常操作ABI分开；不读取充电进度、机器EU或玩家穿戴库存来门禁目标。 */
final class GregTechLockerCodec {
    static final String TYPE = "gregtech.common.tileentities.storage.MTELocker", TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock",
        META = "gregtech.api.metatileentity.MetaTileEntity", COMMON = "gregtech.api.metatileentity.CommonMetaTileEntity", BASE = "gregtech.api.metatileentity.BaseMetaTileEntity",
        GT = "gregtech.api.GregTechAPI", TILE = "gregtech.api.interfaces.tileentity.IGregTechTileEntity", MTE = "gregtech.api.interfaces.metatileentity.IMetaTileEntity";
    private GregTechLockerCodec() {}
    static Class<?> nativeClass(String name) throws ClassNotFoundException { return Class.forName(name, false, GregTechLockerCodec.class.getClassLoader()); }
    static Method method(Class<?> type, String name, String owner, Class<?> result, Class<?>... args) throws ReflectiveOperationException, IOException {
        Method method = type.getMethod(name, args); int flags = method.getModifiers();
        if (!owner.equals(method.getDeclaringClass().getName()) || method.getReturnType() != result || !Modifier.isPublic(flags) || Modifier.isStatic(flags)) throw gap("盔甲柜最近方法声明变化：" + name);
        return method;
    }
    static Field field(Class<?> type, String name, String owner, Class<?> result) throws ReflectiveOperationException, IOException {
        Field field = type.getField(name); int flags = field.getModifiers();
        if (!owner.equals(field.getDeclaringClass().getName()) || field.getType() != result || !Modifier.isPublic(flags) || Modifier.isStatic(flags)) throw gap("盔甲柜字段声明变化：" + name);
        return field;
    }
    static Object call(Method method, Object target, Object... args) throws IOException {
        try { return method.invoke(target, args); }
        catch (ReflectiveOperationException invalid) { throw new IOException("盔甲柜正常调用失败：" + method.getName(), ForgeGregTechMachines.cause(invalid)); }
    }
    static Object read(Field field, Object target) throws IOException {
        try { return field.get(target); } catch (IllegalAccessException invalid) { throw gap("盔甲柜字段不可读：" + field.getName()); }
    }
    static byte style(SemanticValue values) throws IOException {
        String invalid = GregTechLockerProfile.INSTANCE.validate(values); if (!invalid.isEmpty()) throw gap(invalid);
        return (byte) SemanticFields.get(values, "style").bits();
    }
    /** 调用入口属于Host世界线程；每次按请求UUID重新找真实在线玩家，不缓存到Binding。 */
    static EntityPlayerMP player(World world, UUID actor) throws IOException {
        if (world == null || world.isRemote || actor == null) throw gap("盔甲柜护甲操作缺少真实请求玩家");
        EntityPlayerMP result = null;
        for (Object entry : world.playerEntities) if (entry instanceof EntityPlayerMP && !(entry instanceof FakePlayer)) {
            EntityPlayerMP candidate = (EntityPlayerMP) entry;
            if (candidate.worldObj != world || candidate.isDead || !candidate.isEntityAlive() || !actor.equals(candidate.getUniqueID())) continue;
            if (result != null) throw gap("盔甲柜请求玩家身份不唯一"); result = candidate;
        }
        if (result == null) throw gap("盔甲柜请求玩家已离线、死亡或离开目标世界");
        return result;
    }
    static boolean armor(ItemStack stack, int slot, EntityPlayerMP player) {
        return stack == null || stack.stackSize == 1 && stack.getItem() != null && stack.getItem().isValidArmor(stack.copy(), 3 - slot, player);
    }
    static final class SourceFacts {
        final Object prototype; final Class<?> type; final Field registry, tierField; final Method name; final Object[] table;
        final int id, tier; final String canonical;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; type = prototype.getClass(); if (type != nativeClass(TYPE)) throw gap("盔甲柜来源classSpace变化");
            name = method(type, "getMetaName", COMMON, String.class);
            registry = nativeClass(GT).getField("METATILEENTITIES"); int flags = registry.getModifiers(); Object registered = registry.get(null);
            if (!GT.equals(registry.getDeclaringClass().getName()) || !Modifier.isPublic(flags) || !Modifier.isStatic(flags) || !Modifier.isFinal(flags) || registry.getType() != nativeClass("[Lgregtech.api.interfaces.metatileentity.IMetaTileEntity;") || !(registered instanceof Object[])) throw gap("盔甲柜原生注册表ABI变化");
            table = (Object[]) registered; int found = -1;
            for (int index = 0; index < table.length; index++) if (table[index] == prototype) { if (found >= 0) throw gap("盔甲柜注册原型不唯一"); found = index; }
            id = found; canonical = GregTechLockerProfile.canonical(id);
            if (canonical == null || !canonical.equals(call(name, prototype))) throw gap("盔甲柜不属于已核注册成品");
            tier = id - 150; tierField = field(type, "mTier", TIERED, byte.class);
            if (!Modifier.isFinal(tierField.getModifiers()) || ((Byte) read(tierField, prototype)).intValue() != tier) throw gap("盔甲柜注册tier不符");
        }
        void published() throws IOException {
            if (read(registry, null) != table || table[id] != prototype || !canonical.equals(call(name, prototype)) || ((Byte) read(tierField, prototype)).intValue() != tier) throw gap("盔甲柜固定来源事实失效");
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
        final SourceFacts source; final Field style, inventory; final Method base, baseMeta, baseId, front, setter, getter, size, real, stack, baseType, screw;
        final Class<?> carrier; final Item product; final int metadata, productId; final String productName;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source; Class<?> type = source.type;
            if (type.getSuperclass() != nativeClass(TIERED) || type.getSuperclass().getSuperclass() != nativeClass(META) || nativeClass(META).getSuperclass() != nativeClass(COMMON)) throw gap("盔甲柜原生父链变化");
            style = field(type, "mType", TYPE, byte.class); inventory = field(type, "mInventory", COMMON, ItemStack[].class);
            if (Modifier.isFinal(style.getModifiers()) || !Modifier.isFinal(inventory.getModifiers())) throw gap("盔甲柜配置或库存声明变化");
            base = method(type, "getBaseMetaTileEntity", META, nativeClass(TILE));
            carrier = nativeClass(BASE); baseMeta = method(carrier, "getMetaTileEntity", BASE, nativeClass(MTE)); baseId = method(carrier, "getMetaTileID", BASE, int.class);
            front = method(carrier, "getFrontFacing", BASE, ForgeDirection.class);
            setter = GregTechInventoryAbi.set(type, META); getter = GregTechInventoryAbi.get(type, COMMON); size = GregTechInventoryAbi.size(type, COMMON);
            real = method(type, "getRealInventory", COMMON, ItemStack[].class);
            method(type, "onContentsChanged", META, void.class, int.class);
            method(type, "newMetaEntity", TYPE, nativeClass(MTE), nativeClass(TILE));
            method(type, "saveNBTData", TYPE, void.class, NBTTagCompound.class); method(type, "loadNBTData", TYPE, void.class, NBTTagCompound.class);
            method(type, "initDefaultModes", COMMON, void.class, NBTTagCompound.class);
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
            Object linked = call(base, value);
            if (linked == null || linked.getClass() != carrier || !(linked instanceof TileEntity) || call(baseMeta, linked) != value || ((Number) call(baseId, linked)).intValue() != source.id) throw gap("盔甲柜载体身份变化");
            TileEntity tile = (TileEntity) linked; World world = tile.getWorldObj();
            if (world == null) { if (!detached) throw gap("盔甲柜现场未在目标世界"); }
            else if (world.isRemote || tile.isInvalid() || world.getTileEntity(tile.xCoord, tile.yCoord, tile.zCoord) != tile || world.getBlockMetadata(tile.xCoord, tile.yCoord, tile.zCoord) != metadata) throw gap("盔甲柜现场或metadata变化");
            ItemStack item = (ItemStack) call(stack, value, 1L);
            if (item == null || item.getItem() != product || item.stackSize != 1 || item.getItemDamage() != source.id || item.hasTagCompound()) throw gap("盔甲柜成品材料身份变化");
        }
        byte currentStyle(Object value) throws IOException { return (Byte) read(style, value); }
        void actor(Object value, EntityPlayer actor) throws IOException {
            World world = value == null ? actor == null ? null : actor.worldObj : ((TileEntity) call(base, value)).getWorldObj();
            if (actor == null || player(world, actor.getUniqueID()) != actor) throw gap("盔甲柜配置actor不属于当前世界请求");
        }
        void apply(Object value, SemanticValue target, EntityPlayer actor) throws IOException {
            shape(value, false); byte wanted = style(target); if (currentStyle(value) == wanted) return; actor(value, actor);
            ForgeDirection facing = (ForgeDirection) call(front, call(base, value));
            if (facing == ForgeDirection.UNKNOWN) throw gap("盔甲柜缺少正常正面");
            boolean sneaking = actor.isSneaking(); ItemStack[] held = new ItemStack[GregTechLockerProfile.SLOTS];
            ItemStack[] original = (ItemStack[]) read(inventory, value);
            for (int slot = 0; slot < held.length; slot++) held[slot] = original[slot] == null ? null : original[slot].copy();
            for (int step = 0; step < 256 && currentStyle(value) != wanted; step++) {
                shape(value, false); actor(value, actor);
                if (actor.isSneaking() != sneaking || call(front, call(base, value)) != facing) throw gap("盔甲柜工具回放期间玩家蹲姿或正面变化");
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
