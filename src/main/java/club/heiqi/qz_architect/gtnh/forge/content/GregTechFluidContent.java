package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidContainerRegistry;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.IFluidContainerItem;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.instance.MaterialContainer;
import club.heiqi.qz_architect.core.material.MaterialDemand;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechFluidMaterials;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHatchProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDigitalTankProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechTieredTankProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.instance.ForgeMaterialSupplies;
import club.heiqi.qz_architect.platform.forge.instance.ForgeStoredItems;

/** 标准单槽Input/Output复用固定命名流体事实；容器转换只操作Host交付的独立单件副本。 */
public final class GregTechFluidContent {
    private static final String OWNER = "qz:gregtech", OUTPUT = GregTechHatchBindings.OUTPUT,
        TANK = "gregtech.api.metatileentity.implementations.MTEBasicTank";
    private static volatile long generation;
    private static volatile GregTechFluidFacts facts = GregTechFluidFacts.EMPTY;
    private static final GregTechDigitalTankProfile DIGITAL_PROFILE = new GregTechDigitalTankProfile();
    private static boolean installed;
    private static Supply published;
    private GregTechFluidContent() {}

    public static void install() throws IOException {
        synchronized (ForgeBlockContent.class) {
            if (installed || !GregTechCoverContent.targetVersion()) return;
            GregTechFluidFacts fixed = GregTechFluidFacts.capture();
            Supply next = new Supply(generation, fixed);
            ForgeMaterialSupplies.register(GregTechFluidMaterials.ID, OWNER, null, next);
            facts = fixed; published = next; installed = true;
            MinecraftForge.EVENT_BUS.register(new RegistryChanges());
        }
    }
    static GregTechFluidFacts facts() { return facts; }

    public static final class RegistryChanges {
        @SubscribeEvent public void fluids(FluidRegistry.FluidRegisterEvent event) { refresh(); }
        @SubscribeEvent public void containers(FluidContainerRegistry.FluidContainerRegisterEvent event) { refresh(); }
        @SubscribeEvent(priority = EventPriority.LOWEST) public void world(WorldEvent.Load event) {
            if (!event.world.isRemote) refresh();
        }
        private void refresh() {
            synchronized (ForgeBlockContent.class) {
                if (!installed) return;
                try {
                    GregTechFluidFacts nextFacts = GregTechFluidFacts.capture();
                    if (facts.sameFacts(nextFacts)) return;
                    long nextGeneration = Math.incrementExact(generation);
                    // 默认fluid映射会直接rebind，World.Load补齐两种注册事件之外的失效通道。
                    ForgeGregTechMachines machines = facts.sameFluids(nextFacts) ? null : ForgeGregTechMachines.recomposeFluids(nextFacts);
                    MaterialDemand.Row probe = new MaterialDemand.Row(GregTechFluidMaterials.ID, 0, 1);
                    boolean owned = ForgeMaterialSupplies.snapshot().provider(probe) == published;
                    Supply next = owned ? new Supply(nextGeneration, nextFacts) : null;
                    ForgeGregTechMachines.publishReplacement(machines);
                    if (owned) ForgeMaterialSupplies.register(GregTechFluidMaterials.ID, OWNER, OWNER, next);
                    facts = nextFacts; generation = nextGeneration;
                    if (owned) published = next;
                } catch (IOException failure) { throw new IllegalStateException("GT流体固定事实重发失败", failure); }
            }
        }
    }

