package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.nbt.NBTTagCompound;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDigitalChestProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 数字箱配置、资源与库存投影共属同一固定binding，配置失败不抹掉独立实物报价。 */
public final class GregTechDigitalChestBinding implements GregTechMetaBindings.Binding {
    @Override public GregTechResourceOperations.LocalAction localResourceAction(ForgeGregTechMachines.Definition definition) {
        if (definition.digitalChest == null) return null;
        return club.heiqi.qz_architect.gtnh.forge.construction.GregTechDigitalChestConstruction.action();
    }
    private static final GregTechDigitalChestProfile PROFILE=new GregTechDigitalChestProfile();
    private static final Set<Integer> OWNED=Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(0,1,2)));
    public static boolean supported(Object prototype){if(prototype==null)return false;String name=prototype.getClass().getName();return name.equals("gregtech.common.tileentities.storage.MTESuperChest")||name.equals(GregTechDigitalChestStore.QUANTUM);}
    @Override public boolean requiresConfiguration() { return true; }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        return definition.digitalChest == null ? "数字箱缺少固定Store能力" : "";
    }
    @Override public boolean probe(Object prototype){return supported(prototype);}
    private GregTechDigitalChestStore store(ForgeGregTechMachines.Definition definition)throws IOException{if(definition.digitalChest==null)throw new ForgeBlockContent.HostEncodingGap("数字箱缺少固定Store ABI");return definition.digitalChest;}
    @Override public SemanticValue captureResources(ForgeGregTechMachines.Definition definition,NBTTagCompound source)throws IOException{return SemanticValue.properties(SemanticValue.property(GregTechDigitalChestProfile.RESOURCE,store(definition).capture(source)));}
    @Override public SemanticValue captureLiveResources(ForgeGregTechMachines.Definition definition,Object meta)throws IOException{return SemanticValue.properties(SemanticValue.property(GregTechDigitalChestProfile.RESOURCE,store(definition).observe(meta)));}
    @Override public Set<Integer> ownedInventorySlots(ForgeGregTechMachines.Definition definition,SemanticValue resources)throws IOException{String p=PROFILE.resourceProblem(resources);if(!p.isEmpty())throw new ForgeBlockContent.HostEncodingGap(p);return OWNED;}
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition,NBTTagCompound source,NBTTagCompound physical,int slots)throws IOException{
        if(slots!=3)throw new ForgeBlockContent.HostEncodingGap("数字箱必须保持原三槽布局");
        store(definition).displayProblem(source);return SemanticValue.properties(SemanticValue.property("void_overflow",SemanticValue.bool(source.getBoolean("mVoidOverflow"))),SemanticValue.property("filter_enabled",SemanticValue.bool(!source.getBoolean("mDisableFilter"))));
    }
    @Override public void preflightResources(ForgeGregTechMachines.Definition definition,SemanticValue resources)throws IOException{store(definition).require(SemanticFields.get(resources,GregTechDigitalChestProfile.RESOURCE));}
    @Override public void preflight(ForgeGregTechMachines.Definition definition,SemanticValue values,Object meta)throws IOException{
        String problem=PROFILE.validate(values);if(!problem.isEmpty())throw new ForgeBlockContent.HostEncodingGap(problem);
        if(meta!=null)store(definition).preflightConfiguration(meta,values);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition,SemanticValue values,Object meta)throws IOException{preflight(definition,values,meta);store(definition).applyConfiguration(meta,values);}
    @Override public void write(ForgeGregTechMachines.Definition definition,SemanticValue values,NBTTagCompound tag)throws IOException{preflight(definition,values,null);tag.setBoolean("mVoidOverflow",SemanticFields.flag(values,"void_overflow"));tag.setBoolean("mDisableFilter",!SemanticFields.flag(values,"filter_enabled"));}
    @Override public void writeResources(ForgeGregTechMachines.Definition definition,SemanticValue resources,NBTTagCompound tag)throws IOException{store(definition).writeTag(SemanticFields.get(resources,GregTechDigitalChestProfile.RESOURCE),tag);}
}
