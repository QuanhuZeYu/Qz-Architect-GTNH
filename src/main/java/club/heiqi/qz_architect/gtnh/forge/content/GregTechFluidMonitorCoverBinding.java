package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidTankInfo;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechFluidMonitorCoverProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 只恢复监视选择；自然tick重建流体、刻度与dirty，不借罐查询访问世界。 */
public final class GregTechFluidMonitorCoverBinding {
    private static final String MONITOR = "gregtech.common.covers.CoverFluidStorageMonitor", COVER = "gregtech.common.covers.Cover";
    private static final String TANK = "gregtech.api.metatileentity.implementations.MTEBasicTank",
        BASIC = "gregtech.api.metatileentity.implementations.MTEBasicMachine", RECIPE = BASIC + "WithRecipe",
        COMMON_BASE = "gregtech.api.metatileentity.CommonBaseMetaTileEntity";
    private static final int NAME_LIMIT = 4096;
    private GregTechFluidMonitorCoverBinding() {}

    public static GregTechCoverBindings.Binding binding() { return new MonitorBinding(); }
    private static final class MonitorBinding implements GregTechCoverBindings.Binding {
        @Override public String implementation() { return MONITOR; }
        @Override public GregTechCoverBindings.Prepared prepare(GregTechCoverBindings.RegistrationFacts facts) throws IOException {
            if (!MONITOR.equals(facts.implementation) || facts.minimumTickRate != 10 || facts.defaultTickRate != 10
                || !facts.allowsAddition || !facts.builtinPlacer || facts.fluidFacts == null) return null;
            try {
                requireNativeAbi(facts.nativeType);
                MonitorHooks hooks = new MonitorHooks(facts.nativeType, facts.fluidFacts);
                GregTechCoverBindings.Prepared prepared = GregTechCoverBindings.standard(MONITOR, 10, false, new MonitorData(), hooks).prepare(facts);
                // 原生保存固定五标量，只有fluidName含文本；正式配置仅两标量，unknown最长七字符。
                return GregTechCoverObservation.attach(prepared, facts, MONITOR, 5, NAME_LIMIT, 2, 7, null);
            } catch (ReflectiveOperationException failure) { throw new IOException("流体监视盖板原生ABI不可用", failure); }
        }
    }

    private static void requireNativeAbi(Class<?> type) throws ReflectiveOperationException, IOException {
        if (type.getSuperclass() == null || !COVER.equals(type.getSuperclass().getName())) throw gap("流体监视盖板继承链变化");
        method(type, "getMinimumTickRate", MONITOR, int.class);
        method(type, "getDefaultTickRate", COVER, int.class);
        method(type, "allowsTickRateAddition", COVER, boolean.class);
        method(type, "onPlayerAttach", COVER, void.class, EntityPlayer.class, ItemStack.class);
        method(type, "onCoverRemoval", COVER, void.class);
        method(type, "doCoverThings", MONITOR, void.class, byte.class, long.class);
        method(type, "onCoverScrewdriverClick", MONITOR, void.class, EntityPlayer.class, float.class, float.class, float.class);
        for (String name : new String[] {"readDataFromNbt", "saveDataToNbt"}) {
            Method body = "readDataFromNbt".equals(name) ? type.getDeclaredMethod(name, NBTBase.class) : type.getDeclaredMethod(name);
            if (!Modifier.isProtected(body.getModifiers()) || Modifier.isStatic(body.getModifiers())
                || body.getReturnType() != ("readDataFromNbt".equals(name) ? void.class : NBTBase.class))
                throw gap("流体监视盖板正文方法声明变化：" + name);
        }
    }

    private static Field declaredField(Class<?> type, String name, Class<?> fieldType, boolean fixed) throws ReflectiveOperationException, IOException {
        Field value = type.getDeclaredField(name);
        if (value.getType() != fieldType || Modifier.isStatic(value.getModifiers()) || Modifier.isFinal(value.getModifiers()) != fixed)
            throw gap("流体监视布局字段声明变化：" + name);
        value.setAccessible(true);
        return value;
    }

