package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.Collections;
import java.util.EnumSet;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechTtFuelControllerProfile;

/** 保留全部四开关，仅承诺正常默认态；无setter时不借整机load或反射写字段。 */
public final class GregTechTtFuelControllerBinding implements GregTechMetaBindings.Binding {
    private static final String ID=GregTechTtFuelControllerProfile.ID;
    private static final GregTechConfiguration.Declaration CONFIGURATION=new GregTechConfiguration.Declaration(Collections.singleton(ID),Collections.emptySet(),true,EnumSet.allOf(GregTechConfiguration.Role.class));
    private final Object prototype; private final GregTechTtFuelControllerFacts facts; private final Throwable failure;
    public GregTechTtFuelControllerBinding() { prototype=null; facts=null; failure=null; }
    private GregTechTtFuelControllerBinding(Object value) {
        prototype=value; GregTechTtFuelControllerFacts found=null; Throwable problem=null;
        try { found=new GregTechTtFuelControllerFacts(value); } catch(ReflectiveOperationException|IOException|LinkageError unavailable) { problem=GregTechAbi.expectedFailure(unavailable); }
        facts=found; failure=problem;
    }
    @Override public boolean probe(Object value) { return GregTechTtFuelControllerFacts.Kind.find(value)!=null; }
    @Override public boolean requiredFor(Object value) { return probe(value); }
    @Override public boolean requiresConfiguration() { return true; }
    @Override public GregTechMetaBindings.Binding bindEntry(Object value) { return probe(value)?new GregTechTtFuelControllerBinding(value):null; }
    @Override public GregTechMetaBindings.Binding bindRequiredEntry(Object value,GregTechMetaBindings.Binding operation) { return operation instanceof GregTechTtFuelControllerBinding&&((GregTechTtFuelControllerBinding)operation).prototype==value?operation:bindEntry(value); }
    @Override public GregTechConfiguration.Declaration configurationDeclaration() { return CONFIGURATION; }
    private GregTechTtFuelControllerFacts fixed(ForgeGregTechMachines.Definition d,Object meta) throws IOException {
        if(d==null||d.prototype()!=prototype||d.profiles.binding(ID)!=this&&d.profiles.requiredBinding(ID)!=this) throw GregTechTtFuelControllerFacts.gap("配置固定用途变化");
        if(facts==null) { if(failure!=null) throw GregTechAbi.expectedGap("TT配置事实不可用",failure); throw GregTechTtFuelControllerFacts.gap("配置尚未绑定"); }
        facts.require(d,meta); return facts;
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition d,NBTTagCompound raw,NBTTagCompound physical,int slots) throws IOException {
        fixed(d,null); if(slots!=2) throw GregTechTtFuelControllerFacts.gap("普通库存不是两槽"); return GregTechTtFuelControllerFacts.configuration(raw);
    }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition d,Object meta,SemanticValue values) throws IOException { return fixed(d,meta).configuration(meta); }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition d,SemanticValue state) {
        try { fixed(d,null); GregTechTtFuelControllerFacts.requireDefault(GregTechMetaProfiles.values(state,ID)); return ""; } catch(IOException invalid) { return invalid.getMessage(); }
    }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition d,SemanticValue state) { return requiredStateProblem(d,state); }
    @Override public boolean supportsProfileConfiguration(ForgeGregTechMachines.Definition d) { return d!=null&&d.prototype()==prototype&&facts!=null; }
    @Override public void preflight(ForgeGregTechMachines.Definition d,SemanticValue value,Object meta) throws IOException {
        GregTechTtFuelControllerFacts f=fixed(d,meta); GregTechTtFuelControllerFacts.requireDefault(value);
        if(meta!=null) GregTechTtFuelControllerFacts.requireDefault(f.configuration(meta));
    }
    @Override public void apply(ForgeGregTechMachines.Definition d,SemanticValue value,Object meta) throws IOException { preflight(d,value,meta); }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile,NBTTagCompound tag) { for(String key:GregTechTtFuelControllerProfile.ROOTS) tag.removeTag(key); }
    @Override public void write(ForgeGregTechMachines.Definition d,SemanticValue value,NBTTagCompound tag) throws IOException {
        preflight(d,value,null); tag.setBoolean("ePass",false); tag.setBoolean("ePowerPassCover",false); tag.setBoolean("eVoid",false); tag.setBoolean("eParam",true);
    }
    @Override public void writeExisting(ForgeGregTechMachines.Definition d,SemanticValue value,NBTTagCompound tag) throws IOException {
        // 仅检查既有完整证据；任何现场配置变化均不能靠重载写回默认值。
        preflight(d,value,null); GregTechTtFuelControllerFacts.requireDefault(GregTechTtFuelControllerFacts.configuration(tag));
    }
    @Override public void preflightReload(ForgeGregTechMachines.Definition d,SemanticValue state,TileEntity tile,Object meta,GregTechConfiguration.Role role) throws IOException { preflight(d,GregTechMetaProfiles.values(state,ID),meta); }
    @Override public void verifyReload(ForgeGregTechMachines.Definition d,SemanticValue state,TileEntity tile,Object meta,GregTechConfiguration.Role role) throws IOException { preflightReload(d,state,tile,meta,role); }
}
