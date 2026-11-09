package club.heiqi.qz_architect.gtnh.forge.construction;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Action;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Disposition;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Operation;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Outcome;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Placement;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Plan;
import club.heiqi.qz_architect.core.construction.ConstructionData.Actual;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.construction.ConstructionData.Result;
import club.heiqi.qz_architect.core.construction.ConstructionData.Status;
import club.heiqi.qz_architect.core.construction.ConstructionStatus.Mode;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechEnergyMaterials;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechFluidMaterials;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechFluidStore;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechGasTurbineFluidStore;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 单燃料沿共同流体流程；同格燃料与EU共同增加时一次完整预扣并在同服务器动作内交付。 */
public final class GregTechGasTurbineOperations extends GregTechFluidOperations<GregTechGasTurbineFluidStore> {
    public GregTechGasTurbineOperations(GregTechGasTurbineFluidStore store) { super(store, "燃气轮机燃料"); }
    @Override public Set<String> builtinResourceKeys() { return Collections.singleton("fluids"); }
    @Override public SemanticValue configurationState(Object meta, SemanticValue target) throws IOException { return store.configurationState(meta,target); }
    @Override public void preflightRewrite(Object meta, SemanticValue target) throws IOException {
        store.require(target); if (!fluids(target).equals(store.read(meta))) throw new IOException("燃气轮机普通配置须保现场燃料");
    }
    @Override public void preflightNew(SemanticValue target) throws IOException { store.require(target); }
    @Override public Object prepareRestore(Object meta, SemanticValue target, boolean newMachine) throws IOException {
        store.require(target);
        if (newMachine && !fluids(target).equals(store.read(meta))) throw new IOException("燃气轮机创造候选燃料原生load读回不符");
        return new RestoreToken(this,store.tile(meta),target);
    }
    @Override public void finishRestore(TileEntity tile, SemanticValue target, ForgeGregTechMachines.Definition definition, Object token) throws IOException {
        if (!(token instanceof RestoreToken)) throw new IOException("燃气轮机恢复缺所属token");
        RestoreToken held=(RestoreToken)token;
        if (held.owner!=this || held.used || held.tile!=tile || definition!=store.definition() || !target.equals(held.target)
            || !fluids(target).equals(store.read(store.meta(tile)))) throw new IOException("燃气轮机恢复角色、载体或燃料回证不符");
        held.used=true; tile.markDirty();
    }
    @Override public Plan plan(Actual actual, Mode mode, boolean force, ForgeBlockContent content) throws IOException {
        if (!joint(actual,mode)) return super.plan(actual,mode,force,content);
        Interpretation target=actual.target.interpretation;
        if (!target.semanticComplete || !target.problem.isEmpty() || !actual.problem.isEmpty() || !actual.members.isEmpty() || !actual.target.members.isEmpty())
            return unsupported("燃气轮机联合资源需要本格完整解释");
        if (!Objects.equals(remainder(target.comparisonState()),remainder(actual.state))) return null;
        store.require(target.state); store.require(actual.state); store.definition().energyStore.require(target.state);
        long wanted=GregTechEnergyMaterials.amount(target.state), held=GregTechEnergyMaterials.amount(actual.state);
        if (wanted<held) return conflict("燃气轮机保留现场多余EU");
        if (wanted>held && held>=store.definition().energyStore.nominalCapacity()) return unsupported("燃气轮机写前EU已达额定，原增量拒绝");
        List<Material> materials;
        try { materials=new ArrayList<>(store.materials(target.state,fluids(actual.state))); }
        catch (ForgeBlockContent.HostEncodingGap boundary) { return conflict(boundary.getMessage()); }
        if (wanted>held) materials.add(GregTechEnergyMaterials.material(Math.subtractExact(wanted,held)));
        if (materials.isEmpty()) return new Plan(Result.of(Status.SATISFIED,"燃气轮机燃料与EU已满足"),null);
        return new Plan(Result.of(Status.NEEDED,"一次预扣燃料与EU完整正差"), new Action(Operation.INSTALL,
            Collections.singletonList(new Placement(actual.target,actual.identity,target.state,true,actual)),force,materials,Collections.emptyList()));
    }
    private boolean joint(Actual actual, Mode mode) throws IOException {
        if (mode!=Mode.SURVIVAL || actual==null || !actual.tileEntity || actual.state==null || actual.target==null || actual.target.interpretation==null) return false;
        Interpretation target=actual.target.interpretation;
        return actual.identity.equals(target.identity) && Objects.equals(SemanticFields.text(target.state,"machine"),SemanticFields.text(actual.state,"machine"))
            && GregTechMetaResources.resource(target.state,"stored_energy")!=null
            && GregTechEnergyMaterials.amount(target.state)!=GregTechEnergyMaterials.amount(actual.state)
            && !fluids(target.state).equals(fluids(actual.state));
    }
    @Override public Outcome execute(WorldServer world, int[] p, Action action, ForgeBlockContent content, UUID actor, BooleanSupplier live) throws IOException {
        // 联合补充只接管既有TE；新机同样持整份燃料+EU材料，须交普通机器安装器。
        if (action.operation != Operation.INSTALL || action.expected == null) return null;
        if (!action.expected.tileEntity) return super.execute(world,p,action,content,actor,live);
        boolean fuel=false, eu=false;
        for (Material m:action.materials) { fuel|=GregTechFluidMaterials.ID.equals(m.identity); eu|=GregTechEnergyMaterials.ID.equals(m.identity); }
        if (!fuel || !eu) return super.execute(world,p,action,content,actor,live);
        if (action.operation!=Operation.INSTALL || action.expected==null || !action.expected.tileEntity || action.placements.size()!=1 || actor==null || !live.getAsBoolean()
            || !action.returned.isEmpty() || action.target.interpretation==null || !action.state.equals(action.target.interpretation.state)) return unchanged("燃气轮机联合行动不完整",null);
        ForgeGregTechMachines.Definition definition=store.definition(); TileEntity tile=world.getTileEntity(p[0],p[1],p[2]);
        Object meta; GregTechFluidStore.FillSession session; long delta;
        try {
            if (ForgeGregTechMachines.from(content).definition(action.state)!=definition || tile==null || !definition.matches(tile)
                || !ForgeGregTechConstruction.allowsAccess(tile,definition,actor) || GregTechConstructionSite.player(world,actor)==null) return unchanged("燃气轮机联合动作身份或授权变化",null);
            Interpretation before=GregTechConstructionSite.observe(world,p,tile,action,content);
            if (before==null || !before.semanticComplete || !before.problem.isEmpty() || !action.expected.identity.equals(before.identity)
                || world.getBlockMetadata(p[0],p[1],p[2])!=action.expected.sourceToken || !Objects.equals(action.expected.state,before.comparisonState())) return unchanged("燃气轮机联合expected变化",null);
            Plan checked=plan(new Actual(action.target,before.identity,before.comparisonState(),action.expected.sourceToken,true,action.expected.solidSupport,
                Collections.emptyList(),false,before.problem),Mode.SURVIVAL,action.force,content);
            if (checked==null || checked.action==null || !GregTechConstructionSite.sameMaterials(action.materials,checked.action.materials)) return unchanged("燃气轮机联合预扣与完整正差不符",null);
            delta=Math.subtractExact(GregTechEnergyMaterials.amount(action.state),GregTechEnergyMaterials.amount(before.state));
            meta=store.meta(tile); session=store.prepareFill(meta,action.state); session.preflight(); definition.energyStore.prepare(tile,action.state,delta);
        } catch (IOException | ReflectiveOperationException | RuntimeException failure) { return unchanged("燃气轮机联合只读预检失败",ForgeGregTechMachines.cause(failure)); }
        BooleanSupplier authorized=()->current(world,p,tile,meta,definition,actor,live);
        if (!authorized.getAsBoolean()) return unchanged("燃气轮机联合首写前授权变化",null);
        boolean energyStarted=false;
        try {
            List<Material> used=new ArrayList<>(session.write(authorized));
            if (!authorized.getAsBoolean()) return unknown("燃气轮机燃料已交付后授权变化",null);
            energyStarted=true; long delivered=definition.energyStore.write(tile,action.state,delta);
            if (delivered!=delta) return unknown("燃气轮机正常EU增量未完整交付",null);
            used.add(GregTechEnergyMaterials.material(delivered)); tile.markDirty(); world.markBlockForUpdate(p[0],p[1],p[2]);
            Interpretation after=GregTechConstructionSite.observe(world,p,tile,action,content);
            if (!authorized.getAsBoolean() || after==null || !after.semanticComplete || !after.problem.isEmpty()
                || world.getBlockMetadata(p[0],p[1],p[2])!=action.expected.sourceToken
                || !Objects.equals(action.target.interpretation.comparisonState(),after.comparisonState()) || !GregTechConstructionSite.sameMaterials(action.materials,used))
                return unknown("燃气轮机联合写后完整语义或预扣不符",null);
            return new Outcome(Disposition.APPLIED,true,used,Collections.emptyList(),"燃气轮机正常燃料与EU增量均已回证");
        } catch (IOException | RuntimeException failure) {
            return session.started() || energyStarted ? unknown("燃气轮机联合写入已发起，保留全部预扣",failure) : unchanged("燃气轮机联合首写前现场变化",failure);
        }
    }
    private boolean current(WorldServer world,int[] p,TileEntity tile,Object meta,ForgeGregTechMachines.Definition definition,UUID actor,BooleanSupplier live) {
        try { return live.getAsBoolean() && world.getTileEntity(p[0],p[1],p[2])==tile && definition.matches(tile) && store.meta(tile)==meta
            && ForgeGregTechConstruction.allowsAccess(tile,definition,actor) && GregTechConstructionSite.player(world,actor)!=null; }
        catch (IOException | ReflectiveOperationException | RuntimeException unavailable) { return false; }
    }
    private static SemanticValue remainder(SemanticValue state) {
        SemanticValue resources=SemanticFields.get(state,"resources");
        if (resources==null) return state;
        return SemanticFields.with(state,"resources",SemanticFields.without(SemanticFields.without(resources,"fluids"),"stored_energy"));
    }
    private static Plan unsupported(String message) { return new Plan(Result.of(Status.UNSUPPORTED,message),null); }
    private static Plan conflict(String message) { return new Plan(Result.of(Status.CONFLICT,message),null); }
    private static Outcome unchanged(String message,Throwable failure) { return new Outcome(Disposition.UNCHANGED,false,Collections.emptyList(),Collections.emptyList(),message,failure); }
    private static Outcome unknown(String message,Throwable failure) { return new Outcome(Disposition.UNKNOWN,false,Collections.emptyList(),Collections.emptyList(),message,failure); }
    private static final class RestoreToken {
        final GregTechGasTurbineOperations owner; final TileEntity tile; final SemanticValue target; boolean used;
        RestoreToken(GregTechGasTurbineOperations owner,TileEntity tile,SemanticValue target) { this.owner=owner;this.tile=tile;this.target=target; }
    }
}
