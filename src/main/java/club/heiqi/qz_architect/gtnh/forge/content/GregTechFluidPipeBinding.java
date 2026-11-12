package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.item.ItemStack;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechFluidPipeProfile;
import club.heiqi.qz_architect.gtnh.forge.construction.GregTechFluidPipeOperations;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;

/** 每个 exact 注册原型持有 final Facts；源 decoder 与操作资格分别交付。 */
public final class GregTechFluidPipeBinding implements GregTechMetaBindings.Binding {
    public static final String TYPE = "gregtech.api.metatileentity.implementations.MTEFluidPipe";
    public static final String GTPLUS = "gtPlusPlus.xmod.gregtech.api.metatileentity.implementations.GTPPMTEFluidPipe";
    private final Object prototype;
    private final GregTechFluidPipeCodec.Facts facts;
    private final String problem;
    public GregTechFluidPipeBinding() { this(null, null, "流体管尚未绑定原型"); }
    private GregTechFluidPipeBinding(Object prototype, GregTechFluidPipeCodec.Facts facts, String problem) { this.prototype = prototype; this.facts = facts; this.problem = problem; }
    public static boolean supported(Object prototype) { return prototype != null && (TYPE.equals(prototype.getClass().getName()) || GTPLUS.equals(prototype.getClass().getName())); }
    @Override public boolean probe(Object prototype) { return supported(prototype); }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) {
        if (!supported(prototype)) return null;
        if (this.prototype == prototype) return this;
        try { return new GregTechFluidPipeBinding(prototype, new GregTechFluidPipeCodec.Facts(prototype), ""); }
        catch (ReflectiveOperationException | IOException | LinkageError | ArithmeticException unavailable) {
            // 固定容量折算溢出是明确的规格缺口；原生调用异常仍保留执行失败归属。
            if (!(unavailable instanceof ArithmeticException)) GregTechAbi.expectedFailure(unavailable);
            org.apache.logging.log4j.LogManager.getLogger(GregTechFluidPipeBinding.class).warn("流体管固定原型 ABI 缺口", unavailable);
            return new GregTechFluidPipeBinding(prototype, null, "流体管固定操作事实不可用：" + unavailable.getClass().getSimpleName());
        }
    }
    private void sourceIdentity(ForgeGregTechMachines.Definition definition) throws IOException {
        if (definition == null || prototype == null || definition.prototype() != prototype || !supported(prototype) || !definition.pipe
            || !"fluid_pipe".equals(definition.family) || definition.profiles.binding(GregTechFluidPipeProfile.ID) != this) throw GregTechFluidPipeCodec.gap("流体管来源不属本次 exact 固定 Binding");
        try {
            if (prototype.getClass() != Class.forName(prototype.getClass().getName(), false, GregTechFluidPipeBinding.class.getClassLoader()))
                throw GregTechFluidPipeCodec.gap("流体管来源 exact classSpace 不符");
        } catch (ClassNotFoundException unavailable) { throw new IOException("流体管来源 exact 类不可用", unavailable); }
    }
    private GregTechFluidPipeCodec.Facts require(ForgeGregTechMachines.Definition definition) throws IOException {
        sourceIdentity(definition); if (facts == null) throw GregTechFluidPipeCodec.gap(problem); facts.definition(definition); return facts;
    }
    private static GregTechFluidPipeBinding binding(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechMetaBindings.Binding binding = definition.profiles.binding(GregTechFluidPipeProfile.ID);
        if (!(binding instanceof GregTechFluidPipeBinding)) throw GregTechFluidPipeCodec.gap("流体管缺少固定 Binding");
        return (GregTechFluidPipeBinding) binding;
    }
    public static GregTechFluidPipeCodec.Store store(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechFluidPipeBinding binding = binding(definition);
        return new GregTechFluidPipeCodec.Store(binding.require(definition), definition.fluidFacts(), definition);
    }
    /** 共同 fluids 的原生操作扩展；不重复声明 Profile resourceKeys。 */
    public static GregTechResourceOperations operations(ForgeGregTechMachines.Definition definition) throws IOException {
        return supported(definition.prototype()) ? new GregTechFluidPipeOperations(store(definition)) : null;
    }
    public static void requireResources(ForgeGregTechMachines.Definition definition, SemanticValue state) throws IOException { store(definition).require(state); }
    public static String tankField(ForgeGregTechMachines.Definition definition, String slot) throws IOException { return store(definition).tankField(slot); }
    /** 捕获独立逐槽 known；任一通道坏资料或操作 ABI 缺口均保留其余可报价内容。 */
    public static SemanticValue captureState(ForgeGregTechMachines.Definition definition, NBTTagCompound source, SemanticValue state) throws IOException {
        if (!supported(definition.prototype())) return state;
        GregTechFluidPipeBinding fixed = binding(definition);
        fixed.sourceIdentity(definition);
        GregTechFluidPipeCodec.Decoded decoded = GregTechFluidPipeCodec.decode(source);
        state = GregTechFluidPipeCodec.withFluids(SemanticFields.without(state, "fluids"), decoded.fluids);
        String problem = decoded.problem;
        if (fixed.facts == null) problem = GregTechFluidPipeCodec.append(problem, fixed.problem);
        else for (String slot : decoded.fluids.propertyValues().keySet()) {
            int index = GregTechFluidPipeProfile.index(slot);
            if (index < 0 || index >= fixed.facts.count) problem = GregTechFluidPipeCodec.append(problem, "流体管来源含原型之外通道：" + slot);
            if (SemanticFields.integer(SemanticFields.get(decoded.fluids, slot), "amount", -1) > fixed.facts.perChannel) problem = GregTechFluidPipeCodec.append(problem, "流体管来源通道超过原型容量：" + slot);
        }
        if (!problem.isEmpty()) {
            String previous = SemanticFields.text(state, "semantic_gap");
            state = SemanticFields.with(state, "semantic_gap", SemanticValue.text(previous == null || previous.isEmpty() ? problem : previous + ";" + problem));
        }
        return state;
    }
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) {
        return definition != null && definition.prototype() == prototype && definition.profiles.binding(GregTechFluidPipeProfile.ID) == this;
    }
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try {
            require(definition); String problem = GregTechFluidPipeProfile.layoutProblem(state, facts.count);
            if (!problem.isEmpty()) return problem;
            if (shutter(SemanticFields.get(state, "covers"))) return "流体管通道模块尚未接管快门派生锁恢复";
            SemanticValue inventory = SemanticFields.get(state, "inventory"), items = SemanticFields.get(inventory, "items");
            if (inventory != null && (SemanticFields.integer(inventory, "slots", -1) != 0 || items == null || items.type != SemanticValue.Type.LIST || !items.list().isEmpty())) return "流体管正常本地库存须为零槽空列表";
            store(definition).require(state); return "";
        } catch (IOException unavailable) { return unavailable.getMessage(); }
    }
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        sourceIdentity(definition); return 0;
    }
    @Override public ForgeInventoryConstruction.Access localInventory(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile, Object meta) throws IOException {
        require(definition).shape(meta); if (store(definition).meta(tile) != meta) throw GregTechFluidPipeCodec.gap("流体管零库存载体不符");
        return new ForgeInventoryConstruction.Access() {
            public int size() { return 0; }
            public ItemStack get(int slot) { throw new IndexOutOfBoundsException("流体管无实物格"); }
            public boolean accepts(int slot, ItemStack stack) { return false; }
            public int limit(int slot, ItemStack stack) { return 0; }
            public void set(int slot, ItemStack stack) { throw new IndexOutOfBoundsException("流体管无实物格"); }
        };
    }
    // decoder逐根检查所有mFluid前缀，越界编号及坏类型同样保留完整原文。
    @Override public boolean retainsSourceEvidence(String root) { return root.startsWith("mFluid"); }
    @Override public boolean localFluidSource(ForgeGregTechMachines.Definition definition, String root) { return false; }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound source, NBTTagCompound physical, int slots) throws IOException {
        sourceIdentity(definition); if (slots != 0) throw GregTechFluidPipeCodec.gap("流体管来源零库存形状不符");
        if (facts != null) return GregTechFluidPipeProfile.values(facts.count, facts.manualConnections);
        // 源布局独立读取 exact 公开 final 数量；操作 ABI 缺口仍保 count 与逐通道 known。
        try {
            java.lang.reflect.Field count = prototype.getClass().getField("mPipeAmount");
            if (count.getDeclaringClass().getName().equals(TYPE) && count.getType() == int.class
                && java.lang.reflect.Modifier.isFinal(count.getModifiers()) && !java.lang.reflect.Modifier.isStatic(count.getModifiers())) {
                int value = count.getInt(prototype); if (GregTechFluidPipeProfile.normalCount(value)) return GregTechFluidPipeProfile.values(value);
            }
        } catch (ReflectiveOperationException unavailable) { /* captureState 保留固定操作 gap。 */ }
        return GregTechFluidPipeProfile.values(0);
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        String invalid = GregTechFluidPipeProfile.INSTANCE.validate(values); if (!invalid.isEmpty()) throw GregTechFluidPipeCodec.gap(invalid);
        GregTechFluidPipeCodec.Facts fixed = require(definition);
        int count = SemanticFields.integer(values, "channel_count", -1);
        if (count != 0 && count != fixed.count) throw GregTechFluidPipeCodec.gap("流体管目标通道数不是固定原型");
        fixed.shape(meta == null ? prototype : meta);
        fixed.layout(values, meta == null ? prototype : meta);
        if (meta != null && meta != prototype && shutter(GregTechCoverContent.observe(store(definition).tile(meta), definition.covers)))
            throw GregTechFluidPipeCodec.gap("流体管现场快门须由专属派生锁恢复能力接管");
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException { preflight(definition, values, meta); }
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException { preflight(definition, values, null); }
    static boolean shutter(SemanticValue covers) {
        if (covers == null || covers.type != SemanticValue.Type.PROPERTIES) return false;
        for (SemanticValue cover : covers.propertyValues().values())
            if (club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCoverControlProfiles.SHUTTER.equals(SemanticFields.text(cover, "profile"))) return true;
        return false;
    }
    /** fresh 原生模板自带现场流体；布局 writer 不注入目标资源，也不清除现场资源。 */
    @Override public void clearSource(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {}
}
