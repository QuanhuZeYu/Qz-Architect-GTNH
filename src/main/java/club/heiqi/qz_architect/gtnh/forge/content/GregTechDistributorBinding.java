package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Method;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDistributorProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaState;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 只配置六面玩家配额；原setter保现场输送进度，真实库存与Buffer配置归原owner。 */
public final class GregTechDistributorBinding implements GregTechMetaBindings.Binding {
    private static final String TYPE="gregtech.common.tileentities.automation.MTEItemDistributor";
    public static boolean supported(Object prototype){return prototype!=null&&prototype.getClass().getName().equals(TYPE);}
    @Override public boolean probe(Object prototype){return supported(prototype);}
    @Override public boolean supportsProfileConfiguration(ForgeGregTechMachines.Definition definition) {
        return definition != null && supported(definition.prototype()) && definition.profiles.binding(GregTechDistributorProfile.ID) == this;
    }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) { return requiredProfiles(definition, state); }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) { return requiredStateProblem(definition, state); }
    static Facts bind(Object prototype,GregTechBufferBinding.Facts buffer){
        if(!supported(prototype)||buffer==null)return null;try{return new Facts(prototype,buffer);}catch(ReflectiveOperationException|IOException unavailable){GregTechAbi.expectedFailure(unavailable);return null;}
    }
    public static String requiredProfiles(ForgeGregTechMachines.Definition definition,SemanticValue state){
        if(!supported(definition.prototype()))return "";
        state=definition.profiles.normalize(state);
        return definition.distributorFacts!=null&&definition.profiles.has(GregTechDistributorProfile.ID)&&SemanticFields.get(SemanticFields.get(state,"profiles"),GregTechDistributorProfile.ID)!=null?"":"Distributor需要六面配额profile与固定原setter ABI";
    }
    private static Facts facts(ForgeGregTechMachines.Definition definition)throws IOException{
        if(definition.distributorFacts==null)throw gap("Distributor固定配额setter ABI不可用");return definition.distributorFacts;
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition,NBTTagCompound source,NBTTagCompound physical,int slots)throws IOException{
        if(slots!=28)throw gap("Distributor必须保持原28槽布局");facts(definition);return values(source);
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition,SemanticValue value,Object meta)throws IOException{
        value=GregTechDistributorProfile.INSTANCE.normalizeValue(value);
        String problem=GregTechDistributorProfile.INSTANCE.validate(value);if(!problem.isEmpty())throw gap(problem);
        Facts facts=facts(definition);facts.read(meta==null?definition.prototype():meta);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition,SemanticValue value,Object meta)throws IOException{
        value=GregTechDistributorProfile.INSTANCE.normalizeValue(value);
        preflight(definition,value,meta);if(meta==null)throw gap("Distributor配额配置缺少现场MTE");Facts facts=facts(definition);
        SemanticValue commonBefore=facts.buffer.common.configuration(meta);ItemStack[] inventory=inventory(meta);
        SemanticValue quotas=SemanticFields.get(value,"quotas");
        // 原GUI逐面setter只改itemsPerSide，不读/重放运行游标，也不重载整个MTE。
        for(int index=0;index<6;index++)call(facts.setQuota,meta,index,(byte)SemanticFields.integer(quotas,GregTechMetaState.SIDES.get(index),-1));
        if(!value.equals(facts.read(meta)))throw new IOException("Distributor公开配额getter读回不符");
        if(!commonBefore.equals(facts.buffer.common.configuration(meta)))throw new IOException("Distributor配额setter改变了共同Buffer配置");
        if(!sameInventory(inventory,(IInventory)meta))throw new IOException("Distributor配额setter改变了真实库存资料");
        facts.buffer.nativeAvailable(meta);
    }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile,NBTTagCompound tag){
        tag.removeTag("mItemsPerSide"); // sameTE保留原运行两根；fresh运行缺省归共同新机骨架。
    }
    @Override public void write(ForgeGregTechMachines.Definition definition,SemanticValue value,NBTTagCompound tag)throws IOException{
        value=GregTechDistributorProfile.INSTANCE.normalizeValue(value);
        preflight(definition,value,null);writeValues(value,tag);
    }
    private static SemanticValue values(NBTTagCompound source)throws IOException{
        // 来源损坏拒绝并保留原根；原生load容错不在蓝图中静默归零。
        if(source.hasKey("mItemsPerSide")&&!source.hasKey("mItemsPerSide",7))throw gap("Distributor来源mItemsPerSide必须是BYTE_ARRAY");
        byte[] raw=source.hasKey("mItemsPerSide")?source.getByteArray("mItemsPerSide"):new byte[6];
        if(raw.length!=6)throw gap("Distributor来源mItemsPerSide长度必须为6，实际："+raw.length);
        SemanticValue quotas=SemanticValue.properties();for(int index=0;index<6;index++)quotas=SemanticFields.with(quotas,GregTechMetaState.SIDES.get(index),SemanticValue.intValue(raw[index]));
        return SemanticValue.properties(SemanticValue.property("quotas",quotas));
    }
    private static void writeValues(SemanticValue value,NBTTagCompound tag){
        byte[] raw=new byte[6];SemanticValue quotas=SemanticFields.get(value,"quotas");
        for(int index=0;index<6;index++)raw[index]=(byte)SemanticFields.integer(quotas,GregTechMetaState.SIDES.get(index),-1);
        tag.setByteArray("mItemsPerSide",raw);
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
    /** 原setter/getter事实固定于Definition；运行进度没有解析或回放通道。 */
    static final class Facts {
        final Class<?> nativeType;final GregTechBufferBinding.Facts buffer;final Method getQuota,setQuota;
        Facts(Object prototype,GregTechBufferBinding.Facts buffer)throws ReflectiveOperationException,IOException{
            nativeType=prototype.getClass();this.buffer=buffer;
            if(!nativeType.getSuperclass().getName().equals("gregtech.api.metatileentity.implementations.MTEBuffer")
                ||!nativeType.getSuperclass().getSuperclass().getName().equals("gregtech.api.metatileentity.implementations.MTETieredMachineBlock"))throw gap("Distributor原配额配置父链ABI变化");
            getQuota=method(nativeType, "getItemsPerSide", TYPE, byte.class, int.class);setQuota=method(nativeType, "setItemsPerSide", TYPE, void.class, int.class, byte.class);
            read(prototype);
        }
        SemanticValue read(Object meta)throws IOException{
            buffer.nativeAvailable(meta);if(meta.getClass()!=nativeType)throw gap("Distributor现场exact类型变化");
            SemanticValue quotas=SemanticValue.properties();
            for(int index=0;index<6;index++)quotas=SemanticFields.with(quotas,GregTechMetaState.SIDES.get(index),SemanticValue.intValue((Byte)call(getQuota,meta,index)));
            SemanticValue value=SemanticValue.properties(SemanticValue.property("quotas",quotas));
            String problem=GregTechDistributorProfile.INSTANCE.validate(value);if(!problem.isEmpty())throw gap(problem);
            return value;
        }
    }
    private static ForgeBlockContent.HostEncodingGap gap(String reason){return new ForgeBlockContent.HostEncodingGap(reason);}
}
