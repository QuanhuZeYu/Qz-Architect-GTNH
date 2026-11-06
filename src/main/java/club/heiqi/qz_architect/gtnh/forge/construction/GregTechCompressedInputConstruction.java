package club.heiqi.qz_architect.gtnh.forge.construction;

import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;
import club.heiqi.qz_architect.core.construction.ConstructionCapability;
import club.heiqi.qz_architect.core.construction.ConstructionData.Actual;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.construction.ConstructionData.Result;
import club.heiqi.qz_architect.core.construction.ConstructionData.Status;
import club.heiqi.qz_architect.core.construction.ConstructionStatus.Mode;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCompressedInputProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDigitalChestProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechCompressedInputBinding;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 本地AE库是一份INSTALL/预扣/回执；slot布局与LONG实际量一起回证。 */
public final class GregTechCompressedInputConstruction implements ConstructionCapability {
    private final ConstructionCapability delegate;private final ForgeBlockContent content;
    public GregTechCompressedInputConstruction(ConstructionCapability delegate,ForgeBlockContent content){this.delegate=delegate;this.content=content;}
    @Override public Result compare(ContentRecord target,Actual actual,Mode mode){return plan(target,actual,mode,false).result;}
    @Override public Plan plan(ContentRecord target,Actual actual,Mode mode,boolean force){Plan local=local(actual,mode,force,content);return local==null?delegate.plan(target,actual,mode,force):local;}
    @Override public Plan planStatic(ContentRecord target,Actual actual,Mode mode,boolean force){Plan local=local(actual,mode,force,content);return local==null?delegate.planStatic(target,actual,mode,force):local;}
    public static boolean canConfigure(Actual actual,Mode mode,ForgeBlockContent content){Plan plan=local(actual,mode,false,content);return plan!=null&&plan.action!=null;}
    private static Plan local(Actual actual,Mode mode,boolean force,ForgeBlockContent content){
        if(mode!=Mode.SURVIVAL||actual==null||actual.target==null||actual.target.interpretation==null||actual.state==null||!actual.tileEntity)return null;Interpretation target=actual.target.interpretation;
        if(!actual.identity.equals(target.identity)||!Objects.equals(SemanticFields.text(target.state,"machine"),SemanticFields.text(actual.state,"machine")))return null;
        try{ForgeGregTechMachines.Definition definition=ForgeGregTechMachines.from(content).definition(target.state);if(definition.compressedInput==null || GregTechCompressedInputProfile.resource(target.state)==null)return null;
            if(!target.semanticComplete||!target.problem.isEmpty()||!actual.problem.isEmpty()||!actual.members.isEmpty()||!actual.target.members.isEmpty())return unsupported("压缩库动作需要完整单格目标与现场");
            definition.compressedInput.require(target.state);definition.compressedInput.require(actual.state);if(!remainder(target.comparisonState(),definition).equals(remainder(actual.state,definition)))return null;
            SemanticValue wanted=GregTechCompressedInputProfile.resource(target.state),held=GregTechCompressedInputProfile.resource(actual.state);List<Material> materials;
            try{materials=GregTechDigitalChestProfile.materials(GregTechCompressedInputProfile.delta(wanted,held));}catch(IllegalArgumentException conflict){return new Plan(Result.of(Status.CONFLICT,conflict.getMessage()),null);}
            if(GregTechCompressedInputProfile.addsZero(wanted,held))return unsupported("新增零数量身份没有正常配置入口");
            if(materials.isEmpty())return configuration(target.state,definition).equals(configuration(actual.state,definition))?new Plan(Result.of(Status.SATISFIED,"压缩库逐槽完整key/LONG已满足"),null):null;
            definition.compressedInput.requireSurvival(target.state,held);
            return new Plan(Result.of(Status.NEEDED,"单次补齐本地AE库正差量"),new Action(Operation.INSTALL,Collections.singletonList(new Placement(actual.target,actual.identity,target.state,true,actual)),force,materials,Collections.emptyList()));
        }catch(IOException|IllegalArgumentException|ArithmeticException unavailable){return unsupported(unavailable.getMessage());}
    }
    public static Outcome executeLocal(WorldServer world,int[] p,Action action,ForgeBlockContent content,UUID actor,BooleanSupplier live)throws IOException {
        if(action.operation!=Operation.INSTALL||action.expected==null||!action.expected.tileEntity||action.target.interpretation==null)return null;
        ForgeGregTechMachines machines=ForgeGregTechMachines.from(content);ForgeGregTechMachines.Definition definition;
        try{definition=machines.definition(action.state);}catch(ForgeBlockContent.HostEncodingGap gap){return null;}if(definition.compressedInput==null)return null;
        if(action.materials.isEmpty())return null;
        if(action.placements.size()!=1||!action.placements.get(0).tileEntity||actor==null||!live.getAsBoolean()||!action.returned.isEmpty()||!action.target.interpretation.semanticComplete||!action.target.interpretation.problem.isEmpty()||!action.state.equals(action.target.interpretation.state)||!action.identity.equals(action.expected.identity)||!action.identity.equals(action.target.interpretation.identity))return unchanged("压缩库行动/授权不完整");
        TileEntity tile=world.getTileEntity(p[0],p[1],p[2]);Object meta;GregTechCompressedInputBinding.Session session;SemanticValue beforeResource;boolean configure;
        try{if(tile==null||!definition.matches(tile)||!GregTechFluidConstruction.owner(tile,actor)||GregTechFluidConstruction.player(world,actor)==null)return unchanged("压缩库原型或归属变化");
            Interpretation before=GregTechFluidConstruction.observe(world,p,tile,action,content);if(before==null||!before.semanticComplete||!before.problem.isEmpty()||!before.identity.equals(action.expected.identity)||world.getBlockMetadata(p[0],p[1],p[2])!=action.expected.sourceToken||!action.expected.state.equals(before.comparisonState()))return unchanged("压缩库expected现场已变化");
            Plan checked=local(new Actual(action.target,before.identity,before.comparisonState(),action.expected.sourceToken,true,action.expected.solidSupport,Collections.emptyList(),false,before.problem),Mode.SURVIVAL,action.force,content);if(checked==null||checked.action==null||!same(action.materials,checked.action.materials))return unchanged("压缩库本次逐槽差量与预扣不符");
            meta=tile.getClass().getMethod("getMetaTileEntity").invoke(tile);definition.compressedInput.preflightConfiguration(definition,meta,action.state);beforeResource=definition.compressedInput.read(meta);configure=!configuration(action.state,definition).equals(configuration(before.state,definition));session=definition.compressedInput.prepare(meta,action.state,!configure);
            if(!same(action.materials,session.materials())||!live.getAsBoolean()||tile!=world.getTileEntity(p[0],p[1],p[2]))return unchanged("压缩库写前材料/授权变化");
        }catch(GregTechCompressedInputBinding.Uncertain mutated){return unknown("压缩库原模拟违反无变更合同",mutated);}
        catch(ReflectiveOperationException|IOException|RuntimeException failure){return new Outcome(Disposition.UNCHANGED,false,Collections.emptyList(),Collections.emptyList(),"压缩库只读预检未写入",ForgeGregTechMachines.cause(failure));}
        try{if(configure){machines.configureBound(tile,definition.compressedInput.configurationState(meta,action.state));if(!beforeResource.equals(definition.compressedInput.read(meta)))return unknown("压缩库配置改变已持有LONG存量",null);session=definition.compressedInput.prepare(meta,action.state,true);}
            if(!live.getAsBoolean()||tile!=world.getTileEntity(p[0],p[1],p[2])||!definition.matches(tile)||tile.getClass().getMethod("getMetaTileEntity").invoke(tile)!=meta||!GregTechFluidConstruction.owner(tile,actor)||GregTechFluidConstruction.player(world,actor)==null)return unknown("压缩库写边界现场/授权变化",null);
            List<Material> used=session.write();tile.markDirty();world.markBlockForUpdate(p[0],p[1],p[2]);Interpretation after=GregTechFluidConstruction.observe(world,p,tile,action,content);
            if(!same(action.materials,used)||!live.getAsBoolean()||tile!=world.getTileEntity(p[0],p[1],p[2])||!definition.matches(tile)||tile.getClass().getMethod("getMetaTileEntity").invoke(tile)!=meta||!GregTechFluidConstruction.owner(tile,actor)||GregTechFluidConstruction.player(world,actor)==null||world.getBlockMetadata(p[0],p[1],p[2])!=action.expected.sourceToken||after==null||!after.semanticComplete||!after.problem.isEmpty()||!action.target.interpretation.comparisonState().equals(after.comparisonState()))return unknown("压缩库LONG/ghost/附件/完整正式读回不符",null);
            return new Outcome(Disposition.APPLIED,true,used,Collections.emptyList(),"压缩库逐槽实际LONG差量已写入");
        }catch(ReflectiveOperationException|IOException|RuntimeException failure){return unknown("压缩库首次写入后异常，保留全部预扣",ForgeGregTechMachines.cause(failure));}
    }
    public static void applyInstalled(TileEntity tile,SemanticValue state,ForgeGregTechMachines.Definition definition)throws IOException,ReflectiveOperationException {
        if(definition.compressedInput==null || GregTechCompressedInputProfile.resource(state)==null)return;Object meta=tile.getClass().getMethod("getMetaTileEntity").invoke(tile);SemanticValue before=definition.compressedInput.read(meta);if(!before.equals(GregTechCompressedInputProfile.empty()))throw new IOException("压缩库新机AE槽必须全部null，不能抵扣原存量");
        definition.compressedInput.prepare(meta,state,true).write();definition.compressedInput.verifyRestored(definition,meta,state);
    }
    private static SemanticValue configuration(SemanticValue state,ForgeGregTechMachines.Definition definition){SemanticValue profiles=SemanticFields.get(state,"profiles"),cfg=SemanticValue.properties();for(String id:GregTechCompressedInputBinding.configurationIds(definition.prototype()))cfg=SemanticFields.with(cfg,id,SemanticFields.get(profiles,id));return cfg;}
    private static SemanticValue remainder(SemanticValue state,ForgeGregTechMachines.Definition definition){SemanticValue profiles=SemanticFields.get(state,"profiles");for(String id:GregTechCompressedInputBinding.configurationIds(definition.prototype()))profiles=SemanticFields.without(profiles,id);state=profiles==null||profiles.propertyValues().isEmpty()?SemanticFields.without(state,"profiles"):SemanticFields.with(state,"profiles",profiles);SemanticValue resources=SemanticFields.without(SemanticFields.get(state,"resources"),GregTechCompressedInputProfile.RESOURCE);return SemanticFields.with(state,"resources",resources);}
    private static boolean same(List<Material> a,List<Material>b){if(a.size()!=b.size())return false;for(int i=0;i<a.size();i++)if(a.get(i).count!=b.get(i).count||!club.heiqi.qz_architect.gtnh.forge.content.GregTechMultiInputBinding.sameKey(a.get(i),b.get(i)))return false;return true;}
    private static Plan unsupported(String reason){return new Plan(Result.of(Status.UNSUPPORTED,reason),null);}
    private static Outcome unchanged(String reason){return new Outcome(Disposition.UNCHANGED,false,Collections.emptyList(),Collections.emptyList(),reason);}
    private static Outcome unknown(String reason,Throwable cause){return new Outcome(Disposition.UNKNOWN,false,Collections.emptyList(),Collections.emptyList(),reason,cause);}
}
