package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechBufferProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDistributorProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaState;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;

/** 仅恢复本MTE的三根持久状态；不反射私有游标，不用TE.readFromNBT或全载体load写进度。 */
public final class GregTechDistributorBinding implements GregTechMetaBindings.Binding {
    private static final String TYPE="gregtech.common.tileentities.automation.MTEItemDistributor";
    public static boolean supported(Object prototype){return prototype!=null&&prototype.getClass().getName().equals(TYPE);}
    @Override public boolean probe(Object prototype){return supported(prototype);}
    static Facts bind(Object prototype,GregTechBufferBinding.Facts buffer){
        if(!supported(prototype)||buffer==null)return null;try{return new Facts(prototype,buffer);}catch(ReflectiveOperationException|IOException unavailable){return null;}
    }
    public static String requiredProfiles(ForgeGregTechMachines.Definition definition,SemanticValue state){
        if(!supported(definition.prototype()))return "";
        return definition.distributorFacts!=null&&definition.profiles.has(GregTechDistributorProfile.ID)&&GregTechMetaProfiles.values(state,GregTechDistributorProfile.ID)!=null?"":"Distributor需要完整持久进度profile与固定小配置ABI";
    }
    private static Facts facts(ForgeGregTechMachines.Definition definition)throws IOException{
        if(definition.distributorFacts==null)throw gap("Distributor固定小配置ABI不可用");return definition.distributorFacts;
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition,NBTTagCompound source,NBTTagCompound physical,int slots)throws IOException{
        if(slots!=28)throw gap("Distributor必须保持原28槽布局");facts(definition);return values(source);
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition,SemanticValue value,Object meta)throws IOException{
        String problem=GregTechDistributorProfile.INSTANCE.validate(value);if(!problem.isEmpty())throw gap(problem);
        Facts facts=facts(definition);facts.read(meta==null?definition.prototype():meta);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition,SemanticValue value,Object meta)throws IOException{
        preflight(definition,value,meta);Facts facts=facts(definition);
        // 全profiles已预检，原Buffer可以先apply；此刻即时save，绝不复用prepare时的旧共同六字段。
        NBTTagCompound before=facts.smallConfiguration(meta),target=(NBTTagCompound)before.copy();
        SemanticValue commonBefore=facts.buffer.common.configuration(meta);ItemStack[] inventory=inventory(meta);
        writeValues(value,target);
        // 原exact Distributor.load仅调用Buffer六字段load并读本三根，不碰Inventory/EU/front/owner/covers/mSuccess。
        // 首次load即mutation，之后任何异常由现配置INSTALL归UNKNOWN，不回滚或自动重试旧进度。
        call(facts.load,meta,target);
        NBTTagCompound after=facts.smallConfiguration(meta);
        if(!value.equals(facts.read(meta,after)))throw new IOException("Distributor三根持久进度或公开配额getter读回不符");
        if(!commonBefore.equals(facts.buffer.common.configuration(meta))||!remaining(before).equals(remaining(after)))throw new IOException("Distributor子配置load改变了共同Buffer配置");
        if(!sameInventory(inventory,(IInventory)meta))throw new IOException("Distributor子配置load改变了真实库存资料");
        facts.buffer.nativeAvailable(meta);
    }
    @Override public void write(ForgeGregTechMachines.Definition definition,SemanticValue value,NBTTagCompound tag)throws IOException{
        preflight(definition,value,null);writeValues(value,tag);
    }
    private static SemanticValue values(NBTTagCompound source)throws IOException{
        NBTTagCompound owned=new NBTTagCompound();
        for(String key:GregTechDistributorProfile.INSTANCE.sourceFields())if(source.hasKey(key))owned.setTag(key,source.getTag(key).copy());
        String problem=GregTechDistributorProfile.INSTANCE.sourceProblem(ForgeSemanticNbt.project(owned));if(!problem.isEmpty())throw gap(problem);
        byte[] raw=source.hasKey("mItemsPerSide")?source.getByteArray("mItemsPerSide"):new byte[6];
        SemanticValue quotas=SemanticValue.properties();for(int index=0;index<6;index++)quotas=SemanticFields.with(quotas,GregTechMetaState.SIDES.get(index),SemanticValue.intValue(raw[index]));
        return SemanticValue.properties(SemanticValue.property("quotas",quotas),SemanticValue.property("current_face",SemanticValue.text(GregTechMetaState.SIDES.get(source.getByte("mCurrentSide")))),
            SemanticValue.property("current_count",SemanticValue.intValue(source.getByte("mCurrentSideItemCount"))));
    }
    private static void writeValues(SemanticValue value,NBTTagCompound tag){
        byte[] raw=new byte[6];SemanticValue quotas=SemanticFields.get(value,"quotas");
        for(int index=0;index<6;index++)raw[index]=(byte)SemanticFields.integer(quotas,GregTechMetaState.SIDES.get(index),-1);
        tag.setByteArray("mItemsPerSide",raw);tag.setByte("mCurrentSide",(byte)GregTechMetaState.SIDES.indexOf(SemanticFields.text(value,"current_face")));
        tag.setByte("mCurrentSideItemCount",(byte)SemanticFields.integer(value,"current_count",-1));
    }
    private static NBTTagCompound remaining(NBTTagCompound source){
        NBTTagCompound result=(NBTTagCompound)source.copy();for(String key:GregTechDistributorProfile.INSTANCE.sourceFields())result.removeTag(key);return result;
    }
    private static ItemStack[] inventory(Object meta){
        IInventory inventory=(IInventory)meta;ItemStack[] result=new ItemStack[inventory.getSizeInventory()];
        for(int slot=0;slot<result.length;slot++){ItemStack item=inventory.getStackInSlot(slot);result[slot]=item==null?null:item.copy();}return result;
    }
    private static boolean sameInventory(ItemStack[] before,IInventory after){
        if(before.length!=after.getSizeInventory())return false;
        for(int slot=0;slot<before.length;slot++){
            ItemStack old=before[slot],now=after.getStackInSlot(slot);if(old==null||now==null){if(old!=now)return false;continue;}
            if(old.stackSize!=now.stackSize||!old.writeToNBT(new NBTTagCompound()).equals(now.writeToNBT(new NBTTagCompound())))return false;
        }
        return true;
    }
    /** 原生事实固定于Definition；实际quota与进度每次从原公开save/get读取，不缓存接受或输送状态。 */
    static final class Facts {
        final Class<?> nativeType;final GregTechBufferBinding.Facts buffer;final Method save,load,getQuota;
        private final Set<String> fields;
        Facts(Object prototype,GregTechBufferBinding.Facts buffer)throws ReflectiveOperationException,IOException{
            nativeType=prototype.getClass();this.buffer=buffer;
            if(!nativeType.getSuperclass().getName().equals("gregtech.api.metatileentity.implementations.MTEBuffer")
                ||!nativeType.getSuperclass().getSuperclass().getName().equals("gregtech.api.metatileentity.implementations.MTETieredMachineBlock"))throw gap("Distributor原小配置父链ABI变化");
            getQuota=owned(nativeType,"getItemsPerSide",byte.class,int.class);owned(nativeType,"setItemsPerSide",void.class,int.class,byte.class);
            save=owned(nativeType,"saveNBTData",void.class,NBTTagCompound.class);load=owned(nativeType,"loadNBTData",void.class,NBTTagCompound.class);
            fields=new LinkedHashSet<>(GregTechBufferProfile.SOURCE_FIELDS);fields.addAll(GregTechDistributorProfile.INSTANCE.sourceFields());read(prototype);
        }
        NBTTagCompound smallConfiguration(Object meta)throws IOException{
            buffer.nativeAvailable(meta);if(meta.getClass()!=nativeType)throw gap("Distributor现场exact类型变化");
            NBTTagCompound saved=new NBTTagCompound();call(save,meta,saved);
            if(!fields.equals(saved.func_150296_c()))throw gap("Distributor原save不再只表达共同六字段与所属三根");
            String problem=GregTechBufferProfile.commonSourceProblem(ForgeSemanticNbt.project(saved));if(!problem.isEmpty())throw gap(problem);
            values(saved);return saved;
        }
        SemanticValue read(Object meta)throws IOException{return read(meta,smallConfiguration(meta));}
        SemanticValue read(Object meta,NBTTagCompound saved)throws IOException{
            SemanticValue value=values(saved),quotas=SemanticFields.get(value,"quotas");
            for(int index=0;index<6;index++)if(((Byte)call(getQuota,meta,index)).intValue()!=SemanticFields.integer(quotas,GregTechMetaState.SIDES.get(index),-1))throw gap("Distributor公开quota getter与原save资料不一致");
            return value;
        }
    }
    private static Method owned(Class<?> type,String name,Class<?> returns,Class<?>...arguments)throws ReflectiveOperationException,IOException{
        Method method=type.getMethod(name,arguments);if(!method.getDeclaringClass().getName().equals(TYPE)||method.getReturnType()!=returns||Modifier.isStatic(method.getModifiers()))throw gap("Distributor公开小配置ABI不符："+name);return method;
    }
    private static Object call(Method method,Object owner,Object...arguments)throws IOException{
        try{return method.invoke(owner,arguments);}catch(ReflectiveOperationException failure){throw new IOException("Distributor原公开小配置调用失败："+method.getName(),ForgeGregTechMachines.cause(failure));}
    }
    private static ForgeBlockContent.HostEncodingGap gap(String reason){return new ForgeBlockContent.HostEncodingGap(reason);}
}
