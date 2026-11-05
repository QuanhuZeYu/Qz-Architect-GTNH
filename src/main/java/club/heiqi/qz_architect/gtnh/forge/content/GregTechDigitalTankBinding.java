package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.HashMap;
import java.util.Collections;
import java.util.Map;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidStack;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDigitalTankProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;

/** 265数字罐配置绑定；公开setter的资源副作用只在原动作写边界内处理。 */
public final class GregTechDigitalTankBinding implements GregTechMetaBindings.Binding {
    static final String BASE = "gregtech.common.tileentities.storage.MTEDigitalTankBase";
    private static final String SUPER = "gregtech.common.tileentities.storage.MTESuperTank", QUANTUM = "gregtech.common.tileentities.storage.MTEQuantumTank";
    private static final String BASIC = "gregtech.api.metatileentity.implementations.MTEBasicTank";
    private static final String[] KEYS = {"output", "void_partial", "void_all", "lock", "allow_input_output_side", "filter_enabled"};
    private static final String[] NATIVE = {"mOutputFluid", "mVoidOverflow", "mVoidFluidFull", "mLockFluid", "mAllowInputFromOutputSide", "mDisableFilter"};
    private static final GregTechDigitalTankProfile PROFILE = new GregTechDigitalTankProfile();
    private volatile Map<Class<?>, Access> accesses = Collections.emptyMap();

