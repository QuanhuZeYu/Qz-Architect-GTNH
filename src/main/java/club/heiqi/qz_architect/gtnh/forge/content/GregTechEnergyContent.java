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

    private enum NativeKind { BASIC_EU, BASIC_STEAM, ENERGY_HATCH, DYNAMO_HATCH, ENERGY_MULTI, DYNAMO_MULTI, TRANSFORMER, WET_TRANSFORMER, GTPLUS_BUFFER, HI_AMP_TRANSFORMER, ZERO_SLOT_EU, CHARGING_EU, DIODE_EU, BUCK_EU, NO_FLUID_GENERATOR_EU, FLUID_GENERATOR_EU }
    private static NativeKind kind(Object prototype) {
        return prototype==null?null:kind(prototype.getClass().getName());
    }
    private static NativeKind kind(String name) {
        if(GregTechEnergyContentBasicEnergyBinding.capacityOwner(name)!=null)
            return GregTechEnergyContentBasicEnergyBinding.steam(name)?NativeKind.BASIC_STEAM:NativeKind.BASIC_EU;
        if(GregTechWorldAcceleratorBinding.TYPE.equals(name)||GregTechMonsterRepellentBinding.TYPE.equals(name)||GregTechMagLevPylonBinding.TYPE.equals(name))return NativeKind.ZERO_SLOT_EU;
        if(GregTechMagicalAbsorberBinding.TYPE.equals(name)||GregTechNaquadahReactorBinding.TYPE.equals(name))return NativeKind.NO_FLUID_GENERATOR_EU;
        if(GregTechGasTurbineBinding.TYPE.equals(name))return NativeKind.FLUID_GENERATOR_EU;
        if(GregTechChargingBinding.CHARGER.equals(name)||GregTechChargingBinding.TURBO.equals(name)||GregTechChargingBinding.BUFFER.equals(name))return NativeKind.CHARGING_EU;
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
    /** 原生家族事实只在机器正式发布时构造；供给provider与配置重组不重读原型运行Amperes。 */
    private static final class FamilyFacts {
        final NativeKind kind;
        final GregTechMetaFacts.Registry registry;
        final Object prototype;
        final int nativeId,metadata,tierValue,slots,backingSlots,amperage;
        final boolean basic,steamPowered,physicalInventory;
        final GregTechEnergyModeBindings.Facts mode;
        final GregTechDiodeCodec.SourceFacts diode;
        final GregTechBuckCodec.SourceFacts buck;
        final GregTechGasTurbineCodec.SourceFacts gas;
        final String canonical;
        final Class<?> type,baseType;
        final long nominalCapacity,portVoltage,steamCapacity;
        final Method meta,id,capacity,voltage,energy,steam,increase,increaseSteam,decreaseEu,steamLimit,canAccess,name,powered,amperes,base,realInventory;
        final Field tier,inventory,fluid,maxAmperes;
        FamilyFacts(Object[] registry,int nativeId,int metadata,Object prototype,String canonical,NativeKind kind,GregTechEnergyModeBindings.Facts mode,GregTechMetaBindings.Snapshot profiles)throws ReflectiveOperationException,IOException {
            this.nativeId=nativeId;this.metadata=metadata;this.prototype=prototype;this.canonical=canonical;this.kind=kind;this.mode=mode;
            if((kind==NativeKind.TRANSFORMER||kind==NativeKind.WET_TRANSFORMER||kind==NativeKind.GTPLUS_BUFFER||kind==NativeKind.HI_AMP_TRANSFORMER)!=(mode!=null))throw gap("EU能源模式与固定模式事实未共同发布");
            type=prototype.getClass();baseType=Class.forName(BASE,false,type.getClassLoader());
            GregTechMetaBindings.Binding diodeBinding=kind==NativeKind.DIODE_EU?profiles.binding(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDiodeProfile.ID):null;
            if(kind==NativeKind.DIODE_EU&&!(diodeBinding instanceof GregTechDiodeBinding))throw gap("二极管能源缺少同用途所属binding");
            diode=diodeBinding==null?null:((GregTechDiodeBinding)diodeBinding).energyFacts();
            GregTechMetaBindings.Binding buckBinding=kind==NativeKind.BUCK_EU?profiles.binding(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechBuckProfile.ID):null;
            if(kind==NativeKind.BUCK_EU&&!(buckBinding instanceof GregTechBuckBinding))throw gap("Buck能源缺同用途固定binding");
            buck=buckBinding==null?null:((GregTechBuckBinding)buckBinding).energyFacts();
            if(buck!=null&&(buck.prototype!=prototype||buck.registry.table!=registry||buck.registry.id!=nativeId||buck.metadata!=metadata||!buck.registry.canonical.equals(canonical)))throw gap("Buck来源与Store不是同固定注册用途");
            GregTechMetaBindings.Binding gasBinding=kind==NativeKind.FLUID_GENERATOR_EU?profiles.binding(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechGasTurbineProfile.ID):null;
            if(kind==NativeKind.FLUID_GENERATOR_EU&&!(gasBinding instanceof GregTechGasTurbineBinding))throw gap("燃气能源缺同用途固定binding");
            gas=gasBinding==null?null:((GregTechGasTurbineBinding)gasBinding).energyFacts();
            if(kind==NativeKind.FLUID_GENERATOR_EU&&gas==null)throw gap("燃气能源缺固定来源事实");
            if(gas!=null&&(gas.prototype!=prototype||gas.registry.table!=registry||gas.registry.id!=nativeId||gas.metadata!=metadata||!gas.registry.canonical.equals(canonical)))throw gap("燃气来源与Store不是同固定注册用途");
            basic=kind==NativeKind.BASIC_EU||kind==NativeKind.BASIC_STEAM;steamPowered=kind==NativeKind.BASIC_STEAM;
            physicalInventory=basic||kind==NativeKind.CHARGING_EU||generator(kind);
            this.registry=GregTechMetaFacts.energyRegistry(prototype,registry,nativeId,canonical);
            tier=field(type,"mTier",ROOT+"implementations.MTETieredMachineBlock",byte.class);
            tierValue=tier.getByte(prototype);name=this.registry.name;
            // tier14只属于精确注册的Buffer和二极管成品，其他非basic家族保持原13级边界。
            boolean buffer=kind==NativeKind.CHARGING_EU&&GregTechChargingBinding.BUFFER.equals(type.getName())
                &&GregTechChargingProfile.buffer(nativeId)&&GregTechChargingProfile.tier(nativeId)==tierValue
                &&canonical.equals(GregTechChargingProfile.machine(nativeId));
            if(tierValue<0||!basic&&tierValue>(buffer||diode!=null?14:13))throw gap("能源原生tier或canonical与发布事实不符");
            String capacityOwner=basic?GregTechEnergyContentBasicEnergyBinding.capacityOwner(type.getName())
                :(kind==NativeKind.FLUID_GENERATOR_EU||kind==NativeKind.NO_FLUID_GENERATOR_EU&&GregTechNaquadahReactorBinding.TYPE.equals(type.getName()))?ROOT+"implementations.MTEBasicGenerator"
                :diode!=null?GregTechDiodeCodec.HULL:type.getName();
            boolean dynamo=kind==NativeKind.DYNAMO_HATCH||kind==NativeKind.DYNAMO_MULTI;
            String voltageOwner=basic?(steamPowered?BRONZE:BASIC):kind==NativeKind.CHARGING_EU?GregTechChargingBinding.BUFFER:diode!=null?GregTechDiodeCodec.HULL:dynamo?GregTechHatchBindings.DYNAMO:type.getName();
            capacity=method(type,"maxEUStore",capacityOwner,long.class);
            if(diode!=null)method(type,"maxEUOutput",GregTechDiodeCodec.HULL,long.class);
            // 模式族的port随work/cfg变化，只固定原ABI/V表，由ModeFacts按本次现场关系核验。
            // 发电机输出随work变为0；所属binding核正常ABI，供给只消费容量与raw余额。
            voltage=mode==null&&!generator(kind)?method(type,dynamo?"maxEUOutput":"maxEUInput",voltageOwner,long.class):null;
            energy=method(type,"getEUVar",META,long.class);steam=method(type,"getSteamVar",META,long.class);
            powered=method(type,"isSteampowered",steamPowered?BRONZE:META,boolean.class);
            if((Boolean)powered.invoke(prototype)!=steamPowered)throw gap("能源原型介质与固定合同不符");
            steamLimit=basic||kind==NativeKind.TRANSFORMER?method(type,"maxSteamStore",steamPowered?BRONZE:META,long.class):null;
            steamCapacity=steamLimit==null?0:((Number)steamLimit.invoke(prototype)).longValue();
            nominalCapacity=((Number)capacity.invoke(prototype)).longValue();portVoltage=voltage==null?0:((Number)voltage.invoke(prototype)).longValue();
            if((steamPowered?(nominalCapacity!=0||portVoltage!=0||steamCapacity<=0)
                :(nominalCapacity<=0||voltage!=null&&portVoltage<=0||steamCapacity!=0))
                ||mode!=null&&nominalCapacity!=mode.capacityValue)throw gap("能源原生容量或端口与固定介质不符");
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
            fluid=mode==null&&kind!=NativeKind.ZERO_SLOT_EU&&kind!=NativeKind.CHARGING_EU&&kind!=NativeKind.BUCK_EU?field(type,"mFluid",ROOT+"implementations.MTEBasicTank",net.minecraftforge.fluids.FluidStack.class):null;
            slots=physicalInventory?((net.minecraft.inventory.IInventory)prototype).getSizeInventory():0;backingSlots=mode==null?slots:mode.backingSlots;
            ItemStack[] nativeInventory=(ItemStack[])inventory.get(prototype);
            if(diode==null&&(!(prototype instanceof net.minecraft.inventory.IInventory)||((net.minecraft.inventory.IInventory)prototype).getSizeInventory()!=slots
                ||nativeInventory==null||nativeInventory.length!=backingSlots))throw gap("EU原型真实库存布局不符");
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
            if(mode!=null)mode.published();
            if(buck!=null)buck.published();
            if(gas!=null)gas.published();
            if(amperes!=null&&(maxAmperes.getInt(prototype)!=amperage||((Integer)amperes.invoke(prototype))!=amperage))throw gap("EU固定多安培原型事实已变化");
        }
        void nativeShape(Object machine)throws IOException,ReflectiveOperationException {
            if(machine==null||machine.getClass()!=type||tier.getByte(machine)!=tierValue||!canonical.equals(name.invoke(machine))
                ||((Number)capacity.invoke(machine)).longValue()!=expectedCapacity(machine)||voltage!=null&&((Number)voltage.invoke(machine)).longValue()!=portVoltage
                ||(Boolean)powered.invoke(machine)!=steamPowered||steamLimit!=null&&((Number)steamLimit.invoke(machine)).longValue()!=steamCapacity)
                throw gap("能源现场原生类型、tier、容量、端口或介质已变化");
            if(amperes!=null&&(maxAmperes.getInt(machine)!=amperage||((Integer)amperes.invoke(machine))!=amperage))throw gap("多安培仓当前运行Amperes偏离固定原型，不作为免费配置回放");
            if(diode!=null)diode.shape(machine);
            if(buck!=null)buck.shape(machine);
            if(gas!=null)gas.shape(machine);
            if(diode==null&&(!(machine instanceof net.minecraft.inventory.IInventory)||((net.minecraft.inventory.IInventory)machine).getSizeInventory()!=slots))throw gap("EU现场真实库存尺寸变化");
            ItemStack[] stacks=(ItemStack[])inventory.get(machine);
            if(diode==null&&(stacks==null||stacks.length!=backingSlots))throw gap("EU现场真实库存结构变化");
            if(physicalInventory){if(realInventory.invoke(machine)!=stacks)throw gap("能源现场真实库存身份变化");}
            else for(ItemStack stack:stacks)if(stack!=null)throw gap("EU写入保留现场真实物品");
            if(mode!=null)mode.shape(machine);
            // 燃气的持液形状已由同用途所属事实核验；其资源写入仍只归固定流体owner。
            if(!basic&&gas==null&&fluid!=null&&fluid.get(machine)!=null)throw gap("EU写入保留现场流体");
            // 本地充能只增加储能；待产出缓存沿原机运行，不参与能源能力判定。
        }
        private long expectedCapacity(Object machine)throws ReflectiveOperationException {
            // 已核发电机原生maxEUStore取max(raw,额定)，合法超额余额不裁剪、不误判为原型漂移。
            return generator(kind)?Math.max(((Number)energy.invoke(machine)).longValue(),nominalCapacity):nominalCapacity;
        }
        Object live(TileEntity tile)throws IOException,ReflectiveOperationException {
            published();
            if(tile==null||tile.getClass()!=baseType||((Number)id.invoke(tile)).intValue()!=nativeId||!(Boolean)canAccess.invoke(tile)
                ||tile.getWorldObj()==null||tile.getWorldObj().isRemote||tile.getWorldObj().getTileEntity(tile.xCoord,tile.yCoord,tile.zCoord)!=tile
                ||tile.getWorldObj().getBlockMetadata(tile.xCoord,tile.yCoord,tile.zCoord)!=metadata)throw gap("EU当前载体、世界引用或原生id已失效");
            Object machine=meta.invoke(tile);nativeShape(machine);
            if(physicalInventory&&base.invoke(machine)!=tile)throw gap("能源现场MTE反向载体引用不符");
            if(!steamPowered&&((Number)steam.invoke(machine)).longValue()!=0)throw gap("EU写入保留现场蒸汽");
            if(steamPowered&&((Number)energy.invoke(machine)).longValue()!=0)throw gap("steam原机保留不属于本介质的raw EU");
            if(mode!=null)mode.verifyRuntime(machine,null,null);
            if(buck!=null)buck.verifyRuntime(machine,null,null);
            return machine;
        }
    }
    /** 首次来源绑定失败也保留独立发布输入；新用途可沿新Snapshot重新取得所属事实。 */
    private static final class GasBindingSeed {
        final Object[] registry; final int id,metadata; final Object prototype; final String canonical;
        final GregTechEnergyModeBindings.Facts mode;
        GasBindingSeed(Object[] registry,int id,int metadata,Object prototype,String canonical,GregTechEnergyModeBindings.Facts mode) {
            this.registry=registry;this.id=id;this.metadata=metadata;this.prototype=prototype;this.canonical=canonical;this.mode=mode;
        }
        FamilyFacts bind(GregTechMetaBindings.Snapshot profiles)throws ReflectiveOperationException,IOException {
            return new FamilyFacts(registry,id,metadata,prototype,canonical,NativeKind.FLUID_GENERATOR_EU,mode,profiles);
        }
    }
    /** 同用途固定原生策略；新燃气用途重绑所属策略，已受理的 Store 保持原事实。 */
    public static final class Store {
        private final FamilyFacts facts;
        private final NativeKind kind;
        private final String unavailable;
        private final GasBindingSeed gasSeed;
        private Store(FamilyFacts facts,NativeKind kind,String unavailable,GasBindingSeed gasSeed){
            this.facts=facts;this.kind=kind;this.unavailable=unavailable;this.gasSeed=gasSeed;
        }
        private void available()throws IOException {if(facts==null||!unavailable.isEmpty())throw gap(unavailable);}
        /** 燃气新用途沿新Snapshot绑定资源所属事实；先核原发布值，拒绝以原型漂移重定额定容量。 */
        public Store withProfiles(GregTechMetaBindings.Snapshot profiles) {
            if(kind!=NativeKind.FLUID_GENERATOR_EU)return this;
            try {
                if(facts!=null)facts.published();
                return new Store(gasSeed.bind(profiles),kind,"",gasSeed);
            }catch(ReflectiveOperationException|IOException|RuntimeException failure){
                // 新用途保留独立发布输入；当前用途缺口仍由available明确拒绝。
                return new Store(facts,kind,"燃气能源新用途固定绑定不可用："+ForgeGregTechMachines.cause(failure),gasSeed);
            }
        }
        public boolean basic(){return kind==NativeKind.BASIC_EU||kind==NativeKind.BASIC_STEAM;}
        public boolean steamPowered(){return kind==NativeKind.BASIC_STEAM;}
        public boolean hatch(){return GregTechEnergyContent.hatch(kind);}
        public boolean localConfiguration(){return hatch()||kind==NativeKind.TRANSFORMER||kind==NativeKind.WET_TRANSFORMER||kind==NativeKind.GTPLUS_BUFFER||kind==NativeKind.HI_AMP_TRANSFORMER||kind==NativeKind.ZERO_SLOT_EU||kind==NativeKind.CHARGING_EU||kind==NativeKind.DIODE_EU||kind==NativeKind.BUCK_EU||generator(kind);}
        public boolean preservesRawEnergy(){return true;}
        public boolean preservesRawSteam(){return steamPowered();}
        public boolean supports(String contract){return basic()
            ?club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts.BASIC_MACHINE.equals(contract)
            :club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts.META_TILE.equals(contract);}
        public long nominalCapacity(){return facts==null?0:facts.nominalCapacity;}
        public long nominalSteamCapacity(){return facts==null?0:facts.steamCapacity;}
        public void require(SemanticValue state)throws IOException {
            available();
            if(facts.buck!=null){String invalid=club.heiqi.qz_architect.gtnh.content.gregtech.GregTechBuckProfile.INSTANCE.validate(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles.values(state,club.heiqi.qz_architect.gtnh.content.gregtech.GregTechBuckProfile.ID),state);if(!invalid.isEmpty())throw gap(invalid);}
            SemanticValue resources=SemanticFields.get(GregTechMetaResources.normalize(state),"resources");
            long amount=GregTechEnergyMaterials.amountValue(SemanticFields.get(resources,"stored_energy")),storedSteam=steamAmountValue(SemanticFields.get(resources,"stored_steam"));
            if(steamPowered()?amount!=0:storedSteam!=0)throw gap("原型能源介质与目标 raw 资源不符");
            SemanticValue fluids=SemanticFields.get(resources,"fluids");
            if(facts.gas!=null)facts.gas.require(state);
            if(!basic()&&facts.gas==null&&fluids!=null&&(fluids.type!=SemanticValue.Type.PROPERTIES||!fluids.propertyValues().isEmpty()))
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
            try {long value=((Number)(steamMedium?facts.steam:facts.energy).invoke(facts.live(tile))).longValue();
                if(value<0)throw gap("原生 raw 能源余额为负");return value;}
            catch(ReflectiveOperationException failure){throw new IOException("读取固定原生能源事实失败",ForgeGregTechMachines.cause(failure));}
        }
        /** 净化器待机仍耗EU；phase0中间主体不交付可消耗能源，phase1仍从原始目标tag交付正式EU。 */
        void finishIntermediateRestore(TileEntity tile)throws IOException {
            available();if(facts.decreaseEu==null)return;
            try {
                Object machine=facts.live(tile);
                long held=((Number)facts.energy.invoke(machine)).longValue();
                if(held<0)throw new IOException("净化器中间恢复raw EU为负");
                if(held>0&&!Boolean.TRUE.equals(facts.decreaseEu.invoke(tile,held,false)))
                    throw new IOException("净化器中间恢复原生EU扣除未受理");
                Object current=facts.live(tile);
                if(((Number)facts.energy.invoke(current)).longValue()!=0||((Number)facts.steam.invoke(current)).longValue()!=0)
                    throw new IOException("净化器中间恢复原生EU/steam零存量回证不符");
            } catch(ReflectiveOperationException failure) {
                throw new IOException("净化器中间恢复原生EU扣除失败",ForgeGregTechMachines.cause(failure));
            }
        }
        public void verifyRestored(TileEntity tile,SemanticValue state)throws IOException {
            require(state);if(GregTechMetaResources.resource(state,"stored_energy")!=null&&raw(tile)!=GregTechEnergyMaterials.amount(state))throw new IOException("EU原生加载后的未裁剪 LONG 余额与目标不符");
            if(facts.buck!=null)try{facts.buck.verifyState(facts.live(tile),state);}
            catch(ReflectiveOperationException failure){throw new IOException("Buck能源配置加载后资格失败",ForgeGregTechMachines.cause(failure));}
            if(facts.mode!=null)try{facts.mode.verifyState(facts.live(tile),state);}
            catch(ReflectiveOperationException failure){throw new IOException("能源模式加载后原生资格失败",ForgeGregTechMachines.cause(failure));}
        }
        public void verifySteamRestored(TileEntity tile,SemanticValue state)throws IOException {
            require(state);if(GregTechMetaResources.resource(state,"stored_steam")!=null&&rawSteam(tile)!=steamAmount(state))throw new IOException("steam 原生加载后的未裁剪 LONG 余额与目标不符");
        }
        private static final class Prepared {
            final Object machine;final long held;
            Prepared(Object machine,long held){this.machine=machine;this.held=held;}
        }
        private Prepared preparation(TileEntity tile,SemanticValue state,long delta,boolean steamMedium)throws IOException {
            try {
                require(state);if(steamMedium&&!steamPowered())throw gap("固定原型没有 steam 能源合同");
                Object machine=facts.live(tile);if(facts.mode!=null)facts.mode.verifyState(machine,state);
                long held=((Number)(steamMedium?facts.steam:facts.energy).invoke(machine)).longValue();
                long target=steamMedium?steamAmount(state):GregTechEnergyMaterials.amount(state);
                if(delta<0||held<0||target<held||Math.addExact(held,delta)!=target)throw gap("未裁剪现场能源与目标正差量不符");
                long capacity=steamMedium?facts.steamCapacity:facts.nominalCapacity;
                // 原 increase(false) 只判断写前 raw 是否未满；raw overcap 仍可保存、比较与原样回证。
                if(delta>0&&held>=capacity)throw gap("能源写前 raw 已满或超过额定容量，原增量拒绝且保留现场");
                if(steamMedium)steamMillibuckets(delta);
                return new Prepared(machine,held);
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
                Object current=facts.live(tile);long after=((Number)(steamMedium?facts.steam:facts.energy).invoke(current)).longValue();
                if(current!=before.machine)throw new IOException("原生能源调用期间 MTE 实例被替换");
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
    static Store bind(Object[] registry,int id,int metadata,Object prototype,String canonical,GregTechEnergyModeBindings.Facts mode,GregTechMetaBindings.Snapshot profiles) {
        NativeKind kind=kind(prototype);if(kind==null)return null;
        GasBindingSeed gasSeed=kind==NativeKind.FLUID_GENERATOR_EU?new GasBindingSeed(registry,id,metadata,prototype,canonical,mode):null;
        try{return new Store(new FamilyFacts(registry,id,metadata,prototype,canonical,kind,mode,profiles),kind,"",gasSeed);}
        catch(ReflectiveOperationException|IOException|RuntimeException unavailable){
            // 已识别家族保留失败能力；调用方仍按固定家族分派，由Store在执行边界交付具体缺口。
            return new Store(null,kind,"固定能源 ABI 不可用："+ForgeGregTechMachines.cause(unavailable),gasSeed);
        }
    }
    private static ForgeBlockContent.HostEncodingGap gap(String reason) { return new ForgeBlockContent.HostEncodingGap(reason); }
}
