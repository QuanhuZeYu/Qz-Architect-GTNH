package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidContainerRegistry;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.IFluidContainerItem;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.instance.MaterialContainer;
import club.heiqi.qz_architect.core.material.MaterialDemand;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechFluidMaterials;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHatchProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;
import club.heiqi.qz_architect.platform.forge.instance.ForgeMaterialSupplies;
import club.heiqi.qz_architect.platform.forge.instance.ForgeStoredItems;

/** MIT；第一纵向链只供水与标准LV输出仓。原生容器仅在独立单件副本执行，不接世界或账户。 */
public final class GregTechFluidContent {
    private static final String OWNER = "qz:gregtech", OUTPUT = GregTechHatchBindings.OUTPUT,
        TANK = "gregtech.api.metatileentity.implementations.MTEBasicTank";
    private static volatile long generation;
    private static boolean installed;
    private static Supply published;
    private GregTechFluidContent() {}

    public static synchronized void install() throws IOException {
        if (installed || !GregTechCoverContent.targetVersion()) return;
        Supply next = new Supply(generation);
        ForgeMaterialSupplies.register(GregTechFluidMaterials.ID, OWNER, null, next);
        published = next;
        installed = true;
        MinecraftForge.EVENT_BUS.register(new RegistryChanges());
    }

    public static final class RegistryChanges {
        @SubscribeEvent public void fluids(FluidRegistry.FluidRegisterEvent event) { invalidate(); }
        @SubscribeEvent public void containers(FluidContainerRegistry.FluidContainerRegisterEvent event) { invalidate(); }
        private void invalidate() {
            synchronized (GregTechFluidContent.class) {
                generation = Math.incrementExact(generation);
                // 原生注册事实变化让已有报价失效；只重发本提供者仍拥有的能力。
                MaterialDemand.Row probe = new MaterialDemand.Row(GregTechFluidMaterials.ID, 0, 1);
                if (ForgeMaterialSupplies.snapshot().provider(probe) != published) return;
                try {
                    Supply next = new Supply(generation);
                    ForgeMaterialSupplies.register(GregTechFluidMaterials.ID, OWNER, OWNER, next);
                    published = next;
                } catch (IOException failure) { throw new IllegalStateException("GT流体供给事实重发失败", failure); }
            }
        }
    }

    private static final class Container {
        final MaterialContainer.Key filled;
        final ItemStack empty;
        final FluidStack fluid;
        Container(MaterialContainer.Key filled, ItemStack empty, FluidStack fluid) {
            this.filled = filled; this.empty = empty == null ? null : empty.copy(); this.fluid = fluid.copy();
        }
    }

