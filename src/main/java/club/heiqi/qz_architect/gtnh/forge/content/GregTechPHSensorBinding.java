package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Method;
import java.util.Map;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechPHSensorProfile;

/** pH叶在本次Binding固定完整world/source/target/retained事实；最小Source独立供静态外观消费。 */
public final class GregTechPHSensorBinding extends GregTechSensorBindingBase.Probed<GregTechPHSensorBinding.Facts> {
    public static final String TYPE = "gregtech.common.tileentities.machines.multi.purification.MTEHatchPHSensor";
    private static final Sensor SENSOR = new Sensor(TYPE, 9407, "hatch.phsensor", 7, GregTechPHSensorProfile.ID, GregTechPHSensorProfile.INSTANCE, "pH Sensor");
    public GregTechPHSensorBinding() { super(SENSOR, "mThreshold", "mInverted"); }
    public static boolean supported(Object prototype) { return SENSOR.supported(prototype); }
    public static boolean appearanceMatches(ForgeGregTechMachines.Definition definition) {
        return definition != null && definition.profiles.binding(SENSOR.profileId) instanceof GregTechPHSensorBinding;
    }
    public static Source requireAppearance(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechMetaBindings.Binding binding = definition == null ? null : definition.profiles.binding(SENSOR.profileId);
        if (!(binding instanceof GregTechPHSensorBinding)) throw gap("pH Sensor外观缺少本次固定Binding");
        return ((GregTechPHSensorBinding) binding).source(definition);
    }
    public static boolean configurationAvailable(ForgeGregTechMachines.Definition definition) {
        GregTechMetaBindings.Binding binding = definition == null ? null : definition.profiles.binding(SENSOR.profileId);
        return binding instanceof GregTechPHSensorBinding && ((GregTechPHSensorBinding) binding).available(definition);
    }
    public static String required(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        if (definition == null || !supported(definition.prototype())) return "";
        if (!configurationAvailable(definition)) return "pH Sensor缺少固定配置事实或profile";
        String problem = GregTechPHSensorProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechPHSensorProfile.ID));
        if (!problem.isEmpty()) return problem;
        try { return ((GregTechPHSensorBinding) definition.profiles.binding(SENSOR.profileId)).cachedFacts(definition).targetProblem(state); }
        catch (IOException unavailable) { return unavailable.getMessage(); }
    }
    @Override protected Facts bindPrototype(Source source) throws ReflectiveOperationException, IOException { return new Facts(source); }
    @Override protected boolean factsMatchDefinition(ForgeGregTechMachines.Definition definition, Facts fixed) {
        return SENSOR.available(definition) && definition.profiles.binding(SENSOR.profileId) == this && fixed.metadata == definition.baseType;
    }
    @Override protected String requiredState(ForgeGregTechMachines.Definition definition, SemanticValue state) { return required(definition, state); }
    @Override protected Facts facts(ForgeGregTechMachines.Definition definition) throws IOException {
        Source source = source(definition);
        Facts fixed = cachedFacts(definition);
        if (fixed.source != source || !factsMatchDefinition(definition, fixed)) throw gap("pH Sensor固定操作来源或metadata不符");
        // 捕获沿原来源NBT准入；prototype现场shape仍只在preflight和正常操作边界核对。
        return fixed;
    }
    public static void nativeAvailable(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        GregTechMetaBindings.Binding binding = definition == null ? null : definition.profiles.binding(SENSOR.profileId);
        if (!(binding instanceof GregTechPHSensorBinding)) throw gap("pH Sensor外观缺少本次固定Binding");
        ((GregTechPHSensorBinding) binding).facts(definition).shape(meta, false);
    }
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

    static final class Facts extends GregTechSensorBindingBase.Facts {
        final int metadata;
        final Method save, getThreshold, setThreshold, isInverted, setInverted;
        final ZeroResources resources;
        Facts(Source source) throws ReflectiveOperationException, IOException {
            super(source);
            metadata = (Byte) call(method(type, "getTileEntityBaseType", TIERED, byte.class), prototype);
            GregTechInventoryAbi.get(type, COMMON); GregTechInventoryAbi.set(type, META);
            getThreshold = method(type, "getThreshold", TYPE, double.class); setThreshold = method(type, "setThreshold", TYPE, void.class, double.class);
            isInverted = method(type, "isInverted", TYPE, boolean.class); setInverted = method(type, "setInverted", TYPE, void.class, boolean.class);
            save = method(type, "saveNBTData", TYPE, void.class, NBTTagCompound.class);
            resources = new ZeroResources(SENSOR, type);
            shape(prototype, true);
        }
        @Override void resources(Object meta) throws IOException { resources.verify(meta); }
        @Override void carrier(Object value, Object carrier, boolean detached) throws IOException {
            if (carrier == null || carrier.getClass() != baseType || call(baseMeta, carrier) != value || (Integer) call(baseId, carrier) != SENSOR.id) throw gap("pH Sensor载体与原MTE引用变化");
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
