package club.heiqi.qz_architect.gtnh.forge.construction;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.block.Block;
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
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDigitalChestProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechDigitalChestStore;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** bulk与0/1实槽在同一INSTALL内付费和确认；原tick守恒搬运不能生成第二个库存unit。 */
public final class GregTechDigitalChestConstruction implements ConstructionCapability {
    private final ConstructionCapability delegate;
    private final ForgeBlockContent content;
    public GregTechDigitalChestConstruction(ConstructionCapability delegate,ForgeBlockContent content){this.delegate=Objects.requireNonNull(delegate);this.content=Objects.requireNonNull(content);}
    @Override public Result compare(ContentRecord target,Actual actual,Mode mode){return plan(target,actual,mode,false).result;}
    @Override public Plan plan(ContentRecord target,Actual actual,Mode mode,boolean force){Plan local=local(actual,mode,force,content);return local==null?delegate.plan(target,actual,mode,force):local;}
    @Override public Plan planStatic(ContentRecord target,Actual actual,Mode mode,boolean force){Plan local=local(actual,mode,force,content);return local==null?delegate.planStatic(target,actual,mode,force):local;}
    public static boolean canConfigure(Actual actual,Mode mode,ForgeBlockContent content){Plan plan=local(actual,mode,false,content);return plan!=null&&plan.action!=null;}
    private static Plan local(Actual actual,Mode mode,boolean force,ForgeBlockContent content){
        if(mode!=Mode.SURVIVAL||actual==null||actual.target==null||actual.target.interpretation==null||!actual.tileEntity||actual.state==null)return null;
        Interpretation target=actual.target.interpretation;
        if(GregTechDigitalChestProfile.resource(target.state)==null||!actual.identity.equals(target.identity)||!Objects.equals(SemanticFields.text(actual.state,"machine"),SemanticFields.text(target.state,"machine")))return null;
        try{
            ForgeGregTechMachines.Definition definition=ForgeGregTechMachines.from(content).definition(target.state);
            if(definition.digitalChest==null || GregTechDigitalChestProfile.resource(target.state)==null)return null;
            if(!target.semanticComplete||!target.problem.isEmpty()||!actual.problem.isEmpty())return unsupported("数字箱需要完整目标与现场资源解释");
            if(!actual.members.isEmpty()||!actual.target.members.isEmpty())return unsupported("数字箱仅受理单主体布局owner");
            if(!remainder(target.comparisonState(),true).equals(remainder(actual.state,true)))return null;
            definition.digitalChest.validateLayout(definition.prototype(),target.state,false);
            Map<SemanticValue,Long> delta;
            try{delta=GregTechDigitalChestProfile.delta(GregTechDigitalChestProfile.resource(target.state),GregTechDigitalChestProfile.resource(actual.state));}
            catch(IllegalArgumentException|ArithmeticException conflict){return new Plan(Result.of(Status.CONFLICT,conflict.getMessage()),null);}
            boolean configuration=!Objects.equals(cfg(target.state),cfg(actual.state));
            if(delta.isEmpty()&&!configuration)return new Plan(Result.of(Status.SATISFIED,"数字箱完整key总量已满足，原tick布局搬运不重复收费"),null);
            List<Material> materials=GregTechDigitalChestProfile.materials(delta);
            return new Plan(Result.of(Status.NEEDED,"配置并补齐整个数字箱owner的完整key正差量"),new Action(Operation.INSTALL,
                Collections.singletonList(new Placement(actual.target,actual.identity,target.state,true,actual)),force,materials,Collections.emptyList()));
        }catch(IOException|IllegalArgumentException|ArithmeticException unavailable){return unsupported(unavailable.getMessage());}
    }
    public static Outcome executeLocal(WorldServer world,int[] p,Action action,ForgeBlockContent content,UUID actor,BooleanSupplier live)throws IOException{
        if(action.operation!=Operation.INSTALL||action.expected==null||!action.expected.tileEntity||GregTechDigitalChestProfile.resource(action.state)==null)return null;
        if(action.placements.size()!=1||actor==null||!live.getAsBoolean()||!action.returned.isEmpty()||action.target.interpretation==null
            ||!action.target.interpretation.semanticComplete||!action.target.interpretation.problem.isEmpty()||!Objects.equals(action.state,action.target.interpretation.state))return unchanged("数字箱行动目标、授权或原材料合同失效");
        ForgeGregTechMachines machines=ForgeGregTechMachines.from(content);TileEntity tile=world.getTileEntity(p[0],p[1],p[2]);
        ForgeGregTechMachines.Definition definition;Object meta;SemanticValue beforeResource;List<Material> used;
        try{
            definition=machines.definition(action.state);
            if(definition.digitalChest==null||tile==null||!definition.matches(tile)||!owner(tile,actor)||player(world,actor)==null)return unchanged("数字箱原型、归属或玩家失效");
            Interpretation before=observe(world,p,tile,action,content);
            if(before==null||!before.semanticComplete||!before.problem.isEmpty()||!action.expected.identity.equals(before.identity)
                ||world.getBlockMetadata(p[0],p[1],p[2])!=action.expected.sourceToken||!equivalent(action.expected.state,before.comparisonState()))return unchanged("数字箱expected整体资源或其它正式状态已变化");
            if(!remainder(action.target.interpretation.comparisonState(),true).equals(remainder(before.comparisonState(),true)))return unchanged("数字箱附件、主体或其它资源维度发生变化");
            beforeResource=GregTechDigitalChestProfile.resource(before.state);
            used=GregTechDigitalChestProfile.materials(GregTechDigitalChestProfile.delta(GregTechDigitalChestProfile.resource(action.state),beforeResource));
            if(!same(used,action.materials))return unchanged("数字箱完整key预扣与现场正差量不符");
            meta=tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
            definition.digitalChest.prepare(meta,action.state,beforeResource);
            if(!live.getAsBoolean()||tile!=world.getTileEntity(p[0],p[1],p[2])||!owner(tile,actor))return unchanged("数字箱写前现场或授权变化");
            if(!beforeResource.equals(definition.digitalChest.observe(meta)))return unchanged("数字箱原生资格回调后整体资源变化");
        }catch(ForgeBlockContent.HostEncodingGap unavailable){return unchanged(unavailable.getMessage());}
        catch(IllegalArgumentException|ArithmeticException conflict){return unchanged(conflict.getMessage());}
        catch(ReflectiveOperationException failure){throw new IOException("数字箱只读原生身份检查失败",ForgeGregTechMachines.cause(failure));}
        try{
            // 仅向共同配置流程提交当时持有量；付费目标不冒充纯配置资源，首写后全部失败归UNKNOWN。
            machines.configureBound(tile,definition.digitalChest.configurationState(meta,action.state));
            definition.digitalChest.write(meta,action.state,true);
            tile.markDirty();world.markBlockForUpdate(p[0],p[1],p[2]);
            if(!live.getAsBoolean()||tile!=world.getTileEntity(p[0],p[1],p[2])||!definition.matches(tile)||!owner(tile,actor))return unknown("数字箱写后现场或授权变化",null);
            Interpretation after=observe(world,p,tile,action,content);
            if(after==null||!after.semanticComplete||!after.problem.isEmpty()||!action.target.interpretation.comparisonState().equals(after.comparisonState()))return unknown("数字箱配置或精确布局未完整读回",null);
            Map<SemanticValue,Long> actual=GregTechDigitalChestProfile.delta(GregTechDigitalChestProfile.resource(after.state),beforeResource);
            if(!same(used,GregTechDigitalChestProfile.materials(actual)))return unknown("数字箱实际多重集增量与共同预扣不符",null);
            return new Outcome(Disposition.APPLIED,true,used,Collections.emptyList(),"数字箱整体配置与布局资源已确认");
        }catch(IOException|ReflectiveOperationException|RuntimeException failure){return unknown("数字箱写入已发起，保留预扣与现场",ForgeGregTechMachines.cause(failure));}
    }
    public static void applyInstalled(TileEntity tile,SemanticValue state,ForgeGregTechMachines.Definition definition)throws IOException,ReflectiveOperationException{
        if(definition.digitalChest==null || GregTechDigitalChestProfile.resource(state)==null)return;
        Object meta=tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
        SemanticValue before=definition.digitalChest.observe(meta);
        if(!GregTechDigitalChestProfile.totals(before).isEmpty())throw new IOException("数字箱新机出现未归属原资源");
        definition.digitalChest.prepare(meta,state,before);definition.digitalChest.write(meta,state,true);
        tile.markDirty();
    }
    private static SemanticValue cfg(SemanticValue state){return GregTechMetaProfiles.values(state,GregTechDigitalChestProfile.ID);}
    private static SemanticValue remainder(SemanticValue state,boolean removeCfg){
        SemanticValue resources=SemanticFields.get(state,"resources");if(resources!=null)state=SemanticFields.with(state,"resources",SemanticFields.without(resources,GregTechDigitalChestProfile.RESOURCE));
        if(removeCfg){SemanticValue profiles=SemanticFields.get(state,"profiles");if(profiles!=null){profiles=SemanticFields.without(profiles,GregTechDigitalChestProfile.ID);state=profiles.propertyValues().isEmpty()?SemanticFields.without(state,"profiles"):SemanticFields.with(state,"profiles",profiles);}}
        return state;
    }
    private static boolean equivalent(SemanticValue a,SemanticValue b){return remainder(a,false).equals(remainder(b,false))&&GregTechDigitalChestProfile.totals(GregTechDigitalChestProfile.resource(a)).equals(GregTechDigitalChestProfile.totals(GregTechDigitalChestProfile.resource(b)));}
    private static boolean same(List<Material>a,List<Material>b){if(a.size()!=b.size())return false;for(int at=0;at<a.size();at++){Material x=a.get(at),y=b.get(at);if(!x.identity.equals(y.identity)||x.damage!=y.damage||x.count!=y.count||!Arrays.equals(x.data(),y.data()))return false;}return true;}
    private static boolean owner(TileEntity tile,UUID actor)throws ReflectiveOperationException{return !(Boolean)tile.getClass().getMethod("privateAccess").invoke(tile)||actor.equals(tile.getClass().getMethod("getOwnerUuid").invoke(tile));}
    private static EntityPlayer player(WorldServer world,UUID actor){for(Object raw:world.playerEntities)if(raw instanceof EntityPlayer){EntityPlayer p=(EntityPlayer)raw;if(!p.isDead&&p.worldObj==world&&actor.equals(p.getUniqueID()))return p;}return null;}
    private static Interpretation observe(WorldServer world,int[]p,TileEntity tile,Action action,ForgeBlockContent content)throws IOException{return content.observeContent((String)Block.blockRegistry.getNameForObject(world.getBlock(p[0],p[1],p[2])),world.getBlockMetadata(p[0],p[1],p[2]),tile,action.target.interpretation);}
    private static Plan unsupported(String reason){return new Plan(Result.of(Status.UNSUPPORTED,reason),null);}
    private static Outcome unchanged(String reason){return new Outcome(Disposition.UNCHANGED,false,Collections.emptyList(),Collections.emptyList(),reason);}
    private static Outcome unknown(String reason,Throwable failure){return new Outcome(Disposition.UNKNOWN,false,Collections.emptyList(),Collections.emptyList(),reason,failure);}
}
