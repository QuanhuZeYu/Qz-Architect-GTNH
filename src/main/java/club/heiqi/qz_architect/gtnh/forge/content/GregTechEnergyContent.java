package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Objects;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.material.MaterialDemand;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechEnergyMaterials;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.instance.ForgeMaterialSupplies;

/** MIT；首条EU链只认固定LV锂电池与301磨粉机。物品转换仅修改Host交付的独立单件副本。 */
public final class GregTechEnergyContent {
    private static final String ITEM = "gregtech:gt.metaitem.01", CHARGE = "GT.ItemCharge",
        ROOT = "gregtech.api.metatileentity.", BASE = ROOT + "BaseMetaTileEntity", META = ROOT + "MetaTileEntity",
        COMMON = ROOT + "CommonMetaTileEntity", BASIC = ROOT + "implementations.MTEBasicMachine",
        MACHINE = BASIC + "WithRecipe", NAME = "basicmachine.macerator.tier.01";
    private static final Long[] BATTERY_STATS = {100000L, 32L, 1L, -3L};
    private static boolean installed;
    private GregTechEnergyContent() {}

    public static synchronized void install() {
        if (installed || !GregTechCoverContent.targetVersion()) return;
        ForgeMaterialSupplies.register(GregTechEnergyMaterials.ID, "qz:gregtech", null, new BatterySupply());
        installed = true;
    }
    private static final class BatterySupply implements ForgeMaterialSupplies.Provider {
        final Item item;
        final Method stats, manager, charge, discharge;
        final String unavailable;
        BatterySupply() {
            Item found = (Item) Item.itemRegistry.getObject(ITEM);
            Method s = null, m = null, c = null, d = null;
            String problem = "";
            try {
                if (found == null || !"gregtech.common.items.MetaGeneratedItem01".equals(found.getClass().getName())) throw gap("固定LV锂电池物品缺席");
                Class<?> type = found.getClass();
                s = owned(type, "getElectricStats", "gregtech.api.items.MetaGeneratedItem", Long[].class, ItemStack.class);
                Class<?> managerType = Class.forName("ic2.api.item.IElectricItemManager", false, type.getClassLoader());
                m = owned(type, "getManager", "gregtech.api.items.MetaBaseItem", managerType, ItemStack.class);
                c = owned(type, "getRealCharge", "gregtech.api.items.MetaBaseItem", long.class, ItemStack.class);
                d = owned(type, "discharge", "gregtech.api.items.MetaBaseItem", double.class, ItemStack.class, double.class, int.class,
                    boolean.class, boolean.class, boolean.class);
                for (Method method : new Method[] {s, m, c, d}) if (!Modifier.isFinal(method.getModifiers())) throw gap("电池方法不再是固定final合同");
                ItemStack probe = new ItemStack(found, 1, 32518);
                if (!Arrays.equals(BATTERY_STATS, (Long[]) s.invoke(found, probe)) || m.invoke(found, probe) != found)
                    throw gap("LV锂电池参数或自身manager不符");
            } catch (ReflectiveOperationException | IOException | RuntimeException error) { problem = "GT265 EU供给ABI不可用：" + error; }
            item = found; stats = s; manager = m; charge = c; discharge = d; unavailable = problem;
        }
        @Override public String problem(MaterialDemand.Row row) throws IOException {
            GregTechEnergyMaterials.require(row);
            return unavailable.isEmpty() && Item.itemRegistry.getObject(ITEM) != item ? "固定锂电池物品身份已变化" : unavailable;
        }
        @Override public String unit(MaterialDemand.Row row) { return "EU"; }
        @Override public String label(MaterialDemand.Row row) { return "EU"; }
        @Override public boolean creativeAllowed(MaterialDemand.Row row) { return true; }
        @Override public ForgeMaterialSupplies.Conversion quote(MaterialDemand.Row row, ItemStack single, long maximum) throws IOException {
            return convert(row, single, maximum);
        }
        @Override public ForgeMaterialSupplies.Conversion consume(MaterialDemand.Row row, ItemStack single, long maximum) throws IOException {
            return convert(row, single, maximum);
        }
        private long held(ItemStack single) throws IOException, ReflectiveOperationException {
            if (!Arrays.equals(BATTERY_STATS, (Long[]) stats.invoke(item, single)) || manager.invoke(item, single) != item)
                throw gap("固定锂电池参数或manager已变化");
            NBTTagCompound nbt = single.getTagCompound();
            if (nbt != null && nbt.hasKey(CHARGE) && !nbt.hasKey(CHARGE, 4)) throw gap("锂电池电荷不是原生LONG字段");
            long raw = nbt == null ? 0 : nbt.getLong(CHARGE), real = ((Number) charge.invoke(item, single)).longValue();
            if (raw < 0 || raw > 100000 || real != raw) throw gap("锂电池电荷越界或原生读数不符");
            return raw;
        }
        private ForgeMaterialSupplies.Conversion convert(MaterialDemand.Row row, ItemStack single, long maximum) throws IOException {
            String problem = problem(row);
            if (!problem.isEmpty()) throw gap(problem);
            if (single == null || single.stackSize != 1 || single.getItem() != item || single.getItemDamage() != 32518 || maximum <= 0) return null;
            try {
                long before = held(single);
                if (before == 0) return null;
                NBTTagCompound extra = extras(single);
                // 先在LONG域裁到单件有限电荷，再转换为double；不将大maximum提前舍入。
                long requested = Math.min(maximum, before);
                double amount = ((Number) discharge.invoke(item, single, (double) requested, 1, true, true, false)).doubleValue();
                if (!Double.isFinite(amount) || amount <= 0 || amount != Math.rint(amount) || amount > requested
                    || amount > 100000 || (double) (long) amount != amount) throw gap("原生放电返回非精确的有界整数EU");
                long quantity = (long) amount;
                if (single.stackSize != 1 || single.getItem() != item || single.getItemDamage() != 32518
                    || Math.subtractExact(before, held(single)) != quantity || !Objects.equals(extra, extras(single)))
                    throw gap("原生放电不守恒或改变了电荷以外的完整物品资料");
                return new ForgeMaterialSupplies.Conversion(quantity, single);
            } catch (ReflectiveOperationException error) { throw new IOException("GT原生单件放电失败", ForgeGregTechMachines.cause(error)); }
        }
        private static NBTTagCompound extras(ItemStack stack) {
            NBTTagCompound tag = stack.getTagCompound();
            if (tag == null) return null;
            tag = (NBTTagCompound) tag.copy(); tag.removeTag(CHARGE);
            return tag.hasNoTags() ? null : tag;
        }
    }

