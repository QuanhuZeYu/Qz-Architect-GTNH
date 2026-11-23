package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.Collections;
import java.util.EnumSet;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechExoFoundryProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;

/** 铸造厂完整持有四模块与渲染意图；本版恢复仅构造默认。 */
public final class GregTechExoFoundryBinding implements GregTechMetaBindings.Binding {
    private static final String ID=GregTechExoFoundryProfile.ID;
    private static final GregTechConfiguration.Declaration CONFIGURATION=new GregTechConfiguration.Declaration(Collections.singleton(ID),Collections.emptySet(),true,EnumSet.of(GregTechConfiguration.Role.RESTORE_PLACEMENT,GregTechConfiguration.Role.RESTORE_FINAL));
    private final Object prototype; private final GregTechExoFoundryFacts.Source source; private final GregTechExoFoundryFacts.Operations operations;
    private final Throwable sourceFailure,operationFailure;
    public GregTechExoFoundryBinding() { prototype=null; source=null; operations=null; sourceFailure=operationFailure=null; }
    private GregTechExoFoundryBinding(Object prototype) {
        this.prototype=prototype; GregTechExoFoundryFacts.Source found=null; Throwable failure=null;
        try { found=new GregTechExoFoundryFacts.Source(prototype); } catch(ReflectiveOperationException|IOException|LinkageError unavailable) { failure=GregTechAbi.expectedFailure(unavailable); }
        source=found; sourceFailure=failure; GregTechExoFoundryFacts.Operations op=null; failure=null;
        if(found!=null) try { op=new GregTechExoFoundryFacts.Operations(found); } catch(ReflectiveOperationException|IOException|LinkageError unavailable) { failure=GregTechAbi.expectedFailure(unavailable); }
        operations=op; operationFailure=failure;
    }
    @Override public boolean probe(Object value) { return GregTechExoFoundryFacts.matches(value); }
    @Override public boolean requiredFor(Object value) { return probe(value); }
    @Override public boolean requiresConfiguration() { return true; }
    @Override public GregTechMetaBindings.Binding bindEntry(Object value) { return probe(value)?new GregTechExoFoundryBinding(value):null; }
    @Override public GregTechMetaBindings.Binding bindRequiredEntry(Object value,GregTechMetaBindings.Binding op) { return op instanceof GregTechExoFoundryBinding&&((GregTechExoFoundryBinding)op).prototype==value?op:bindEntry(value); }
    @Override public GregTechConfiguration.Declaration configurationDeclaration() { return prototype==null?null:CONFIGURATION; }
    private GregTechExoFoundryFacts.Source source(ForgeGregTechMachines.Definition d,Object meta) throws IOException {
        if(d==null||d.prototype()!=prototype||d.profiles.binding(ID)!=this&&d.profiles.requiredBinding(ID)!=this) throw GregTechExoFoundryFacts.gap("配置固定用途变化");
        if(source==null) { if(sourceFailure!=null) throw GregTechAbi.expectedGap("铸造厂配置来源不可用",sourceFailure); throw GregTechExoFoundryFacts.gap("配置来源尚未绑定"); }
        source.require(d,meta); return source;
    }
    private GregTechExoFoundryFacts.Operations operations(ForgeGregTechMachines.Definition d,Object meta) throws IOException {
        source(d,meta); if(operations==null) { if(operationFailure!=null) throw GregTechAbi.expectedGap("铸造厂GUI配置操作不可用",operationFailure); throw GregTechExoFoundryFacts.gap("GUI操作尚未绑定"); } return operations;
    }
    @Override public boolean supportsProfileConfiguration(ForgeGregTechMachines.Definition d) { return d!=null&&d.prototype()==prototype&&source!=null; }
    // 同MTE直配由标准Multiblock唯一owner调度；本模块只提供所属GUI字段操作。
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition d,NBTTagCompound raw,NBTTagCompound physical,int slots) throws IOException {
        if(slots!=2) throw GregTechExoFoundryFacts.gap("普通库存必须为两槽"); return source(d,null).decode(raw);
    }
    /** 配置先完整捕获；执行域缺口独立附诊断，不以throw撤回来源Profile。 */
    @Override public GregTechMetaBindings.ResourceCapture captureResourceResult(ForgeGregTechMachines.Definition d,NBTTagCompound raw) throws IOException {
        SemanticValue value=source(d,null).decode(raw);
        try { GregTechExoFoundryFacts.requireDefault(value); return new GregTechMetaBindings.ResourceCapture(SemanticValue.properties(), ""); }
        catch(club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap gap) { return new GregTechMetaBindings.ResourceCapture(SemanticValue.properties(),gap.getMessage()); }
    }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition d,Object meta,SemanticValue values) throws IOException { return source(d,meta).configuration(meta); }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition d,SemanticValue state) {
        try {
            GregTechExoFoundryFacts.Source f=source(d,null); SemanticValue value=GregTechMetaProfiles.values(state,ID); GregTechExoFoundryFacts.checked(value);
             return "";
        } catch(IOException unavailable) { return unavailable.getMessage(); }
    }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition d,SemanticValue state) { try { source(d,null); GregTechExoFoundryFacts.requireDefault(GregTechMetaProfiles.values(state,ID)); return ""; } catch(IOException gap) { return gap.getMessage(); } }
    @Override public void preflight(ForgeGregTechMachines.Definition d,SemanticValue value,Object meta) throws IOException {
        GregTechExoFoundryFacts.requireDefault(value); GregTechExoFoundryFacts.Source f=source(d,meta);

        if(meta!=null) requireCold(d,meta);
    }
    private void requireCold(ForgeGregTechMachines.Definition d,Object meta) throws IOException { operations(d,meta).preflight(d,source.configuration(meta),meta); }
    @Override public void preflightActor(ForgeGregTechMachines.Definition d,SemanticValue value,Object meta,EntityPlayer actor) throws IOException {
        preflight(d,value,meta); operations(d,meta);
    }
    @Override public void apply(ForgeGregTechMachines.Definition d,SemanticValue value,Object meta) throws IOException { apply(d,value,meta,null); }
    @Override public void apply(ForgeGregTechMachines.Definition d,SemanticValue value,Object meta,EntityPlayer actor) throws IOException { preflight(d,value,meta); operations(d,meta).apply(d,value,meta,actor); }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile,NBTTagCompound tag) {}
    @Override public void write(ForgeGregTechMachines.Definition d,SemanticValue value,NBTTagCompound tag) throws IOException {
        preflight(d,value,null); operations(d,null); source.defaults(tag);
        // 仅新载体写构造默认；非默认模块/渲染意图完整捕获后报告配置能力缺口。
    }
    @Override public void writeExisting(ForgeGregTechMachines.Definition d,SemanticValue value,NBTTagCompound tag) throws IOException { preflight(d,value,null); operations(d,null); }
    @Override public void preflightReload(ForgeGregTechMachines.Definition d,SemanticValue state,TileEntity tile,Object meta,GregTechConfiguration.Role role) throws IOException {
        if(role!=GregTechConfiguration.Role.RESTORE_PLACEMENT&&role!=GregTechConfiguration.Role.RESTORE_FINAL) throw GregTechExoFoundryFacts.gap("GUI配置不支持该重载角色");
        preflight(d,GregTechMetaProfiles.values(state,ID),meta); operations(d,meta);
    }
    @Override public void verifyReload(ForgeGregTechMachines.Definition d,SemanticValue state,TileEntity tile,Object meta,GregTechConfiguration.Role role) throws IOException {
        preflightReload(d,state,tile,meta,role); if(!GregTechMetaProfiles.values(state,ID).equals(source.configuration(meta))) throw GregTechExoFoundryFacts.gap("GUI完整配置回读不符");
    }

    /** paid处理权益独立owner；raw/live不同键防止现场覆盖原始坏类型证据。 */
    public static final class ProcessingBinding implements GregTechMetaBindings.Binding,GregTechMetaBindings.CarrierResourceGuard {
        private static final String RESOURCE_ID=GregTechExoFoundryProfile.Processing.ID;
        private final Object prototype; private final GregTechExoFoundryFacts.Source source; private final Throwable failure;
        public ProcessingBinding() { prototype=null; source=null; failure=null; }
        private ProcessingBinding(Object p) { prototype=p; GregTechExoFoundryFacts.Source s=null; Throwable f=null; try { s=new GregTechExoFoundryFacts.Source(p); } catch(ReflectiveOperationException|IOException|LinkageError x) { f=GregTechAbi.expectedFailure(x); } source=s; failure=f; }
        @Override public boolean probe(Object p) { return GregTechExoFoundryFacts.matches(p); }
        @Override public boolean requiredFor(Object p) { return probe(p); }
        @Override public GregTechMetaBindings.Binding bindEntry(Object p) { return probe(p)?new ProcessingBinding(p):null; }
        @Override public GregTechMetaBindings.Binding bindRequiredEntry(Object p,GregTechMetaBindings.Binding b) { return b instanceof ProcessingBinding&&((ProcessingBinding)b).prototype==p?b:bindEntry(p); }
        private GregTechExoFoundryFacts.Source facts(ForgeGregTechMachines.Definition d,Object meta) throws IOException {
            if(d==null||d.prototype()!=prototype||d.profiles.binding(RESOURCE_ID)!=this&&d.profiles.requiredBinding(RESOURCE_ID)!=this) throw GregTechExoFoundryFacts.gap("处理权益固定owner变化");
            if(source==null) { if(failure!=null) throw GregTechAbi.expectedGap("铸造厂处理权益来源不可用",failure); throw GregTechExoFoundryFacts.gap("处理权益未绑定"); } source.require(d,meta); return source;
        }
        private static SemanticValue assets(String key,NBTTagCompound raw) throws IOException {
            NBTTagCompound value=GregTechExoFoundryFacts.evidence(raw);
            try {
                value=GregTechExoFoundryFacts.coldProjection(raw);
                if(key.equals(GregTechExoFoundryProfile.Processing.KEY)) {
                    // raw保存只持有原生paid根；live派生字段不能混入raw回证schema。
                    NBTTagCompound canonical=new NBTTagCompound();
                    canonical.setInteger("multiTier",value.hasKey("derived")?value.getCompoundTag("derived").getInteger("tier"):value.getInteger("multiTier"));
                    canonical.setByte("mActive",value.getByte("mActive"));
                    for(String root:new String[]{"mProgresstime","mMaxProgresstime","mOutputItemsLength","mOutputFluidsLength"})
                        canonical.setInteger(root,value.getInteger(root));
                    value=canonical;
                }
            }
            catch(club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap unsupported) {
                // 热态、OC、流体或畸形typed证据保留原样；缺口仍由独立结果通道附加。
            }
            return SemanticValue.properties(SemanticValue.property(key,club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt.project(value)));
        }
        @Override public boolean retainsSourceEvidence(String root) { return GregTechExoFoundryFacts.resourceRoot(root); }
        @Override public java.util.Optional<SemanticValue> captureObserved(ForgeGregTechMachines.Definition d,SemanticValue observations) { return java.util.Optional.empty(); }
        @Override public SemanticValue capture(ForgeGregTechMachines.Definition d,NBTTagCompound raw,NBTTagCompound physical,int slots) { return null; }
        @Override public GregTechMetaBindings.ResourceCapture captureResourceResult(ForgeGregTechMachines.Definition d,NBTTagCompound raw) throws IOException {
            SemanticValue evidence=assets(GregTechExoFoundryProfile.Processing.KEY,raw);
            try { facts(d,null); GregTechExoFoundryFacts.requireColdEvidence(raw); return new GregTechMetaBindings.ResourceCapture(evidence,""); }
            catch(club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap gap) { return new GregTechMetaBindings.ResourceCapture(evidence,gap.getMessage()); }
        }
        /** 目标逐键回证用同一快照交raw/live；保存前观察入口仍仅交live，避免覆盖坏raw证据。 */
        @Override public SemanticValue captureLiveResources(ForgeGregTechMachines.Definition d,Object meta) throws IOException {
            NBTTagCompound snapshot=facts(d,meta).snapshot(meta);
            GregTechExoFoundryFacts.requireColdEvidence(snapshot);
            SemanticValue raw=assets(GregTechExoFoundryProfile.Processing.KEY,snapshot);
            SemanticValue live=assets(GregTechExoFoundryProfile.Processing.LIVE_KEY,snapshot);
            return club.heiqi.qz_architect.core.content.SemanticFields.with(raw,GregTechExoFoundryProfile.Processing.LIVE_KEY,
                club.heiqi.qz_architect.core.content.SemanticFields.get(live,GregTechExoFoundryProfile.Processing.LIVE_KEY));
        }
        @Override public GregTechMetaBindings.ResourceCapture captureLiveResourceResult(ForgeGregTechMachines.Definition d,Object meta) throws IOException {
            NBTTagCompound raw=facts(d,meta).snapshot(meta); SemanticValue evidence=assets(GregTechExoFoundryProfile.Processing.LIVE_KEY,raw);
            try { GregTechExoFoundryFacts.requireColdEvidence(raw); return new GregTechMetaBindings.ResourceCapture(evidence,""); }
            catch(club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap gap) { return new GregTechMetaBindings.ResourceCapture(evidence,gap.getMessage()); }
        }
        private void target(ForgeGregTechMachines.Definition d,SemanticValue state,Object meta) throws IOException {
            GregTechExoFoundryFacts.Source f=facts(d,meta); SemanticValue resources=club.heiqi.qz_architect.core.content.SemanticFields.get(state,"resources");
            SemanticValue raw=club.heiqi.qz_architect.core.content.SemanticFields.get(resources,GregTechExoFoundryProfile.Processing.KEY),live=club.heiqi.qz_architect.core.content.SemanticFields.get(resources,GregTechExoFoundryProfile.Processing.LIVE_KEY);
            if(raw==null) throw GregTechExoFoundryFacts.gap("缺少原始处理权益typed证据");
            for(SemanticValue value:new SemanticValue[]{raw,live}) if(value!=null) { NBTTagCompound n=club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt.compound(value); if(!value.equals(club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt.project(n))) throw GregTechExoFoundryFacts.gap("处理权益无损往返失败"); for(Object k:n.func_150296_c()) if(!GregTechExoFoundryFacts.resourceRoot((String)k)) throw GregTechExoFoundryFacts.gap("处理权益存在未知根"); GregTechExoFoundryFacts.requireColdEvidence(n); }
            SemanticValue properties=club.heiqi.qz_architect.core.content.SemanticFields.get(state,"properties"); if(properties!=null) GregTechExoFoundryFacts.requireColdEvidence(GregTechExoFoundryFacts.evidence(club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt.compound(properties)));
            if(meta!=null) { f.requireCold(meta); GregTechExoFoundryFacts.requireColdEvidence(f.snapshot(meta)); }
        }
        @Override public String requiredStateProblem(ForgeGregTechMachines.Definition d,SemanticValue state) { try { target(d,state,null); return ""; } catch(IOException gap) { return gap.getMessage(); } }
        @Override public void requireResourceTarget(ForgeGregTechMachines.Definition d,SemanticValue state,Object meta) throws IOException { target(d,state,meta); }
        @Override public void writeCarrierResources(ForgeGregTechMachines.Definition d,SemanticValue state,NBTTagCompound tag,boolean existing) throws IOException { target(d,state,null); if(existing) GregTechExoFoundryFacts.requireColdEvidence(tag); }
        @Override public void preflightResourceReload(ForgeGregTechMachines.Definition d,SemanticValue state,TileEntity tile,Object meta,GregTechConfiguration.Role role) throws IOException { target(d,state,meta); }
        @Override public void verifyResourceReload(ForgeGregTechMachines.Definition d,SemanticValue state,TileEntity tile,Object meta,GregTechConfiguration.Role role) throws IOException { target(d,state,meta); }
        @Override public void preflightSurvivalInstallation(ForgeGregTechMachines.Definition d,SemanticValue state) throws IOException { target(d,state,null); }
        @Override public void preflightCarrierRemoval(ForgeGregTechMachines.Definition d,TileEntity tile) throws IOException { GregTechExoFoundryFacts.Source f=facts(d,null); Object meta=GregTechAbi.call(f.carrier.meta,tile); facts(d,meta); if(f.carrier.live(meta,14050,d.baseType,false,"铸造厂移除")!=tile) throw GregTechExoFoundryFacts.gap("载体变化"); f.requireCold(meta); GregTechExoFoundryFacts.requireColdEvidence(f.snapshot(meta)); }
        @Override public void prepareNewCarrier(ForgeGregTechMachines.Definition d,TileEntity tile,EntityPlayer actor) throws IOException { GregTechExoFoundryFacts.Source f=facts(d,null); Object meta=GregTechAbi.call(f.carrier.meta,tile); facts(d,meta); f.requireCold(meta); GregTechExoFoundryFacts.requireColdEvidence(f.snapshot(meta)); }
        @Override public void preflightReload(ForgeGregTechMachines.Definition d,SemanticValue state,TileEntity tile,Object meta,GregTechConfiguration.Role role) throws IOException { target(d,state,meta); }
        @Override public void verifyReload(ForgeGregTechMachines.Definition d,SemanticValue state,TileEntity tile,Object meta,GregTechConfiguration.Role role) throws IOException { target(d,state,meta); }
        @Override public void preflight(ForgeGregTechMachines.Definition d,SemanticValue value,Object meta) throws IOException { GregTechExoFoundryFacts.Source f=facts(d,meta); if(meta!=null) { f.requireCold(meta); GregTechExoFoundryFacts.requireColdEvidence(f.snapshot(meta)); } }
        @Override public void apply(ForgeGregTechMachines.Definition d,SemanticValue value,Object meta) throws IOException { preflight(d,value,meta); }
        @Override public void clearSource(GregTechMetaProfiles.Profile p,NBTTagCompound tag) {}
        @Override public void write(ForgeGregTechMachines.Definition d,SemanticValue value,NBTTagCompound tag) throws IOException { throw GregTechExoFoundryFacts.gap("处理权益没有配置writer"); }
    }
}
