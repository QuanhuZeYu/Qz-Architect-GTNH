package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.Optional;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechBeamResourceProfile;

/** 三台束流资源先保存证据再裁决；无资源writer，也不调用清空buffer/stop等销毁权益的方法。 */
public final class GregTechBeamResourceBinding implements GregTechMetaBindings.Binding,GregTechMetaBindings.CarrierResourceGuard {
    private static final String ID=GregTechBeamResourceProfile.ID;
    private final Object prototype; private final GregTechBeamControllerFacts.Source source; private final GregTechBeamResourceFacts operations;
    private final Throwable sourceFailure,operationFailure;
    public GregTechBeamResourceBinding() { prototype=null; source=null; operations=null; sourceFailure=operationFailure=null; }
    private GregTechBeamResourceBinding(Object prototype) {
        this.prototype=prototype; GregTechBeamControllerFacts.Source found=null; Throwable failure=null;
        try { found=new GregTechBeamControllerFacts.Source(prototype); } catch(ReflectiveOperationException|IOException|LinkageError unavailable) { failure=GregTechAbi.expectedFailure(unavailable); }
        source=found; sourceFailure=failure; GregTechBeamResourceFacts normal=null; failure=null;
        if(found!=null) try { normal=new GregTechBeamResourceFacts(found); } catch(ReflectiveOperationException|IOException|LinkageError unavailable) { failure=GregTechAbi.expectedFailure(unavailable); }
        operations=normal; operationFailure=failure;
    }
    @Override public boolean probe(Object value) { return GregTechBeamControllerFacts.Kind.find(value)!=null; }
    @Override public boolean requiredFor(Object value) { return probe(value); }
    @Override public GregTechMetaBindings.Binding bindEntry(Object value) { return probe(value)?new GregTechBeamResourceBinding(value):null; }
    @Override public GregTechMetaBindings.Binding bindRequiredEntry(Object value,GregTechMetaBindings.Binding operation) { return operation instanceof GregTechBeamResourceBinding&&((GregTechBeamResourceBinding)operation).prototype==value?operation:bindEntry(value); }
    private GregTechBeamControllerFacts.Source source(ForgeGregTechMachines.Definition d,Object meta) throws IOException {
        if(d==null||d.prototype()!=prototype||d.profiles.binding(ID)!=this&&d.profiles.requiredBinding(ID)!=this) throw GregTechBeamControllerFacts.gap("资源固定用途变化");
        if(source==null) { if(sourceFailure!=null) throw GregTechAbi.expectedGap("束流来源事实不可用",sourceFailure); throw GregTechBeamControllerFacts.gap("资源来源尚未绑定"); }
        source.require(d,meta); return source;
    }
    private GregTechBeamResourceFacts operations(ForgeGregTechMachines.Definition d,Object meta) throws IOException {
        source(d,meta); if(operations==null) { if(operationFailure!=null) throw GregTechAbi.expectedGap("束流现场保护不可用",operationFailure); throw GregTechBeamControllerFacts.gap("资源操作尚未绑定"); } return operations;
    }
    @Override public boolean retainsSourceEvidence(String root) { return GregTechBeamResourceFacts.root(root); }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition d,Object meta) throws IOException { source(d,meta); return -1; }
    @Override public Optional<SemanticValue> captureObserved(ForgeGregTechMachines.Definition d,SemanticValue observations) { return Optional.empty(); }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition d,NBTTagCompound raw,NBTTagCompound physical,int slots) { return null; }
    @Override public GregTechMetaBindings.ResourceCapture captureResourceResult(ForgeGregTechMachines.Definition d,NBTTagCompound raw) throws IOException {
        SemanticValue assets=GregTechBeamResourceFacts.resource(raw);
        try { GregTechBeamResourceFacts fixed=operations(d,null); assets=fixed.project(raw); fixed.requireCold(raw); return new GregTechMetaBindings.ResourceCapture(assets,""); }
        catch(IOException unavailable) { return new GregTechMetaBindings.ResourceCapture(assets,unavailable.getMessage()); }
    }
    @Override public SemanticValue captureLiveResources(ForgeGregTechMachines.Definition d,Object meta) throws IOException {
        NBTTagCompound raw=source(d,meta).resourceSnapshot(meta);
        try { return operations(d,meta).project(raw); }
        catch(IOException unavailable) { return GregTechBeamResourceFacts.resource(raw); }
    }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition d,SemanticValue state) {
        try { operations(d,null).requireTarget(state); return ""; } catch(IOException unavailable) { return unavailable.getMessage(); }
    }
    @Override public void requireResourceTarget(ForgeGregTechMachines.Definition d,SemanticValue state,Object meta) throws IOException {
        GregTechBeamResourceFacts f=operations(d,meta); f.requireTarget(state); if(meta!=null) f.requireColdLive(meta);
    }
    private Object meta(ForgeGregTechMachines.Definition d,TileEntity tile) throws IOException {
        source(d,null); if(tile==null||tile.getClass()!=source.carrier.carrierType) throw GregTechBeamControllerFacts.gap("资源载体类型变化");
        Object meta=GregTechAbi.call(source.carrier.meta,tile); source(d,meta); return meta;
    }
    @Override public void preflightCarrierRemoval(ForgeGregTechMachines.Definition d,TileEntity tile) throws IOException {
        Object meta=meta(d,tile); source.carrier.live(meta,source.kind.id,d.baseType,false,"束流实际移除"); operations(d,meta).requireColdLive(meta);
    }
    @Override public void prepareNewCarrier(ForgeGregTechMachines.Definition d,TileEntity tile,EntityPlayer actor) throws IOException { Object meta=meta(d,tile); operations(d,meta).requireColdLive(meta); }
    @Override public void writeCarrierResources(ForgeGregTechMachines.Definition d,SemanticValue state,NBTTagCompound tag,boolean existing) throws IOException {
        GregTechBeamResourceFacts f=operations(d,null); f.requireTarget(state); if(existing) f.requireCold(tag);
        // 全新对象沿正常构造及Crafter首次tick初始化；既有对象保持完整资产，不回放空段覆盖现场。
    }
    @Override public void preflightResourceReload(ForgeGregTechMachines.Definition d,SemanticValue state,TileEntity tile,Object meta,GregTechConfiguration.Role role) throws IOException { requireResourceTarget(d,state,meta); }
    @Override public void verifyResourceReload(ForgeGregTechMachines.Definition d,SemanticValue state,TileEntity tile,Object meta,GregTechConfiguration.Role role) throws IOException { requireResourceTarget(d,state,meta); }
    @Override public void preflightReload(ForgeGregTechMachines.Definition d,SemanticValue state,TileEntity tile,Object meta,GregTechConfiguration.Role role) throws IOException { preflightResourceReload(d,state,tile,meta,role); }
    @Override public void verifyReload(ForgeGregTechMachines.Definition d,SemanticValue state,TileEntity tile,Object meta,GregTechConfiguration.Role role) throws IOException { verifyResourceReload(d,state,tile,meta,role); }
    @Override public void preflightSurvivalInstallation(ForgeGregTechMachines.Definition d,SemanticValue state) throws IOException { operations(d,null).requireTarget(state); }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition d,Object meta,SemanticValue values) throws IOException { source(d,meta); return null; }
    @Override public void preflight(ForgeGregTechMachines.Definition d,SemanticValue value,Object meta) throws IOException { source(d,meta); if(meta!=null) operations(d,meta).requireColdLive(meta); }
    @Override public void apply(ForgeGregTechMachines.Definition d,SemanticValue value,Object meta) throws IOException { preflight(d,value,meta); }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile,NBTTagCompound tag) {}
    @Override public void write(ForgeGregTechMachines.Definition d,SemanticValue value,NBTTagCompound tag) throws IOException { throw GregTechBeamControllerFacts.gap("束流资源没有配置writer"); }
}
