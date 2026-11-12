package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Collections;
import net.minecraft.inventory.IInventory;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechBufferProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 有限exact Buffer族共用配置；真实槽/模板/保留位按原族布局，Regulator电池19不是末槽保留位。 */
public final class GregTechBufferBinding implements GregTechMetaBindings.Binding {
    private static final String CHEST="gregtech.common.tileentities.automation.MTEChestBuffer", SUPER="gregtech.common.tileentities.automation.MTESuperBuffer";
    private static final String BASE="gregtech.api.metatileentity.implementations.MTEBuffer";
    public static boolean supported(Object prototype){return prototype!=null&&(prototype.getClass().getName().equals(CHEST)||prototype.getClass().getName().equals(SUPER)||GregTechDistributorBinding.supported(prototype)||GregTechRegulatorBinding.supported(prototype));}
    private static int slots(Object prototype){return GregTechRegulatorBinding.supported(prototype)?20:prototype.getClass().getName().equals(SUPER)?257:28;}
    private static int reserved(Object prototype){return GregTechRegulatorBinding.supported(prototype)?18:slots(prototype)-1;}
    @Override public boolean requiresConfiguration() { return true; }
    @Override public boolean supportsProfileConfiguration(ForgeGregTechMachines.Definition definition) {
        return definition != null && supported(definition.prototype()) && definition.profiles.binding(GregTechBufferProfile.ID) == this;
    }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) { return requiredProfiles(definition, state); }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) { return requiredStateProblem(definition, state); }
    @Override public boolean probe(Object prototype){return supported(prototype);}
    @Override public java.util.Set<Integer> hiddenInventorySlots(ForgeGregTechMachines.Definition definition){return Collections.singleton(reserved(definition.prototype()));}
    static Facts bind(Object prototype){if(!supported(prototype))return null;try{return new Facts(prototype);}catch(ReflectiveOperationException|IOException unavailable){GregTechAbi.expectedFailure(unavailable);return null;}}
    private static Facts facts(ForgeGregTechMachines.Definition definition)throws IOException{
        if(definition.bufferFacts==null)throw gap("Buffer缺少固定公开ABI事实");return definition.bufferFacts;
    }
    public static String requiredProfiles(ForgeGregTechMachines.Definition definition,SemanticValue state){
        if(!supported(definition.prototype()))return "";
        if(definition.bufferFacts==null||!definition.profiles.has(GregTechBufferProfile.ID)||GregTechMetaProfiles.values(state,GregTechBufferProfile.ID)==null)return "Buffer需要所属六字段配置与固定ABI";
        String distributor=GregTechDistributorBinding.requiredProfiles(definition,state);if(!distributor.isEmpty())return distributor;
        String regulator=GregTechRegulatorBinding.requiredProfiles(definition,state);if(!regulator.isEmpty())return regulator;
        SemanticValue inventory=SemanticFields.get(state,"inventory");if(inventory==null)return "";
        SemanticValue items=SemanticFields.get(inventory,"items");int slots=definition.bufferFacts.slots;
        if(SemanticFields.integer(inventory,"slots",-1)!=slots||items==null||items.type!=SemanticValue.Type.LIST)return "Buffer真实库存必须保持原总槽数及下标";
        for(SemanticValue entry:items.list()){
            SemanticValue slot=SemanticFields.get(entry,"slot");
            if(slot==null||slot.type!=SemanticValue.Type.INT||slot.bits()<0||slot.bits()>=slots||!definition.bufferFacts.knownPhysical((int)slot.bits()))return "Buffer模板或保留位不能声明为真实库存";
        }
        return "";
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition,NBTTagCompound source,NBTTagCompound physical,int slots)throws IOException{
        Facts facts=facts(definition);if(slots!=facts.slots)throw gap("Buffer原总槽数与固定事实不符");
        facts.sourceInventory(source);
        return CommonFacts.capture(source);
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition,SemanticValue values,Object meta)throws IOException{
        String problem=GregTechBufferProfile.INSTANCE.validate(values);if(!problem.isEmpty())throw gap(problem);
        facts(definition).nativeAvailable(meta==null?definition.prototype():meta);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition,SemanticValue values,Object meta)throws IOException{
        preflight(definition,values,meta);Facts facts=facts(definition);facts.common.apply(meta,values);
        facts.nativeAvailable(meta);
        if(!values.equals(facts.common.configuration(meta)))throw new IOException("Buffer六字段配置读回不符");
    }
    @Override public void write(ForgeGregTechMachines.Definition definition,SemanticValue values,NBTTagCompound tag)throws IOException{
        preflight(definition,values,null);CommonFacts.write(values,tag);
        // 正式库存只包含真槽；旧现场保留位已在prepare/remove只读资格处拒绝，fresh不重放该位。
        NBTTagList original=tag.getTagList("Inventory",10),kept=new NBTTagList();int reserved=facts(definition).reserved;
        for(int index=0;index<original.tagCount();index++){NBTTagCompound entry=original.getCompoundTagAt(index);if(!entry.hasKey("IntSlot",3)||entry.getInteger("IntSlot")!=reserved)kept.appendTag(entry.copy());}
        tag.setTag("Inventory",kept);
    }
    /** 初次机器发布绑定；普通profile/cover重组只复用本不可变事实。 */
    static final class Facts {
        final Class<?> nativeType;final int slots,reserved;final boolean regulator;final CommonFacts common;
        Facts(Object prototype)throws ReflectiveOperationException,IOException{
            nativeType=prototype.getClass();slots=GregTechBufferBinding.slots(prototype);reserved=GregTechBufferBinding.reserved(prototype);regulator=GregTechRegulatorBinding.supported(prototype);
            common=new CommonFacts(nativeType);nativeAvailable(prototype);
        }
        boolean knownPhysical(int slot){return slot>=0&&slot<slots&&slot!=reserved&&(!regulator||slot<9||slot==19);}
        void nativeAvailable(Object meta)throws IOException{
            if(meta==null||meta.getClass()!=nativeType||!(meta instanceof IInventory)||((IInventory)meta).getSizeInventory()!=slots)throw gap("Buffer现场exact类或原总槽数变化");
            // A/B原compact可扫到length；C不走super搬运，但其18仍是保留位。统一按精确布局核空，不误藏电池19。
            if(((IInventory)meta).getStackInSlot(reserved)!=null)throw gap("Buffer非物理保留位非空，原资料保留");
        }
        void sourceInventory(NBTTagCompound source)throws IOException{
            if(!source.hasKey("Inventory",9))throw gap("Buffer来源缺完整库存列表");NBTTagList list=(NBTTagList)source.getTag("Inventory");
            if(list.tagCount()!=0&&list.func_150303_d()!=10)throw gap("Buffer来源库存项不是compound");boolean[] seen=new boolean[slots];
            for(int index=0;index<list.tagCount();index++){
                NBTTagCompound item=list.getCompoundTagAt(index);if(!item.hasKey("IntSlot",3))throw gap("Buffer库存下标不是INT");int slot=item.getInteger("IntSlot");
                if(slot<0||slot>=slots||seen[slot])throw gap("Buffer来源槽重复或存在未归属额外槽");seen[slot]=true;
                if(slot==reserved)throw gap("Buffer来源保留位非空");
            }
        }
    }
    /** 六个共同配置的有限公开ABI帮助；Filter的原profile内部复用，不另挂Buffer owner。 */
    static final class CommonFacts {
        final Method[] get=new Method[5],set=new Method[5];final Field target;
        CommonFacts(Class<?> nativeType)throws ReflectiveOperationException,IOException{
            String[] names={"Output","RedstoneIfFull","Invert","SortStacks","StockingMode"};
            for(int index=0;index<names.length;index++){
                get[index]=method(nativeType, "is"+names[index], BASE, boolean.class);set[index]=method(nativeType, "set"+names[index], BASE, void.class, boolean.class);
            }
            target=nativeType.getField("mTargetStackSize");
            if(!target.getDeclaringClass().getName().equals(BASE)||target.getType()!=int.class||Modifier.isStatic(target.getModifiers())||Modifier.isFinal(target.getModifiers()))throw gap("Buffer public INT目标字段ABI不符");
        }
        static SemanticValue capture(NBTTagCompound source){
            SemanticValue result=SemanticValue.properties();for(java.util.Map.Entry<String,String> mapping:GregTechBufferProfile.FLAGS.entrySet())result=SemanticFields.with(result,mapping.getKey(),SemanticValue.bool(source.getBoolean(mapping.getValue())));
            return SemanticFields.with(result,"target_stack_size",SemanticValue.intValue(source.getInteger("mTargetStackSize")));
        }
        SemanticValue configuration(Object meta)throws IOException{
            SemanticValue result=SemanticValue.properties();int index=0;for(String key:GregTechBufferProfile.FLAGS.keySet())result=SemanticFields.with(result,key,SemanticValue.bool((Boolean)call(get[index++],meta)));
            try{return SemanticFields.with(result,"target_stack_size",SemanticValue.intValue(target.getInt(meta)));}
            catch(IllegalAccessException failure){throw new IOException("Buffer目标数量读取失败",failure);}
        }
        void apply(Object meta,SemanticValue values)throws IOException{
            int index=0;for(String key:GregTechBufferProfile.FLAGS.keySet())call(set[index++],meta,SemanticFields.flag(values,key));
            try{target.setInt(meta,SemanticFields.integer(values,"target_stack_size",-1));}
            catch(IllegalAccessException failure){throw new IOException("Buffer目标数量写入失败",failure);}
        }
        static void write(SemanticValue values,NBTTagCompound tag){
            for(java.util.Map.Entry<String,String> mapping:GregTechBufferProfile.FLAGS.entrySet())tag.setBoolean(mapping.getValue(),SemanticFields.flag(values,mapping.getKey()));
            tag.setInteger("mTargetStackSize",SemanticFields.integer(values,"target_stack_size",-1));
        }
    }
    private static ForgeBlockContent.HostEncodingGap gap(String reason){return new ForgeBlockContent.HostEncodingGap(reason);}
}
