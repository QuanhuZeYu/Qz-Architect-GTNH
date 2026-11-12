package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import net.minecraft.nbt.NBTTagCompound;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechToxicSensorProfile;

/** 毒性残留传感器叶保身份、正常配置域及原codec/setter；固定事实和通用回证归包内Base。 */
public final class GregTechToxicSensorBinding extends GregTechSensorBindingBase.Probed<GregTechToxicSensorBinding.Facts> {
    public static final String TYPE = "gregtech.common.tileentities.machines.multi.MTEToxicResidueSensor";
    public static final int META_ID = 3019;
    private static final Sensor SENSOR = new Sensor(TYPE, META_ID, "hatch.toxicresiduesensor", 7, GregTechToxicSensorProfile.ID, GregTechToxicSensorProfile.INSTANCE, "毒性残留传感器");
    public GregTechToxicSensorBinding() { super(SENSOR, "mThreshold", "mInverted", "thresholdType"); }
    public static boolean supported(Object prototype) { return SENSOR.supported(prototype); }
    public static boolean configurationAvailable(ForgeGregTechMachines.Definition definition) {
        GregTechMetaBindings.Binding binding = definition == null ? null : definition.profiles.binding(SENSOR.profileId);
        return binding instanceof GregTechToxicSensorBinding && ((GregTechToxicSensorBinding) binding).available(definition);
    }
    public static boolean appearanceMatches(ForgeGregTechMachines.Definition definition) {
        return definition != null && definition.profiles.binding(SENSOR.profileId) instanceof GregTechToxicSensorBinding;
    }
    public static Source requireAppearance(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechMetaBindings.Binding binding = definition == null ? null : definition.profiles.binding(SENSOR.profileId);
        if (!(binding instanceof GregTechToxicSensorBinding)) throw gap(SENSOR.label + "外观缺少本次固定Binding");
        return ((GregTechToxicSensorBinding) binding).source(definition);
    }
    public static String required(ForgeGregTechMachines.Definition definition, SemanticValue state) { return SENSOR.required(definition, state); }
    @Override protected String requiredState(ForgeGregTechMachines.Definition definition, SemanticValue state) { return required(definition, state); }
    @Override protected Facts bindPrototype(Source source) throws ReflectiveOperationException, IOException { return new Facts(source); }
    @Override protected SemanticValue decode(Facts facts, NBTTagCompound source) throws IOException {
        return GregTechToxicSensorProfile.value(source.getInteger("mThreshold"), source.getBoolean("mInverted"), facts.semanticType(source.getInteger("thresholdType")));
    }
    @Override protected void configure(Facts facts, SemanticValue value, Object meta) throws IOException {
        // 原类型setter夹切换瞬间的旧阈值；先切模式再设目标，保持正常GUI路径。
        call(facts.setThresholdType, meta, facts.nativeType(SemanticFields.text(value, "threshold_type")));
        call(facts.setThreshold, meta, GregTechToxicSensorProfile.threshold(value));
        call(facts.setInverted, meta, SemanticFields.flag(value, "inverted"));
    }
    @Override protected boolean configurationMatches(Facts facts, SemanticValue value, Object meta) throws IOException {
        int threshold = (Integer) call(facts.getThreshold, meta);
        boolean inverted = (Boolean) call(facts.isInverted, meta);
        return threshold == GregTechToxicSensorProfile.threshold(value) && inverted == SemanticFields.flag(value, "inverted")
            && call(facts.getThresholdType, meta) == facts.nativeType(SemanticFields.text(value, "threshold_type"));
    }
    @Override protected void encode(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        tag.setInteger("mThreshold", GregTechToxicSensorProfile.threshold(value));
        tag.setBoolean("mInverted", SemanticFields.flag(value, "inverted"));
        tag.setInteger("thresholdType", ((Enum<?>) facts(definition).nativeType(SemanticFields.text(value, "threshold_type"))).ordinal());
    }
    static final class Facts extends GregTechSensorBindingBase.Facts {
        final Method getThreshold, setThreshold, isInverted, setInverted;
        final Object flat, percentage;
        final Method getThresholdType, setThresholdType;
        final ZeroResources resources;
        Facts(Source source) throws ReflectiveOperationException, IOException {
            super(source);
            ClassLoader loader = type.getClassLoader();
            getThreshold = method(type, "getThreshold", TYPE, int.class);
            setThreshold = method(type, "setThreshold", TYPE, void.class, int.class);
            isInverted = method(type, "isInverted", TYPE, boolean.class);
            setInverted = method(type, "setInverted", TYPE, void.class, boolean.class);
            Class<?> modeType = Class.forName(TYPE + "$ThresholdType", false, loader);
            if (!modeType.isEnum() || modeType.getDeclaringClass() != type || !Modifier.isPublic(modeType.getModifiers())
                || !Modifier.isStatic(modeType.getModifiers()) || !Modifier.isFinal(modeType.getModifiers())) throw gap("毒性残留传感器原枚举声明变化");
            Object[] modes = modeType.getEnumConstants();
            if (modes == null || modes.length != 2 || !"FLAT".equals(((Enum<?>) modes[0]).name())
                || !"PERCENTAGE".equals(((Enum<?>) modes[1]).name())) throw gap("毒性残留传感器原枚举名称或编码变化");
            flat = modes[0]; percentage = modes[1];
            Method maximum = method(modeType, "getMaxCapacity", modeType.getName(), int.class);
            if ((Integer) call(maximum, flat) != Integer.MAX_VALUE || (Integer) call(maximum, percentage) != 100) throw gap("毒性残留传感器GUI枚举容量常量变化");
            getThresholdType = method(type, "getThresholdType", TYPE, modeType);
            setThresholdType = method(type, "setThresholdType", TYPE, void.class, modeType);
            Field threshold = type.getDeclaredField("threshold"), inverted = type.getDeclaredField("inverted"), mode = type.getDeclaredField("thresholdType");
            if (threshold.getType() != int.class || inverted.getType() != boolean.class || mode.getType() != modeType) throw gap("毒性残留传感器原配置字段类型变化");
            for (Field field : new Field[] {threshold, inverted, mode})
                if (!Modifier.isPrivate(field.getModifiers()) || Modifier.isStatic(field.getModifiers()) || Modifier.isFinal(field.getModifiers()))
                    throw gap("毒性残留传感器原配置字段声明变化");
            resources = new ZeroResources(SENSOR, type);
            shape(prototype, true);
        }
        Object nativeType(String name) throws IOException {
            if (GregTechToxicSensorProfile.FLAT.equals(name)) return flat;
            if (GregTechToxicSensorProfile.PERCENTAGE.equals(name)) return percentage;
            throw gap("毒性残留传感器命名模式没有固定原枚举");
        }
        String semanticType(int ordinal) throws IOException {
            if (ordinal == 0) return GregTechToxicSensorProfile.FLAT;
            if (ordinal == 1) return GregTechToxicSensorProfile.PERCENTAGE;
            throw gap("毒性残留传感器原模式不是已核编码0/1");
        }
        @Override void resources(Object meta) throws IOException { resources.verify(meta); }
    }
}
