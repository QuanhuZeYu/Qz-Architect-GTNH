package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidStack;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMEInputProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** ME输入总线/仓的所属模块：玩家策略、虚拟模板与真实本地backing分别交付。 */
public final class GregTechMEInputBinding implements GregTechMetaBindings.Binding {
    public static final String ITEM_TYPE = "gregtech.common.tileentities.machines.MTEHatchInputBusME";
    public static final String FLUID_TYPE = "gregtech.common.tileentities.machines.MTEHatchInputME";
    private static final String ROOT = "gregtech.api.metatileentity.", COMMON = ROOT + "CommonMetaTileEntity", META = ROOT + "MetaTileEntity";
    private static final String TIERED = ROOT + "implementations.MTETieredMachineBlock", TANK = ROOT + "implementations.MTEBasicTank", HATCH = ROOT + "implementations.MTEHatch";
    private static final String BUS = HATCH + "InputBus", INPUT = HATCH + "Input";
    private final boolean item;
    private final GregTechMEInputProfile profile;
    private volatile Map<Object, Facts> published = Collections.emptyMap();
    public GregTechMEInputBinding(boolean item) { this.item = item; this.profile = item ? GregTechMEInputProfile.ITEM : GregTechMEInputProfile.FLUID; }
    public static boolean supported(Object value) { return value != null && (ITEM_TYPE.equals(value.getClass().getName()) || FLUID_TYPE.equals(value.getClass().getName())); }
    private boolean owns(Object value) { return value != null && (item ? ITEM_TYPE : FLUID_TYPE).equals(value.getClass().getName()); }
    @Override public boolean probe(Object prototype) {
        if (!owns(prototype)) return false;
        synchronized (this) {
            if (!published.containsKey(prototype)) {
                Facts facts = null;
                try { facts = new Facts(prototype, item); }
                catch (ReflectiveOperationException | IOException | LinkageError unavailable) {
                    org.apache.logging.log4j.LogManager.getLogger(GregTechMEInputBinding.class).warn("ME输入固定原型能力缺口", unavailable);
                }
                Map<Object, Facts> next = new IdentityHashMap<>(published); next.put(prototype, facts); published = Collections.unmodifiableMap(next);
            }
        }
        // exact模块仍持有失败归属，缺Facts不能退到普通代理库存。
        return true;
    }
    private Facts facts(ForgeGregTechMachines.Definition definition) throws IOException {
        if (definition == null || !owns(definition.prototype()) || definition.profiles.binding(profile.id()) != this)
            throw gap("ME输入Definition不属于本次固定配置模块");
        Facts facts = published.get(definition.prototype());
        if (facts == null || definition.pipe || definition.id != facts.id || definition.baseType != facts.metadata || !facts.canonical.equals(definition.nativeCanonical))
            throw gap("ME输入缺少固定注册身份/原型ABI事实");
        facts.shape(definition.prototype(), true);
        ItemStack product = definition.stack();
        if (product.getItem() != facts.product || product.getItemDamage() != facts.id || product.stackSize != 1 || product.getTagCompound() != null)
            throw gap("ME输入成品与本次原型事实不符");
        return facts;
    }
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) {
        return definition != null && owns(definition.prototype()) && published.get(definition.prototype()) != null
            && definition.profiles.binding(profile.id()) == this;
    }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try {
            Facts facts = facts(definition);
            SemanticValue value = GregTechMetaProfiles.values(state, profile.id()); String problem = profile.validate(value);
            if (!problem.isEmpty()) return problem;
            if (!facts.automaticAvailable && SemanticFields.flag(value, "automatic")) return "ME基础成品不支持自动列举策略";
            SemanticValue inventory = SemanticFields.get(state, "inventory"), entries = SemanticFields.get(inventory, "items");
            if (inventory != null && (SemanticFields.integer(inventory, "slots", -1) != facts.localSlots || entries == null || entries.type != SemanticValue.Type.LIST))
                return "ME正式库存必须使用固定本地backing布局";
            if (!item && entries != null && !entries.list().isEmpty()) return "ME流体仓继承库存非空，缺少正常本地物品恢复入口";
            SemanticValue fluids = GregTechMetaResources.resource(state, "fluids");
            if (fluids != null && (fluids.type != SemanticValue.Type.PROPERTIES || !fluids.propertyValues().isEmpty())) return "ME继承mFluid缺少正常本地流体恢复入口";
            for (String key : new String[] {"stored_energy", "stored_steam"}) {
                SemanticValue amount = GregTechMetaResources.resource(state, key);
                if (amount != null && (amount.type != SemanticValue.Type.LONG || amount.bits() != 0)) return "ME输入raw能源缺少正常恢复入口：" + key;
            }
            return "";
        } catch (IOException failure) { return failure.getMessage(); }
    }
    @Override public boolean permitsLocalDefaultModes(ForgeGregTechMachines.Definition definition, String owner) {
        return supportsLocalConfiguration(definition) && (item ? BUS : INPUT).equals(owner);
    }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        Facts facts = facts(definition); return meta == null ? facts.localSlots : facts.shape(meta, true).length;
    }
    @Override public boolean localFluidSource(ForgeGregTechMachines.Definition definition, String root) { return "mFluid".equals(root); }
    @Override public ForgeInventoryConstruction.Access localInventory(final ForgeGregTechMachines.Definition definition, SemanticValue state,
        TileEntity tile, final Object meta) throws IOException {
        final Facts facts = facts(definition); facts.shape(meta, false);
        if (call(facts.base, meta) != tile) throw gap("ME本地库存载体不是目标TE");
        return new ForgeInventoryConstruction.Access() {
            private ItemStack[] slots() {
                try { return facts.shape(meta, false); }
                catch (IOException failure) { throw new IllegalStateException("ME本地库存固定事实变化", failure); }
            }
            public int size() { slots(); return facts.localSlots; }
            public ItemStack get(int slot) { ItemStack[] local = slots(); return item && slot == 0 ? null : local[slot]; }
            public boolean accepts(int slot, ItemStack stack) {
                if (!item || slot != 1 || stack == null) return false;
                slots();
                try { return Boolean.TRUE.equals(call(facts.put, meta, call(facts.base, meta), slot, ForgeDirection.UNKNOWN, stack)); }
                catch (IOException failure) { throw new IllegalStateException("ME手动槽原生插入能力失效", failure); }
            }
            public int limit(int slot, ItemStack stack) { return accepts(slot, stack) ? Math.min(((IInventory) meta).getInventoryStackLimit(), stack.getMaxStackSize()) : 0; }
            public void set(int slot, ItemStack stack) {
                if (slot != 1 || !item || stack != null && (!accepts(slot, stack) || stack.stackSize < 1 || stack.stackSize > limit(slot, stack)))
                    throw new IllegalStateException("ME本地库存写入超出手动槽能力");
                slots(); ItemStack expected = stack == null ? null : stack.copy();
                // 原MetaTileEntity setter只写backing；不调用getStackInSlot或代理公开槽数。
                ((IInventory) meta).setInventorySlotContents(slot, expected);
                if (!ItemStack.areItemStacksEqual(expected, slots()[slot])) throw new IllegalStateException("ME手动槽原生setter未完整保留物品键/数量");
            }
            public void dirty() { ((IInventory) meta).markDirty(); }
        };
    }
    @Override public SemanticValue captureResources(ForgeGregTechMachines.Definition definition, NBTTagCompound source) throws IOException {
        facts(definition);
        // 先交付缺口，公共捕获随后仍从完整来源保留inventory/mFluid/EU的已知报价。
        if (!item && source.getTagList("Inventory", 10).tagCount() != 0) throw gap("ME流体仓继承物品库存非空，缺少正常恢复入口");
        if (source.hasKey("mFluid")) throw gap("ME输入继承mFluid非空或损坏，缺少正常流体恢复入口");
        for (String key : new String[] {"mStoredEnergy", "mStoredSteam"})
            if (source.hasKey(key) && (!source.hasKey(key, 4) || source.getLong(key) != 0)) throw gap("ME输入raw能源缺少正常恢复入口：" + key);
        return SemanticValue.properties();
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound source, NBTTagCompound physical, int slots) throws IOException {
        Facts facts = facts(definition);
        if (slots != facts.localSlots) throw gap("ME捕获不能使用虚拟代理库存槽数");
        SemanticValue value = GregTechMEInputCodec.read(profile, item, source);
        String problem = profile.validate(value); if (!problem.isEmpty()) throw gap(problem);
        if (!facts.automaticAvailable && SemanticFields.flag(value, "automatic")) throw gap("ME基础成品不支持自动列举配置");
        return value;
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        Facts facts = facts(definition); String problem = profile.validate(value); if (!problem.isEmpty()) throw gap(problem);
        if (!facts.automaticAvailable && SemanticFields.flag(value, "automatic")) throw gap("ME基础成品不支持自动列举配置");
        SemanticValue[] templates = GregTechMEInputCodec.templates(value);
        List<Object> distinct = new ArrayList<>();
        for (SemanticValue template : templates) if (template != null) {
            Object nativeTemplate = GregTechMEInputCodec.template(item, template);
            for (Object other : distinct) if (item ? ItemStack.areItemStacksEqual((ItemStack) other, (ItemStack) nativeTemplate)
                : ((FluidStack) other).isFluidEqual((FluidStack) nativeTemplate)) throw gap("ME正常手动模板不支持重复类型");
            distinct.add(nativeTemplate);
        }
        Object target = meta == null ? definition.prototype() : meta;
        facts.shape(target, meta == null); facts.resourceProblem(target);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        preflight(definition, value, meta); Facts facts = facts(definition); Resources held = new Resources(facts, meta);
        SemanticValue current = facts.configuration(profile, meta);
        if (SemanticFields.integer(current, "minimum", -1) != SemanticFields.integer(value, "minimum", -1))
            call(facts.setMinimum, meta, SemanticFields.integer(value, "minimum", -1));
        if (SemanticFields.integer(current, "refresh_ticks", -1) != SemanticFields.integer(value, "refresh_ticks", -1))
            call(facts.setRefresh, meta, SemanticFields.integer(value, "refresh_ticks", -1));
        boolean automatic = SemanticFields.flag(value, "automatic");
        if (SemanticFields.flag(current, "automatic") != automatic) call(facts.setAutomatic, meta, automatic);
        if (!automatic) {
            SemanticValue[] templates = GregTechMEInputCodec.templates(value);
            for (int slot = 0; slot < templates.length; slot++) {
                Object desired = GregTechMEInputCodec.template(item, templates[slot]), actual = call(facts.getConfig, meta, slot);
                boolean equal = item ? ItemStack.areItemStacksEqual((ItemStack) actual, (ItemStack) desired)
                    : actual == null ? desired == null : desired != null && ((FluidStack) actual).isFluidEqual((FluidStack) desired);
                if (!equal) call(facts.setConfig, meta, slot, desired);
            }
        }
        if (SemanticFields.flag(current, "all_sides") != SemanticFields.flag(value, "all_sides"))
            call(facts.setAllSides, meta, SemanticFields.flag(value, "all_sides"));
        if (!value.equals(facts.configuration(profile, meta))) throw gap("ME原生玩家配置setter读回与目标不符");
        held.verify(facts, meta);
    }
    @Override public void clearSource(GregTechMetaProfiles.Profile owner, NBTTagCompound tag) {
        // fullnew由共同骨架清根；sameTE保现场AE节点/镜像，由原生配置操作处理自身失效。
    }
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        preflight(definition, value, null); GregTechMEInputCodec.write(item, value, tag);
    }
    @Override public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        preflight(definition, value, null);
        // 原位保留完整旧配置，after.apply据旧意图执行原生setter及其失效/网络生命周期。
    }
    private static final class Facts {
        final Object prototype; final Object[] registry; final Field registryField, tier, autoAvailable, fluid;
        final Class<?> type, baseType; final int id, tierValue, localSlots, metadata; final boolean item, automaticAvailable; final String canonical;
        final Item product; final String productName; final int productId;
        final Method name, real, base, baseMeta, baseId, energy, steam, put;
        final Method getMinimum, setMinimum, getRefresh, setRefresh, getAutomatic, setAutomatic, getAllSides, setAllSides, getConfig, setConfig;
        Facts(Object prototype, boolean item) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; this.item = item; type = prototype.getClass(); ClassLoader loader = type.getClassLoader();
            String owner = item ? ITEM_TYPE : FLUID_TYPE; Class<?> ancestor = type;
            for (String parent : new String[] {owner, item ? BUS : INPUT, HATCH, TANK, TIERED, META, COMMON}) {
                if (ancestor != Class.forName(parent, false, loader) || ancestor != Class.forName(parent, false, GregTechMEInputBinding.class.getClassLoader()))
                    throw gap("ME输入exact父链或classSpace变化：" + parent);
                ancestor = ancestor.getSuperclass();
            }
            Class<?> api = Class.forName("gregtech.api.GregTechAPI", false, loader); registryField = api.getField("METATILEENTITIES");
            if (registryField.getDeclaringClass() != api || !Modifier.isStatic(registryField.getModifiers()) || !Modifier.isFinal(registryField.getModifiers()))
                throw gap("ME原生注册表声明变化");
            registry = (Object[]) registryField.get(null); int found = -1;
            for (int candidate : item ? new int[] {2711, 2718} : new int[] {2712, 2717}) if (registry.length > candidate && registry[candidate] == prototype) found = candidate;
            if (found < 0) throw gap("ME输入原型不属已核四成品注册"); id = found;
            automaticAvailable = id == 2711 || id == 2712; tierValue = item ? automaticAvailable ? 6 : 4 : automaticAvailable ? 9 : 8; localSlots = item ? 2 : 1;
            canonical = item ? automaticAvailable ? "hatch.input_bus.me" : "hatch.input_bus.me.basic"
                : automaticAvailable ? "hatch.input.me" : "hatch.input.me.basic";
            metadata = ((Byte) call(owned(type, "getTileEntityBaseType", TIERED, byte.class), prototype)).intValue();
            tier = type.getField("mTier"); checkField(tier, TIERED, byte.class, true);
            autoAvailable = type.getField("autoPullAvailable"); checkField(autoAvailable, owner, boolean.class, true);
            fluid = type.getField("mFluid"); checkField(fluid, TANK, FluidStack.class, false);
            name = owned(type, "getMetaName", COMMON, String.class); real = owned(type, "getRealInventory", COMMON, ItemStack[].class);
            GregTechInventoryAbi.set(type, META); // 仅核setter，绝不调用虚拟size/getStackInSlot。
            Class<?> tile = Class.forName("gregtech.api.interfaces.tileentity.IGregTechTileEntity", false, loader);
            base = owned(type, "getBaseMetaTileEntity", META, tile); baseType = Class.forName(ROOT + "BaseMetaTileEntity", false, loader);
            baseMeta = owned(baseType, "getMetaTileEntity", baseType.getName(), Class.forName("gregtech.api.interfaces.metatileentity.IMetaTileEntity", false, loader));
            baseId = owned(baseType, "getMetaTileID", baseType.getName(), int.class);
            energy = owned(type, "getEUVar", META, long.class); steam = owned(type, "getSteamVar", META, long.class);
            owned(type, "saveNBTData", owner, void.class, NBTTagCompound.class); owned(type, "loadNBTData", owner, void.class, NBTTagCompound.class);
            owned(type, "initDefaultModes", item ? BUS : INPUT, void.class, NBTTagCompound.class);
            owned(type, "isValidSlot", owner, boolean.class, int.class);
            if (item) {
                if ((Integer) call(owned(type, "getCircuitSlot", owner, int.class), prototype) != 0
                    || (Integer) call(owned(type, "getManualSlot", owner, int.class), prototype) != 1) throw gap("ME总线电路/手动本地槽映射变化");
            }
            put = item ? owned(type, "allowPutStack", owner, boolean.class, tile, int.class, ForgeDirection.class, ItemStack.class) : null;
            if (!item) {
                owned(type, "canTankBeFilled", owner, boolean.class); owned(type, "canTankBeEmptied", owner, boolean.class);
                // 父disableFilter仅属继承冗余的前提：ME关闭本地输入，工具操作归补货策略。
                owned(type, "doesEmptyContainers", owner, boolean.class);
                owned(type, "onScrewdriverRightClick", owner, void.class, ForgeDirection.class,
                    net.minecraft.entity.player.EntityPlayer.class, float.class, float.class, float.class, ItemStack.class);
                owned(type, "fill", TANK, int.class, FluidStack.class, boolean.class);
                checkField(type.getField("disableFilter"), INPUT, boolean.class, false);
            }
            getMinimum = owned(type, item ? "getMinAutoPullStackSize" : "getMinAutoPullAmount", owner, int.class);
            setMinimum = owned(type, item ? "setMinAutoPullStackSize" : "setMinAutoPullAmount", owner, void.class, int.class);
            getRefresh = owned(type, "getAutoPullRefreshTime", owner, int.class); setRefresh = owned(type, "setAutoPullRefreshTime", owner, void.class, int.class);
            getAutomatic = owned(type, item ? "isAutoPullItemList" : "isAutoPullFluidList", owner, boolean.class);
            setAutomatic = owned(type, item ? "setAutoPullItemList" : "setAutoPullFluidList", owner, void.class, boolean.class);
            getAllSides = owned(type, "connectsToAllSides", owner, boolean.class); setAllSides = owned(type, "setConnectsToAllSides", owner, void.class, boolean.class);
            Class<?> template = item ? ItemStack.class : FluidStack.class;
            getConfig = owned(type, "getSlotConfig", owner, template, int.class); setConfig = owned(type, "setSlotConfig", owner, void.class, int.class, template);
            ItemStack stack = (ItemStack) call(owned(type, "getStackForm", META, ItemStack.class, long.class), prototype, 1L);
            if (stack == null || stack.getItem() == null || stack.stackSize != 1 || stack.getItemDamage() != id || stack.getTagCompound() != null
                || stack.getItem().getClass() != Class.forName("gregtech.common.blocks.ItemMachines", false, loader)) throw gap("ME输入原成品不符");
            product = stack.getItem(); productName = (String) Item.itemRegistry.getNameForObject(product); productId = Item.getIdFromItem(product);
            if (productName == null) throw gap("ME输入成品无注册名"); shape(prototype, true);
        }
        ItemStack[] shape(Object meta, boolean detached) throws IOException {
            try {
                if (registryField.get(null) != registry || registry.length <= id || registry[id] != prototype || meta == null || meta.getClass() != type
                    || tier.getByte(meta) != tierValue || autoAvailable.getBoolean(meta) != automaticAvailable || !canonical.equals(call(name, meta))
                    || Item.itemRegistry.getObject(productName) != product || Item.getItemById(productId) != product) throw gap("ME输入固定身份/成品/自动能力变化");
                ItemStack[] slots = (ItemStack[]) call(real, meta);
                if (slots == null || slots.length != localSlots) throw gap("ME真实本地backing布局变化");
                Object carrier = call(base, meta);
                if (carrier == null || carrier.getClass() != baseType || call(baseMeta, carrier) != meta || (Integer) call(baseId, carrier) != id)
                    throw gap("ME输入原MTE与载体引用变化");
                TileEntity tile = (TileEntity) carrier;
                if (tile.getWorldObj() == null) { if (!detached) throw gap("ME输入现场缺服务端世界"); }
                else if (tile.getWorldObj().isRemote || tile.getWorldObj().getTileEntity(tile.xCoord, tile.yCoord, tile.zCoord) != tile
                    || tile.getWorldObj().getBlockMetadata(tile.xCoord, tile.yCoord, tile.zCoord) != metadata) throw gap("ME输入现场world/metadata引用变化");
                return slots;
            } catch (IllegalAccessException failure) { throw new IOException("ME固定事实读取失败", failure); }
        }
        void resourceProblem(Object meta) throws IOException {
            ItemStack[] local = shape(meta, true);
            try {
                if (!item && local[0] != null) throw gap("ME流体仓继承库存非空，缺少正常物品恢复入口");
                if (fluid.get(meta) != null) throw gap("ME继承mFluid非空，缺少正常流体恢复入口");
                if ((Long) call(energy, meta) != 0 || (Long) call(steam, meta) != 0) throw gap("ME输入raw能源缺少正常恢复入口");
            } catch (IllegalAccessException failure) { throw new IOException("ME本地资源读取失败", failure); }
        }
        SemanticValue configuration(GregTechMEInputProfile profile, Object meta) throws IOException {
            boolean automatic = (Boolean) call(getAutomatic, meta); List<SemanticValue> templates = new ArrayList<>();
            if (!automatic) for (int slot = 0; slot < GregTechMEInputProfile.TEMPLATE_SLOTS; slot++) {
                Object config = call(getConfig, meta, slot); if (config == null) continue;
                NBTTagCompound tag = new NBTTagCompound();
                if (item) ((ItemStack) config).writeToNBT(tag); else ((FluidStack) config).writeToNBT(tag);
                templates.add(GregTechMEInputProfile.entry(slot, item ? GregTechMEInputCodec.item(tag) : GregTechMEInputCodec.fluid(tag)));
            }
            return GregTechMEInputProfile.value(profile.medium(), automatic, (Integer) call(getMinimum, meta), (Integer) call(getRefresh, meta),
                (Boolean) call(getAllSides, meta), templates);
        }
    }
    private static final class Resources {
        final ItemStack[] slots; final FluidStack fluid; final long energy, steam;
        Resources(Facts facts, Object meta) throws IOException {
            ItemStack[] held = facts.shape(meta, false); slots = new ItemStack[held.length];
            for (int slot = 0; slot < slots.length; slot++) slots[slot] = held[slot] == null ? null : held[slot].copy();
            try { FluidStack value = (FluidStack) facts.fluid.get(meta); fluid = value == null ? null : value.copy(); }
            catch (IllegalAccessException failure) { throw new IOException("ME本地流体守卫读取失败", failure); }
            energy = (Long) call(facts.energy, meta); steam = (Long) call(facts.steam, meta);
        }
        void verify(Facts facts, Object meta) throws IOException {
            Resources after = new Resources(facts, meta);
            for (int slot = 0; slot < slots.length; slot++) if (!ItemStack.areItemStacksEqual(slots[slot], after.slots[slot])) throw gap("ME配置改变真实本地物品键/数量");
            if (energy != after.energy || steam != after.steam || (fluid == null ? after.fluid != null : after.fluid == null || !fluid.isFluidStackIdentical(after.fluid)))
                throw gap("ME配置改变真实流体/能源");
        }
    }
    private static void checkField(Field field, String owner, Class<?> type, boolean immutable) throws IOException {
        int flags = field.getModifiers();
        if (!owner.equals(field.getDeclaringClass().getName()) || field.getType() != type || !Modifier.isPublic(flags) || Modifier.isStatic(flags)
            || Modifier.isFinal(flags) != immutable) throw gap("ME原字段声明变化：" + field.getName());
    }
    private static Method owned(Class<?> type, String name, String owner, Class<?> result, Class<?>... arguments) throws ReflectiveOperationException, IOException {
        Method method = type.getMethod(name, arguments); int flags = method.getModifiers();
        if (!owner.equals(method.getDeclaringClass().getName()) || method.getReturnType() != result || !Modifier.isPublic(flags) || Modifier.isStatic(flags))
            throw gap("ME公开方法最近声明变化：" + name);
        return method;
    }
    private static Object call(Method method, Object target, Object... arguments) throws IOException {
        try { return method.invoke(target, arguments); }
        catch (ReflectiveOperationException | RuntimeException failure) { throw new IOException("ME原生配置/本地事实访问失败：" + method.getName(), ForgeGregTechMachines.cause(failure)); }
    }
    private static ForgeBlockContent.HostEncodingGap gap(String message) { return GregTechMEInputCodec.gap(message); }
}