    private static final class Supply implements ForgeMaterialSupplies.Provider {
        final long revision;
        final Fluid water;
        final Map<String, Container> containers;
        Supply(long revision) throws IOException {
            this.revision = revision;
            water = FluidRegistry.getFluid("water");
            Map<String, Container> fixed = new HashMap<>();
            final Object noEmpty;
            try {
                Field sentinel = FluidContainerRegistry.class.getDeclaredField("NULL_EMPTYCONTAINER");
                sentinel.setAccessible(true); noEmpty = sentinel.get(null);
            } catch (ReflectiveOperationException failure) { throw new IOException("固定容器空余物标记ABI不可用", failure); }
            FluidContainerRegistry.FluidContainerData[] entries = FluidContainerRegistry.getRegisteredFluidContainerData();
            if (entries.length > 65536) throw new IOException("流体容器事实超过65536项");
            for (FluidContainerRegistry.FluidContainerData entry : entries) {
                if (entry.fluid == null || entry.fluid.getFluid() != water || entry.fluid.amount <= 0) continue;
                // 特殊nullEmpty登记使用私有哨兵；公开drain会把哨兵当桶返回，此族尚未声明精确余物合同。
                if (entry.emptyContainer == noEmpty) continue;
                ItemStack filled = entry.filledContainer.copy(); filled.stackSize = 1;
                ItemStack empty = entry.emptyContainer == null || entry.emptyContainer.getItem() == null ? null : entry.emptyContainer.copy();
                if (empty != null) empty.stackSize = 1;
                MaterialContainer.Key key = ForgeStoredItems.key(filled);
                if (key == null || ForgeStoredItems.restore(key, 1) == null) continue;
                if (empty != null) {
                    MaterialContainer.Key remainder = ForgeStoredItems.key(empty);
                    if (remainder == null || ForgeStoredItems.restore(remainder, 1) == null) continue;
                }
                if (fixed.put(key.key, new Container(key, empty, entry.fluid)) != null)
                    throw new IOException("流体容器完整单件身份重复");
            }
            containers = Collections.unmodifiableMap(fixed);
        }
        @Override public String problem(MaterialDemand.Row material) throws IOException {
            SemanticValue spec = GregTechFluidMaterials.decode(material);
            if (revision != generation) return "原生流体容器注册事实已变化，请重新报价";
            if (water == null || FluidRegistry.getFluid("water") != water || !"water".equals(SemanticFields.text(spec, "fluid")))
                return "当前GT流体供给首链仅支持已注册water";
            stack(spec, 1, water);
            return "";
        }
        @Override public String unit(MaterialDemand.Row material) { return "mb"; }
        @Override public String label(MaterialDemand.Row material) {
            try { return SemanticFields.text(GregTechFluidMaterials.decode(material), "fluid"); }
            catch (IOException invalid) { return GregTechFluidMaterials.ID; }
        }
        @Override public boolean creativeAllowed(MaterialDemand.Row material) { return true; }
        @Override public ForgeMaterialSupplies.Conversion quote(MaterialDemand.Row material, ItemStack single, long maximum) throws IOException {
            return convert(material, single, maximum);
        }
        @Override public ForgeMaterialSupplies.Conversion consume(MaterialDemand.Row material, ItemStack single, long maximum) throws IOException {
            return convert(material, single, maximum);
        }
        private ForgeMaterialSupplies.Conversion convert(MaterialDemand.Row material, ItemStack single, long maximum) throws IOException {
            String problem = problem(material);
            if (!problem.isEmpty()) throw gap(problem);
            if (single == null || single.stackSize != 1 || maximum <= 0) return null;
            FluidStack wanted = stack(GregTechFluidMaterials.decode(material), 1, water);
            if (single.getItem() instanceof IFluidContainerItem) {
                IFluidContainerItem item = (IFluidContainerItem) single.getItem();
                FluidStack before = item.getFluid(single);
                if (before == null || before.amount <= 0 || !wanted.isFluidEqual(before)) return null;
                before = before.copy();
                int amount = (int) Math.min(maximum, (long) before.amount);
                // quote与consume各有Host提供的独立副本；一次真实drain取得确定的变后完整余物。
                FluidStack drained = item.drain(single, amount, true);
                if (drained == null || drained.amount <= 0 || drained.amount > amount || !wanted.isFluidEqual(drained))
                    throw gap("容器实际排液超出单件报价合同");
                if (single.stackSize != 1) throw gap("流体容器改变了单件数量");
                FluidStack after = item.getFluid(single);
                int remaining = before.amount - drained.amount;
                if (remaining == 0 ? after != null && (after.amount != 0 || !wanted.isFluidEqual(after))
                    : after == null || after.amount != remaining || !wanted.isFluidEqual(after)) throw gap("容器排液不守恒或改变完整流体tag");
                return new ForgeMaterialSupplies.Conversion(drained.amount, single);
            }
            MaterialContainer.Key key = ForgeStoredItems.key(single);
            Container entry = key == null ? null : containers.get(key.key);
            if (entry == null || !same(entry.filled, key) || entry.fluid.amount > maximum || !wanted.isFluidEqual(entry.fluid)) return null;
            // Forge注册键忽略NBT；本分支只认固定完整filled身份，额外资料不会被空桶洗掉。
            return new ForgeMaterialSupplies.Conversion(entry.fluid.amount, entry.empty);
        }
    }

