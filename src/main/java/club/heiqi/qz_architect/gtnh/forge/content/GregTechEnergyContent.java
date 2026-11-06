package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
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
                s = owned(type, "getElectricStats", "gregtech.api.items.MetaGeneratedItem", Long[].class, ItemStack.class);
                Class<?> managerType = Class.forName("ic2.api.item.IElectricItemManager", false, type.getClassLoader());
                m = owned(type, "getManager", "gregtech.api.items.MetaBaseItem", managerType, ItemStack.class);
                c = owned(type, "getRealCharge", "gregtech.api.items.MetaBaseItem", long.class, ItemStack.class);
                d = owned(type, "discharge", "gregtech.api.items.MetaBaseItem", double.class, ItemStack.class, double.class, int.class,
                    boolean.class, boolean.class, boolean.class);
                for (Method method : new Method[] {s, m, c, d}) if (!Modifier.isFinal(method.getModifiers())) throw gap("电池方法不再是固定final合同");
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

    private enum NativeKind { BASIC_EU, BASIC_STEAM, ENERGY_HATCH, DYNAMO_HATCH, ENERGY_MULTI, DYNAMO_MULTI, WET_TRANSFORMER, GTPLUS_BUFFER }
    private static NativeKind kind(Object prototype) {
        if(prototype==null)return null;String name=prototype.getClass().getName();
        if(GregTechEnergyContentBasicEnergyBinding.capacityOwner(name)!=null)
            return GregTechEnergyContentBasicEnergyBinding.steam(name)?NativeKind.BASIC_STEAM:NativeKind.BASIC_EU;
        if(GregTechEnergyModeBindings.WET.equals(name))return NativeKind.WET_TRANSFORMER;
        if(GregTechEnergyModeBindings.GTPLUS.equals(name))return NativeKind.GTPLUS_BUFFER;
        if(GregTechHatchBindings.ENERGY.equals(name))return NativeKind.ENERGY_HATCH;
        if(GregTechHatchBindings.DYNAMO.equals(name))return NativeKind.DYNAMO_HATCH;
        if(GregTechHatchBindings.ENERGY_MULTI.equals(name))return NativeKind.ENERGY_MULTI;
        return GregTechHatchBindings.DYNAMO_MULTI.equals(name)?NativeKind.DYNAMO_MULTI:null;
    }
    /** 原生家族事实只在机器正式发布时构造；供给provider与配置重组不重读原型运行Amperes。 */
    private static final class FamilyFacts {
        final NativeKind kind;
        final Object[] registry;
        final Object prototype;
        final int nativeId,metadata,tierValue,slots,backingSlots,amperage,pendingSlots;
        final boolean basic,steamPowered;
        final GregTechEnergyModeBindings.Facts mode;
        final String canonical;
        final Class<?> type,baseType;
        final long nominalCapacity,portVoltage,steamCapacity;
        final Method meta,id,capacity,voltage,energy,steam,increase,increaseSteam,steamLimit,canAccess,name,powered,amperes,base,realInventory;
        final Field registryField,tier,inventory,outputs,fluid,outputFluid,maxAmperes;
        FamilyFacts(Object[] registry,int nativeId,int metadata,Object prototype,String canonical,NativeKind kind,GregTechEnergyModeBindings.Facts mode)throws ReflectiveOperationException,IOException {
            this.registry=registry;this.nativeId=nativeId;this.metadata=metadata;this.prototype=prototype;this.canonical=canonical;this.kind=kind;this.mode=mode;
            if((kind==NativeKind.WET_TRANSFORMER||kind==NativeKind.GTPLUS_BUFFER)!=(mode!=null))throw gap("EU能源模式与固定模式事实未共同发布");
            type=prototype.getClass();baseType=Class.forName(BASE,false,type.getClassLoader());
            basic=kind==NativeKind.BASIC_EU||kind==NativeKind.BASIC_STEAM;steamPowered=kind==NativeKind.BASIC_STEAM;
            if(basic)GregTechEnergyContentBasicEnergyBinding.ancestry(type,steamPowered);
            Class<?> api=Class.forName("gregtech.api.GregTechAPI",false,type.getClassLoader());registryField=api.getField("METATILEENTITIES");
            if(registryField.getDeclaringClass()!=api||!Modifier.isStatic(registryField.getModifiers())||!Modifier.isFinal(registryField.getModifiers())
                ||!registryField.getType().isArray()||!registryField.getType().getComponentType().getName().equals("gregtech.api.interfaces.metatileentity.IMetaTileEntity"))throw gap("EU原生注册表ABI不符");
            tier=field(type,"mTier",ROOT+"implementations.MTETieredMachineBlock",byte.class);
            if(!Modifier.isFinal(tier.getModifiers())||Modifier.isStatic(tier.getModifiers()))throw gap("EU原生tier不是实例final BYTE");
            tierValue=tier.getByte(prototype);name=owned(type,"getMetaName",COMMON,String.class);
            if(tierValue<0||!basic&&tierValue>13||!canonical.equals(name.invoke(prototype)))throw gap("能源原生tier或canonical与发布事实不符");
            String capacityOwner=basic?GregTechEnergyContentBasicEnergyBinding.capacityOwner(type.getName()):type.getName();
            boolean dynamo=kind==NativeKind.DYNAMO_HATCH||kind==NativeKind.DYNAMO_MULTI;
            String voltageOwner=basic?(steamPowered?BRONZE:BASIC):kind==NativeKind.DYNAMO_MULTI?GregTechHatchBindings.DYNAMO:type.getName();
            capacity=owned(type,"maxEUStore",capacityOwner,long.class);
            // 模式族的port随work/cfg变化，只固定原ABI/V表，由ModeFacts按本次现场关系核验。
            voltage=mode==null?owned(type,dynamo?"maxEUOutput":"maxEUInput",voltageOwner,long.class):null;
            energy=owned(type,"getEUVar",META,long.class);steam=owned(type,"getSteamVar",META,long.class);
            owned(type,"setEUVar",META,void.class,long.class);owned(type,"setSteamVar",META,void.class,long.class);
            powered=owned(type,"isSteampowered",steamPowered?BRONZE:META,boolean.class);
            if((Boolean)powered.invoke(prototype)!=steamPowered)throw gap("能源原型介质与固定合同不符");
            steamLimit=basic?owned(type,"maxSteamStore",steamPowered?BRONZE:META,long.class):null;
            steamCapacity=steamLimit==null?0:((Number)steamLimit.invoke(prototype)).longValue();
            nominalCapacity=((Number)capacity.invoke(prototype)).longValue();portVoltage=voltage==null?0:((Number)voltage.invoke(prototype)).longValue();
            if((steamPowered?(nominalCapacity!=0||portVoltage!=0||steamCapacity<=0)
                :(nominalCapacity<=0||voltage!=null&&portVoltage<=0||steamCapacity!=0))
                ||mode!=null&&nominalCapacity!=mode.capacityValue)throw gap("能源原生容量或端口与固定介质不符");
            meta=baseType.getMethod("getMetaTileEntity");
            if(!BASE.equals(meta.getDeclaringClass().getName())||!"gregtech.api.interfaces.metatileentity.IMetaTileEntity".equals(meta.getReturnType().getName()))throw gap("载体MTE读取方法声明不符");
            id=owned(baseType,"getMetaTileID",BASE,int.class);
            increase=owned(baseType,"increaseStoredEnergyUnits",BASE,boolean.class,long.class,boolean.class);
            increaseSteam=steamPowered?owned(baseType,"increaseStoredSteam",BASE,boolean.class,long.class,boolean.class):null;
            owned(baseType,"setStoredEU",BASE,boolean.class,long.class);owned(baseType,"setStoredSteam",BASE,boolean.class,long.class);
            base=basic?owned(type,"getBaseMetaTileEntity",META,Class.forName("gregtech.api.interfaces.tileentity.IGregTechTileEntity",false,type.getClassLoader())):null;
            realInventory=basic?owned(type,"getRealInventory",COMMON,ItemStack[].class):null;
            if(basic){GregTechInventoryAbi.size(type,COMMON);if(!Modifier.isFinal(base.getModifiers()))throw gap("basic载体getter不是原final ABI");}
            canAccess=owned(baseType,"canAccessData",ROOT+"CommonBaseMetaTileEntity",boolean.class);
            if(!Modifier.isFinal(canAccess.getModifiers()))throw gap("EU载体有效性方法不再是原final ABI");
            inventory=field(type,"mInventory",COMMON,ItemStack[].class);
            fluid=mode==null?field(type,"mFluid",ROOT+"implementations.MTEBasicTank",net.minecraftforge.fluids.FluidStack.class):null;
            slots=basic?((net.minecraft.inventory.IInventory)prototype).getSizeInventory():0;backingSlots=mode==null?slots:mode.backingSlots;
            ItemStack[] nativeInventory=(ItemStack[])inventory.get(prototype);
            if(!(prototype instanceof net.minecraft.inventory.IInventory)||((net.minecraft.inventory.IInventory)prototype).getSizeInventory()!=slots
                ||nativeInventory==null||nativeInventory.length!=backingSlots)throw gap("EU原型真实库存布局不符");
            if(basic){
                if(slots<0||realInventory.invoke(prototype)!=nativeInventory)throw gap("basic原型真实库存身份不符");
                outputs=field(type,"mOutputItems",BASIC,ItemStack[].class);
                if(!Modifier.isFinal(outputs.getModifiers())||Modifier.isStatic(outputs.getModifiers()))throw gap("basic待输出数组不是实例final ABI");
                outputFluid=field(type,"mOutputFluid",BASIC,net.minecraftforge.fluids.FluidStack.class);
            }else if(mode!=null){
                outputs=null;outputFluid=null;
            }else{
                String hatch=ROOT+"implementations.MTEHatch",tank=ROOT+"implementations.MTEBasicTank",tiered=ROOT+"implementations.MTETieredMachineBlock";
                String[] ancestry=kind==NativeKind.DYNAMO_MULTI?new String[]{type.getName(),GregTechHatchBindings.DYNAMO,hatch,tank,tiered,META,COMMON}
                    :new String[]{type.getName(),hatch,tank,tiered,META,COMMON};Class<?> parent=type;
                for(String expected:ancestry){if(parent==null||!expected.equals(parent.getName()))throw gap("EU能源仓原父链ABI不符："+expected);parent=parent.getSuperclass();}
                owned(type,"saveNBTData",hatch,void.class,NBTTagCompound.class);owned(type,"loadNBTData",hatch,void.class,NBTTagCompound.class);
                outputs=null;outputFluid=null;
            }
            if(kind==NativeKind.ENERGY_MULTI||kind==NativeKind.DYNAMO_MULTI){
                maxAmperes=field(type,"maxAmperes",type.getName(),int.class);
                if(!Modifier.isFinal(maxAmperes.getModifiers())||Modifier.isStatic(maxAmperes.getModifiers()))throw gap("多安培仓额定maxAmperes字段ABI不符");
                amperes=owned(type,"getAmperes",type.getName(),int.class);amperage=maxAmperes.getInt(prototype);
                if(amperage<=0||((Integer)amperes.invoke(prototype))!=amperage)throw gap("多安培仓原型额定/运行Amperes不一致");
            }else{maxAmperes=null;amperes=null;amperage=0;}
            ItemStack[] pending=outputs==null?null:(ItemStack[])outputs.get(prototype);
            if(basic&&pending==null)throw gap("basic原型待输出结构缺失");
            pendingSlots=pending==null?0:pending.length;
            published();nativeShape(prototype);
        }
        void published()throws IOException,ReflectiveOperationException {
            if(registryField.get(null)!=registry||nativeId<0||nativeId>=registry.length||registry[nativeId]!=prototype
                ||prototype.getClass()!=type||tier.getByte(prototype)!=tierValue||!canonical.equals(name.invoke(prototype))
                ||((Number)capacity.invoke(prototype)).longValue()!=nominalCapacity||voltage!=null&&((Number)voltage.invoke(prototype)).longValue()!=portVoltage
                ||(Boolean)powered.invoke(prototype)!=steamPowered||steamLimit!=null&&((Number)steamLimit.invoke(prototype)).longValue()!=steamCapacity)
                throw gap("EU固定原型、注册引用或额定事实已变化");
            if(mode!=null)mode.published();
            if(amperes!=null&&(maxAmperes.getInt(prototype)!=amperage||((Integer)amperes.invoke(prototype))!=amperage))throw gap("EU固定多安培原型事实已变化");
        }
        void nativeShape(Object machine)throws IOException,ReflectiveOperationException {
            if(machine==null||machine.getClass()!=type||tier.getByte(machine)!=tierValue||!canonical.equals(name.invoke(machine))
                ||((Number)capacity.invoke(machine)).longValue()!=nominalCapacity||voltage!=null&&((Number)voltage.invoke(machine)).longValue()!=portVoltage
                ||(Boolean)powered.invoke(machine)!=steamPowered||steamLimit!=null&&((Number)steamLimit.invoke(machine)).longValue()!=steamCapacity)
                throw gap("能源现场原生类型、tier、容量、端口或介质已变化");
            if(amperes!=null&&(maxAmperes.getInt(machine)!=amperage||((Integer)amperes.invoke(machine))!=amperage))throw gap("多安培仓当前运行Amperes偏离固定原型，不作为免费配置回放");
            if(!(machine instanceof net.minecraft.inventory.IInventory)||((net.minecraft.inventory.IInventory)machine).getSizeInventory()!=slots)throw gap("EU现场真实库存尺寸变化");
            ItemStack[] stacks=(ItemStack[])inventory.get(machine);
            if(stacks==null||stacks.length!=backingSlots)throw gap("EU现场真实库存结构变化");
            if(basic){if(realInventory.invoke(machine)!=stacks)throw gap("basic现场真实库存身份变化");}
            else for(ItemStack stack:stacks)if(stack!=null)throw gap("EU写入保留现场真实物品");
            if(mode!=null)mode.shape(machine);
            if(!basic&&fluid!=null&&fluid.get(machine)!=null)throw gap("EU写入保留现场流体");
            if(basic){
                // 进度与配方功率交原机运行；尚未交付的物品/流体仍是实物资源，由所属owner保护。
                if(outputFluid.get(machine)!=null)throw gap("basic保留待输出流体，交所属资源owner处理");
                ItemStack[] pending=(ItemStack[])outputs.get(machine);if(pending==null||pending.length!=pendingSlots)throw gap("basic待输出结构变化");
                for(ItemStack stack:pending)if(stack!=null)throw gap("basic保留待输出物品，交所属资源owner处理");
            }
        }
        Object live(TileEntity tile)throws IOException,ReflectiveOperationException {
            published();
            if(tile==null||tile.getClass()!=baseType||((Number)id.invoke(tile)).intValue()!=nativeId||!(Boolean)canAccess.invoke(tile)
                ||tile.getWorldObj()==null||tile.getWorldObj().isRemote||tile.getWorldObj().getTileEntity(tile.xCoord,tile.yCoord,tile.zCoord)!=tile
                ||tile.getWorldObj().getBlockMetadata(tile.xCoord,tile.yCoord,tile.zCoord)!=metadata)throw gap("EU当前载体、世界引用或原生id已失效");
            Object machine=meta.invoke(tile);nativeShape(machine);
            if(basic&&base.invoke(machine)!=tile)throw gap("basic现场MTE反向载体引用不符");
            if(!steamPowered&&((Number)steam.invoke(machine)).longValue()!=0)throw gap("EU写入保留现场蒸汽");
            if(steamPowered&&((Number)energy.invoke(machine)).longValue()!=0)throw gap("steam原机保留不属于本介质的raw EU");
            if(mode!=null)mode.verifyRuntime(machine,null,null);
            return machine;
        }
    }
    /** 同用途固定原生策略；背景 profile 与 Provider 变化不替换旧 Store 事实。 */
    public static final class Store {
        private final FamilyFacts facts;
        private final NativeKind kind;
        private final String unavailable;
        private Store(FamilyFacts facts){this.facts=facts;kind=facts.kind;unavailable="";}
        private Store(NativeKind kind,String unavailable){facts=null;this.kind=kind;this.unavailable=unavailable;}
        private void available()throws IOException {if(facts==null)throw gap(unavailable);}
        public boolean basic(){return kind==NativeKind.BASIC_EU||kind==NativeKind.BASIC_STEAM;}
        public boolean steamPowered(){return kind==NativeKind.BASIC_STEAM;}
        public boolean preservesRawEnergy(){return true;}
        public boolean preservesRawSteam(){return steamPowered();}
        public boolean supports(String contract){return basic()
            ?club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts.BASIC_MACHINE.equals(contract)
            :club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts.META_TILE.equals(contract);}
        public long nominalCapacity(){return facts==null?0:facts.nominalCapacity;}
        public long nominalSteamCapacity(){return facts==null?0:facts.steamCapacity;}
        public void require(SemanticValue state)throws IOException {
            available();long amount=GregTechEnergyMaterials.amount(state),storedSteam=steamAmount(state);
            if(steamPowered()?amount!=0:storedSteam!=0)throw gap("原型能源介质与目标 raw 资源不符");
            SemanticValue fluids=GregTechMetaResources.resource(state,"fluids");
            if(!basic()&&fluids!=null&&(fluids.type!=SemanticValue.Type.PROPERTIES||!fluids.propertyValues().isEmpty()))
                throw gap("EU策略不接纳流体资源");
            SemanticValue slots=SemanticFields.get(state,"inventory"),items=SemanticFields.get(slots,"items");
            // basic 只固定完整布局；已有物品及持液由完整 expected/读回与所属资源 owner 计价保护。
            if(slots!=null&&(slots.type!=SemanticValue.Type.PROPERTIES
                ||SemanticFields.integer(slots,"slots",-1)!=facts.slots||items==null||items.type!=SemanticValue.Type.LIST
                ||!basic()&&!items.list().isEmpty()))throw gap("能源目标库存布局与固定原型不符");
        }
        public long raw(TileEntity tile)throws IOException {return read(tile,false);}
        public long rawSteam(TileEntity tile)throws IOException {return read(tile,true);}
        private long read(TileEntity tile,boolean steamMedium)throws IOException {
            available();if(steamMedium&&!steamPowered())throw gap("固定原型没有 steam 能源合同");
            try {long value=((Number)(steamMedium?facts.steam:facts.energy).invoke(facts.live(tile))).longValue();
                if(value<0)throw gap("原生 raw 能源余额为负");return value;}
            catch(ReflectiveOperationException failure){throw new IOException("读取固定原生能源事实失败",ForgeGregTechMachines.cause(failure));}
        }
        public void verifyRestored(TileEntity tile,SemanticValue state)throws IOException {
            require(state);if(GregTechMetaResources.resource(state,"stored_energy")!=null&&raw(tile)!=GregTechEnergyMaterials.amount(state))throw new IOException("EU原生加载后的未裁剪 LONG 余额与目标不符");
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
        SemanticValue value=GregTechMetaResources.resource(state,"stored_steam");if(value==null)return 0;
        if(value.type!=SemanticValue.Type.LONG||value.bits()<0)throw gap("steam 资源需要非负 LONG 内部数量");
        return value.bits();
    }
    public static long steamMillibuckets(long units)throws IOException {
        try {if(units<0)throw new ArithmeticException("negative steam units");return Math.multiplyExact(units,2L);}
        catch(ArithmeticException overflow){throw gap("steam 内部数量无法表示为完整二倍 mB 预扣");}
    }
    public static boolean basicPrototype(Object prototype){return prototype!=null&&GregTechEnergyContentBasicEnergyBinding.capacityOwner(prototype.getClass().getName())!=null;}
    static Store bind(Object[] registry,int id,int metadata,Object prototype,String canonical,GregTechEnergyModeBindings.Facts mode) {
        NativeKind kind=kind(prototype);if(kind==null)return null;
        try{return new Store(new FamilyFacts(registry,id,metadata,prototype,canonical,kind,mode));}
        catch(ReflectiveOperationException|IOException|RuntimeException unavailable){
            // 已知 basic 仍持有明确能力缺口；捕获方可保留 raw 与其它已知语义。
            return kind==NativeKind.BASIC_EU||kind==NativeKind.BASIC_STEAM
                ?new Store(kind,"basic 固定能源 ABI 不可用："+ForgeGregTechMachines.cause(unavailable)):null;
        }
    }
    private static Field field(Class<?> type, String name, String owner, Class<?> result) throws ReflectiveOperationException, IOException {
        Field field = type.getField(name);
        if (!owner.equals(field.getDeclaringClass().getName()) || field.getType() != result) throw gap("能源字段声明不符：" + name);
        return field;
    }
    private static Method owned(Class<?> type, String name, String owner, Class<?> result, Class<?>... parameters) throws ReflectiveOperationException, IOException {
        Method method = type.getMethod(name, parameters);
        if (!owner.equals(method.getDeclaringClass().getName()) || method.getReturnType() != result || Modifier.isStatic(method.getModifiers())) throw gap("能源方法声明不符：" + name);
        return method;
    }
    private static ForgeBlockContent.HostEncodingGap gap(String reason) { return new ForgeBlockContent.HostEncodingGap(reason); }
}
