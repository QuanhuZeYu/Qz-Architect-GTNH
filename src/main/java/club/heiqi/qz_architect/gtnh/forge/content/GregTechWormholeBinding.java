package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.Collections;
import java.util.EnumSet;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechWormholeProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;

/** 虫洞仅通过真实非蹲工具切换超频；网络身份另有固定owner。 */
public final class GregTechWormholeBinding implements GregTechMetaBindings.Binding {
    private static final String ID=GregTechWormholeProfile.ID;
    private static final GregTechConfiguration.Declaration CONFIGURATION=new GregTechConfiguration.Declaration(Collections.singleton(ID),Collections.emptySet(),true,EnumSet.of(GregTechConfiguration.Role.RESTORE_PLACEMENT,GregTechConfiguration.Role.RESTORE_FINAL));
    private final Object prototype; private final GregTechWormholeFacts.Source source; private final GregTechWormholeFacts.Operations operations;
    private final Throwable sourceFailure,operationFailure;
    public GregTechWormholeBinding() { prototype=null; source=null; operations=null; sourceFailure=operationFailure=null; }
    private GregTechWormholeBinding(Object prototype) {
        this.prototype=prototype; GregTechWormholeFacts.Source found=null; Throwable failure=null;
        try { found=new GregTechWormholeFacts.Source(prototype); } catch(ReflectiveOperationException|IOException|LinkageError unavailable) { failure=GregTechAbi.expectedFailure(unavailable); }
        source=found; sourceFailure=failure; GregTechWormholeFacts.Operations op=null; failure=null;
        if(found!=null) try { op=new GregTechWormholeFacts.Operations(found); } catch(ReflectiveOperationException|IOException|LinkageError unavailable) { failure=GregTechAbi.expectedFailure(unavailable); }
        operations=op; operationFailure=failure;
    }
    @Override public boolean probe(Object value) { return GregTechWormholeFacts.matches(value); }
    @Override public boolean requiredFor(Object value) { return probe(value); }
    @Override public boolean requiresConfiguration() { return true; }
    @Override public GregTechMetaBindings.Binding bindEntry(Object value) { return probe(value)?new GregTechWormholeBinding(value):null; }
    @Override public GregTechMetaBindings.Binding bindRequiredEntry(Object value,GregTechMetaBindings.Binding op) { return op instanceof GregTechWormholeBinding&&((GregTechWormholeBinding)op).prototype==value?op:bindEntry(value); }
    @Override public GregTechConfiguration.Declaration configurationDeclaration() { return prototype==null?null:CONFIGURATION; }
    private GregTechWormholeFacts.Source source(ForgeGregTechMachines.Definition d,Object meta) throws IOException {
        if(d==null||d.prototype()!=prototype||d.profiles.binding(ID)!=this&&d.profiles.requiredBinding(ID)!=this) throw GregTechWormholeFacts.gap("配置固定用途变化");
        if(source==null) { if(sourceFailure!=null) throw GregTechAbi.expectedGap("虫洞配置来源不可用",sourceFailure); throw GregTechWormholeFacts.gap("配置来源尚未绑定"); }
        source.require(d,meta); return source;
    }
    private GregTechWormholeFacts.Operations operations(ForgeGregTechMachines.Definition d,Object meta) throws IOException {
        source(d,meta); if(operations==null) { if(operationFailure!=null) throw GregTechAbi.expectedGap("虫洞GUI配置操作不可用",operationFailure); throw GregTechWormholeFacts.gap("GUI操作尚未绑定"); } return operations;
    }
    @Override public boolean supportsProfileConfiguration(ForgeGregTechMachines.Definition d) { return d!=null&&d.prototype()==prototype&&source!=null; }
    // 同MTE直配由标准Multiblock唯一owner调度；本模块只提供所属GUI字段操作。
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition d,NBTTagCompound raw,NBTTagCompound physical,int slots) throws IOException {
        if(slots!=2) throw GregTechWormholeFacts.gap("普通库存必须为两槽"); return source(d,null).decode(raw);
    }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition d,Object meta,SemanticValue values) throws IOException { return source(d,meta).configuration(meta); }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition d,SemanticValue state) {
        try {
            GregTechWormholeFacts.Source f=source(d,null); SemanticValue value=GregTechMetaProfiles.values(state,ID); GregTechWormholeFacts.checked(value);
             return "";
        } catch(IOException unavailable) { return unavailable.getMessage(); }
    }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition d,SemanticValue state) { return requiredStateProblem(d,state); }
    @Override public void preflight(ForgeGregTechMachines.Definition d,SemanticValue value,Object meta) throws IOException {
        GregTechWormholeFacts.checked(value); GregTechWormholeFacts.Source f=source(d,meta);

        if(meta!=null) requireCold(d,meta);
    }
    private void requireCold(ForgeGregTechMachines.Definition d,Object meta) throws IOException { operations(d,meta).preflight(d,source.configuration(meta),meta); }
    @Override public void preflightActor(ForgeGregTechMachines.Definition d,SemanticValue value,Object meta,EntityPlayer actor) throws IOException {
        preflight(d,value,meta); GregTechWormholeFacts.Operations op=operations(d,meta);
        if(actor!=null||meta!=null&&!value.equals(source.configuration(meta))) op.actor(d,meta,actor);
    }
    @Override public void apply(ForgeGregTechMachines.Definition d,SemanticValue value,Object meta) throws IOException { apply(d,value,meta,null); }
    @Override public void apply(ForgeGregTechMachines.Definition d,SemanticValue value,Object meta,EntityPlayer actor) throws IOException { preflight(d,value,meta); operations(d,meta).apply(d,value,meta,actor); }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile,NBTTagCompound tag) {}
    @Override public void write(ForgeGregTechMachines.Definition d,SemanticValue value,NBTTagCompound tag) throws IOException {
        preflight(d,value,null); operations(d,null); tag.setBoolean("mAllowOverclocks",true);
        // 只给全新载体构造默认，目标超频在赋主后用正常工具操作。
    }
    @Override public void writeExisting(ForgeGregTechMachines.Definition d,SemanticValue value,NBTTagCompound tag) throws IOException { preflight(d,value,null); operations(d,null); }
    @Override public void preflightReload(ForgeGregTechMachines.Definition d,SemanticValue state,TileEntity tile,Object meta,GregTechConfiguration.Role role) throws IOException {
        if(role!=GregTechConfiguration.Role.RESTORE_PLACEMENT&&role!=GregTechConfiguration.Role.RESTORE_FINAL) throw GregTechWormholeFacts.gap("GUI配置不支持该重载角色");
        preflight(d,GregTechMetaProfiles.values(state,ID),meta); operations(d,meta);
    }
    @Override public void verifyReload(ForgeGregTechMachines.Definition d,SemanticValue state,TileEntity tile,Object meta,GregTechConfiguration.Role role) throws IOException {
        preflightReload(d,state,tile,meta,role); if(!GregTechMetaProfiles.values(state,ID).equals(source.configuration(meta))) throw GregTechWormholeFacts.gap("GUI完整配置回读不符");
    }
}