    private static final class Supply implements ForgeMaterialSupplies.Provider {
        private final long revision;
        private final GregTechFluidFacts facts;
        Supply(long revision, GregTechFluidFacts facts) { this.revision = revision; this.facts = facts; }
        @Override public String problem(MaterialDemand.Row material) throws IOException {
            SemanticValue spec = GregTechFluidMaterials.decode(material);
            if (revision != generation) return "原生流体或容器事实已变化，请重新报价";
            facts.stack(spec, 1);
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
            if (single == null || single.stackSize != 1 || single.getItem() == null || maximum <= 0) return null;
            MaterialContainer.Key source = ForgeStoredItems.key(single);
            if (source == null || ForgeStoredItems.restore(source, 1) == null) return null;
            // 固定unsupported先隔离，不能经通用接口绕过noEmpty、非单件余物或重复映射资格。
            if (facts.isRejected(source)) return null;
            GregTechFluidFacts.Value wanted = facts.value(facts.stack(GregTechFluidMaterials.decode(material), 1));
            if (single.getItem() instanceof IFluidContainerItem) {
                IFluidContainerItem item = (IFluidContainerItem) single.getItem();
                FluidStack nativeBefore = item.getFluid(single);
                if (nativeBefore == null || nativeBefore.amount <= 0) return null;
                GregTechFluidFacts.Value before = facts.value(nativeBefore);
                if (!wanted.sameKind(before)) return null;
                int amount = Math.toIntExact(Math.min(maximum, (long) before.amount));
                // 原drain只调用一次；保存显式身份/typed tag和原量，delegate重绑不能改变旧报价。
                FluidStack nativeDrained = item.drain(single, amount, true);
                if (nativeDrained == null || nativeDrained.amount == 0) {
                    // 请求小于整件cell量时原API可以正常拒绝；仅确认完全未变化才交还后续来源报价。
                    if (nativeDrained != null && !wanted.sameKind(facts.value(nativeDrained)))
                        throw gap("容器零排液返回了错误流体或完整tag");
                    if (single.stackSize != 1) throw gap("容器未交付资源却改变了单件数量");
                    FluidStack unchanged = item.getFluid(single);
                    if (unchanged == null) throw gap("容器未交付资源却丢失原流体");
                    GregTechFluidFacts.Value after = facts.value(unchanged);
                    if (after.amount != before.amount || !before.sameKind(after)
                        || !GregTechFluidFacts.same(source, ForgeStoredItems.key(single)))
                        throw gap("容器未交付资源却改变了精确来源或原流体");
                    return null;
                }
                GregTechFluidFacts.Value drained = facts.value(nativeDrained);
                if (drained.amount <= 0 || drained.amount > amount || !wanted.sameKind(drained)) throw gap("容器排液超出完整流体报价合同");
                if (single.stackSize != 1) throw gap("流体容器改变了单件数量");
                FluidStack nativeAfter = item.getFluid(single);
                int remaining = before.amount - drained.amount;
                if (nativeAfter == null ? remaining != 0 : nativeAfter.amount != remaining || !wanted.sameKind(facts.value(nativeAfter)))
                    throw gap("容器排液不守恒或改变完整流体tag");
                MaterialContainer.Key remainder = ForgeStoredItems.key(single);
                if (remainder == null || ForgeStoredItems.restore(remainder, 1) == null || GregTechFluidFacts.same(source, remainder))
                    throw gap("流体容器未消耗精确来源或余物不可恢复");
                return new ForgeMaterialSupplies.Conversion(drained.amount, single);
            }
            GregTechFluidFacts.Container container = facts.container(source);
            if (container == null || container.fluid.amount > maximum || !wanted.sameKind(container.fluid)) return null;
            // 固定容器只整件转换；额外tag不能通过忽略NBT的Forge注册键被洗掉。
            return new ForgeMaterialSupplies.Conversion(container.fluid.amount, container.remainder());
        }
    }

