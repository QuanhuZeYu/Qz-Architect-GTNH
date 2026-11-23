package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.Optional;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechWormholeResourceProfile;

/** 虫洞共享资产完整证据与单独网络意图；所有现场读取都不经过native save。 */
public final class GregTechWormholeResourceBinding implements GregTechMetaBindings.Binding,GregTechMetaBindings.CarrierResourceGuard {
    private static final String ID=GregTechWormholeResourceProfile.ID;
    private final Object prototype; private final GregTechWormholeFacts.Source source; private final GregTechWormholeResourceFacts resources;
    private final Throwable sourceFailure,resourceSourceFailure,operationFailure;
    public GregTechWormholeResourceBinding() { prototype=null; source=null; resources=null; sourceFailure=resourceSourceFailure=operationFailure=null; }
    private GregTechWormholeResourceBinding(Object prototype) {
        this.prototype=prototype; GregTechWormholeFacts.Source found=null; Throwable failure=null;
        try { found=new GregTechWormholeFacts.Source(prototype); } catch(ReflectiveOperationException|IOException|LinkageError unavailable) { failure=GregTechAbi.expectedFailure(unavailable); }
        source=found; sourceFailure=failure; GregTechWormholeResourceFacts normal=null; failure=null;
        if(found!=null) try { normal=new GregTechWormholeResourceFacts(found); } catch(ReflectiveOperationException|IOException|LinkageError unavailable) { failure=GregTechAbi.expectedFailure(unavailable); }
        resources=normal; resourceSourceFailure=failure; failure=null;
        if(found!=null) try {
            GregTechAbi.method(found.type,"onRemoval",GregTechWormholeFacts.MULTI,void.class);
            GregTechAbi.method(found.type,"onBlockDestroyed",GregTechWormholeFacts.TYPE,void.class);
            GregTechAbi.method(found.type,"onUnload",GregTechWormholeFacts.TYPE,void.class);
            GregTechAbi.method(found.type,"onFirstTick",GregTechMetaFacts.COMMON,void.class,GregTechAbi.nativeClass("gregtech.api.interfaces.tileentity.IGregTechTileEntity"));
        } catch(ReflectiveOperationException|IOException|LinkageError unavailable) { failure=GregTechAbi.expectedFailure(unavailable); }
        operationFailure=failure;
    }
    @Override public boolean probe(Object value) { return GregTechWormholeFacts.matches(value); }
    @Override public boolean requiredFor(Object value) { return probe(value); }
    @Override public GregTechMetaBindings.Binding bindEntry(Object value) { return probe(value)?new GregTechWormholeResourceBinding(value):null; }
    @Override public GregTechMetaBindings.Binding bindRequiredEntry(Object value,GregTechMetaBindings.Binding operation) { return operation instanceof GregTechWormholeResourceBinding&&((GregTechWormholeResourceBinding)operation).prototype==value?operation:bindEntry(value); }
    private GregTechWormholeFacts.Source source(ForgeGregTechMachines.Definition d,Object meta) throws IOException {
        if(d==null||d.prototype()!=prototype||d.profiles.binding(ID)!=this&&d.profiles.requiredBinding(ID)!=this) throw GregTechWormholeFacts.gap("资源固定用途变化");
        if(source==null) { if(sourceFailure!=null) throw GregTechAbi.expectedGap("虫洞来源事实不可用",sourceFailure); throw GregTechWormholeFacts.gap("资源来源尚未绑定"); }
        source.require(d,meta); return source;
    }
    private GregTechWormholeResourceFacts resourceSource(ForgeGregTechMachines.Definition d,Object meta) throws IOException {
        source(d,meta); if(resources==null) { if(resourceSourceFailure!=null) throw GregTechAbi.expectedGap("虫洞资源只读来源不可用",resourceSourceFailure); throw GregTechWormholeFacts.gap("资源来源尚未绑定"); } return resources;
    }
    private GregTechWormholeResourceFacts operations(ForgeGregTechMachines.Definition d,Object meta) throws IOException {
        GregTechWormholeResourceFacts f=resourceSource(d,meta); if(operationFailure!=null) throw GregTechAbi.expectedGap("虫洞正常生命周期资格不可用",operationFailure); return f;
    }
    @Override public boolean retainsSourceEvidence(String root) { return GregTechWormholeResourceFacts.root(root); }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition d,Object meta) throws IOException { source(d,meta); return -1; }
    @Override public Optional<SemanticValue> captureObserved(ForgeGregTechMachines.Definition d,SemanticValue observations) { return Optional.empty(); }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition d,NBTTagCompound raw,NBTTagCompound physical,int slots) { return null; }
    @Override public GregTechMetaBindings.ResourceCapture captureResourceResult(ForgeGregTechMachines.Definition d,NBTTagCompound raw) throws IOException {
        SemanticValue assets=GregTechWormholeResourceFacts.resource(raw);
        try { GregTechWormholeResourceFacts f=operations(d,null); assets=f.projectRaw(raw); return new GregTechMetaBindings.ResourceCapture(assets,""); }
        catch(club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap unavailable) { return new GregTechMetaBindings.ResourceCapture(assets,unavailable.getMessage()); }
    }
    /** 目标保留比较需要raw/live两键；保存前观察仍仅返回live，不能覆盖坏raw证据。 */
    @Override public SemanticValue captureLiveResources(ForgeGregTechMachines.Definition d,Object meta) throws IOException {
        GregTechWormholeResourceFacts f=resourceSource(d,meta); NBTTagCompound snapshot=f.snapshot(meta);
        return club.heiqi.qz_architect.core.content.SemanticFields.with(f.retainedLive(meta,snapshot),GregTechWormholeResourceProfile.LIVE_KEY,club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt.project(snapshot));
    }
    private static SemanticValue liveAssets(NBTTagCompound raw) throws IOException { return SemanticValue.properties(SemanticValue.property(GregTechWormholeResourceProfile.LIVE_KEY,club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt.project(raw))); }
    @Override public GregTechMetaBindings.ResourceCapture captureLiveResourceResult(ForgeGregTechMachines.Definition d,Object meta) throws IOException {
        NBTTagCompound raw=resourceSource(d,meta).snapshot(meta); SemanticValue assets=liveAssets(raw);
        try { operations(d,meta).requireColdLive(meta,raw); return new GregTechMetaBindings.ResourceCapture(assets,""); }
        catch(club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap gap) { return new GregTechMetaBindings.ResourceCapture(assets,gap.getMessage()); }
    }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition d,SemanticValue state) {
        try { operations(d,null).requireTarget(state); return ""; } catch(IOException unavailable) { return unavailable.getMessage(); }
    }
    @Override public void requireResourceTarget(ForgeGregTechMachines.Definition d,SemanticValue state,Object meta) throws IOException {
        GregTechWormholeResourceFacts f=operations(d,meta); f.requireTarget(state); if(meta!=null) f.requireColdLive(meta);
    }
    private Object meta(ForgeGregTechMachines.Definition d,TileEntity tile) throws IOException {
        source(d,null); if(tile==null||tile.getClass()!=source.carrier.carrierType) throw GregTechWormholeFacts.gap("资源载体类型变化");
        Object meta=GregTechAbi.call(source.carrier.meta,tile); source(d,meta); return meta;
    }
    @Override public void preflightLocalInventory(ForgeGregTechMachines.Definition d,SemanticValue state,net.minecraft.world.World world) throws IOException { source(d,null).requireTargetInventory(state); }
    @Override public void preflightCarrierRemoval(ForgeGregTechMachines.Definition d,TileEntity tile) throws IOException {
        Object meta=meta(d,tile); source.carrier.live(meta,13115,d.baseType,false,"虫洞实际移除"); operations(d,meta).requireColdLive(meta);
    }
    @Override public void prepareNewCarrier(ForgeGregTechMachines.Definition d,TileEntity tile,EntityPlayer actor) throws IOException { Object meta=meta(d,tile); operations(d,meta).requireColdLive(meta); }
    @Override public void writeCarrierResources(ForgeGregTechMachines.Definition d,SemanticValue state,NBTTagCompound tag,boolean existing) throws IOException {
        GregTechWormholeResourceFacts f=operations(d,null); f.requireTarget(state); if(existing) f.requireCold(tag);
        // 全新对象沿正常无频道构造；既有共享资产不能被空段覆盖。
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
    @Override public void write(ForgeGregTechMachines.Definition d,SemanticValue value,NBTTagCompound tag) throws IOException { throw GregTechWormholeFacts.gap("虫洞资源没有配置writer"); }

    /** 网络身份单独注册，不把同频等同于拥有共享能量。 */
    public static final class NetworkBinding implements GregTechMetaBindings.Binding {
        private static final String NETWORK=club.heiqi.qz_architect.gtnh.content.gregtech.GregTechWormholeProfile.Network.ID;
        private static final GregTechConfiguration.Declaration DECLARATION=new GregTechConfiguration.Declaration(java.util.Collections.singleton(NETWORK),java.util.Collections.emptySet(),true,java.util.EnumSet.of(GregTechConfiguration.Role.RESTORE_PLACEMENT,GregTechConfiguration.Role.RESTORE_FINAL));
        private final Object prototype; private final GregTechWormholeFacts.Source source; private final GregTechWormholeResourceFacts facts; private final Throwable failure;
        public NetworkBinding() { prototype=null; source=null; facts=null; failure=null; }
        private NetworkBinding(Object p) { prototype=p; GregTechWormholeFacts.Source s=null; GregTechWormholeResourceFacts f=null; Throwable e=null; try { s=new GregTechWormholeFacts.Source(p); f=new GregTechWormholeResourceFacts(s); } catch(ReflectiveOperationException|IOException|LinkageError x) { e=GregTechAbi.expectedFailure(x); } source=s; facts=f; failure=e; }
        @Override public boolean probe(Object p) { return GregTechWormholeFacts.matches(p); }
        @Override public boolean requiredFor(Object p) { return probe(p); }
        @Override public boolean requiresConfiguration() { return true; }
        @Override public GregTechMetaBindings.Binding bindEntry(Object p) { return probe(p)?new NetworkBinding(p):null; }
        @Override public GregTechMetaBindings.Binding bindRequiredEntry(Object p,GregTechMetaBindings.Binding b) { return b instanceof NetworkBinding&&((NetworkBinding)b).prototype==p?b:bindEntry(p); }
        @Override public GregTechConfiguration.Declaration configurationDeclaration() { return prototype==null?null:DECLARATION; }
        private GregTechWormholeResourceFacts facts(ForgeGregTechMachines.Definition d,Object meta) throws IOException { if(d==null||d.prototype()!=prototype||d.profiles.binding(NETWORK)!=this&&d.profiles.requiredBinding(NETWORK)!=this) throw GregTechWormholeFacts.gap("网络固定owner变化"); if(facts==null) { if(failure!=null) throw GregTechAbi.expectedGap("虫洞网络来源不可用",failure); throw GregTechWormholeFacts.gap("网络未绑定"); } source.require(d,meta); return facts; }
        @Override public boolean supportsProfileConfiguration(ForgeGregTechMachines.Definition d) { return d!=null&&d.prototype()==prototype&&facts!=null; }
        @Override public SemanticValue capture(ForgeGregTechMachines.Definition d,NBTTagCompound raw,NBTTagCompound physical,int slots) throws IOException { facts(d,null); return GregTechWormholeResourceFacts.network(raw); }
        @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition d,Object meta,SemanticValue value) throws IOException { return facts(d,meta).networkLive(meta); }
        @Override public String requiredStateProblem(ForgeGregTechMachines.Definition d,SemanticValue state) { try { facts(d,null); GregTechWormholeResourceFacts.requireNetwork(GregTechMetaProfiles.values(state,NETWORK)); source.requireTargetInventory(state); return ""; } catch(IOException gap) { return gap.getMessage(); } }
        @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition d,SemanticValue state) { return requiredStateProblem(d,state); }
        @Override public void preflight(ForgeGregTechMachines.Definition d,SemanticValue value,Object meta) throws IOException { GregTechWormholeResourceFacts.requireNetwork(value); GregTechWormholeResourceFacts f=facts(d,meta); if(meta!=null) f.requireColdLive(meta); }
        @Override public void apply(ForgeGregTechMachines.Definition d,SemanticValue value,Object meta) throws IOException { preflight(d,value,meta); }
        @Override public void clearSource(GregTechMetaProfiles.Profile p,NBTTagCompound tag) {}
        @Override public void write(ForgeGregTechMachines.Definition d,SemanticValue value,NBTTagCompound tag) throws IOException { preflight(d,value,null); if(tag.hasKey("mLink")) throw GregTechWormholeFacts.gap("新载体标签仍有链接"); }
        @Override public void writeExisting(ForgeGregTechMachines.Definition d,SemanticValue value,NBTTagCompound tag) throws IOException { write(d,value,tag); }
        @Override public void preflightReload(ForgeGregTechMachines.Definition d,SemanticValue state,TileEntity tile,Object meta,GregTechConfiguration.Role role) throws IOException { if(role!=GregTechConfiguration.Role.RESTORE_PLACEMENT&&role!=GregTechConfiguration.Role.RESTORE_FINAL) throw GregTechWormholeFacts.gap("网络不接受此重载角色"); preflight(d,GregTechMetaProfiles.values(state,NETWORK),meta); }
        @Override public void verifyReload(ForgeGregTechMachines.Definition d,SemanticValue state,TileEntity tile,Object meta,GregTechConfiguration.Role role) throws IOException { preflightReload(d,state,tile,meta,role); if(!GregTechMetaProfiles.values(state,NETWORK).equals(facts.networkLive(meta))) throw GregTechWormholeFacts.gap("网络身份回读不符"); }
    }
}
