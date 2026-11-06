package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.fluids.FluidStack;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechUncertaintyProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 三个精确Uncertainty的来源、零资源形状与正常配置ABI分别固定。 */
final class GregTechUncertaintyCodec {
    static final String TYPE = "tectech.thing.metaTileEntity.hatch.MTEHatchUncertainty", CREATIVE = "tectech.thing.metaTileEntity.hatch.MTEHatchCreativeUncertainty";
    private static final String HATCH = "gregtech.api.metatileentity.implementations.MTEHatch", TANK = "gregtech.api.metatileentity.implementations.MTEBasicTank",
        TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock", META = "gregtech.api.metatileentity.MetaTileEntity", COMMON = "gregtech.api.metatileentity.CommonMetaTileEntity",
        BASE = "gregtech.api.metatileentity.BaseMetaTileEntity", TILE = "gregtech.api.interfaces.tileentity.IGregTechTileEntity", MTE = "gregtech.api.interfaces.metatileentity.IMetaTileEntity";
    private static final String[] RUNTIME = {"mSel", "mMode", "mStatus", "mMat"};
    private GregTechUncertaintyCodec() {}
    static boolean supported(Object prototype) { return prototype != null && (TYPE.equals(prototype.getClass().getName()) || CREATIVE.equals(prototype.getClass().getName())); }
    private static Class<?> nativeClass(String name) throws ClassNotFoundException { return Class.forName(name, false, GregTechUncertaintyCodec.class.getClassLoader()); }
    private static Method method(Class<?> type, String name, String owner, Class<?> result, Class<?>... args) throws ReflectiveOperationException, IOException {
        Method method = type.getMethod(name, args); int flags = method.getModifiers();
        if (!owner.equals(method.getDeclaringClass().getName()) || method.getReturnType() != result || !Modifier.isPublic(flags) || Modifier.isStatic(flags)) throw gap("Uncertainty公开方法最近声明变化：" + name);
        return method;
    }
    private static Field field(Class<?> type, String name, String owner, Class<?> result, boolean fixed) throws ReflectiveOperationException, IOException {
        Field field = type.getField(name); int flags = field.getModifiers();
        if (!owner.equals(field.getDeclaringClass().getName()) || field.getType() != result || !Modifier.isPublic(flags) || Modifier.isStatic(flags) || Modifier.isFinal(flags) != fixed) throw gap("Uncertainty字段声明变化：" + name);
        return field;
    }
    private static Object call(Method method, Object target, Object... args) throws IOException {
        try { return method.invoke(target, args); }
        catch (ReflectiveOperationException | RuntimeException failure) { throw new IOException("Uncertainty原生入口失败：" + method.getName(), ForgeGregTechMachines.cause(failure)); }
    }
    private static Object read(Field field, Object target) throws IOException {
        try { return field.get(target); } catch (IllegalAccessException failure) { throw new IOException("Uncertainty固定来源字段不可读：" + field.getName(), failure); }
    }
    static final class SourceFacts {
        final Object prototype; final Class<?> type, carrier; final Object[] table; final Field registry, tier, inventory, fluid;
        final Method name, size, real, getter, base, baseMeta, baseId, baseType, capacity, euCapacity, steamCapacity, eu, steam;
        final int id, expectedTier, metadata; final String canonical;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; type = prototype.getClass();
            if (!supported(prototype) || type != nativeClass(type.getName())) throw gap("Uncertainty来源classSpace不符");
            Class<?> ancestor = type;
            String[] parents = CREATIVE.equals(type.getName()) ? new String[] {CREATIVE, TYPE, HATCH, TANK, TIERED, META, COMMON} : new String[] {TYPE, HATCH, TANK, TIERED, META, COMMON};
            for (String owner : parents) { if (ancestor != nativeClass(owner)) throw gap("Uncertainty精确父链变化：" + owner); ancestor = ancestor.getSuperclass(); }
            registry = nativeClass("gregtech.api.GregTechAPI").getField("METATILEENTITIES"); int flags = registry.getModifiers();
            if (!registry.getDeclaringClass().getName().equals("gregtech.api.GregTechAPI") || registry.getType() != nativeClass("[Lgregtech.api.interfaces.metatileentity.IMetaTileEntity;")
                || !Modifier.isPublic(flags) || !Modifier.isStatic(flags) || !Modifier.isFinal(flags)) throw gap("Uncertainty原型表声明变化");
            Object raw = registry.get(null); if (!(raw instanceof Object[])) throw gap("Uncertainty原型表不是原MTE数组"); table = (Object[]) raw;
            int found = -1;
            for (int candidate : new int[] {15430, 15431, 15510}) if (table.length > candidate && table[candidate] == prototype) { if (found >= 0) throw gap("Uncertainty原型重复注册"); found = candidate; }
            id = found; canonical = GregTechUncertaintyProfile.canonical(id); expectedTier = GregTechUncertaintyProfile.tier(id);
            if (canonical == null || !(id == 15510 ? CREATIVE : TYPE).equals(type.getName())) throw gap("Uncertainty不属于已核三个成品");
            name = method(type, "getMetaName", COMMON, String.class); size = GregTechInventoryAbi.size(type, COMMON); real = method(type, "getRealInventory", COMMON, ItemStack[].class);
            tier = field(type, "mTier", TIERED, byte.class, true); inventory = field(type, "mInventory", COMMON, ItemStack[].class, true); fluid = field(type, "mFluid", TANK, FluidStack.class, false);
            getter = method(type, "isShowingValues", TYPE, boolean.class);
            base = method(type, "getBaseMetaTileEntity", META, nativeClass(TILE)); carrier = nativeClass(BASE);
            baseMeta = method(carrier, "getMetaTileEntity", BASE, nativeClass(MTE)); baseId = method(carrier, "getMetaTileID", BASE, int.class);
            baseType = method(type, "getTileEntityBaseType", TIERED, byte.class); metadata = ((Byte) call(baseType, prototype)).intValue();
            capacity = method(type, "getCapacity", COMMON, int.class); euCapacity = method(type, "maxEUStore", META, long.class); steamCapacity = method(type, "maxSteamStore", META, long.class);
            eu = method(type, "getEUVar", META, long.class); steam = method(type, "getSteamVar", META, long.class);
            published();
        }
        void published() throws IOException {
            if (read(registry, null) != table || table[id] != prototype) throw gap("Uncertainty固定原型代际已变化");
            layout(prototype);
        }
        void definition(ForgeGregTechMachines.Definition definition, Object binding) throws IOException {
            published();
            if (definition == null || definition.prototype() != prototype || definition.id != id || !canonical.equals(definition.nativeCanonical) || definition.baseType != metadata
                || definition.pipe || definition.circuitSlot != -1 || definition.profiles.binding(GregTechUncertaintyProfile.ID) != binding) throw gap("Uncertainty不属于本用途固定Definition");
        }
        void layout(Object value) throws IOException {
            if (value == null || value.getClass() != type || !(value instanceof IInventory) || !canonical.equals(call(name, value))
                || ((Byte) read(tier, value)).intValue() != expectedTier || !Integer.valueOf(0).equals(call(size, value)) || ((Byte) call(baseType, value)).intValue() != metadata)
                throw gap("Uncertainty固定类型、命名、等级或零槽形状变化");
            Object backing = read(inventory, value);
            if (!(backing instanceof ItemStack[]) || ((ItemStack[]) backing).length != 0 || call(real, value) != backing) throw gap("Uncertainty零槽与真实backing不符");
            if (read(fluid, value) != null || !Integer.valueOf(0).equals(call(capacity, value)) || !Long.valueOf(0).equals(call(euCapacity, value)) || !Long.valueOf(0).equals(call(steamCapacity, value)))
                throw gap("Uncertainty零容量载体含异常真实资源或容量变化");
            // 脱离世界的新实例只核形状；能量getter依赖base，已有载体同时保护异常存量。
            if (call(base, value) != null && (!Long.valueOf(0).equals(call(eu, value)) || !Long.valueOf(0).equals(call(steam, value)))) throw gap("Uncertainty零容量载体含异常能源存量");
        }
        TileEntity live(Object value) throws IOException {
            published(); layout(value); Object host = call(base, value);
            if (host == null || host.getClass() != carrier || !(host instanceof TileEntity) || call(baseMeta, host) != value || !Integer.valueOf(id).equals(call(baseId, host))) throw gap("Uncertainty当前原生载体身份变化");
            TileEntity tile = (TileEntity) host; World world = tile.getWorldObj();
            if (world == null || world.isRemote || tile.isInvalid() || world.getTileEntity(tile.xCoord, tile.yCoord, tile.zCoord) != tile || world.getBlockMetadata(tile.xCoord, tile.yCoord, tile.zCoord) != metadata)
                throw gap("Uncertainty需要当前服务端真实载体");
            return tile;
        }
        SemanticValue current(Object value) throws IOException { live(value); return GregTechUncertaintyProfile.values((Boolean) call(getter, value)); }
        void source(NBTTagCompound tag, NBTTagCompound physical) throws IOException {
            layout(prototype); protect(tag); protect(physical);
            if (tag.hasKey("mShowValues") && (!tag.hasKey("mShowValues", 1) || tag.getByte("mShowValues") < 0 || tag.getByte("mShowValues") > 1)) throw gap("Uncertainty数值提示来源须为0/1 BYTE");
        }
        private void protect(NBTTagCompound tag) throws IOException {
            if (tag.hasKey("Inventory") && (!tag.hasKey("Inventory", 9) || ((net.minecraft.nbt.NBTTagList) tag.getTag("Inventory")).tagCount() != 0)) throw gap("Uncertainty零槽来源含异常真实库存");
            if (tag.hasKey("mFluid")) throw gap("Uncertainty不是本地罐，来源mFluid不能静默清除");
            for (String key : new String[] {"mStoredEnergy", "mStoredSteam"}) if (tag.hasKey(key) && (!tag.hasKey(key, 4) || tag.getLong(key) != 0)) throw gap("Uncertainty零容量来源含异常能源：" + key);
        }
    }
    static final class OperationFacts {
        final SourceFacts source; final Method setter, create, save, stack; final Item product; final String productName; final int productId;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source; Class<?> type = source.type;
            setter = method(type, "setShowValues", TYPE, void.class, boolean.class);
            create = method(type, "newMetaEntity", type.getName(), nativeClass(MTE), nativeClass(TILE));
            save = method(type, "saveNBTData", TYPE, void.class, NBTTagCompound.class); method(type, "loadNBTData", TYPE, void.class, NBTTagCompound.class);
            method(type, "initDefaultModes", COMMON, void.class, NBTTagCompound.class); stack = method(type, "getStackForm", META, ItemStack.class, long.class);
            ItemStack item = (ItemStack) call(stack, source.prototype, 1L);
            if (item == null || item.stackSize != 1 || item.getItemDamage() != source.id || item.hasTagCompound() || item.getItem() == null || item.getItem().getClass() != nativeClass("gregtech.common.blocks.ItemMachines")) throw gap("Uncertainty原注册成品身份变化");
            product = item.getItem(); productName = (String) Item.itemRegistry.getNameForObject(product); productId = Item.getIdFromItem(product);
        }
        void available(ForgeGregTechMachines.Definition definition) throws IOException {
            source.published();
            ItemStack item = definition.stack();
            if (productName == null || Item.itemRegistry.getObject(productName) != product || Item.getItemById(productId) != product || item == null || item.getItem() != product || item.stackSize != 1 || item.getItemDamage() != source.id || item.hasTagCompound()) throw gap("Uncertainty固定成品代际变化");
        }
        void initialize(NBTTagCompound target) throws IOException {
            boolean missing = false; for (String key : RUNTIME) if (!target.hasKey(key)) missing = true;
            if (!missing) return; // fresh运行根完整时原样保留，不额外消耗一次构造随机数。
            // 原两种newMetaEntity均不读取传入base；当次独立构造只生成正常初态，不绑定world或tick。
            // 普通型构造会消耗原TecTech随机序列，Creative沿其原no-op regenerate保500初态。
            Object fresh = call(create, source.prototype, (Object) null); source.layout(fresh);
            if (fresh == source.prototype || call(source.base, fresh) != null) throw gap("Uncertainty正常初态工厂没有产生独立未挂载实例");
            NBTTagCompound defaults = new NBTTagCompound(); call(save, fresh, defaults);
            for (String key : RUNTIME) {
                if (!defaults.hasKey(key)) throw gap("Uncertainty原构造保存缺少初态根：" + key);
                if (!target.hasKey(key)) target.setTag(key, defaults.getTag(key).copy());
            }
        }
        void apply(Object meta, SemanticValue values) throws IOException {
            TileEntity tile = source.live(meta); boolean wanted = SemanticFields.flag(values, "show_values");
            if (!Boolean.valueOf(wanted).equals(call(source.getter, meta))) call(setter, meta, wanted);
            source.live(meta);
            if (!Boolean.valueOf(wanted).equals(call(source.getter, meta))) throw gap("Uncertainty正常数值提示配置写后读回不符");
            tile.markDirty();
        }
    }
    static ForgeBlockContent.HostEncodingGap gap(String reason) { return new ForgeBlockContent.HostEncodingGap(reason); }
}