    /** 与Definition共持不可变流体事实、公开单槽ABI和发布时容量；现场只重核原生可用性。 */
    public static final class Tank {
        private final Class<?> type;
        private final Object prototype;
        private final Field fluid;
        private final Method capacity, fill, set;
        private final boolean digital;
        private final int limit;
        private final String profileId;
        private final GregTechMetaBindings.Snapshot profiles;
        private final GregTechFluidFacts facts;
        private final GregTechHatchBindings.InputFacts inputFacts;
        private Tank(Object prototype, GregTechMetaBindings.Snapshot profiles, GregTechFluidFacts facts, GregTechHatchBindings.InputFacts inputFacts) throws ReflectiveOperationException, IOException {
            this.prototype=prototype;this.type = prototype.getClass(); this.profiles = profiles; this.facts = facts; this.inputFacts=inputFacts;
            boolean input=GregTechHatchBindings.inputPrototype(prototype);
            if(GregTechHatchBindings.humongous(prototype)&&inputFacts==null)throw gap("Humongous流体绑定缺少固定原型4/现场3事实");
            digital = GregTechDigitalTankBinding.supported(prototype);
            String owner = digital ? GregTechDigitalTankBinding.BASE : GregTechSolidifierBinding.supported(prototype) ? GregTechHatchBindings.INPUT : type.getName();
            profileId = digital ? GregTechDigitalTankProfile.ID : GregTechTieredTankBinding.supported(prototype) ? GregTechTieredTankProfile.ID : input ? GregTechHatchProfiles.FLUID_INPUT_ID : GregTechHatchProfiles.FLUID_OUTPUT_ID;
            fluid = type.getField("mFluid");
            if (fluid.getType() != FluidStack.class || !fluid.getDeclaringClass().getName().equals(TANK)) throw gap("标准仓持久单槽声明不符");
            capacity = owned(type, digital ? "getRealCapacity" : "getCapacity", owner, int.class);
            owned(type, "getCapacity", owner, int.class);
            owned(type, "getFillableStack", TANK, FluidStack.class);
            set = owned(type, "setFillableStack", digital ? owner : TANK, FluidStack.class, FluidStack.class);
            owned(type, "getDrainableStack", TANK, FluidStack.class);
            owned(type, "setDrainableStack", digital ? owner : TANK, FluidStack.class, FluidStack.class);
            owned(type, "getFluid", TANK, FluidStack.class);
            owned(type, "isFluidInputAllowed", GregTechAirIntakeBinding.supported(prototype) ? GregTechAirIntakeCodec.GENERATOR : digital ? owner : input ? GregTechHatchBindings.INPUT : TANK, boolean.class, FluidStack.class);
            owned(type, "canTankBeFilled", input ? GregTechHatchBindings.INPUT : owner, boolean.class);
            owned(type, "canTankBeEmptied", input ? GregTechHatchBindings.INPUT : owner, boolean.class);
            owned(type, "drain", TANK, FluidStack.class, int.class, boolean.class);
            Method separate = owned(type, "isDrainableStackSeparate", TANK, boolean.class);
            if ((Boolean) separate.invoke(prototype)) throw gap("标准仓出现未声明的多槽分离");
            fill = owned(type, "fill", GregTechAirIntakeBinding.supported(prototype) ? GregTechAirIntakeCodec.GENERATOR : digital ? owner : TANK, int.class, FluidStack.class, boolean.class);
            limit = ((Number) capacity.invoke(prototype)).intValue();
            if (limit <= 0 || inputFacts!=null && limit!=2000000000) throw gap("标准仓发布容量不是所属固定正INT");
            if(inputFacts!=null)inputFacts.shape(prototype);
            if(GregTechSolidifierBinding.supported(prototype))GregTechSolidifierBinding.nativeAvailable(profiles,prototype,prototype);
            if (GregTechTieredTankBinding.supported(prototype)) GregTechTieredTankBinding.nativeAvailable(profiles, prototype, prototype);
            if (GregTechAirIntakeBinding.supported(prototype)) GregTechAirIntakeBinding.nativeAvailable(profiles, prototype, prototype);
        }
        private Tank(Tank previous,GregTechMetaBindings.Snapshot profiles,GregTechFluidFacts facts) {
            this.prototype=previous.prototype;this.type=previous.type;this.fluid=previous.fluid;this.capacity=previous.capacity;this.fill=previous.fill;this.set=previous.set;
            this.digital=previous.digital;this.limit=previous.limit;this.profileId=previous.profileId;this.inputFacts=previous.inputFacts;this.profiles=profiles;this.facts=facts;
        }
        Tank withProfiles(GregTechMetaBindings.Snapshot profiles,GregTechFluidFacts facts) {
            return profiles.has(profileId)?new Tank(this,profiles,facts):null;
        }
        private void nativeAvailable(Object meta)throws IOException {
            if(meta==null||meta.getClass()!=type)throw gap("标准仓现场类与固定绑定不符");
            if(inputFacts!=null)inputFacts.shape(meta);
            if(GregTechSolidifierBinding.supported(prototype))GregTechSolidifierBinding.nativeAvailable(profiles,prototype,meta);
            if (GregTechTieredTankBinding.supported(prototype)) GregTechTieredTankBinding.nativeAvailable(profiles, prototype, meta);
            if (GregTechAirIntakeBinding.supported(prototype)) GregTechAirIntakeBinding.nativeAvailable(profiles, prototype, meta);
        }
        public String configurationId() { return profileId; }
        public int capacity() { return limit; }
        public boolean digital() { return digital; }
        Fluid nativeFluid(String name) throws IOException { return name.isEmpty() ? null : facts.fluid(name); }
        public void require(SemanticValue state) throws IOException {
            if(inputFacts!=null){String layout=inputFacts.targetProblem(state);if(!layout.isEmpty())throw gap(layout);}
            SemanticValue profile = GregTechMetaProfiles.values(state, profileId);
            if (profile == null) throw gap("单槽流体恢复需要正式标准仓配置");
            String problem = digital ? DIGITAL_PROFILE.validate(profile) : profileId.equals(GregTechTieredTankProfile.ID) ? GregTechTieredTankProfile.INSTANCE.validate(profile, state) : profileId.equals(GregTechHatchProfiles.FLUID_INPUT_ID) ? GregTechHatchProfiles.FLUID_INPUT.validate(profile)
                : GregTechHatchProfiles.FLUID_OUTPUT.validate(profile);
            if (!problem.isEmpty()) throw gap(problem);
            for (String name : new String[] {"stored_energy", "stored_steam"}) {
                SemanticValue value = GregTechMetaResources.resource(state, name);
                if (value != null && value.bits() != 0) throw gap("标准仓流体恢复不承担能源供给");
            }
            SemanticValue fluids = GregTechMetaResources.resource(state, "fluids");
            problem = GregTechMetaResources.fluidsProblem(fluids); if (!problem.isEmpty()) throw gap(problem);
            if (fluids != null) for (java.util.Map.Entry<String, SemanticValue> entry : fluids.propertyValues().entrySet()) {
                if (!entry.getKey().equals("input")) throw gap("固定单槽能力只声明input持久槽");
                if (desired(entry.getValue()).amount > limit) throw gap("目标流体数量超过固定标准仓容量");
            }
        }
        /** 生存供给才核Input目标过滤；创造可精确恢复当前过滤不接收的合法存量。 */
        public void requireSurvival(SemanticValue state) throws IOException {requireSurvival(state,prototype);}
        private void requireSurvival(SemanticValue state,Object meta)throws IOException {
            require(state);
            SemanticValue value = input(state);
            if (digital) GregTechDigitalTankBinding.executable(GregTechMetaProfiles.values(state, profileId));
            if (digital && value != null && amount(state) > 0 && !GregTechDigitalTankBinding.targetAllowed(state, desired(value)))
                throw gap("数字罐目标命名锁拒绝流体供给");
            if (profileId.equals(GregTechHatchProfiles.FLUID_INPUT_ID) && value != null && amount(state) > 0
                && !GregTechHatchBindings.targetFluidAllowed(profiles, type, state,meta, desired(value))) throw gap("输入仓目标配方或过滤拒绝该流体");
        }
        public void preflightConfiguration(ForgeGregTechMachines.Definition definition, SemanticValue state, Object meta) throws IOException {
            if (definition.fluidTank != this) throw gap("流体配置预检不属于固定Definition");
            requireSurvival(state,meta==null?prototype:meta); profiles.preflight(definition, state, meta);
        }
        private FluidStack desired(SemanticValue value) throws IOException {
            byte[] data = GregTechFluidMaterials.data(value);
            SemanticValue spec = GregTechFluidMaterials.decode(new MaterialDemand.Row(GregTechFluidMaterials.ID, 0, 1, data));
            return facts.stack(spec, SemanticFields.integer(value, "amount", -1));
        }
        public int delta(Object meta, SemanticValue state) throws IOException {
            require(state);
            nativeAvailable(meta);
            try {
                int currentCapacity = ((Number) capacity.invoke(meta)).intValue();
                if (currentCapacity != limit || currentCapacity <= 0) throw gap("标准仓现场容量与固定事实不符");
                FluidStack current = (FluidStack) fluid.get(meta);
                if (current != null && (current.amount < 0 || current.amount > limit)) throw gap("标准仓现场持液数量越界");
                if (current != null) facts.value(current);
                SemanticValue target = input(state);
                if (target == null) {
                    if (current != null && current.amount > 0) throw gap("生存空目标保留现场流体");
                    return 0;
                }
                FluidStack wanted = desired(target);
                int held = current == null ? 0 : current.amount;
                if (wanted.amount > limit || held > wanted.amount || current != null && !wanted.isFluidEqual(current))
                    throw gap("标准仓流体、完整tag、容量或正差量不符");
                return wanted.amount - held;
            } catch (ReflectiveOperationException error) { throw new IOException("读取标准仓固定持液槽失败", ForgeGregTechMachines.cause(error)); }
        }
        /** 目标配置已经生效时只读fill(false)；尚未生效的配置由所属action在写边界内先应用。 */
        public void prepare(Object meta, SemanticValue state, long expectedDelta) throws IOException {
            requireSurvival(state,meta);
            int amount = checkedDelta(meta, state, expectedDelta);
            if (amount == 0) return;
            FluidStack incoming = desired(input(state)); incoming.amount = amount;
            try {
                if (((Number) fill.invoke(meta, incoming, false)).intValue() != amount) throw gap("原生标准仓拒绝完整差量");
            } catch (ReflectiveOperationException error) { throw new IOException("原生标准仓填充预检失败", ForgeGregTechMachines.cause(error)); }
        }
        public void write(Object meta, SemanticValue state, long expectedDelta) throws IOException {
            requireSurvival(state,meta);
            int amount = checkedDelta(meta, state, expectedDelta);
            if (amount == 0) return;
            if (digital) {
                // 真实持久槽恢复与吞吐接收分离；void返回量和锁next回调不得冒充付费存量。
                overwrite(meta, input(state));
                if (delta(meta, state) != 0) throw new IOException("数字罐真实持液差量读回不符");
                return;
            }
            FluidStack incoming = desired(input(state)); incoming.amount = amount;
            try {
                // returned与真实持久槽差量共同回证；2B边界不做未检查的INT加法。
                long before=SemanticFields.integer(stored(meta),"amount",0);int accepted=((Number)fill.invoke(meta,incoming,true)).intValue();
                SemanticValue after=stored(meta);long actual=Math.subtractExact((long)SemanticFields.integer(after,"amount",0),before);
                if(accepted!=amount||actual!=amount||!java.util.Objects.equals(input(state),after)||delta(meta,state)!=0)
                    throw new IOException("原生标准仓返回量、raw差量或完整流体tag/目标读回不符");
            } catch (ReflectiveOperationException error) { throw new IOException("原生标准仓填充失败", ForgeGregTechMachines.cause(error)); }
        }
        /** 仅原新机安装路径使用：锁setter可产生零量占位，不能把它当成已有付费存量抵扣或丢tag。 */
        public void applyInstalled(Object meta, SemanticValue state) throws IOException {
            if (!digital) throw gap("仅数字罐使用专属新机存量恢复");
            requireSurvival(state);
            SemanticValue held = stored(meta);
            if (held != null && SemanticFields.integer(held, "amount", -1) != 0) throw gap("数字罐新机已有未归属的非零资源");
            overwrite(meta, input(state));
        }
        SemanticValue stored(Object meta) throws IOException {
            nativeAvailable(meta);
            try {
                if (((Number) capacity.invoke(meta)).intValue() != limit) throw gap("固定单槽真实容量已变化");
                FluidStack held = (FluidStack) fluid.get(meta);
                if (held == null) return null;
                if (held.amount < 0 || held.amount > limit) throw gap("固定单槽实际资源越界");
                return facts.value(held).semantic();
            } catch (ReflectiveOperationException failure) { throw new IOException("读取固定单槽资源失败", ForgeGregTechMachines.cause(failure)); }
        }
        void overwrite(Object meta, SemanticValue value) throws IOException {
            if (!digital || meta == null || meta.getClass() != type) throw gap("数字罐完整槽覆盖的固定身份不符");
            FluidStack wanted = value == null ? null : desired(value);
            if (wanted != null && wanted.amount > limit) throw gap("数字罐完整槽覆盖超真实容量");
            try {
                if (((Number) capacity.invoke(meta)).intValue() != limit) throw gap("数字罐真实容量已变化");
                set.invoke(meta, wanted);
                if (!java.util.Objects.equals(value, stored(meta))) throw new IOException("数字罐完整资源覆盖读回不符");
            } catch (ReflectiveOperationException failure) { throw new IOException("数字罐公开单槽写入失败", ForgeGregTechMachines.cause(failure)); }
        }
        /** 原NBT读取已完成后仅恢复正式资源，不调用fill和锁/void业务回调。 */
        void afterLoad(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue state) throws IOException {
            require(state);
            if (GregTechMetaResources.resource(state,"fluids") != null) overwrite(meta, input(state));
            SemanticValue values = GregTechMetaProfiles.values(state, GregTechDigitalTankProfile.ID);
            GregTechDigitalTankBinding.sync(definition, values, meta);
        }
        /** Input原load已从正式mFluid恢复；创造只读回证，不按当前recipe拒既存持液。 */
        void verifyInputRestored(ForgeGregTechMachines.Definition definition,Object meta,SemanticValue state)throws IOException {
            if(!profileId.equals(GregTechHatchProfiles.FLUID_INPUT_ID)||definition.fluidTank!=this)throw gap("输入仓恢复未持有所属固定Tank");
            require(state);nativeAvailable(meta);
            if(GregTechMetaResources.resource(state,"fluids")!=null&&!java.util.Objects.equals(input(state),stored(meta)))throw new IOException("输入仓原load后完整mFluid读回不符");
        }
        private int checkedDelta(Object meta, SemanticValue state, long expected) throws IOException {
            if (expected < 0 || expected > Integer.MAX_VALUE) throw gap("标准仓差量超出单槽INT边界");
            int amount = delta(meta, state);
            if (amount != expected) throw gap("标准仓差量与共同材料预扣不符");
            return amount;
        }
    }

