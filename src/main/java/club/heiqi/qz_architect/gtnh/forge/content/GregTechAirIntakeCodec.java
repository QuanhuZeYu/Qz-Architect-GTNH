package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAirIntakeProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 本族来源身份独立于正常供给ABI；世界选择只作用于正差新流体，不重判已经合法持有的来源。 */
final class GregTechAirIntakeCodec {
    static final String PREFIX = "gtPlusPlus.xmod.gregtech.api.metatileentity.implementations.", AIR = PREFIX + "MTEHatchAirIntake",
        EXTREME = PREFIX + "MTEHatchAirIntakeExtreme", ATMOSPHERE = PREFIX + "MTEHatchAirIntakeAtmosphere", GENERATOR = PREFIX + "MTEHatchFluidGenerator",
        INPUT = "gregtech.api.metatileentity.implementations.MTEHatchInput", HATCH = "gregtech.api.metatileentity.implementations.MTEHatch",
        TANK = "gregtech.api.metatileentity.implementations.MTEBasicTank", TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock",
        META = "gregtech.api.metatileentity.MetaTileEntity", COMMON = "gregtech.api.metatileentity.CommonMetaTileEntity",
        BASE = "gregtech.api.metatileentity.BaseMetaTileEntity", TILE = "gregtech.api.interfaces.tileentity.IGregTechTileEntity",
        MTE = "gregtech.api.interfaces.metatileentity.IMetaTileEntity";
    private GregTechAirIntakeCodec() {}
    static String type(int id) { return id == 861 ? AIR : id == 31070 ? EXTREME : id == 32765 ? ATMOSPHERE : null; }
    static String[] ancestors(String type) { return AIR.equals(type) ? new String[] {AIR, GENERATOR, INPUT, HATCH, TANK, TIERED, META, COMMON}
        : new String[] {type, AIR, GENERATOR, INPUT, HATCH, TANK, TIERED, META, COMMON}; }
    static Class<?> nativeClass(String name) throws ClassNotFoundException { return Class.forName(name, false, GregTechAirIntakeCodec.class.getClassLoader()); }
    static Method method(Class<?> type, String name, String owner, Class<?> result, Class<?>... args) throws ReflectiveOperationException, IOException {
        Method method = type.getMethod(name, args); int flags = method.getModifiers();
        if (!owner.equals(method.getDeclaringClass().getName()) || method.getReturnType() != result || !Modifier.isPublic(flags) || Modifier.isStatic(flags)) throw gap("进气仓最近方法声明变化：" + name); return method;
    }
    static Field field(Class<?> type, String name, String owner, Class<?> result, boolean isFinal) throws ReflectiveOperationException, IOException {
        Field field = type.getField(name); int flags = field.getModifiers();
        if (!owner.equals(field.getDeclaringClass().getName()) || field.getType() != result || !Modifier.isPublic(flags) || Modifier.isStatic(flags) || Modifier.isFinal(flags) != isFinal) throw gap("进气仓公开字段声明变化：" + name); return field;
    }
    static Object call(Method method, Object target, Object... args) throws IOException {
        try { return method.invoke(target, args); } catch (ReflectiveOperationException | RuntimeException failure) { throw new IOException("进气仓正常调用失败：" + method.getName(), ForgeGregTechMachines.cause(failure)); }
    }
    static Object read(Field field, Object target) throws IOException { try { return field.get(target); } catch (IllegalAccessException failure) { throw new IOException("进气仓字段读取失败：" + field.getName(), failure); } }
    static final class SourceFacts {
        final Object prototype; final Class<?> type; final Field registry, tier, inventory; final Object[] table;
        final Method name, size, real, capacity; final int id; final Item display; final String displayName; final int displayId;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; type = prototype.getClass();
            if (!GregTechAirIntakeBinding.supported(prototype) || type != nativeClass(type.getName())) throw gap("进气仓exact classSpace变化");
            Class<?> ancestor = type; for (String owner : ancestors(type.getName())) { if (ancestor != nativeClass(owner)) throw gap("进气仓exact父链变化：" + owner); ancestor = ancestor.getSuperclass(); }
            registry = nativeClass("gregtech.api.GregTechAPI").getField("METATILEENTITIES"); int flags = registry.getModifiers();
            if (!registry.getDeclaringClass().getName().equals("gregtech.api.GregTechAPI") || !Modifier.isPublic(flags) || !Modifier.isStatic(flags) || !Modifier.isFinal(flags)
                || registry.getType() != nativeClass("[Lgregtech.api.interfaces.metatileentity.IMetaTileEntity;")) throw gap("进气仓注册表声明变化");
            table = (Object[]) read(registry, null); int found = -1;
            for (int candidate : new int[] {861, 31070, 32765}) if (candidate < table.length && table[candidate] == prototype) { if (found >= 0) throw gap("进气仓原型重复注册"); found = candidate; }
            id = found; if (id < 0 || !type.getName().equals(type(id))) throw gap("进气仓原型不属于三个已核注册");
            tier = field(type, "mTier", TIERED, byte.class, true); inventory = field(type, "mInventory", COMMON, ItemStack[].class, true);
            name = method(type, "getMetaName", COMMON, String.class); size = GregTechInventoryAbi.size(type, COMMON); real = method(type, "getRealInventory", COMMON, ItemStack[].class);
            capacity = method(type, "getCapacity", type.getName(), int.class);
            String[] indices = {"getInputSlot", "getOutputSlot", "getStackDisplaySlot"};
            for (int slot = 0; slot < indices.length; slot++) if (!Integer.valueOf(slot).equals(call(method(type, indices[slot], TANK, int.class), prototype))) throw gap("进气仓来源输入/输出/显示槽号变化");
            Class<?> list = nativeClass("gregtech.api.enums.ItemList"); Object displayValue = list.getField("Display_Fluid").get(null);
            display = (Item) call(method(list, "getItem", list.getName(), Item.class), displayValue);
            displayName = display == null ? null : (String) Item.itemRegistry.getNameForObject(display); displayId = Item.getIdFromItem(display);
            if (displayName == null) throw gap("进气仓原生显示项未注册"); shape(prototype);
        }
        void published() throws IOException { if (read(registry, null) != table || table[id] != prototype || Item.itemRegistry.getObject(displayName) != display || Item.getItemById(displayId) != display) throw gap("进气仓固定注册代际变化"); }
        void definition(ForgeGregTechMachines.Definition definition) throws IOException {
            published(); if (definition == null || definition.prototype() != prototype || definition.id != id || definition.pipe || definition.circuitSlot != -1 || !GregTechAirIntakeProfile.machine(id).equals(definition.nativeCanonical)) throw gap("进气仓Definition不属于本次固定原型");
        }
        ItemStack[] shape(Object meta) throws IOException {
            published(); int slots = meta == prototype ? 4 : 3;
            if (meta == null || meta.getClass() != type || !(meta instanceof IInventory) || !Integer.valueOf(slots).equals(call(size, meta))
                || !GregTechAirIntakeProfile.machine(id).equals(call(name, meta)) || ((Byte) read(tier, meta)).intValue() != GregTechAirIntakeProfile.tier(id)
                || !Integer.valueOf(GregTechAirIntakeProfile.capacity(id)).equals(call(capacity, meta))) throw gap("进气仓本地4原型/3现场、命名、tier或容量变化");
            Object items = read(inventory, meta); if (!(items instanceof ItemStack[]) || ((ItemStack[]) items).length != slots || call(real, meta) != items) throw gap("进气仓普通库存与真实backing不一致");
            ItemStack[] backing = (ItemStack[]) items; if (backing[2] != null && backing[2].getItem() != display || slots == 4 && backing[3] != null) throw gap("进气仓显示槽或原型额外槽含未解释真物"); return backing;
        }
        void physical(NBTTagCompound raw, NBTTagCompound physical) {
            NBTTagList items = raw.getTagList("Inventory", 10), output = new NBTTagList();
            for (int i = 0; i < items.tagCount(); i++) { NBTTagCompound item = items.getCompoundTagAt(i); if (item.hasKey("IntSlot", 3) && item.getInteger("IntSlot") >= 0 && item.getInteger("IntSlot") <= 1) output.appendTag(item.copy()); }
            physical.setTag("Inventory", output);
        }
        void source(NBTTagCompound raw, int slots) throws IOException {
            published(); if (slots != 3) throw gap("进气仓来源须保留现场三个槽号");
            if (raw.hasKey("Inventory") && !raw.hasKey("Inventory", 9)) throw gap("进气仓来源Inventory不是列表");
            NBTTagList items = raw.hasKey("Inventory", 9) ? (NBTTagList) raw.getTag("Inventory") : new NBTTagList();
            if (items.tagCount() > 0 && items.func_150303_d() != 10) throw gap("进气仓Inventory包含非compound条目"); boolean[] seen = new boolean[3];
            for (int i = 0; i < items.tagCount(); i++) {
                NBTTagCompound item = items.getCompoundTagAt(i); if (!item.hasKey("IntSlot", 3)) throw gap("进气仓来源缺少INT槽号"); int slot = item.getInteger("IntSlot");
                if (slot < 0 || slot >= 3 || seen[slot]) throw gap("进气仓来源槽号重复或含未解释的额外真物"); seen[slot] = true;
                ItemStack stack = ItemStack.loadItemStackFromNBT(item);
                if (slot == 2 && (stack == null || stack.getItem() != display) || slot < 2 && stack != null && stack.getItem() == display) throw gap("进气仓显示项与真实槽混用");
            }
        }
    }
    static final class OperationFacts {
        final SourceFacts source; final Class<?> carrier; final Method base, baseMeta, baseId, baseType, getter, stackLimit, inputAllowed;
        final Field fluid, gasField, fluidField, dimension, airField, netherField, toxicField; final Object airMaterial, netherMaterial, toxicMaterial; final Method gas;
        final Fluid air, nether, toxic; final Item product; final String productName; final int productId, metadata;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source; Class<?> type = source.type;
            method(type, "newMetaEntity", type.getName(), nativeClass(META), nativeClass(TILE));
            method(type, "saveNBTData", GENERATOR, void.class, NBTTagCompound.class); method(type, "loadNBTData", GENERATOR, void.class, NBTTagCompound.class);
            method(type, "initDefaultModes", INPUT, void.class, NBTTagCompound.class);
            method(type, "getInputSlot", TANK, int.class); method(type, "getOutputSlot", TANK, int.class); method(type, "getStackDisplaySlot", TANK, int.class);
            if (!Integer.valueOf(0).equals(call(type.getMethod("getInputSlot"), source.prototype)) || !Integer.valueOf(1).equals(call(type.getMethod("getOutputSlot"), source.prototype)) || !Integer.valueOf(2).equals(call(type.getMethod("getStackDisplaySlot"), source.prototype))) throw gap("进气仓容器输入/输出/显示布局变化");
            method(type, "isValidSlot", TANK, boolean.class, int.class); getter = GregTechInventoryAbi.get(type, COMMON); GregTechInventoryAbi.set(type, META);
            stackLimit = method(type, "getStackSizeLimit", MTE, int.class, int.class, ItemStack.class); method(type, "getSlotLimit", MTE, int.class, int.class);
            fluid = field(type, "mFluid", TANK, FluidStack.class, false);
            for (String method : new String[] {"canTankBeFilled", "canTankBeEmptied"}) if (!Boolean.TRUE.equals(call(method(type, method, INPUT, boolean.class), source.prototype))) throw gap("进气仓原单罐填排能力变化");
            if (!Boolean.FALSE.equals(call(method(type, "doesEmptyContainers", GENERATOR, boolean.class), source.prototype)) || !Boolean.TRUE.equals(call(method(type, "doesFillContainers", GENERATOR, boolean.class), source.prototype))) throw gap("进气仓原容器流向变化");
            method(type, "fill", GENERATOR, int.class, FluidStack.class, boolean.class); method(type, "getFluidToGenerate", AIR, Fluid.class);
            inputAllowed = method(type, "isFluidInputAllowed", GENERATOR, boolean.class, FluidStack.class);
            method(type, "drain", TANK, FluidStack.class, int.class, boolean.class); method(type, "setFillableStack", TANK, FluidStack.class, FluidStack.class);
            if (!Boolean.FALSE.equals(call(method(type, "isDrainableStackSeparate", TANK, boolean.class), source.prototype))) throw gap("进气仓不再是同一持液槽");
            base = method(type, "getBaseMetaTileEntity", META, nativeClass(TILE)); carrier = nativeClass(BASE);
            baseMeta = method(carrier, "getMetaTileEntity", BASE, nativeClass(MTE)); baseId = method(carrier, "getMetaTileID", BASE, int.class); baseType = method(type, "getTileEntityBaseType", TIERED, byte.class);
            Class<?> materials = nativeClass("gregtech.api.enums.Materials"); airField = materialField(materials, "Air"); netherField = materialField(materials, "NetherAir"); toxicField = materialField(materials, "ToxicAir");
            airMaterial = read(airField, null); netherMaterial = read(netherField, null); toxicMaterial = read(toxicField, null);
            gasField = field(materials, "mGas", materials.getName(), Fluid.class, false); fluidField = field(materials, "mFluid", materials.getName(), Fluid.class, false); gas = method(materials, "getGas", materials.getName(), FluidStack.class, long.class);
            FluidStack airStack = (FluidStack) call(gas, airMaterial, 1L); air = airStack == null ? null : airStack.getFluid(); nether = (Fluid) read(fluidField, netherMaterial); toxic = (Fluid) read(gasField, toxicMaterial);
            dimension = nativeClass("toxiceverglades.dimension.DimensionEverglades").getField("DIMID"); int flags = dimension.getModifiers();
            if (dimension.getDeclaringClass() != nativeClass("toxiceverglades.dimension.DimensionEverglades") || dimension.getType() != int.class || !Modifier.isPublic(flags) || !Modifier.isStatic(flags)) throw gap("进气仓毒性维度入口变化");
            ItemStack stack = (ItemStack) call(method(type, "getStackForm", META, ItemStack.class, long.class), source.prototype, 1L);
            if (stack == null || stack.stackSize != 1 || stack.getItemDamage() != source.id || stack.hasTagCompound() || stack.getItem() == null || stack.getItem().getClass() != nativeClass("gregtech.common.blocks.ItemMachines")) throw gap("进气仓空机材料身份变化");
            product = stack.getItem(); productName = (String) Item.itemRegistry.getNameForObject(product); productId = Item.getIdFromItem(product); metadata = ((Byte) call(baseType, source.prototype)).intValue(); shape(source.prototype, true);
        }
        void definition(ForgeGregTechMachines.Definition definition) throws IOException {
            source.definition(definition); ItemStack item = definition.stack();
            if (definition.baseType != metadata || item.getItem() != product || item.getItemDamage() != source.id || item.stackSize != 1 || item.hasTagCompound()) throw gap("进气仓固定成品Definition变化");
        }
        void shape(Object meta, boolean prototypeRole) throws IOException {
            ItemStack[] items = source.shape(meta);
            if (productName == null || Item.itemRegistry.getObject(productName) != product || Item.getItemById(productId) != product || ((Byte) call(baseType, meta)).intValue() != metadata) throw gap("进气仓固定物品注册或metadata变化");
            for (int slot = 0; slot < items.length; slot++) if (call(getter, meta, slot) != items[slot]) throw gap("进气仓普通getter与真实backing不一致");
            Object linked = call(base, meta); if (linked == null || linked.getClass() != carrier || !(linked instanceof TileEntity) || call(baseMeta, linked) != meta || !Integer.valueOf(source.id).equals(call(baseId, linked))) throw gap("进气仓载体身份变化");
            TileEntity tile = (TileEntity) linked; World world = tile.getWorldObj();
            if (prototypeRole) { if (meta != source.prototype) throw gap("进气仓原型角色不能用于现场"); }
            else if (world == null || world.isRemote || tile.isInvalid() || world.getTileEntity(tile.xCoord, tile.yCoord, tile.zCoord) != tile || world.getBlockMetadata(tile.xCoord, tile.yCoord, tile.zCoord) != metadata) throw gap("进气仓操作现场或metadata变化");
        }
        private static Field materialField(Class<?> materials, String name) throws ReflectiveOperationException, IOException {
            Field field = materials.getField(name); int flags = field.getModifiers(); if (field.getDeclaringClass() != materials || field.getType() != materials || !Modifier.isPublic(flags) || !Modifier.isStatic(flags)) throw gap("进气仓原Material入口声明变化：" + name); return field;
        }
        Fluid expected(World world) throws IOException {
            if (world == null || world.provider == null || world.isRemote) throw gap("进气仓新供液缺少目标服务端世界");
            int realm = world.provider.dimensionId; Fluid selected, current;
            if (realm == ((Integer) read(dimension, null)).intValue()) { if (read(toxicField, null) != toxicMaterial) throw gap("毒性空气Material注册代际变化"); selected = toxic; current = (Fluid) read(gasField, toxicMaterial); }
            else if (realm == -1) { if (read(netherField, null) != netherMaterial) throw gap("下界空气Material注册代际变化"); selected = nether; current = (Fluid) read(fluidField, netherMaterial); }
            else { if (read(airField, null) != airMaterial) throw gap("普通空气Material注册代际变化"); selected = air; FluidStack value = (FluidStack) call(gas, airMaterial, 1L); current = value == null ? null : value.getFluid(); }
            if (selected == null || selected != current || FluidRegistry.getFluid(selected.getName()) != selected || FluidRegistry.getFluid(selected.getID()) != selected) throw gap("进气仓目标世界自产流体不在固定身份内"); return selected;
        }
        boolean allows(Object meta, FluidStack target) throws IOException {
            // 规划只有原型角色；无世界时不调用getFluidToGenerate，更不临时替换其base/world。
            shape(meta, meta == source.prototype); if (meta == source.prototype) return true;
            FluidStack held = (FluidStack) read(fluid, meta);
            if (held != null && held.isFluidEqual(target) && held.amount >= target.amount) return true;
            TileEntity tile = (TileEntity) call(base, meta);
            return target.getFluid() == expected(tile.getWorldObj()) && Boolean.TRUE.equals(call(inputAllowed, meta, target.copy()));
        }
        ItemStack[] inventory(Object meta, TileEntity tile) throws IOException { shape(meta, false); if (call(base, meta) != tile) throw gap("进气仓库存载体变化"); return source.shape(meta); }
        int limit(Object meta, int slot, ItemStack item) throws IOException {
            int limit = ((Integer) call(stackLimit, meta, slot, item)).intValue(); if (limit <= 0 || limit > Math.min(64, item == null ? 64 : item.getMaxStackSize())) throw gap("进气仓正常容器限堆变化"); return limit;
        }
    }
    static ForgeBlockContent.HostEncodingGap gap(String reason) { return new ForgeBlockContent.HostEncodingGap(reason); }
}
