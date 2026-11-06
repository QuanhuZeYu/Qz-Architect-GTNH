package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.util.FakePlayer;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDataEndpointProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 只核精确端点的来源与正常配置ABI；数据包、历史、编号和形成状态不进入目标或门禁。 */
final class GregTechDataEndpointCodec {
    static final String ROOT = "tectech.thing.metaTileEntity.hatch.", CONNECTOR = ROOT + "MTEHatchDataConnector",
        HATCH = "gregtech.api.metatileentity.implementations.MTEHatch", DATA_ACCESS = HATCH + "DataAccess", BASIC_TANK = "gregtech.api.metatileentity.implementations.MTEBasicTank",
        TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock", META = "gregtech.api.metatileentity.MetaTileEntity",
        COMMON = "gregtech.api.metatileentity.CommonMetaTileEntity", BASE = "gregtech.api.metatileentity.BaseMetaTileEntity",
        TILE = "gregtech.api.interfaces.tileentity.IGregTechTileEntity", MTE = "gregtech.api.interfaces.metatileentity.IMetaTileEntity";
    private static final String[] TYPES = {"MTEHatchDataInput", "MTEHatchDataOutput", "MTEHatchDataItemsInput", "MTEHatchDataItemsOutput", "MTEHatchWirelessComputationOutput", "MTEHatchWirelessComputationInput"};
    private GregTechDataEndpointCodec() {}
    static String type(int id) { return id >= 15440 && id <= 15445 ? ROOT + TYPES[id - 15440] : null; }
    static boolean supported(Object prototype) { if (prototype == null) return false; for (String name : TYPES) if ((ROOT + name).equals(prototype.getClass().getName())) return true; return false; }
    static Class<?> nativeClass(String name) throws ClassNotFoundException { return Class.forName(name, false, GregTechDataEndpointCodec.class.getClassLoader()); }
    static Method method(Class<?> type, String name, String owner, Class<?> result, Class<?>... args) throws ReflectiveOperationException, IOException {
        Method method = type.getMethod(name, args); int flags = method.getModifiers();
        if (!owner.equals(method.getDeclaringClass().getName()) || method.getReturnType() != result || !Modifier.isPublic(flags) || Modifier.isStatic(flags)) throw gap("数据端点最近方法声明变化：" + name);
        return method;
    }
    static Field field(Class<?> type, String name, String owner, Class<?> result) throws ReflectiveOperationException, IOException {
        Field field = type.getField(name); int flags = field.getModifiers();
        if (!owner.equals(field.getDeclaringClass().getName()) || field.getType() != result || !Modifier.isPublic(flags) || Modifier.isStatic(flags)) throw gap("数据端点字段声明变化：" + name);
        return field;
    }
    static Object call(Method method, Object target, Object... args) throws IOException {
        try { return method.invoke(target, args); }
        catch (ReflectiveOperationException invalid) { throw new IOException("数据端点原正常调用失败：" + method.getName(), ForgeGregTechMachines.cause(invalid)); }
    }
    static Object read(Field field, Object target) throws IOException { try { return field.get(target); } catch (IllegalAccessException invalid) { throw gap("数据端点静态事实不可读：" + field.getName()); } }
    static long amount(int id, SemanticValue values) throws IOException {
        String invalid = GregTechDataEndpointProfile.INSTANCE.validate(values); if (!invalid.isEmpty()) throw gap(invalid);
        String key = GregTechDataEndpointProfile.key(id); SemanticValue value = key == null ? null : SemanticFields.get(values, key);
        if (key == null ? !values.propertyValues().isEmpty() : values.propertyValues().size() != 1 || value == null) throw gap("数据端点请求字段与型号不符");
        return value == null ? 0 : value.bits();
    }
    static final class SourceFacts {
        final Object prototype; final Class<?> type; final Object[] table; final Field registry, tierField, inventory; final Method name, size, real;
        final int id, tier, backingSlots; final String canonical;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; type = prototype.getClass();
            if (!supported(prototype) || type != nativeClass(type.getName())) throw gap("数据端点来源classSpace不符");
            name = method(type, "getMetaName", COMMON, String.class);
            registry = nativeClass("gregtech.api.GregTechAPI").getField("METATILEENTITIES"); int flags = registry.getModifiers(); Object registered = registry.get(null);
            if (!registry.getDeclaringClass().getName().equals("gregtech.api.GregTechAPI") || !Modifier.isPublic(flags) || !Modifier.isStatic(flags) || !Modifier.isFinal(flags) || registry.getType() != nativeClass("[Lgregtech.api.interfaces.metatileentity.IMetaTileEntity;") || !(registered instanceof Object[])) throw gap("数据端点注册表声明变化");
            table = (Object[]) registered; int found = -1;
            for (int index = 0; index < table.length; index++) if (table[index] == prototype) { if (found >= 0) throw gap("数据端点注册原型不唯一"); found = index; }
            id = found; canonical = GregTechDataEndpointProfile.canonical(id); tier = GregTechDataEndpointProfile.tier(id);
            if (canonical == null || !type.getName().equals(type(id)) || !canonical.equals(call(name, prototype))) throw gap("数据端点不属于已核六个注册成品");
            tierField = field(type, "mTier", TIERED, byte.class); inventory = field(type, "mInventory", COMMON, ItemStack[].class);
            if (!Modifier.isFinal(tierField.getModifiers()) || !Modifier.isFinal(inventory.getModifiers())) throw gap("数据端点tier或backing不再固定");
            backingSlots = id == 15442 ? 16 : 0; size = GregTechInventoryAbi.size(type, id == 15442 ? type.getName() : COMMON);
            real = method(type, "getRealInventory", COMMON, ItemStack[].class); layout(prototype);
        }
        void published() throws IOException {
            if (read(registry, null) != table || table[id] != prototype || !canonical.equals(call(name, prototype)) || ((Byte) read(tierField, prototype)).intValue() != tier) throw gap("数据端点固定来源事实失效");
        }
        void definition(ForgeGregTechMachines.Definition definition, Object binding) throws IOException {
            published();
            if (definition == null || definition.prototype() != prototype || definition.id != id || !canonical.equals(definition.nativeCanonical) || definition.pipe || definition.circuitSlot != -1 || definition.profiles.binding(GregTechDataEndpointProfile.ID) != binding) throw gap("数据端点不属于本用途固定Definition");
        }
        void layout(Object value) throws IOException {
            if (value == null || value.getClass() != type || !(value instanceof IInventory) || !canonical.equals(call(name, value)) || ((Integer) call(size, value)).intValue() != 0 || ((Byte) read(tierField, value)).intValue() != tier) throw gap("数据端点来源不再为固定零槽布局");
            Object array = read(inventory, value);
            if (!(array instanceof ItemStack[]) || ((ItemStack[]) array).length != backingSlots || call(real, value) != array) throw gap("数据端点固定backing形状不符");
            // 15442的16槽仅为父构造残留。异常实物必须保护性拒绝，不能按零槽静默清除。
            for (ItemStack item : (ItemStack[]) array) if (item != null) throw gap("数据端点隐藏backing含真实物品，零槽操作不能忽略或清除它们");
        }
    }
    static final class OperationFacts {
        final SourceFacts source; final Class<?> carrier; final Method base, baseMeta, baseId, stack, baseType, setter, getter;
        final Field request; final Item product; final String productName; final int productId, metadata;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source; Class<?> type = source.type; String parent = source.id == 15442 ? DATA_ACCESS : source.id == 15444 ? type(15441) : source.id == 15445 ? type(15440) : CONNECTOR;
            if (type.getSuperclass() != nativeClass(parent) || nativeClass(CONNECTOR).getSuperclass() != nativeClass(HATCH) || nativeClass(DATA_ACCESS).getSuperclass() != nativeClass(HATCH) || nativeClass(HATCH).getSuperclass() != nativeClass(BASIC_TANK) || nativeClass(BASIC_TANK).getSuperclass() != nativeClass(TIERED)) throw gap("数据端点固定父链变化");
            base = method(type, "getBaseMetaTileEntity", META, nativeClass(TILE)); carrier = nativeClass(BASE);
            baseMeta = method(carrier, "getMetaTileEntity", BASE, nativeClass(MTE)); baseId = method(carrier, "getMetaTileID", BASE, int.class);
            baseType = method(type, "getTileEntityBaseType", TIERED, byte.class); stack = method(type, "getStackForm", META, ItemStack.class, long.class);
            method(type, "initDefaultModes", COMMON, void.class, NBTTagCompound.class);
            method(type, "newMetaEntity", type.getName(), nativeClass(META), nativeClass(TILE));
            String storage = source.id == 15442 ? type.getName() : source.id == 15445 ? type(15445) : source.id == 15441 || source.id == 15444 ? type(15441) : CONNECTOR;
            method(type, "saveNBTData", storage, void.class, NBTTagCompound.class); method(type, "loadNBTData", storage, void.class, NBTTagCompound.class);
            if (source.id == 15445) {
                request = field(type, "requiredComputation", type(15445), long.class);
                setter = method(type, "setRequiredComputation", type(15445), void.class, long.class); getter = method(type, "getRequiredComputation", type(15445), long.class);
            } else if (source.id == 15441 || source.id == 15444) {
                request = field(type, "requestedComputation", type(15441), long.class); getter = null;
                // 原265 GUI唯一写回，原字节码仅d2l+赋请求；不绕到public字段，也不构造UI。
                // 仅以能通过原double值往返的正LONG调用它，避免凭LONG字段扩张正常GUI域。
                setter = nativeClass(type(15441)).getDeclaredMethod("lambda$addUIWidgets$0", double.class); int flags = setter.getModifiers();
                if (setter.getDeclaringClass() != nativeClass(type(15441)) || setter.getReturnType() != void.class || !Modifier.isPrivate(flags) || Modifier.isStatic(flags)) throw gap("数据输出原GUI写回ABI变化");
                setter.setAccessible(true);
            } else { request = null; setter = null; getter = null; }
            if (request != null && Modifier.isFinal(request.getModifiers())) throw gap("数据端点原请求不再可配置");
            ItemStack item = (ItemStack) call(stack, source.prototype, 1L);
            if (item == null || item.stackSize != 1 || item.getItemDamage() != source.id || item.hasTagCompound() || item.getItem() == null || item.getItem().getClass() != nativeClass("gregtech.common.blocks.ItemMachines")) throw gap("数据端点缺少原注册成品");
            product = item.getItem(); productId = Item.getIdFromItem(product); productName = (String) Item.itemRegistry.getNameForObject(product);
            metadata = ((Byte) call(baseType, source.prototype)).intValue(); shape(source.prototype, true);
        }
        void shape(Object value, boolean detached) throws IOException {
            source.published(); source.layout(value);
            if (productName == null || Item.itemRegistry.getObject(productName) != product || Item.getItemById(productId) != product || ((Byte) call(baseType, value)).intValue() != metadata) throw gap("数据端点成品注册或metadata变化");
            Object linked = call(base, value);
            if (linked == null || linked.getClass() != carrier || !(linked instanceof TileEntity) || call(baseMeta, linked) != value || ((Number) call(baseId, linked)).intValue() != source.id) throw gap("数据端点原载体身份变化");
            TileEntity tile = (TileEntity) linked; World world = tile.getWorldObj();
            if (world == null) { if (!detached) throw gap("数据端点现场缺少世界"); }
            else if (world.isRemote || tile.isInvalid() || world.getTileEntity(tile.xCoord, tile.yCoord, tile.zCoord) != tile || world.getBlockMetadata(tile.xCoord, tile.yCoord, tile.zCoord) != metadata) throw gap("数据端点现场或metadata不符");
            ItemStack item = (ItemStack) call(stack, value, 1L);
            if (item == null || item.getItem() != product || item.stackSize != 1 || item.getItemDamage() != source.id || item.hasTagCompound()) throw gap("数据端点原成品材料变化");
        }
        long current(Object value) throws IOException {
            long result = request == null ? 0 : (Long) read(request, value);
            if (getter != null && ((Long) call(getter, value)).longValue() != result) throw gap("无线输入原请求getter读回不符");
            return result;
        }
        void target(SemanticValue values, Long current) throws IOException {
            long target = amount(source.id, values);
            if (source.id == 15445) {
                if (target == 0 && (current == null || current.longValue() == 0)) return;
                if (target < 1 || target > Integer.MAX_VALUE) throw gap("无线计算输入仅支持正常GUI的1..INT_MAX；旧0只能原位保持");
            } else if (source.id == 15441 || source.id == 15444) {
                if (target == 0) { if (current == null || current.longValue() == 0) return; throw gap("数据输出正常GUI不能把非零请求改回0"); }
                if (target < 0 || (long) (double) target != target) throw gap("数据输出请求不属于原GUI可表示的正double转LONG集合");
            }
        }
        long initial() { return source.id == 15445 ? 10000L : 0L; }
        void actor(Object value, EntityPlayer actor) throws IOException {
            World world = value == null ? actor == null ? null : actor.worldObj : ((TileEntity) call(base, value)).getWorldObj();
            if (world == null || world.isRemote || !(actor instanceof EntityPlayerMP) || actor instanceof FakePlayer || actor.worldObj != world || actor.isDead || !actor.isEntityAlive() || !world.playerEntities.contains(actor)) throw gap("数据端点配置需要目标世界的真实请求玩家");
            int matches = 0;
            for (Object entry : world.playerEntities) if (entry instanceof EntityPlayer && actor.getUniqueID().equals(((EntityPlayer) entry).getUniqueID())) matches++;
            if (matches != 1) throw gap("数据端点请求玩家身份不唯一");
        }
        void apply(Object value, SemanticValue values, EntityPlayer actor) throws IOException {
            shape(value, false); long wanted = amount(source.id, values), before = current(value); target(values, before);
            if (before == wanted) return; actor(value, actor);
            if (source.id == 15445) call(setter, value, wanted);
            else if (setter != null) call(setter, value, (double) wanted);
            shape(value, false);
            if (current(value) != wanted) throw gap("数据端点正常GUI配置回调完整读回不符");
            ((IInventory) value).markDirty();
        }
    }
    static ForgeBlockContent.HostEncodingGap gap(String detail) { return new ForgeBlockContent.HostEncodingGap(detail); }
}
