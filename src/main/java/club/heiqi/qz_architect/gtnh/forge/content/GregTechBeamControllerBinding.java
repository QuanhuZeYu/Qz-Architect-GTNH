package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.Collections;
import java.util.EnumSet;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechBeamControllerProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;

/** 两台真实GUI输入配置；Crafter只有标准配置与独立资源，不制造额外玩家配置。 */
public final class GregTechBeamControllerBinding implements GregTechMetaBindings.Binding {
    private static final String ID=GregTechBeamControllerProfile.ID;
    private static final GregTechConfiguration.Declaration CONFIGURATION=new GregTechConfiguration.Declaration(Collections.singleton(ID),Collections.emptySet(),true,EnumSet.of(GregTechConfiguration.Role.RESTORE_PLACEMENT,GregTechConfiguration.Role.RESTORE_FINAL));
    private final Object prototype; private final GregTechBeamControllerFacts.Source source; private final GregTechBeamControllerFacts.Operations operations;
    private final Throwable sourceFailure,operationFailure;
    public GregTechBeamControllerBinding() { prototype=null; source=null; operations=null; sourceFailure=operationFailure=null; }
    private GregTechBeamControllerBinding(Object prototype) {
        this.prototype=prototype; GregTechBeamControllerFacts.Source found=null; Throwable failure=null;
        try { found=new GregTechBeamControllerFacts.Source(prototype); } catch(ReflectiveOperationException|IOException|LinkageError unavailable) { failure=GregTechAbi.expectedFailure(unavailable); }
        source=found; sourceFailure=failure; GregTechBeamControllerFacts.Operations op=null; failure=null;
        if(found!=null) try { op=new GregTechBeamControllerFacts.Operations(found); } catch(ReflectiveOperationException|IOException|LinkageError unavailable) { failure=GregTechAbi.expectedFailure(unavailable); }
        operations=op; operationFailure=failure;
    }
    @Override public boolean probe(Object value) { GregTechBeamControllerFacts.Kind k=GregTechBeamControllerFacts.Kind.find(value); return k!=null&&k!=GregTechBeamControllerFacts.Kind.CRAFTER; }
    @Override public boolean requiredFor(Object value) { return probe(value); }
    @Override public boolean requiresConfiguration() { return true; }
    @Override public GregTechMetaBindings.Binding bindEntry(Object value) { return probe(value)?new GregTechBeamControllerBinding(value):null; }
    @Override public GregTechMetaBindings.Binding bindRequiredEntry(Object value,GregTechMetaBindings.Binding op) { return op instanceof GregTechBeamControllerBinding&&((GregTechBeamControllerBinding)op).prototype==value?op:bindEntry(value); }
    @Override public GregTechConfiguration.Declaration configurationDeclaration() { return prototype==null?null:CONFIGURATION; }
    private GregTechBeamControllerFacts.Source source(ForgeGregTechMachines.Definition d,Object meta) throws IOException {
        if(d==null||d.prototype()!=prototype||d.profiles.binding(ID)!=this&&d.profiles.requiredBinding(ID)!=this) throw GregTechBeamControllerFacts.gap("配置固定用途变化");
        if(source==null) { if(sourceFailure!=null) throw GregTechAbi.expectedGap("束流配置来源不可用",sourceFailure); throw GregTechBeamControllerFacts.gap("配置来源尚未绑定"); }
        source.require(d,meta); return source;
    }
    private GregTechBeamControllerFacts.Operations operations(ForgeGregTechMachines.Definition d,Object meta) throws IOException {
        source(d,meta); if(operations==null) { if(operationFailure!=null) throw GregTechAbi.expectedGap("束流GUI配置操作不可用",operationFailure); throw GregTechBeamControllerFacts.gap("GUI操作尚未绑定"); } return operations;
    }
    @Override public boolean supportsProfileConfiguration(ForgeGregTechMachines.Definition d) { return d!=null&&d.prototype()==prototype&&source!=null; }
    // 同MTE直配由标准Multiblock唯一owner调度；本模块只提供所属GUI字段操作。
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition d,NBTTagCompound raw,NBTTagCompound physical,int slots) throws IOException {
        if(slots!=2) throw GregTechBeamControllerFacts.gap("普通库存必须为两槽"); return source(d,null).decode(raw);
    }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition d,Object meta,SemanticValue values) throws IOException { return source(d,meta).configuration(meta); }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition d,SemanticValue state) {
        try {
            GregTechBeamControllerFacts.Source f=source(d,null); SemanticValue value=GregTechMetaProfiles.values(state,ID); GregTechBeamControllerFacts.checked(value);
            if(!value.propertyValues().keySet().equals(f.roots())) throw GregTechBeamControllerFacts.gap("配置根与精确型号不符"); return "";
        } catch(IOException unavailable) { return unavailable.getMessage(); }
    }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition d,SemanticValue state) { return requiredStateProblem(d,state); }
    @Override public void preflight(ForgeGregTechMachines.Definition d,SemanticValue value,Object meta) throws IOException {
        GregTechBeamControllerFacts.checked(value); GregTechBeamControllerFacts.Source f=source(d,meta);
        if(!value.propertyValues().keySet().equals(f.roots())) throw GregTechBeamControllerFacts.gap("GUI配置不属于该精确叶");
        if(meta!=null) requireCold(d,meta);
    }
    private void requireCold(ForgeGregTechMachines.Definition d,Object meta) throws IOException { operations(d,meta).preflight(d,source.configuration(meta),meta); }
    @Override public void preflightActor(ForgeGregTechMachines.Definition d,SemanticValue value,Object meta,EntityPlayer actor) throws IOException {
        preflight(d,value,meta); GregTechBeamControllerFacts.Operations op=operations(d,meta);
        if(actor!=null||meta!=null&&!value.equals(source.configuration(meta))) op.actor(d,meta,actor);
    }
    @Override public void apply(ForgeGregTechMachines.Definition d,SemanticValue value,Object meta) throws IOException { apply(d,value,meta,null); }
    @Override public void apply(ForgeGregTechMachines.Definition d,SemanticValue value,Object meta,EntityPlayer actor) throws IOException { preflight(d,value,meta); operations(d,meta).apply(d,value,meta,actor); }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile,NBTTagCompound tag) {}
    @Override public void write(ForgeGregTechMachines.Definition d,SemanticValue value,NBTTagCompound tag) throws IOException {
        preflight(d,value,null); operations(d,null); source.defaults(tag);
        // 只为全新载体给构造默认。目标GUI配置在赋主后由public字段操作施加。
    }
    @Override public void writeExisting(ForgeGregTechMachines.Definition d,SemanticValue value,NBTTagCompound tag) throws IOException { preflight(d,value,null); operations(d,null); }
    @Override public void preflightReload(ForgeGregTechMachines.Definition d,SemanticValue state,TileEntity tile,Object meta,GregTechConfiguration.Role role) throws IOException {
        if(role!=GregTechConfiguration.Role.RESTORE_PLACEMENT&&role!=GregTechConfiguration.Role.RESTORE_FINAL) throw GregTechBeamControllerFacts.gap("GUI配置不支持该重载角色");
        preflight(d,GregTechMetaProfiles.values(state,ID),meta); operations(d,meta);
    }
    @Override public void verifyReload(ForgeGregTechMachines.Definition d,SemanticValue state,TileEntity tile,Object meta,GregTechConfiguration.Role role) throws IOException {
        preflightReload(d,state,tile,meta,role); if(!GregTechMetaProfiles.values(state,ID).equals(source.configuration(meta))) throw GregTechBeamControllerFacts.gap("GUI完整配置回读不符");
    }
}
