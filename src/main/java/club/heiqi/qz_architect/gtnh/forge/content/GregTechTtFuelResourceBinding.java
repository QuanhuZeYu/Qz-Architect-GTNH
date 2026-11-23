package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.Optional;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechTtFuelResourceProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;

/** TT资源先完整回交，再诊断冷态资格；source、目标、旧现场、实际拆除共用固定事实。 */
public final class GregTechTtFuelResourceBinding implements GregTechMetaBindings.Binding,GregTechMetaBindings.CarrierResourceGuard {
    private static final String ID=GregTechTtFuelResourceProfile.ID;
    private final Object prototype; private final GregTechTtFuelControllerFacts facts; private final GregTechTtFuelLifecycleFacts lifecycle;
    private final Throwable sourceFailure,operationFailure;
    public GregTechTtFuelResourceBinding() { prototype=null; facts=null; lifecycle=null; sourceFailure=operationFailure=null; }
    private GregTechTtFuelResourceBinding(Object value) {
        prototype=value; GregTechTtFuelControllerFacts f=null; Throwable failure=null;
        try { f=new GregTechTtFuelControllerFacts(value); } catch(ReflectiveOperationException|IOException|LinkageError unavailable) { failure=GregTechAbi.expectedFailure(unavailable); }
        facts=f; sourceFailure=failure; GregTechTtFuelLifecycleFacts op=null; failure=null;
        if(f!=null) try { op=new GregTechTtFuelLifecycleFacts(f); } catch(ReflectiveOperationException|IOException|LinkageError unavailable) { failure=GregTechAbi.expectedFailure(unavailable); }
        lifecycle=op; operationFailure=failure;
    }
    @Override public boolean probe(Object value) { return GregTechTtFuelControllerFacts.Kind.find(value)!=null; }
    @Override public boolean requiredFor(Object value) { return probe(value); }
    @Override public GregTechMetaBindings.Binding bindEntry(Object value) { return probe(value)?new GregTechTtFuelResourceBinding(value):null; }
    @Override public GregTechMetaBindings.Binding bindRequiredEntry(Object value,GregTechMetaBindings.Binding operation) { return operation instanceof GregTechTtFuelResourceBinding&&((GregTechTtFuelResourceBinding)operation).prototype==value?operation:bindEntry(value); }
    private GregTechTtFuelControllerFacts fixed(ForgeGregTechMachines.Definition d,Object meta) throws IOException {
        if(d==null||d.prototype()!=prototype||d.profiles.binding(ID)!=this&&d.profiles.requiredBinding(ID)!=this) throw GregTechTtFuelControllerFacts.gap("资源固定用途变化");
        if(facts==null) { if(sourceFailure!=null) throw GregTechAbi.expectedGap("TT来源事实不可用",sourceFailure); throw GregTechTtFuelControllerFacts.gap("来源事实尚未绑定"); }
        facts.require(d,meta); return facts;
    }
    private GregTechTtFuelLifecycleFacts operation(ForgeGregTechMachines.Definition d,Object meta) throws IOException {
        fixed(d,meta); if(lifecycle==null) { if(operationFailure!=null) throw GregTechAbi.expectedGap("TT生命周期不可用",operationFailure); throw GregTechTtFuelControllerFacts.gap("生命周期尚未绑定"); } return lifecycle;
    }
    @Override public boolean retainsSourceEvidence(String root) { return GregTechTtFuelControllerFacts.resourceRoot(root)||"mTier".equals(root)&&GregTechTtFuelControllerFacts.Kind.find(prototype)==GregTechTtFuelControllerFacts.Kind.REFINERY; }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition d,Object meta) throws IOException { fixed(d,meta); return -1; }
    @Override public Optional<SemanticValue> captureObserved(ForgeGregTechMachines.Definition d,SemanticValue observations) { return Optional.empty(); }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition d,NBTTagCompound raw,NBTTagCompound physical,int slots) { return null; }
    @Override public GregTechMetaBindings.ResourceCapture captureResourceResult(ForgeGregTechMachines.Definition d,NBTTagCompound raw) throws IOException {
        if(raw==null) throw GregTechTtFuelControllerFacts.gap("原始来源缺席");
        SemanticValue resources=GregTechTtFuelResourceProfile.resources(ForgeSemanticNbt.project(GregTechTtFuelControllerFacts.evidence(raw)));
        // 任何资格或ABI缺口均附在已取得的完整typed资源旁，不能先throw丢掉数据。
        try { fixed(d,null).requireCold(raw); return new GregTechMetaBindings.ResourceCapture(resources,""); }
        catch(IOException unavailable) { return new GregTechMetaBindings.ResourceCapture(resources,unavailable.getMessage()); }
    }
    @Override public SemanticValue captureLiveResources(ForgeGregTechMachines.Definition d,Object meta) throws IOException { return GregTechTtFuelResourceProfile.resources(ForgeSemanticNbt.project(fixed(d,meta).snapshot(meta))); }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition d,SemanticValue state) {
        try { fixed(d,null).requireTarget(state); return ""; } catch(IOException unavailable) { return unavailable.getMessage(); }
    }
    @Override public void requireResourceTarget(ForgeGregTechMachines.Definition d,SemanticValue state,Object meta) throws IOException { GregTechTtFuelControllerFacts f=fixed(d,meta); f.requireTarget(state); if(meta!=null) f.requireColdLive(meta); }
    @Override public void preflightCarrierRemoval(ForgeGregTechMachines.Definition d,TileEntity tile) throws IOException { operation(d,null).preflightRemoval(d,tile); }
    @Override public void prepareNewCarrier(ForgeGregTechMachines.Definition d,TileEntity tile,EntityPlayer actor) throws IOException { operation(d,null).prepareNew(d,tile,actor); }
    @Override public void writeCarrierResources(ForgeGregTechMachines.Definition d,SemanticValue state,NBTTagCompound tag,boolean existing) throws IOException {
        fixed(d,null).requireTarget(state); operation(d,null);
        if(existing) fixed(d,null).requireCold(tag);
        // 不向正常机器重放资源或参数，也不为existing清空已付权益。正常新机构造负责默认值。
    }
    @Override public void preflightResourceReload(ForgeGregTechMachines.Definition d,SemanticValue state,TileEntity tile,Object meta,GregTechConfiguration.Role role) throws IOException { requireResourceTarget(d,state,meta); operation(d,meta); }
    @Override public void verifyResourceReload(ForgeGregTechMachines.Definition d,SemanticValue state,TileEntity tile,Object meta,GregTechConfiguration.Role role) throws IOException { preflightResourceReload(d,state,tile,meta,role); }
    @Override public void preflightReload(ForgeGregTechMachines.Definition d,SemanticValue state,TileEntity tile,Object meta,GregTechConfiguration.Role role) throws IOException { preflightResourceReload(d,state,tile,meta,role); }
    @Override public void verifyReload(ForgeGregTechMachines.Definition d,SemanticValue state,TileEntity tile,Object meta,GregTechConfiguration.Role role) throws IOException { verifyResourceReload(d,state,tile,meta,role); }
    @Override public SemanticValue configurationState(ForgeGregTechMachines.Definition d,SemanticValue state,Object meta) throws IOException {
        GregTechTtFuelControllerFacts source = fixed(d,meta);
        if (source.kind != GregTechTtFuelControllerFacts.Kind.REACTOR) return state;
        source.requireTarget(state); source.requireColdLive(meta);
        SemanticValue resources = SemanticFields.get(state,"resources");
        SemanticValue wanted = SemanticFields.get(resources,GregTechTtFuelResourceProfile.KEY);
        SemanticValue held = SemanticFields.get(captureLiveResources(d,meta),GregTechTtFuelResourceProfile.KEY);
        SemanticValue before = SemanticFields.get(wanted,"mTimes"), after = SemanticFields.get(held,"mTimes");
        // 原生空载load把冷态倍率1还原为0；只投影这一推导叶，原token仍保留完整来源与其它资源。
        if (before == null || after == null || before.equals(after)) return state;
        return SemanticFields.with(state,"resources",SemanticFields.with(resources,GregTechTtFuelResourceProfile.KEY,
            SemanticFields.with(wanted,"mTimes",after)));
    }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition d,Object meta,SemanticValue values) throws IOException { fixed(d,meta); return null; }
    @Override public void preflight(ForgeGregTechMachines.Definition d,SemanticValue value,Object meta) throws IOException { GregTechTtFuelControllerFacts f=fixed(d,meta); if(meta!=null) f.requireColdLive(meta); }
    @Override public void apply(ForgeGregTechMachines.Definition d,SemanticValue value,Object meta) throws IOException { preflight(d,value,meta); }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile,NBTTagCompound tag) {}
    @Override public void write(ForgeGregTechMachines.Definition d,SemanticValue value,NBTTagCompound tag) throws IOException { throw GregTechTtFuelControllerFacts.gap("资源无配置writer"); }
}