    /** 固定目标事实与Provider各自持有职责；替换供给者不重写机器原型或旧作业快照。 */
    public static final class Store {
        private final Class<?> type, baseType;
        private final Method meta, id, capacity, voltage, energy, steam, increase;
        private final Field inventory, progress, maximumProgress, eut, outputs, fluid, outputFluid;
        private Store(Object prototype) throws ReflectiveOperationException, IOException {
            type = prototype.getClass(); baseType = Class.forName(BASE, false, type.getClassLoader());
            Field tier = field(type, "mTier", ROOT + "implementations.MTETieredMachineBlock", byte.class);
            Method name = owned(type, "getMetaName", COMMON, String.class);
            if (!Modifier.isFinal(tier.getModifiers()) || tier.getByte(prototype) != 1 || !NAME.equals(name.invoke(prototype))) throw gap("能源目标不是标准LV磨粉机");
            capacity = owned(type, "maxEUStore", BASIC, long.class);
            voltage = owned(type, "maxEUInput", BASIC, long.class);
            energy = owned(type, "getEUVar", META, long.class);
            steam = owned(type, "getSteamVar", META, long.class);
            owned(type, "setEUVar", META, void.class, long.class);
            Method powered = owned(type, "isSteampowered", META, boolean.class);
            if ((Boolean) powered.invoke(prototype) || ((Number) capacity.invoke(prototype)).longValue() != 2048
                || ((Number) voltage.invoke(prototype)).longValue() != 32) throw gap("磨粉机容量、电压或电源种类不符");
            meta = baseType.getMethod("getMetaTileEntity");
            if (!BASE.equals(meta.getDeclaringClass().getName())
                || !"gregtech.api.interfaces.metatileentity.IMetaTileEntity".equals(meta.getReturnType().getName())) throw gap("载体MTE读取方法声明不符");
            id = owned(baseType, "getMetaTileID", BASE, int.class);
            increase = owned(baseType, "increaseStoredEnergyUnits", BASE, boolean.class, long.class, boolean.class);
            inventory = field(type, "mInventory", COMMON, ItemStack[].class);
            progress = field(type, "mProgresstime", BASIC, int.class);
            maximumProgress = field(type, "mMaxProgresstime", BASIC, int.class);
            eut = field(type, "mEUt", BASIC, int.class);
            outputs = field(type, "mOutputItems", BASIC, ItemStack[].class);
            fluid = field(type, "mFluid", ROOT + "implementations.MTEBasicTank", net.minecraftforge.fluids.FluidStack.class);
            outputFluid = field(type, "mOutputFluid", BASIC, net.minecraftforge.fluids.FluidStack.class);
        }
        public void require(SemanticValue state) throws IOException {
            long amount = GregTechEnergyMaterials.amount(state);
            if (amount > 2048) throw gap("EU目标超过LV磨粉机2048容量");
            SemanticValue storedSteam = GregTechMetaResources.resource(state, "stored_steam"), fluids = GregTechMetaResources.resource(state, "fluids");
            if (storedSteam != null && (storedSteam.type != SemanticValue.Type.LONG || storedSteam.bits() != 0)
                || fluids != null && (fluids.type != SemanticValue.Type.PROPERTIES || !fluids.propertyValues().isEmpty())) throw gap("EU首链不接纳蒸汽或流体资源");
            SemanticValue slots = SemanticFields.get(state, "inventory"), items = SemanticFields.get(slots, "items");
            if (slots == null || slots.type != SemanticValue.Type.PROPERTIES || SemanticFields.integer(slots, "slots", -1) != 8
                || items == null || items.type != SemanticValue.Type.LIST || !items.list().isEmpty()) throw gap("EU首链需要明确的完整八槽空库存");
        }
        private Object live(TileEntity tile) throws IOException, ReflectiveOperationException {
            if (tile == null || tile.getClass() != baseType || ((Number) id.invoke(tile)).intValue() != 301) throw gap("能源载体不属于固定301磨粉机");
            Object machine = meta.invoke(tile);
            if (machine == null || machine.getClass() != type || ((Number) capacity.invoke(machine)).longValue() != 2048
                || ((Number) voltage.invoke(machine)).longValue() != 32) throw gap("现场能源机器类、容量或电压已变化");
            if (progress.getInt(machine) != 0 || maximumProgress.getInt(machine) != 0 || eut.getInt(machine) != 0
                || ((Number) steam.invoke(machine)).longValue() != 0 || fluid.get(machine) != null || outputFluid.get(machine) != null)
                throw gap("EU首链需要无配方进度、无蒸汽流体的空闲机器");
            for (Field field : new Field[] {inventory, outputs}) {
                ItemStack[] stacks = (ItemStack[]) field.get(machine);
                if (stacks == null || field == inventory && stacks.length != 8) throw gap("固定机器库存结构不符");
                for (ItemStack stack : stacks) if (stack != null) throw gap("EU写入保留现场物品及待输出物");
            }
            return machine;
        }
        public long prepare(TileEntity tile, SemanticValue state, long expectedDelta) throws IOException {
            require(state);
            try {
                long held = ((Number) energy.invoke(live(tile))).longValue(), target = GregTechEnergyMaterials.amount(state);
                if (held < 0 || held > target || Math.addExact(held, expectedDelta) != target || expectedDelta < 0) throw gap("未裁剪现场EU与目标正差量不符");
                return held;
            } catch (ReflectiveOperationException error) { throw new IOException("读取固定EU承载事实失败", ForgeGregTechMachines.cause(error)); }
        }
        /** native方法不裁加后上限；prepare先做checkedadd，调用后用未裁剪getEUVar精确读回。 */
        public boolean write(TileEntity tile, SemanticValue state, long expectedDelta) throws IOException {
            long before = prepare(tile, state, expectedDelta);
            if (expectedDelta == 0) return true;
            try {
                boolean accepted = (Boolean) increase.invoke(tile, expectedDelta, false);
                long after = ((Number) energy.invoke(live(tile))).longValue();
                if (!accepted && after == before) return false;
                if (!accepted || after != GregTechEnergyMaterials.amount(state)) throw new IOException("原生EU写入结果或未裁剪读回不符");
                return true;
            } catch (ReflectiveOperationException error) { throw new IOException("原生EU写入失败", ForgeGregTechMachines.cause(error)); }
        }
    }
    static Store bind(Object prototype, int id) {
        if (id != 301 || !MACHINE.equals(prototype.getClass().getName())) return null;
        try { return new Store(prototype); }
        catch (ReflectiveOperationException | IOException unavailable) { return null; }
    }
    private static Field field(Class<?> type, String name, String owner, Class<?> result) throws ReflectiveOperationException, IOException {
        Field field = type.getField(name);
        if (!owner.equals(field.getDeclaringClass().getName()) || field.getType() != result) throw gap("能源字段声明不符：" + name);
        return field;
    }
    private static Method owned(Class<?> type, String name, String owner, Class<?> result, Class<?>... parameters) throws ReflectiveOperationException, IOException {
        Method method = type.getMethod(name, parameters);
        if (!owner.equals(method.getDeclaringClass().getName()) || method.getReturnType() != result) throw gap("能源方法声明不符：" + name);
        return method;
    }
    private static ForgeBlockContent.HostEncodingGap gap(String reason) { return new ForgeBlockContent.HostEncodingGap(reason); }
}
