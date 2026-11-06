package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Map;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidStack;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.instance.MaterialContainer;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechPHSensorProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;

/** 精确pH Sensor的GUI配置owner；共同设置、背景观察与真实资源仍由原职责提供。 */
public final class GregTechPHSensorBinding implements GregTechMetaBindings.Binding {
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) { return configurationAvailable(definition); }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) { return required(definition, state); }
    public static final String TYPE = "gregtech.common.tileentities.machines.multi.purification.MTEHatchPHSensor";
    private static final String HATCH = "gregtech.api.metatileentity.implementations.MTEHatch", TANK = "gregtech.api.metatileentity.implementations.MTEBasicTank",
        TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock", META = "gregtech.api.metatileentity.MetaTileEntity",
        COMMON = "gregtech.api.metatileentity.CommonMetaTileEntity";
    public static boolean supported(Object prototype) { return prototype != null && TYPE.equals(prototype.getClass().getName()); }
    @Override public boolean probe(Object prototype) { return supported(prototype); }
    public static boolean configurationAvailable(ForgeGregTechMachines.Definition definition) {
        return definition != null && supported(definition.prototype()) && definition.phSensorFacts != null && definition.profiles.has(GregTechPHSensorProfile.ID);
    }
    public static String required(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        if (!supported(definition.prototype())) return "";
        if (!configurationAvailable(definition)) return "pH Sensor缺少固定配置事实或profile";
        String problem = GregTechPHSensorProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechPHSensorProfile.ID));
        return problem.isEmpty() ? definition.phSensorFacts.targetProblem(state) : problem;
    }
    @Override public boolean permitsLocalDefaultModes(ForgeGregTechMachines.Definition definition, String declaringOwner) {
        return TYPE.equals(declaringOwner) && configurationAvailable(definition)
            && definition.profiles.binding(GregTechPHSensorProfile.ID) == this;
    }
    private static Facts facts(ForgeGregTechMachines.Definition definition) throws IOException {
        if (!supported(definition.prototype()) || definition.id != 9407 || definition.phSensorFacts == null) throw gap("pH Sensor缺固定9407原生事实");
        return definition.phSensorFacts;
    }
    public static void nativeAvailable(ForgeGregTechMachines.Definition definition, Object meta) throws IOException { facts(definition).shape(meta, false); }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound source, NBTTagCompound physical, int slots) throws IOException {
        facts(definition).source(source, slots);
        return GregTechPHSensorProfile.values(source.getDouble("mThreshold"), source.getBoolean("mInverted"));
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        String problem = GregTechPHSensorProfile.INSTANCE.validate(value); if (!problem.isEmpty()) throw gap(problem);
        facts(definition).shape(meta == null ? definition.prototype() : meta, meta == null);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue value, Object meta) throws IOException {
        preflight(definition, value, meta); Facts facts = facts(definition);
        NBTTagCompound retained = facts.retained(meta);
        // 与原GUI相同的两个公开setter；不改isOn、active、pH、红石输出或控制器运行对象。
        call(facts.setThreshold, meta, GregTechPHSensorProfile.threshold(value));
        call(facts.setInverted, meta, SemanticFields.flag(value, "inverted"));
        if (!value.equals(facts.configuration(meta))) throw new IOException("pH Sensor阈值/反相公开读回不符");
        facts.shape(meta, false);
        if (!retained.equals(facts.retained(meta))) throw new IOException("pH Sensor设置改变了其余持久资料");
    }
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        preflight(definition, value, null);
        tag.setDouble("mThreshold", GregTechPHSensorProfile.threshold(value));
        tag.setBoolean("mInverted", SemanticFields.flag(value, "inverted"));
    }
    /** 原注册初发布绑定，profile/盖板普通重组复用这份Facts。 */
    static Facts bind(Object[] registry, int id, int metadata, Object prototype, String canonical, MaterialContainer.Key item) {
        if (!supported(prototype)) return null;
        try { return new Facts(registry, id, metadata, prototype, canonical, item); }
        catch (ReflectiveOperationException | IOException | LinkageError unavailable) {
            org.apache.logging.log4j.LogManager.getLogger(GregTechPHSensorBinding.class).warn("pH Sensor固定事实准入失败：" + canonical + " #" + id, unavailable); return null;
        }
    }
    static final class Facts {
        final Object[] registry; final Object prototype; final int metadata, itemId; final String canonical, itemName;
        final Class<?> type, baseType; final Field registryField, tier, fluid; final Item item;
        final Method name, real, size, capacity, energy, steam, euCapacity, steamCapacity, base, baseMeta, baseId, save,
            getThreshold, setThreshold, isInverted, setInverted;
        final Method[] containerModes;
        Facts(Object[] registry, int id, int metadata, Object prototype, String canonical, MaterialContainer.Key itemKey) throws ReflectiveOperationException, IOException {
            this.registry = registry; this.prototype = prototype; this.metadata = metadata; this.canonical = canonical; type = prototype.getClass();
            if (id != 9407 || !"hatch.phsensor".equals(canonical)) throw gap("pH Sensor只接9407及原canonical");
            ClassLoader loader = type.getClassLoader(); Class<?> ancestor = type;
            for (String owner : new String[] {TYPE, HATCH, TANK, TIERED, META, COMMON}) {
                if (ancestor != Class.forName(owner, false, loader) || ancestor != Class.forName(owner, false, GregTechPHSensorBinding.class.getClassLoader()))
                    throw gap("pH Sensor父链/classSpace变化：" + owner);
                ancestor = ancestor.getSuperclass();
            }
            Class<?> api = Class.forName("gregtech.api.GregTechAPI", false, loader); registryField = api.getField("METATILEENTITIES");
            if (registryField.getDeclaringClass() != api || !Modifier.isStatic(registryField.getModifiers()) || !Modifier.isFinal(registryField.getModifiers())
                || !registryField.getType().isArray() || !registryField.getType().getComponentType().getName().equals("gregtech.api.interfaces.metatileentity.IMetaTileEntity")) throw gap("pH Sensor注册表ABI变化");
            tier = type.getField("mTier");
            if (!tier.getDeclaringClass().getName().equals(TIERED) || tier.getType() != byte.class || Modifier.isStatic(tier.getModifiers()) || !Modifier.isFinal(tier.getModifiers())) throw gap("pH Sensor tier ABI变化");
            fluid = type.getField("mFluid");
            if (!fluid.getDeclaringClass().getName().equals(TANK) || fluid.getType() != FluidStack.class || Modifier.isStatic(fluid.getModifiers()) || Modifier.isFinal(fluid.getModifiers())) throw gap("pH Sensor继承流体ABI变化");
            name = owned(type, "getMetaName", COMMON, String.class); real = owned(type, "getRealInventory", COMMON, ItemStack[].class);
            size = GregTechInventoryAbi.size(type, COMMON); GregTechInventoryAbi.get(type, COMMON); GregTechInventoryAbi.set(type, META);
            getThreshold = owned(type, "getThreshold", TYPE, double.class); setThreshold = owned(type, "setThreshold", TYPE, void.class, double.class);
            isInverted = owned(type, "isInverted", TYPE, boolean.class); setInverted = owned(type, "setInverted", TYPE, void.class, boolean.class);
            save = owned(type, "saveNBTData", TYPE, void.class, NBTTagCompound.class); owned(type, "loadNBTData", TYPE, void.class, NBTTagCompound.class);
            owned(type, "initDefaultModes", TYPE, void.class, NBTTagCompound.class); owned(type, "isFacingValid", TYPE, boolean.class, ForgeDirection.class);
            owned(type, "isValidSlot", TYPE, boolean.class, int.class);
            capacity = owned(type, "getCapacity", COMMON, int.class); euCapacity = owned(type, "maxEUStore", META, long.class); steamCapacity = owned(type, "maxSteamStore", META, long.class);
            energy = owned(type, "getEUVar", META, long.class); steam = owned(type, "getSteamVar", META, long.class);
            containerModes = new Method[] {owned(type, "doesFillContainers", HATCH, boolean.class), owned(type, "doesEmptyContainers", HATCH, boolean.class),
                owned(type, "canTankBeFilled", HATCH, boolean.class), owned(type, "canTankBeEmptied", HATCH, boolean.class)};
            base = owned(type, "getBaseMetaTileEntity", META, Class.forName("gregtech.api.interfaces.tileentity.IGregTechTileEntity", false, loader));
            baseType = Class.forName("gregtech.api.metatileentity.BaseMetaTileEntity", false, loader);
            baseMeta = owned(baseType, "getMetaTileEntity", baseType.getName(), Class.forName("gregtech.api.interfaces.metatileentity.IMetaTileEntity", false, loader));
            baseId = owned(baseType, "getMetaTileID", baseType.getName(), int.class);
            itemName = itemKey.identity; Object nativeItem = Item.itemRegistry.getObject(itemName);
            if (!(nativeItem instanceof Item) || nativeItem.getClass() != Class.forName("gregtech.common.blocks.ItemMachines", false, loader) || itemKey.damage != 9407) throw gap("pH Sensor成品引用不是本机ItemMachines");
            item = (Item) nativeItem; itemId = Item.getIdFromItem(item); shape(prototype, true);
        }
        void published() throws IOException {
            try {
                if (registryField.get(null) != registry || registry.length <= 9407 || registry[9407] != prototype || prototype.getClass() != type || tier.getByte(prototype) != 7
                    || !canonical.equals(call(name, prototype)) || Item.itemRegistry.getObject(itemName) != item || Item.getItemById(itemId) != item || !itemName.equals(Item.itemRegistry.getNameForObject(item)))
                    throw gap("pH Sensor固定注册、原型或成品引用变化");
            } catch (IllegalAccessException failure) { throw new IOException("pH Sensor发布事实读取失败", failure); }
        }
        void shape(Object value, boolean detached) throws IOException {
            published();
            try {
                if (value == null || value.getClass() != type || tier.getByte(value) != 7 || !canonical.equals(call(name, value)) || (Integer) call(size, value) != 0) throw gap("pH Sensor现场身份/tier/公开零槽变化");
                ItemStack[] inventory = (ItemStack[]) call(real, value); if (inventory == null || inventory.length != 0) throw gap("pH Sensor底层库存不是原零槽");
                if ((Integer) call(capacity, value) != 0 || (Long) call(euCapacity, value) != 0 || (Long) call(steamCapacity, value) != 0) throw gap("pH Sensor额定资源容量变化");
                for (Method mode : containerModes) if (!Boolean.FALSE.equals(call(mode, value))) throw gap("pH Sensor固定容器/流体能力变化");
                if (fluid.get(value) != null || (Long) call(energy, value) != 0 || (Long) call(steam, value) != 0) throw gap("pH Sensor保留非空继承流体或raw能源，缺少正常恢复入口");
                Object carrier = call(base, value);
                if (carrier == null || carrier.getClass() != baseType || call(baseMeta, carrier) != value || (Integer) call(baseId, carrier) != 9407) throw gap("pH Sensor载体与原MTE引用变化");
                TileEntity tile = (TileEntity) carrier;
                if (tile.getWorldObj() == null) { if (!detached) throw gap("pH Sensor现场缺服务端世界"); }
                else if (tile.getWorldObj().isRemote || tile.getWorldObj().getTileEntity(tile.xCoord, tile.yCoord, tile.zCoord) != tile
                    || tile.getWorldObj().getBlockMetadata(tile.xCoord, tile.yCoord, tile.zCoord) != metadata) throw gap("pH Sensor现场world/metadata引用变化");
            } catch (IllegalAccessException failure) { throw new IOException("pH Sensor零资源形状读取失败", failure); }
        }
        void source(NBTTagCompound source, int slots) throws IOException {
            published();
            if (slots != 0 || !source.hasKey("Inventory", 9)) throw gap("pH Sensor来源须为原零槽Inventory");
            NBTTagList inventory = (NBTTagList) source.getTag("Inventory");
            if (inventory.tagCount() != 0 || (inventory.func_150303_d() != 0 && inventory.func_150303_d() != 10)) throw gap("pH Sensor来源Inventory非空或列表类型不符");
            NBTTagCompound owned = new NBTTagCompound();
            for (String key : GregTechPHSensorProfile.INSTANCE.sourceFields()) if (source.hasKey(key)) owned.setTag(key, source.getTag(key).copy());
            String problem = GregTechPHSensorProfile.INSTANCE.sourceProblem(ForgeSemanticNbt.project(owned)); if (!problem.isEmpty()) throw gap(problem);
            if (source.hasKey("mFluid")) throw gap("pH Sensor来源继承流体保留给共同资源，缺少正常恢复入口");
            for (String field : new String[] {"mStoredEnergy", "mStoredSteam"}) if (source.hasKey(field) && (!source.hasKey(field, 4) || source.getLong(field) != 0)) throw gap("pH Sensor来源能源须为LONG0：" + field);
        }
        String targetProblem(SemanticValue state) {
            SemanticValue inventory = SemanticFields.get(state, "inventory"), items = SemanticFields.get(inventory, "items");
            if (inventory != null && (SemanticFields.integer(inventory, "slots", -1) != 0 || items == null || items.type != SemanticValue.Type.LIST || !items.list().isEmpty())) return "pH Sensor正式库存只能原零槽空布局";
            SemanticValue resources = SemanticFields.get(state, "resources");
            if (resources != null) {
                if (resources.type != SemanticValue.Type.PROPERTIES) return "pH Sensor资源不是compound";
                for (Map.Entry<String, SemanticValue> entry : resources.propertyValues().entrySet()) {
                    String key = entry.getKey(); SemanticValue value = entry.getValue();
                    if ((key.equals("stored_energy") || key.equals("stored_steam")) && value.type == SemanticValue.Type.LONG && value.bits() == 0) continue;
                    if (key.equals("fluids") && value.type == SemanticValue.Type.PROPERTIES && value.propertyValues().isEmpty()) continue;
                    return "pH Sensor不承担非零或未知正式资源：" + key;
                }
            }
            return "";
        }
        SemanticValue configuration(Object meta) throws IOException { return GregTechPHSensorProfile.values((Double) call(getThreshold, meta), (Boolean) call(isInverted, meta)); }
        NBTTagCompound retained(Object meta) throws IOException {
            NBTTagCompound tag = new NBTTagCompound(); call(save, meta, tag);
            for (String key : GregTechPHSensorProfile.INSTANCE.sourceFields()) tag.removeTag(key);
            return tag;
        }
    }
    private static Method owned(Class<?> type, String method, String owner, Class<?> result, Class<?>... arguments) throws ReflectiveOperationException, IOException {
        Method value = type.getMethod(method, arguments);
        if (!value.getDeclaringClass().getName().equals(owner) || value.getReturnType() != result || !Modifier.isPublic(value.getModifiers()) || Modifier.isStatic(value.getModifiers())) throw gap("pH Sensor公开ABI最近声明不符：" + method);
        return value;
    }
    private static Object call(Method method, Object target, Object... arguments) throws IOException {
        try { return method.invoke(target, arguments); }
        catch (ReflectiveOperationException | RuntimeException failure) { throw new IOException("pH Sensor公开配置ABI失败：" + method.getName(), ForgeGregTechMachines.cause(failure)); }
    }
    private static ForgeBlockContent.HostEncodingGap gap(String reason) { return new ForgeBlockContent.HostEncodingGap(reason); }
}
