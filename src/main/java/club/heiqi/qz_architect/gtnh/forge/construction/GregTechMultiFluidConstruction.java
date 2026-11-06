package club.heiqi.qz_architect.gtnh.forge.construction;

import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Action;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Disposition;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Operation;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Outcome;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Plan;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Placement;
import club.heiqi.qz_architect.core.construction.ConstructionData.Actual;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.construction.ConstructionData.Result;
import club.heiqi.qz_architect.core.construction.ConstructionData.Status;
import club.heiqi.qz_architect.core.construction.ConstructionStatus.Mode;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechFluidMaterials;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHatchProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMultiInputProfile;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechMultiInputBinding;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 单槽wrapper的有限四槽分派；同一Host INSTALL预扣、expected、权限和Outcome语义。 */
final class GregTechMultiFluidConstruction {
    private GregTechMultiFluidConstruction() {}
    static Plan local(Actual actual,Mode mode,boolean force,ForgeBlockContent content) {
        if(mode!=Mode.SURVIVAL||actual==null||actual.target==null||actual.target.interpretation==null||!actual.tileEntity||actual.state==null)return null;
        Interpretation target=actual.target.interpretation;
        if(!actual.identity.equals(target.identity)||!Objects.equals(SemanticFields.text(target.state,"machine"),SemanticFields.text(actual.state,"machine")))return null;
        try {
            ForgeGregTechMachines.Definition definition=ForgeGregTechMachines.from(content).definition(target.state);if(definition.multiInput==null)return null;
            if(!target.semanticComplete||!target.problem.isEmpty()||!actual.problem.isEmpty())return unsupported("MultiInput需要完整目标与现场");
            if(!actual.members.isEmpty()||!actual.target.members.isEmpty())return unsupported("MultiInput资源动作仅受理单格四槽");
            definition.multiInput.require(target.state);definition.multiInput.require(actual.state);
            if(!Objects.equals(remainder(target.comparisonState()),remainder(actual.state)))return null;
            if (GregTechMetaResources.resource(target.state,"fluids")==null) return null;
            SemanticValue wanted=GregTechMultiInputBinding.fluidState(target.state),before=GregTechMultiInputBinding.fluidState(actual.state);
            int[] delta=GregTechMultiInputBinding.deltas(wanted,before);
            if(delta==null)return new Plan(Result.of(Status.CONFLICT,"MultiInput保留异种/tag变化、槽位减少或删除的现场"),null);
            if(zeroIdentity(wanted,before))return unsupported("MultiInput null到零身份仅创造精确恢复");
            List<Material> materials=GregTechMultiInputBinding.materialDelta(wanted,delta);
            boolean configuration=!Objects.equals(GregTechMetaProfiles.values(target.state,GregTechHatchProfiles.FLUID_INPUT_ID),GregTechMetaProfiles.values(actual.state,GregTechHatchProfiles.FLUID_INPUT_ID));
            if(materials.isEmpty())return configuration?null:new Plan(Result.of(Status.SATISFIED,"MultiInput四槽已满足目标"),null);
            definition.multiInput.requireSurvival(target.state,before);
            return new Plan(Result.of(Status.NEEDED,"一次补齐四槽正差量，按完整流体key汇总预扣"),new Action(Operation.INSTALL,Collections.singletonList(new Placement(actual.target,actual.identity,target.state,true,actual)),force,materials,Collections.emptyList()));
        }catch(ForgeBlockContent.HostEncodingGap unavailable){return unsupported(unavailable.getMessage());}
        catch(IOException invalid){return unsupported("MultiInput流体规范无效："+invalid.getMessage());}
    }
    static Outcome execute(WorldServer world,int[] p,Action action,ForgeBlockContent content,UUID actor,BooleanSupplier live)throws IOException {
        if(action.operation!=Operation.INSTALL||action.expected==null||!action.expected.tileEntity||action.materials.isEmpty())return null;
        for(Material material:action.materials)if(!GregTechFluidMaterials.ID.equals(material.identity))return null;
        if(action.placements.size()!=1||!action.placements.get(0).tileEntity||actor==null||!live.getAsBoolean()||!action.returned.isEmpty()||action.target.interpretation==null||!action.target.interpretation.semanticComplete||!action.target.interpretation.problem.isEmpty()||!action.state.equals(action.target.interpretation.state)||!action.identity.equals(action.target.interpretation.identity)||!action.identity.equals(action.expected.identity))return unchanged("MultiInput行动/授权不完整");
        TileEntity tile=world.getTileEntity(p[0],p[1],p[2]);ForgeGregTechMachines machines=ForgeGregTechMachines.from(content);ForgeGregTechMachines.Definition definition;Object meta;GregTechMultiInputBinding.Session session;boolean configuration;
        try {
            definition=machines.definition(action.state);if(definition.multiInput==null)return null;
            if(tile==null||!definition.matches(tile)||!GregTechFluidConstruction.owner(tile,actor)||GregTechFluidConstruction.player(world,actor)==null)return unchanged("MultiInput所属现场或玩家变化");
            Interpretation before=GregTechFluidConstruction.observe(world,p,tile,action,content);
            if(before==null||!before.semanticComplete||!before.problem.isEmpty()||!action.expected.identity.equals(before.identity)||world.getBlockMetadata(p[0],p[1],p[2])!=action.expected.sourceToken||!Objects.equals(action.expected.state,before.comparisonState()))return unchanged("MultiInput expected已变化");
            Plan checked=local(new Actual(action.target,before.identity,before.comparisonState(),action.expected.sourceToken,true,action.expected.solidSupport,Collections.emptyList(),false,before.problem),Mode.SURVIVAL,action.force,content);
            if(checked==null||checked.action==null||!sameMaterials(action.materials,checked.action.materials))return unchanged("MultiInput预扣与本次四槽差量不符");
            meta=tile.getClass().getMethod("getMetaTileEntity").invoke(tile);definition.multiInput.preflightConfiguration(definition,action.state,meta);
            configuration=!Objects.equals(GregTechMetaProfiles.values(action.state,GregTechHatchProfiles.FLUID_INPUT_ID),GregTechMetaProfiles.values(before.state,GregTechHatchProfiles.FLUID_INPUT_ID));
            session=definition.multiInput.prepare(meta,action.state,!configuration);
            if(!sameMaterials(action.materials,session.materials())||!live.getAsBoolean()||tile!=world.getTileEntity(p[0],p[1],p[2])||!GregTechFluidConstruction.owner(tile,actor))return unchanged("MultiInput写前授权/四槽材料变化");
        }catch(GregTechMultiInputBinding.Uncertain mutation){return unknown("MultiInput模拟违反原生不变合同",mutation);}
        catch(ForgeBlockContent.HostEncodingGap unavailable){return unchanged(unavailable.getMessage());}
        catch(ReflectiveOperationException|IOException|RuntimeException invalid){return new Outcome(Disposition.UNCHANGED,false,Collections.emptyList(),Collections.emptyList(),"MultiInput只读预检未发起付费写入",ForgeGregTechMachines.cause(invalid));}
        try {
            if(configuration)machines.configureBound(tile,action.state);
            if(!live.getAsBoolean()||tile!=world.getTileEntity(p[0],p[1],p[2])||!definition.matches(tile)||tile.getClass().getMethod("getMetaTileEntity").invoke(tile)!=meta||!GregTechFluidConstruction.owner(tile,actor)||GregTechFluidConstruction.player(world,actor)==null)return unknown("MultiInput配置/写边界现场变化",null);
            List<Material> used=session.write();tile.markDirty();world.markBlockForUpdate(p[0],p[1],p[2]);
            Interpretation after=GregTechFluidConstruction.observe(world,p,tile,action,content);
            if(!sameMaterials(action.materials,used)||!live.getAsBoolean()||tile!=world.getTileEntity(p[0],p[1],p[2])||!definition.matches(tile)||tile.getClass().getMethod("getMetaTileEntity").invoke(tile)!=meta||!GregTechFluidConstruction.owner(tile,actor)||GregTechFluidConstruction.player(world,actor)==null||world.getBlockMetadata(p[0],p[1],p[2])!=action.expected.sourceToken||after==null||!after.semanticComplete||!after.problem.isEmpty()||!Objects.equals(action.target.interpretation.comparisonState(),after.comparisonState()))return unknown("MultiInput四槽/权限/完整正式读回不符",null);
            return new Outcome(Disposition.APPLIED,true,used,Collections.emptyList(),"MultiInput四槽实际正差量已共同写入");
        }catch(ReflectiveOperationException|IOException|RuntimeException failure){return unknown("MultiInput写入已发起，保留全部预扣",ForgeGregTechMachines.cause(failure));}
    }
    static void applyInstalled(TileEntity tile,SemanticValue state,ForgeGregTechMachines.Definition definition)throws IOException,ReflectiveOperationException {
        Object meta=tile.getClass().getMethod("getMetaTileEntity").invoke(tile);SemanticValue held=definition.multiInput.read(meta);if(!held.propertyValues().isEmpty())throw new IOException("MultiInput新机四槽必须全null，不能抵扣原有存量");
        if(zeroIdentity(GregTechMultiInputBinding.fluidState(state),held))throw new IOException("MultiInput新机零量身份需创造恢复");
        GregTechMultiInputBinding.Session session=definition.multiInput.prepare(meta,state,true);session.write();definition.multiInput.verifyRestored(meta,state);
    }
    static boolean zeroIdentity(SemanticValue wanted,SemanticValue before){for(int i=0;i<4;i++){String slot=GregTechMultiInputProfile.slot(i);SemanticValue value=SemanticFields.get(wanted,slot);if(value!=null&&SemanticFields.integer(value,"amount",-1)==0&&SemanticFields.get(before,slot)==null)return true;}return false;}
    private static SemanticValue remainder(SemanticValue state){
        SemanticValue profiles=SemanticFields.get(state,"profiles");if(profiles!=null){profiles=SemanticFields.without(profiles,GregTechHatchProfiles.FLUID_INPUT_ID);state=profiles.propertyValues().isEmpty()?SemanticFields.without(state,"profiles"):SemanticFields.with(state,"profiles",profiles);}
        SemanticValue resources=SemanticFields.get(state,"resources");if(resources==null)return state;SemanticValue fluids=SemanticFields.get(resources,"fluids");if(fluids!=null){for(int i=0;i<4;i++)fluids=SemanticFields.without(fluids,GregTechMultiInputProfile.slot(i));resources=SemanticFields.with(resources,"fluids",fluids);}return SemanticFields.with(state,"resources",resources);
    }
    private static boolean sameMaterials(List<Material> first,List<Material> second){if(first.size()!=second.size())return false;for(int i=0;i<first.size();i++)if(first.get(i).count!=second.get(i).count||!GregTechMultiInputBinding.sameKey(first.get(i),second.get(i)))return false;return true;}
    private static Plan unsupported(String reason){return new Plan(Result.of(Status.UNSUPPORTED,reason),null);}
    private static Outcome unchanged(String reason){return new Outcome(Disposition.UNCHANGED,false,Collections.emptyList(),Collections.emptyList(),reason);}
    private static Outcome unknown(String reason,Throwable failure){return new Outcome(Disposition.UNKNOWN,false,Collections.emptyList(),Collections.emptyList(),reason,failure);}
}
