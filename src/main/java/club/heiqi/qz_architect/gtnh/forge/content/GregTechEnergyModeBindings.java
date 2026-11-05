package club.heiqi.qz_architect.gtnh.forge.content;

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
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;

/** 两个exact模式各自只load所属单根；GT++兼容aStoredEU绝不随模式或旧source免费重放。 */
public final class GregTechEnergyModeBindings implements GregTechMetaBindings.Binding {
    public static final String WET="gregtech.api.metatileentity.implementations.MTEWetTransformer";
    public static final String GTPLUS="gtPlusPlus.xmod.gregtech.common.tileentities.storage.MTEEnergyBuffer";
    private static final String ROOT="gregtech.api.metatileentity.",META=ROOT+"MetaTileEntity",COMMON=ROOT+"CommonMetaTileEntity",BASE=ROOT+"BaseMetaTileEntity";
    private static final String TIERED=ROOT+"implementations.MTETieredMachineBlock",TRANSFORMER=ROOT+"implementations.MTETransformer";
    private final Kind kind;
    public GregTechEnergyModeBindings(Kind kind){this.kind=java.util.Objects.requireNonNull(kind);}
    private static Kind kind(Object prototype){
        if(prototype==null)return null;String name=prototype.getClass().getName();return WET.equals(name)?Kind.WET:GTPLUS.equals(name)?Kind.GTPLUS:null;
    }
    public static boolean supported(Object prototype){return kind(prototype)!=null;}
    @Override public boolean probe(Object prototype){return kind(prototype)==kind;}
    static Facts bind(Object[] registry,int id,Object prototype,String canonical){
        Kind kind=kind(prototype);if(kind==null)return null;
        try{return new Facts(registry,id,prototype,canonical,kind);}catch(ReflectiveOperationException|IOException unavailable){
            // 只在发布边界记录原ABI拒绝原因，避免错误owner或布局被统一缺口隐藏；现场仍使用固定事实。
            org.apache.logging.log4j.LogManager.getLogger(GregTechEnergyModeBindings.class).warn("能源模式原生事实准入失败："+canonical+" #"+id,unavailable);
            return null;
        }
    }
    public static String requiredProfiles(ForgeGregTechMachines.Definition definition,SemanticValue state){
        Kind kind=kind(definition.prototype());if(kind==null)return "";String id=GregTechEnergyModeProfiles.id(kind);
        if(definition.modeFacts==null||definition.energyStore==null||!definition.profiles.has(id)||GregTechMetaProfiles.values(state,id)==null)return "能源模式需要所属单根配置、固定原生布局与EU事实";
        SemanticValue inventory=SemanticFields.get(state,"inventory"),items=SemanticFields.get(inventory,"items");
        if(inventory!=null&&(inventory.type!=SemanticValue.Type.PROPERTIES||SemanticFields.integer(inventory,"slots",-1)!=0||items==null||items.type!=SemanticValue.Type.LIST||!items.list().isEmpty()))return "能源模式只支持原公开零槽及底层全空布局";
        return "";
    }
    private Facts facts(ForgeGregTechMachines.Definition definition)throws IOException{
        if(definition.modeFacts==null||definition.modeFacts.kind!=kind)throw gap("能源模式固定ABI事实不可用");return definition.modeFacts;
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition,NBTTagCompound source,NBTTagCompound physical,int slots)throws IOException{
        if(slots!=0)throw gap("能源模式公开库存必须为零槽");Facts facts=facts(definition);facts.sourceInventory(source);
        NBTTagCompound owned=new NBTTagCompound();String field=GregTechEnergyModeProfiles.sourceField(kind);
        if(source.hasKey(field))owned.setTag(field,source.getTag(field).copy());
        if(kind==Kind.GTPLUS&&source.hasKey("aStoredEU"))owned.setTag("aStoredEU",source.getTag("aStoredEU").copy());
        String problem=profile(kind).sourceProblem(ForgeSemanticNbt.project(owned));if(!problem.isEmpty())throw gap(problem);
        return values(kind,source);
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition,SemanticValue value,Object meta)throws IOException{
        String problem=profile(kind).validate(value);if(!problem.isEmpty())throw gap(problem);Facts facts=facts(definition);
        Object target=meta==null?definition.prototype():meta;facts.read(target);
        if(meta!=null)facts.verifyRuntime(meta,null,null);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition,SemanticValue value,Object meta)throws IOException{
        preflight(definition,value,meta);Facts facts=facts(definition);
        Object base=call(facts.base,meta);long energy=(Long)call(facts.energy,meta),steam=(Long)call(facts.steam,meta);boolean work=(Boolean)call(facts.work,base);
        NBTTagCompound before=facts.saved(meta),own=new NBTTagCompound();String root=GregTechEnergyModeProfiles.sourceField(kind);
        // 先取得即时小配置副本，但load参数只含本owner根；排除aStoredEU，避免原GT++兼容load覆盖已付EU。
        if(before.hasKey(root))own.setTag(root,before.getTag(root).copy());writeOwn(kind,value,own);
        call(facts.load,meta,own);
        if(base!=call(facts.base,meta)||call(facts.meta,base)!=meta||(Long)call(facts.energy,meta)!=energy||(Long)call(facts.steam,meta)!=steam
            ||(Boolean)call(facts.work,base)!=work)throw new IOException("能源模式load改变载体、工作开关或raw能源");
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
    private static GregTechMetaProfiles.Profile profile(Kind kind){return kind==Kind.WET?GregTechEnergyModeProfiles.WET:GregTechEnergyModeProfiles.BUFFER;}
    private static SemanticValue values(Kind kind,NBTTagCompound source){
        return SemanticValue.properties(SemanticValue.property(GregTechEnergyModeProfiles.valueField(kind),kind==Kind.WET?SemanticValue.bool(source.getBoolean("mHalfMode"))
            :SemanticValue.intValue(source.hasKey("aCurrentOutputAmperage")?source.getByte("aCurrentOutputAmperage"):4)));
    }
    private static void writeOwn(Kind kind,SemanticValue value,NBTTagCompound tag){
        if(kind==Kind.WET)tag.setBoolean("mHalfMode",SemanticFields.flag(value,"half_mode"));else tag.setByte("aCurrentOutputAmperage",(byte)SemanticFields.integer(value,"output_amps",4));
    }
    /** 只在机器发布边界固定ABI、原型与电压表；不调用无Base原型的动态port/amp getter。 */
    static final class Facts {
        final Kind kind;final Class<?> type,baseType;final Object[] registry;final Object prototype;final int id,tierValue,backingSlots;final String canonical;
        final Method save,load,realInventory,base,meta,work,energy,steam,input,output,inputAmps,outputAmps,name,ownedCapacity;
        final Field tier,registryField,voltageField;final long[] voltages;final long lowerVoltage,upperVoltage,capacityValue;
        Facts(Object[] registry,int id,Object prototype,String canonical,Kind kind)throws ReflectiveOperationException,IOException{
            this.kind=kind;this.registry=registry;this.id=id;this.prototype=prototype;this.canonical=canonical;type=prototype.getClass();backingSlots=kind==Kind.WET?0:1;
            baseType=Class.forName(BASE,false,type.getClassLoader());
            String[] chain=kind==Kind.WET?new String[]{WET,TRANSFORMER,TIERED,META,COMMON}:new String[]{GTPLUS,TIERED,META,COMMON};Class<?> parent=type;
            for(String expected:chain){if(parent==null||parent!=Class.forName(expected,false,type.getClassLoader()))throw gap("能源模式原生父链变化："+expected);parent=parent.getSuperclass();}
            Class<?> api=Class.forName("gregtech.api.GregTechAPI",false,type.getClassLoader());registryField=api.getField("METATILEENTITIES");
            if(registryField.getDeclaringClass()!=api||!Modifier.isStatic(registryField.getModifiers())||!Modifier.isFinal(registryField.getModifiers())
                ||!registryField.getType().isArray()||!registryField.getType().getComponentType().getName().equals("gregtech.api.interfaces.metatileentity.IMetaTileEntity"))throw gap("能源模式原生注册表ABI不符");
            tier=type.getField("mTier");if(tier.getDeclaringClass()!=Class.forName(TIERED,false,type.getClassLoader())||tier.getType()!=byte.class||!Modifier.isFinal(tier.getModifiers())||Modifier.isStatic(tier.getModifiers()))throw gap("能源模式tier字段ABI不符");
            tierValue=tier.getByte(prototype);if(tierValue<0||tierValue>13)throw gap("能源模式tier超原范围");
            name=owned(type,"getMetaName",COMMON,String.class);save=owned(type,"saveNBTData",type.getName(),void.class,NBTTagCompound.class);load=owned(type,"loadNBTData",type.getName(),void.class,NBTTagCompound.class);
            realInventory=owned(type,"getRealInventory",COMMON,ItemStack[].class);
            GregTechInventoryAbi.size(type,kind==Kind.GTPLUS?GTPLUS:COMMON);
            if(kind==Kind.GTPLUS){GregTechInventoryAbi.get(type,GTPLUS);GregTechInventoryAbi.set(type,GTPLUS);}
            base=owned(type,"getBaseMetaTileEntity",META,Class.forName("gregtech.api.interfaces.tileentity.IGregTechTileEntity",false,type.getClassLoader()));
            meta=owned(baseType,"getMetaTileEntity",BASE,Class.forName("gregtech.api.interfaces.metatileentity.IMetaTileEntity",false,type.getClassLoader()));
            work=owned(baseType,"isAllowedToWork",BASE,boolean.class);energy=owned(type,"getEUVar",META,long.class);steam=owned(type,"getSteamVar",META,long.class);
            String voltageOwner=kind==Kind.WET?TRANSFORMER:GTPLUS;
            input=owned(type,"maxEUInput",voltageOwner,long.class);output=owned(type,"maxEUOutput",voltageOwner,long.class);
            inputAmps=owned(type,"maxAmperesIn",type.getName(),long.class);outputAmps=owned(type,"maxAmperesOut",type.getName(),long.class);
            Class<?> values=Class.forName("gregtech.api.enums.GTValues",false,type.getClassLoader());voltageField=values.getField("V");
            if(voltageField.getDeclaringClass()!=values||voltageField.getType()!=long[].class||!Modifier.isStatic(voltageField.getModifiers())||!Modifier.isFinal(voltageField.getModifiers()))throw gap("能源模式公开电压表ABI不符");
            voltages=(long[])voltageField.get(null);if(tierValue+1>=voltages.length)throw gap("能源模式电压表缺少tier索引");
            lowerVoltage=voltages[tierValue];upperVoltage=voltages[tierValue+1];if(lowerVoltage<=0||upperVoltage<=0)throw gap("能源模式电压表存在非正LONG");
            ownedCapacity=owned(type,"maxEUStore",type.getName(),long.class);capacityValue=(Long)call(ownedCapacity,prototype);
            long expected=kind==Kind.WET?Math.addExact(512L,Math.multiplyExact(upperVoltage,128L)):Math.multiplyExact(lowerVoltage,250000L);
            if(capacityValue<=0||capacityValue!=expected)throw gap("能源模式额定容量与原公开tier公式不符");
            shape(prototype);read(prototype);
        }
        void published()throws IOException{
            try{if(registryField.get(null)!=registry||id<0||id>=registry.length||registry[id]!=prototype||prototype.getClass()!=type
                ||tier.getByte(prototype)!=tierValue||!canonical.equals(call(name,prototype))||voltageField.get(null)!=voltages
                ||voltages[tierValue]!=lowerVoltage||voltages[tierValue+1]!=upperVoltage)throw gap("能源模式固定原型或公开电压事实变化");}
            catch(IllegalAccessException failure){throw new IOException("能源模式固定事实读取失败",failure);}
        }
        void shape(Object value)throws IOException{
            published();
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
        NBTTagCompound saved(Object value)throws IOException{
            shape(value);NBTTagCompound tag=new NBTTagCompound();call(save,value,tag);
            if(!tag.func_150296_c().equals(Collections.singleton(GregTechEnergyModeProfiles.sourceField(kind))))throw gap("能源模式原save不再只包含所属单根配置");
            String problem=profile(kind).sourceProblem(ForgeSemanticNbt.project(tag));if(!problem.isEmpty())throw gap(problem);return tag;
        }
        SemanticValue read(Object value)throws IOException{return values(kind,saved(value));}
        void verifyRuntime(Object value,SemanticValue expected,Boolean expectedWork)throws IOException{
            SemanticValue actual=read(value);if(expected!=null&&!expected.equals(actual))throw gap("能源模式原save读回不符");
            Object tile=call(base,value);if(tile==null||tile.getClass()!=baseType||call(meta,tile)!=value)throw gap("能源模式原载体/MTE引用不符");
            boolean allowed=(Boolean)call(work,tile);if(expectedWork!=null&&expectedWork.booleanValue()!=allowed)throw gap("能源模式共同work_allowed读回不符");
            long in,out;
            if(kind==Kind.WET){boolean half=SemanticFields.flag(actual,"half_mode");in=allowed?(half?10:20):(half?40:80);out=allowed?(half?32:64):(half?8:16);}
            else{in=SemanticFields.integer(actual,"output_amps",4);out=in;}
            if((Long)call(input,value)!=(kind==Kind.WET&&allowed?upperVoltage:lowerVoltage)
                ||(Long)call(output,value)!=(kind==Kind.WET&&!allowed?upperVoltage:lowerVoltage)
                ||(Long)call(inputAmps,value)!=in||(Long)call(outputAmps,value)!=out)throw gap("能源模式/work与原公开电压安培函数不一致");
        }
        void verifyState(Object value,SemanticValue state)throws IOException{
            SemanticValue expected=GregTechMetaProfiles.values(state,GregTechEnergyModeProfiles.id(kind));if(expected==null)throw gap("能源模式目标缺正式所属配置");
            SemanticValue workValue=SemanticFields.get(state,"work_allowed");if(workValue!=null&&workValue.type!=SemanticValue.Type.BOOLEAN)throw gap("能源模式work_allowed必须为BOOLEAN");
            verifyRuntime(value,expected,workValue==null?null:workValue.bits()!=0);
        }
    }
    private static Method owned(Class<?> type,String name,String owner,Class<?> result,Class<?>...arguments)throws ReflectiveOperationException,IOException{
        Method method=type.getMethod(name,arguments);if(!method.getDeclaringClass().getName().equals(owner)||method.getReturnType()!=result||Modifier.isStatic(method.getModifiers()))throw gap("能源模式公开ABI不符："+name);return method;
    }
    private static Object call(Method method,Object owner,Object...arguments)throws IOException{
        try{return method.invoke(owner,arguments);}catch(ReflectiveOperationException failure){throw new IOException("能源模式原生调用失败："+method.getName(),ForgeGregTechMachines.cause(failure));}
    }
    private static ForgeBlockContent.HostEncodingGap gap(String reason){return new ForgeBlockContent.HostEncodingGap(reason);}
}