    public static boolean supported(Object prototype) {
        return prototype != null && (SUPER.equals(prototype.getClass().getName()) || QUANTUM.equals(prototype.getClass().getName()));
    }
    @Override public synchronized boolean probe(Object prototype) {
        if (!supported(prototype)) return false;
        Class<?> type = prototype.getClass();
        if (accesses.containsKey(type)) return true;
        try {
            Map<Class<?>, Access> next = new HashMap<>(accesses);
            next.put(type, new Access(type));
            accesses = Collections.unmodifiableMap(next);
            return true;
        }
        catch (ReflectiveOperationException | IOException unavailable) { return false; }
    }
    private Access access(ForgeGregTechMachines.Definition definition) throws IOException {
        Access result = accesses.get(definition.prototype().getClass());
        if (result == null) throw gap("数字罐未绑定精确原生配置ABI");
        return result;
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound source, NBTTagCompound physical, int slots) throws IOException {
        access(definition);
        String problem = PROFILE.sourceProblem(ForgeSemanticNbt.project(source)); if (!problem.isEmpty()) throw gap(problem);
        if (slots != 3) throw gap("数字罐来源库存不是原生三槽布局");
        // display2不是物理槽；保留原来源与实际下标，不能删除未声明的非空显示物品后宣称完整。
        NBTTagList inventory = physical.getTagList("Inventory", 10);
        for (int at = 0; at < inventory.tagCount(); at++) if (inventory.getCompoundTagAt(at).getInteger("IntSlot") == 2)
            throw gap("数字罐非物理显示槽含物品资料，当前尚无完整恢复合同");
        SemanticValue values = SemanticValue.properties();
        for (int at = 0; at < KEYS.length; at++) {
            boolean flag = source.getBoolean(NATIVE[at]);
            // 原load在mDisableFilter缺席时取true，因此正式filter_enabled必须为false。
            if (at == 5) flag = source.hasKey(NATIVE[at]) && !flag;
            values = SemanticFields.with(values, KEYS[at], SemanticValue.bool(flag));
        }
        String name = source.hasKey("lockedFluidName") ? source.getString("lockedFluidName") : "";
        if (!name.isEmpty() && definition.fluidTank != null) definition.fluidTank.nativeFluid(name);
        return SemanticFields.with(values, "locked_fluid", SemanticValue.text(name));
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        Access access = access(definition); String problem = PROFILE.validate(values); if (!problem.isEmpty()) throw gap(problem);
        if (definition.fluidTank == null) throw gap("数字罐缺少固定真实容量与单槽能力");
        definition.fluidTank.nativeFluid(SemanticFields.text(values, "locked_fluid"));
        if (meta != null) {
            if (meta.getClass() != access.type) throw gap("数字罐现场类与固定原型不符");
            executable(values);
            SemanticValue held = definition.fluidTank.stored(meta);
            if (SemanticFields.flag(values, "lock") && SemanticFields.text(values, "locked_fluid").isEmpty() && held != null) {
                SemanticValue actual = access.observe(meta, definition);
                if (!SemanticFields.flag(actual, "lock") || !SemanticFields.text(actual, "locked_fluid").isEmpty())
                    throw gap("数字罐非空槽切换锁下一量无法由公共setter保持资源与空锁名");
            }
            access.tank(meta);
        }
    }
    /** 合法暂态仍完整解释；无法由公共setter表达的锁组合只在执行能力边界拒绝。 */
    static void executable(SemanticValue values) throws IOException {
        boolean lock = SemanticFields.flag(values, "lock"); String name = SemanticFields.text(values, "locked_fluid");
        if (SemanticFields.flag(values, "void_all") && (lock || !name.isEmpty()) || !lock && !name.isEmpty())
            throw gap("数字罐目标锁组合是原生暂态，公共setter尚不能精确复原");
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        preflight(definition, values, meta); Access access = access(definition);
        SemanticValue held = definition.fluidTank.stored(meta);
        call(access.output, meta, SemanticFields.flag(values, "output"));
        call(access.partial, meta, SemanticFields.flag(values, "void_partial"));
        call(access.full, meta, SemanticFields.flag(values, "void_all"));
        if (!SemanticFields.flag(values, "void_all")) {
            SemanticValue actual = access.observe(meta, definition);
            boolean lock = SemanticFields.flag(values, "lock"); String name = SemanticFields.text(values, "locked_fluid");
            if (lock != SemanticFields.flag(actual, "lock") || !name.equals(SemanticFields.text(actual, "locked_fluid"))) {
                if (lock && name.isEmpty()) {
                    call(access.locked, meta, (Object) null);
                    call(access.lock, meta, true);
                } else {
                    call(access.lock, meta, lock);
                    call(access.locked, meta, definition.fluidTank.nativeFluid(name));
                }
            }
        }
        call(access.allowInput, meta, SemanticFields.flag(values, "allow_input_output_side"));
        try { access.disableFilter.setBoolean(meta, !SemanticFields.flag(values, "filter_enabled")); }
        catch (IllegalAccessException failure) { throw new IOException("写数字罐过滤配置失败", failure); }
        // lock setter可能重建零量FluidStack；纯配置必须恢复同一正式持液，不能洗掉tag或槽存在性。
        definition.fluidTank.overwrite(meta, held);
        sync(definition, values, meta);
        if (!values.equals(access.observe(meta, definition))) throw new IOException("数字罐正式配置读回不符");
    }
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException {
        preflight(definition, values, null);
        for (int at = 0; at < KEYS.length; at++) tag.setBoolean(NATIVE[at], SemanticFields.flag(values, KEYS[at]) ^ (at == 5));
        String name = SemanticFields.text(values, "locked_fluid");
        if (!name.isEmpty()) tag.setString("lockedFluidName", name); else tag.removeTag("lockedFluidName");
    }
    static void sync(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        GregTechMetaBindings.Binding binding = definition.profiles.binding(GregTechDigitalTankProfile.ID);
        if (!(binding instanceof GregTechDigitalTankBinding)) throw gap("数字罐派生同步缺少固定binding");
        Access access = ((GregTechDigitalTankBinding) binding).access(definition);
        Object tank = access.tank(meta);
        call(access.overflow, tank, SemanticFields.flag(values, "void_partial") || SemanticFields.flag(values, "void_all"));
        call(access.prevent, tank, SemanticFields.flag(values, "lock"));
    }
    static void restorable(SemanticValue state) throws IOException {
        SemanticValue values = GregTechMetaProfiles.values(state, GregTechDigitalTankProfile.ID);
        String name = SemanticFields.text(values, "locked_fluid");
        if (!name.isEmpty() && (!SemanticFields.flag(values, "lock") || SemanticFields.flag(values, "void_all")))
            throw gap("数字罐原生load不能保持该命名锁暂态，捕获资料仍完整保留");
    }
    static void verify(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue state) throws IOException {
        GregTechMetaBindings.Binding binding = definition.profiles.binding(GregTechDigitalTankProfile.ID);
        if (!(binding instanceof GregTechDigitalTankBinding)) throw gap("数字罐正式读回缺少固定binding");
        Access access = ((GregTechDigitalTankBinding) binding).access(definition);
        SemanticValue values = GregTechMetaProfiles.values(state, GregTechDigitalTankProfile.ID);
        if (!values.equals(access.observe(meta, definition))) throw gap("数字罐原生读取无法保持目标配置暂态");
    }
    static boolean targetAllowed(SemanticValue state, FluidStack fluid) {
        SemanticValue values = GregTechMetaProfiles.values(state, GregTechDigitalTankProfile.ID);
        String name = SemanticFields.text(values, "locked_fluid");
        return !SemanticFields.flag(values, "lock") || name.isEmpty() || name.equals(fluid.getFluid().getName());
    }
    private static final class Access {
        final Class<?> type, tankType;
        final Field disableFilter;
        final Method output, partial, full, lock, locked, allowInput, getTank, overflow, prevent;
        final Method[] getters;
        Access(Class<?> type) throws ReflectiveOperationException, IOException {
            this.type = type;
            output = owned(type, "setOutputFluid", BASE, void.class, boolean.class);
            partial = owned(type, "setVoidFluidPart", BASE, void.class, boolean.class);
            full = owned(type, "setVoidFluidFull", BASE, void.class, boolean.class);
            lock = owned(type, "lockFluid", BASE, void.class, boolean.class);
            locked = owned(type, "setLockedFluid", BASE, void.class, Fluid.class);
            allowInput = owned(type, "setAllowInputFromOutputSide", BASE, void.class, boolean.class);
            getters = new Method[] {owned(type,"isOutputFluid",BASE,boolean.class), owned(type,"isVoidFluidPart",BASE,boolean.class),
                owned(type,"isVoidFluidFull",BASE,boolean.class), owned(type,"isFluidLocked",BASE,boolean.class),
                owned(type,"isAllowInputFromOutputSide",BASE,boolean.class), owned(type,"getLockedFluid",BASE,Fluid.class)};
            Class<?> base = type.getSuperclass(); if (!base.getName().equals(BASE)) throw gap("数字罐直接父类不符");
            disableFilter = base.getDeclaredField("mDisableFilter");
            if (disableFilter.getType() != boolean.class || !Modifier.isProtected(disableFilter.getModifiers()) || Modifier.isFinal(disableFilter.getModifiers()))
                throw gap("数字罐过滤字段ABI不符");
            disableFilter.setAccessible(true);
            getTank = type.getMethod("getFluidTank");
            if (!getTank.getDeclaringClass().getName().equals(BASIC)) throw gap("数字罐派生槽方法owner不符");
            tankType = getTank.getReturnType();
            if (!tankType.getName().equals("com.gtnewhorizons.modularui.common.fluid.FluidStackTank")) throw gap("数字罐派生槽类型不符");
            overflow = owned(tankType,"setAllowOverflow",tankType.getName(),void.class,boolean.class);
            prevent = owned(tankType,"setPreventDraining",tankType.getName(),void.class,boolean.class);
        }
        Object tank(Object meta) throws IOException {
            Object value = call(getTank, meta); if (value == null || value.getClass() != tankType) throw gap("数字罐派生槽现场类型不符"); return value;
        }
        SemanticValue observe(Object meta, ForgeGregTechMachines.Definition definition) throws IOException {
            SemanticValue values = SemanticValue.properties();
            for (int at = 0; at < 5; at++) values = SemanticFields.with(values, KEYS[at], SemanticValue.bool((Boolean) call(getters[at],meta)));
            try { values = SemanticFields.with(values, "filter_enabled", SemanticValue.bool(!disableFilter.getBoolean(meta))); }
            catch (IllegalAccessException failure) { throw new IOException("读取数字罐过滤字段失败", failure); }
            Fluid nativeFluid = (Fluid) call(getters[5], meta); String name = nativeFluid == null ? "" : nativeFluid.getName();
            if (nativeFluid != null && definition.fluidTank.nativeFluid(name) != nativeFluid) throw gap("数字罐锁流体不属于固定引用");
            return SemanticFields.with(values,"locked_fluid",SemanticValue.text(name));
        }
    }
    private static Method owned(Class<?> type,String name,String owner,Class<?> returns,Class<?>... parameters) throws ReflectiveOperationException,IOException {
        Method method = type.getMethod(name,parameters);
        if (!method.getDeclaringClass().getName().equals(owner) || method.getReturnType()!=returns) throw gap("数字罐方法ABI不符："+name);
        return method;
    }
    private static Object call(Method method,Object owner,Object... arguments) throws IOException {
        try { return method.invoke(owner,arguments); }
        catch (ReflectiveOperationException failure) { throw new IOException("数字罐公开配置调用失败："+method.getName(),ForgeGregTechMachines.cause(failure)); }
    }
    private static ForgeBlockContent.HostEncodingGap gap(String reason) { return new ForgeBlockContent.HostEncodingGap(reason); }
}
