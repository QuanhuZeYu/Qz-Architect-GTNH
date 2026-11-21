package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Objects;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.material.MaterialDemand;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechEnergyMaterials;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechChargingProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.instance.ForgeMaterialSupplies;

/** MIT；固定电池供给与原生 EU/steam 承载事实；资源增量复用原正常 API。 */
public final class GregTechEnergyContent {
    private static final String ITEM = "gregtech:gt.metaitem.01", CHARGE = "GT.ItemCharge",
        ROOT = "gregtech.api.metatileentity.", BASE = ROOT + "BaseMetaTileEntity", META = ROOT + "MetaTileEntity",
        COMMON = ROOT + "CommonMetaTileEntity", BASIC = ROOT + "implementations.MTEBasicMachine",
        BRONZE = BASIC + "Bronze";
    private static final Long[] BATTERY_STATS = {100000L, 32L, 1L, -3L};
    private static boolean installed;
    private GregTechEnergyContent() {}

    public static synchronized void install() {
        if (installed || !GregTechCoverContent.targetVersion()) return;
        ForgeMaterialSupplies.register(GregTechEnergyMaterials.ID, "qz:gregtech", null, new BatterySupply());
        installed = true;
    }
    private static final class BatterySupply implements ForgeMaterialSupplies.Provider {
        final Item item;
        final Method stats, manager, charge, discharge;
        final String unavailable;
        BatterySupply() {
            Item found = (Item) Item.itemRegistry.getObject(ITEM);
            Method s = null, m = null, c = null, d = null;
            String problem = "";
            try {
                if (found == null || !"gregtech.common.items.MetaGeneratedItem01".equals(found.getClass().getName())) throw gap("固定LV锂电池物品缺席");
                Class<?> type = found.getClass();
                s = method(type, "getElectricStats", "gregtech.api.items.MetaGeneratedItem", Long[].class, ItemStack.class);
                Class<?> managerType = Class.forName("ic2.api.item.IElectricItemManager", false, type.getClassLoader());
                m = method(type, "getManager", "gregtech.api.items.MetaBaseItem", managerType, ItemStack.class);
                c = method(type, "getRealCharge", "gregtech.api.items.MetaBaseItem", long.class, ItemStack.class);
                d = method(type, "discharge", "gregtech.api.items.MetaBaseItem", double.class, ItemStack.class, double.class, int.class,
                    boolean.class, boolean.class, boolean.class);
                ItemStack probe = new ItemStack(found, 1, 32518);
                if (!Arrays.equals(BATTERY_STATS, (Long[]) s.invoke(found, probe)) || m.invoke(found, probe) != found)
                    throw gap("LV锂电池参数或自身manager不符");
            } catch (ReflectiveOperationException | IOException | RuntimeException error) { problem = "GT265 EU供给ABI不可用：" + error; }
            item = found; stats = s; manager = m; charge = c; discharge = d; unavailable = problem;
        }
        @Override public String problem(MaterialDemand.Row row) throws IOException {
            GregTechEnergyMaterials.require(row);
            return unavailable.isEmpty() && Item.itemRegistry.getObject(ITEM) != item ? "固定锂电池物品身份已变化" : unavailable;
        }
        @Override public String unit(MaterialDemand.Row row) { return "EU"; }
        @Override public String label(MaterialDemand.Row row) { return "EU"; }
        @Override public boolean creativeAllowed(MaterialDemand.Row row) { return true; }
        @Override public ForgeMaterialSupplies.Conversion quote(MaterialDemand.Row row, ItemStack single, long maximum) throws IOException {
            return convert(row, single, maximum);
        }
        @Override public ForgeMaterialSupplies.Conversion consume(MaterialDemand.Row row, ItemStack single, long maximum) throws IOException {
            return convert(row, single, maximum);
        }
        private long held(ItemStack single) throws IOException, ReflectiveOperationException {
            if (!Arrays.equals(BATTERY_STATS, (Long[]) stats.invoke(item, single)) || manager.invoke(item, single) != item)
                throw gap("固定锂电池参数或manager已变化");
            NBTTagCompound nbt = single.getTagCompound();
            if (nbt != null && nbt.hasKey(CHARGE) && !nbt.hasKey(CHARGE, 4)) throw gap("锂电池电荷不是原生LONG字段");
            long raw = nbt == null ? 0 : nbt.getLong(CHARGE), real = ((Number) charge.invoke(item, single)).longValue();
            if (raw < 0 || raw > 100000 || real != raw) throw gap("锂电池电荷越界或原生读数不符");
            return raw;
        }
        private ForgeMaterialSupplies.Conversion convert(MaterialDemand.Row row, ItemStack single, long maximum) throws IOException {
            String problem = problem(row);
            if (!problem.isEmpty()) throw gap(problem);
            if (single == null || single.stackSize != 1 || single.getItem() != item || single.getItemDamage() != 32518 || maximum <= 0) return null;
            try {
                long before = held(single);
                if (before == 0) return null;
                NBTTagCompound extra = extras(single);
                // 先在LONG域裁到单件有限电荷，再转换为double；不将大maximum提前舍入。
                long requested = Math.min(maximum, before);
                double amount = ((Number) discharge.invoke(item, single, (double) requested, 1, true, true, false)).doubleValue();
                if (!Double.isFinite(amount) || amount <= 0 || amount != Math.rint(amount) || amount > requested
                    || amount > 100000 || (double) (long) amount != amount) throw gap("原生放电返回非精确的有界整数EU");
                long quantity = (long) amount;
                if (single.stackSize != 1 || single.getItem() != item || single.getItemDamage() != 32518
                    || Math.subtractExact(before, held(single)) != quantity || !Objects.equals(extra, extras(single)))
                    throw gap("原生放电不守恒或改变了电荷以外的完整物品资料");
                return new ForgeMaterialSupplies.Conversion(quantity, single);
            } catch (ReflectiveOperationException error) { throw new IOException("GT原生单件放电失败", ForgeGregTechMachines.cause(error)); }
        }
        private static NBTTagCompound extras(ItemStack stack) {
            NBTTagCompound tag = stack.getTagCompound();
            if (tag == null) return null;
            tag = (NBTTagCompound) tag.copy(); tag.removeTag(CHARGE);
            return tag.hasNoTags() ? null : tag;
        }
    }