    /** 与Definition共同冻结的目标槽事实；不创建TE，不读取实时全局原型表。 */
    public static final class Tank {
        private final Class<?> type;
        private final Field fluid;
        private final Method capacity, fill;
        private final Fluid water;
        private Tank(Object prototype) throws ReflectiveOperationException, IOException {
            type = prototype.getClass(); water = FluidRegistry.getFluid("water");
            Field tier = type.getField("mTier");
            if (!tier.getDeclaringClass().getName().equals("gregtech.api.metatileentity.implementations.MTETieredMachineBlock")
                || tier.getType() != byte.class || tier.getByte(prototype) != 1
                || !"hatch.output.tier.01".equals(type.getMethod("getMetaName").invoke(prototype))) throw gap("水资源绑定只接纳标准LV输出仓");
            fluid = type.getField("mFluid");
            if (fluid.getType() != FluidStack.class || !fluid.getDeclaringClass().getName().equals(TANK)) throw gap("输出仓持久槽声明不符");
            capacity = owned(type, "getCapacity", OUTPUT, int.class);
            owned(type, "getFillableStack", TANK, FluidStack.class);
            owned(type, "setFillableStack", TANK, FluidStack.class, FluidStack.class);
            owned(type, "getFluid", TANK, FluidStack.class);
            owned(type, "isFluidInputAllowed", TANK, boolean.class, FluidStack.class);
            owned(type, "canTankBeFilled", OUTPUT, boolean.class);
            fill = owned(type, "fill", TANK, int.class, FluidStack.class, boolean.class);
            if (((Number) capacity.invoke(prototype)).intValue() != 16000 || water == null) throw gap("LV输出仓容量或water事实不可用");
        }
        public void require(SemanticValue state) throws IOException {
            // 容器事实代次只约束Supply报价；固定水箱只依赖自身ABI和命名water对象。
            if (FluidRegistry.getFluid("water") != water) throw gap("输出仓绑定的water对象已变化");
            SemanticValue profile = GregTechMetaProfiles.values(state, GregTechHatchProfiles.FLUID_OUTPUT_ID);
            if (profile == null) throw gap("水资源需要正式液体输出仓配置");
            String profileProblem = GregTechHatchProfiles.FLUID_OUTPUT.validate(profile);
            if (!profileProblem.isEmpty()) throw gap(profileProblem);
            for (String name : new String[] {"stored_energy", "stored_steam"}) {
                SemanticValue value = GregTechMetaResources.resource(state, name);
                if (value != null && value.bits() != 0) throw gap("水资源首链不恢复能源");
            }
            SemanticValue fluids = GregTechMetaResources.resource(state, "fluids");
            if (fluids != null) for (Map.Entry<String, SemanticValue> entry : fluids.propertyValues().entrySet()) {
                if (!entry.getKey().equals("input")) throw gap("标准输出仓只声明input持久槽");
                FluidStack value = desired(entry.getValue());
                if (value.amount > 16000) throw gap("目标水量超过固定输出仓容量");
            }
        }
        private FluidStack desired(SemanticValue value) throws IOException {
            if (!"water".equals(SemanticFields.text(value, "fluid"))) throw gap("输出仓资源首链仅支持water");
            SemanticValue spec = GregTechFluidMaterials.decode(new MaterialDemand.Row(GregTechFluidMaterials.ID, 0, 1, GregTechFluidMaterials.data(value)));
            return stack(spec, SemanticFields.integer(value, "amount", -1), water);
        }
        public int delta(Object meta, SemanticValue state) throws IOException {
            require(state);
            if (meta == null || meta.getClass() != type) throw gap("输出仓现场类与固定绑定不符");
            try {
                FluidStack current = (FluidStack) fluid.get(meta);
                SemanticValue target = SemanticFields.get(GregTechMetaResources.resource(state, "fluids"), "input");
                if (target == null) {
                    if (current != null && current.amount > 0) throw gap("空目标保留现场水箱");
                    return 0;
                }
                FluidStack wanted = desired(target);
                int held = current == null ? 0 : current.amount;
                int limit = ((Number) capacity.invoke(meta)).intValue();
                if (limit != 16000 || held < 0 || wanted.amount > limit || held > wanted.amount
                    || current != null && !wanted.isFluidEqual(current)) throw gap("水箱流体、完整tag、容量或正差量不符");
                return wanted.amount - held;
            } catch (ReflectiveOperationException error) { throw new IOException("读取固定水箱失败", ForgeGregTechMachines.cause(error)); }
        }
        /** 只读预检在写入边界之外，拒绝时可明确返回UNCHANGED。 */
        public void prepare(Object meta, SemanticValue state, long expectedDelta) throws IOException {
            int amount = delta(meta, state);
            if (amount != expectedDelta) throw gap("水箱预检差量与材料预扣不符");
            if (amount == 0) return;
            FluidStack incoming = desired(input(state)); incoming.amount = amount;
            try {
                if (((Number) fill.invoke(meta, incoming, false)).intValue() != amount) throw gap("原生水箱拒绝完整差量");
            } catch (ReflectiveOperationException error) { throw new IOException("原生水箱预检失败", ForgeGregTechMachines.cause(error)); }
        }
        /** 已通过prepare；发起真正写入后异常由调用者返回UNKNOWN并保留共同预扣。 */
        // 原fill只恢复持久水量，不模拟GUI的lockFluid；lock-next的明确空锁由正式profile保留。
        public void write(Object meta, SemanticValue state, long expectedDelta) throws IOException {
            int amount = delta(meta, state);
            if (amount != expectedDelta) throw gap("水箱写入差量与材料预扣不符");
            if (amount == 0) return;
            FluidStack incoming = desired(SemanticFields.get(GregTechMetaResources.resource(state, "fluids"), "input"));
            incoming.amount = amount;
            try {
                if (((Number) fill.invoke(meta, incoming.copy(), true)).intValue() != amount || delta(meta, state) != 0)
                    throw new IOException("原生水箱只受理部分水量或读回不符");
            } catch (ReflectiveOperationException error) { throw new IOException("原生水箱写入失败", ForgeGregTechMachines.cause(error)); }
        }
    }

