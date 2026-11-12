package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import net.minecraft.nbt.NBTTagCompound;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechElectrodeDetectorProfile;

/** 电极检测舱叶保身份、正常配置域及原codec/setter；固定事实和通用回证归包内Base。 */
public final class GregTechElectrodeDetectorBinding extends GregTechSensorBindingBase.Probed<GregTechElectrodeDetectorBinding.Facts> {
    public static final String TYPE = "kubatech.tileentity.gregtech.hatch.MTEHatchElectrodeDetector";
    public static final int META_ID = 14204;
    private static final Sensor SENSOR = new Sensor(TYPE, META_ID, "electrodedetectorhatch", 5, GregTechElectrodeDetectorProfile.ID, GregTechElectrodeDetectorProfile.INSTANCE, "电极检测舱");
    // clearSource与writeExisting沿Base只替换配置根，保留同机样本和输出；fresh仅编码这三个配置根。
    public GregTechElectrodeDetectorBinding() { super(SENSOR, "mThreshold", "mInverted", "mThresholdType"); }
    public static boolean supported(Object prototype) { return SENSOR.supported(prototype); }
    public static boolean configurationAvailable(ForgeGregTechMachines.Definition definition) {
        GregTechMetaBindings.Binding binding = definition == null ? null : definition.profiles.binding(SENSOR.profileId);
        return binding instanceof GregTechElectrodeDetectorBinding && ((GregTechElectrodeDetectorBinding) binding).available(definition);
    }
    public static boolean appearanceMatches(ForgeGregTechMachines.Definition definition) {
        return definition != null && definition.profiles.binding(SENSOR.profileId) instanceof GregTechElectrodeDetectorBinding;
    }
    public static Source requireAppearance(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechMetaBindings.Binding binding = definition == null ? null : definition.profiles.binding(SENSOR.profileId);
        if (!(binding instanceof GregTechElectrodeDetectorBinding)) throw gap(SENSOR.label + "外观缺少本次固定Binding");
        return ((GregTechElectrodeDetectorBinding) binding).source(definition);
    }
    public static String required(ForgeGregTechMachines.Definition definition, SemanticValue state) { return SENSOR.required(definition, state); }
    @Override protected String requiredState(ForgeGregTechMachines.Definition definition, SemanticValue state) { return required(definition, state); }
    @Override protected Facts bindPrototype(Source source) throws ReflectiveOperationException, IOException { return new Facts(source); }
    @Override public void prepareNewCarrier(ForgeGregTechMachines.Definition definition, net.minecraft.tileentity.TileEntity tile, net.minecraft.entity.player.EntityPlayer actor) throws IOException {
        Facts fixed = facts(definition);
        if (tile == null || tile.getClass() != fixed.baseType || tile.getWorldObj() != null || tile.isInvalid())
            throw gap("电极检测舱默认初始化仅允许独立新载体");
        Object meta = call(fixed.baseMeta, tile);
        fixed.shape(meta, true);
        // 完整恢复不经过ItemMachines.placeBlockAt；复用已核仅setActive(true)的正常新机回调。
        call(fixed.defaults, meta, new NBTTagCompound());
        if (!Boolean.TRUE.equals(call(fixed.active, tile))) throw new IOException("电极检测舱正常新机激活回读不符");
        fixed.shape(meta, true);
    }
    @Override protected SemanticValue decode(Facts facts, NBTTagCompound source) throws IOException {
        return GregTechElectrodeDetectorProfile.value(source.getInteger("mThreshold"), source.getBoolean("mInverted"), facts.semanticType(source.getInteger("mThresholdType")));
    }
    @Override protected void configure(Facts facts, SemanticValue value, Object meta) throws IOException {
        // 原类型setter夹切换瞬间的旧阈值；先切模式再设目标，保持正常GUI路径。
        call(facts.setThresholdType, meta, facts.nativeType(SemanticFields.text(value, "threshold_type")));
        call(facts.setThreshold, meta, GregTechElectrodeDetectorProfile.threshold(value));
        call(facts.setInverted, meta, SemanticFields.flag(value, "inverted"));
    }
    @Override protected boolean configurationMatches(Facts facts, SemanticValue value, Object meta) throws IOException {
        int threshold = (Integer) call(facts.getThreshold, meta);
        boolean inverted = (Boolean) call(facts.isInverted, meta);
        return threshold == GregTechElectrodeDetectorProfile.threshold(value) && inverted == SemanticFields.flag(value, "inverted")
            && call(facts.getThresholdType, meta) == facts.nativeType(SemanticFields.text(value, "threshold_type"));
    }
    @Override protected void encode(ForgeGregTechMachines.Definition definition, SemanticValue value, NBTTagCompound tag) throws IOException {
        tag.setInteger("mThreshold", GregTechElectrodeDetectorProfile.threshold(value));
        tag.setBoolean("mInverted", SemanticFields.flag(value, "inverted"));
        tag.setInteger("mThresholdType", ((Enum<?>) facts(definition).nativeType(SemanticFields.text(value, "threshold_type"))).ordinal());
    }
    static final class Facts extends GregTechSensorBindingBase.Facts {
        final Method getThreshold, setThreshold, isInverted, setInverted;
        final Object durability, percentage;
        final Method getThresholdType, setThresholdType, defaults, active;
        final ZeroResources resources;
        Facts(Source source) throws ReflectiveOperationException, IOException {
            super(source);
            ClassLoader loader = type.getClassLoader();
            Class<?> parent = type.getSuperclass();
            for (String owner : new String[] {HATCH, TANK, TIERED, META, COMMON}) {
                if (parent != Class.forName(owner, false, loader)) throw gap("电极检测舱原型精确父链变化");
                parent = parent.getSuperclass();
            }
            defaults = method(type, "initDefaultModes", TYPE, void.class, NBTTagCompound.class);
            active = method(baseType, "isActive", baseType.getName(), boolean.class);
            getThreshold = method(type, "getThreshold", TYPE, int.class);
            setThreshold = method(type, "setThreshold", TYPE, void.class, int.class);
            isInverted = method(type, "isInverted", TYPE, boolean.class);
            setInverted = method(type, "setInverted", TYPE, void.class, boolean.class);
            Class<?> modeType = Class.forName(TYPE + "$ThresholdType", false, loader);
            if (!modeType.isEnum() || modeType.getDeclaringClass() != type || !Modifier.isPublic(modeType.getModifiers())
                || !Modifier.isStatic(modeType.getModifiers()) || !Modifier.isFinal(modeType.getModifiers())) throw gap("电极检测舱原枚举声明变化");
            Object[] modes = modeType.getEnumConstants();
            if (modes == null || modes.length != 2 || !"DURABILITY".equals(((Enum<?>) modes[0]).name())
                || !"PERCENTAGE".equals(((Enum<?>) modes[1]).name())) throw gap("电极检测舱原枚举名称或编码变化");
            durability = modes[0]; percentage = modes[1];
            Method maximum = method(modeType, "getMaxCapacity", modeType.getName(), int.class);
            if ((Integer) call(maximum, durability) != GregTechElectrodeDetectorProfile.MAX_THRESHOLD || (Integer) call(maximum, percentage) != GregTechElectrodeDetectorProfile.MAX_PERCENTAGE) throw gap("电极检测舱GUI枚举容量常量变化");
            getThresholdType = method(type, "getThresholdType", TYPE, modeType);
            setThresholdType = method(type, "setThresholdType", TYPE, void.class, modeType);
            resources = new ZeroResources(SENSOR, type);
            shape(prototype, true);
        }
        Object nativeType(String name) throws IOException {
            if (GregTechElectrodeDetectorProfile.DURABILITY.equals(name)) return durability;
            if (GregTechElectrodeDetectorProfile.PERCENTAGE.equals(name)) return percentage;
            throw gap("电极检测舱命名模式没有固定原枚举");
        }
        String semanticType(int ordinal) throws IOException {
            if (ordinal == 0) return GregTechElectrodeDetectorProfile.DURABILITY;
            if (ordinal == 1) return GregTechElectrodeDetectorProfile.PERCENTAGE;
            throw gap("电极检测舱原模式不是已核编码0/1");
        }
        @Override void source(NBTTagCompound tag, int slots) throws IOException {
            super.source(tag, slots);
            if (!tag.hasKey("mThreshold", 3) || !tag.hasKey("mThresholdType", 3) || !tag.hasKey("mInverted", 1))
                throw gap("电极检测舱配置来源须为INT阈值/模式及BYTE反转");
        }
        @Override void resources(Object meta) throws IOException { resources.verify(meta); }
    }
}
