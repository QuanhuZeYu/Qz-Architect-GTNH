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
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Plan;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Placement;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Operation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Actual;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.construction.ConstructionData.Result;
import club.heiqi.qz_architect.core.construction.ConstructionData.Status;
import club.heiqi.qz_architect.core.construction.ConstructionStatus.Mode;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCompressedInputProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDigitalChestProfile;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechCompressedInputBinding;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 本地AE库是一份INSTALL/预扣/回执；slot布局与LONG实际量一起回证。 */
public final class GregTechCompressedInputConstruction {
    private GregTechCompressedInputConstruction() {}
    private static Plan local(Actual actual,Mode mode,boolean force,ForgeBlockContent content){
        if(mode!=Mode.SURVIVAL||actual==null||actual.target==null||actual.target.interpretation==null||actual.state==null||!actual.tileEntity)return null;Interpretation target=actual.target.interpretation;
        if(!actual.identity.equals(target.identity)||!Objects.equals(SemanticFields.text(target.state,"machine"),SemanticFields.text(actual.state,"machine")))return null;
        try{ForgeGregTechMachines.Definition definition=ForgeGregTechMachines.from(content, target.identity).definition(target.state);if(definition.compressedInput==null || GregTechCompressedInputProfile.resource(target.state)==null)return null;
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
    public static LocalAction action() { return LOCAL; }
    private static final LocalAction LOCAL = new LocalAction() {
        public java.util.Set<String> installationKeys(ForgeGregTechMachines.Definition definition) { return Collections.singleton(GregTechCompressedInputProfile.RESOURCE); }
        public void preflightInstalled(ForgeGregTechMachines.Definition definition, SemanticValue target) throws IOException { definition.compressedInput.requireSurvival(target, GregTechCompressedInputProfile.empty()); }

        public SemanticValue installedConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue target) throws IOException {
            return definition.compressedInput.configurationState(meta, target);
        }
        public void applyInstalled(TileEntity tile, SemanticValue target, ForgeGregTechMachines.Definition definition) throws IOException {
            try { GregTechCompressedInputConstruction.applyInstalled(tile, target, definition); }
            catch (ReflectiveOperationException failure) { throw new IOException("新机压缩库身份读取失败", failure); }
        }
        public Plan quote(Actual actual, Mode mode, boolean force, ForgeBlockContent content) { return local(actual, mode, force, content); }
        public List<Session> prepare(LocalContext context) throws IOException {
            try {
                context.definition.compressedInput.preflightConfiguration(context.definition, context.meta, context.target());
                SemanticValue held = context.definition.compressedInput.read(context.meta);
                boolean configure = !configuration(context.target(), context.definition).equals(configuration(context.before.state, context.definition));
                GregTechCompressedInputBinding.Session prepared = context.definition.compressedInput.prepare(context.meta, context.target(), false);
                return Collections.singletonList(new Session() {
                    public List<Material> materials() throws IOException { return prepared.materials(); }
                    public void preflight() throws IOException {
                        try { if (!configure) context.definition.compressedInput.prepare(context.meta, context.target(), true); }
                        catch (GregTechCompressedInputBinding.Uncertain mutation) { throw new Uncertain("压缩库只读模拟污染", mutation); }
                    }
                    public List<Material> write(WriteBoundary boundary) throws IOException {
                        try {
                            GregTechCompressedInputBinding.Session current = prepared;
                            if (configure) {
                                context.configure(context.definition.compressedInput.configurationState(context.meta, context.target()), boundary);
                                if (!held.equals(context.definition.compressedInput.read(context.meta))) throw new Uncertain("压缩库配置改变已持有存量");
                                current = context.definition.compressedInput.prepare(context.meta, context.target(), true);
                            }
                            boundary.check(); return current.write(boundary);
                        } catch (GregTechCompressedInputBinding.Uncertain mutation) { throw new Uncertain("压缩库写入不确定", mutation); }
                    }
                });
            } catch (GregTechCompressedInputBinding.Uncertain mutation) { throw new Uncertain("压缩库准备不确定", mutation); }
        }
    };
    public static void applyInstalled(TileEntity tile,SemanticValue state,ForgeGregTechMachines.Definition definition)throws IOException,ReflectiveOperationException {
        if(definition.compressedInput==null || GregTechCompressedInputProfile.resource(state)==null)return;Object meta=tile.getClass().getMethod("getMetaTileEntity").invoke(tile);SemanticValue before=definition.compressedInput.read(meta);if(!before.equals(GregTechCompressedInputProfile.empty()))throw new IOException("压缩库新机AE槽必须全部null，不能抵扣原存量");
        definition.compressedInput.prepare(meta,state,true).write();definition.compressedInput.verifyRestored(definition,meta,state);
    }
    private static SemanticValue configuration(SemanticValue state,ForgeGregTechMachines.Definition definition){SemanticValue profiles=SemanticFields.get(state,"profiles"),cfg=SemanticValue.properties();for(String id:GregTechCompressedInputBinding.configurationIds(definition.prototype()))cfg=SemanticFields.with(cfg,id,SemanticFields.get(profiles,id));return cfg;}
    private static SemanticValue remainder(SemanticValue state,ForgeGregTechMachines.Definition definition){SemanticValue profiles=SemanticFields.get(state,"profiles");for(String id:GregTechCompressedInputBinding.configurationIds(definition.prototype()))profiles=SemanticFields.without(profiles,id);state=profiles==null||profiles.propertyValues().isEmpty()?SemanticFields.without(state,"profiles"):SemanticFields.with(state,"profiles",profiles);SemanticValue resources=SemanticFields.without(SemanticFields.get(state,"resources"),GregTechCompressedInputProfile.RESOURCE);return SemanticFields.with(state,"resources",resources);}
    private static Plan unsupported(String reason){return new Plan(Result.of(Status.UNSUPPORTED,reason),null);}
}
