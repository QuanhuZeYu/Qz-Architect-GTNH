package club.heiqi.qz_architect.gtnh.forge.construction;

import java.io.IOException;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations.LocalAction;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations.LocalContext;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations.Session;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations.WriteBoundary;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations.Uncertain;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import net.minecraft.tileentity.TileEntity;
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
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHatchProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMultiInputProfile;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechMultiInputBinding;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 单槽wrapper的有限四槽分派；同一Host INSTALL预扣、expected、权限和Outcome语义。 */
public final class GregTechMultiFluidConstruction {
    private GregTechMultiFluidConstruction() {}
    static Plan local(Actual actual,Mode mode,boolean force,ForgeBlockContent content) {
        if(mode!=Mode.SURVIVAL||actual==null||actual.target==null||actual.target.interpretation==null||!actual.tileEntity||actual.state==null)return null;
        Interpretation target=actual.target.interpretation;
        if(!actual.identity.equals(target.identity)||!Objects.equals(SemanticFields.text(target.state,"machine"),SemanticFields.text(actual.state,"machine")))return null;
        try {
            ForgeGregTechMachines.Definition definition=ForgeGregTechMachines.from(content, target.identity).definition(target.state);if(definition.multiInput==null)return null;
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
    public static LocalAction action() { return LOCAL; }
    private static final LocalAction LOCAL = new LocalAction() {
        public java.util.Set<String> installationKeys(ForgeGregTechMachines.Definition definition) { return Collections.singleton("fluids"); }
        public void preflightInstalled(ForgeGregTechMachines.Definition definition, SemanticValue target) throws IOException { definition.multiInput.requireSurvival(target, SemanticValue.properties());
            if (zeroIdentity(GregTechMultiInputBinding.fluidState(target), SemanticValue.properties())) throw new IOException("MultiInput新机零量身份需创造精确恢复"); }

        public void applyInstalled(TileEntity tile, SemanticValue target, ForgeGregTechMachines.Definition definition) throws IOException {
            try { GregTechMultiFluidConstruction.applyInstalled(tile, target, definition); }
            catch (ReflectiveOperationException failure) { throw new IOException("新机四槽身份读取失败", failure); }
        }
        public Plan quote(Actual actual, Mode mode, boolean force, ForgeBlockContent content) { return local(actual, mode, force, content); }
        public List<Session> prepare(LocalContext context) throws IOException {
            try {
                context.definition.multiInput.preflightConfiguration(context.definition, context.target(), context.meta);
                boolean configure = !Objects.equals(GregTechMetaProfiles.values(context.target(), GregTechHatchProfiles.FLUID_INPUT_ID),
                    GregTechMetaProfiles.values(context.before.state, GregTechHatchProfiles.FLUID_INPUT_ID));
                GregTechMultiInputBinding.Session prepared = context.definition.multiInput.prepare(context.meta, context.target(), false);
                return Collections.singletonList(new Session() {
                    public List<Material> materials() throws IOException { return prepared.materials(); }
                    public void preflight() throws IOException {
                        try { if (!configure) prepared.simulate(); }
                        catch (GregTechMultiInputBinding.Uncertain mutation) { throw new Uncertain("四槽模拟污染", mutation); }
                    }
                    public List<Material> write(WriteBoundary boundary) throws IOException {
                        try {
                            if (configure) context.configure(context.target(), boundary);
                            boundary.check(); return prepared.write(boundary);
                        } catch (GregTechMultiInputBinding.Uncertain mutation) { throw new Uncertain("四槽原生执行不确定", mutation); }
                    }
                });
            } catch (GregTechMultiInputBinding.Uncertain mutation) { throw new Uncertain("四槽准备不确定", mutation); }
        }
    };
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
    private static Plan unsupported(String reason){return new Plan(Result.of(Status.UNSUPPORTED,reason),null);}
    private static Outcome unchanged(String reason){return new Outcome(Disposition.UNCHANGED,false,Collections.emptyList(),Collections.emptyList(),reason);}
    private static Outcome unknown(String reason,Throwable failure){return new Outcome(Disposition.UNKNOWN,false,Collections.emptyList(),Collections.emptyList(),reason,failure);}
}
