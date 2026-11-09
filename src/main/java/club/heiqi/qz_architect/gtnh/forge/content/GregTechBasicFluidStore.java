package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechFluidStore.Uncertain;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.fluids.FluidStack;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechFluidMaterials;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 已核双罐Basic共用原生输入fill；成品输出只在完整创造读取时恢复，待产物始终归原机。 */
public final class GregTechBasicFluidStore implements GregTechFluidStore {
    public static final String TYPE = "gregtech.api.metatileentity.implementations.MTEBasicMachineWithRecipe";
    private static final String BASIC = "gregtech.api.metatileentity.implementations.MTEBasicMachine", TANK = "gregtech.api.metatileentity.implementations.MTEBasicTank";
    private final ForgeGregTechMachines.Definition definition;
    private final GregTechFluidFacts facts;
    private final Class<?> type;
    private final Method capacity, input, output, fill;
    private final GregTechMetaFacts.Carrier carrier;
    private final GregTechMetaFacts.Registry registry;
    private final int limit;

    private static String capacityOwner(Object prototype) {
        if (prototype == null) return null;
        String type = prototype.getClass().getName();
        GregTechBasicMachineDeclarations.Declaration declared = GregTechBasicMachineDeclarations.classify(type);
        return declared == null ? null : declared.fluidCapacityOwner(type);
    }
    public static boolean supported(Object prototype) { return capacityOwner(prototype) != null; }
    /** 机器发布时固定ABI与容量；用途视图只替换Definition/流体依赖。 */
    static final class Publication {
        final Class<?> type;final Method capacity,input,output,fill;
        final GregTechMetaFacts.Carrier carrier;final GregTechMetaFacts.Registry registry;final int limit;
        Publication(Object prototype,int id,String canonical)throws ReflectiveOperationException,IOException {
            String owner=capacityOwner(prototype);if(owner==null)throw gap("Basic流体只接受已核双罐精确类型");
            type=prototype.getClass();capacity=method(type,"getCapacity",owner,int.class);
            input=method(type,"getFillableStack",TANK,FluidStack.class);output=method(type,"getDrainableStack",BASIC,FluidStack.class);
            fill=method(type,"fill",TANK,int.class,FluidStack.class,boolean.class);carrier=GregTechMetaFacts.carrier(type);
            registry=GregTechMetaFacts.registry(prototype,type.getName(),id,canonical,"Basic流体");
            limit=(Integer)call(capacity,prototype);if(limit<0)throw gap("Basic原型流体容量无效");
        }
        GregTechBasicFluidStore withDefinition(ForgeGregTechMachines.Definition definition) { return new GregTechBasicFluidStore(this,definition); }
    }
    static Publication publish(Object prototype,int id,String canonical) {
        if(!supported(prototype))return null;
        try { return new Publication(prototype,id,canonical); }
        catch(ReflectiveOperationException|IOException failure) {
            org.apache.logging.log4j.LogManager.getLogger(GregTechBasicFluidStore.class).warn("Basic输入流体固定ABI缺口",failure);return null;
        }
    }
    private final Publication publication;
    public GregTechBasicFluidStore(ForgeGregTechMachines.Definition definition)throws ReflectiveOperationException,IOException {
        this(new Publication(definition.prototype(),definition.id,definition.nativeCanonical),definition);
    }
    private GregTechBasicFluidStore(Publication publication,ForgeGregTechMachines.Definition definition) {
        this.publication=publication;this.definition=definition;this.facts=definition.fluidFacts();
        type=publication.type;capacity=publication.capacity;input=publication.input;output=publication.output;fill=publication.fill;
        carrier=publication.carrier;registry=publication.registry;limit=publication.limit;
    }
    public static GregTechBasicFluidStore bind(ForgeGregTechMachines.Definition definition) {
        Publication publication=publish(definition.prototype(),definition.id,definition.nativeCanonical);
        return publication==null?null:publication.withDefinition(definition);
    }
    public GregTechBasicFluidStore withDefinition(ForgeGregTechMachines.Definition definition) { return publication.withDefinition(definition); }
    public ForgeGregTechMachines.Definition definition() { return definition; }
    public Object meta(TileEntity tile) throws IOException {
        registry.published("Basic流体"); Object value=call(carrier.meta,tile);
        if (value == null || value.getClass()!=type || !carrier.identity(value,tile,definition.id)) throw gap("Basic流体注册原型身份变化");
        return value;
    }
    public TileEntity tile(Object meta) throws IOException { return (TileEntity)carrier.tile(meta); }
    private void shape(Object meta) throws IOException {
        if (meta == null || meta.getClass() != type || (Integer)call(capacity,meta) != limit) throw gap("Basic类型或固定容量变化");
        registry.published("Basic流体");
        carrier.present(meta,definition.id,definition.baseType,true,"Basic流体");
    }
    public static SemanticValue fluids(SemanticValue state) {
        SemanticValue value = GregTechMetaResources.resource(state,"fluids"); return value == null ? SemanticValue.properties() : value;
    }
    public void require(SemanticValue state) throws IOException {
        SemanticValue values = fluids(state); String problem = GregTechMetaResources.fluidsProblem(values);
        if (!problem.isEmpty()) throw gap(problem);
        for (String key : values.propertyValues().keySet()) {
            if (!key.equals("input") && !key.equals("output")) throw gap("Basic未声明流体槽："+key);
            SemanticValue value = SemanticFields.get(values,key); long amount = SemanticFields.integer(value,"amount",-1);
            if (amount < 0 || amount > limit) throw gap("Basic目标流体超过固定容量");
            if (!facts.value(facts.stack(value,(int)amount)).semantic().equals(value)) throw gap("Basic流体不能完整往返");
            GregTechFluidMaterials.data(value);
        }
    }
    public SemanticValue read(Object meta) throws IOException {
        shape(meta); SemanticValue values = SemanticValue.properties();
        for (String key : new String[]{"input","output"}) {
            FluidStack stack = (FluidStack)call(key.equals("input") ? input : output,meta);
            if (stack != null) {
                if (stack.amount < 0 || stack.amount > limit) throw gap("Basic现场流体越界");
                values = SemanticFields.with(values,key,facts.value(stack).semantic());
            }
        }
        return values;
    }
    public SemanticValue configurationState(Object meta, SemanticValue target) throws IOException {
        require(target); SemanticValue resources = SemanticFields.get(target,"resources");
        if (resources == null) resources = SemanticValue.properties();
        return SemanticFields.with(target,"resources",SemanticFields.with(resources,"fluids",read(meta)));
    }
    public List<Material> materials(SemanticValue target,SemanticValue held) throws IOException {
        require(target); SemanticValue wanted = fluids(target);
        if (!Objects.equals(SemanticFields.get(wanted,"output"),SemanticFields.get(held,"output"))) throw gap("Basic生存施工保留成品输出罐");
        SemanticValue before = SemanticFields.get(held,"input"), after = SemanticFields.get(wanted,"input");
        long old = SemanticFields.integer(before,"amount",0), next = SemanticFields.integer(after,"amount",0);
        if (next < old || before != null && (after == null || !Arrays.equals(GregTechFluidMaterials.data(before),GregTechFluidMaterials.data(after)))) throw gap("Basic输入不换液或倒退");
        // 原fill(0)不能从空罐建立流体身份；报价阶段拒绝，避免零材料步骤在首写后才发现无法回证。
        if (next == old && !Objects.equals(before, after)) throw gap("Basic原fill不能改变零增量输入流体身份");
        return next == old ? Collections.emptyList() : Collections.singletonList(GregTechFluidMaterials.material(after,next-old));
    }
    @Override public Session prepareFill(Object meta, SemanticValue target) throws IOException {
        SemanticValue before = read(meta); return new Session(meta, target, before, materials(target, before));
    }
    /** 载体负责库存与储能，完整快照才能核实输入补液之外的状态保持。 */
    private NBTTagCompound saved(Object meta) throws IOException {
        shape(meta); NBTTagCompound tag = new NBTTagCompound(); tile(meta).writeToNBT(tag); return (NBTTagCompound) tag.copy();
    }
    /** 原生load需同时编码两罐；existing时不触碰配方待产物。 */
    @Override public java.util.Set<String> builtinResourceKeys() { return java.util.Collections.singleton("fluids"); }
    public void writeTag(SemanticValue target,NBTTagCompound tag,boolean existing) throws IOException {
        require(target); tag.removeTag("mFluid"); tag.removeTag("mFluidOut"); if (!existing) tag.removeTag("mOutputFluid");
        for (String key : new String[]{"input","output"}) {
            SemanticValue value = SemanticFields.get(fluids(target),key);
            if (value != null) tag.setTag(key.equals("input") ? "mFluid" : "mFluidOut",facts.stack(value,(int)SemanticFields.integer(value,"amount",0)).writeToNBT(new NBTTagCompound()));
        }
    }
    @Override public void preflightInstall(SemanticValue target) throws IOException { materials(target, SemanticValue.properties()); }
    public final class Session implements GregTechFluidStore.FillSession {
        private final Object meta; private final SemanticValue target,before; private final List<Material> materials;
        private final NBTTagCompound untouched; private boolean started;
        Session(Object meta,SemanticValue target,SemanticValue before,List<Material> materials) throws IOException { this.meta=meta;this.target=target;this.before=before;this.materials=materials;untouched=saved(meta);untouched.removeTag("mFluid"); }
        public List<Material> materials() { return materials; }
        public boolean started() { return started; }
        private void unchanged(SemanticValue expected) throws IOException {
            NBTTagCompound current=saved(meta);current.removeTag("mFluid");
            if (!expected.equals(read(meta)) || !untouched.equals(current)) throw new Uncertain("Basic流体操作改变了预期外状态");
        }
        public void preflight() throws IOException {
            unchanged(before); if (materials.isEmpty()) return;
            Material row=materials.get(0); SemanticValue value=SemanticFields.get(fluids(target),"input");
            int accepted;
            try { accepted=(Integer)call(fill,meta,facts.stack(value,(int)row.count),false); }
            finally {
                try { unchanged(before); }
                catch (Uncertain mutation) { throw mutation; }
                catch (IOException | RuntimeException failure) { throw new Uncertain("Basic原 fill(false) 后无法证明载体未变", failure); }
            }
            if (accepted != row.count) throw gap("Basic原fill不接受完整输入差量");
        }
        public List<Material> write(BooleanSupplier live) throws IOException { return write(live, null); }
        @Override public List<Material> write(BooleanSupplier live, GregTechResourceOperations.WriteBoundary boundary) throws IOException {
            unchanged(before); carrier.live(meta,definition.id,definition.baseType,false,"Basic补液");
            if (!live.getAsBoolean()) throw gap("Basic补液首写前授权变化");
            if (!materials.isEmpty()) {
                Material row=materials.get(0); SemanticValue value=SemanticFields.get(fluids(target),"input"); if(boundary!=null)boundary.begin(); started=true;
                if ((Integer)call(fill,meta,facts.stack(value,(int)row.count),true) != row.count) throw new Uncertain("Basic原fill交付量与预扣不符");
            }
            unchanged(fluids(target)); if (!live.getAsBoolean()) throw new Uncertain("Basic补液后授权变化"); return materials;
        }
    }
    private static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
