package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAlignmentProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** StructureLib通过一次反射冻结ABI和原生姿态事实；不引入其复杂编译继承。 */
public final class GregTechAlignmentBinding implements GregTechMetaBindings.Binding {
    public static final String VACUUM = "gregtech.common.tileentities.machines.multi.MTEVacuumFreezer";
    private static final String ENHANCED = "gregtech.api.metatileentity.implementations.MTEEnhancedMultiBlockBase";
    private static final GregTechAlignmentProfile PROFILE = new GregTechAlignmentProfile();
    private volatile Map<Class<?>, Access> accesses = Collections.emptyMap();
    public static boolean isVacuum(Object meta) { return meta != null && meta.getClass().getName().equals(VACUUM); }
    public static boolean supported(Object meta) { return isVacuum(meta) || GregTechDroneBinding.isCentre(meta) || GregTechCokeConfigurationBinding.supported(meta); }
    @Override public boolean probe(Object prototype) {
        if (GregTechMaintenanceBinding.supported(prototype) || GregTechCokeConfigurationBinding.supported(prototype)) return true;
        if (!supported(prototype)) return false;
        try { access(prototype); return true; } catch (IOException unavailable) { return false; }
    }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) {
        if (GregTechCokeConfigurationBinding.supported(prototype)) return GregTechCokeConfigurationBinding.alignment(prototype);
        return GregTechMaintenanceBinding.supported(prototype) ? GregTechMaintenanceBinding.alignment(prototype) : GregTechMetaBindings.Binding.super.bindEntry(prototype);
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound source, NBTTagCompound physical, int slots) throws IOException {
        Access abi = access(definition.prototype());
        if (!source.hasKey("mFacing", 2) || !source.hasKey("eRotation", 1) || !source.hasKey("eFlip", 1)) throw gap("GT控制器来源缺少完整姿态编码");
        for (Native value : abi.poses.values()) if (value.forward.ordinal() == source.getShort("mFacing")
            && value.rotation == source.getByte("eRotation") && value.flip == source.getByte("eFlip")) return value.pose;
        throw gap("GT控制器来源姿态不在固定默认limits内");
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        String problem = PROFILE.validate(values);
        if (!problem.isEmpty()) throw gap(problem);
        Access abi = access(definition.prototype());
        Native desired = abi.poses.get(values);
        if (desired == null) throw gap("GT目标姿态没有唯一默认原生编码");
        if (meta != null) {
            if (meta.getClass() != abi.type || call(abi.getAlignment, meta) != meta) throw gap("GT现场alignment提供者不在已核能力内");
            if (!Boolean.TRUE.equals(call(abi.allowed, meta, desired.value))) throw gap("GT现场limits不接受目标完整姿态");
            Object base = call(abi.getBase, meta);
            if (base == null || base.getClass() != abi.baseType) throw gap("GT现场载体不是已核BaseMetaTileEntity");
        }
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        preflight(definition, values, meta);
        Access abi = access(definition.prototype());
        Native desired = abi.poses.get(values);
        Object base = call(abi.getBase, meta);
        // onFacingChange可能先选择同front的默认姿态，因此最终完整姿态必须在其后应用。
        call(abi.setFront, base, desired.forward);
        if (!Boolean.TRUE.equals(call(abi.checkedSet, meta, desired.value))) throw gap("GT公开checked姿态setter未受理");
        Object current = call(abi.getExtended, meta);
        if (call(abi.getFront, base) != desired.forward || !values.equals(abi.pose(current))) throw gap("GT控制器正面或完整姿态读回不符");
    }
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException {
        preflight(definition, values, null);
        Native desired = access(definition.prototype()).poses.get(values);
        tag.setShort("mFacing", (short) desired.forward.ordinal());
        tag.setByte("eRotation", (byte) desired.rotation); tag.setByte("eFlip", (byte) desired.flip);
    }
    /** wrapper写入前与已绑定profile预检同时使用；这里只校首纵向的明确姿态边界。 */
    public void preflightState(ForgeGregTechMachines.Definition definition, SemanticValue state, Object meta) throws IOException {
        preflight(definition, club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles.values(state, GregTechAlignmentProfile.ID), meta);
    }
    private Access access(Object prototype) throws IOException {
        if (!supported(prototype)) throw gap("GT姿态只准入已核控制器");
        Access current = accesses.get(prototype.getClass());
        if (current != null) return current;
        synchronized (this) {
            current = accesses.get(prototype.getClass());
            if (current == null) {
                try { current = new Access(prototype); }
                catch (ReflectiveOperationException | LinkageError unavailable) { throw gap("GT/StructureLib姿态ABI不在精确准入域：" + unavailable.getClass().getSimpleName()); }
                Map<Class<?>, Access> next = new HashMap<>(accesses); next.put(prototype.getClass(), current); accesses = Collections.unmodifiableMap(next);
            }
            return current;
        }
    }
    private static final class Native {
        final Object value;
        final SemanticValue pose;
        final ForgeDirection forward;
        final int rotation, flip;
        Native(Object value, SemanticValue pose, ForgeDirection forward, int rotation, int flip) { this.value = value; this.pose = pose; this.forward = forward; this.rotation = rotation; this.flip = flip; }
    }
    private static final class Access {
        final Class<?> type, baseType;
        final Method getAlignment, getExtended, allowed, checkedSet, getBase, getFront, setFront;
        final Method relativeForward, relativeUp, relativeRight;
        final Map<SemanticValue, Native> poses;
        Access(Object prototype) throws ReflectiveOperationException, IOException {
            type = prototype.getClass();
            ClassLoader loader = type.getClassLoader();
            Class<?> alignment = Class.forName("com.gtnewhorizon.structurelib.alignment.IAlignment", false, loader);
            Class<?> extended = Class.forName("com.gtnewhorizon.structurelib.alignment.enumerable.ExtendedFacing", false, loader);
            Class<?> provider = Class.forName("com.gtnewhorizon.structurelib.alignment.IAlignmentProvider", false, loader);
            baseType = Class.forName("gregtech.api.metatileentity.BaseMetaTileEntity", false, loader);
            getAlignment = provider.getMethod("getAlignment");
            getExtended = type.getMethod("getExtendedFacing");
            allowed = alignment.getMethod("isNewExtendedFacingValid", extended);
            checkedSet = alignment.getMethod("checkedSetExtendedFacing", extended);
            getBase = type.getMethod("getBaseMetaTileEntity");
            getFront = baseType.getMethod("getFrontFacing"); setFront = baseType.getMethod("setFrontFacing", ForgeDirection.class);
            relativeForward = extended.getMethod("getRelativeForwardInWorld"); relativeUp = extended.getMethod("getRelativeUpInWorld"); relativeRight = extended.getMethod("getRelativeRightInWorld");
            requireOwner(getExtended, ENHANCED); requireOwner(type.getMethod("setExtendedFacing", extended), ENHANCED);
            requireOwner(type.getMethod("getAlignmentLimits"), ENHANCED); requireOwner(type.getMethod("onFacingChange"), ENHANCED);
            requireOwner(type.getMethod("onMachineBlockUpdate"), "gregtech.api.metatileentity.implementations.MTEMultiBlockBase");
            requireOwner(type.getMethod("shouldTriggerBlockUpdate"), "gregtech.api.metatileentity.MetaTileEntity");
            requireOwner(type.getMethod("getAlignment"), alignment.getName()); requireOwner(type.getMethod("checkedSetExtendedFacing", extended), alignment.getName());
            Class<?> initial = type;
            while (initial != null) {
                try { requireOwner(initial.getDeclaredMethod("getInitialAlignmentLimits"), GregTechDroneBinding.isCentre(prototype) ? GregTechDroneBinding.CENTRE : ENHANCED); break; }
                catch (NoSuchMethodException absent) { initial = initial.getSuperclass(); }
            }
            if (initial == null || call(getAlignment, prototype) != prototype) throw gap("GT姿态初始limits或provider不是已核默认");
            Method rotation = extended.getMethod("getRotation"), flip = extended.getMethod("getFlip");
            Method rotationIndex = rotation.getReturnType().getMethod("getIndex"), flipIndex = flip.getReturnType().getMethod("getIndex");
            Map<SemanticValue, Native> entries = new HashMap<>();
            Object[] enums = extended.getEnumConstants();
            if (enums == null || enums.length != 96) throw gap("StructureLib原生姿态枚举数量变化");
            for (Object value : enums) {
                int ri = ((Number) call(rotationIndex, call(rotation, value))).intValue(), fi = ((Number) call(flipIndex, call(flip, value))).intValue();
                boolean supported = Boolean.TRUE.equals(call(allowed, prototype, value));
                ForgeDirection forward = (ForgeDirection) call(relativeForward, value);
                boolean expected = (fi == 0 || fi == 1) && (!GregTechDroneBinding.isCentre(prototype) || forward.ordinal() >= 2 && ri == 0);
                if (supported != expected) throw gap("GT控制器默认limits已变化");
                if (!supported) continue;
                if (ri < 0 || ri > 3) throw gap("StructureLib旋转编码超出四向范围");
                SemanticValue pose = pose(value);
                Native previous = entries.put(pose, new Native(value, pose, (ForgeDirection) call(relativeForward, value), ri, fi));
                if (previous != null) throw gap("GT默认limits中出现重复物理姿态");
            }
            if (entries.size() != (GregTechDroneBinding.isCentre(prototype) ? 8 : 48)) throw gap("GT固定姿态域未完整覆盖物理基底");
            poses = Collections.unmodifiableMap(entries);
        }
        SemanticValue pose(Object value) throws IOException {
            ForgeDirection forward = (ForgeDirection) call(relativeForward, value), up = (ForgeDirection) call(relativeUp, value), right = (ForgeDirection) call(relativeRight, value);
            int handed = right.offsetX * (forward.offsetY * up.offsetZ - forward.offsetZ * up.offsetY)
                + right.offsetY * (forward.offsetZ * up.offsetX - forward.offsetX * up.offsetZ)
                + right.offsetZ * (forward.offsetX * up.offsetY - forward.offsetY * up.offsetX);
            if (Math.abs(handed) != 1) throw gap("StructureLib姿态基底不正交");
            return GregTechAlignmentProfile.pose(forward.name().toLowerCase(java.util.Locale.ROOT), up.name().toLowerCase(java.util.Locale.ROOT), handed < 0);
        }
    }
    private static void requireOwner(Method method, String owner) throws IOException { if (!method.getDeclaringClass().getName().equals(owner)) throw gap("GT姿态方法声明者未准入：" + method.getName()); }
    private static Object call(Method method, Object target, Object... arguments) throws IOException {
        try { return method.invoke(target, arguments); }
        catch (ReflectiveOperationException | RuntimeException failure) { throw new IOException("GT姿态公开API失败：" + method.getName(), ForgeGregTechMachines.cause(failure)); }
    }
    private static ForgeBlockContent.HostEncodingGap gap(String problem) { return new ForgeBlockContent.HostEncodingGap(problem); }
}
