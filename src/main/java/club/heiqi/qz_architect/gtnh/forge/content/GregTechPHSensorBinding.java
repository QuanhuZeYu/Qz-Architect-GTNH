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
public final class GregTechPHSensorBinding extends GregTechSensorBindingBase<GregTechPHSensorBinding.Facts> {
    public static final String TYPE = "gregtech.common.tileentities.machines.multi.purification.MTEHatchPHSensor";
    private static final Sensor SENSOR = new Sensor(TYPE, 9407, "hatch.phsensor", 7, GregTechPHSensorProfile.ID, GregTechPHSensorProfile.INSTANCE, "pH Sensor");
    private volatile Map<Object, Operation> operations = java.util.Collections.emptyMap();
    private static final class Operation {
        final Facts facts; final Throwable failure;
        Operation(Facts facts, Throwable failure) { this.facts = facts; this.failure = failure; }
    }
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
        if (!SENSOR.available(definition) || !(definition.profiles.binding(SENSOR.profileId) instanceof GregTechPHSensorBinding)) return false;
        Operation entry = ((GregTechPHSensorBinding) definition.profiles.binding(SENSOR.profileId)).operations.get(definition.prototype());
        return entry != null && entry.facts != null && entry.facts.metadata == definition.baseType;
    }
    public static String required(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        if (definition == null || !supported(definition.prototype())) return "";
        if (!configurationAvailable(definition)) return "pH Sensor缺少固定配置事实或profile";
        String problem = GregTechPHSensorProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechPHSensorProfile.ID));
        return problem.isEmpty() ? ((GregTechPHSensorBinding) definition.profiles.binding(SENSOR.profileId)).operations.get(definition.prototype()).facts.targetProblem(state) : problem;
    }
    @Override public boolean probe(Object prototype) {
        if (!supported(prototype)) return false;
        synchronized (this) {
            if (!operations.containsKey(prototype)) {
                sourceEntry(prototype);
                Facts facts = null; Throwable failure = null;
                try { facts = new Facts(preparedSource(prototype)); }
                catch (ReflectiveOperationException | IOException | LinkageError unavailable) {
                    failure = expectedFailure(unavailable);
                    org.apache.logging.log4j.LogManager.getLogger(GregTechPHSensorBinding.class).warn("pH Sensor固定操作事实缺口", unavailable);
                }
                Map<Object, Operation> next = new java.util.IdentityHashMap<>(operations);
                next.put(prototype, new Operation(facts, failure)); operations = java.util.Collections.unmodifiableMap(next);
            }
        }
        return true;
    }
    @Override protected boolean hasFacts(ForgeGregTechMachines.Definition definition) { return configurationAvailable(definition); }
    @Override protected boolean available(ForgeGregTechMachines.Definition definition) { return configurationAvailable(definition); }
    @Override protected String requiredState(ForgeGregTechMachines.Definition definition, SemanticValue state) { return required(definition, state); }
    private static Facts fixedFacts(ForgeGregTechMachines.Definition definition) throws IOException {
        Source source = requireAppearance(definition);
        GregTechPHSensorBinding binding = (GregTechPHSensorBinding) definition.profiles.binding(SENSOR.profileId);
        Facts facts = binding.preparedFacts(definition.prototype());
        if (facts.source != source || facts.metadata != definition.baseType) throw gap("pH Sensor固定操作来源或metadata不符");
        return facts;
    }
    private Facts preparedFacts(Object prototype) throws IOException {
        Operation entry = operations.get(prototype);
        if (entry == null) throw gap("pH Sensor缺固定操作准入状态");
        if (entry.facts == null) throw expectedGap("pH Sensor固定操作ABI不可用", entry.failure);
        return entry.facts;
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
