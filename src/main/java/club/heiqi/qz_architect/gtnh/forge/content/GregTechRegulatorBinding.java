package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechRegulatorProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;

/** Regulator目标及模板的唯一owner；共同六字段、电池19和其它实物均沿原Buffer/库存职责。 */
public final class GregTechRegulatorBinding implements GregTechMetaBindings.Binding {
    private static final String TYPE="gregtech.common.tileentities.automation.MTERegulator";
    private static final Set<Integer> HIDDEN;
    static {Set<Integer> slots=new LinkedHashSet<>();for(int index=9;index<=17;index++)slots.add(index);HIDDEN=Collections.unmodifiableSet(slots);}
    public static boolean supported(Object prototype){return prototype!=null&&prototype.getClass().getName().equals(TYPE);}
    @Override public boolean probe(Object prototype){return supported(prototype);}
    @Override public Set<Integer> hiddenInventorySlots(ForgeGregTechMachines.Definition definition){return HIDDEN;}
    static Facts bind(Object prototype,GregTechBufferBinding.Facts buffer){
        if(!supported(prototype)||buffer==null)return null;try{return new Facts(prototype,buffer);}catch(ReflectiveOperationException|IOException unavailable){return null;}
    }
    public static String requiredProfiles(ForgeGregTechMachines.Definition definition,SemanticValue state){
        if(!supported(definition.prototype()))return "";
        return definition.regulatorFacts!=null&&definition.profiles.has(GregTechRegulatorProfile.ID)&&GregTechMetaProfiles.values(state,GregTechRegulatorProfile.ID)!=null?"":"Regulator需要完整九条目标模板配置与固定原生事实";
    }
    private static Facts facts(ForgeGregTechMachines.Definition definition)throws IOException{
        if(definition.regulatorFacts==null)throw gap("Regulator固定目标/模板ABI不可用");return definition.regulatorFacts;
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition,NBTTagCompound source,NBTTagCompound physical,int slots)throws IOException{
        if(slots!=20)throw gap("Regulator必须保持原20槽布局");Facts facts=facts(definition);
        NBTTagCompound owned=new NBTTagCompound();for(String key:GregTechRegulatorProfile.INSTANCE.sourceFields())if(source.hasKey(key))owned.setTag(key,source.getTag(key).copy());
        String problem=GregTechRegulatorProfile.INSTANCE.sourceProblem(ForgeSemanticNbt.project(owned));if(!problem.isEmpty())throw gap(problem);
        ItemStack[] templates=facts.sourceTemplates(source);int[] targets=new int[9];for(int index=0;index<9;index++)targets[index]=source.getInteger("mTargetSlot"+(index+1));
        return facts.configuration(targets,templates);
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition,SemanticValue value,Object meta)throws IOException{
        String problem=GregTechRegulatorProfile.INSTANCE.validate(value);if(!problem.isEmpty())throw gap(problem);Facts facts=facts(definition);
        facts.restore(value);facts.configuration(meta==null?definition.prototype():meta);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition,SemanticValue value,Object meta)throws IOException{
        preflight(definition,value,meta);Facts facts=facts(definition);ItemStack[] templates=facts.restore(value);
        SemanticValue common=facts.buffer.common.configuration(meta);ItemStack[] physical=facts.physical(meta);
        IInventory inventory=(IInventory)meta;int index=0;
        // 负target_slot是原生可保存索引值，不是负物品数；只对本MTE设置目标，不访问或改邻机槽。
        for(SemanticValue entry:SemanticFields.get(value,"templates").list()){
            call(facts.setTarget,meta,SemanticFields.integer(entry,"target_slot",0),index);
            inventory.setInventorySlotContents(index+9,templates[index]);index++;
        }
        if(!value.equals(facts.configuration(meta)))throw new IOException("Regulator目标槽或完整模板资料读回不符");
        if(!common.equals(facts.buffer.common.configuration(meta))||!facts.samePhysical(physical,inventory))throw new IOException("Regulator配置改变了共同字段或真实库存/电池资料");
    }
    @Override public void write(ForgeGregTechMachines.Definition definition,SemanticValue value,NBTTagCompound tag)throws IOException{
        preflight(definition,value,null);Facts facts=facts(definition);ItemStack[] templates=facts.restore(value);int index=0;
        for(SemanticValue entry:SemanticFields.get(value,"templates").list())tag.setInteger("mTargetSlot"+(++index),SemanticFields.integer(entry,"target_slot",0));
        NBTTagList old=tag.getTagList("Inventory",10),kept=new NBTTagList();
        for(int at=0;at<old.tagCount();at++){NBTTagCompound item=old.getCompoundTagAt(at);if(!item.hasKey("IntSlot",3)||!HIDDEN.contains(item.getInteger("IntSlot")))kept.appendTag(item.copy());}
        // 本owner只清写9..17；18由共同Buffer保留位投影负责，0..8与真实电池19完整保留。
        for(index=0;index<9;index++)if(templates[index]!=null){NBTTagCompound item=GregTechTemplateItems.encode(templates[index]);item.setInteger("IntSlot",index+9);kept.appendTag(item);}
        tag.setTag("Inventory",kept);
    }
    /** Definition初发布绑定；普通重组复用原Item名称引用/公开ABI，不刷新成LIVE事实。 */
    static final class Facts {
        final Class<?> nativeType;final GregTechBufferBinding.Facts buffer;final GregTechTemplateItems templateItems;final Method getTarget,setTarget;
        Facts(Object prototype,GregTechBufferBinding.Facts buffer)throws ReflectiveOperationException,IOException{
            nativeType=prototype.getClass();this.buffer=buffer;
            if(!nativeType.getSuperclass().getName().equals("gregtech.api.metatileentity.implementations.MTEBuffer")
                ||!nativeType.getSuperclass().getSuperclass().getName().equals("gregtech.api.metatileentity.implementations.MTETieredMachineBlock"))throw gap("Regulator原父链ABI不符");
            getTarget=owned(nativeType,"getTargetSlot",int.class,int.class);setTarget=owned(nativeType,"setTargetSlots",void.class,int.class,int.class);
            templateItems=new GregTechTemplateItems();configuration(prototype);
        }
        void nativeAvailable(Object meta)throws IOException{
            buffer.nativeAvailable(meta);if(meta.getClass()!=nativeType||buffer.slots!=20||buffer.reserved!=18||!buffer.knownPhysical(19))throw gap("Regulator现场exact布局不符");
        }
        ItemStack[] sourceTemplates(NBTTagCompound source)throws IOException{
            if(!source.hasKey("Inventory",9))throw gap("Regulator来源缺完整原Inventory列表");NBTTagList inventory=(NBTTagList)source.getTag("Inventory");
            if(inventory.tagCount()!=0&&inventory.func_150303_d()!=10)throw gap("Regulator来源库存项不是compound");
            ItemStack[] result=new ItemStack[9];boolean[] seen=new boolean[9];
            for(int at=0;at<inventory.tagCount();at++){
                NBTTagCompound item=inventory.getCompoundTagAt(at);if(!item.hasKey("IntSlot",3))throw gap("Regulator来源模板索引不是INT");int slot=item.getInteger("IntSlot");
                if(!HIDDEN.contains(slot))continue;int index=slot-9;if(seen[index])throw gap("Regulator来源模板索引重复");seen[index]=true;
                NBTTagCompound raw=(NBTTagCompound)item.copy();raw.removeTag("IntSlot");result[index]=templateItems.decode(raw);
            }
            return result;
        }
        ItemStack[] restore(SemanticValue value)throws IOException{
            ItemStack[] result=new ItemStack[9];int index=0;for(SemanticValue entry:SemanticFields.get(value,"templates").list())result[index++]=templateItems.restore(SemanticFields.get(entry,"item"));return result;
        }
        SemanticValue configuration(Object meta)throws IOException{
            nativeAvailable(meta);int[] targets=new int[9];ItemStack[] templates=new ItemStack[9];IInventory inventory=(IInventory)meta;
            for(int index=0;index<9;index++){targets[index]=(Integer)call(getTarget,meta,index);templates[index]=inventory.getStackInSlot(index+9);}
            return configuration(targets,templates);
        }
        SemanticValue configuration(int[] targets,ItemStack[] templates)throws IOException{
            List<SemanticValue> entries=new ArrayList<>();for(int index=0;index<9;index++)entries.add(SemanticValue.properties(SemanticValue.property("slot",SemanticValue.intValue(index+9)),
                SemanticValue.property("target_slot",SemanticValue.intValue(targets[index])),SemanticValue.property("item",templateItems.item(templates[index]))));
            return SemanticValue.properties(SemanticValue.property("templates",SemanticValue.list(entries)));
        }
        ItemStack[] physical(Object meta){
            IInventory inventory=(IInventory)meta;ItemStack[] result=new ItemStack[buffer.slots];
            for(int slot=0;slot<result.length;slot++)if(buffer.knownPhysical(slot)){ItemStack item=inventory.getStackInSlot(slot);result[slot]=item==null?null:item.copy();}return result;
        }
        boolean samePhysical(ItemStack[] before,IInventory after){
            if(before.length!=after.getSizeInventory())return false;
            for(int slot=0;slot<before.length;slot++)if(buffer.knownPhysical(slot)){
                ItemStack old=before[slot],now=after.getStackInSlot(slot);if(old==null||now==null){if(old!=now)return false;continue;}
                if(old.stackSize!=now.stackSize||!old.writeToNBT(new NBTTagCompound()).equals(now.writeToNBT(new NBTTagCompound())))return false;
            }
            return true;
        }
    }
    private static Method owned(Class<?> type,String name,Class<?> returns,Class<?>...arguments)throws ReflectiveOperationException,IOException{
        Method method=type.getMethod(name,arguments);if(!method.getDeclaringClass().getName().equals(TYPE)||method.getReturnType()!=returns||Modifier.isStatic(method.getModifiers()))throw gap("Regulator公开目标ABI不符："+name);return method;
    }
    private static Object call(Method method,Object owner,Object...arguments)throws IOException{
        try{return method.invoke(owner,arguments);}catch(ReflectiveOperationException failure){throw new IOException("Regulator原公开目标调用失败："+method.getName(),ForgeGregTechMachines.cause(failure));}
    }
    private static ForgeBlockContent.HostEncodingGap gap(String reason){return new ForgeBlockContent.HostEncodingGap(reason);}
}
