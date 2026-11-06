package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechSolidifierProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeInventoryCodec;
import club.heiqi.qz_architect.platform.forge.content.InventoryCapture;

/** 来源槽形状独立于操作 ABI；模板只认原生选择器的完整返回值。 */
final class GregTechSolidifierCodec {
    static final String INPUT = "gregtech.api.metatileentity.implementations.MTEHatchInput";
    private static final String ROOT = "gregtech.api.metatileentity.", COMMON = ROOT + "CommonMetaTileEntity", META = ROOT + "MetaTileEntity";
    private static final String HATCH = ROOT + "implementations.MTEHatch", TANK = ROOT + "implementations.MTEBasicTank", TIERED = ROOT + "implementations.MTETieredMachineBlock";
    private static final String INTERFACE = "gregtech.api.interfaces.metatileentity.IMetaTileEntity";
    private static final String HANDLER = "com.cleanroommc.modularui.utils.item.ItemStackHandler";
    private GregTechSolidifierCodec() {}

    static int sourceSlots(ForgeGregTechMachines.Definition definition, Object prototype, GregTechMetaBindings.Binding binding) throws IOException {
        if (definition == null || definition.prototype() != prototype || !GregTechSolidifierBinding.supported(prototype)
            || definition.profiles.binding(GregTechSolidifierProfile.ID) != binding || definition.pipe) throw gap("凝固仓来源不属本次固定 Binding");
        int tier = GregTechSolidifierProfile.tier(definition.nativeCanonical);
        if (tier < 0 || definition.id != GregTechSolidifierProfile.nativeId(tier)) throw gap("凝固仓来源缺少已核 exact 注册身份");
        return GregTechSolidifierProfile.slots(tier);
    }
    static SemanticValue capture(NBTTagCompound source, int slots) throws IOException {
        if (source.hasKey("Inventory") && !source.hasKey("Inventory", 9)) throw gap("凝固仓 Inventory 须为 compound 列表");
        NBTTagList inventory = source.getTagList("Inventory", 10);
        if (source.hasKey("Inventory", 9)) {
            NBTTagList original = (NBTTagList) source.getTag("Inventory");
            if (original.func_150303_d() != 0 && original.func_150303_d() != 10) throw gap("凝固仓 Inventory 元素须为 compound");
        }
        SemanticValue mold = SemanticValue.properties(); boolean seen = false;
        for (int at = 0; at < inventory.tagCount(); at++) {
            NBTTagCompound entry = inventory.getCompoundTagAt(at);
            if (!entry.hasKey("IntSlot", 3)) throw gap("凝固仓来源库存项缺少 INT 槽号");
            int slot = entry.getInteger("IntSlot");
            if (slot < 0 || slot >= slots || slot > GregTechSolidifierProfile.CIRCUIT_SLOT)
                throw gap("凝固仓来源包含正常 GUI/自动化不可达的 backing 物品；原资料及已知物资保留");
            if (slot != GregTechSolidifierProfile.MOLD_SLOT) continue;
            if (seen || !entry.hasKey("Count", 1) || entry.getByte("Count") != 1) throw gap("凝固仓模具须为唯一单件 BYTE 模板");
            seen = true; NBTTagCompound item = (NBTTagCompound) entry.copy(); item.removeTag("IntSlot");
            mold = item(item);
        }
        return GregTechSolidifierProfile.values(mold);
    }
    static SemanticValue item(NBTTagCompound source) throws IOException {
        if (!source.hasKey("id", 2) || !source.hasKey("Count", 1) || source.getByte("Count") != 1 || !source.hasKey("Damage", 2))
            throw gap("凝固仓模板须保留 SHORT 身份、BYTE1 数量与 SHORT damage");
        SemanticValue value = InventoryCapture.item(source);
        if (value == null) throw gap("凝固仓模板命名物品资料不完整");
        value = SemanticFields.without(value, "source");
        String problem = GregTechSolidifierProfile.moldProblem(value);
        if (!problem.isEmpty()) throw gap(problem);
        return value;
    }
    static void write(SemanticValue mold, NBTTagCompound source) throws IOException {
        NBTTagList original = source.getTagList("Inventory", 10), result = new NBTTagList();
        for (int at = 0; at < original.tagCount(); at++) {
            NBTTagCompound entry = original.getCompoundTagAt(at);
            if (!entry.hasKey("IntSlot", 3)) throw gap("凝固仓目标库存项缺少 INT 槽号");
            if (entry.getInteger("IntSlot") != GregTechSolidifierProfile.MOLD_SLOT) result.appendTag(entry.copy());
        }
        if (!mold.propertyValues().isEmpty()) {
            NBTTagCompound item = ForgeInventoryCodec.itemTag(mold);
            item.setInteger("IntSlot", GregTechSolidifierProfile.MOLD_SLOT); result.appendTag(item);
        }
        source.setTag("Inventory", result);
    }
    static final class Mold {
        final SemanticValue value; final Item item; final int itemId; final String itemName;
        Mold(ItemStack stack) throws IOException {
            value = item(stack.writeToNBT(new NBTTagCompound())); item = stack.getItem(); itemId = Item.getIdFromItem(item);
            itemName = (String) Item.itemRegistry.getNameForObject(item);
            if (itemName == null || Item.getItemById(itemId) != item) throw gap("凝固仓模具缺少稳定命名注册身份");
        }
        void registered() throws IOException {
            if (Item.itemRegistry.getObject(itemName) != item || Item.getItemById(itemId) != item) throw gap("凝固仓模具注册代际变化，需重发 Binding");
        }
    }
    static final class Facts {
        final Object prototype; final Class<?> type, baseType; final Object[] registry;
        final int id, tierValue, placedSlots, metadata, productId; final String canonical, productName;
        final Item product;
        final Field registryField, tier, molds, handler;
        final Method name, size, real, get, base, baseMeta, baseId, setMold, matching, handlerGet;
        final List<Mold> choices;
        Facts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; type = prototype.getClass(); ClassLoader loader = type.getClassLoader(); Class<?> ancestor = type;
            for (String owner : new String[] {GregTechSolidifierBinding.TYPE, INPUT, HATCH, TANK, TIERED, META, COMMON}) {
                if (ancestor != Class.forName(owner, false, loader) || ancestor != Class.forName(owner, false, GregTechSolidifierCodec.class.getClassLoader()))
                    throw gap("凝固仓父链或 classSpace 变化：" + owner);
                ancestor = ancestor.getSuperclass();
            }
            if (!IInventory.class.isAssignableFrom(type)) throw gap("凝固仓缺少本地 IInventory");
            Class<?> api = Class.forName("gregtech.api.GregTechAPI", false, loader); registryField = api.getField("METATILEENTITIES");
            field(registryField, api.getName(), Class.forName("[L" + INTERFACE + ";", false, loader), true, true);
            registry = (Object[]) registryField.get(null); int found = -1;
            for (int candidate = 31781; candidate <= 31784; candidate++) if (registry.length > candidate && registry[candidate] == prototype) {
                if (found >= 0) throw gap("凝固仓原型重复注册"); found = candidate;
            }
            if (found < 0) throw gap("凝固仓原型不属已核四款注册");
            id = found; tierValue = id - 31781 + 5; canonical = GregTechSolidifierProfile.machine(tierValue); placedSlots = GregTechSolidifierProfile.slots(tierValue);
            tier = type.getField("mTier"); field(tier, TIERED, byte.class, false, true);
            Field moldSlot = type.getField("moldSlot"), circuitSlot = type.getField("circuitSlot");
            field(moldSlot, GregTechSolidifierBinding.TYPE, int.class, true, true); field(circuitSlot, GregTechSolidifierBinding.TYPE, int.class, true, true);
            if (moldSlot.getInt(null) != 2 || circuitSlot.getInt(null) != 3) throw gap("凝固仓 phantom/配置槽号变化");
            name = owned(type, "getMetaName", COMMON, String.class, false); size = GregTechInventoryAbi.size(type, COMMON);
            real = owned(type, "getRealInventory", COMMON, ItemStack[].class, false); get = GregTechInventoryAbi.get(type, COMMON); GregTechInventoryAbi.set(type, META);
            inventoryMethod(type, "isItemValidForSlot", "func_94041_b", GregTechSolidifierBinding.TYPE, boolean.class, int.class, ItemStack.class);
            inventoryMethod(type, "getInventoryStackLimit", "func_70297_j_", COMMON, int.class);
            owned(type, "isValidSlot", GregTechSolidifierBinding.TYPE, boolean.class, false, int.class);
            owned(type, "getCircuitSlot", GregTechSolidifierBinding.TYPE, int.class, false);
            owned(type, "allowSelectCircuit", GregTechSolidifierBinding.TYPE, boolean.class, false);
            owned(type, "getInputSlot", TANK, int.class, false); owned(type, "getOutputSlot", TANK, int.class, false);
            owned(type, "saveNBTData", INPUT, void.class, false, NBTTagCompound.class); owned(type, "loadNBTData", INPUT, void.class, false, NBTTagCompound.class);
            owned(type, "initDefaultModes", INPUT, void.class, false, NBTTagCompound.class);
            Class<?> tile = Class.forName("gregtech.api.interfaces.tileentity.IGregTechTileEntity", false, loader);
            owned(type, "newMetaEntity", GregTechSolidifierBinding.TYPE, Class.forName(META, false, loader), false, tile);
            base = owned(type, "getBaseMetaTileEntity", META, tile, false); baseType = Class.forName(ROOT + "BaseMetaTileEntity", false, loader);
            baseMeta = owned(baseType, "getMetaTileEntity", baseType.getName(), Class.forName(INTERFACE, false, loader), false);
            baseId = owned(baseType, "getMetaTileID", baseType.getName(), int.class, false);
            metadata = ((Byte) call(owned(type, "getTileEntityBaseType", TIERED, byte.class, false), prototype)).intValue();
            ItemStack body = (ItemStack) call(owned(type, "getStackForm", META, ItemStack.class, false, long.class), prototype, 1L);
            if (body == null || body.stackSize != 1 || body.getItemDamage() != id || body.getTagCompound() != null || body.getItem() == null
                || body.getItem().getClass() != Class.forName("gregtech.common.blocks.ItemMachines", false, loader)) throw gap("凝固仓成品身份变化");
            product = body.getItem(); productId = Item.getIdFromItem(product); productName = (String) Item.itemRegistry.getNameForObject(product);
            if (productName == null) throw gap("凝固仓成品缺少命名注册身份");
            setMold = owned(type, "setMold", GregTechSolidifierBinding.TYPE, void.class, false, ItemStack.class);
            matching = owned(type, "findMatchingMold", GregTechSolidifierBinding.TYPE, ItemStack.class, true, ItemStack.class);
            molds = type.getField("solidifierMolds"); field(molds, GregTechSolidifierBinding.TYPE, ArrayList.class, true, true);
            Class<?> handlerType = Class.forName(HANDLER, false, loader);
            handler = type.getField("inventoryHandler"); field(handler, META, handlerType, false, true);
            handlerGet = owned(handlerType, "getStackInSlot", HANDLER, ItemStack.class, false, int.class);
            List<Mold> frozen = new ArrayList<>();
            for (Object value : (ArrayList<?>) molds.get(null)) {
                if (!(value instanceof ItemStack) || ((ItemStack) value).stackSize != 1) throw gap("凝固仓原生选择器包含非单件模板");
                ItemStack nativeMold = (ItemStack) value; Mold mold = new Mold(nativeMold);
                ItemStack selected = (ItemStack) call(matching, null, nativeMold.copy());
                if (selected == null || !mold.value.equals(item(selected.writeToNBT(new NBTTagCompound()))))
                    throw gap("凝固仓选择器与 findMatchingMold 返回值不一致");
                frozen.add(mold);
            }
            if (frozen.isEmpty()) throw gap("凝固仓原生选择器没有可用模板");
            choices = Collections.unmodifiableList(frozen); shape(prototype, true);
        }
        void definition(ForgeGregTechMachines.Definition definition) throws IOException {
            if (definition.prototype() != prototype || definition.id != id || definition.baseType != metadata || !canonical.equals(definition.nativeCanonical))
                throw gap("凝固仓 Definition 与固定原型事实不符");
            ItemStack body = definition.stack();
            if (body.getItem() != product || body.getItemDamage() != id || body.stackSize != 1 || body.getTagCompound() != null) throw gap("凝固仓固定成品引用变化");
        }
        void catalog() throws IOException {
            try {
                ArrayList<?> nativeMolds = (ArrayList<?>) molds.get(null);
                if (nativeMolds.size() != choices.size()) throw gap("凝固仓选择器已变化，需重发 Binding");
                for (int at = 0; at < choices.size(); at++) {
                    Mold choice = choices.get(at); choice.registered(); Object current = nativeMolds.get(at);
                    if (!(current instanceof ItemStack) || !choice.value.equals(item(((ItemStack) current).writeToNBT(new NBTTagCompound()))))
                        throw gap("凝固仓完整模板已变化，需重发 Binding");
                }
            } catch (IllegalAccessException failure) { throw new IOException("读取凝固仓选择器失败", failure); }
        }
        ItemStack stack(SemanticValue value) throws IOException {
            String problem = GregTechSolidifierProfile.moldProblem(value); if (!problem.isEmpty()) throw gap(problem); catalog();
            if (value.propertyValues().isEmpty()) return null;
            for (Mold choice : choices) if (choice.value.equals(value)) {
                ItemStack stack = ItemStack.loadItemStackFromNBT(ForgeInventoryCodec.itemTag(value));
                if (stack == null || stack.getItem() != choice.item || !value.equals(item(stack.writeToNBT(new NBTTagCompound())))) throw gap("凝固仓完整模板无法无损恢复");
                ItemStack selected = (ItemStack) call(matching, null, stack.copy());
                if (selected == null || !value.equals(item(selected.writeToNBT(new NBTTagCompound())))) throw gap("凝固仓模板不是当前原生选择器完整返回值");
                return stack;
            }
            throw gap("凝固仓模板不在本次固定原生正常选模具域内");
        }
        ItemStack[] shape(Object meta, boolean detached) throws IOException {
            try {
                if (registryField.get(null) != registry || registry.length <= id || registry[id] != prototype || meta == null || meta.getClass() != type
                    || tier.getByte(meta) != tierValue || !canonical.equals(call(name, meta))
                    || Item.itemRegistry.getObject(productName) != product || Item.getItemById(productId) != product) throw gap("凝固仓原型、注册、成品或现场身份变化");
                int expected = meta == prototype ? 4 : placedSlots; ItemStack[] slots = (ItemStack[]) call(real, meta);
                if (slots == null || slots.length != expected || (Integer) call(size, meta) != expected) throw gap("凝固仓原型4槽/现场平方槽形状变化");
                Object view = handler.get(meta);
                if (view == null || !view.getClass().getName().equals("gregtech.common.gui.modularui.util.MTEItemStackHandler")) throw gap("凝固仓本地 GUI handler 类型变化");
                for (int slot = 0; slot < expected; slot++)
                    if (call(get, meta, slot) != slots[slot] || call(handlerGet, view, slot) != slots[slot]) throw gap("凝固仓公开槽、GUI handler 与 backing 引用不一致");
                Object carrier = call(base, meta);
                if (carrier == null || carrier.getClass() != baseType || call(baseMeta, carrier) != meta || (Integer) call(baseId, carrier) != id) throw gap("凝固仓本地 MTE 与载体引用变化");
                TileEntity tile = (TileEntity) carrier;
                if (tile.getWorldObj() == null) { if (!detached) throw gap("凝固仓现场缺少服务端世界"); }
                else if (tile.getWorldObj().isRemote || tile.getWorldObj().getTileEntity(tile.xCoord, tile.yCoord, tile.zCoord) != tile
                    || tile.getWorldObj().getBlockMetadata(tile.xCoord, tile.yCoord, tile.zCoord) != metadata) throw gap("凝固仓现场世界或 metadata 变化");
                return slots;
            } catch (IllegalAccessException failure) { throw new IOException("读取凝固仓固定事实失败", failure); }
        }
        void apply(Object meta, SemanticValue value) throws IOException {
            ItemStack selected = stack(value); ItemStack[] before = shape(meta, false); ItemStack[] retained = new ItemStack[before.length];
            for (int slot = 0; slot < before.length; slot++) retained[slot] = before[slot] == null ? null : before[slot].copy();
            // 该公开入口按原生选择器归一模板，同时更新 handler、backing 并 markDirty。写后异常由共同施工交 UNKNOWN。
            call(setMold, meta, selected); ItemStack[] after = shape(meta, false);
            if (!ItemStack.areItemStacksEqual(selected, after[2])) throw new IOException("凝固仓 setMold 后完整模板读回不符");
            for (int slot = 0; slot < after.length; slot++) if (slot != 2 && !ItemStack.areItemStacksEqual(retained[slot], after[slot]))
                throw new IOException("凝固仓 setMold 改变其它真实库存或电路配置");
        }
    }
    private static void field(Field value, String owner, Class<?> type, boolean global, boolean immutable) throws IOException {
        int flags = value.getModifiers();
        if (!value.getDeclaringClass().getName().equals(owner) || value.getType() != type || !Modifier.isPublic(flags)
            || Modifier.isStatic(flags) != global || Modifier.isFinal(flags) != immutable) throw gap("凝固仓字段最近声明变化：" + value.getName());
    }
    private static Method inventoryMethod(Class<?> type, String mcp, String srg, String owner, Class<?> result, Class<?>... arguments) throws ReflectiveOperationException, IOException {
        try { return owned(type, mcp, owner, result, false, arguments); }
        catch (NoSuchMethodException unavailable) { return owned(type, srg, owner, result, false, arguments); }
    }
    private static Method owned(Class<?> type, String name, String owner, Class<?> result, boolean global, Class<?>... arguments) throws ReflectiveOperationException, IOException {
        Method value = type.getMethod(name, arguments); int flags = value.getModifiers();
        if (!value.getDeclaringClass().getName().equals(owner) || value.getReturnType() != result || !Modifier.isPublic(flags) || Modifier.isStatic(flags) != global)
            throw gap("凝固仓公开 ABI 最近声明变化：" + name);
        return value;
    }
    static Object call(Method method, Object target, Object... arguments) throws IOException {
        try { return method.invoke(target, arguments); }
        catch (ReflectiveOperationException | RuntimeException failure) { throw new IOException("凝固仓原生调用失败：" + method.getName(), ForgeGregTechMachines.cause(failure)); }
    }
    static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
