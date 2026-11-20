package club.heiqi.qz_architect.gtnh.forge.construction;

import java.io.IOException;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations.LocalAction;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations.LocalContext;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations.Session;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations.WriteBoundary;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechResourceOperations.Uncertain;
import java.util.Collections;
import java.util.List;
import java.util.Map;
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
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDigitalChestProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** bulk与0/1实槽在同一INSTALL内付费和确认；原tick守恒搬运不能生成第二个库存unit。 */
public final class GregTechDigitalChestConstruction {
    private GregTechDigitalChestConstruction() {}
    private static Plan local(Actual actual,Mode mode,boolean force,ForgeBlockContent content){
        if(mode!=Mode.SURVIVAL||actual==null||actual.target==null||actual.target.interpretation==null||!actual.tileEntity||actual.state==null)return null;
        Interpretation target=actual.target.interpretation;
        if(GregTechDigitalChestProfile.resource(target.state)==null||!actual.identity.equals(target.identity)||!Objects.equals(SemanticFields.text(actual.state,"machine"),SemanticFields.text(target.state,"machine")))return null;
        try{
            ForgeGregTechMachines.Definition definition=ForgeGregTechMachines.from(content, target.identity).definition(target.state);
            if(definition.digitalChest==null)return null;
            if(!target.semanticComplete||!target.problem.isEmpty()||!actual.problem.isEmpty())return unsupported("数字箱需要完整目标与现场资源解释");
            if(!actual.members.isEmpty()||!actual.target.members.isEmpty())return unsupported("数字箱仅受理单主体布局owner");
            if(!remainder(target.comparisonState(),true).equals(remainder(actual.state,true)))return null;
            SemanticValue wanted = GregTechDigitalChestProfile.resource(target.state);
            SemanticValue held = GregTechDigitalChestProfile.resource(actual.state);
            Map<SemanticValue,Long> delta;
            try{delta=GregTechDigitalChestProfile.delta(wanted,held);}
            catch(IllegalArgumentException|ArithmeticException conflict){return new Plan(Result.of(Status.CONFLICT,conflict.getMessage()),null);}
            definition.digitalChest.validateLocalLayout(target.state,held);
            boolean configuration=!Objects.equals(cfg(target.state),cfg(actual.state));
            if(delta.isEmpty()&&!configuration)return new Plan(Result.of(Status.SATISFIED,"数字箱完整key总量已满足，原tick布局搬运不重复收费"),null);
            List<Material> materials=GregTechDigitalChestProfile.materials(delta);
            return new Plan(Result.of(Status.NEEDED,"配置并补齐整个数字箱owner的完整key正差量"),new Action(Operation.INSTALL,
                Collections.singletonList(new Placement(actual.target,actual.identity,target.state,true,actual)),force,materials,Collections.emptyList()));
        }catch(IOException|IllegalArgumentException|ArithmeticException unavailable){return unsupported(unavailable.getMessage());}
    }
    public static LocalAction action() { return LOCAL; }
    private static final LocalAction LOCAL = new LocalAction() {
        public java.util.Set<String> installationKeys(ForgeGregTechMachines.Definition definition) { return Collections.singleton(GregTechDigitalChestProfile.RESOURCE); }
        public void preflightInstalled(ForgeGregTechMachines.Definition definition, SemanticValue target) throws IOException { definition.digitalChest.validateLayout(definition.prototype(), target, true); }

        public SemanticValue installedConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue target) throws IOException {
            return definition.digitalChest.configurationState(meta, target);
        }
        public void applyInstalled(TileEntity tile, SemanticValue target, ForgeGregTechMachines.Definition definition) throws IOException {
            try { GregTechDigitalChestConstruction.applyInstalled(tile, target, definition); }
            catch (ReflectiveOperationException failure) { throw new IOException("新机数字箱身份读取失败", failure); }
        }
        public Plan quote(Actual actual, Mode mode, boolean force, ForgeBlockContent content) { return local(actual, mode, force, content); }
        public boolean equivalent(SemanticValue expected, SemanticValue observed) { return GregTechDigitalChestConstruction.equivalent(expected, observed); }
        public List<Session> prepare(LocalContext context) throws IOException {
            SemanticValue held = GregTechDigitalChestProfile.resource(context.before.state);
            List<Material> used = GregTechDigitalChestProfile.materials(GregTechDigitalChestProfile.delta(GregTechDigitalChestProfile.resource(context.target()), held));
            context.definition.digitalChest.prepare(context.meta, context.target(), held);
            if (!held.equals(context.definition.digitalChest.observe(context.meta))) throw new Uncertain("数字箱只读资格改变整体资源");
            return Collections.singletonList(new Session() {
                public List<Material> materials() { return used; }
                public List<Material> write(WriteBoundary boundary) throws IOException {
                    SemanticValue configuration = context.definition.digitalChest.configurationState(context.meta, context.target());
                    if (!held.equals(GregTechDigitalChestProfile.resource(configuration))) throw new IOException("数字箱持有布局在配置前已变化");
                    context.configure(configuration, boundary);
                    boundary.check();
                    if (!held.equals(context.definition.digitalChest.observe(context.meta))) throw new Uncertain("数字箱配置改变了已持有布局");
                    context.definition.digitalChest.write(context.meta, context.target(), true, boundary);
                    return used;
                }
                public boolean verify(LocalContext current, Interpretation after) {
                    Map<SemanticValue, Long> actual = GregTechDigitalChestProfile.delta(GregTechDigitalChestProfile.resource(after.state), held);
                    return GregTechDigitalChestProfile.sameOwnedState(GregTechDigitalChestProfile.resource(context.target()), GregTechDigitalChestProfile.resource(after.state))
                        && GregTechConstructionSite.sameMaterials(used, GregTechDigitalChestProfile.materials(actual));
                }
            });
        }
    };
    public static void applyInstalled(TileEntity tile,SemanticValue state,ForgeGregTechMachines.Definition definition)throws IOException,ReflectiveOperationException{
        if(definition.digitalChest==null || GregTechDigitalChestProfile.resource(state)==null)return;
        Object meta=tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
        SemanticValue before=definition.digitalChest.observe(meta);
        if(!before.equals(GregTechDigitalChestProfile.empty()))throw new IOException("数字箱新机出现未归属原资源或零身份");
        definition.digitalChest.prepare(meta,state,before);definition.digitalChest.write(meta,state,true);
        tile.markDirty();
    }
    private static SemanticValue cfg(SemanticValue state){return GregTechMetaProfiles.values(state,GregTechDigitalChestProfile.ID);}
    private static SemanticValue remainder(SemanticValue state,boolean removeCfg){
        SemanticValue resources=SemanticFields.get(state,"resources");if(resources!=null)state=SemanticFields.with(state,"resources",SemanticFields.without(resources,GregTechDigitalChestProfile.RESOURCE));
        if(removeCfg){SemanticValue profiles=SemanticFields.get(state,"profiles");if(profiles!=null){profiles=SemanticFields.without(profiles,GregTechDigitalChestProfile.ID);state=profiles.propertyValues().isEmpty()?SemanticFields.without(state,"profiles"):SemanticFields.with(state,"profiles",profiles);}}
        return state;
    }
    private static boolean equivalent(SemanticValue a,SemanticValue b){
        if(!remainder(a,false).equals(remainder(b,false)))return false;
        SemanticValue expected=GregTechDigitalChestProfile.resource(a),observed=GregTechDigitalChestProfile.resource(b);
        return expected==null||observed==null?expected==observed:GregTechDigitalChestProfile.sameOwnedState(expected,observed);
    }
    private static Plan unsupported(String reason){return new Plan(Result.of(Status.UNSUPPORTED,reason),null);}
}
