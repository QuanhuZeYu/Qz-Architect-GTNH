package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.lang.reflect.Method;
import java.util.Map;
import net.minecraft.item.Item;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.instance.MaterialContainer;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechPHSensorProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;

/** pH叶保留Definition固定Facts及完整world/source/target/retained门禁，不降为其它传感器的最小交集。 */
public final class GregTechPHSensorBinding extends GregTechSensorBindingBase<GregTechPHSensorBinding.Facts> {
    public static final String TYPE = "gregtech.common.tileentities.machines.multi.purification.MTEHatchPHSensor";
    private static final Sensor SENSOR = new Sensor(TYPE, 9407, "hatch.phsensor", 7, GregTechPHSensorProfile.ID, GregTechPHSensorProfile.INSTANCE, "pH Sensor");
    public GregTechPHSensorBinding() { super(SENSOR, "mThreshold", "mInverted"); }
    public static boolean supported(Object prototype) { return prototype != null && TYPE.equals(prototype.getClass().getName()); }
    public static boolean configurationAvailable(ForgeGregTechMachines.Definition definition) {
        return definition != null && supported(definition.prototype()) && definition.phSensorFacts != null && definition.profiles.has(GregTechPHSensorProfile.ID);
    }
    public static String required(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        if (!supported(definition.prototype())) return "";
        if (!configurationAvailable(definition)) return "pH Sensor缺少固定配置事实或profile";
        String problem = GregTechPHSensorProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechPHSensorProfile.ID));
        return problem.isEmpty() ? definition.phSensorFacts.targetProblem(state) : problem;
    }
    @Override public boolean probe(Object prototype) { return supported(prototype); }
    @Override protected boolean available(ForgeGregTechMachines.Definition definition) { return configurationAvailable(definition); }
    @Override protected String requiredState(ForgeGregTechMachines.Definition definition, SemanticValue state) { return required(definition, state); }
    private static Facts fixedFacts(ForgeGregTechMachines.Definition definition) throws IOException {
        if (!supported(definition.prototype()) || definition.id != 9407 || definition.phSensorFacts == null) throw gap("pH Sensor缺固定9407原生事实");
        return definition.phSensorFacts;
    }
    @Override protected Facts facts(ForgeGregTechMachines.Definition definition) throws IOException { return fixedFacts(definition); }
    public static void nativeAvailable(ForgeGregTechMachines.Definition definition, Object meta) throws IOException { fixedFacts(definition).shape(meta, false); }
    @Override protected SemanticValue decode(Facts facts, NBTTagCompound source) {
        return GregTechPHSensorProfile.values(source.getDouble("mThreshold"), source.getBoolean("mInverted"));
    }
    @Override protected void configure(Facts facts, SemanticValue value, Object meta) throws IOException {
        // 与原GUI相同的两个公开setter；不写isOn、active、pH、红石或控制器对象。
        call(facts.setThreshold, meta, GregTechPHSensorProfile.threshold(value));
        call(facts.setInverted, meta, SemanticFields.flag(value, "inverted"));
    }
    @Override protected boolean configurationMatches(Facts facts, SemanticValue value, Object meta) throws IOException { return value.equals(facts.configuration(meta)); }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {
        // 沿原Binding默认合同消费本次profile的声明，不把替换profile清理范围改成内建常量。
        for (String key : profile.sourceFields()) tag.removeTag(key);
    }
    @Override protected void encode(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) {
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
    static final class Facts extends GregTechSensorBindingBase.Facts {
        final int metadata, itemId; final String canonical, itemName;
        final Item item;
        final Method save, getThreshold, setThreshold, isInverted, setInverted;
        final ZeroResources resources;
        Facts(Object[] registry, int id, int metadata, Object prototype, String canonical, MaterialContainer.Key itemKey) throws ReflectiveOperationException, IOException {
            super(SENSOR, prototype, registry);
            this.metadata = metadata; this.canonical = canonical;
            if (id != 9407 || !"hatch.phsensor".equals(canonical)) throw gap("pH Sensor只接9407及原canonical");
            ClassLoader loader = type.getClassLoader();
            GregTechInventoryAbi.get(type, COMMON); GregTechInventoryAbi.set(type, META);
            getThreshold = owned(type, "getThreshold", TYPE, double.class); setThreshold = owned(type, "setThreshold", TYPE, void.class, double.class);
            isInverted = owned(type, "isInverted", TYPE, boolean.class); setInverted = owned(type, "setInverted", TYPE, void.class, boolean.class);
            save = owned(type, "saveNBTData", TYPE, void.class, NBTTagCompound.class); owned(type, "loadNBTData", TYPE, void.class, NBTTagCompound.class);
            owned(type, "initDefaultModes", TYPE, void.class, NBTTagCompound.class); owned(type, "isFacingValid", TYPE, boolean.class, ForgeDirection.class);
            owned(type, "isValidSlot", TYPE, boolean.class, int.class);
            resources = new ZeroResources(SENSOR, type);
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
        @Override void resources(Object meta) throws IOException { resources.verify(meta); }
        @Override void carrier(Object value, Object carrier, boolean detached) throws IOException {
            if (carrier == null || carrier.getClass() != baseType || call(baseMeta, carrier) != value || (Integer) call(baseId, carrier) != 9407) throw gap("pH Sensor载体与原MTE引用变化");
            TileEntity tile = (TileEntity) carrier;
            if (tile.getWorldObj() == null) { if (!detached) throw gap("pH Sensor现场缺服务端世界"); }
            else if (tile.getWorldObj().isRemote || tile.getWorldObj().getTileEntity(tile.xCoord, tile.yCoord, tile.zCoord) != tile
                || tile.getWorldObj().getBlockMetadata(tile.xCoord, tile.yCoord, tile.zCoord) != metadata) throw gap("pH Sensor现场world/metadata引用变化");
        }
        @Override ApplyGuard beforeApply(Object meta) throws IOException {
            NBTTagCompound retained = retained(meta);
            return () -> {
                shape(meta, false);
                if (!retained.equals(retained(meta))) throw new IOException("pH Sensor设置改变了其余持久资料");
            };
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
}
