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
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechExtrusionProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeInventoryCodec;
import club.heiqi.qz_architect.platform.forge.content.InventoryCapture;

/** 原型N+1、工厂现场N+2与来源布局各自核实；模板目录和正常操作ABI独立于来源能力。 */
final class GregTechExtrusionCodec {
    static final String INPUT = "gregtech.api.metatileentity.implementations.MTEHatchInputBus";
    private static final String COMMON = GregTechMetaFacts.COMMON, META = GregTechMetaFacts.META;
    private static final String TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock";
    private static final String HANDLER = "com.cleanroommc.modularui.utils.item.ItemStackHandler";
    private GregTechExtrusionCodec() {}

    static int sourceSlots(ForgeGregTechMachines.Definition definition, Object prototype, GregTechMetaBindings.Binding binding) throws IOException {
        if (definition == null || definition.prototype() != prototype || !GregTechExtrusionBinding.supported(prototype)
            || definition.profiles.binding(GregTechExtrusionProfile.ID) != binding || definition.pipe) throw gap("挤压总线来源不属于固定Binding");
        int tier = GregTechExtrusionProfile.tier(definition.nativeCanonical);
        if (tier < 0 || definition.id != GregTechExtrusionProfile.nativeId(tier)) throw gap("挤压总线缺少已核四款注册身份");
        return GregTechExtrusionProfile.slots(tier);
    }
    static SemanticValue capture(NBTTagCompound source, int slots, int shapeSlot) throws IOException {
        if (source.hasKey("Inventory") && !source.hasKey("Inventory", 9)) throw gap("挤压总线Inventory须为compound列表");
        NBTTagList inventory = source.getTagList("Inventory", 10);
        if (source.hasKey("Inventory", 9)) {
            NBTTagList original = (NBTTagList) source.getTag("Inventory");
            if (original.func_150303_d() != 0 && original.func_150303_d() != 10) throw gap("挤压总线Inventory元素须为compound");
        }
        SemanticValue shape = SemanticValue.properties(); boolean seen = false;
        for (int at = 0; at < inventory.tagCount(); at++) {
            NBTTagCompound entry = inventory.getCompoundTagAt(at);
            if (!entry.hasKey("IntSlot", 3)) throw gap("挤压总线来源库存项缺少INT槽号");
            int slot = entry.getInteger("IntSlot");
            if (slot < 0 || slot >= slots) throw gap("挤压总线来源backing槽号越界，保留已知物资");
            if (slot != shapeSlot) continue;
            if (seen || !entry.hasKey("Count", 1) || entry.getByte("Count") != 1) throw gap("挤压总线shape须为唯一单件BYTE模板");
            seen = true; NBTTagCompound item = (NBTTagCompound) entry.copy(); item.removeTag("IntSlot");
            shape = item(item);
        }
        return GregTechExtrusionProfile.values(shape);
    }
    static SemanticValue item(NBTTagCompound source) throws IOException {
        if (!source.hasKey("id", 2) || !source.hasKey("Count", 1) || source.getByte("Count") != 1 || !source.hasKey("Damage", 2))
            throw gap("挤压总线模板须保留SHORT身份、BYTE1数量与SHORT damage");
        SemanticValue value = InventoryCapture.item(source);
        if (value == null) throw gap("挤压总线模板命名物品资料不完整");
        value = SemanticFields.without(value, "source");
        String problem = GregTechExtrusionProfile.shapeProblem(value); if (!problem.isEmpty()) throw gap(problem);
        return value;
    }
    static void write(SemanticValue shape, NBTTagCompound source, int shapeSlot) throws IOException {
        NBTTagList original = source.getTagList("Inventory", 10), result = new NBTTagList();
        for (int at = 0; at < original.tagCount(); at++) {
            NBTTagCompound entry = original.getCompoundTagAt(at);
            if (!entry.hasKey("IntSlot", 3)) throw gap("挤压总线目标库存项缺少INT槽号");
            if (entry.getInteger("IntSlot") != shapeSlot) result.appendTag(entry.copy());
        }
        if (!shape.propertyValues().isEmpty()) {
            NBTTagCompound item = ForgeInventoryCodec.itemTag(shape); item.setInteger("IntSlot", shapeSlot); result.appendTag(item);
        }
        source.setTag("Inventory", result);
    }
    /** 外观先固定最小注册身份；N+1/N+2库存和工厂属于后续来源操作事实。 */
    static final class AppearanceFacts {
        final Object prototype; final Class<?> type; final GregTechMetaFacts.Registry registry;
        final Field tier; final Method metadata; final int tierValue, baseMetadata;
        AppearanceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; type = prototype.getClass();
            tier = field(type, "mTier", TIERED, byte.class); tierValue = ((Number) read(tier, prototype)).intValue();
            int id = GregTechExtrusionProfile.nativeId(tierValue);
            if (!java.lang.reflect.Modifier.isFinal(tier.getModifiers()) || id < 0) throw gap("挤压总线原型不属于固定四款等级");
            registry = GregTechMetaFacts.registry(prototype, GregTechExtrusionBinding.TYPE, id, GregTechExtrusionProfile.machine(tierValue), "挤压总线");
            metadata = method(type, "getTileEntityBaseType", TIERED, byte.class); baseMetadata = ((Number) call(metadata, prototype)).intValue();
        }
        void definition(ForgeGregTechMachines.Definition definition) throws IOException {
            registry.published("挤压总线");
            if (definition == null || definition.prototype() != prototype || definition.pipe || definition.id != registry.id
                || definition.baseType != baseMetadata || !registry.canonical.equals(definition.nativeCanonical)) throw gap("挤压总线静态来源与固定用途不符");
        }
    }
    static final class SourceFacts {
        final AppearanceFacts appearance;
        final Object prototype; final Class<?> type;
        final GregTechMetaFacts.Registry registry; final GregTechMetaFacts.Carrier carrier;
        final Field tier, shapeField, circuitField; final Method real, size, get, metadata;
        final int tierValue, ordinarySlots, prototypeSlots, slots, shapeSlot, circuitSlot, baseMetadata;
        final Item product; final int productId; final String productName;
        SourceFacts(AppearanceFacts appearance) throws ReflectiveOperationException, IOException {
            this.appearance = appearance; prototype = appearance.prototype; type = appearance.type;
            if (!(prototype instanceof IInventory)) throw gap("挤压总线缺少本地IInventory");
            tier = appearance.tier; tierValue = appearance.tierValue; int id = appearance.registry.id; registry = appearance.registry;
            carrier = GregTechMetaFacts.carrier(type);
            ordinarySlots = GregTechExtrusionProfile.ordinarySlots(tierValue); shapeSlot = ordinarySlots; circuitSlot = ordinarySlots + 1;
            prototypeSlots = ordinarySlots + 1; slots = GregTechExtrusionProfile.slots(tierValue);
            shapeField = field(type, "shapeSlot", GregTechExtrusionBinding.TYPE, int.class);
            circuitField = field(type, "circuitSlot", GregTechExtrusionBinding.TYPE, int.class);
            real = method(type, "getRealInventory", COMMON, ItemStack[].class); size = GregTechInventoryAbi.size(type, COMMON); get = GregTechInventoryAbi.get(type, COMMON);
            metadata = appearance.metadata; baseMetadata = appearance.baseMetadata;
            if (((Number) call(method(type, "getCircuitSlot", GregTechExtrusionBinding.TYPE, int.class), prototype)).intValue() != circuitSlot
                || !Boolean.TRUE.equals(call(method(type, "allowSelectCircuit", INPUT, boolean.class), prototype))) throw gap("挤压总线原生电路槽或选择能力变化");
            // 已核工厂只new本类；原型父构造少一个电路backing，不把原型数组当现场布局。
            Method factory = method(type, "newMetaEntity", GregTechExtrusionBinding.TYPE, nativeClass(META), nativeClass(GregTechMetaFacts.TILE));
            Object fresh = call(factory, prototype, (Object) null); shape(prototype); shape(fresh);
            ItemStack body = (ItemStack) call(method(type, "getStackForm", META, ItemStack.class, long.class), prototype, 1L);
            if (body == null || body.stackSize != 1 || body.getItemDamage() != id || body.getTagCompound() != null || body.getItem() == null
                || body.getItem().getClass() != nativeClass("gregtech.common.blocks.ItemMachines")) throw gap("挤压总线成品身份变化");
            product = body.getItem(); productId = Item.getIdFromItem(product); productName = (String) Item.itemRegistry.getNameForObject(product);
            if (productName == null) throw gap("挤压总线成品缺少命名注册身份");
        }
        void definition(ForgeGregTechMachines.Definition definition) throws IOException {
            appearance.definition(definition);
            ItemStack body = definition.stack();
            if (body.getItem() != product || body.getItemDamage() != registry.id || body.stackSize != 1 || body.getTagCompound() != null
                || Item.itemRegistry.getObject(productName) != product || Item.getItemById(productId) != product) throw gap("挤压总线固定成品引用变化");
        }
        ItemStack[] shape(Object meta) throws IOException {
            registry.published("挤压总线");
            if (meta == null || meta.getClass() != type || ((Number) read(tier, meta)).intValue() != tierValue
                || !registry.canonical.equals(call(registry.name, meta)) || ((Number) call(metadata, meta)).intValue() != baseMetadata
                || ((Number) read(shapeField, meta)).intValue() != shapeSlot || ((Number) read(circuitField, meta)).intValue() != circuitSlot) throw gap("挤压总线原生身份或ghost槽布局变化");
            int expected = meta == prototype ? prototypeSlots : slots; ItemStack[] local = (ItemStack[]) call(real, meta);
            if (local == null || local.length != expected || ((Number) call(size, meta)).intValue() != expected) throw gap("挤压总线原型N+1或现场N+2布局变化");
            for (int at = 0; at < expected; at++) if (call(get, meta, at) != local[at]) throw gap("挤压总线公开库存与backing引用不一致");
            return local;
        }
    }
    static final class Shape {
        final SemanticValue value; final Item item; final int itemId; final String itemName;
        Shape(ItemStack stack) throws IOException {
            value = item(stack.writeToNBT(new NBTTagCompound())); item = stack.getItem(); itemId = Item.getIdFromItem(item);
            itemName = (String) Item.itemRegistry.getNameForObject(item);
            if (itemName == null || Item.getItemById(itemId) != item) throw gap("挤压总线shape缺少稳定命名物品身份");
        }
        void registered() throws IOException {
            if (Item.itemRegistry.getObject(itemName) != item || Item.getItemById(itemId) != item) throw gap("挤压总线shape注册代际变化，需重发Binding");
        }
    }
    /** 只读选择目录独立于GUI与setter；来源和正常操作共同消费同一固定模板事实。 */
    static final class ShapeFacts {
        final Field shapes; final Method matching; final List<Shape> choices;
        ShapeFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            Class<?> type = source.type;
            shapes = staticField(type, "extruderShapes", GregTechExtrusionBinding.TYPE, ItemStack[].class);
            matching = staticMethod(type, "findMatchingShape", GregTechExtrusionBinding.TYPE, ItemStack.class, ItemStack.class);
            ItemStack[] nativeShapes = (ItemStack[]) read(shapes, null); if (nativeShapes == null || nativeShapes.length == 0) throw gap("挤压总线选择器目录缺席");
            List<Shape> frozen = new ArrayList<>();
            for (ItemStack stack : nativeShapes) {
                if (stack == null || stack.stackSize != 1) throw gap("挤压总线选择器包含非单件模板");
                Shape choice = new Shape(stack); ItemStack selected = (ItemStack) call(matching, null, stack.copy());
                if (selected == null || !choice.value.equals(item(selected.writeToNBT(new NBTTagCompound())))) throw gap("挤压总线目录与findMatchingShape完整返回值不符");
                frozen.add(choice);
            }
            choices = Collections.unmodifiableList(frozen);
        }
        void catalog() throws IOException {
            ItemStack[] current = (ItemStack[]) read(shapes, null);
            if (current == null || current.length != choices.size()) throw gap("挤压总线shape目录变化，需重发Binding");
            for (int at = 0; at < choices.size(); at++) {
                Shape choice = choices.get(at); choice.registered();
                if (current[at] == null || !choice.value.equals(item(current[at].writeToNBT(new NBTTagCompound())))) throw gap("挤压总线完整shape模板变化，需重发Binding");
            }
        }
        ItemStack stack(SemanticValue value) throws IOException {
            String invalid = GregTechExtrusionProfile.shapeProblem(value); if (!invalid.isEmpty()) throw gap(invalid); catalog();
            if (value.propertyValues().isEmpty()) return null;
            for (Shape choice : choices) if (choice.value.equals(value)) {
                ItemStack stack = ItemStack.loadItemStackFromNBT(ForgeInventoryCodec.itemTag(value));
                if (stack == null || stack.getItem() != choice.item || !value.equals(item(stack.writeToNBT(new NBTTagCompound())))) throw gap("挤压总线完整shape不能无损恢复");
                ItemStack selected = (ItemStack) call(matching, null, stack.copy());
                if (selected == null || !value.equals(item(selected.writeToNBT(new NBTTagCompound())))) throw gap("挤压总线shape不是当前原生选择器完整返回值");
                return stack;
            }
            throw gap("挤压总线shape不在本次固定原生目录内");
        }
    }
    static final class OperationFacts {
        final SourceFacts source; final ShapeFacts shapes; final Field handler, fluid;
        final Method setShape, handlerGet, rawEU, rawSteam;
        OperationFacts(SourceFacts source, ShapeFacts shapes) throws ReflectiveOperationException, IOException {
            this.source = source; this.shapes = shapes; Class<?> type = source.type;
            setShape = method(type, "setShape", GregTechExtrusionBinding.TYPE, void.class, ItemStack.class);
            // Meta在Common之上覆写setter；完整最近声明也属于正常库存ABI。
            GregTechInventoryAbi.set(type, META);
            Class<?> handlerType = nativeClass(HANDLER); handler = field(type, "inventoryHandler", META, handlerType);
            handlerGet = method(handlerType, "getStackInSlot", HANDLER, ItemStack.class, int.class);
            rawEU = method(type, "getEUVar", META, long.class); rawSteam = method(type, "getSteamVar", META, long.class);
            fluid = field(type, "mFluid", "gregtech.api.metatileentity.implementations.MTEBasicTank", net.minecraftforge.fluids.FluidStack.class);
            if (!Boolean.TRUE.equals(call(method(type, "isElectric", META, boolean.class), source.prototype))) throw gap("挤压总线原生电气标记变化");
            for (String name : new String[] {"isEnetInput", "isEnetOutput"})
                if (Boolean.TRUE.equals(call(method(type, name, META, boolean.class), source.prototype))) throw gap("挤压总线不接入能源网络");
            for (String name : new String[] {"maxEUStore", "maxEUInput", "maxEUOutput"})
                if (((Number) call(method(type, name, META, long.class), source.prototype)).longValue() != 0) throw gap("挤压总线没有能源存储或传输能力");
            view(source.prototype);
        }
        ItemStack stack(SemanticValue value) throws IOException { return shapes.stack(value); }
        private ItemStack[] view(Object meta) throws IOException {
            ItemStack[] local = source.shape(meta); Object gui = read(handler, meta);
            if (gui == null || !gui.getClass().getName().equals("gregtech.common.gui.modularui.util.MTEItemStackHandler")) throw gap("挤压总线GUI handler类型变化");
            for (int at = 0; at < local.length; at++) if (call(handlerGet, gui, at) != local[at]) throw gap("挤压总线GUI handler与backing引用不一致");
            return local;
        }
        ItemStack[] shape(Object meta, boolean detached) throws IOException {
            ItemStack[] local = view(meta); source.carrier.live(meta, source.registry.id, source.baseMetadata, detached, "挤压总线");
            if (((Number) call(rawEU, meta)).longValue() != 0 || ((Number) call(rawSteam, meta)).longValue() != 0 || read(fluid, meta) != null) throw gap("挤压总线现场含无所属能源、蒸汽或流体资源");
            return local;
        }
        void apply(Object meta, SemanticValue value) throws IOException {
            ItemStack selected = stack(value); ItemStack[] before = shape(meta, false), retained = new ItemStack[before.length];
            for (int at = 0; at < before.length; at++) retained[at] = before[at] == null ? null : before[at].copy();
            // 原生setter吞Throwable，必须核handler/backing/get完整读回，并证明其它真实槽和电路未变。
            call(setShape, meta, selected); ItemStack[] after = shape(meta, false);
            if (!ItemStack.areItemStacksEqual(selected, after[source.shapeSlot])) throw new IOException("挤压总线setShape后完整模板回证不符");
            for (int at = 0; at < after.length; at++) if (at != source.shapeSlot && !ItemStack.areItemStacksEqual(retained[at], after[at]))
                throw new IOException("挤压总线setShape改变其它真实库存或电路配置");
        }
    }
    static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
