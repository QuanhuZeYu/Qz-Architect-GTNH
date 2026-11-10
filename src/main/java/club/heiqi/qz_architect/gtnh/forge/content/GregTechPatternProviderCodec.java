package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechPatternProviderProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeInventoryCodec;
import club.heiqi.qz_architect.platform.forge.content.InventoryCapture;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;

/** exact五型的固定原生事实；库存、真实物品与配方合法性分别在各自边界核验。 */
final class GregTechPatternProviderCodec {
    private static final String COMMON = "gregtech.api.metatileentity.CommonMetaTileEntity", META = "gregtech.api.metatileentity.MetaTileEntity";
    private static final String TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock";
    static final String INPUT = "gregtech.api.metatileentity.implementations.MTEHatchInputBus";

    private GregTechPatternProviderCodec() {}

    /** 注册型号和静态等级独立于样板、配方与库存操作能力。 */
    static class AppearanceFacts {
        final Object prototype; final GregTechMetaFacts.Registry registry; final Class<?> type;
        final Field tierField; final Method name; final int tier, slots, id, metadata, itemId;
        final String canonical, itemName; final Item machineItem;
        AppearanceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; type = prototype.getClass(); ClassLoader loader = type.getClassLoader();
            tierField = field(type, "mTier", TIERED, byte.class);
            if (!java.lang.reflect.Modifier.isFinal(tierField.getModifiers())) throw gap("样板供应仓等级不是 final 事实");
            tier = tierField.getByte(prototype); slots = GregTechPatternProviderProfile.slots(tier); id = GregTechPatternProviderProfile.nativeId(tier);
            canonical = GregTechPatternProviderProfile.machine(tier);
            if (slots < 0 || canonical == null) throw gap("样板供应仓只支持IV..UHV五型");
            registry = GregTechMetaFacts.registry(prototype, GregTechPatternProviderBinding.TYPE, id, canonical, "样板供应仓"); name = registry.name;
            metadata = (Byte) call(method(type, "getTileEntityBaseType", TIERED, byte.class), prototype);
            ItemStack form = (ItemStack) call(method(type, "getStackForm", META, ItemStack.class, long.class), prototype, 1L);
            if (form == null || form.getItem() == null || form.stackSize != 1 || form.getItemDamage() != id || form.getTagCompound() != null
                || form.getItem().getClass() != Class.forName("gregtech.common.blocks.ItemMachines", false, loader)) throw gap("样板供应仓成品引用与exact ID不符");
            machineItem = form.getItem(); itemId = Item.getIdFromItem(machineItem); itemName = (String) Item.itemRegistry.getNameForObject(machineItem);
            if (itemName == null) throw gap("样板供应仓成品没有命名身份"); published();
        }
        AppearanceFacts(AppearanceFacts fixed) {
            prototype = fixed.prototype; registry = fixed.registry; type = fixed.type; tierField = fixed.tierField; name = fixed.name;
            tier = fixed.tier; slots = fixed.slots; id = fixed.id; metadata = fixed.metadata; itemId = fixed.itemId;
            canonical = fixed.canonical; itemName = fixed.itemName; machineItem = fixed.machineItem;
        }
        void published() throws IOException {
            registry.published("样板供应仓");
            try {
                if (tierField.getByte(prototype) != tier || !canonical.equals(call(name, prototype))
                    || Item.itemRegistry.getObject(itemName) != machineItem || Item.getItemById(itemId) != machineItem
                    || !itemName.equals(Item.itemRegistry.getNameForObject(machineItem))) throw gap("样板供应仓固定原型、注册表或成品引用变化");
            } catch (IllegalAccessException failure) { throw new IOException("样板供应仓固定事实读取失败", failure); }
        }
        void definition(ForgeGregTechMachines.Definition definition) throws IOException {
            if (definition.prototype() != prototype || definition.pipe || definition.id != id || definition.baseType != metadata || !canonical.equals(definition.nativeCanonical))
                throw gap("样板供应仓外观与固定型号不符");
            published(); ItemStack stack = definition.stack();
            if (stack.getItem() != machineItem || stack.getItemDamage() != id || stack.stackSize != 1 || stack.getTagCompound() != null) throw gap("样板供应仓固定成品引用变化");
        }
    }

    static final class Facts extends AppearanceFacts {
        final GregTechMetaFacts.Carrier carrier; final Class<?> patternType; final Field sort;
        final Method real, size, get, set, limit, valid, circuit, select, baseMetadata, pattern, craftable;
        Facts(AppearanceFacts fixed) throws ReflectiveOperationException, IOException {
            super(fixed); ClassLoader loader = type.getClassLoader();
            real = method(type, "getRealInventory", COMMON, ItemStack[].class);
            size = GregTechInventoryAbi.size(type, COMMON); get = GregTechInventoryAbi.get(type, COMMON); set = GregTechInventoryAbi.set(type, META);
            limit = mapped(type, "getInventoryStackLimit", "func_70297_j_", GregTechPatternProviderBinding.TYPE, int.class);
            valid = mapped(type, "isItemValidForSlot", "func_94041_b", GregTechPatternProviderBinding.TYPE, boolean.class, int.class, ItemStack.class);
            circuit = method(type, "getCircuitSlot", GregTechPatternProviderBinding.TYPE, int.class);
            select = method(type, "allowSelectCircuit", GregTechPatternProviderBinding.TYPE, boolean.class);
            Method nativeSlots = staticMethod(type, "getSlots", type.getName(), int.class, int.class);
            if ((Integer) call(nativeSlots, null, tier) != slots) throw gap("样板供应仓原生getSlots规格变化");
            sort = field(type, "disableSort", INPUT, boolean.class); carrier = GregTechMetaFacts.carrier(type);
            baseMetadata = method(type, "getTileEntityBaseType", TIERED, byte.class);
            patternType = Class.forName("appeng.items.misc.ItemEncodedPattern", false, loader);
            if (!Item.class.isAssignableFrom(patternType) || patternType != Class.forName(patternType.getName(), false, GregTechPatternProviderCodec.class.getClassLoader()))
                throw gap("样板供应仓编码样板classSpace不符");
            Class<?> details = Class.forName("appeng.api.networking.crafting.ICraftingPatternDetails", false, loader);
            pattern = method(patternType, "getPatternForItem", patternType.getName(), details, ItemStack.class, World.class);
            craftable = method(details, "isCraftable", details.getName(), boolean.class); shape(prototype, true);
        }
        ItemStack[] shape(Object meta, boolean detached) throws IOException {
            published();
            try {
                if (meta == null || meta.getClass() != type || tierField.getByte(meta) != tier || !canonical.equals(call(name, meta))
                    || (Integer) call(size, meta) != slots || (Integer) call(limit, meta) != 1
                    || (Integer) call(circuit, meta) != -1 || !Boolean.FALSE.equals(call(select, meta)) || !sort.getBoolean(meta)
                    || (Byte) call(baseMetadata, meta) != metadata) throw gap("样板供应仓现场exact类型、规格或固定模式变化");
                ItemStack[] contents = (ItemStack[]) call(real, meta);
                if (contents == null || contents.length != slots) throw gap("样板供应仓真实数组与公开槽数不符");
                carrier.live(meta, id, metadata, detached, "样板供应仓");
                return contents;
            } catch (IllegalAccessException failure) { throw new IOException("样板供应仓现场形状读取失败", failure); }
        }
        ItemStack nativeGet(Object meta, int slot, ItemStack[] contents) throws IOException {
            ItemStack stack = (ItemStack) call(get, meta, slot);
            if (stack != contents[slot]) throw gap("样板供应仓native get与本地真实数组引用不符");
            return stack;
        }
        boolean encoded(ItemStack stack) { return stack != null && stack.stackSize == 1 && patternType.isInstance(stack.getItem()); }
        boolean craftable(ItemStack stack, World world) throws IOException {
            if (!encoded(stack) || world == null || world.isRemote) return false;
            // 原GUI仅接受此原生判定；完整tag保持物品身份，配方正文及缓存归AE解释。
            Object details = call(pattern, stack.getItem(), stack.copy(), world);
            return details != null && Boolean.TRUE.equals(call(craftable, details));
        }
        void captureLive(Object meta) throws IOException {
            ItemStack[] contents = shape(meta, false);
            for (int slot = 0; slot < slots; slot++) {
                ItemStack item = nativeGet(meta, slot, contents);
                if (item != null && (!encoded(item) || !Boolean.TRUE.equals(call(valid, meta, slot, item.copy()))))
                    throw gap("样板供应仓现场含非正常合成样板：" + slot);
            }
        }
        String targetProblem(SemanticValue state) throws IOException {
            published();
            if (!canonical.equals(SemanticFields.text(state, "machine"))) return "样板供应仓目标与固定型号不符";
            SemanticValue inventory = SemanticFields.get(state, "inventory");
            String problem = GregTechPatternProviderProfile.inventoryProblem(inventory, slots);
            if (!problem.isEmpty() || inventory == null) return problem;
            for (SemanticValue entry : SemanticFields.get(inventory, "items").list())
                if (!encoded(ForgeInventoryCodec.stack(SemanticFields.get(entry, "item")))) return "样板供应仓真实槽仅接受ItemEncodedPattern";
            return "";
        }
        void targetWorld(SemanticValue state, World world) throws IOException {
            String problem = targetProblem(state); if (!problem.isEmpty()) throw gap(problem);
            SemanticValue inventory = SemanticFields.get(state, "inventory");
            if (inventory == null) return;
            for (SemanticValue entry : SemanticFields.get(inventory, "items").list())
                if (!craftable(ForgeInventoryCodec.stack(SemanticFields.get(entry, "item")), world)) throw gap("样板供应仓目标不是当前世界可用的合成编码样板");
        }
        void source(NBTTagCompound source, int declaredSlots) throws IOException {
            published(); if (declaredSlots != slots) throw gap("样板供应仓来源槽数与固定型号不符");
            SemanticValue inventory = InventoryCapture.integerSlots(source, "Inventory", "IntSlot", slots);
            SemanticValue state = SemanticValue.properties(SemanticValue.property("machine", SemanticValue.text(canonical)),
                SemanticValue.property("inventory", inventory == null ? SemanticValue.properties() : inventory));
            String problem = targetProblem(state); if (!problem.isEmpty()) throw gap(problem);
        }
        ForgeInventoryConstruction.Access access(final Object meta, final TileEntity tile) throws IOException {
            shape(meta, false);
            return new ForgeInventoryConstruction.Access() {
                private ItemStack[] contents() { try { return shape(meta, false); } catch (IOException failure) { throw new IllegalStateException("样板供应仓本地库存事实变化", failure); } }
                private void index(int slot) { if (slot < 0 || slot >= slots) throw new IndexOutOfBoundsException("样板供应仓槽越界"); }
                public int size() { contents(); return slots; }
                public ItemStack get(int slot) { index(slot); try { ItemStack item = nativeGet(meta, slot, contents()); return item == null ? null : item.copy(); }
                    catch (IOException failure) { throw new IllegalStateException("样板供应仓原生读槽失败", failure); } }
                public boolean accepts(int slot, ItemStack item) { index(slot); contents(); try { return encoded(item) && Boolean.TRUE.equals(call(valid, meta, slot, item.copy())); }
                    catch (IOException failure) { throw new IllegalStateException("样板供应仓原生槽合法性检查失败", failure); } }
                public int limit(int slot, ItemStack item) { index(slot); contents(); return encoded(item) ? 1 : 0; }
                public void set(int slot, ItemStack item) {
                    if (!accepts(slot, item)) throw new IllegalArgumentException("样板供应仓拒绝非合成样板或数量");
                    try { call(set, meta, slot, item.copy()); ItemStack actual = nativeGet(meta, slot, contents());
                        if (actual == null || actual.stackSize != 1 || actual.getItem() != item.getItem() || actual.getItemDamage() != item.getItemDamage()
                            || !ItemStack.areItemStackTagsEqual(actual, item)) throw new IOException("样板供应仓完整实物写后读回不符");
                        tile.markDirty();
                    } catch (IOException failure) { throw new IllegalStateException("样板供应仓真实物品写入失败", failure); }
                }
            };
        }
    }
    static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
