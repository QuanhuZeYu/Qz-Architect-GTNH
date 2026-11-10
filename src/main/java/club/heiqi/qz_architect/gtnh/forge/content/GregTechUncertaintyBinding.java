package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechUncertaintyProfile;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;

/** 数值提示走原公开配置；谜题只保当前运行根，新载体从原生构造取得初态。 */
public final class GregTechUncertaintyBinding implements GregTechMetaBindings.Binding {
    private final Object prototype;
    private final GregTechUncertaintyCodec.SourceFacts source;
    private final GregTechUncertaintyCodec.OperationFacts operations;
    private final String sourceProblem, operationProblem;
    public GregTechUncertaintyBinding() { prototype = null; source = null; operations = null; sourceProblem = operationProblem = "Uncertainty尚未绑定固定原型"; }
    private GregTechUncertaintyBinding(Object prototype) {
        this.prototype = prototype; GregTechUncertaintyCodec.SourceFacts captured = null; String problem = "";
        try { captured = new GregTechUncertaintyCodec.SourceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError unavailable) { problem = "Uncertainty来源事实不可用：" + GregTechAbi.expectedFailure(unavailable); }
        source = captured; sourceProblem = problem; GregTechUncertaintyCodec.OperationFacts fixed = null;
        if (captured != null) try { fixed = new GregTechUncertaintyCodec.OperationFacts(captured); }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError unavailable) { problem = "Uncertainty正常配置或新机初始化ABI不可用：" + GregTechAbi.expectedFailure(unavailable); }
        operations = fixed; operationProblem = problem;
    }
    public static boolean supported(Object prototype) { return GregTechUncertaintyCodec.supported(prototype); }
    @Override public boolean probe(Object prototype) { return supported(prototype); }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return supported(prototype) ? new GregTechUncertaintyBinding(prototype) : null; }
    private GregTechUncertaintyCodec.SourceFacts source(ForgeGregTechMachines.Definition definition) throws IOException {
        if (source == null) throw GregTechUncertaintyCodec.gap(sourceProblem); source.definition(definition, this); return source;
    }
    private GregTechUncertaintyCodec.OperationFacts operations(ForgeGregTechMachines.Definition definition) throws IOException {
        source(definition); if (operations == null) throw GregTechUncertaintyCodec.gap(operationProblem); operations.available(definition); return operations;
    }
    public static void requireHatchShape(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        GregTechMetaBindings.Binding binding = definition.profiles.binding(GregTechUncertaintyProfile.ID);
        if (!(binding instanceof GregTechUncertaintyBinding)) throw GregTechUncertaintyCodec.gap("Uncertainty缺少本用途固定Binding");
        GregTechUncertaintyCodec.SourceFacts fixed = ((GregTechUncertaintyBinding) binding).source(definition);
        fixed.layout(meta == null ? fixed.prototype : meta);
    }
    public static int requireAppearance(ForgeGregTechMachines.Definition definition) throws IOException { requireHatchShape(definition, null); return GregTechUncertaintyProfile.tier(definition.id); }
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) { return definition != null && definition.prototype() == prototype && definition.profiles.binding(GregTechUncertaintyProfile.ID) == this; }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try { source(definition); return GregTechUncertaintyProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechUncertaintyProfile.ID), state); }
        catch (IOException unavailable) { return unavailable.getMessage(); }
    }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        GregTechUncertaintyCodec.SourceFacts fixed = source(definition); if (meta != null) fixed.layout(meta); return 0;
    }
    @Override public boolean localFluidSource(ForgeGregTechMachines.Definition definition, String root) { return false; }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound tag, NBTTagCompound physical, int slots) throws IOException {
        if (slots != 0) throw GregTechUncertaintyCodec.gap("Uncertainty来源不是原生零槽");
        source(definition).source(tag, physical); return GregTechUncertaintyProfile.values(tag.getBoolean("mShowValues"));
    }
    @Override public SemanticValue captureResources(ForgeGregTechMachines.Definition definition, NBTTagCompound tag) throws IOException { source(definition).source(tag, tag); return SemanticValue.properties(); }
    @Override public SemanticValue captureLiveResources(ForgeGregTechMachines.Definition definition, Object meta) throws IOException { source(definition).live(meta); return SemanticValue.properties(); }
    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue values) throws IOException { return source(definition).current(meta); }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        String invalid = GregTechUncertaintyProfile.INSTANCE.validate(values); if (!invalid.isEmpty()) throw GregTechUncertaintyCodec.gap(invalid);
        operations(definition); if (meta != null) source(definition).live(meta);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException { preflight(definition, values, meta); operations(definition).apply(meta, values); }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {}
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException {
        preflight(definition, values, null); operations(definition).initialize(tag);
        // mShowValues缺省为原false；目标值在挂载后通过setShowValues配置，不回灌目标NBT。
    }
    @Override public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException {
        preflight(definition, values, null); // 同TE保持fresh四个运行根与原提示值，挂载后只应用玩家配置。
    }
    @Override public ForgeInventoryConstruction.Access localInventory(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta) throws IOException {
        final GregTechUncertaintyCodec.SourceFacts fixed = source(definition);
        if (fixed.live(meta) != tile) throw GregTechUncertaintyCodec.gap("Uncertainty零槽视图载体不符");
        return new ForgeInventoryConstruction.Access() {
            private void current() { try { if (fixed.live(meta) != tile) throw GregTechUncertaintyCodec.gap("Uncertainty零槽载体已变化"); } catch (IOException failure) { throw new IllegalStateException("Uncertainty零槽事实变化", failure); } }
            private IndexOutOfBoundsException absent() { current(); return new IndexOutOfBoundsException("Uncertainty没有本地物品槽"); }
            public int size() { current(); return 0; }
            public ItemStack get(int slot) { throw absent(); }
            public void set(int slot, ItemStack item) { throw absent(); }
            public boolean accepts(int slot, ItemStack item) { current(); return false; }
            public int limit(int slot, ItemStack item) { current(); return 0; }
        };
    }
}
