package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Collections;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechEnergyModeProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechEnergyModeProfiles.Kind;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 普通Transformer只核空资格；两个旧模式各自只load所属单根，GT++兼容aStoredEU不随配置免费重放。 */
public final class GregTechEnergyModeBindings implements GregTechMetaBindings.Binding {
    public static final String WET="gregtech.api.metatileentity.implementations.MTEWetTransformer";
    public static final String GTPLUS="gtPlusPlus.xmod.gregtech.common.tileentities.storage.MTEEnergyBuffer";
    private static final String ROOT="gregtech.api.metatileentity.",META=ROOT+"MetaTileEntity",COMMON=ROOT+"CommonMetaTileEntity",BASE=ROOT+"BaseMetaTileEntity";
    private static final String TIERED=ROOT+"implementations.MTETieredMachineBlock";
    public static final String TRANSFORMER=ROOT+"implementations.MTETransformer";
    private final Kind kind;
    private final Object prototype;
    private final TransformerSource source;
    private final String sourceProblem;
    public GregTechEnergyModeBindings(Kind kind){this(kind,null);}
    private GregTechEnergyModeBindings(Kind kind,Object prototype){
        this.kind=java.util.Objects.requireNonNull(kind);this.prototype=prototype;
        TransformerSource fixed=null;String problem="普通Transformer尚未固定来源";
        if(prototype!=null&&kind==Kind.TRANSFORMER){
            try{fixed=new TransformerSource(prototype);problem="";}
            catch(ReflectiveOperationException|IOException failure){problem="普通Transformer来源事实不可用："+GregTechAbi.expectedFailure(failure);}
        }
        source=fixed;sourceProblem=problem;
    }
    @Override public boolean requiresConfiguration() { return true; }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype){
        return probe(prototype)?new GregTechEnergyModeBindings(kind,prototype):null;
    }
    private TransformerSource energyFacts()throws IOException{
        if(source==null)throw gap(sourceProblem);source.shape(source.prototype);return source;
    }
    private TransformerSource source(ForgeGregTechMachines.Definition definition)throws IOException{
        if(source==null)throw gap(sourceProblem);source.definition(definition);
        if(definition.profiles.binding(GregTechEnergyModeProfiles.TRANSFORMER_ID)!=this)throw gap("普通Transformer缺少同用途固定binding");return source;
    }
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) {
        return kind == Kind.TRANSFORMER && definition != null && definition.profiles.binding(GregTechEnergyModeProfiles.TRANSFORMER_ID) == this;
    }
    @Override public GregTechConfiguration.Declaration configurationDeclaration() {
        boolean common = kind == Kind.TRANSFORMER;
        return new GregTechConfiguration.Declaration(Collections.singleton(GregTechEnergyModeProfiles.id(kind)),
            common ? java.util.Arrays.asList("facing", "color", "work_allowed") : Collections.emptySet(),
            common, java.util.EnumSet.allOf(GregTechConfiguration.Role.class));
    }
    @Override public void preflightReload(ForgeGregTechMachines.Definition definition, SemanticValue state, net.minecraft.tileentity.TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        String problem = requiredStateProblem(definition, state);
        if (!problem.isEmpty()) throw gap(problem);
        definition.energyStore.require(state);
        if (meta != null) {
            Facts fixed = facts(definition);
            if (role == GregTechConfiguration.Role.EXISTING_LOAD) {
                fixed.verifyRuntime(meta, null, null);
                definition.energyStore.raw(tile);
            } else fixed.preflightCandidate(meta, tile);
        }
    }
    @Override public void verifyReload(ForgeGregTechMachines.Definition definition, SemanticValue state, net.minecraft.tileentity.TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        facts(definition).verifyState(meta, state);
    }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition,SemanticValue state){
        // 必需声明由根对象调用；资格回到本profile在该用途固定的实例。
        String id=GregTechEnergyModeProfiles.id(kind);
        GregTechMetaBindings.Binding binding=definition==null?null:definition.profiles.binding(id);
        if(!(binding instanceof GregTechEnergyModeBindings)||((GregTechEnergyModeBindings)binding).kind!=kind)return "能源模式缺少固定所属binding："+id;
        if(prototype!=null&&binding!=this)return "能源模式缺少同用途固定binding";
        return ((GregTechEnergyModeBindings)binding).required(definition,state);
    }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition,Object meta)throws IOException{
        if(kind!=Kind.TRANSFORMER)return -1;TransformerSource fixed=source(definition);fixed.shape(meta==null?fixed.prototype:meta);return 0;
    }
    @Override public club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction.Access localInventory(
        final ForgeGregTechMachines.Definition definition,SemanticValue state,final net.minecraft.tileentity.TileEntity tile,final Object meta)throws IOException{
        if(kind!=Kind.TRANSFORMER)return null;final TransformerSource fixed=source(definition);
        return fixed.layout.access(()->{source(definition).shape(meta);if(fixed.carrier.present(meta,fixed.id,fixed.metadata,true,"普通Transformer")!=tile)throw gap("普通Transformer零槽载体变化");},"普通Transformer");
    }
    @Override public boolean localFluidSource(ForgeGregTechMachines.Definition definition,String root){return kind!=Kind.TRANSFORMER;}
    @Override public SemanticValue captureResources(ForgeGregTechMachines.Definition definition,NBTTagCompound raw)throws IOException{
        if(kind==Kind.TRANSFORMER){source(definition);GregTechMetaFacts.zeroSteamNoFluid(raw,"普通Transformer");}return SemanticValue.properties();
    }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition,Object meta,SemanticValue values)throws IOException{
        if(kind!=Kind.TRANSFORMER)return values;source(definition).shape(meta);return SemanticValue.properties();
    }
    private static Kind kind(Object prototype){
        if(prototype==null)return null;String name=prototype.getClass().getName();return GregTechHiAmpBinding.TYPE.equals(name)?Kind.HI_AMP:TRANSFORMER.equals(name)?Kind.TRANSFORMER:WET.equals(name)?Kind.WET:GTPLUS.equals(name)?Kind.GTPLUS:null;
    }
    public static boolean supported(Object prototype){return kind(prototype)!=null;}
    @Override public boolean probe(Object prototype){return kind(prototype)==kind;}
    static Publication publish(Object[] registry,int id,Object prototype,String canonical) {
        Kind kind=kind(prototype);if(kind==null)return null;
        try { return new Publication(new NativeFacts(registry,id,prototype,canonical,kind), null); }
        catch(ReflectiveOperationException|IOException failure) {
            GregTechAbi.expectedFailure(failure);
            return new Publication(null, new IOException("能源模式发布事实不可用："+ForgeGregTechMachines.cause(failure),failure));
        }
    }
    static final class Publication {
        final NativeFacts facts; final IOException problem;
        Publication(NativeFacts facts,IOException problem){this.facts=facts;this.problem=problem;}
        Facts withProfiles(GregTechMetaBindings.Snapshot profiles)throws IOException {
            if(facts==null)throw problem;
            facts.shape(facts.prototype);
            return new Facts(facts,profiles);
        }
    }
    private String required(ForgeGregTechMachines.Definition definition,SemanticValue state){
        String id=GregTechEnergyModeProfiles.id(kind);
        try{
            Facts fixed=facts(definition);
            if(kind==Kind.TRANSFORMER){
                source(definition);fixed.shape(prototype);
                if(!definition.profiles.machineConfiguration().available())return "普通Transformer共同机器配置能力不可用";
            }
        }catch(IOException unavailable){return unavailable.getMessage();}
        if(definition.energyStore==null||GregTechMetaProfiles.values(state,id)==null)return "能源模式需要所属单根配置、固定原生布局与EU事实";
        String problem=profile(kind).validate(GregTechMetaProfiles.values(state,id),state);if(!problem.isEmpty())return problem;
        SemanticValue inventory=SemanticFields.get(state,"inventory"),items=SemanticFields.get(inventory,"items");
        if(inventory!=null&&(inventory.type!=SemanticValue.Type.PROPERTIES||SemanticFields.integer(inventory,"slots",-1)!=0||items==null||items.type!=SemanticValue.Type.LIST||!items.list().isEmpty()))return "能源模式只支持原公开零槽及底层全空布局";
        return "";
    }
    private Facts facts(ForgeGregTechMachines.Definition definition)throws IOException{
        if(definition==null||prototype==null||definition.prototype()!=prototype||definition.profiles.binding(GregTechEnergyModeProfiles.id(kind))!=this)throw gap("能源模式缺少同用途固定binding");
        Facts fixed=definition.modeFacts;
        if(fixed==null||fixed.kind!=kind||fixed.nativeFacts.prototype!=prototype||fixed.nativeFacts.id!=definition.id
            ||!fixed.nativeFacts.canonical.equals(definition.nativeCanonical))throw gap("能源模式固定ABI事实不可用");
        return fixed;
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition,NBTTagCompound source,NBTTagCompound physical,int slots)throws IOException{
        if(kind==Kind.TRANSFORMER){TransformerSource fixed=source(definition);fixed.shape(fixed.prototype);if(slots!=0)throw gap("普通Transformer来源须为零槽");
            if(!source.hasKey("Inventory",9))throw gap("普通Transformer来源缺完整Inventory列表");
            GregTechMetaFacts.emptyInventory(source,"普通Transformer来源Inventory不是列表","普通Transformer零槽来源含异常库存");
            GregTechMetaFacts.zeroSteamNoFluid(source,"普通Transformer");return SemanticValue.properties();}
        if(slots!=0)throw gap("能源模式公开库存必须为零槽");Facts facts=facts(definition);facts.sourceInventory(source);
        return values(kind,source);
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition,SemanticValue value,Object meta)throws IOException{
        preflightObservation(definition,value,meta);
    }
    private Facts.Observation preflightObservation(ForgeGregTechMachines.Definition definition,SemanticValue value,Object meta)throws IOException{
        String problem=profile(kind).validate(value);if(!problem.isEmpty())throw gap(problem);
        if(kind==Kind.TRANSFORMER)source(definition);Facts facts=facts(definition);
        Object target=meta==null?definition.prototype():meta;Facts.Observation observed=facts.observe(target);
        if(meta!=null)facts.verifyRuntime(observed,null,null);
        return observed;
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition,SemanticValue value,Object meta)throws IOException{
        Facts.Observation observed=preflightObservation(definition,value,meta);Facts facts=facts(definition);
        // 普通Transformer没有叶配置；共同Host先应用work/facing/color，此处只回证关系。
        if(kind==Kind.TRANSFORMER){
            if(!value.equals(observed.configuration))throw gap("能源模式原save读回不符");
            return;
        }
        Object base=call(facts.nativeFacts.base,meta);long energy=(Long)call(facts.nativeFacts.energy,meta),steam=(Long)call(facts.nativeFacts.steam,meta);boolean work=(Boolean)call(facts.nativeFacts.work,base);
        NBTTagCompound before=observed.saved,own=new NBTTagCompound();String root=GregTechEnergyModeProfiles.sourceField(kind);
        // 先取得即时小配置副本，但load参数只含本owner根；排除aStoredEU，避免原GT++兼容load覆盖已付EU。
        if(before.hasKey(root))own.setTag(root,before.getTag(root).copy());writeOwn(kind,value,own);
        call(facts.nativeFacts.load,meta,own);
        if(base!=call(facts.nativeFacts.base,meta)||call(facts.nativeFacts.meta,base)!=meta||(Long)call(facts.nativeFacts.energy,meta)!=energy||(Long)call(facts.nativeFacts.steam,meta)!=steam
            ||(Boolean)call(facts.nativeFacts.work,base)!=work)throw new IOException("能源模式load改变载体、工作开关或raw能源");
        facts.verifyRuntime(meta,value,work);
        // 余下source/owner/covers/front由原配置INSTALL完整expected和正式状态读回，不以模式数值代替它们。
    }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile,NBTTagCompound tag){
        for(String field:profile.sourceFields())tag.removeTag(field);
        if(kind==Kind.GTPLUS)tag.removeTag("aStoredEU");
    }
    @Override public void write(ForgeGregTechMachines.Definition definition,SemanticValue value,NBTTagCompound tag)throws IOException{
        preflight(definition,value,null);if(kind==Kind.GTPLUS)tag.removeTag("aStoredEU");writeOwn(kind,value,tag);
    }
    private static GregTechMetaProfiles.Profile profile(Kind kind){return kind==Kind.HI_AMP?club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHiAmpProfile.INSTANCE:kind==Kind.TRANSFORMER?GregTechEnergyModeProfiles.TRANSFORMER:kind==Kind.WET?GregTechEnergyModeProfiles.WET:GregTechEnergyModeProfiles.BUFFER;}
    private static SemanticValue values(Kind kind,NBTTagCompound source)throws IOException{
        if(kind==Kind.TRANSFORMER)return SemanticValue.properties();
        String field=GregTechEnergyModeProfiles.sourceField(kind);
        // 原生BOOLEAN也保存为BYTE；先核根类型，避免getter将错类型来源静默归为默认值。
        if(source.hasKey(field)&&!source.hasKey(field,1))throw gap("能源模式来源根必须为BYTE："+field);
        return SemanticValue.properties(SemanticValue.property(GregTechEnergyModeProfiles.valueField(kind),kind==Kind.WET||kind==Kind.HI_AMP?SemanticValue.bool(source.getBoolean("mHalfMode"))
            :SemanticValue.intValue(source.hasKey("aCurrentOutputAmperage")?source.getByte("aCurrentOutputAmperage"):4)));
    }
    private static void writeOwn(Kind kind,SemanticValue value,NBTTagCompound tag){
        if(kind==Kind.TRANSFORMER)return;
        if(kind==Kind.WET)tag.setBoolean("mHalfMode",SemanticFields.flag(value,"half_mode"));else tag.setByte("aCurrentOutputAmperage",(byte)SemanticFields.integer(value,"output_amps",4));
    }
    /** 来源只固定十四个注册成品与零槽；正常电气ABI缺口不会抹掉来源。 */
    private static final class TransformerSource {
        final Object prototype;final Class<?> type;final String canonical;final int id,tier,metadata;
        final GregTechMetaFacts.Registry registry;final GregTechMetaFacts.Carrier carrier;final GregTechMetaFacts.ZeroSlotTiered layout;
        final Method save;
        TransformerSource(Object prototype)throws ReflectiveOperationException,IOException{
            this.prototype=prototype;type=prototype.getClass();canonical=(String)call(method(type,"getMetaName",COMMON,String.class),prototype);
            id=GregTechEnergyModeProfiles.transformerId(canonical);tier=GregTechEnergyModeProfiles.transformerTier(id);
            if(tier<0)throw gap("普通Transformer不属于十四个固定成品");
            Class<?> parent=type;for(String expected:new String[]{TRANSFORMER,TIERED,META,COMMON}){
                if(parent!=Class.forName(expected,false,type.getClassLoader()))throw gap("普通Transformer原父链变化");parent=parent.getSuperclass();}
            registry=GregTechMetaFacts.registry(prototype,TRANSFORMER,id,canonical,"普通Transformer");
            carrier=GregTechMetaFacts.carrier(type);layout=new GregTechMetaFacts.ZeroSlotTiered(prototype);
            metadata=GregTechEnergyModeProfiles.transformerMetadata(tier);
            if(layout.level!=tier||layout.metadata!=metadata)throw gap("普通Transformer注册等级或metadata不符");
            save=method(type,"saveNBTData",TRANSFORMER,void.class,NBTTagCompound.class);shape(prototype);
        }
        void definition(ForgeGregTechMachines.Definition definition)throws IOException{
            registry.published("普通Transformer");
            if(definition==null||definition.prototype()!=prototype||definition.id!=id||definition.pipe||!canonical.equals(definition.nativeCanonical)
                ||!layout.matchesDefinition(definition.baseType,definition.circuitSlot))throw gap("普通Transformer固定用途变化");
        }
        void shape(Object value)throws IOException { shape(value,null); }
        /** 模式与来源在同次观察共享叶save；独立来源校验仍现场保存。 */
        void shape(Object value,NBTTagCompound observed)throws IOException{
            registry.published("普通Transformer");
            if(value==null||value.getClass()!=type||!canonical.equals(call(registry.name,value)))throw gap("普通Transformer精确身份变化");
            layout.shape(value,tier,"普通Transformer");carrier.present(value,id,metadata,true,"普通Transformer");
            NBTTagCompound raw=observed;
            if(raw==null){raw=new NBTTagCompound();call(save,value,raw);}
            if(!raw.func_150296_c().isEmpty())throw gap("普通Transformer叶save不再为空");
        }
    }
    /** 只在机器发布边界固定ABI、原型与电压表；不调用无Base原型的动态port/amp getter。 */
    private static final class NativeFacts {
        final Kind kind;final Class<?> type,baseType;final GregTechMetaFacts.Registry registry;final Object prototype;final int id,tierValue,backingSlots;final String canonical;
        final Method save,load,realInventory,base,meta,work,energy,steam,input,output,inputAmps,outputAmps,name,ownedCapacity;
        final Field tier,voltageField;final long[] voltages;final long lowerVoltage,upperVoltage,capacityValue;
        final Method electric,steamPowered,enetInput,enetOutput,tankCapacity,steamCapacity;
        NativeFacts(Object[] registry,int id,Object prototype,String canonical,Kind kind)throws ReflectiveOperationException,IOException{
            this.kind=kind;this.id=id;this.prototype=prototype;this.canonical=canonical;type=prototype.getClass();backingSlots=kind==Kind.GTPLUS?1:0;
            baseType=Class.forName(BASE,false,type.getClassLoader());
            String[] chain=kind==Kind.TRANSFORMER?new String[]{TRANSFORMER,TIERED,META,COMMON}:kind==Kind.WET?new String[]{WET,TRANSFORMER,TIERED,META,COMMON}:kind==Kind.HI_AMP?new String[]{GregTechHiAmpBinding.TYPE,TRANSFORMER,TIERED,META,COMMON}:new String[]{GTPLUS,TIERED,META,COMMON};Class<?> parent=type;
            for(String expected:chain){if(parent==null||parent!=Class.forName(expected,false,type.getClassLoader()))throw gap("能源模式原生父链变化："+expected);parent=parent.getSuperclass();}
            this.registry=GregTechMetaFacts.energyModeRegistry(prototype,registry,id,canonical);
            tier=type.getField("mTier");if(tier.getDeclaringClass()!=Class.forName(TIERED,false,type.getClassLoader())||tier.getType()!=byte.class||!Modifier.isFinal(tier.getModifiers())||Modifier.isStatic(tier.getModifiers()))throw gap("能源模式tier字段ABI不符");
            tierValue=tier.getByte(prototype);if(tierValue<0||tierValue>13)throw gap("能源模式tier超原范围");
            name=this.registry.name;save=method(type, "saveNBTData", type.getName(), void.class, NBTTagCompound.class);load=method(type, "loadNBTData", type.getName(), void.class, NBTTagCompound.class);
            realInventory=method(type, "getRealInventory", COMMON, ItemStack[].class);

            base=method(type, "getBaseMetaTileEntity", META, Class.forName("gregtech.api.interfaces.tileentity.IGregTechTileEntity",false,type.getClassLoader()));
            meta=method(baseType, "getMetaTileEntity", BASE, Class.forName("gregtech.api.interfaces.metatileentity.IMetaTileEntity",false,type.getClassLoader()));
            work=method(baseType, "isAllowedToWork", BASE, boolean.class);energy=method(type, "getEUVar", META, long.class);steam=method(type, "getSteamVar", META, long.class);
            String voltageOwner=kind==Kind.GTPLUS?GTPLUS:TRANSFORMER;
            input=method(type, "maxEUInput", voltageOwner, long.class);output=method(type, "maxEUOutput", voltageOwner, long.class);
            inputAmps=method(type, "maxAmperesIn", type.getName(), long.class);outputAmps=method(type, "maxAmperesOut", type.getName(), long.class);
            Class<?> values=Class.forName("gregtech.api.enums.GTValues",false,type.getClassLoader());voltageField=values.getField("V");
            if(voltageField.getDeclaringClass()!=values||voltageField.getType()!=long[].class||!Modifier.isStatic(voltageField.getModifiers())||!Modifier.isFinal(voltageField.getModifiers()))throw gap("能源模式公开电压表ABI不符");
            voltages=(long[])voltageField.get(null);if(tierValue+1>=voltages.length)throw gap("能源模式电压表缺少tier索引");
            lowerVoltage=voltages[tierValue];upperVoltage=voltages[tierValue+1];if(lowerVoltage<=0||upperVoltage<=0)throw gap("能源模式电压表存在非正LONG");
            ownedCapacity=method(type, "maxEUStore", type.getName(), long.class);capacityValue=(Long)call(ownedCapacity,prototype);
            long expected=kind==Kind.TRANSFORMER?Math.addExact(Math.max(512L,1L<<(tierValue+2)),Math.multiplyExact(upperVoltage,4L))
                :kind==Kind.WET?Math.addExact(512L,Math.multiplyExact(upperVoltage,128L)):kind==Kind.HI_AMP?Math.multiplyExact(Math.addExact(512L,Math.multiplyExact(upperVoltage,2L)),8L):Math.multiplyExact(lowerVoltage,250000L);
            if(kind==Kind.TRANSFORMER||kind==Kind.HI_AMP){
                // 固定265原V表；tier13的上端为V14，不能按四倍外推。
                long[] original={8L,32L,128L,512L,2048L,8192L,32768L,131072L,524288L,2097152L,8388608L,33554432L,134217728L,536870912L,2147483640L};
                if(lowerVoltage!=original[tierValue]||upperVoltage!=original[tierValue+1])throw gap("普通Transformer原V表变化");
                electric=method(type,"isElectric",META,boolean.class);steamPowered=method(type,"isSteampowered",META,boolean.class);
                enetInput=method(type,"isEnetInput",TRANSFORMER,boolean.class);enetOutput=method(type,"isEnetOutput",TRANSFORMER,boolean.class);
                tankCapacity=method(type,"getCapacity",COMMON,int.class);steamCapacity=method(type,"maxSteamStore",META,long.class);
                method(type,"setItemNBT",COMMON,void.class,NBTTagCompound.class);method(type,"initDefaultModes",COMMON,void.class,NBTTagCompound.class);
            }else{electric=steamPowered=enetInput=enetOutput=tankCapacity=steamCapacity=null;}
            if(capacityValue<=0||capacityValue!=expected)throw gap("能源模式额定容量与原公开tier公式不符");
            read(prototype);
        }
        void published()throws IOException{
            registry.published("能源模式");
            try{if(tier.getByte(prototype)!=tierValue||voltageField.get(null)!=voltages
                ||voltages[tierValue]!=lowerVoltage||voltages[tierValue+1]!=upperVoltage)throw gap("能源模式固定原型或公开电压事实变化");}
            catch(IllegalAccessException failure){throw new IOException("能源模式固定事实读取失败",failure);}
        }
        void shape(Object value)throws IOException{
            published();
            if(kind==Kind.TRANSFORMER||kind==Kind.HI_AMP){
                if(!Boolean.TRUE.equals(call(electric,value))||!Boolean.FALSE.equals(call(steamPowered,value))
                    ||!Boolean.TRUE.equals(call(enetInput,value))||!Boolean.TRUE.equals(call(enetOutput,value))
                    ||!Integer.valueOf(0).equals(call(tankCapacity,value))||!Long.valueOf(0).equals(call(steamCapacity,value))
                    ||!Long.valueOf(0).equals(call(steam,value)))throw gap("普通Transformer电气或零蒸汽无Tank事实变化");
            }
            try{if(value==null||value.getClass()!=type||tier.getByte(value)!=tierValue||!canonical.equals(call(name,value))||!(value instanceof IInventory)||((IInventory)value).getSizeInventory()!=0)throw gap("能源模式原生身份或公开零槽布局变化");}
            catch(IllegalAccessException failure){throw new IOException("能源模式tier读取失败",failure);}
            ItemStack[] backing=(ItemStack[])call(realInventory,value);if(backing==null||backing.length!=backingSlots)throw gap("能源模式底层库存长度与固定事实不符");
            for(ItemStack item:backing)if(item!=null)throw gap("能源模式底层库存存在原物品，公开零槽不能将其当ghost忽略");
            if((Long)call(ownedCapacity,value)!=capacityValue)throw gap("能源模式现场容量偏离固定原型事实");
        }
        void sourceInventory(NBTTagCompound source)throws IOException{
            if(!source.hasKey("Inventory",9))throw gap("能源模式来源缺完整Inventory列表");NBTTagList list=(NBTTagList)source.getTag("Inventory");
            if(list.tagCount()!=0)throw gap("能源模式来源底层库存非空或含额外项，公开零槽无法无损恢复");
        }
        private NBTTagCompound savedShapeChecked(Object value)throws IOException{
            NBTTagCompound tag=new NBTTagCompound();call(save,value,tag);
            if(kind==Kind.TRANSFORMER?!tag.func_150296_c().isEmpty():!tag.func_150296_c().equals(Collections.singleton(GregTechEnergyModeProfiles.sourceField(kind))))throw gap("能源模式原save不再只包含所属单根配置");
            return tag;
        }
        SemanticValue read(Object value)throws IOException {
            shape(value);return configuration(savedShapeChecked(value));
        }
        private SemanticValue configuration(NBTTagCompound saved)throws IOException {
            return kind==Kind.HI_AMP?GregTechHiAmpCodec.sourceValue(saved):values(kind,saved);
        }
        void verifyRuntime(Object value,SemanticValue actual,SemanticValue expected,Boolean expectedWork)throws IOException{
            if(expected!=null&&!expected.equals(actual))throw gap("能源模式原save读回不符");
            Object tile=call(base,value);if(tile==null||tile.getClass()!=baseType||call(meta,tile)!=value)throw gap("能源模式原载体/MTE引用不符");
            boolean allowed=(Boolean)call(work,tile);if(expectedWork!=null&&expectedWork.booleanValue()!=allowed)throw gap("能源模式共同work_allowed读回不符");
            requireElectricalAgreement(value, actual, allowed);
        }
        private void requireElectricalAgreement(Object value, SemanticValue actual, boolean allowed) throws IOException {
            long in, out;
            if (kind == Kind.WET) {
                boolean half = SemanticFields.flag(actual, "half_mode");
                in = allowed ? (half ? 10 : 20) : (half ? 40 : 80);
                out = allowed ? (half ? 32 : 64) : (half ? 8 : 16);
            } else if (kind == Kind.HI_AMP) {
                boolean half = SemanticFields.flag(actual, "half_mode");
                in = allowed ? (half ? 3 : 6) : (half ? 12 : 24);
                out = allowed ? (half ? 8 : 16) : (half ? 2 : 4);
            } else if (kind == Kind.TRANSFORMER) {
                in = allowed ? 2 : 5;
                out = allowed ? 4 : 1;
            } else {
                in = SemanticFields.integer(actual, "output_amps", 4);
                out = in;
            }
            if ((Long)call(input, value) != (kind != Kind.GTPLUS && allowed ? upperVoltage : lowerVoltage)
                || (Long)call(output, value) != (kind != Kind.GTPLUS && !allowed ? upperVoltage : lowerVoltage)
                || (Long)call(inputAmps, value) != in || (Long)call(outputAmps, value) != out)
                throw gap("能源模式/work与原公开电压安培函数不一致");
        }
        void verifyState(Object value,SemanticValue actual,SemanticValue state)throws IOException{
            SemanticValue expected=GregTechMetaProfiles.values(state,GregTechEnergyModeProfiles.id(kind));if(expected==null)throw gap("能源模式目标缺正式所属配置");
            SemanticValue workValue=SemanticFields.get(state,"work_allowed");if(workValue!=null&&workValue.type!=SemanticValue.Type.BOOLEAN)throw gap("能源模式work_allowed必须为BOOLEAN");
            verifyRuntime(value,actual,expected,workValue==null?null:workValue.bits()!=0);
        }
    }
    /** 每个用途只选择自己的来源事实；原生布局和额定值始终沿独立发布事实。 */
    static final class Facts {
        final NativeFacts nativeFacts;
        final Kind kind; final int backingSlots; final long capacityValue;
        final TransformerSource transformerSource; final GregTechHiAmpCodec.SourceFacts hiAmpSource;
        Facts(NativeFacts nativeFacts,GregTechMetaBindings.Snapshot profiles)throws IOException {
            this.nativeFacts=nativeFacts;this.kind=nativeFacts.kind;this.backingSlots=nativeFacts.backingSlots;this.capacityValue=nativeFacts.capacityValue;
            Object[] registry=nativeFacts.registry.table;int id=nativeFacts.id;Object prototype=nativeFacts.prototype;String canonical=nativeFacts.canonical;
            if(kind==Kind.WET||kind==Kind.GTPLUS){
                GregTechMetaBindings.Binding binding=profiles.binding(GregTechEnergyModeProfiles.id(kind));
                if(!(binding instanceof GregTechEnergyModeBindings)||((GregTechEnergyModeBindings)binding).kind!=kind
                    ||((GregTechEnergyModeBindings)binding).prototype!=prototype)throw gap("能源模式来源与所属固定binding不是同用途");
            }
            GregTechMetaBindings.Binding transformer=kind==Kind.TRANSFORMER?profiles.binding(GregTechEnergyModeProfiles.TRANSFORMER_ID):null;
            if(kind==Kind.TRANSFORMER&&!(transformer instanceof GregTechEnergyModeBindings))throw gap("普通Transformer模式缺固定binding");
            transformerSource=transformer==null?null:((GregTechEnergyModeBindings)transformer).energyFacts();
            GregTechMetaBindings.Binding hiAmp=kind==Kind.HI_AMP?profiles.binding(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHiAmpProfile.ID):null;
            if(kind==Kind.HI_AMP&&!(hiAmp instanceof GregTechHiAmpBinding))throw gap("高安培Transformer模式缺固定binding");
            hiAmpSource=hiAmp==null?null:((GregTechHiAmpBinding)hiAmp).energyFacts();
            if(hiAmpSource!=null&&(hiAmpSource.registry.table!=registry||hiAmpSource.registry.id!=id||hiAmpSource.prototype!=prototype||!hiAmpSource.registry.canonical.equals(canonical)))throw gap("高安培Transformer模式与来源不是同用途");
            if(transformerSource!=null&&(transformerSource.prototype!=prototype||transformerSource.id!=id||!transformerSource.canonical.equals(canonical)||transformerSource.registry.table!=registry))throw gap("普通Transformer固定注册事实不一致");
            shape(prototype);
        }
        void published()throws IOException { nativeFacts.published(); }
        /** 只在当前调用栈使用；工具与写入边界前后各自重新观察。 */
        static final class Observation {
            final Object machine;final NBTTagCompound saved;final SemanticValue configuration;
            private Observation(Object machine,NBTTagCompound saved,SemanticValue configuration) {
                this.machine=machine;this.saved=saved;this.configuration=configuration;
            }
        }
        Observation observe(Object value)throws IOException {
            nativeFacts.shape(value);
            NBTTagCompound saved=nativeFacts.savedShapeChecked(value);
            if(transformerSource!=null)transformerSource.shape(value,saved);
            SemanticValue configuration=hiAmpSource==null?nativeFacts.configuration(saved):hiAmpSource.shape(value,saved);
            return new Observation(value,saved,configuration);
        }
        /** 新载体只读固定布局与叶保存；世界存活及raw资源由安装后的Store回证。 */
        void preflightCandidate(Object value, net.minecraft.tileentity.TileEntity tile)throws IOException {
            nativeFacts.shape(value);
            nativeFacts.configuration(nativeFacts.savedShapeChecked(value));
            if (tile == null || tile.getClass() != nativeFacts.baseType || call(nativeFacts.base, value) != tile
                || call(nativeFacts.meta, tile) != value) throw gap("能源模式恢复候选载体/MTE引用不符");
        }
        void shape(Object value)throws IOException { observe(value); }
        void sourceInventory(NBTTagCompound source)throws IOException { nativeFacts.sourceInventory(source); }
        NBTTagCompound saved(Object value)throws IOException { return observe(value).saved; }
        SemanticValue read(Object value)throws IOException { return observe(value).configuration; }
        void verifyRuntime(Observation observed,SemanticValue expected,Boolean expectedWork)throws IOException {
            nativeFacts.verifyRuntime(observed.machine,observed.configuration,expected,expectedWork);
        }
        void verifyRuntime(Object value,SemanticValue expected,Boolean expectedWork)throws IOException { verifyRuntime(observe(value),expected,expectedWork); }
        void verifyState(Observation observed,SemanticValue state)throws IOException {
            nativeFacts.verifyState(observed.machine,observed.configuration,state);
        }
        void verifyState(Object value,SemanticValue state)throws IOException { verifyState(observe(value),state); }
    }
    private static ForgeBlockContent.HostEncodingGap gap(String reason){return new ForgeBlockContent.HostEncodingGap(reason);}
}
