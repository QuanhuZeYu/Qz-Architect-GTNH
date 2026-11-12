package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import net.minecraft.nbt.NBTTagCompound;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechNeutronSensorProfile;

/** 中子传感器叶保身份、正常配置域及原codec/setter；固定事实和通用回证归包内Base。 */
public final class GregTechNeutronSensorBinding extends GregTechSensorBindingBase.Probed<GregTechNeutronSensorBinding.Facts> {
    public static final String TYPE = "goodgenerator.blocks.tileEntity.GTMetaTileEntity.MTENeutronSensor";
    public static final int META_ID = 32012;
    private static final Sensor SENSOR = new Sensor(TYPE, META_ID, "neutron_sensor", 5, GregTechNeutronSensorProfile.ID, GregTechNeutronSensorProfile.INSTANCE, "中子传感器");
    // 旧mBoxContext优先于新根；沿原清理范围移除旧配置，捕获时的legacy gap仍由Profile决定。
    public GregTechNeutronSensorBinding() { super(SENSOR, "mThreshold", "mInverted", "mBoxContext"); }
    public static boolean supported(Object prototype) { return SENSOR.supported(prototype); }
    public static boolean configurationAvailable(ForgeGregTechMachines.Definition definition) {
        GregTechMetaBindings.Binding binding = definition == null ? null : definition.profiles.binding(SENSOR.profileId);
        return binding instanceof GregTechNeutronSensorBinding && ((GregTechNeutronSensorBinding) binding).available(definition);
    }
    public static boolean appearanceMatches(ForgeGregTechMachines.Definition definition) {
        return definition != null && definition.profiles.binding(SENSOR.profileId) instanceof GregTechNeutronSensorBinding;
    }
    public static Source requireAppearance(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechMetaBindings.Binding binding = definition == null ? null : definition.profiles.binding(SENSOR.profileId);
        if (!(binding instanceof GregTechNeutronSensorBinding)) throw gap(SENSOR.label + "外观缺少本次固定Binding");
        return ((GregTechNeutronSensorBinding) binding).source(definition);
    }
    public static String required(ForgeGregTechMachines.Definition definition, SemanticValue state) { return SENSOR.required(definition, state); }
    @Override protected String requiredState(ForgeGregTechMachines.Definition definition, SemanticValue state) { return required(definition, state); }
    @Override protected Facts bindPrototype(Source source) throws ReflectiveOperationException, IOException { return new Facts(source); }
    @Override protected SemanticValue decode(Facts facts, NBTTagCompound source) throws IOException {
        return GregTechNeutronSensorProfile.value(source.getInteger("mThreshold"), source.getBoolean("mInverted"));
    }
    @Override protected void configure(Facts facts, SemanticValue value, Object meta) throws IOException {
        call(facts.setThreshold, meta, GregTechNeutronSensorProfile.threshold(value));
        call(facts.setInverted, meta, SemanticFields.flag(value, "inverted"));
    }
    @Override protected boolean configurationMatches(Facts facts, SemanticValue value, Object meta) throws IOException {
        int threshold = (Integer) call(facts.getThreshold, meta);
        boolean inverted = (Boolean) call(facts.isInverted, meta);
        return threshold == GregTechNeutronSensorProfile.threshold(value) && inverted == SemanticFields.flag(value, "inverted");
    }
    @Override protected void encode(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        tag.setInteger("mThreshold", GregTechNeutronSensorProfile.threshold(value));
        tag.setBoolean("mInverted", SemanticFields.flag(value, "inverted"));
    }
    static final class Facts extends GregTechSensorBindingBase.Facts {
        final Method getThreshold, setThreshold, isInverted, setInverted;
        Facts(Source source) throws ReflectiveOperationException, IOException {
            super(source);
            getThreshold = method(type, "getThreshold", TYPE, int.class);
            setThreshold = method(type, "setThreshold", TYPE, void.class, int.class);
            isInverted = method(type, "isInverted", TYPE, boolean.class);
            setInverted = method(type, "setInverted", TYPE, void.class, boolean.class);
            Field threshold = type.getDeclaredField("threshold"), inverted = type.getDeclaredField("inverted");
            if (threshold.getType() != int.class || inverted.getType() != boolean.class || !Modifier.isProtected(threshold.getModifiers())
                || !Modifier.isProtected(inverted.getModifiers()) || Modifier.isStatic(threshold.getModifiers()) || Modifier.isStatic(inverted.getModifiers())
                || Modifier.isFinal(threshold.getModifiers()) || Modifier.isFinal(inverted.getModifiers())) throw gap("中子传感器原配置字段声明变化");
            shape(prototype, true);
        }
    }
}
