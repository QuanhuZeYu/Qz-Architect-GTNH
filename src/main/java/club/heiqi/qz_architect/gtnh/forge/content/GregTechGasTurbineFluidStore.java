package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.fluids.FluidStack;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechFluidMaterials;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechGasTurbineProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources;

/** 单罐唯一owner；停机补液正常调用原setFillableStack，预检只读，首写后异常保全部预扣。 */
public final class GregTechGasTurbineFluidStore implements GregTechFluidStore {
    private final ForgeGregTechMachines.Definition definition;
    private final GregTechGasTurbineCodec.SourceFacts source;
    private final GregTechGasTurbineCodec.OperationFacts operations;
    private final GregTechFluidFacts facts;
    public GregTechGasTurbineFluidStore(ForgeGregTechMachines.Definition definition) throws IOException {
        this.definition = definition; source = GregTechGasTurbineBinding.energyFacts(definition);
        operations = GregTechGasTurbineBinding.operationFacts(definition); facts = definition.fluidFacts();
    }
    public ForgeGregTechMachines.Definition definition() { return definition; }
    private void shape(Object meta) throws IOException { source.definition(definition); source.shape(meta); }
    public Object meta(TileEntity tile) throws IOException {
        source.definition(definition); Object meta = call(source.carrier.meta, tile);
        if (!source.carrier.identity(meta, tile, definition.id)) throw GregTechGasTurbineCodec.gap("载体身份变化");
        shape(meta); return meta;
    }
    public TileEntity tile(Object meta) throws IOException { shape(meta); return (TileEntity) source.carrier.tile(meta); }
    public static SemanticValue fluids(SemanticValue state) {
        SemanticValue value = GregTechMetaResources.resource(state, "fluids"); return value == null ? SemanticValue.properties() : value;
    }
    public void require(SemanticValue target) throws IOException {
        source.definition(definition); source.require(target); validateFluids(fluids(target));
    }
    private void validateFluids(SemanticValue fluids) throws IOException {
        String problem = GregTechGasTurbineProfile.INSTANCE.resourceProblem(SemanticValue.properties(SemanticValue.property("fluids", fluids)));
        if (!problem.isEmpty()) throw GregTechGasTurbineCodec.gap(problem);
        SemanticValue input = SemanticFields.get(fluids, "input");
        if (input != null) {
            if (!facts.value(stack(input)).semantic().equals(input)) throw GregTechGasTurbineCodec.gap("燃料完整命名与tag不能往返");
            GregTechFluidMaterials.data(input);
        }
    }
    private FluidStack stack(SemanticValue input) throws IOException {
        return input == null ? null : facts.stack(input, (int) SemanticFields.integer(input, "amount", -1));
    }
    public SemanticValue read(Object meta) throws IOException {
        shape(meta); FluidStack held = (FluidStack) call(source.input, meta);
        if (held == null) return SemanticValue.properties();
        if (held.amount < 0 || held.amount > GregTechGasTurbineProfile.CAPACITY) throw GregTechGasTurbineCodec.gap("现场燃料数量越界");
        SemanticValue value = facts.value(held).semantic(); GregTechFluidMaterials.data(value);
        return SemanticValue.properties(SemanticValue.property("input", value));
    }
    public SemanticValue configurationState(Object meta, SemanticValue target) throws IOException {
        require(target); SemanticValue resources = SemanticFields.get(target, "resources");
        if (resources == null) resources = SemanticValue.properties();
        return SemanticFields.with(target, "resources", SemanticFields.with(resources, "fluids", read(meta)));
    }
    public List<Material> materials(SemanticValue target, SemanticValue held) throws IOException {
        require(target); validateFluids(held);
        SemanticValue before = SemanticFields.get(held, "input"), after = SemanticFields.get(fluids(target), "input");
        long old = SemanticFields.integer(before, "amount", 0), next = SemanticFields.integer(after, "amount", 0);
        if (next < old || before != null && (after == null || !Arrays.equals(GregTechFluidMaterials.data(before), GregTechFluidMaterials.data(after))))
            throw GregTechGasTurbineCodec.gap("补液保留现场完整燃料身份、tag和数量");
        return next == old ? Collections.emptyList() : Collections.singletonList(GregTechFluidMaterials.material(after, next - old));
    }
    public void preflightInstall(SemanticValue target) throws IOException {
        materials(target, SemanticValue.properties()); operations.requireFuel(source.prototype, stack(SemanticFields.get(fluids(target), "input")));
    }
    public Session prepareFill(Object meta, SemanticValue target) throws IOException {
        SemanticValue before = read(meta); return new Session(meta, target, before, materials(target, before));
    }
    /** 原生load承载完整创造恢复；零量身份也编码，普通配置缺席资源时由调用者保原mFluid。 */
    @Override public java.util.Set<String> builtinResourceKeys() { return java.util.Collections.singleton("fluids"); }
    public void writeTag(SemanticValue target, NBTTagCompound tag, boolean existing) throws IOException {
        require(target); tag.removeTag("mFluid"); SemanticValue input = SemanticFields.get(fluids(target), "input");
        if (input != null) tag.setTag("mFluid", stack(input).writeToNBT(new NBTTagCompound()));
    }
    private NBTTagCompound saved(Object meta) throws IOException {
        shape(meta); NBTTagCompound tag = new NBTTagCompound(); tile(meta).writeToNBT(tag); return (NBTTagCompound) tag.copy();
    }
    public final class Session implements GregTechFluidStore.FillSession {
        private final Object meta; private final TileEntity tile;
        private final SemanticValue target, before; private final List<Material> materials;
        private final NBTTagCompound untouched; private boolean started;
        Session(Object meta, SemanticValue target, SemanticValue before, List<Material> materials) throws IOException {
            this.meta = meta; this.tile = tile(meta); this.target = target; this.before = before; this.materials = materials;
            untouched = saved(meta); untouched.removeTag("mFluid");
        }
        public List<Material> materials() { return materials; }
        public boolean started() { return started; }
        private void unchanged(SemanticValue expected) throws IOException {
            if (tile(meta) != tile || !source.carrier.identity(meta, tile, definition.id)) throw new Uncertain("燃气轮机原载体变化");
            NBTTagCompound current = saved(meta); current.removeTag("mFluid");
            if (!expected.equals(read(meta)) || !untouched.equals(current)) throw new Uncertain("燃气轮机补液改变预期外状态");
        }
        public void preflight() throws IOException {
            unchanged(before);
            try {
                operations.shape(meta);
                if (!materials.isEmpty()) operations.requireFuel(meta, stack(SemanticFields.get(fluids(target), "input")));
            } finally {
                try { unchanged(before); }
                catch (Uncertain mutation) { throw mutation; }
                catch (IOException | RuntimeException failure) { throw new Uncertain("燃气只读资格核对后无法证明载体未变", failure); }
            }
        }
        public List<Material> write(BooleanSupplier live) throws IOException { return write(live, null); }
        @Override public List<Material> write(BooleanSupplier live, GregTechResourceOperations.WriteBoundary boundary) throws IOException {
            unchanged(before); operations.shape(meta);
            source.carrier.live(meta, definition.id, definition.baseType, false, "燃气轮机补液");
            if (!live.getAsBoolean()) throw GregTechGasTurbineCodec.gap("补液首写前授权变化");
            SemanticValue wanted = fluids(target);
            if (!before.equals(wanted)) {
                SemanticValue input = SemanticFields.get(wanted, "input");
                FluidStack current = (FluidStack) call(source.input, meta), replacement;
                if (current == null) replacement = stack(input);
                else {
                    replacement = current.copy(); replacement.amount += materials.isEmpty() ? 0 : (int) materials.get(0).count;
                }
                if (replacement != null && !facts.value(replacement).semantic().equals(input)) throw GregTechGasTurbineCodec.gap("完整补液目标与正差不符");
                if (!materials.isEmpty()) operations.requireFuel(meta, replacement);
                unchanged(before);
                if (!live.getAsBoolean()) throw GregTechGasTurbineCodec.gap("正常setter首写前授权变化");
                // 原setter保存独立副本；零量身份只在本次动作回证，原MTEBasicTank下一服务端preTick会清空，不承诺跨tick持有。
                FluidStack delivered = replacement == null ? null : replacement.copy(); if (boundary != null) boundary.begin(); started = true;
                Object returned = call(operations.set, meta, delivered);
                if (returned != delivered || call(source.input, meta) != delivered) throw new Uncertain("燃气轮机原setter返回与持有引用不符");
            }
            unchanged(wanted);
            if (!live.getAsBoolean()) throw new Uncertain("燃气轮机补液后授权变化");
            return materials;
        }
    }
}
