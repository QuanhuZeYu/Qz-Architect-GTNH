package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.Collections;
import java.util.EnumSet;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMolecularAssemblerProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMolecularAssemblerProfile.Network;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;

/** FX使用公开setter；独立NetworkBinding持完整网络意图但不冒充付费资源。 */
public class GregTechMolecularAssemblerBinding implements GregTechMetaBindings.Binding, GregTechMetaBindings.InstalledConfigurationInitializer {
    private final String id;
    private final boolean network;
    private final Object prototype;
    private final GregTechMolecularAssemblerFacts.SourceFacts source;
    private final GregTechMolecularAssemblerFacts.OperationFacts operations;
    private final Throwable sourceFailure, operationFailure;
    private final GregTechConfiguration.Declaration declaration;
    public GregTechMolecularAssemblerBinding() { this(false, null); }
    private GregTechMolecularAssemblerBinding(boolean network, Object prototype) {
        this.network = network; this.prototype = prototype; id = network ? Network.ID : GregTechMolecularAssemblerProfile.ID;
        declaration = new GregTechConfiguration.Declaration(Collections.singleton(id), Collections.emptySet(), true,
            EnumSet.of(GregTechConfiguration.Role.RESTORE_PLACEMENT, GregTechConfiguration.Role.RESTORE_FINAL));
        GregTechMolecularAssemblerFacts.SourceFacts found = null; Throwable failure = null;
        if (prototype != null) try { found = new GregTechMolecularAssemblerFacts.SourceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | LinkageError bad) { failure = GregTechAbi.expectedFailure(bad); }
        source = found; sourceFailure = failure;
        GregTechMolecularAssemblerFacts.OperationFacts normal = null; failure = null;
        if (found != null) try { normal = new GregTechMolecularAssemblerFacts.OperationFacts(found); }
        catch (ReflectiveOperationException | IOException | LinkageError bad) { failure = GregTechAbi.expectedFailure(bad); }
        operations = normal; operationFailure = failure;
    }
    public static final class NetworkBinding extends GregTechMolecularAssemblerBinding {
        public NetworkBinding() { super(true, null); }
        private NetworkBinding(Object prototype) { super(true, prototype); }
    }
    @Override public boolean probe(Object p) { return GregTechMolecularAssemblerFacts.matches(p); }
    @Override public boolean requiresConfiguration() { return true; }
    @Override public GregTechMetaBindings.Binding bindEntry(Object p) { return probe(p) ? network ? new NetworkBinding(p) : new GregTechMolecularAssemblerBinding(false, p) : null; }
    @Override public GregTechMetaBindings.Binding bindRequiredEntry(Object p, GregTechMetaBindings.Binding operation) {
        return operation instanceof GregTechMolecularAssemblerBinding && ((GregTechMolecularAssemblerBinding) operation).prototype == p
            && ((GregTechMolecularAssemblerBinding) operation).network == network ? operation : bindEntry(p);
    }
    @Override public GregTechConfiguration.Declaration configurationDeclaration() { return declaration; }
    private GregTechMolecularAssemblerFacts.SourceFacts source(ForgeGregTechMachines.Definition d, Object meta) throws IOException {
        if (d == null || d.prototype() != prototype || d.profiles.binding(id) != this && d.profiles.requiredBinding(id) != this) throw GregTechMolecularAssemblerFacts.gap("固定声明用途变化");
        if (source == null) { if (sourceFailure == null) throw GregTechMolecularAssemblerFacts.gap("来源事实尚未绑定"); throw GregTechAbi.expectedGap("分子厂来源ABI不可用", sourceFailure); }
        source.require(d, meta); return source;
    }
    private GregTechMolecularAssemblerFacts.OperationFacts normal(ForgeGregTechMachines.Definition d, Object meta) throws IOException {
        source(d, meta); if (operations == null) { if (operationFailure == null) throw GregTechMolecularAssemblerFacts.gap("操作事实尚未绑定"); throw GregTechAbi.expectedGap("分子厂正常配置ABI不可用", operationFailure); } return operations;
    }
    @Override public boolean retainsSourceEvidence(String root) { return network && "proxy".equals(root); }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition d, SemanticValue state) {
        try {
            source(d, null);
            if (network) source.networkTarget(state); else {
                GregTechMolecularAssemblerFacts.checked(GregTechMetaProfiles.values(state, id));
                SemanticValue raw = SemanticFields.get(state, "properties"); if (raw != null) GregTechMolecularAssemblerFacts.decode(ForgeSemanticNbt.compound(raw));
            } return "";
        } catch (IOException bad) { return bad.getMessage(); }
    }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition d, SemanticValue state) {
        try { normal(d, null); return requiredStateProblem(d, state); } catch (IOException bad) { return bad.getMessage(); }
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition d, NBTTagCompound raw, NBTTagCompound physical, int slots) throws IOException {
        source(d, null); return network ? GregTechMolecularAssemblerFacts.network(raw) : GregTechMolecularAssemblerFacts.decode(raw);
    }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition d, Object meta, SemanticValue value) throws IOException {
        source(d, meta); return network ? source.networkLive(meta) : source.configuration(meta);
    }
    @Override public void preflightTarget(ForgeGregTechMachines.Definition d, SemanticValue state) throws IOException {
        String p = requiredStateProblem(d, state); if (!p.isEmpty()) throw GregTechMolecularAssemblerFacts.gap(p);
    }
    @Override public void preflight(ForgeGregTechMachines.Definition d, SemanticValue value, Object meta) throws IOException {
        source(d, meta);
        if (network) { GregTechMolecularAssemblerFacts.requireNetwork(value); if (meta != null) source.requireNetworkLive(meta); }
        else { GregTechMolecularAssemblerFacts.checked(value); if (meta != null) source.configuration(meta); }
    }
    @Override public void apply(ForgeGregTechMachines.Definition d, SemanticValue value, Object meta) throws IOException {
        preflight(d, value, meta); GregTechMolecularAssemblerFacts.OperationFacts op = normal(d, meta);
        if (network) source.requireNetworkLive(meta); else op.apply(d, meta, value);
    }
    @Override public void initializeInstalledConfiguration(ForgeGregTechMachines.Definition d, SemanticValue value, Object meta) throws IOException { apply(d, value, meta); }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {}
    @Override public void write(ForgeGregTechMachines.Definition d, SemanticValue value, NBTTagCompound tag) throws IOException {
        preflight(d, value, null); normal(d, null);
        if (network) {
            GregTechMolecularAssemblerFacts.requireNetwork(GregTechMolecularAssemblerFacts.network(tag));
            // 不复制proxy身份；新载体自行沿原生getProxy/readFromNBT创建inert wrapper。
        } else tag.setBoolean(GregTechMolecularAssemblerProfile.ROOT, SemanticFields.get(value, "hidden").bits() != 0);
    }
    @Override public void writeExisting(ForgeGregTechMachines.Definition d, SemanticValue value, NBTTagCompound tag) throws IOException { preflight(d, value, null); normal(d, null); }
    @Override public void preflightReload(ForgeGregTechMachines.Definition d, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        if (!declaration.reloadRoles.contains(role)) throw GregTechMolecularAssemblerFacts.gap("同机禁止整NBT重载与产出add重放");
        preflightTarget(d, state); preflight(d, GregTechMetaProfiles.values(state, id), meta); normal(d, meta); source.requireNetworkLive(meta);
    }
    @Override public void verifyReload(ForgeGregTechMachines.Definition d, SemanticValue state, TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        preflightReload(d, state, tile, meta, role);
        if (!network && !GregTechMetaProfiles.values(state, id).equals(source.configuration(meta))) throw GregTechMolecularAssemblerFacts.gap("FX恢复回证不符");
    }
    @Override public void preflightCarrierRemoval(ForgeGregTechMachines.Definition d, TileEntity tile) throws IOException { Object meta = meta(tile); normal(d, meta); source.requireNetworkLive(meta); }
    @Override public void prepareNewCarrier(ForgeGregTechMachines.Definition d, TileEntity tile, EntityPlayer actor) throws IOException { Object meta = meta(tile); normal(d, meta); source.requireNetworkLive(meta); }
    private static Object meta(TileEntity tile) throws IOException {
        if (tile == null) throw GregTechMolecularAssemblerFacts.gap("载体缺席");
        try { return tile.getClass().getMethod("getMetaTileEntity").invoke(tile); } catch (ReflectiveOperationException bad) { throw new IOException("分子厂载体读取失败", bad); }
    }
}