    static Tank bind(Object prototype, int id, GregTechMetaBindings.Snapshot profiles) {
        if (id != 61 || !OUTPUT.equals(prototype.getClass().getName()) || !profiles.has(GregTechHatchProfiles.FLUID_OUTPUT_ID)) return null;
        try { return new Tank(prototype); }
        catch (ReflectiveOperationException | IOException unavailable) { return null; }
    }
    public static SemanticValue input(SemanticValue state) { return SemanticFields.get(GregTechMetaResources.resource(state, "fluids"), "input"); }
    public static long amount(SemanticValue state) { return SemanticFields.integer(input(state), "amount", 0); }
    private static FluidStack stack(SemanticValue spec, int amount, Fluid fluid) throws IOException {
        if (fluid == null || amount < 0) throw gap("流体数量或固定命名对象无效");
        FluidStack result = new FluidStack(fluid, amount);
        SemanticValue tag = SemanticFields.get(spec, "tag");
        if (tag != null) {
            result.tag = ForgeSemanticNbt.compound(tag);
            if (!tag.equals(ForgeSemanticNbt.project(result.tag))) throw gap("流体完整tag无法无损编码为原生NBT");
        }
        return result;
    }
    private static boolean same(MaterialContainer.Key a, MaterialContainer.Key b) {
        return a.key.equals(b.key) && a.identity.equals(b.identity) && a.damage == b.damage && java.util.Arrays.equals(a.tag(), b.tag());
    }
    private static Method owned(Class<?> type, String name, String owner, Class<?> returns, Class<?>... parameters) throws ReflectiveOperationException, IOException {
        Method method = type.getMethod(name, parameters);
        if (!owner.equals(method.getDeclaringClass().getName()) || method.getReturnType() != returns) throw gap("原生水箱方法声明不符：" + name);
        return method;
    }
    private static ForgeBlockContent.HostEncodingGap gap(String reason) { return new ForgeBlockContent.HostEncodingGap(reason); }
}