    private static final class MonitorHooks implements GregTechCoverBindings.Hooks {
        private final Class<?> hostType, metaType;
        private final Method meta, accessible;
        private final Field observedFluid, observedSlot, observedSide, coveredTile, recipeInput, recipeOutput, multiStored;
        private final GregTechFluidFacts fluids;
        MonitorHooks(Class<?> coverType, GregTechFluidFacts fluids) throws ReflectiveOperationException, IOException {
            ClassLoader loader = coverType.getClassLoader();
            this.fluids = fluids;
            hostType = nativeClass(GregTechMetaFacts.BASE, loader);
            metaType = nativeClass(GregTechMetaFacts.META, loader);
            // getter声明在Base；canAccessData才声明在CommonBase，不能把两者的owner合并。
            meta = method(hostType, "getMetaTileEntity", GregTechMetaFacts.BASE,
                nativeClass("gregtech.api.interfaces.metatileentity.IMetaTileEntity", loader));
            method(hostType, "getTankInfo", GregTechMetaFacts.BASE, FluidTankInfo[].class, ForgeDirection.class);
            accessible = method(hostType, "canAccessData", COMMON_BASE, boolean.class);
            observedFluid = declaredField(coverType, "fluid", Fluid.class, false);
            observedSlot = declaredField(coverType, "slot", int.class, false);
            observedSide = declaredField(coverType, "fluidLookupSide", ForgeDirection.class, false);
            coveredTile = declaredField(nativeClass(COVER, loader), "coveredTile", WeakReference.class, true);
            Class<?> recipe = nativeClass(RECIPE, loader);
            recipeInput = declaredField(recipe, "hasInputFluidSlot", boolean.class, true);
            recipeOutput = declaredField(recipe, "hasOutputFluidSlot", boolean.class, true);
            multiStored = declaredField(nativeClass(GregTechMultiInputBinding.TYPE, loader), "mStoredFluid", FluidStack[].class, true);
        }
        @Override public void preflightPrototype(Object prototype) throws IOException { count(prototype); }
        @Override public void preflightCarrier(Object host) throws IOException { count(machine(host)); }
        @Override public boolean requiresInstanceFacts() { return true; }
        @Override public boolean requiresRestoreSideCheck() { return true; }
        @Override public void preflightRemoval(Object host) { /* 没有离场状态，旧主体可以一起移除。 */ }
        @Override public void preflightObserved(Object cover) throws IOException {
            Fluid fluid = (Fluid) read(observedFluid, cover);
            if (fluid != null) {
                // Fluid.getName在Forge为final，先核长度/固定引用再准入原生save的STRING分配。
                String name = fluid.getName();
                if (name == null || name.isEmpty() || name.length() > NAME_LIMIT || fluids.fluid(name) != fluid)
                    throw gap("流体监视缓存名称超出固定命名流体或4096字符包络");
            }
            if (read(observedSide, cover) == null) throw gap("流体监视当前查询侧为空");
            int slot = (Integer) read(observedSlot, cover);
            if (slot < -1) throw gap("流体监视当前罐序号超出原生范围");
            WeakReference<?> reference = (WeakReference<?>) read(coveredTile, cover);
            requireIndex(count(machine(reference == null ? null : reference.get())), slot == -1 ? 0 : slot);
        }
        @Override public void preflightConfiguration(Object host, SemanticValue configuration) throws IOException {
            String problem = GregTechFluidMonitorCoverProfile.profile().problem(configuration);
            if (!problem.isEmpty()) throw gap(problem);
            int slots = count(machine(host));
            long index = SemanticFields.get(configuration, "tank_index").bits();
            requireIndex(slots, index);
        }
        private void requireIndex(int slots, long index) throws IOException {
            // 空布局的槽0是原生disabled(-1)的规范投影；更大序号会被tick钳0而丢失意图。
            if (slots == 0 && index == 0) return;
            if (index >= slots) throw gap("流体监视目标罐序号不存在：" + index);
        }
        private Object machine(Object host) throws IOException {
            if (host == null || host.getClass() != hostType) throw gap("流体监视需要标准BaseMetaTileEntity载体");
            Object value = call(meta, host);
            if (!GregTechDigitalTankBinding.supported(value) && !Boolean.TRUE.equals(call(accessible, host)))
                throw gap("流体监视目标机器数据当前不可访问");
            return value;
        }
        private int count(Object value) throws IOException {
            if (value == null || !metaType.isInstance(value)) throw gap("流体监视缺少标准MetaTileEntity");
            Class<?> type = value.getClass();
            try {
                if (GregTechDigitalTankBinding.supported(value)) {
                    // 原生显示专用入口绕过getTankInfo，始终返回真实容量的单槽。
                    method(type, "getRealTankInfo", GregTechDigitalTankBinding.BASE, FluidTankInfo[].class, ForgeDirection.class);
                    return 1;
                }
                Method tanks = type.getMethod("getTankInfo", ForgeDirection.class);
                String owner = tanks.getDeclaringClass().getName();
                if (GregTechMultiInputBinding.supported(value)) {
                    method(type, "getTankInfo", GregTechMultiInputBinding.TYPE, FluidTankInfo[].class, ForgeDirection.class);
                    method(type, "getMaxType", GregTechMultiInputBinding.TYPE, int.class);
                    FluidStack[] stored = (FluidStack[]) read(multiStored, value);
                    // 正式MultiInput布局固定四槽；不调用会按任意数组长度分配的getTankInfo。
                    if (stored == null || stored.length != 4) throw gap("流体监视四槽输入仓布局变化");
                    return stored.length;
                }
                if (RECIPE.equals(owner)) {
                    method(type, "getTankInfo", RECIPE, FluidTankInfo[].class, ForgeDirection.class);
                    int count = (Boolean.TRUE.equals(read(recipeInput, value)) ? 1 : 0) + (Boolean.TRUE.equals(read(recipeOutput, value)) ? 1 : 0);
                    if (count != 0) return count;
                    // 两个flag均false时原生继续调用MTEBasicTank，不能把该分支误作零槽。
                } else if (!TANK.equals(owner)) throw gap("流体监视尚未核实该机器的罐布局声明");
                return basicCount(value, type);
            } catch (ReflectiveOperationException failure) { throw new IOException("流体监视目标罐布局ABI不可用", failure); }
        }
        private int basicCount(Object value, Class<?> type) throws ReflectiveOperationException, IOException {
            String capacityOwner = type.getMethod("getCapacity").getDeclaringClass().getName();
            GregTechBasicMachineDeclarations.Declaration declaration = GregTechBasicMachineDeclarations.classify(type.getName());
            boolean known = GregTechMetaFacts.COMMON.equals(capacityOwner) || GregTechHatchBindings.INPUT.equals(capacityOwner)
                || GregTechHatchBindings.OUTPUT.equals(capacityOwner)
                || declaration != null && declaration.fluidCapacityOwner(type.getName()).equals(capacityOwner);
            if (!known) throw gap("流体监视尚未核实该机器的本机容量方法");
            int capacity = (Integer) call(method(type, "getCapacity", capacityOwner, int.class), value);
            if (capacity <= 0) {
                // 已核MetaTileEntity返回false；未知蒸汽实现不猜测其槽布局。
                method(type, "isSteampowered", GregTechMetaFacts.META, boolean.class);
                return 0;
            }
            String separate = type.getMethod("isDrainableStackSeparate").getDeclaringClass().getName();
            if (TANK.equals(separate)) { method(type, "isDrainableStackSeparate", TANK, boolean.class); return 1; }
            if (BASIC.equals(separate)) { method(type, "isDrainableStackSeparate", BASIC, boolean.class); return 2; }
            throw gap("流体监视尚未核实该机器的输入输出罐关系");
        }
    }

