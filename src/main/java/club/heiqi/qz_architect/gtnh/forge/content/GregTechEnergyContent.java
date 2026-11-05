package club.heiqi.qz_architect.gtnh.forge.content;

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

/** MIT；固定LV锂电池供给与有限原生EU承载策略；物品转换只修改Host交付的独立单件副本。 */
public final class GregTechEnergyContent {
    private static final String ITEM = "gregtech:gt.metaitem.01", CHARGE = "GT.ItemCharge",
        ROOT = "gregtech.api.metatileentity.", BASE = ROOT + "BaseMetaTileEntity", META = ROOT + "MetaTileEntity",
        COMMON = ROOT + "CommonMetaTileEntity", BASIC = ROOT + "implementations.MTEBasicMachine",
        MACHINE = BASIC + "WithRecipe", NAME = "basicmachine.macerator.tier.01";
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

    private enum NativeKind { MILL, ENERGY_HATCH, DYNAMO_HATCH, ENERGY_MULTI, DYNAMO_MULTI, WET_TRANSFORMER, GTPLUS_BUFFER }
    private static NativeKind kind(Object prototype,int id) {
        if(prototype==null)return null;String name=prototype.getClass().getName();
        if(id==301&&MACHINE.equals(name))return NativeKind.MILL;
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
        final int nativeId,metadata,tierValue,slots,backingSlots,amperage;
        final GregTechEnergyModeBindings.Facts mode;
        final String canonical;
        final Class<?> type,baseType;
        final long nominalCapacity,portVoltage;
        final Method meta,id,capacity,voltage,energy,steam,increase,canAccess,name,powered,amperes;
        final Field registryField,tier,inventory,progress,maximumProgress,eut,outputs,fluid,outputFluid,maxAmperes;
        FamilyFacts(Object[] registry,int nativeId,int metadata,Object prototype,String canonical,NativeKind kind,GregTechEnergyModeBindings.Facts mode)throws ReflectiveOperationException,IOException {
            this.registry=registry;this.nativeId=nativeId;this.metadata=metadata;this.prototype=prototype;this.canonical=canonical;this.kind=kind;this.mode=mode;
            if((kind==NativeKind.WET_TRANSFORMER||kind==NativeKind.GTPLUS_BUFFER)!=(mode!=null))throw gap("EU能源模式与固定模式事实未共同发布");
            type=prototype.getClass();baseType=Class.forName(BASE,false,type.getClassLoader());
            Class<?> api=Class.forName("gregtech.api.GregTechAPI",false,type.getClassLoader());registryField=api.getField("METATILEENTITIES");
            if(registryField.getDeclaringClass()!=api||!Modifier.isStatic(registryField.getModifiers())||!Modifier.isFinal(registryField.getModifiers())
                ||!registryField.getType().isArray()||!registryField.getType().getComponentType().getName().equals("gregtech.api.interfaces.metatileentity.IMetaTileEntity"))throw gap("EU原生注册表ABI不符");
            tier=field(type,"mTier",ROOT+"implementations.MTETieredMachineBlock",byte.class);
            if(!Modifier.isFinal(tier.getModifiers())||Modifier.isStatic(tier.getModifiers()))throw gap("EU原生tier不是实例final BYTE");
            tierValue=tier.getByte(prototype);name=owned(type,"getMetaName",COMMON,String.class);
            if(tierValue<0||tierValue>13||!canonical.equals(name.invoke(prototype)))throw gap("EU原生tier或canonical与发布事实不符");
            String capacityOwner=kind==NativeKind.MILL?BASIC:type.getName();
            boolean dynamo=kind==NativeKind.DYNAMO_HATCH||kind==NativeKind.DYNAMO_MULTI;
            String voltageOwner=kind==NativeKind.MILL?BASIC:kind==NativeKind.DYNAMO_MULTI?GregTechHatchBindings.DYNAMO:type.getName();
            capacity=owned(type,"maxEUStore",capacityOwner,long.class);
            // 模式族的port随work/cfg变化，只固定原ABI/V表，由ModeFacts按本次现场关系核验。
            voltage=mode==null?owned(type,dynamo?"maxEUOutput":"maxEUInput",voltageOwner,long.class):null;
            energy=owned(type,"getEUVar",META,long.class);steam=owned(type,"getSteamVar",META,long.class);
            owned(type,"setEUVar",META,void.class,long.class);powered=owned(type,"isSteampowered",META,boolean.class);
            if((Boolean)powered.invoke(prototype))throw gap("EU策略不接纳蒸汽驱动原型");
            nominalCapacity=((Number)capacity.invoke(prototype)).longValue();portVoltage=voltage==null?0:((Number)voltage.invoke(prototype)).longValue();
            if(nominalCapacity<=0||voltage!=null&&portVoltage<=0||mode!=null&&nominalCapacity!=mode.capacityValue)throw gap("EU原生容量或端口电压不是正LONG");
            meta=baseType.getMethod("getMetaTileEntity");
            if(!BASE.equals(meta.getDeclaringClass().getName())||!"gregtech.api.interfaces.metatileentity.IMetaTileEntity".equals(meta.getReturnType().getName()))throw gap("载体MTE读取方法声明不符");
            id=owned(baseType,"getMetaTileID",BASE,int.class);
            increase=owned(baseType,"increaseStoredEnergyUnits",BASE,boolean.class,long.class,boolean.class);
            canAccess=owned(baseType,"canAccessData",ROOT+"CommonBaseMetaTileEntity",boolean.class);
            if(!Modifier.isFinal(canAccess.getModifiers()))throw gap("EU载体有效性方法不再是原final ABI");
            inventory=field(type,"mInventory",COMMON,ItemStack[].class);
            fluid=mode==null?field(type,"mFluid",ROOT+"implementations.MTEBasicTank",net.minecraftforge.fluids.FluidStack.class):null;
            slots=kind==NativeKind.MILL?8:0;backingSlots=mode==null?slots:mode.backingSlots;
            ItemStack[] nativeInventory=(ItemStack[])inventory.get(prototype);
            if(!(prototype instanceof net.minecraft.inventory.IInventory)||((net.minecraft.inventory.IInventory)prototype).getSizeInventory()!=slots
                ||nativeInventory==null||nativeInventory.length!=backingSlots)throw gap("EU原型真实库存布局不符");
            if(kind==NativeKind.MILL){
                if(tierValue!=1||!NAME.equals(canonical)||nominalCapacity!=2048||portVoltage!=32)throw gap("能源目标不是固定LV磨粉机");
                progress=field(type,"mProgresstime",BASIC,int.class);maximumProgress=field(type,"mMaxProgresstime",BASIC,int.class);
                eut=field(type,"mEUt",BASIC,int.class);outputs=field(type,"mOutputItems",BASIC,ItemStack[].class);
                outputFluid=field(type,"mOutputFluid",BASIC,net.minecraftforge.fluids.FluidStack.class);
            }else if(mode!=null){
                progress=null;maximumProgress=null;eut=null;outputs=null;outputFluid=null;
            }else{
                String hatch=ROOT+"implementations.MTEHatch",tank=ROOT+"implementations.MTEBasicTank",tiered=ROOT+"implementations.MTETieredMachineBlock";
                String[] ancestry=kind==NativeKind.DYNAMO_MULTI?new String[]{type.getName(),GregTechHatchBindings.DYNAMO,hatch,tank,tiered,META,COMMON}
                    :new String[]{type.getName(),hatch,tank,tiered,META,COMMON};Class<?> parent=type;
                for(String expected:ancestry){if(parent==null||!expected.equals(parent.getName()))throw gap("EU能源仓原父链ABI不符："+expected);parent=parent.getSuperclass();}
                owned(type,"saveNBTData",hatch,void.class,NBTTagCompound.class);owned(type,"loadNBTData",hatch,void.class,NBTTagCompound.class);
                progress=null;maximumProgress=null;eut=null;outputs=null;outputFluid=null;
            }
            if(kind==NativeKind.ENERGY_MULTI||kind==NativeKind.DYNAMO_MULTI){
                maxAmperes=field(type,"maxAmperes",type.getName(),int.class);
                if(!Modifier.isFinal(maxAmperes.getModifiers())||Modifier.isStatic(maxAmperes.getModifiers()))throw gap("多安培仓额定maxAmperes字段ABI不符");
                amperes=owned(type,"getAmperes",type.getName(),int.class);amperage=maxAmperes.getInt(prototype);
                if(amperage<=0||((Integer)amperes.invoke(prototype))!=amperage)throw gap("多安培仓原型额定/运行Amperes不一致");
            }else{maxAmperes=null;amperes=null;amperage=0;}
            published();nativeShape(prototype);
        }
        void published()throws IOException,ReflectiveOperationException {
            if(registryField.get(null)!=registry||nativeId<0||nativeId>=registry.length||registry[nativeId]!=prototype
                ||prototype.getClass()!=type||tier.getByte(prototype)!=tierValue||!canonical.equals(name.invoke(prototype))
                ||((Number)capacity.invoke(prototype)).longValue()!=nominalCapacity||voltage!=null&&((Number)voltage.invoke(prototype)).longValue()!=portVoltage)
                throw gap("EU固定原型、注册引用或额定事实已变化");
            if(mode!=null)mode.published();
            if(amperes!=null&&(maxAmperes.getInt(prototype)!=amperage||((Integer)amperes.invoke(prototype))!=amperage))throw gap("EU固定多安培原型事实已变化");
        }
        void nativeShape(Object machine)throws IOException,ReflectiveOperationException {
            if(machine==null||machine.getClass()!=type||tier.getByte(machine)!=tierValue||!canonical.equals(name.invoke(machine))
                ||((Number)capacity.invoke(machine)).longValue()!=nominalCapacity||voltage!=null&&((Number)voltage.invoke(machine)).longValue()!=portVoltage
                ||(Boolean)powered.invoke(machine))throw gap("EU现场原生类型、tier、容量或端口电压已变化");
            if(amperes!=null&&(maxAmperes.getInt(machine)!=amperage||((Integer)amperes.invoke(machine))!=amperage))throw gap("多安培仓当前运行Amperes偏离固定原型，不作为免费配置回放");
            if(!(machine instanceof net.minecraft.inventory.IInventory)||((net.minecraft.inventory.IInventory)machine).getSizeInventory()!=slots)throw gap("EU现场真实库存尺寸变化");
            ItemStack[] stacks=(ItemStack[])inventory.get(machine);
            if(stacks==null||stacks.length!=backingSlots)throw gap("EU现场真实库存结构变化");
            for(ItemStack stack:stacks)if(stack!=null)throw gap("EU写入保留现场真实物品");
            if(mode!=null)mode.shape(machine);
            if(fluid!=null&&fluid.get(machine)!=null)throw gap("EU写入保留现场流体");
            if(kind==NativeKind.MILL){
                if(progress.getInt(machine)!=0||maximumProgress.getInt(machine)!=0||eut.getInt(machine)!=0||outputFluid.get(machine)!=null)throw gap("EU磨粉机需无进度及待输出流体的空闲状态");
                ItemStack[] pending=(ItemStack[])outputs.get(machine);if(pending==null)throw gap("EU磨粉机待输出结构缺失");
                for(ItemStack stack:pending)if(stack!=null)throw gap("EU磨粉机保留待输出物品");
            }
        }
        Object live(TileEntity tile)throws IOException,ReflectiveOperationException {
            published();
            if(tile==null||tile.getClass()!=baseType||((Number)id.invoke(tile)).intValue()!=nativeId||!(Boolean)canAccess.invoke(tile)
                ||tile.getWorldObj()==null||tile.getWorldObj().isRemote||tile.getWorldObj().getTileEntity(tile.xCoord,tile.yCoord,tile.zCoord)!=tile
                ||tile.getWorldObj().getBlockMetadata(tile.xCoord,tile.yCoord,tile.zCoord)!=metadata)throw gap("EU当前载体、世界引用或原生id已失效");
            Object machine=meta.invoke(tile);nativeShape(machine);
            if(((Number)steam.invoke(machine)).longValue()!=0)throw gap("EU写入保留现场蒸汽");
            if(mode!=null)mode.verifyRuntime(machine,null,null);
            return machine;
        }
    }
    /** 同用途固定原生策略；背景profile与Provider变化不替换旧Store事实。 */
    public static final class Store {
        private final FamilyFacts facts;
        private Store(FamilyFacts facts){this.facts=facts;}
        public boolean preservesRawEnergy(){return facts.kind!=NativeKind.MILL;}
        public boolean supports(String contract){return facts.kind==NativeKind.MILL
            ?club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts.BASIC_MACHINE.equals(contract)
            :club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts.META_TILE.equals(contract);}
        public long nominalCapacity(){return facts.nominalCapacity;}
        public void require(SemanticValue state)throws IOException {
            long amount=GregTechEnergyMaterials.amount(state);
            if(facts.kind==NativeKind.MILL&&amount>facts.nominalCapacity)throw gap("EU目标超过LV磨粉机2048容量");
            SemanticValue storedSteam=GregTechMetaResources.resource(state,"stored_steam"),fluids=GregTechMetaResources.resource(state,"fluids");
            if(storedSteam!=null&&(storedSteam.type!=SemanticValue.Type.LONG||storedSteam.bits()!=0)
                ||fluids!=null&&(fluids.type!=SemanticValue.Type.PROPERTIES||!fluids.propertyValues().isEmpty()))throw gap("EU策略不接纳蒸汽或流体资源");
            SemanticValue slots=SemanticFields.get(state,"inventory"),items=SemanticFields.get(slots,"items");
            // 原LV磨粉机保明确八空槽；仓目标未声明库存时不造零槽，占位由捕获者及live真实布局负责。
            if((slots!=null||facts.kind==NativeKind.MILL)&&(slots==null||slots.type!=SemanticValue.Type.PROPERTIES
                ||SemanticFields.integer(slots,"slots",-1)!=facts.slots||items==null||items.type!=SemanticValue.Type.LIST||!items.list().isEmpty()))throw gap("EU目标库存必须保持本原型的完整空布局");
        }
        public long raw(TileEntity tile)throws IOException {
            try {long value=((Number)facts.energy.invoke(facts.live(tile))).longValue();if(value<0)throw gap("EU原生余额为负");return value;}
            catch(ReflectiveOperationException failure){throw new IOException("读取EU固定原生事实失败",ForgeGregTechMachines.cause(failure));}
        }
        public void verifyRestored(TileEntity tile,SemanticValue state)throws IOException {
            require(state);if(raw(tile)!=GregTechEnergyMaterials.amount(state))throw new IOException("EU原生加载后的未裁剪LONG余额与目标不符");
            if(facts.mode!=null)try{facts.mode.verifyState(facts.live(tile),state);}
            catch(ReflectiveOperationException failure){throw new IOException("能源模式加载后原生资格失败",ForgeGregTechMachines.cause(failure));}
        }
        private static final class Prepared {
            final Object machine;final long held;
            Prepared(Object machine,long held){this.machine=machine;this.held=held;}
        }
        private Prepared preparation(TileEntity tile,SemanticValue state,long delta)throws IOException {
            try {
                require(state);Object machine=facts.live(tile);if(facts.mode!=null)facts.mode.verifyState(machine,state);long held=((Number)facts.energy.invoke(machine)).longValue(),target=GregTechEnergyMaterials.amount(state);
                if(delta<0||held<0||target<held||Math.addExact(held,delta)!=target)throw gap("未裁剪现场EU与目标正差量不符");
                // 已核非mill策略raw含overcap是合法表达；nominalCapacity只是原increase(false)的写前条件。
                if(delta>0&&held>=facts.nominalCapacity)throw gap("EU写前raw已满或超过额定容量，原增量拒绝且保留现场");
                return new Prepared(machine,held);
            }catch(ForgeBlockContent.HostEncodingGap unavailable){throw unavailable;}
            catch(ReflectiveOperationException|IOException|RuntimeException failure){throw gap("EU写前资格不可用："+ForgeGregTechMachines.cause(failure));}
        }
        public long prepare(TileEntity tile,SemanticValue state,long expectedDelta)throws IOException{return preparation(tile,state,expectedDelta).held;}
        /** 返回经原getter核实的实际增量；bool不是量，部分/超量/重入均抛UNKNOWN边界而不猜退款。 */
        public long write(TileEntity tile,SemanticValue state,long expectedDelta)throws IOException {
            Prepared before=preparation(tile,state,expectedDelta);if(expectedDelta==0)return 0;
            try {
                boolean accepted=(Boolean)facts.increase.invoke(tile,expectedDelta,false);
                // 不能用Base.getStoredEU的min(raw,cap)读付费余额；原increase也不裁上限或防溢出。
                Object current=facts.live(tile);long after=((Number)facts.energy.invoke(current)).longValue();
                if(current!=before.machine)throw new IOException("EU原生调用期间MTE实例被替换");
                long actualDelta=Math.subtractExact(after,before.held);
                if(!accepted&&actualDelta==0)return 0;
                if(!accepted||actualDelta!=expectedDelta||after!=GregTechEnergyMaterials.amount(state))throw new IOException("EU原接纳bool/未裁剪余额/实际增量与预扣不守恒");
                return actualDelta;
            }catch(ReflectiveOperationException|IOException|RuntimeException failure){
                // 此区间已经调用原生增量；即便后验是HostEncodingGap，也必须按未知结果保扣。
                throw new IOException("EU增量已发起，原生结果未知",ForgeGregTechMachines.cause(failure));
            }
        }
    }
    static Store bind(Object[] registry,int id,int metadata,Object prototype,String canonical,GregTechEnergyModeBindings.Facts mode) {
        NativeKind kind=kind(prototype,id);if(kind==null)return null;
        try{return new Store(new FamilyFacts(registry,id,metadata,prototype,canonical,kind,mode));}
        catch(ReflectiveOperationException|IOException unavailable){return null;}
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
