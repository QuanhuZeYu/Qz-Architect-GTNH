package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.Collections;
import java.util.Set;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechLockedFluidHatchProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;

/** 固定三型的配置、容器库存与单罐声明；持液写入沿共同资源框架。 */
public final class GregTechLockedFluidHatchBinding implements GregTechMetaBindings.Binding, GregTechFluidContent.SingleTank {
    public static final String TYPE = "gtPlusPlus.xmod.gregtech.api.metatileentity.implementations.base.MTEHatchCustomFluidBase";
    private final Object prototype;
    private final GregTechLockedFluidHatchCodec.AppearanceFacts appearance;
    private final GregTechLockedFluidHatchCodec.SourceFacts source;
    private final GregTechLockedFluidHatchCodec.OperationFacts operations;
    private final Throwable sourceFailure, operationFailure;
    public GregTechLockedFluidHatchBinding() { prototype = null; appearance = null; source = null; operations = null; sourceFailure = operationFailure = null; }
    private GregTechLockedFluidHatchBinding(Object prototype) {
        this.prototype = prototype; GregTechLockedFluidHatchCodec.AppearanceFacts fixed = null;
        GregTechLockedFluidHatchCodec.SourceFacts captured = null; Throwable captureProblem = null;
        try { fixed = new GregTechLockedFluidHatchCodec.AppearanceFacts(prototype); captured = new GregTechLockedFluidHatchCodec.SourceFacts(fixed); }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError failure) { captureProblem = GregTechAbi.expectedFailure(failure); }
        appearance = fixed; source = captured; sourceFailure = captureProblem; GregTechLockedFluidHatchCodec.OperationFacts normal = null; Throwable normalProblem = captureProblem;
        if (captured != null) try { normal = new GregTechLockedFluidHatchCodec.OperationFacts(captured); normalProblem = null; }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError failure) { normalProblem = GregTechAbi.expectedFailure(failure); }
        operations = normal; operationFailure = normalProblem;
    }
    public static boolean supported(Object prototype) { return prototype != null && TYPE.equals(prototype.getClass().getName()); }
    @Override public boolean probe(Object prototype) { return supported(prototype); }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return probe(prototype) ? new GregTechLockedFluidHatchBinding(prototype) : null; }
    public static int requireAppearance(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechMetaBindings.Binding binding = definition.profiles.binding(GregTechLockedFluidHatchProfile.ID);
        if (!(binding instanceof GregTechLockedFluidHatchBinding)) throw GregTechLockedFluidHatchCodec.gap("锁定流体仓外观缺少所属 Binding");
        GregTechLockedFluidHatchBinding own = (GregTechLockedFluidHatchBinding) binding;
        if (own.appearance == null) throw GregTechAbi.expectedGap("锁定流体仓外观来源不可用", own.sourceFailure);
        own.appearance.definition(definition); return own.appearance.tierValue;
    }
    private GregTechLockedFluidHatchCodec.SourceFacts source(ForgeGregTechMachines.Definition definition) throws IOException {
        if (definition == null || definition.prototype() != prototype || !supported(prototype) || definition.profiles.binding(profileId()) != this) throw GregTechLockedFluidHatchCodec.gap("锁定流体仓不属于固定Definition与所属模块");
        if (source == null) throw GregTechAbi.expectedGap("锁定流体仓来源ABI不可用", sourceFailure); source.definition(definition); source.shape(prototype); return source;
    }
    private GregTechLockedFluidHatchCodec.OperationFacts normal(ForgeGregTechMachines.Definition definition) throws IOException {
        source(definition); if (operations == null) throw GregTechAbi.expectedGap("锁定流体仓操作ABI不可用", operationFailure); return operations;
    }
    @Override public GregTechFluidContent.SingleTank singleTank() { return prototype == null ? null : this; }
    @Override public GregTechFluidContent.SingleTank singleTankDeclaration(Object prototype) { return supported(prototype) ? this : null; }
    @Override public String profileId() { return GregTechLockedFluidHatchProfile.ID; }
    @Override public String capacityOwner() { return TYPE; }
    @Override public void nativeAvailable(Object meta) throws IOException {
        if (source == null) throw GregTechAbi.expectedGap("锁定流体仓来源ABI不可用", sourceFailure);
        if (operations == null) throw GregTechAbi.expectedGap("锁定流体仓操作ABI不可用", operationFailure);
        operations.shape(prototype); operations.shape(meta);
    }
    @Override public void require(SemanticValue state) throws IOException {
        if (source == null) throw GregTechAbi.expectedGap("锁定流体仓来源ABI不可用", sourceFailure);
        source.shape(prototype);
        SemanticValue value = GregTechMetaProfiles.values(state, profileId());
        String problem = GregTechLockedFluidHatchProfile.INSTANCE.validate(value, state);
        if (!problem.isEmpty()) throw GregTechLockedFluidHatchCodec.gap(problem);
        if (!GregTechLockedFluidHatchProfile.values(source.id).equals(value)) throw GregTechLockedFluidHatchCodec.gap("锁定流体仓目标与冻结固有facts不符");
        SemanticValue resources = SemanticFields.get(state, "resources");
        if (resources != null && resources.type != SemanticValue.Type.PROPERTIES) throw GregTechLockedFluidHatchCodec.gap("锁定流体仓resources不是compound");
        SemanticValue fluids = SemanticFields.get(resources, "fluids");
        problem = GregTechMetaResources.fluidsProblem(fluids); if (!problem.isEmpty()) throw GregTechLockedFluidHatchCodec.gap(problem);
        // 零量仍携带身份；每个持液根都须服从固有锁，不能借空量绕过。
        if (fluids != null) for (java.util.Map.Entry<String, SemanticValue> entry : fluids.propertyValues().entrySet()) {
            if (!"input".equals(entry.getKey()) && !"mFluid".equals(entry.getKey())) throw GregTechLockedFluidHatchCodec.gap("锁定流体仓只声明mFluid单罐资源");
            if (!source.fluidName.equals(SemanticFields.text(entry.getValue(), "fluid"))) throw GregTechLockedFluidHatchCodec.gap("锁定流体仓资源命名身份与固有锁不符");
        }
    }
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) {
        return definition != null && source != null && operations != null && definition.prototype() == prototype && definition.profiles.binding(profileId()) == this;
    }
    @Override public boolean permitsLocalDefaultModes(ForgeGregTechMachines.Definition definition, String owner) { return supportsLocalConfiguration(definition) && GregTechLockedFluidHatchCodec.COMMON.equals(owner); }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try { normal(definition); require(state); return definition.fluidTank == null ? "锁定流体仓缺固定单罐资源能力" : ""; } catch (IOException failure) { return failure.getMessage(); }
    }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException { GregTechLockedFluidHatchCodec.SourceFacts fixed = source(definition); fixed.shape(meta == null ? prototype : meta); return 3; }
    @Override public Set<Integer> hiddenInventorySlots(ForgeGregTechMachines.Definition definition) { return Collections.singleton(2); }
    @Override public boolean localFluidSource(ForgeGregTechMachines.Definition definition, String root) { return "mFluid".equals(root); }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) throws IOException {
        GregTechLockedFluidHatchCodec.SourceFacts fixed = source(definition); fixed.shape(prototype);
        if (slots != 3) throw GregTechLockedFluidHatchCodec.gap("锁定流体仓来源槽数不符"); return GregTechLockedFluidHatchProfile.values(fixed.id);
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        GregTechLockedFluidHatchCodec.OperationFacts fixed = normal(definition);
        if (definition.fluidTank == null) throw GregTechLockedFluidHatchCodec.gap("锁定流体仓缺固定单罐资源能力");
        if (!GregTechLockedFluidHatchProfile.values(source.id).equals(values)) throw GregTechLockedFluidHatchCodec.gap("锁定流体仓固有facts与固定成品不符");
        fixed.shape(meta == null ? prototype : meta);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException { preflight(definition, values, meta); }
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException { preflight(definition, values, null); }
    @Override public ForgeInventoryConstruction.Access localInventory(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta) throws IOException {
        GregTechLockedFluidHatchCodec.OperationFacts fixed = normal(definition); require(state); fixed.shape(meta);
        return new ForgeInventoryConstruction.Access() {
            private ItemStack[] slots() { try { return fixed.shape(meta); } catch (IOException failure) { throw new IllegalStateException("锁定流体仓本地布局变化", failure); } }
            private void index(int slot) { if (slot < 0 || slot > 1) throw new IndexOutOfBoundsException("锁定流体仓显示位2不是实物槽"); }
            public int size() { slots(); return 3; }
            public ItemStack get(int slot) { index(slot); ItemStack stack = slots()[slot]; return stack == null ? null : stack.copy(); }
            public boolean accepts(int slot, ItemStack stack) {
                index(slot); slots(); if (slot != 0 || stack == null || stack.stackSize <= 0) return false;
                try { return fixed.accepts(meta, stack); } catch (IOException failure) { throw new IllegalStateException("锁定流体仓原生容器准入失败", failure); }
            }
            public int limit(int slot, ItemStack stack) { index(slot); slots(); return Math.min(((IInventory) meta).getInventoryStackLimit(), stack.getMaxStackSize()); }
            public void set(int slot, ItemStack stack) {
                if (!accepts(slot, stack) || stack.stackSize > limit(slot, stack)) throw new IllegalArgumentException("锁定流体仓输入拒绝非法容器或数量");
                ((IInventory) meta).setInventorySlotContents(slot, stack.copy());
                if (!ItemStack.areItemStacksEqual(stack, slots()[slot])) throw new IllegalStateException("锁定流体仓完整容器物品写后回证不符"); tile.markDirty();
            }
        };
    }
}