    private static final class MonitorData implements GregTechCoverBindings.Data {
        @Override public SemanticValue decode(NBTBase body) throws IOException {
            if (!(body instanceof NBTTagCompound)) throw gap("流体监视原生正文需要compound");
            NBTTagCompound tag = (NBTTagCompound) body;
            if (tag.func_150296_c().size() != 5 || !tag.hasKey("coverSide", 1) || !tag.hasKey("slot", 3)
                || !tag.hasKey("fluidName", 8) || !tag.hasKey("scale", 3) || !tag.hasKey("dirty", 1))
                throw gap("流体监视原生正文需要固定五标量");
            int side = tag.getByte("coverSide"), slot = tag.getInteger("slot");
            if (side < 0 || side >= GregTechFluidMonitorCoverProfile.SIDES.size() || slot < -1 || tag.getString("fluidName").length() > NAME_LIMIT)
                throw gap("流体监视来源选择或名称超出原生范围");
            // -1是无罐时的禁用缓存；重建选择从0开始，非负用户选择不被钳制。
            return SemanticValue.properties(SemanticValue.property("lookup_side", SemanticValue.text(GregTechFluidMonitorCoverProfile.SIDES.get(side))),
                SemanticValue.property("tank_index", SemanticValue.intValue(slot == -1 ? 0 : slot)));
        }
        @Override public NBTBase encode(SemanticValue configuration) throws IOException {
            String problem = GregTechFluidMonitorCoverProfile.profile().problem(configuration);
            if (!problem.isEmpty()) throw gap(problem);
            NBTTagCompound tag = new NBTTagCompound();
            tag.setByte("coverSide", (byte) GregTechFluidMonitorCoverProfile.SIDES.indexOf(SemanticFields.text(configuration, "lookup_side")));
            tag.setInteger("slot", (int) SemanticFields.get(configuration, "tank_index").bits());
            tag.setString("fluidName", ""); tag.setInteger("scale", 0); tag.setBoolean("dirty", false);
            return tag;
        }
    }
    private static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
