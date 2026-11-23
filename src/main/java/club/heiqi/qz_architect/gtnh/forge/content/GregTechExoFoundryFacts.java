package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fluids.FluidStack;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechExoFoundryProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;

/** 铸造厂持久模块意图与正常构造恢复；不调用会扫结构的并行getter。 */
final class GregTechExoFoundryFacts {
    static final String TYPE="gregtech.common.tileentities.machines.multi.foundry.MTEExoFoundry",MACHINE="multimachine.exofoundry";
    static final String PARENT="gregtech.api.metatileentity.implementations.MTEExtendedPowerMultiBlockBase",DATA="gregtech.common.tileentities.machines.multi.foundry.FoundryData",MODULE="gregtech.common.tileentities.machines.multi.foundry.FoundryModule",MULTI="gregtech.api.metatileentity.implementations.MTEMultiBlockBase";
    static boolean matches(Object p) { return p!=null&&TYPE.equals(p.getClass().getName()); }
    static IOException gap(String message) { return new ForgeBlockContent.HostEncodingGap("GT铸造厂："+message); }
    static SemanticValue checked(SemanticValue value) throws IOException { String p=GregTechExoFoundryProfile.INSTANCE.validate(value); if(!p.isEmpty()) throw gap(p); return value; }
    static void requireDefault(SemanticValue value) throws IOException {
        checked(value); for(String root:GregTechExoFoundryProfile.ROOTS) if(SemanticFields.get(value,root).bits()!=(root.equals("shouldRender")?1:0)) throw gap("四模块与渲染意图已完整保存；本版恢复仅支持UNSET与render=true");
    }
    static final class Source {
        final Class<?> type; final GregTechMetaFacts.Registry registry; final GregTechMetaFacts.Carrier carrier;
        final Field data,modules,render,inventory,progress,duration,outputs,fluids,cooling,overclocks;
        final Method size,realInventory,active; final Class<?> moduleType; final Object[] enumValues;
        final java.util.Map<String,Field> derived=new java.util.LinkedHashMap<>(); final Field coolingMaterial,coolingGranted,coolingAmount,materialName;
        Source(Object prototype) throws ReflectiveOperationException,IOException {
            if(!matches(prototype)) throw gap("精确叶变化"); type=prototype.getClass(); if(!PARENT.equals(type.getSuperclass().getName())) throw gap("直接父类变化");
            registry=GregTechMetaFacts.registry(prototype,TYPE,14050,MACHINE,"铸造厂"); carrier=GregTechMetaFacts.carrier(type);
            method(type,"saveNBTData",TYPE,void.class,NBTTagCompound.class); method(type,"loadNBTData",TYPE,void.class,NBTTagCompound.class);
            Class<?> dataType=nativeClass(DATA); moduleType=nativeClass(MODULE); if(!moduleType.isEnum()) throw gap("模块枚举变化"); enumValues=moduleType.getEnumConstants();
            if(enumValues.length!=8||!((Enum<?>)enumValues[0]).name().equals("UNSET")) throw gap("模块枚举域变化");
            data=field(type,"foundryData",TYPE,dataType); if(!Modifier.isFinal(data.getModifiers())) throw gap("foundryData final引用变化");
            modules=field(dataType,"modules",DATA,java.lang.reflect.Array.newInstance(moduleType,0).getClass());
            render=privateRead(type,"shouldRender",boolean.class); cooling=privateRead(type,"currentCoolingFluid",nativeClass(TYPE+"$CoolingFluid")); overclocks=privateRead(type,"additionalOverclocks",int.class);
            Class<?> coolingType=cooling.getType(),materialType=nativeClass("gregtech.api.enums.Materials");
            coolingMaterial=field(coolingType,"material",TYPE+"$CoolingFluid",materialType); coolingGranted=field(coolingType,"grantedOC",TYPE+"$CoolingFluid",int.class); coolingAmount=field(coolingType,"amount",TYPE+"$CoolingFluid",int.class); materialName=field(materialType,"mName","gregtech.api.enums.Materials",String.class);
            for(String n:new String[]{"tier","parallelScaleBase","parallelScaleAdditive","extraOverclocks"}) derived.put(n,field(dataType,n,DATA,int.class));
            for(String n:new String[]{"speedModifierBase","euEffBase","ocFactorBase","ocFactorAdditive","speedAdditive","speedMultiplier","speedModifierAdj","euEffAdditive","euEffMultiplier","euEffAdj","parallelScaleMultiplier","parallelScaleAdj"}) derived.put(n,field(dataType,n,DATA,float.class));
            for(String n:new String[]{"moduleOnlyRecipesEnabled","hypercoolerPresent","universalCollapserPresent","effOCPresent","allowEternity","isEfficiencyPairPresent","isHRPairPresent","isProductionPairPresent","isEndPairPresent"}) derived.put(n,field(dataType,n,DATA,boolean.class));
            derived.put("entropySuffix",field(dataType,"entropySuffix",DATA,String.class));
            inventory=field(type,"mInventory",GregTechMetaFacts.COMMON,ItemStack[].class); size=GregTechInventoryAbi.size(type,GregTechMetaFacts.COMMON); realInventory=method(type,"getRealInventory",GregTechMetaFacts.COMMON,ItemStack[].class);
            active=method(carrier.carrierType,"isActive",GregTechMetaFacts.BASE,boolean.class);
            progress=field(type,"mProgresstime",MULTI,int.class); duration=field(type,"mMaxProgresstime",MULTI,int.class); outputs=field(type,"mOutputItems",MULTI,ItemStack[].class); fluids=field(type,"mOutputFluids",MULTI,FluidStack[].class); shape(prototype);
        }
        private Field privateRead(Class<?> type,String name,Class<?> value) throws ReflectiveOperationException,IOException {
            Field f=type.getDeclaredField(name); if(f.getType()!=value||!Modifier.isPrivate(f.getModifiers())||Modifier.isStatic(f.getModifiers())) throw gap("私有只读字段声明变化："+name); f.setAccessible(true); return f;
        }
        void shape(Object meta) throws IOException {
            if(meta==null||meta.getClass()!=type) throw gap("精确运行class变化"); Object backing=read(inventory,meta);
            if(!(backing instanceof ItemStack[])||((ItemStack[])backing).length!=2||call(realInventory,meta)!=backing||!Integer.valueOf(2).equals(call(size,meta))) throw gap("普通两槽backing变化");
            Object d=read(data,meta); if(d==null||!DATA.equals(d.getClass().getName())) throw gap("foundryData精确类型变化"); Object[] array=(Object[])read(modules,d); if(array==null||array.length!=4) throw gap("四模块布局变化");
            for(Object item:array) if(item==null||item.getClass()!=moduleType||enumValues[((Enum<?>)item).ordinal()]!=item) throw gap("模块枚举身份变化");
        }
        void require(ForgeGregTechMachines.Definition d,Object meta) throws IOException {
            registry.published("铸造厂"); if(d==null||d.id!=14050||d.prototype()!=registry.prototype) throw gap("固定用途身份变化"); Object actual=meta==null?registry.prototype:meta; shape(actual);
            if(!MACHINE.equals(call(registry.name,actual))) throw gap("canonical变化"); carrier.present(actual,14050,d.baseType,true,"铸造厂");
        }
        SemanticValue decode(NBTTagCompound raw) throws IOException {
            NBTTagCompound n=new NBTTagCompound(); for(String root:GregTechExoFoundryProfile.ROOTS) if(raw.hasKey(root)) n.setTag(root,raw.getTag(root).copy()); else if(root.equals("shouldRender")) n.setBoolean(root,false); else n.setInteger(root,0); return ForgeSemanticNbt.project(n);
        }
        SemanticValue configuration(Object meta) throws IOException {
            shape(meta); NBTTagCompound n=new NBTTagCompound(); Object[] a=(Object[])read(modules,read(data,meta)); for(int i=0;i<4;i++) n.setInteger("module"+(i+1)+"OR",((Enum<?>)a[i]).ordinal()); n.setBoolean("shouldRender",(Boolean)read(render,meta)); return ForgeSemanticNbt.project(n);
        }
        void defaults(NBTTagCompound tag) { for(int i=1;i<=4;i++) tag.setInteger("module"+i+"OR",0); tag.setBoolean("shouldRender",true); }
        NBTTagCompound snapshot(Object meta) throws IOException {
            shape(meta); NBTTagCompound n=new NBTTagCompound(); Object tile=carrier.tile(meta); n.setBoolean("mActive",tile!=null&&(Boolean)call(active,tile));
            n.setInteger("mProgresstime",(Integer)read(progress,meta)); n.setInteger("mMaxProgresstime",(Integer)read(duration,meta));
            ItemStack[] a=(ItemStack[])read(outputs,meta); FluidStack[] b=(FluidStack[])read(fluids,meta);
            n.setInteger("mOutputItemsLength",a==null?0:a.length); n.setInteger("mOutputFluidsLength",b==null?0:b.length);
            if(a!=null) for(int i=0;i<a.length;i++) if(a[i]!=null) { NBTTagCompound out=new NBTTagCompound(); a[i].writeToNBT(out); n.setTag("mOutputItem"+i,out); }
            if(b!=null) for(int i=0;i<b.length;i++) if(b[i]!=null) { NBTTagCompound out=new NBTTagCompound(); b[i].writeToNBT(out); n.setTag("mOutputFluid"+i,out); }
            n.setInteger("additionalOverclocks",(Integer)read(overclocks,meta)); Object c=read(cooling,meta); NBTTagCompound cold=new NBTTagCompound(); cold.setBoolean("present",c!=null);
            if(c!=null) { Object material=read(coolingMaterial,c); cold.setBoolean("materialNull",material==null); if(material!=null) { String name=(String)read(materialName,material); cold.setBoolean("nameNull",name==null); if(name!=null) cold.setString("material",name); } cold.setInteger("grantedOC",(Integer)read(coolingGranted,c)); cold.setInteger("amount",(Integer)read(coolingAmount,c)); }
            n.setTag("liveCooling",cold); NBTTagCompound d=new NBTTagCompound(); Object actual=read(data,meta);
            for(java.util.Map.Entry<String,Field> e:derived.entrySet()) { Object v=read(e.getValue(),actual); if(v instanceof Integer) d.setInteger(e.getKey(),(Integer)v); else if(v instanceof Float) d.setFloat(e.getKey(),(Float)v); else if(v instanceof Boolean) d.setBoolean(e.getKey(),(Boolean)v); else { d.setBoolean(e.getKey()+"Null",v==null); if(v!=null) d.setString(e.getKey(),(String)v); } }
            n.setTag("derived",d); return n;
        }
        void requireCold(Object meta) throws IOException {
            shape(meta); Object tile=carrier.tile(meta); if(tile!=null&&(Boolean)call(active,tile)) throw gap("铸造厂仍活动");
            if(!Integer.valueOf(0).equals(read(progress,meta))||!Integer.valueOf(0).equals(read(duration,meta))) throw gap("已付配方权益必须原机保留");
            Object[] a=(Object[])read(outputs,meta),b=(Object[])read(fluids,meta); if(a!=null&&a.length!=0||b!=null&&b.length!=0) throw gap("待产物必须原机保留");
            if(read(cooling,meta)!=null||!Integer.valueOf(0).equals(read(overclocks,meta))) throw gap("冷却选择/附加超频现场尚未归构造冷态");
            requireColdEvidence(snapshot(meta));
        }
    }
    static boolean resourceRoot(String key) { return GregTechExoFoundryProfile.Processing.ROOTS.contains(key)||key.startsWith("mOutputItem")||key.startsWith("mOutputFluid"); }
    static NBTTagCompound evidence(NBTTagCompound raw) { NBTTagCompound n=new NBTTagCompound(); for(Object k:raw.func_150296_c()) if(resourceRoot((String)k)) n.setTag((String)k,raw.getTag((String)k).copy()); return n; }
    /** 只投影已证无paid且派生默认的tier缓存；原始multiTier由retainsSourceEvidence保留在properties。 */
    static NBTTagCompound coldProjection(NBTTagCompound raw) throws IOException {
        NBTTagCompound n=evidence(raw); requireColdEvidence(n);
        if(n.hasKey("multiTier")) n.setInteger("multiTier",0);
        if(n.hasKey("derived")) n.getCompoundTag("derived").setInteger("tier",0);
        return n;
    }
    static void requireColdEvidence(NBTTagCompound n) throws IOException {
        for(String k:new String[]{"mProgresstime","mMaxProgresstime","mOutputItemsLength","mOutputFluidsLength","additionalOverclocks"}) if(n.hasKey(k)&&(!n.hasKey(k,3)||n.getInteger(k)!=0)) throw gap("已付处理权益完整保留："+k);
        if(n.hasKey("multiTier")&&(!n.hasKey("multiTier",3)||!GregTechExoFoundryProfile.Processing.coldTier(n.getInteger("multiTier")))) throw gap("首版仅恢复构造或失败结构冷态，tier证据已保留");
        if(n.hasKey("mActive")&&(!n.hasKey("mActive",1)||n.getByte("mActive")!=0)) throw gap("活动权益已保留");
        for(Object key:n.func_150296_c()) if((((String)key).startsWith("mOutputItem")||((String)key).startsWith("mOutputFluid"))&&!key.equals("mOutputItemsLength")&&!key.equals("mOutputFluidsLength")) throw gap("待产物已完整保留");
        if(n.hasKey("liveCooling")) { if(!n.hasKey("liveCooling",10)) throw gap("冷却权益类型不符"); NBTTagCompound c=n.getCompoundTag("liveCooling"); if(!c.hasKey("present",1)||c.getByte("present")!=0||c.func_150296_c().size()!=1) throw gap("冷却选择与OC权益必须原机保留"); }
        if(n.hasKey("derived")) {
            if(!n.hasKey("derived",10)) throw gap("派生统计不是compound");
            String problem=GregTechExoFoundryProfile.Processing.coldDerivedProblem(ForgeSemanticNbt.project(n.getCompoundTag("derived")));
            if(!problem.isEmpty()) throw gap(problem);
        }
    }
    static final class Operations {
        final Source source;
        Operations(Source source) throws ReflectiveOperationException,IOException {
            this.source=source;
            // 真实工具与setter ABI独立核；首版只恢复构造默认，不借load改既有配置。
            method(source.type,"getModuleSynced",TYPE,int.class,int.class); method(source.type,"setModule",TYPE,void.class,int.class,int.class);
            method(source.type,"onScrewdriverRightClick",TYPE,void.class,net.minecraftforge.common.util.ForgeDirection.class,net.minecraft.entity.player.EntityPlayer.class,float.class,float.class,float.class,ItemStack.class);
        }
        void preflight(ForgeGregTechMachines.Definition d,SemanticValue value,Object meta) throws IOException { requireDefault(value); source.require(d,meta); if(meta!=null) { source.requireCold(meta); if(!value.equals(source.configuration(meta))) throw gap("既有机器非默认配置不能用默认覆盖"); } }
        void apply(ForgeGregTechMachines.Definition d,SemanticValue value,Object meta,net.minecraft.entity.player.EntityPlayer actor) throws IOException { preflight(d,value,meta); }
    }
}
