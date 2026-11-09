package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import net.minecraft.item.Item;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.fluids.FluidStack;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAtmosphericReconditionerProfile;

/** 265固定九型；保存事实不依赖正常setter，现场配置仍由原GUI使用的setter完成。 */
final class GregTechAtmosphericReconditionerCodec {
    static final String TYPE = "gtPlusPlus.xmod.gregtech.common.tileentities.machines.basic.MTEAtmosphericReconditioner";
    private static final String BASIC = "gregtech.api.metatileentity.implementations.MTEBasicMachine",
        TANK = "gregtech.api.metatileentity.implementations.MTEBasicTank", TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock";
    private static final String LABEL = "大气净化器";
    private GregTechAtmosphericReconditionerCodec() {}
    static IOException gap(String detail) { return new ForgeBlockContent.HostEncodingGap(LABEL + "：" + detail); }
    static void checked(SemanticValue values) throws IOException {
        String problem = GregTechAtmosphericReconditionerProfile.INSTANCE.validate(values); if (!problem.isEmpty()) throw gap(problem);
    }
    static boolean enabled(SemanticValue values) throws IOException { checked(values); return SemanticFields.get(values, "save_rotor").bits() != 0; }
    static SemanticValue value(boolean enabled) { return SemanticValue.properties(SemanticValue.property("save_rotor", SemanticValue.byteValue((byte) (enabled ? 1 : 0)))); }
    private static Field protectedField(Class<?> type, String name, Class<?> valueType) throws ReflectiveOperationException, IOException {
        Field field = type.getDeclaredField(name); int flags = field.getModifiers();
        if (!TYPE.equals(type.getName()) || field.getType() != valueType || !Modifier.isProtected(flags) || Modifier.isStatic(flags) || Modifier.isFinal(flags))
            throw gap("保存字段声明变化：" + name);
        field.setAccessible(true); return field;
    }
    static final class SourceFacts {
        final Object prototype; final Class<?> type;
        final GregTechMetaFacts.Registry registry; final GregTechMetaFacts.Carrier carrier;
        final int tierValue, metadata;
        final Field tier, inventory, saveRotor, optimalFlow, fluid, outputFluid;
        final Method name, size, real, capacity, inputStart, outputStart, specialSlot, circuitSlot, selectCircuit, slotLimit, baseType;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; type = prototype.getClass();
            name = method(type, "getMetaName", GregTechMetaFacts.COMMON, String.class);
            String machine = (String) call(name, prototype); int id = GregTechAtmosphericReconditionerProfile.nativeId(machine);
            tierValue = GregTechAtmosphericReconditionerProfile.tier(id); metadata = GregTechAtmosphericReconditionerProfile.metadata(id);
            registry = GregTechMetaFacts.registry(prototype, TYPE, id, machine, LABEL);
            GregTechEnergyContentBasicEnergyBinding.ancestry(type, false);
            baseType = method(type, "getTileEntityBaseType", TIERED, byte.class);
            carrier = GregTechMetaFacts.carrier(type);
            tier = field(type, "mTier", TIERED, byte.class);
            inventory = field(type, "mInventory", GregTechMetaFacts.COMMON, ItemStack[].class);
            saveRotor = protectedField(type, "mSaveRotor", boolean.class);
            optimalFlow = protectedField(type, "mOptimalAirFlow", int.class);
            fluid = field(type, "mFluid", TANK, FluidStack.class);
            outputFluid = field(type, "mOutputFluid", BASIC, FluidStack.class);
            size = GregTechInventoryAbi.size(type, GregTechMetaFacts.COMMON);
            real = method(type, "getRealInventory", GregTechMetaFacts.COMMON, ItemStack[].class);
            capacity = method(type, "getCapacity", GregTechMetaFacts.COMMON, int.class);
            inputStart = method(type, "getInputSlot", BASIC, int.class);
            outputStart = method(type, "getOutputSlot", BASIC, int.class);
            specialSlot = method(type, "getSpecialSlotIndex", BASIC, int.class);
            circuitSlot = method(type, "getCircuitSlot", BASIC, int.class);
            selectCircuit = method(type, "allowSelectCircuit", BASIC, boolean.class);
            slotLimit = method(type, "getSlotLimit", TYPE, int.class, int.class);
            method(type, "saveNBTData", TYPE, void.class, NBTTagCompound.class);
            shape(prototype);
        }
        void definition(ForgeGregTechMachines.Definition definition) throws IOException {
            registry.published(LABEL);
            if (definition == null || definition.prototype() != prototype || definition.pipe || definition.id != registry.id
                || definition.baseType != metadata || definition.circuitSlot != -1 || !"basic".equals(definition.family)
                || !registry.canonical.equals(definition.nativeCanonical)) throw gap("固定用途身份或Basic布局变化");
        }
        ItemStack[] shape(Object meta) throws IOException {
            registry.published(LABEL);
            if (meta == null || meta.getClass() != type || !(meta instanceof IInventory) || !registry.canonical.equals(call(name, meta))
                || !Byte.valueOf((byte) tierValue).equals(read(tier, meta)) || !Byte.valueOf((byte) metadata).equals(call(baseType, meta))
                || !Integer.valueOf(9).equals(call(size, meta)) || !Integer.valueOf(0).equals(call(capacity, meta))
                || !Integer.valueOf(5).equals(call(inputStart, meta)) || !Integer.valueOf(7).equals(call(outputStart, meta))
                || !Integer.valueOf(3).equals(call(specialSlot, meta)) || !Integer.valueOf(4).equals(call(circuitSlot, meta))
                || !Boolean.FALSE.equals(call(selectCircuit, meta)))
                throw gap("原生类型、等级、零容量或九槽布局变化");
            Object backing = read(inventory, meta);
            if (!(backing instanceof ItemStack[]) || ((ItemStack[]) backing).length != 9 || call(real, meta) != backing)
                throw gap("真实库存backing变化");
            ItemStack[] items = (ItemStack[]) backing;
            if (items[0] != null || items[4] != null || items[8] != null) throw gap("未开放槽零、四或八存在未知内容，保留现场");
            for (int slot : new int[] {1, 3, 5, 6, 7}) if (!Integer.valueOf(1).equals(call(slotLimit, meta, slot))
                || items[slot] != null && items[slot].stackSize != 1) throw gap("附件槽须为单件实物");
            if (read(fluid, meta) != null || read(outputFluid, meta) != null) throw gap("零容量原机存在未知流体，保留现场");
            if (carrier.present(meta, registry.id, metadata, true, LABEL).isInvalid()) throw gap("只读载体已失效");
            return items;
        }
        SemanticValue source(NBTTagCompound raw, int slots) throws IOException {
            shape(prototype); GregTechMetaFacts.zeroSteamNoFluid(raw, LABEL);
            if (slots != 9 || raw.hasKey("mSaveRotor") && !raw.hasKey("mSaveRotor", 1)
                || raw.hasKey("mOptimalAirFlow") && !raw.hasKey("mOptimalAirFlow", 3)) throw gap("保存配置或派生风量类型损坏");
            if (raw.hasKey("Inventory")) {
                if (!raw.hasKey("Inventory", 9)) throw gap("原库存不是列表");
                NBTTagList list = (NBTTagList) raw.getTag("Inventory"); boolean[] seen = new boolean[9];
                if (list.tagCount() > 0 && list.func_150303_d() != 10) throw gap("原库存项不是compound");
                for (int i = 0; i < list.tagCount(); i++) {
                    NBTTagCompound entry = list.getCompoundTagAt(i);
                    if (!entry.hasKey("IntSlot", 3)) throw gap("原库存缺少INT槽号");
                    int slot = entry.getInteger("IntSlot");
                    if (slot < 0 || slot >= 9 || seen[slot] || slot == 0 || slot == 4 || slot == 8) throw gap("原库存槽号重复、越界或保留槽存在实物");
                    seen[slot] = true;
                    if (slot != 2 && slot != 4 && (!entry.hasKey("Count", 1) || entry.getByte("Count") != 1)) throw gap("实物槽须为单件物品");
                }
            }
            // 265 onPostTick在工作分支先按当前转子重算mBaseEff/mOptimalAirFlow，再计算减污和耐久。
            // mOptimalAirFlow虽保存，仍只留来源资料；新目标采用原构造初值，存量配置不写缓存。
            return value(raw.getBoolean("mSaveRotor"));
        }
        SemanticValue observe(Object meta) throws IOException { shape(meta); return value((Boolean) read(saveRotor, meta)); }
    }
    static final class OperationFacts {
        final SourceFacts source; final Method getter, setter, stack;
        final GregTechMetaFacts.RegisteredProduct product; final String itemName; final int itemId;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source;
            product = new GregTechMetaFacts.RegisteredProduct(source.registry, TIERED, LABEL);
            if (product.metadata != source.metadata) throw gap("成品metadata不符");
            itemName = (String) Item.itemRegistry.getNameForObject(product.item); itemId = Item.getIdFromItem(product.item);
            stack = method(source.type, "getStackForm", GregTechMetaFacts.META, ItemStack.class, long.class);
            method(source.type, "loadNBTData", TYPE, void.class, NBTTagCompound.class);
            getter = method(source.type, "isSaveRotor", TYPE, boolean.class);
            setter = method(source.type, "setSaveRotor", TYPE, void.class, boolean.class);
            shape(source.prototype);
        }
        void shape(Object meta) throws IOException {
            source.shape(meta);
            ItemStack block = (ItemStack) call(stack, meta, 1L);
            if (block == null || block.getItem() != product.item || block.stackSize != 1 || block.getItemDamage() != source.registry.id || block.hasTagCompound()
                || itemName == null || Item.itemRegistry.getObject(itemName) != product.item || Item.getItemById(itemId) != product.item)
                throw gap("原注册成品身份变化");
            if (!read(source.saveRotor, meta).equals(call(getter, meta))) throw gap("正常getter与保存字段不符");
        }
        void live(Object meta) throws IOException {
            shape(meta); if (meta == source.prototype) throw gap("拒绝写注册原型");
            source.carrier.live(meta, source.registry.id, source.metadata, false, LABEL);
        }
        void apply(Object meta, SemanticValue values) throws IOException {
            boolean desired = enabled(values); live(meta);
            ItemStack[] before = copy(source.shape(meta));
            call(setter, meta, desired); live(meta);
            if (!Boolean.valueOf(desired).equals(call(getter, meta)) || !same(before, source.shape(meta)))
                throw gap("正常setter配置或完整库存读回不符");
        }
        private static ItemStack[] copy(ItemStack[] items) { ItemStack[] out = new ItemStack[items.length]; for (int i = 0; i < items.length; i++) out[i] = items[i] == null ? null : items[i].copy(); return out; }
        private static boolean same(ItemStack[] left, ItemStack[] right) { for (int i = 0; i < left.length; i++) if (!ItemStack.areItemStacksEqual(left[i], right[i])) return false; return true; }
    }
}