    static Tank bind(Object prototype, GregTechMetaBindings.Snapshot profiles, GregTechFluidFacts facts, GregTechHatchBindings.InputFacts inputFacts) {
        if(GregTechMultiInputBinding.supported(prototype))return null; // 四槽不能借父单mFluid或单Tank作权威。
        String type = prototype.getClass().getName();
        String profile = GregTechDigitalTankBinding.supported(prototype) ? GregTechDigitalTankProfile.ID : GregTechTieredTankBinding.supported(prototype) ? GregTechTieredTankProfile.ID
            : GregTechHatchBindings.inputPrototype(prototype) ? GregTechHatchProfiles.FLUID_INPUT_ID : type.equals(OUTPUT) ? GregTechHatchProfiles.FLUID_OUTPUT_ID : null;
        if (profile == null) return null;
        try { return new Tank(prototype, profiles, facts,inputFacts); }
        catch (ReflectiveOperationException | IOException unavailable) { return null; }
    }
    public static SemanticValue input(SemanticValue state) { return SemanticFields.get(GregTechMetaResources.resource(state, "fluids"), "input"); }
    public static long amount(SemanticValue state) { return SemanticFields.integer(input(state), "amount", 0); }
    private static Method owned(Class<?> type, String name, String owner, Class<?> returns, Class<?>... parameters) throws ReflectiveOperationException, IOException {
        Method method = type.getMethod(name, parameters);
        if (!owner.equals(method.getDeclaringClass().getName()) || method.getReturnType() != returns) throw gap("原生标准仓方法声明不符：" + name);
        return method;
    }
    private static ForgeBlockContent.HostEncodingGap gap(String reason) { return new ForgeBlockContent.HostEncodingGap(reason); }
}