    /** 已核发电机在初放阶段暂时停机，最终阶段恢复原工作开关；资源门禁仍要求严格等量。 */
    static SemanticValue restorationState(ForgeGregTechMachines.Definition definition, SemanticValue state, int phase) {
        return phase == 0 && definition != null && definition.energyStore != null
            && generator(definition.energyStore.kind)
            ? SemanticFields.with(state, "work_allowed", SemanticValue.bool(false)) : state;
    }

    /** 发电机只声明固定原生容量归属与持液策略；其余能源族保留各自原生合同。 */
    public static final class GeneratorDeclaration {
        public final String capacityOwner;
        public final boolean fluid;
        public GeneratorDeclaration(String capacityOwner,boolean fluid) {
            if(capacityOwner==null||capacityOwner.isEmpty())throw new IllegalArgumentException("发电机缺少容量原生声明者");
            this.capacityOwner=capacityOwner;this.fluid=fluid;
        }
        boolean same(GeneratorDeclaration other) { return other!=null&&fluid==other.fluid&&capacityOwner.equals(other.capacityOwner); }
    }
    /** 当前用途的所属来源资格；原生发布先于此能力选择，接口不承担正常操作事实。 */
    public interface EnergyQualification {
        void verifyPublishedIdentity(Object[] registry,int id,int metadata,Object prototype,String canonical)throws IOException;
        void shape(Object meta)throws IOException;
        void require(SemanticValue state)throws IOException;
        /** expectedState缺席时仅核当前运行关系，存在时同时核目标配置和工作许可。 */
        default void verifyRuntime(Object meta,SemanticValue expectedState)throws IOException {}
    }

    private enum NativeKind { BASIC_EU, BASIC_STEAM, ENERGY_HATCH, DYNAMO_HATCH, ENERGY_MULTI, DYNAMO_MULTI, TRANSFORMER, WET_TRANSFORMER, GTPLUS_BUFFER, HI_AMP_TRANSFORMER, ZERO_SLOT_EU, CHARGING_EU, DIODE_EU, BUCK_EU, NO_FLUID_GENERATOR_EU, FLUID_GENERATOR_EU }
    private static NativeKind kind(String name) {
        if(GregTechEnergyContentBasicEnergyBinding.capacityOwner(name)!=null)
            return GregTechEnergyContentBasicEnergyBinding.steam(name)?NativeKind.BASIC_STEAM:NativeKind.BASIC_EU;
        if(GregTechWorldAcceleratorBinding.TYPE.equals(name)||GregTechMonsterRepellentBinding.TYPE.equals(name)||GregTechMagLevPylonBinding.TYPE.equals(name)
            ||GregTechWirelessChargerBinding.TYPE.equals(name))return NativeKind.ZERO_SLOT_EU;
        if(GregTechChargingBinding.CHARGER.equals(name)||GregTechChargingBinding.TURBO.equals(name)||GregTechChargingBinding.BUFFER.equals(name)||GregTechChargingBinding.batteryHatchType(name))return NativeKind.CHARGING_EU;
        if(GregTechDiodeBinding.TYPE.equals(name))return NativeKind.DIODE_EU;
        if(GregTechBuckBinding.TYPE.equals(name))return NativeKind.BUCK_EU;
        if(GregTechHiAmpBinding.TYPE.equals(name))return NativeKind.HI_AMP_TRANSFORMER;
        if(GregTechEnergyModeBindings.TRANSFORMER.equals(name))return NativeKind.TRANSFORMER;
        if(GregTechEnergyModeBindings.WET.equals(name))return NativeKind.WET_TRANSFORMER;
        if(GregTechEnergyModeBindings.GTPLUS.equals(name))return NativeKind.GTPLUS_BUFFER;
        if(GregTechHatchBindings.ENERGY.equals(name))return NativeKind.ENERGY_HATCH;
        if(GregTechHatchBindings.DYNAMO.equals(name)||GregTechHatchBindings.DYNAMO_BUFFER.equals(name))return NativeKind.DYNAMO_HATCH;
        if(GregTechHatchBindings.ENERGY_MULTI.equals(name))return NativeKind.ENERGY_MULTI;
        return GregTechHatchBindings.DYNAMO_MULTI.equals(name)?NativeKind.DYNAMO_MULTI:null;
    }
    private static boolean generator(NativeKind kind) {
        return kind==NativeKind.NO_FLUID_GENERATOR_EU||kind==NativeKind.FLUID_GENERATOR_EU;
    }
    private static boolean hatch(NativeKind kind) {
        return kind==NativeKind.ENERGY_HATCH||kind==NativeKind.DYNAMO_HATCH||kind==NativeKind.ENERGY_MULTI||kind==NativeKind.DYNAMO_MULTI;
    }
    /** 捕获尚无Definition时只复用原生分类；配置执行消费Store已固定的家族。 */
    static boolean hatchType(String name) { return hatch(kind(name)); }
    /** 单次原生发布的介质与容量事实；所属用途资格仍由PurposeFacts固定。 */
    private static final class MediumFacts {
        final long nominalCapacity, portVoltage, steamCapacity;
        final Method capacity, voltage, energy, steam, powered, steamLimit;

