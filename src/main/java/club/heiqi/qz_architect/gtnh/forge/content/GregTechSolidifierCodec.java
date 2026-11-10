package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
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
    private static final String TIERED = ROOT + "implementations.MTETieredMachineBlock";
    private static final String HANDLER = "com.cleanroommc.modularui.utils.item.ItemStackHandler";

    private GregTechSolidifierCodec() {}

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
    /** 静态身份不依赖模具选择器、handler 或库存形状。 */
    static final class SourceFacts {
        final Object prototype; final Class<?> type; final GregTechMetaFacts.Registry registry;
        final Field tier; final int tierValue, id, placedSlots, metadata; final String canonical;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; type = prototype.getClass();
            tier = field(type, "mTier", TIERED, byte.class); tierValue = ((Number) read(tier, prototype)).intValue();
            id = GregTechSolidifierProfile.nativeId(tierValue);
            if (!java.lang.reflect.Modifier.isFinal(tier.getModifiers()) || id < 0) throw gap("凝固仓原型不属固定四款注册");
            canonical = GregTechSolidifierProfile.machine(tierValue); placedSlots = GregTechSolidifierProfile.slots(tierValue);
            registry = GregTechMetaFacts.registry(prototype, GregTechSolidifierBinding.TYPE, id, canonical, "凝固仓");
            metadata = ((Number) call(method(type, "getTileEntityBaseType", TIERED, byte.class), prototype)).intValue();
        }
        void definition(ForgeGregTechMachines.Definition definition) throws IOException {
            registry.published("凝固仓");
            if (definition == null || definition.prototype() != prototype || definition.pipe || definition.id != id
                || definition.baseType != metadata || !canonical.equals(definition.nativeCanonical)) throw gap("凝固仓来源与固定用途不符");
        }
    }
    static final class Facts {
        final SourceFacts source;
        final Object prototype; final Class<?> type; final GregTechMetaFacts.Registry registry; final GregTechMetaFacts.Carrier carrier;
        final int id, tierValue, placedSlots, metadata, productId; final String canonical, productName;
        final Item product;
        final Field tier, molds, handler;
        final Method name, size, real, get, base, setMold, matching, handlerGet;
        final List<Mold> choices;
        Facts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source; prototype = source.prototype; type = source.type; ClassLoader loader = type.getClassLoader();
            if (!IInventory.class.isAssignableFrom(type)) throw gap("凝固仓缺少本地 IInventory");
            tier = source.tier; tierValue = source.tierValue; id = source.id;
            canonical = source.canonical; placedSlots = source.placedSlots; registry = source.registry;
            Field moldSlot = staticField(type, "moldSlot", GregTechSolidifierBinding.TYPE, int.class), circuitSlot = staticField(type, "circuitSlot", GregTechSolidifierBinding.TYPE, int.class);

            if (moldSlot.getInt(null) != 2 || circuitSlot.getInt(null) != 3) throw gap("凝固仓 phantom/配置槽号变化");
            name = registry.name; size = GregTechInventoryAbi.size(type, COMMON);
            real = method(type, "getRealInventory", COMMON, ItemStack[].class); get = GregTechInventoryAbi.get(type, COMMON);

            carrier = GregTechMetaFacts.carrier(type); base = carrier.base;
            metadata = source.metadata;
            ItemStack body = (ItemStack) call(method(type, "getStackForm", META, ItemStack.class, long.class), prototype, 1L);
            if (body == null || body.stackSize != 1 || body.getItemDamage() != id || body.getTagCompound() != null || body.getItem() == null
                || body.getItem().getClass() != Class.forName("gregtech.common.blocks.ItemMachines", false, loader)) throw gap("凝固仓成品身份变化");
            product = body.getItem(); productId = Item.getIdFromItem(product); productName = (String) Item.itemRegistry.getNameForObject(product);
            if (productName == null) throw gap("凝固仓成品缺少命名注册身份");
            setMold = method(type, "setMold", GregTechSolidifierBinding.TYPE, void.class, ItemStack.class);
            matching = staticMethod(type, "findMatchingMold", GregTechSolidifierBinding.TYPE, ItemStack.class, ItemStack.class);
            molds = staticField(type, "solidifierMolds", GregTechSolidifierBinding.TYPE, ArrayList.class);
            Class<?> handlerType = Class.forName(HANDLER, false, loader);
            handler = field(type, "inventoryHandler", META, handlerType);
            handlerGet = method(handlerType, "getStackInSlot", HANDLER, ItemStack.class, int.class);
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
            source.definition(definition);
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
            registry.published("凝固仓");
            try {
                if (meta == null || meta.getClass() != type
                    || tier.getByte(meta) != tierValue || !canonical.equals(call(name, meta))
                    || Item.itemRegistry.getObject(productName) != product || Item.getItemById(productId) != product) throw gap("凝固仓原型、注册、成品或现场身份变化");
                int expected = meta == prototype ? 4 : placedSlots; ItemStack[] slots = (ItemStack[]) call(real, meta);
                if (slots == null || slots.length != expected || (Integer) call(size, meta) != expected) throw gap("凝固仓原型4槽/现场平方槽形状变化");
                Object view = handler.get(meta);
                if (view == null || !view.getClass().getName().equals("gregtech.common.gui.modularui.util.MTEItemStackHandler")) throw gap("凝固仓本地 GUI handler 类型变化");
                for (int slot = 0; slot < expected; slot++)
                    if (call(get, meta, slot) != slots[slot] || call(handlerGet, view, slot) != slots[slot]) throw gap("凝固仓公开槽、GUI handler 与 backing 引用不一致");
                carrier.live(meta, id, metadata, detached, "凝固仓");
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
    static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
