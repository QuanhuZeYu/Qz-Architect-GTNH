package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechNameRemoverProfile;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;

/** 已核非电Basic的所属资格与普通库存；共同配置、Basic六根及创造load回证继续沿原Host。 */
public final class GregTechNameRemoverBinding implements GregTechMetaBindings.Binding {
    public static final String TYPE = GregTechNameRemoverCodec.TYPE;
    private final Object prototype;
    private final GregTechNameRemoverCodec.SourceFacts source;
    private final GregTechNameRemoverCodec.OperationFacts operations;
    private final String sourceProblem, operationProblem;
    public GregTechNameRemoverBinding() { prototype = null; source = null; operations = null; sourceProblem = operationProblem = "NameRemover尚未绑定固定原型"; }
    private GregTechNameRemoverBinding(Object prototype) {
        this.prototype = prototype; GregTechNameRemoverCodec.SourceFacts captured = null; String failed = "";
        try { captured = new GregTechNameRemoverCodec.SourceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError unavailable) { failed = "NameRemover来源事实不可用：" + GregTechAbi.expectedFailure(unavailable); }
        source = captured; sourceProblem = failed; GregTechNameRemoverCodec.OperationFacts normal = null; String normalFailed = failed;
        if (captured != null) try { normal = new GregTechNameRemoverCodec.OperationFacts(captured); normalFailed = ""; }
        catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError unavailable) { normalFailed = "NameRemover正常库存操作事实不可用：" + GregTechAbi.expectedFailure(unavailable); }
        operations = normal; operationProblem = normalFailed;
    }
    public static boolean supported(Object prototype) { return prototype != null && TYPE.equals(prototype.getClass().getName()); }
    @Override public boolean requiresConfiguration() { return true; }
    @Override public boolean probe(Object prototype) { return supported(prototype); }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return supported(prototype) ? new GregTechNameRemoverBinding(prototype) : null; }
    private GregTechNameRemoverCodec.SourceFacts source(ForgeGregTechMachines.Definition definition) throws IOException {
        if (source == null) throw GregTechNameRemoverCodec.gap(sourceProblem);
        source.definition(definition);
        if (definition.profiles.binding(GregTechNameRemoverProfile.ID) != this) throw GregTechNameRemoverCodec.gap("NameRemover缺少同用途固定所属binding"); return source;
    }
    private GregTechNameRemoverCodec.OperationFacts normal(ForgeGregTechMachines.Definition definition) throws IOException {
        source(definition); if (operations == null) throw GregTechNameRemoverCodec.gap(operationProblem); operations.definition(definition); return operations;
    }
    private static GregTechNameRemoverBinding bound(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechMetaBindings.Binding binding = definition.profiles.binding(GregTechNameRemoverProfile.ID);
        if (!(binding instanceof GregTechNameRemoverBinding)) throw GregTechNameRemoverCodec.gap("NameRemover缺少所属非电资格binding"); return (GregTechNameRemoverBinding) binding;
    }
    /** 精确非电资格用于共同Basic外观准入，不用虚假的能源Store替代。 */
    public static String requiredAppearance(ForgeGregTechMachines.Definition definition) {
        try { GregTechNameRemoverBinding own = bound(definition); own.source(definition).shape(own.prototype); return ""; }
        catch (IOException unavailable) { return unavailable.getMessage(); }
    }
    public static String requiredProfiles(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        if (definition == null || !supported(definition.prototype())) return "";
        try {
            GregTechNameRemoverBinding own = bound(definition); own.normal(definition).shape(own.prototype);
            if (!definition.profiles.machineConfiguration().available()) return "NameRemover缺少固定共同机器配置能力";
            return GregTechNameRemoverProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechNameRemoverProfile.ID), state);
        } catch (IOException unavailable) { return unavailable.getMessage(); }
    }
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) {
        return definition != null && definition.prototype() == prototype && definition.profiles.binding(GregTechNameRemoverProfile.ID) == this;
    }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) { return requiredProfiles(definition, state); }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        GregTechNameRemoverCodec.SourceFacts fixed = source(definition); fixed.shape(meta == null ? prototype : meta); return GregTechNameRemoverProfile.SLOTS;
    }
    @Override public boolean localFluidSource(ForgeGregTechMachines.Definition definition, String root) { return false; }
    @Override public SemanticValue captureResources(ForgeGregTechMachines.Definition definition, NBTTagCompound raw) throws IOException {
        // 同时供捕获与移除前保护消费；没有Store的非电机也不能静默丢弃异常余额或持液。
        source(definition).resources(raw); return SemanticValue.properties();
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw, NBTTagCompound physical, int slots) throws IOException {
        source(definition).source(raw, slots);
        // 九槽全留给Host普通库存；坏保留位交gap而不投影删除任何来源物品。
        return SemanticValue.properties();
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        String problem = GregTechNameRemoverProfile.INSTANCE.validate(values); if (!problem.isEmpty()) throw GregTechNameRemoverCodec.gap(problem);
        normal(definition).shape(meta == null ? prototype : meta);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException { preflight(definition, values, meta); }
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException { preflight(definition, values, null); }
    @Override public ForgeInventoryConstruction.Access localInventory(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta) throws IOException {
        final GregTechNameRemoverCodec.OperationFacts fixed = normal(definition);
        String problem = GregTechNameRemoverProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechNameRemoverProfile.ID), state);
        if (!problem.isEmpty()) throw GregTechNameRemoverCodec.gap(problem); fixed.inventory(definition, meta, tile);
        return new ForgeInventoryConstruction.Access() {
            private ItemStack[] current(int slot) {
                if (slot < 0 || slot >= GregTechNameRemoverProfile.SLOTS) throw new IndexOutOfBoundsException("NameRemover库存槽号越界");
                try { return fixed.inventory(definition, meta, tile); } catch (IOException unavailable) { throw new IllegalStateException("NameRemover现场普通库存不可用", unavailable); }
            }
            public int size() { current(0); return GregTechNameRemoverProfile.SLOTS; }
            public ItemStack get(int slot) { ItemStack item = current(slot)[slot]; return item == null ? null : item.copy(); }
            public boolean accepts(int slot, ItemStack item) {
                current(slot); try { return fixed.accepts(meta, slot, item); } catch (IOException unavailable) { throw new IllegalStateException("NameRemover原生库存准入失败", unavailable); }
            }
            public int limit(int slot, ItemStack item) {
                current(slot); try { return fixed.limit(meta, slot, item); } catch (IOException unavailable) { throw new IllegalStateException("NameRemover原生库存限堆失败", unavailable); }
            }
            public void set(int slot, ItemStack item) {
                current(slot);
                if (!accepts(slot, item) || item.stackSize > limit(slot, item)) throw new IllegalArgumentException("NameRemover原生普通库存拒绝该物品或数量");
                ItemStack[] held = current(slot), expected = new ItemStack[GregTechNameRemoverProfile.SLOTS];
                for (int at = 0; at < expected.length; at++) expected[at] = held[at] == null ? null : held[at].copy();
                expected[slot] = item.copy();
                try {
                    call(fixed.setter, meta, slot, item.copy());
                    ItemStack[] after = current(slot);
                    for (int at = 0; at < expected.length; at++) if (!ItemStack.areItemStacksEqual(expected[at], after[at])) throw new IllegalStateException("NameRemover普通setter完整九槽物品回证不符");
                } catch (IOException unavailable) { throw new IllegalStateException("NameRemover普通setter调用失败", unavailable); }
                finally { tile.markDirty(); }
            }
        };
    }
}
