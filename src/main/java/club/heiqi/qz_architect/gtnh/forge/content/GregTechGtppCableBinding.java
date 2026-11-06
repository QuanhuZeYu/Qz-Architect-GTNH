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
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechGtppCableProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;

/** 原型与正常放置类型分别固定；仅已核 RedstoneAlloy 接受原生退回 MTECable。 */
public final class GregTechGtppCableBinding implements GregTechMetaBindings.Binding {
    public static final String TYPE = "gtPlusPlus.xmod.gregtech.api.metatileentity.implementations.GTPPMTECable";
    public static final String CABLE = "gregtech.api.metatileentity.implementations.MTECable";
    private static final String PIPE = "gregtech.api.metatileentity.MetaPipeEntity", COMMON = "gregtech.api.metatileentity.CommonMetaTileEntity",
        BASE = "gregtech.api.metatileentity.BaseMetaPipeEntity";
    private final Object prototype;
    private final SourceFacts source;
    private final OperationFacts operations;
    private final String problem;
    public GregTechGtppCableBinding() { this(null, null, null, "GT++ Cable 尚未绑定固定原型"); }
    private GregTechGtppCableBinding(Object prototype, SourceFacts source, OperationFacts operations, String problem) {
        this.prototype = prototype; this.source = source; this.operations = operations; this.problem = problem;
    }
    public static boolean supported(Object prototype) { return prototype != null && TYPE.equals(prototype.getClass().getName()); }
    @Override public boolean probe(Object prototype) { return supported(prototype); }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) {
        if (!supported(prototype)) return null;
        if (this.prototype == prototype) return this;
        SourceFacts source = null;
        try {
            source = new SourceFacts(prototype);
            return new GregTechGtppCableBinding(prototype, source, new OperationFacts(source), "");
        } catch (ReflectiveOperationException | IOException | LinkageError unavailable) {
            org.apache.logging.log4j.LogManager.getLogger(GregTechGtppCableBinding.class).warn("GT++ Cable 固定事实缺口", unavailable);
            return new GregTechGtppCableBinding(prototype, source, null, "GT++ Cable 固定操作事实不可用：" + unavailable.getClass().getSimpleName());
        }
    }
    private SourceFacts source(ForgeGregTechMachines.Definition definition) throws IOException {
        if (source == null) throw gap(problem);
        source.definition(definition);
        if (definition.profiles.binding(GregTechGtppCableProfile.ID) != this) throw gap("GT++ Cable 不属于本次固定 Binding");
        return source;
    }
    private OperationFacts require(ForgeGregTechMachines.Definition definition) throws IOException {
        source(definition); if (operations == null) throw gap(problem); operations.shape(prototype, true);
        if (definition.baseType != operations.baseMetadata || definition.stack().getItem() != operations.product) throw gap("GT++ Cable Definition 成品或metadata不符");
        return operations;
    }
    /** 客户端只读描述仍核同一 Binding 的不可变注册/规格事实。 */
    public static void requireDefinition(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechMetaBindings.Binding binding = definition.profiles.binding(GregTechGtppCableProfile.ID);
        if (!(binding instanceof GregTechGtppCableBinding)) throw gap("GT++ Cable 缺少所属固定 Binding");
        ((GregTechGtppCableBinding) binding).require(definition);
    }
    @Override public boolean acceptsRuntimeClass(ForgeGregTechMachines.Definition definition, Class<?> actual) {
        try {
            OperationFacts fixed = require(definition);
            return !source.hypogen && actual == fixed.runtimeType && CABLE.equals(actual.getName());
        } catch (IOException unavailable) { return false; }
    }
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) {
        return definition != null && definition.prototype() == prototype && definition.profiles.binding(GregTechGtppCableProfile.ID) == this;
    }
    @Override public boolean permitsLocalDefaultModes(ForgeGregTechMachines.Definition definition, String owner) { return supportsLocalConfiguration(definition) && PIPE.equals(owner); }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try {
            require(definition);
            String invalid = GregTechGtppCableProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechGtppCableProfile.ID), state);
            SemanticValue inventory = SemanticFields.get(state, "inventory"), items = SemanticFields.get(inventory, "items");
            if (invalid.isEmpty() && inventory != null && (SemanticFields.integer(inventory, "slots", -1) != 0 || items == null || items.type != SemanticValue.Type.LIST || !items.list().isEmpty()))
                return "GT++ Cable 正常本地库存须为零槽空列表";
            return invalid;
        } catch (IOException unavailable) { return unavailable.getMessage(); }
    }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        SourceFacts fixed = source(definition);
        if (meta != null && (!(meta instanceof IInventory) || ((IInventory) meta).getSizeInventory() != 0 || !fixed.canonical.equals(call(fixed.name, meta))))
            throw gap("GT++ Cable 来源须保持同名零槽布局");
        return 0;
    }
    /** 零槽布局仍有所属视图，避免Host回退到通用或网络代理库存。 */
    @Override public ForgeInventoryConstruction.Access localInventory(final ForgeGregTechMachines.Definition definition, SemanticValue state, final TileEntity tile, final Object meta) throws IOException {
        final OperationFacts fixed = require(definition); fixed.shape(meta, false);
        if (call(fixed.base, meta) != tile) throw gap("GT++ Cable 零槽视图不是目标载体");
        return new ForgeInventoryConstruction.Access() {
            private void current() {
                try { require(definition).shape(meta, false); }
                catch (IOException unavailable) { throw new IllegalStateException("GT++ Cable 零槽库存事实变化", unavailable); }
            }
            private IndexOutOfBoundsException absent() { current(); return new IndexOutOfBoundsException("GT++ Cable 没有本地库存槽"); }
            public int size() { current(); return 0; }
            public ItemStack get(int slot) { throw absent(); }
            public void set(int slot, ItemStack stack) { throw absent(); }
            public boolean accepts(int slot, ItemStack stack) { current(); return false; }
            public int limit(int slot, ItemStack stack) { current(); return 0; }
        };
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound source, NBTTagCompound physical, int slots) throws IOException {
        source(definition); if (slots != 0) throw gap("GT++ Cable 来源不属正常零槽布局"); return GregTechGtppCableProfile.values();
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        String invalid = GregTechGtppCableProfile.INSTANCE.validate(value); if (!invalid.isEmpty()) throw gap(invalid);
        require(definition).shape(meta == null ? prototype : meta, meta == null);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException { preflight(definition, value, meta); }
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException { preflight(definition, value, null); }

    /** 正式来源映射不依赖操作 ABI，未知扩展根继续由共同来源合同拒绝。 */
    private static final class SourceFacts {
        final Object prototype; final Class<?> type; final Field registryField; final Object[] registry; final Method name;
        final int id; final String canonical; final boolean hypogen;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; type = nativeClass(TYPE, prototype.getClass().getClassLoader());
            if (prototype.getClass() != type) throw gap("GT++ Cable 来源 exact classSpace 不符");
            Class<?> api = nativeClass("gregtech.api.GregTechAPI", type.getClassLoader()); registryField = api.getField("METATILEENTITIES");
            publicField(registryField, api.getName(), nativeClass("[Lgregtech.api.interfaces.metatileentity.IMetaTileEntity;", type.getClassLoader()), true, true);
            registry = (Object[]) registryField.get(null); int found = -1;
            for (int i = 0; i < registry.length; i++) if (registry[i] == prototype) { if (found >= 0) throw gap("GT++ Cable 原型注册重复"); found = i; }
            id = found; canonical = GregTechGtppCableProfile.canonical(id); hypogen = GregTechGtppCableProfile.hypogen(id);
            name = owned(type, "getMetaName", COMMON, String.class);
            if (canonical == null || !canonical.equals(call(name, prototype))) throw gap("GT++ Cable 不属于已核18项注册身份");
        }
        void published() throws IOException {
            try {
                if (registryField.get(null) != registry || registry.length <= id || registry[id] != prototype || !canonical.equals(call(name, prototype))) throw gap("GT++ Cable 固定注册原型变化");
            } catch (IllegalAccessException failure) { throw new IOException("GT++ Cable 注册事实读取失败", failure); }
        }
        void definition(ForgeGregTechMachines.Definition definition) throws IOException {
            published();
            if (definition == null || definition.prototype() != prototype || definition.id != id || !canonical.equals(definition.nativeCanonical)
                || !definition.pipe || !"cable".equals(definition.family) || definition.circuitSlot != -1) throw gap("GT++ Cable Definition 与固定注册身份不符");
        }
    }
    /** 只固定材料、尺寸、额定规格与零槽/载体 ABI；不读取图、路径、传输计数或网络就绪。 */
    private static final class OperationFacts {
        final SourceFacts source; final Class<?> runtimeType, carrierType; final Field material, customMaterial, rgb, thickness, loss, amperage, voltage, insulated, shock;
        final Object materialValue, customValue; final short[] color; final int thicknessBits, baseMetadata; final long lossValue, amperageValue, voltageValue;
        final boolean insulatedValue, shockValue; final Method real, size, base, baseMeta, baseId, metadata; final Item product; final int productId; final String productName;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source; Class<?> type = source.type; ClassLoader loader = type.getClassLoader(); Class<?> ancestor = type;
            for (String owner : new String[] {TYPE, CABLE, PIPE, COMMON}) {
                if (ancestor != nativeClass(owner, loader)) throw gap("GT++ Cable exact 父链变化：" + owner);
                ancestor = ancestor.getSuperclass();
            }
            runtimeType = source.hypogen ? type : nativeClass(CABLE, loader); carrierType = nativeClass(BASE, loader);
            material = immutable(type, "mMaterial", nativeClass("gregtech.api.enums.Materials", loader));
            thickness = immutable(type, "mThickNess", float.class); loss = immutable(type, "mCableLossPerMeter", long.class);
            amperage = immutable(type, "mAmperage", long.class); voltage = immutable(type, "mVoltage", long.class);
            insulated = immutable(type, "mInsulated", boolean.class); shock = immutable(type, "mCanShock", boolean.class);
            customMaterial = privateField(type, "material", nativeClass("gtPlusPlus.core.material.Material", loader), false);
            rgb = privateField(type, "rgb", short[].class, true); materialValue = material.get(source.prototype); customValue = customMaterial.get(source.prototype);
            short[] sourceColor = (short[]) rgb.get(source.prototype);
            if (sourceColor == null || sourceColor.length != 4) throw gap("GT++ Cable 原型缺少四通道颜色");
            color = sourceColor.clone();
            if (source.hypogen) {
                Object hypogen = nativeClass("gtPlusPlus.core.material.MaterialsElements$STANDALONE", loader).getField("HYPOGEN").get(null);
                if (materialValue != null || customValue != hypogen) throw gap("Hypogen 正常派生构造材料不符");
            } else if (customValue != null || materialValue != material.getType().getField("RedstoneAlloy").get(null)) throw gap("RedstoneAlloy 正常基础构造材料不符");
            thicknessBits = Float.floatToIntBits(thickness.getFloat(source.prototype)); lossValue = loss.getLong(source.prototype);
            amperageValue = amperage.getLong(source.prototype); voltageValue = voltage.getLong(source.prototype);
            insulatedValue = insulated.getBoolean(source.prototype); shockValue = shock.getBoolean(source.prototype);
            float diameter = Float.intBitsToFloat(thicknessBits);
            if (!Float.isFinite(diameter) || diameter <= 0 || diameter > 1 || lossValue < 0 || amperageValue <= 0 || voltageValue <= 0 || color.length != 4) throw gap("GT++ Cable 正常固定规格或颜色形状不符");
            for (short component : color) if (component < 0 || component > 255) throw gap("GT++ Cable 原型颜色越界");
            Class<?> tile = nativeClass("gregtech.api.interfaces.tileentity.IGregTechTileEntity", loader), meta = nativeClass("gregtech.api.interfaces.metatileentity.IMetaTileEntity", loader);
            owned(type, "newMetaEntity", TYPE, meta, tile); owned(runtimeType, "saveNBTData", CABLE, void.class, NBTTagCompound.class); owned(runtimeType, "loadNBTData", CABLE, void.class, NBTTagCompound.class);
            owned(type, "initDefaultModes", PIPE, void.class, NBTTagCompound.class);
            real = owned(type, "getRealInventory", COMMON, ItemStack[].class); size = GregTechInventoryAbi.size(type, COMMON);
            base = owned(type, "getBaseMetaTileEntity", PIPE, tile); baseMeta = owned(carrierType, "getMetaTileEntity", BASE, meta); baseId = owned(carrierType, "getMetaTileID", BASE, int.class);
            metadata = owned(type, "getTileEntityBaseType", CABLE, byte.class); baseMetadata = (Byte) call(metadata, source.prototype);
            ItemStack form = (ItemStack) call(owned(type, "getStackForm", PIPE, ItemStack.class, long.class), source.prototype, 1L);
            if (form == null || form.stackSize != 1 || form.getItemDamage() != source.id || form.getTagCompound() != null || form.getItem() == null
                || form.getItem().getClass() != nativeClass("gregtech.common.blocks.ItemMachines", loader)) throw gap("GT++ Cable 成品身份变化");
            product = form.getItem(); productId = Item.getIdFromItem(product); productName = (String) Item.itemRegistry.getNameForObject(product);
            shape(source.prototype, true);
        }
        void shape(Object value, boolean detached) throws IOException {
            source.published();
            try {
                if (value == null || value.getClass() != (value == source.prototype ? source.type : runtimeType) || !source.canonical.equals(call(source.name, value))
                    || material.get(value) != materialValue || Float.floatToIntBits(thickness.getFloat(value)) != thicknessBits || loss.getLong(value) != lossValue
                    || amperage.getLong(value) != amperageValue || voltage.getLong(value) != voltageValue || insulated.getBoolean(value) != insulatedValue || shock.getBoolean(value) != shockValue
                    || (Byte) call(metadata, value) != baseMetadata) throw gap("GT++ Cable 现场类型、材料或固定规格不符");
                if (value.getClass() == source.type && (customMaterial.get(value) != customValue || !java.util.Arrays.equals(color, (short[]) rgb.get(value)))) throw gap("GT++ Cable 派生材质事实变化");
                ItemStack[] slots = (ItemStack[]) call(real, value);
                if (slots == null || slots.length != 0 || (Integer) call(size, value) != 0) throw gap("GT++ Cable 正常零槽布局变化");
                if (productName == null || Item.itemRegistry.getObject(productName) != product || Item.getItemById(productId) != product) throw gap("GT++ Cable 成品物品注册变化");
                Object carrier = call(base, value);
                if (carrier == null || carrier.getClass() != carrierType || call(baseMeta, carrier) != value || (Integer) call(baseId, carrier) != source.id) throw gap("GT++ Cable 现场载体身份不符");
                TileEntity tile = (TileEntity) carrier;
                if (tile.getWorldObj() == null) { if (!detached) throw gap("GT++ Cable 现场缺少服务端世界"); }
                else if (tile.getWorldObj().isRemote || tile.getWorldObj().getTileEntity(tile.xCoord, tile.yCoord, tile.zCoord) != tile
                    || tile.getWorldObj().getBlockMetadata(tile.xCoord, tile.yCoord, tile.zCoord) != baseMetadata) throw gap("GT++ Cable 现场世界或 metadata 变化");
            } catch (IllegalAccessException failure) { throw new IOException("GT++ Cable 固定事实读取失败", failure); }
        }
    }
    private static Class<?> nativeClass(String name, ClassLoader loader) throws ClassNotFoundException, IOException {
        Class<?> type = Class.forName(name, false, loader);
        if (type != Class.forName(name, false, GregTechGtppCableBinding.class.getClassLoader())) throw gap("GT++ Cable classSpace 不符：" + name);
        return type;
    }
    private static Field immutable(Class<?> type, String name, Class<?> result) throws ReflectiveOperationException, IOException {
        Field field = type.getField(name); publicField(field, CABLE, result, false, true); return field;
    }
    private static Field privateField(Class<?> type, String name, Class<?> result, boolean immutable) throws ReflectiveOperationException, IOException {
        Field field = type.getDeclaredField(name); int flags = field.getModifiers();
        if (field.getType() != result || !Modifier.isPrivate(flags) || Modifier.isStatic(flags) || Modifier.isFinal(flags) != immutable) throw gap("GT++ Cable 私有只读事实声明变化：" + name);
        field.setAccessible(true); return field;
    }
    private static void publicField(Field field, String owner, Class<?> result, boolean global, boolean immutable) throws IOException {
        int flags = field.getModifiers();
        if (!field.getDeclaringClass().getName().equals(owner) || field.getType() != result || !Modifier.isPublic(flags)
            || Modifier.isStatic(flags) != global || Modifier.isFinal(flags) != immutable) throw gap("GT++ Cable 公开字段声明变化：" + field.getName());
    }
    private static Method owned(Class<?> type, String name, String owner, Class<?> result, Class<?>... args) throws ReflectiveOperationException, IOException {
        Method method = type.getMethod(name, args); int flags = method.getModifiers();
        if (!method.getDeclaringClass().getName().equals(owner) || method.getReturnType() != result || !Modifier.isPublic(flags) || Modifier.isStatic(flags)) throw gap("GT++ Cable 公开 ABI 最近声明变化：" + name);
        return method;
    }
    private static Object call(Method method, Object target, Object... args) throws IOException {
        try { return method.invoke(target, args); }
        catch (ReflectiveOperationException | RuntimeException failure) { throw new IOException("GT++ Cable 原生只读调用失败：" + method.getName(), ForgeGregTechMachines.cause(failure)); }
    }
    private static ForgeBlockContent.HostEncodingGap gap(String reason) { return new ForgeBlockContent.HostEncodingGap(reason); }
}