        MediumFacts(
            Class<?> type,
            Object prototype,
            NativeKind kind,
            boolean basic,
            boolean steamPowered,
            GeneratorDeclaration generatorDeclaration) throws ReflectiveOperationException, IOException {
            String capacityOwner = basic
                ? GregTechEnergyContentBasicEnergyBinding.capacityOwner(type.getName())
                : generatorDeclaration != null
                    ? generatorDeclaration.capacityOwner
                    : kind == NativeKind.DIODE_EU
                        ? GregTechDiodeCodec.HULL
                        : type.getName();
            boolean dynamo = kind == NativeKind.DYNAMO_HATCH || kind == NativeKind.DYNAMO_MULTI
                || kind == NativeKind.CHARGING_EU && GregTechChargingBinding.OUTPUT_BATTERY.equals(type.getName());
            String voltageOwner = basic
                ? (steamPowered ? BRONZE : BASIC)
                : kind == NativeKind.CHARGING_EU
                    ? GregTechChargingBinding.batteryHatchType(type.getName()) ? type.getName() : GregTechChargingBinding.BUFFER
                    : kind == NativeKind.DIODE_EU
                        ? GregTechDiodeCodec.HULL
                        : dynamo
                            ? GregTechHatchBindings.DYNAMO
                            : type.getName();
            capacity = method(type, "maxEUStore", capacityOwner, long.class);
            if (kind == NativeKind.DIODE_EU)
                method(type, "maxEUOutput", GregTechDiodeCodec.HULL, long.class);
            // 模式族的port随work/cfg变化，只固定原ABI/V表，由ModeFacts按本次现场关系核验。
            // 发电机输出随work变为0；所属binding核正常ABI，供给只消费容量与raw余额。
            voltage = !modeKind(kind) && !generator(kind)
                ? method(type, dynamo ? "maxEUOutput" : "maxEUInput", voltageOwner, long.class)
                : null;
            energy = method(type, "getEUVar", META, long.class);
            steam = method(type, "getSteamVar", META, long.class);
            powered = method(type, "isSteampowered", steamPowered ? BRONZE : META, boolean.class);
            if ((Boolean) powered.invoke(prototype) != steamPowered)
                throw gap("能源原型介质与固定合同不符");
            steamLimit = basic || kind == NativeKind.TRANSFORMER
                ? method(type, "maxSteamStore", steamPowered ? BRONZE : META, long.class)
                : null;
            steamCapacity = steamLimit == null ? 0 : ((Number) steamLimit.invoke(prototype)).longValue();
            nominalCapacity = ((Number) capacity.invoke(prototype)).longValue();
            portVoltage = voltage == null ? 0 : ((Number) voltage.invoke(prototype)).longValue();
            if (steamPowered
                ? (nominalCapacity != 0 || portVoltage != 0 || steamCapacity <= 0)
                : (nominalCapacity <= 0 || voltage != null && portVoltage <= 0 || steamCapacity != 0))
                throw gap("能源原生容量或端口与固定介质不符");
        }
    }
    /** 原生家族事实只在机器正式发布时构造；供给provider与配置重组不重读原型运行Amperes。 */
    private static final class FamilyFacts {
        final NativeKind kind;
        final GeneratorDeclaration generatorDeclaration;
        final GregTechMetaFacts.Registry registry;
        final Object prototype;
        final int nativeId,metadata,tierValue,slots,backingSlots,prototypeSlots,prototypeBackingSlots,amperage;
        final boolean basic,steamPowered,physicalInventory;
        final String canonical;
        final Class<?> type,baseType;
        final long nominalCapacity,portVoltage,steamCapacity;
        final Method meta,id,capacity,voltage,energy,steam,increase,increaseSteam,decreaseEu,steamLimit,canAccess,name,powered,amperes,base,realInventory;
        final Field tier,inventory,fluid,maxAmperes;
        FamilyFacts(Object[] registry,int nativeId,int metadata,Object prototype,String canonical,NativeKind kind,GeneratorDeclaration generatorDeclaration)throws ReflectiveOperationException,IOException {
            this.generatorDeclaration=generatorDeclaration;
            this.nativeId=nativeId;this.metadata=metadata;this.prototype=prototype;this.canonical=canonical;this.kind=kind;
            type=prototype.getClass();baseType=Class.forName(BASE,false,type.getClassLoader());
            basic=kind==NativeKind.BASIC_EU||kind==NativeKind.BASIC_STEAM;steamPowered=kind==NativeKind.BASIC_STEAM;
            physicalInventory=basic||kind==NativeKind.CHARGING_EU||generator(kind);
            this.registry=GregTechMetaFacts.energyRegistry(prototype,registry,nativeId,canonical);
            tier=field(type,"mTier",ROOT+"implementations.MTETieredMachineBlock",byte.class);
            tierValue=tier.getByte(prototype);name=this.registry.name;
            // tier14只属于精确注册的Buffer和二极管成品，其他非basic家族保持原13级边界。
            boolean buffer=kind==NativeKind.CHARGING_EU&&GregTechChargingBinding.BUFFER.equals(type.getName())
                &&GregTechChargingProfile.buffer(nativeId)&&GregTechChargingProfile.tier(nativeId)==tierValue
                &&canonical.equals(GregTechChargingProfile.machine(nativeId));
            if(tierValue<0||!basic&&tierValue>(buffer||kind==NativeKind.DIODE_EU?14:13))throw gap("能源原生tier或canonical与发布事实不符");
            MediumFacts medium = new MediumFacts(
                type, prototype, kind, basic, steamPowered, generatorDeclaration);
            capacity = medium.capacity;
            voltage = medium.voltage;
            energy = medium.energy;
            steam = medium.steam;
            powered = medium.powered;
            steamLimit = medium.steamLimit;
            steamCapacity = medium.steamCapacity;
            nominalCapacity = medium.nominalCapacity;
            portVoltage = medium.portVoltage;
            meta=method(baseType,"getMetaTileEntity",BASE,nativeClass("gregtech.api.interfaces.metatileentity.IMetaTileEntity",type.getClassLoader()));
            id=method(baseType,"getMetaTileID",BASE,int.class);
            increase=method(baseType,"increaseStoredEnergyUnits",BASE,boolean.class,long.class,boolean.class);
            decreaseEu=kind==NativeKind.BASIC_EU&&GregTechAtmosphericReconditionerBinding.TYPE.equals(type.getName())
                ?method(baseType,"decreaseStoredEU",BASE,boolean.class,long.class,boolean.class):null;
            increaseSteam=steamPowered?method(baseType,"increaseStoredSteam",BASE,boolean.class,long.class,boolean.class):null;
            base=physicalInventory?method(type,"getBaseMetaTileEntity",META,Class.forName("gregtech.api.interfaces.tileentity.IGregTechTileEntity",false,type.getClassLoader())):null;
            realInventory=physicalInventory?method(type,"getRealInventory",COMMON,ItemStack[].class):null;
            if(physicalInventory)GregTechInventoryAbi.size(type,COMMON);
            canAccess=method(baseType,"canAccessData",ROOT+"CommonBaseMetaTileEntity",boolean.class);
            inventory=field(type,"mInventory",COMMON,ItemStack[].class);
            // 直接Tiered的零槽和充电设备没有Tank父层；真实物品库存与能源合同分别核验。
            fluid=!modeKind(kind)&&kind!=NativeKind.ZERO_SLOT_EU&&(kind!=NativeKind.CHARGING_EU||GregTechChargingBinding.batteryHatchType(type.getName()))&&kind!=NativeKind.BUCK_EU?field(type,"mFluid",ROOT+"implementations.MTEBasicTank",net.minecraftforge.fluids.FluidStack.class):null;
            prototypeSlots=physicalInventory?((net.minecraft.inventory.IInventory)prototype).getSizeInventory():0;
            boolean batteryHatch=kind==NativeKind.CHARGING_EU&&GregTechChargingBinding.batteryHatchType(type.getName());
            if(batteryHatch&&(!GregTechChargingProfile.batteryHatch(nativeId)||GregTechChargingProfile.tier(nativeId)!=tierValue||!canonical.equals(GregTechChargingProfile.machine(nativeId))))throw gap("充放电舱能源身份不属于四个固定成品");
            slots=batteryHatch?GregTechChargingProfile.slots(nativeId):prototypeSlots;backingSlots=!modeKind(kind)?slots:kind==NativeKind.GTPLUS_BUFFER?1:0;
            prototypeBackingSlots=batteryHatch?GregTechChargingProfile.prototypeSlots(nativeId):backingSlots;
            ItemStack[] nativeInventory=(ItemStack[])inventory.get(prototype);
            if(kind!=NativeKind.DIODE_EU&&(!(prototype instanceof net.minecraft.inventory.IInventory)||((net.minecraft.inventory.IInventory)prototype).getSizeInventory()!=prototypeSlots
                ||nativeInventory==null||nativeInventory.length!=prototypeBackingSlots))throw gap("EU原型真实库存布局不符");
            if(physicalInventory){
                if(realInventory.invoke(prototype)!=nativeInventory)throw gap("能源原型真实库存身份不符");
            }
            if(kind==NativeKind.ENERGY_MULTI||kind==NativeKind.DYNAMO_MULTI){
                maxAmperes=field(type,"maxAmperes",type.getName(),int.class);
                amperes=method(type,"getAmperes",type.getName(),int.class);amperage=maxAmperes.getInt(prototype);
                if(amperage<=0||((Integer)amperes.invoke(prototype))!=amperage)throw gap("多安培仓原型额定/运行Amperes不一致");
            }else{maxAmperes=null;amperes=null;amperage=0;}
            published();nativeShape(prototype);
        }
        void published()throws IOException,ReflectiveOperationException {
            registry.published("EU");
            if(tier.getByte(prototype)!=tierValue
                ||((Number)capacity.invoke(prototype)).longValue()!=nominalCapacity||voltage!=null&&((Number)voltage.invoke(prototype)).longValue()!=portVoltage
                ||(Boolean)powered.invoke(prototype)!=steamPowered||steamLimit!=null&&((Number)steamLimit.invoke(prototype)).longValue()!=steamCapacity)
                throw gap("EU固定原型、注册引用或额定事实已变化");
            if(amperes!=null&&(maxAmperes.getInt(prototype)!=amperage||((Integer)amperes.invoke(prototype))!=amperage))throw gap("EU固定多安培原型事实已变化");
        }
        void nativeShape(Object machine)throws IOException,ReflectiveOperationException {
            nativeShape(machine,generator(kind)?((Number)energy.invoke(machine)).longValue():0);
        }
        private void nativeShape(Object machine,long rawEnergy)throws IOException,ReflectiveOperationException {
            if(machine==null||machine.getClass()!=type||tier.getByte(machine)!=tierValue||!canonical.equals(name.invoke(machine))
                ||((Number)capacity.invoke(machine)).longValue()!=(generator(kind)?Math.max(rawEnergy,nominalCapacity):nominalCapacity)||voltage!=null&&((Number)voltage.invoke(machine)).longValue()!=portVoltage
                ||(Boolean)powered.invoke(machine)!=steamPowered||steamLimit!=null&&((Number)steamLimit.invoke(machine)).longValue()!=steamCapacity)
                throw gap("能源现场原生类型、tier、容量、端口或介质已变化");
            if(amperes!=null&&(maxAmperes.getInt(machine)!=amperage||((Integer)amperes.invoke(machine))!=amperage))throw gap("多安培仓当前运行Amperes偏离固定原型，不作为免费配置回放");
            if(kind!=NativeKind.DIODE_EU&&(!(machine instanceof net.minecraft.inventory.IInventory)||((net.minecraft.inventory.IInventory)machine).getSizeInventory()!=(machine==prototype?prototypeSlots:slots)))throw gap("EU现场真实库存尺寸变化");
            ItemStack[] stacks=(ItemStack[])inventory.get(machine);
            if(kind!=NativeKind.DIODE_EU&&(stacks==null||stacks.length!=(machine==prototype?prototypeBackingSlots:backingSlots)))throw gap("EU现场真实库存结构变化");
            if(physicalInventory){if(realInventory.invoke(machine)!=stacks)throw gap("能源现场真实库存身份变化");}
            else for(ItemStack stack:stacks)if(stack!=null)throw gap("EU写入保留现场真实物品");
            // 声明持液的发电机由同用途所属来源核验；资源写入仍只归固定流体owner。
            if(!basic&&kind!=NativeKind.FLUID_GENERATOR_EU&&fluid!=null&&fluid.get(machine)!=null)throw gap("EU写入保留现场流体");
            // 本地充能只增加储能；待产出缓存沿原机运行，不参与能源能力判定。
        }
        /** 当前调用内的只读观察；原生写入后重新取得实例、余额与模式关系。 */
        Live live(TileEntity tile,PurposeFacts purpose,SemanticValue modeState,SemanticValue qualificationState)throws IOException,ReflectiveOperationException {
            published();
            if(tile==null||tile.getClass()!=baseType||((Number)id.invoke(tile)).intValue()!=nativeId||!(Boolean)canAccess.invoke(tile)
                ||tile.getWorldObj()==null||tile.getWorldObj().isRemote||tile.getWorldObj().getTileEntity(tile.xCoord,tile.yCoord,tile.zCoord)!=tile
                ||tile.getWorldObj().getBlockMetadata(tile.xCoord,tile.yCoord,tile.zCoord)!=metadata)throw gap("EU当前载体、世界引用或原生id已失效");
            Object machine=meta.invoke(tile);
            if(machine==null||machine.getClass()!=type)throw gap("能源现场原生类型已变化");
            long rawEnergy=((Number)energy.invoke(machine)).longValue(),rawSteam=((Number)steam.invoke(machine)).longValue();
            // 发电机容量取max(raw,额定)，同次以已读余额核对，保持合法overcap不裁剪。
            nativeShape(machine,rawEnergy);
            if(physicalInventory&&base.invoke(machine)!=tile)throw gap("能源现场MTE反向载体引用不符");
            if(!steamPowered&&rawSteam!=0)throw gap("EU写入保留现场蒸汽");
            if(steamPowered&&rawEnergy!=0)throw gap("steam原机保留不属于本介质的raw EU");
            purpose.verifyRuntime(machine,modeState,qualificationState);
            return new Live(machine,rawEnergy,rawSteam);
        }
    }
    private static final class Live {
        final Object machine;final long energy,steam;
        Live(Object machine,long energy,long steam){this.machine=machine;this.energy=energy;this.steam=steam;}
        long amount(boolean steamMedium){return steamMedium?steam:energy;}
    }
    private static boolean modeKind(NativeKind kind) {
        return kind==NativeKind.TRANSFORMER||kind==NativeKind.WET_TRANSFORMER||kind==NativeKind.GTPLUS_BUFFER||kind==NativeKind.HI_AMP_TRANSFORMER;
    }
    /** 发布输入已独立冻结；来源资格只从同一个用途的Snapshot选择。 */
    private static final class PurposeFacts {
        final GregTechEnergyModeBindings.Facts mode;
        final EnergyQualification qualification;
        PurposeFacts(FamilyFacts facts,GregTechEnergyModeBindings.Facts mode,GregTechMetaBindings.Snapshot profiles)throws IOException,ReflectiveOperationException {
            this.mode=mode;NativeKind kind=facts.kind;Object prototype=facts.prototype;Object[] registry=facts.registry.table;
            int nativeId=facts.nativeId,metadata=facts.metadata;String canonical=facts.canonical;
            if(modeKind(kind)!=(mode!=null))throw gap("EU能源模式缺同用途固定事实");
            GeneratorDeclaration declaration=profiles.generatorEnergyDeclaration();
            if(facts.generatorDeclaration==null?declaration!=null:!facts.generatorDeclaration.same(declaration))
                throw gap("发电机能源声明与固定发布用途不符");
            qualification=profiles.energyQualification();
            if((generator(kind)||kind==NativeKind.DIODE_EU||kind==NativeKind.BUCK_EU)&&qualification==null)
                throw gap("能源缺少同用途所属来源资格");
            if(qualification!=null)qualification.verifyPublishedIdentity(registry,nativeId,metadata,prototype,canonical);
            if(mode!=null&&facts.nominalCapacity!=mode.capacityValue)throw gap("EU额定容量与同用途模式事实不符");
            facts.published();facts.nativeShape(prototype);shape(prototype);
        }
        void shape(Object machine)throws IOException,ReflectiveOperationException {
            if(mode!=null)mode.shape(machine);
            if(qualification!=null)qualification.shape(machine);
        }
        void verifyRuntime(Object machine,SemanticValue modeState,SemanticValue qualificationState)throws IOException {
            if(mode!=null){
                GregTechEnergyModeBindings.Facts.Observation observed=mode.observe(machine);
                if(modeState==null)mode.verifyRuntime(observed,null,null);else mode.verifyState(observed,modeState);
            }
            if(qualification!=null){qualification.shape(machine);qualification.verifyRuntime(machine,qualificationState);}
        }
    }
    /** 固定发布输入与用途视图分别持有；首次所属绑定失败仍保留可恢复发布输入。 */
    public static final class Store {
        private final FamilyFacts facts;
        private final PurposeFacts purpose;
        private final NativeKind kind;
        private final String unavailable;
        private Store(FamilyFacts facts,PurposeFacts purpose,NativeKind kind,String unavailable){
            this.facts=facts;this.purpose=purpose;this.kind=kind;this.unavailable=unavailable;
        }
        private void available()throws IOException {if(facts==null||purpose==null||!unavailable.isEmpty())throw gap(unavailable);}
        void requireAvailable()throws IOException { available(); }
        public Store withProfiles(GregTechMetaBindings.Snapshot profiles,GregTechEnergyModeBindings.Facts mode) {
            if(facts==null)return this;
            try {
                facts.published();
                return new Store(facts,new PurposeFacts(facts,mode,profiles),kind,"");
            }catch(ReflectiveOperationException|IOException|RuntimeException failure){
                return new Store(facts,null,kind,"能源新用途固定绑定不可用："+ForgeGregTechMachines.cause(failure));
            }
        }
        public boolean basic(){return kind==NativeKind.BASIC_EU||kind==NativeKind.BASIC_STEAM;}
        public boolean steamPowered(){return kind==NativeKind.BASIC_STEAM;}
        public boolean hatch(){return GregTechEnergyContent.hatch(kind);}
        public boolean localConfiguration(){return hatch()||kind==NativeKind.ZERO_SLOT_EU||kind==NativeKind.CHARGING_EU||kind==NativeKind.DIODE_EU||kind==NativeKind.BUCK_EU||generator(kind);}
        public boolean preservesRawEnergy(){return true;}
        public boolean preservesRawSteam(){return steamPowered();}
        public boolean supports(String contract){return basic()
            ?club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts.BASIC_MACHINE.equals(contract)
            :club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts.META_TILE.equals(contract);}
        public long nominalCapacity(){return facts==null?0:facts.nominalCapacity;}
        public long nominalSteamCapacity(){return facts==null?0:facts.steamCapacity;}
        public void require(SemanticValue state)throws IOException {
            available();
            SemanticValue resources=SemanticFields.get(GregTechMetaResources.normalize(state),"resources");
            long amount=GregTechEnergyMaterials.amountValue(SemanticFields.get(resources,"stored_energy")),storedSteam=steamAmountValue(SemanticFields.get(resources,"stored_steam"));
            if(steamPowered()?amount!=0:storedSteam!=0)throw gap("原型能源介质与目标 raw 资源不符");
            SemanticValue fluids=SemanticFields.get(resources,"fluids");
            if(purpose.qualification!=null)purpose.qualification.require(state);
            if(!basic()&&(facts.generatorDeclaration==null||!facts.generatorDeclaration.fluid)&&fluids!=null&&(fluids.type!=SemanticValue.Type.PROPERTIES||!fluids.propertyValues().isEmpty()))
                throw gap("EU策略不接纳流体资源");
            SemanticValue slots=SemanticFields.get(state,"inventory"),items=SemanticFields.get(slots,"items");
            // 真实库存族只固定完整布局；已有物品由完整expected/读回和库存施工保护，basic持液仍归所属owner。
            if(slots!=null&&(slots.type!=SemanticValue.Type.PROPERTIES
                ||SemanticFields.integer(slots,"slots",-1)!=facts.slots||items==null||items.type!=SemanticValue.Type.LIST
                ||!facts.physicalInventory&&!items.list().isEmpty()))throw gap("能源目标库存布局与固定原型不符");
        }
        public long raw(TileEntity tile)throws IOException {return read(tile,false);}
        public long rawSteam(TileEntity tile)throws IOException {return read(tile,true);}
        private long read(TileEntity tile,boolean steamMedium)throws IOException {
            available();if(steamMedium&&!steamPowered())throw gap("固定原型没有 steam 能源合同");
            try {long value=facts.live(tile,purpose,null,null).amount(steamMedium);
                if(value<0)throw gap("原生 raw 能源余额为负");return value;}
            catch(ReflectiveOperationException failure){throw new IOException("读取固定原生能源事实失败",ForgeGregTechMachines.cause(failure));}
        }
        /** 净化器待机仍耗EU；phase0中间主体不交付可消耗能源，phase1仍从原始目标tag交付正式EU。 */
        void finishIntermediateRestore(TileEntity tile)throws IOException {
            available();if(facts.decreaseEu==null)return;
            try {
                Live before=facts.live(tile,purpose,null,null);
                long held=before.energy;
                if(held<0)throw new IOException("净化器中间恢复raw EU为负");
                if(held>0&&!Boolean.TRUE.equals(facts.decreaseEu.invoke(tile,held,false)))
                    throw new IOException("净化器中间恢复原生EU扣除未受理");
                Live after=facts.live(tile,purpose,null,null);
                if(after.energy!=0||after.steam!=0)
                    throw new IOException("净化器中间恢复原生EU/steam零存量回证不符");
            } catch(ReflectiveOperationException failure) {
                throw new IOException("净化器中间恢复原生EU扣除失败",ForgeGregTechMachines.cause(failure));
            }
        }
        public void verifyRestored(TileEntity tile,SemanticValue state)throws IOException {
            require(state);
            if(GregTechMetaResources.resource(state,"stored_energy")==null&&purpose.mode==null&&purpose.qualification==null)return;
            try {
                Live observed=facts.live(tile,purpose,state,state);
                if(GregTechMetaResources.resource(state,"stored_energy")!=null&&observed.energy!=GregTechEnergyMaterials.amount(state))
                    throw new IOException("EU原生加载后的未裁剪 LONG 余额与目标不符");
            }catch(ReflectiveOperationException failure){throw new IOException("能源配置加载后所属资格失败",ForgeGregTechMachines.cause(failure));}
        }
        public void verifySteamRestored(TileEntity tile,SemanticValue state)throws IOException {
            require(state);
            if(GregTechMetaResources.resource(state,"stored_steam")==null)return;
            if(!steamPowered())throw gap("固定原型没有 steam 能源合同");
            try {
                if(facts.live(tile,purpose,null,null).steam!=steamAmount(state))throw new IOException("steam 原生加载后的未裁剪 LONG 余额与目标不符");
            }catch(ReflectiveOperationException failure){throw new IOException("steam配置加载后资格失败",ForgeGregTechMachines.cause(failure));}
        }
        private static final class Prepared {
            final Object machine;final long held;
            Prepared(Object machine,long held){this.machine=machine;this.held=held;}
        }
        private Prepared preparation(TileEntity tile,SemanticValue state,long delta,boolean steamMedium)throws IOException {
            try {
                require(state);if(steamMedium&&!steamPowered())throw gap("固定原型没有 steam 能源合同");
                Live observed=facts.live(tile,purpose,state,null);
                long held=observed.amount(steamMedium);
                long target=steamMedium?steamAmount(state):GregTechEnergyMaterials.amount(state);
                if(delta<0||held<0||target<held||Math.addExact(held,delta)!=target)throw gap("未裁剪现场能源与目标正差量不符");
                long capacity=steamMedium?facts.steamCapacity:facts.nominalCapacity;
                // 原 increase(false) 只判断写前 raw 是否未满；raw overcap 仍可保存、比较与原样回证。
                if(delta>0&&held>=capacity)throw gap("能源写前 raw 已满或超过额定容量，原增量拒绝且保留现场");
                if(steamMedium)steamMillibuckets(delta);
                return new Prepared(observed.machine,held);
            }catch(ForgeBlockContent.HostEncodingGap unavailable){throw unavailable;}
            catch(ReflectiveOperationException|IOException|RuntimeException failure){throw gap("能源写前资格不可用："+ForgeGregTechMachines.cause(failure));}
        }
        public long prepare(TileEntity tile,SemanticValue state,long expectedDelta)throws IOException{return preparation(tile,state,expectedDelta,false).held;}
        /** expectedDelta 采用原内部 steam 单位；供给必须预扣 steamMillibuckets(expectedDelta) 的精确无 tag 蒸汽。 */
        public long prepareSteam(TileEntity tile,SemanticValue state,long expectedDelta)throws IOException{return preparation(tile,state,expectedDelta,true).held;}
        public long write(TileEntity tile,SemanticValue state,long expectedDelta)throws IOException{return writeNative(tile,state,expectedDelta,false);}
        public long writeSteam(TileEntity tile,SemanticValue state,long expectedDelta)throws IOException{return writeNative(tile,state,expectedDelta,true);}
        /** 原 getter 回证实际增量；bool 不是量。首写后的部分、超量及异常均保 UNKNOWN 与共同预扣。 */
        private long writeNative(TileEntity tile,SemanticValue state,long expectedDelta,boolean steamMedium)throws IOException {
            Prepared before=preparation(tile,state,expectedDelta,steamMedium);if(expectedDelta==0)return 0;
            try {
                boolean accepted=(Boolean)(steamMedium?facts.increaseSteam:facts.increase).invoke(tile,expectedDelta,false);
                Live current=facts.live(tile,purpose,null,null);long after=current.amount(steamMedium);
                if(current.machine!=before.machine)throw new IOException("原生能源调用期间 MTE 实例被替换");
                long actualDelta=Math.subtractExact(after,before.held);
                if(!accepted&&actualDelta==0)return 0;
                long target=steamMedium?steamAmount(state):GregTechEnergyMaterials.amount(state);
                if(!accepted||actualDelta!=expectedDelta||after!=target)throw new IOException("原接纳 bool、未裁剪余额或实际增量与预扣不守恒");
                return actualDelta;
            }catch(ReflectiveOperationException|IOException|RuntimeException failure){
                throw new IOException("原生能源增量已发起，结果未知",ForgeGregTechMachines.cause(failure));
            }
        }
    }
    /** 旧卡缺字段按原生空存量解释；错误类型及负 raw 保留为精确 gap。 */
    public static long steamAmount(SemanticValue state)throws IOException {
        return steamAmountValue(GregTechMetaResources.resource(state,"stored_steam"));
    }
    private static long steamAmountValue(SemanticValue value)throws IOException {
        if(value==null)return 0;
        if(value.type!=SemanticValue.Type.LONG||value.bits()<0)throw gap("steam 资源需要非负 LONG 内部数量");
        return value.bits();
    }
    public static long steamMillibuckets(long units)throws IOException {
        try {if(units<0)throw new ArithmeticException("negative steam units");return Math.multiplyExact(units,2L);}
        catch(ArithmeticException overflow){throw gap("steam 内部数量无法表示为完整二倍 mB 预扣");}
    }
    static Store publish(Object[] registry,int id,int metadata,Object prototype,String canonical,GeneratorDeclaration declaration) {
        NativeKind kind=declaration==null?kind(prototype.getClass().getName()):declaration.fluid?NativeKind.FLUID_GENERATOR_EU:NativeKind.NO_FLUID_GENERATOR_EU;
        if(kind==null)return null;
        try { return new Store(new FamilyFacts(registry,id,metadata,prototype,canonical,kind,declaration),null,kind,"能源用途尚未绑定"); }
        catch(ReflectiveOperationException|IOException|RuntimeException unavailable) {
            return new Store(null,null,kind,"固定能源发布ABI不可用："+ForgeGregTechMachines.cause(unavailable));
        }
    }
    private static ForgeBlockContent.HostEncodingGap gap(String reason) { return new ForgeBlockContent.HostEncodingGap(reason); }
}
