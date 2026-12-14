package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.ForgeCaptureSource;

import java.io.IOException;
import java.util.ArrayList;
import java.lang.reflect.InvocationTargetException;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.ChunkPosition;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.construction.SiteInspection;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAlignmentProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechBaseFacingProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCompressedInputProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDigitalChestProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaState;
import club.heiqi.qz_architect.core.instance.MaterialContainer;
import club.heiqi.qz_architect.platform.forge.instance.ForgeStoredItems;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.ModContainer;

/** GT加载完成后通过既有内容注册revision发布；每个内容快照共用同一份不可变构造与成品映射。 */
public final class ForgeGregTechMachines implements ForgeBlockContent.Adapter {
    public static final String HOST = "gregtech:gt.blockmachines";
    private static final String API = "gregtech.api.GregTechAPI", BASIC = "gregtech.api.metatileentity.implementations.MTEBasicMachine";
    private static final ForgeGregTechMachines MISSING = new ForgeGregTechMachines(null, Collections.emptyMap(), GregTechMachineNames.EMPTY, null, null, null);
    private static ForgeGregTechMachines published;
    private static boolean assembling;
    private final Object[] registry;
    private final Map<String, Definition> machines;
    private final GregTechMachineNames names;
    private final GregTechMetaBindings.Catalog bindings;
    private final GregTechCoverContent.Snapshot covers;
    private final club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaSemantics boundCapability;
    private volatile BoundCache recent;
    private static final class BoundCache {
        final club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaSemantics capability;
        final ForgeGregTechMachines adapter;
        BoundCache(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaSemantics capability, ForgeGregTechMachines adapter) { this.capability = capability; this.adapter = adapter; }
    }
    private ForgeGregTechMachines(Object[] registry, Map<String, Definition> machines, GregTechMachineNames names, GregTechMetaBindings.Catalog bindings,
        club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaSemantics capability, GregTechCoverContent.Snapshot covers) {
        this.registry = registry;
        this.names = names;
        this.machines = Collections.unmodifiableMap(new HashMap<>(machines));
        this.bindings = bindings; this.boundCapability = capability; this.covers = covers;
    }
    @Override public ForgeBlockContent.Adapter snapshot(String identity, club.heiqi.qz_architect.core.content.ContentSemantics semantics) {
        club.heiqi.qz_architect.core.content.ContentSemantics.Capability capability = semantics.capability(identity);
        if (!(capability instanceof club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaSemantics) || bindings == null) return null;
        club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaSemantics selected = (club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaSemantics) capability;
        if (selected == boundCapability) return this;
        synchronized (ForgeBlockContent.class) {
            BoundCache cached = recent;
            if (cached != null && cached.capability == selected) return cached.adapter;
            if (assembling) throw new IllegalStateException("GT配置snapshot不能递归装配");
            assembling = true;
            try {
                ForgeGregTechMachines bound = compose(bindings.withProfiles(selected.profiles()), selected);
                recent = new BoundCache(selected, bound);
                return bound;
            } finally { assembling = false; }
        }
    }
    private ForgeGregTechMachines compose(GregTechMetaBindings.Catalog catalog, club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaSemantics capability) {
        GregTechCoverContent.Snapshot fixed = capability == null ? covers : GregTechCoverContent.rebind(covers, capability.coverProfiles());
        Map<String, Definition> values = new HashMap<>();
        for (Map.Entry<String, Definition> entry : machines.entrySet())
            values.put(entry.getKey(), new Definition(entry.getValue(), catalog.compose(entry.getValue().prototype, entry.getValue().profiles.machineConfiguration()), fixed));
        return new ForgeGregTechMachines(registry, values, names, catalog, capability, fixed);
    }

    public static ForgeGregTechMachines unavailable() { return MISSING; }

    /** FML加载完成是GT构造注册的发布边界；后继替换仍经ForgeBlockContent.register使现有缓存失效。 */
    /** 兼容旧入口；正式生命周期使用initialize(table)，原生表探测不在Forge锁内执行。 */
    public static void initialize() {
        synchronized (ForgeBlockContent.class) { if (published != null) return; }
        try { initialize(GregTechCoverContent.publish(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCoverProfiles.snapshot())); }
        catch (IOException failure) { throw new IllegalStateException("GT盖板表初始化失败", failure); }
    }

    public static void initialize(GregTechCoverContent.Snapshot table) {
        java.util.Objects.requireNonNull(table);
        synchronized (ForgeBlockContent.class) {
            if (assembling) throw new IllegalStateException("GT配置发布不能递归装配");
            assembling = true;
            try { initializeLocked(table); } finally { assembling = false; }
        }
    }

    private static void initializeLocked(GregTechCoverContent.Snapshot table) {
        ModContainer mod = Loader.instance().getIndexedModList().get("gregtech");
        if (mod == null || !"5.09.54.265".equals(mod.getVersion())) return;
        if (published != null) return;
        club.heiqi.qz_architect.core.content.ContentSemantics.installProviders();

        try {
            GregTechMetaBindings.Catalog catalog = GregTechMetaBindings.catalog(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaSemantics.profilesSnapshot());
            Class<?> apiType=Class.forName(API);
            Object[] prototypes = (Object[]) apiType.getField("METATILEENTITIES").get(null);
            GregTechPowerUpdates updates = new GregTechPowerUpdates();
            NativeEncoding machineEncoding = NativeEncoding.bind(false, apiType.getClassLoader(), updates);
            NativeEncoding pipeEncoding = NativeEncoding.bind(true, apiType.getClassLoader(), updates);
            Map<String, Definition> values = new HashMap<>();
            GregTechMachineNames names = GregTechMachineNames.create(prototypes);
            GregTechItemNames itemNames = table.itemNames();
            for (int id = 0; id < prototypes.length; id++) {
                Object prototype = prototypes[id];
                if (prototype == null) continue;
                String name = names.semantic(id);
                if (name == null) continue;
                gregtech.api.interfaces.metatileentity.IMetaTileEntity machine =
                    (gregtech.api.interfaces.metatileentity.IMetaTileEntity) prototype;
                ItemStack stack = machine.getStackForm(1L);
                int type = machine.getTileEntityBaseType();
                if (stack == null || stack.stackSize != 1 || stack.getItemDamage() != id || type < 0 || type > 15
                    || !stack.getItem().getClass().getName().equals("gregtech.common.blocks.ItemMachines")) continue;
                MaterialContainer.Key key = ForgeStoredItems.key(stack);
                if (key == null || ForgeStoredItems.restore(key, 1) == null) continue;
                values.put(name, Definition.publish(prototypes, id, type, prototype, names.canonical(id), key, catalog, table, itemNames, inherits(prototype.getClass(),"gregtech.api.metatileentity.MetaPipeEntity")?pipeEncoding:machineEncoding));
            }
            publish(new ForgeGregTechMachines(prototypes, values, names, catalog, null, table), true);
            updates.register();

        } catch (ReflectiveOperationException | IOException error) {
            throw new IllegalStateException("读取GT普通机器注册快照失败", cause(error));
        }
    }

    static ForgeGregTechMachines recompose(GregTechMetaBindings.Catalog catalog) {
        if (assembling) throw new IllegalStateException("GT配置probe/字段认领不能递归注册");
        assembling = true;
        try { return recomposeLocked(catalog); } finally { assembling = false; }
    }
    private static ForgeGregTechMachines recomposeLocked(GregTechMetaBindings.Catalog catalog) {
        ForgeGregTechMachines previous = published;
        if (previous == null) return null;
        validateHostOwners();
        return previous.compose(catalog, null);
    }
    /** 只更新宿主原生表；纯profile变更由业务snapshot绑定，不互调注册信号。 */
    public static void publishCoverTable(GregTechCoverContent.Snapshot table) {
        java.util.Objects.requireNonNull(table);
        synchronized (ForgeBlockContent.class) {
            if (published == null) throw new IllegalStateException("GT机器表尚未初始化");
            GregTechCoverContent.requireCurrentMapping(table);
            if (assembling) throw new IllegalStateException("GT盖板表不能递归发布");
            assembling = true;
            try {
                validateHostOwners();
                Map<String, Definition> values = new HashMap<>();
                for (Map.Entry<String, Definition> entry : published.machines.entrySet())
                    values.put(entry.getKey(), new Definition(entry.getValue(), entry.getValue().profiles, table, table.fluidFacts(), table.itemNames()));
                publish(new ForgeGregTechMachines(published.registry, values, published.names, published.bindings, null, table), false);
            } finally { assembling = false; }
        }
    }
    private static void validateHostOwners() { validateHostOwners(false); }
    private static void validateHostOwners(boolean first) {
        for (String contract : new String[] {club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts.BASIC_MACHINE, club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts.META_TILE, club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts.META_PIPE}) {
            String owner = contract.equals(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts.BASIC_MACHINE) ? "qz:gregtech" : "qz:gregtech-meta";
            String current = ForgeBlockContent.provider(contract);
            // 首次仍要求空注册位；后继仅可替换本仓原owner。
            if (first ? current != null : !owner.equals(current)) throw new IllegalStateException("GT发布不能覆盖已接管内容能力：" + contract);
        }
    }
    @Override public ForgeBlockContent.ConnectionDomain connections(SemanticValue state) {
        return GregTechLegacyChannels.required(state) ? covers : null;
    }

    public GregTechCoverContent.Snapshot coverTable() { return covers; }

    static void publishReplacement(ForgeGregTechMachines value) { if (value != null) publish(value, false); }
    private static void publish(ForgeGregTechMachines value, boolean first) {
        synchronized (ForgeBlockContent.class) {
            validateHostOwners(first);
            // Definition准备可能调用扩展；任何宿主注册提交前再次核对固定物品映射代际。
            GregTechCoverContent.requireCurrentMapping(value.covers);
            // capture有独立owner且宿主没有查询入口；先让其冲突失败，再提交已预核的三个content。
            ForgeCaptureSource.registerSnapshot(HOST, "qz:gregtech", "qz:gregtech",
                new ForgeCaptureSource.BlockSnapshot() {
                    @Override public ForgeCaptureSource.ConnectionFactory connections() { return value.covers; }
                    @Override public String machine(TileEntity tile) throws IOException { return GregTechCapture.basicMachineName(tile); }
                    @Override public int inventorySlots(TileEntity tile) throws IOException { return value.captureInventorySlotsBound(tile); }
                    @Override public SemanticValue observations(net.minecraft.world.chunk.Chunk chunk, Block block, int metadata, int x, int y, int z,
                        club.heiqi.qz_architect.core.capture.CaptureRequest request, long maximumBytes) throws IOException {
                        SemanticValue covers = GregTechCoverContent.captureInstanceFacts(chunk, x, y, z, value.covers, maximumBytes);
                        long remaining = covers == null ? maximumBytes : Math.max(0, maximumBytes - covers.memoryBytes());
                        SemanticValue endpoint = GregTechTargetEndpointBinding.captureObservation(chunk, x, y, z, request, remaining);
                        SemanticValue observations = endpoint == null ? covers : SemanticFields.with(covers, GregTechTargetEndpointBinding.OBSERVATION, endpoint);
                        SemanticValue appearance = value.captureHatchAppearance(chunk, x, y, z);
                        SemanticValue liveResources = value.captureLiveResourceObservation(chunk, x, y, z);
                        SemanticValue combined = observations;
                        if (appearance != null) for (Map.Entry<String, SemanticValue> fact : appearance.propertyValues().entrySet())
                            combined = SemanticFields.with(combined, fact.getKey(), fact.getValue());
                        if (liveResources != null) for (Map.Entry<String, SemanticValue> fact : liveResources.propertyValues().entrySet())
                            combined = SemanticFields.with(combined, fact.getKey(), fact.getValue());
                        if (combined != null && combined.memoryBytes() > maximumBytes)
                            throw new club.heiqi.qz_architect.core.capture.CaptureJob.SnapshotSpaceException("GT现场观察超过本格字节预算");
                        return combined;
                    }
                });
            for (String contract : new String[] {club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts.META_TILE, club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts.META_PIPE})
                ForgeBlockContent.register(contract, "qz:gregtech-meta", first ? null : "qz:gregtech-meta", value);
            ForgeBlockContent.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts.BASIC_MACHINE, "qz:gregtech", first ? null : "qz:gregtech", value);
            GregTechMetaContent.publish(value.machines);
            published = value;
        }
    }

    public static boolean inherits(Class<?> type, String name) {
        for (Class<?> current = type; current != null; current = current.getSuperclass())
            if (current.getName().equals(name)) return true;
        return false;
    }

    public Definition definition(SemanticValue state) throws ForgeBlockContent.HostEncodingGap {
        String name = SemanticFields.text(state, "machine");
        if (names.ambiguous(name)) throw new ForgeBlockContent.HostEncodingGap("GT重名机器旧状态缺少枚举命名别名，无法唯一解析：" + name);
        Definition value = machines.get(name);
        if (value == null || registry == null || registry[value.id] != value.prototype)
            throw new ForgeBlockContent.HostEncodingGap("当前GT注册表没有唯一且有效的普通机器构造");
        state = value.profiles.normalize(state);
        String problem = value.profiles.problem(state, covers.profiles);
        if (!problem.isEmpty()) throw new ForgeBlockContent.HostEncodingGap(problem);
        value.profiles.requireComplete(value, state);
        String main = SemanticFields.text(state, "main_facing");
        // GTNH2.9.0的265仍以protected isValidMainFacing限制水平面；不探调用setter。
        if (main != null && !java.util.Arrays.asList("north", "south", "west", "east").contains(main))
            throw new ForgeBlockContent.HostEncodingGap("GT普通机器主朝向仅支持水平四面");
        if (main != null && main.equals(SemanticFields.text(state, "facing")))
            throw new ForgeBlockContent.HostEncodingGap("GT普通机器输出面不能与主面相同");
        String family = SemanticFields.text(state, "family");
        if (family == null ? !value.family.equals("basic") : !value.family.equals(family))
            throw new ForgeBlockContent.HostEncodingGap("GT原型能力族与正式状态不符");
        try {
            GregTechMetaContent.resources(value, state);
            value.profiles.preflight(value, state, null);
            GregTechCoverContent.encode(state, covers);
        }
        catch (IOException invalid) { throw new ForgeBlockContent.HostEncodingGap(invalid.getMessage()); }
        return value;
    }

    public List<Material> materials(Interpretation content) throws IOException {
        Definition value = definition(content.state);
        List<Material> materials = new ArrayList<>();
        MaterialContainer.Key product = GregTechMaceratorBinding.productKey(value, content.state, value.item);
        materials.add(new Material(product.identity, product.damage, 1, product.tag()));
        materials.addAll(GregTechCoverContent.materials(content.state, covers));
        materials.addAll(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechFluidMaterials.materials(content.state));
        materials.addAll(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechEnergyMaterials.materials(content.state));
        materials.addAll(value.profiles.resourceMaterials(content.state));
        return Collections.unmodifiableList(materials);
    }

    public String problemState(SemanticValue state) {
        try { definition(state); return ""; }
        catch (ForgeBlockContent.HostEncodingGap gap) { return gap.getMessage(); }
    }

    @Override public int encode(SemanticValue state) {
        try { return definition(state).baseType; }
        catch (ForgeBlockContent.HostEncodingGap gap) { return -1; }
    }

    @Override public SemanticValue observe(int metadata, NBTTagCompound data) {
        return SemanticValue.properties(SemanticValue.property("semantic_gap", SemanticValue.text("裸数字GT来源缺少捕获时命名构造映射")));
    }

    public static Throwable cause(Throwable error) {
        return error instanceof InvocationTargetException ? ((InvocationTargetException) error).getCause() : error;
    }

    /** typed标签骨架只在GT发布时由当前原生空载体生成；每格不重新发现类型/版本。 */
    private static final class NativeEncoding {
        final String nativeId,problem;final int version;
        final GregTechPowerUpdates.Endpoints power;
        final GregTechPipeJoints joints;
        private NativeEncoding(String nativeId, int version, String problem, GregTechPowerUpdates.Endpoints power,
            GregTechPipeJoints joints) {
            this.nativeId = nativeId;
            this.version = version;
            this.problem = problem;
            this.power = power;
            this.joints = joints;
        }
        static NativeEncoding bind(boolean pipe, ClassLoader loader, GregTechPowerUpdates updates) {
            GregTechPowerUpdates.Endpoints power = null;
            GregTechPipeJoints joints = pipe ? new GregTechPipeJoints(loader, updates) : null;
            try{
                Class<?> nativeType=Class.forName("gregtech.api.metatileentity."+(pipe?"BaseMetaPipeEntity":"BaseMetaTileEntity"),false,loader);
                if(nativeType!=Class.forName(nativeType.getName(),false,ForgeGregTechMachines.class.getClassLoader())||!TileEntity.class.isAssignableFrom(nativeType))throw new IOException("GT恢复载体classSpace不符");
                // 普通成品放置只需要端点能力，不依赖完整复原用的 NBT 骨架。
                if (!pipe) power = new GregTechPowerUpdates.Endpoints(nativeType, updates);
                Class<?> mod=Class.forName("gregtech.GTMod",false,loader);
                if(mod!=Class.forName(mod.getName(),false,ForgeGregTechMachines.class.getClassLoader()))throw new IOException("GT版本字段classSpace不符");
                java.lang.reflect.Field field=mod.getField("NBT_VERSION");int flags=field.getModifiers();
                if(field.getDeclaringClass()!=mod||field.getType()!=int.class||!java.lang.reflect.Modifier.isStatic(flags)||!java.lang.reflect.Modifier.isFinal(flags))throw new IOException("GT当前NBT_VERSION原声明不符");
                int version=field.getInt(null);if(version<=0)throw new IOException("GT当前NBT_VERSION不是正版本");
                // 空载体仅问原注册typed id，不绑定MTE、不读取世界；所有默认运行字段都不进入骨架。
                TileEntity empty=(TileEntity)nativeType.getConstructor().newInstance();NBTTagCompound saved=new NBTTagCompound();empty.writeToNBT(saved);
                if(!saved.hasKey("id",8)||saved.getString("id").isEmpty())throw new IOException("GT原注册typed id缺失");
                return new NativeEncoding(saved.getString("id"), version, "", power, joints);
            }catch(ReflectiveOperationException|IOException|LinkageError unavailable){
                org.apache.logging.log4j.LogManager.getLogger(ForgeGregTechMachines.class).warn("GT正式恢复编码骨架不可用："+(pipe?"pipe":"machine"),unavailable);
                return new NativeEncoding("", 0, "GT正式恢复编码骨架不可用：" + unavailable.getClass().getSimpleName(), power, joints);
            }
        }
        void require()throws IOException{if(!problem.isEmpty())throw new ForgeBlockContent.HostEncodingGap(problem);}
        void project(NBTTagCompound tag){if(problem.isEmpty()){tag.setString("id",nativeId);tag.setInteger("nbtVersion",version);}}
    }
    public static final class Definition {
        private final Object[] registry;
        public final int id, baseType;
        private final Object prototype;
        private final MaterialContainer.Key item;
        public final String family;
        final String nativeCanonical;
        public final boolean pipe;
        public final int circuitSlot;
        public final GregTechMetaBindings.Snapshot profiles;
        public final GregTechCoverContent.Snapshot covers;
        private final NativeEncoding nativeEncoding;
        public final GregTechFluidContent.Tank fluidTank;
        public final GregTechBasicFluidStore basicFluid;
        public final GregTechMultiInputBinding.Store multiInput;
        public final GregTechCompressedInputBinding.Store compressedInput;
        final GregTechHatchBindings.InputFacts inputFacts;
        final GregTechHatchBindings.MufflerFacts mufflerFacts;
        final GregTechLongDistanceBinding.Facts longDistanceFacts;
        private final GregTechFluidFacts fluidFacts;
        private final GregTechItemNames itemNames;
        public final GregTechEnergyContent.Store energyStore;
        final GregTechEnergyModeBindings.Facts modeFacts;
        public final GregTechDigitalChestStore digitalChest;
        private final GregTechDigitalChestStore chestFacts;
        final GregTechAutomationFilterBinding.Facts filterFacts;
        final GregTechBufferBinding.Facts bufferFacts;
        final GregTechDistributorBinding.Facts distributorFacts;
        final GregTechRegulatorBinding.Facts regulatorFacts;

        private final Publication publication;
        private final GregTechResourceOperations resourceOwner;
        private final java.util.List<GregTechResourceOperations.LocalAction> localActions;
        private final IOException resourceOwnerFailure, modeFailure, fluidFailure, chestFailure;
        /** 原生ABI只在正式机器发布时建立；Profile、流体、物品与盖板分别是用途视图的显式依赖。 */
        private static final class Publication {
            final Object[] registry;final int id,baseType,circuitSlot;final Object prototype;
            final String nativeCanonical,family;final MaterialContainer.Key item;final boolean pipe;final NativeEncoding nativeEncoding;
            final GregTechMetaContent.MachineConfigurationFacts machineConfiguration;
            final GregTechHatchBindings.InputFacts input;final GregTechHatchBindings.MufflerFacts muffler;
            final GregTechLongDistanceBinding.Facts longDistance;
            final GregTechTransformerLifecycle transformer;
            final IOException transformerFailure;
            final GregTechBasicFluidStore.Publication basicFluid;
            final GregTechCompressedInputBinding.Store compressedInput;final GregTechMultiInputBinding.Store multiInput;
            final GregTechFluidContent.TankPublication tank;final GregTechEnergyModeBindings.Publication mode;
            final GregTechEnergyContent.Store energy;final GregTechDigitalChestStore chest;
            final GregTechAutomationFilterBinding.Facts filter;final GregTechBufferBinding.Facts buffer;
            final GregTechDistributorBinding.Facts distributor;final GregTechRegulatorBinding.Facts regulator;
            Publication(Object[] registry,int id,int baseType,Object prototype,String canonical,MaterialContainer.Key item,
                GregTechMetaBindings.Snapshot profiles,GregTechFluidFacts fluids,GregTechItemNames itemNames,NativeEncoding nativeEncoding)throws ReflectiveOperationException {
                this.registry=registry;this.id=id;this.baseType=baseType;this.prototype=prototype;this.nativeCanonical=canonical;
                this.item=item;this.nativeEncoding=nativeEncoding;this.family=GregTechMetaContent.family(prototype);
                this.pipe=inherits(prototype.getClass(),"gregtech.api.metatileentity.MetaPipeEntity");this.circuitSlot=GregTechMetaCircuitBinding.slot(prototype);
                this.machineConfiguration=profiles.machineConfiguration();
                muffler=GregTechHatchBindings.bindMuffler(registry,id,baseType,prototype,canonical,item,profiles);
                longDistance=GregTechLongDistanceBinding.bind(registry,id,baseType,prototype,canonical,item);
                GregTechTransformerLifecycle fixedTransformer = null;
                IOException missingTransformer = null;
                if (id == GregTechTransformerLifecycle.ID && GregTechTransformerLifecycle.TYPE.equals(prototype.getClass().getName())) {
                    try { fixedTransformer = new GregTechTransformerLifecycle(prototype); }
                    catch (ReflectiveOperationException | IOException | LinkageError unavailable) {
                        missingTransformer = GregTechAbi.expectedGap("主动变压器移除和赋主 ABI 不可用", unavailable);
                    }
                }
                transformer = fixedTransformer;
                transformerFailure = missingTransformer;
                basicFluid=GregTechBasicFluidStore.publish(prototype,id,canonical);
                compressedInput=GregTechCompressedInputBinding.bind(registry,id,prototype,canonical,profiles);
                multiInput=GregTechMultiInputBinding.bind(registry,id,prototype,canonical,profiles,fluids);
                input=GregTechHatchBindings.bindInput(registry,id,prototype,canonical,profiles);
                tank=GregTechFluidContent.publish(prototype,id,canonical,profiles,input);
                mode=GregTechEnergyModeBindings.publish(registry,id,prototype,canonical);
                energy=GregTechEnergyContent.publish(registry,id,baseType,prototype,canonical,profiles.generatorEnergyDeclaration());
                chest=GregTechDigitalChestStore.publish(prototype,id,canonical,itemNames);
                filter=GregTechAutomationFilterBinding.bind(prototype,itemNames);buffer=GregTechBufferBinding.bind(prototype);
                distributor=GregTechDistributorBinding.bind(prototype,buffer);regulator=GregTechRegulatorBinding.bind(prototype,buffer,itemNames);
            }
        }
        static Definition publish(Object[] registry,int id,int baseType,Object prototype,String canonical,MaterialContainer.Key item,
            GregTechMetaBindings.Catalog catalog,GregTechCoverContent.Snapshot covers,GregTechItemNames itemNames,NativeEncoding nativeEncoding)throws ReflectiveOperationException {
            GregTechMetaBindings.Snapshot profiles=catalog.compose(prototype);
            GregTechFluidFacts fluids=covers.fluidFacts();
            return new Definition(new Publication(registry,id,baseType,prototype,canonical,item,profiles,fluids,itemNames,nativeEncoding),profiles,covers,fluids,itemNames);
        }
        GregTechItemNames itemNames() { return itemNames; }
        private Definition(Definition previous,GregTechMetaBindings.Snapshot profiles,GregTechCoverContent.Snapshot covers) {
            this(previous.publication,profiles,covers,previous.fluidFacts,previous.itemNames);
        }
        private Definition(Definition previous,GregTechMetaBindings.Snapshot profiles,GregTechCoverContent.Snapshot covers,GregTechFluidFacts fluids,GregTechItemNames items) {
            this(previous.publication,profiles,covers,fluids,items);
        }
        /** 首次与后继用途共用这条派生路径；新增能力只在此声明其所属依赖。 */
        private Definition(Publication publication,GregTechMetaBindings.Snapshot profiles,GregTechCoverContent.Snapshot covers,GregTechFluidFacts fluids,GregTechItemNames items) {
            this.publication=publication;this.registry=publication.registry;this.id=publication.id;this.baseType=publication.baseType;
            this.prototype=publication.prototype;this.nativeCanonical=publication.nativeCanonical;this.item=publication.item;
            this.family=publication.family;this.pipe=publication.pipe;this.circuitSlot=publication.circuitSlot;this.nativeEncoding=publication.nativeEncoding;
            this.itemNames=java.util.Objects.requireNonNull(items);
            profiles=profiles.forUse(publication.prototype,fluids,items);
            this.profiles=profiles;this.covers=covers;this.fluidFacts=fluids;
            this.mufflerFacts=publication.muffler;this.longDistanceFacts=publication.longDistance;
            this.inputFacts=publication.input;this.chestFacts=publication.chest==null?null:publication.chest.withItems(items);
            this.filterFacts=publication.filter==null?null:publication.filter.withItems(items);
            this.bufferFacts=publication.buffer;this.distributorFacts=publication.distributor;
            this.regulatorFacts=publication.regulator==null?null:publication.regulator.withItems(items);
            this.basicFluid=publication.basicFluid==null?null:publication.basicFluid.withDefinition(this);
            this.compressedInput=publication.compressedInput==null?null:publication.compressedInput.withProfiles(profiles);
            this.multiInput=publication.multiInput==null?null:publication.multiInput.withProfiles(profiles,fluids);
            GregTechFluidContent.Tank tank=null;IOException fluidProblem=null;
            try { if(publication.tank!=null)tank=publication.tank.withProfiles(profiles,fluids); }
            catch(IOException unavailable) { fluidProblem=unavailable; }
            this.fluidTank=tank;this.fluidFailure=fluidProblem;
            GregTechEnergyModeBindings.Facts mode=null;IOException modeProblem=null;
            try { if(publication.mode!=null)mode=publication.mode.withProfiles(profiles); }
            catch(IOException unavailable) { modeProblem=unavailable; }
            this.modeFacts=mode;this.modeFailure=modeProblem;
            this.energyStore=publication.energy==null?null:publication.energy.withProfiles(profiles,modeFacts);
            GregTechDigitalChestStore chest=null;IOException chestProblem=null;
            try { if(chestFacts!=null)chest=chestFacts.withProfiles(profiles); }
            catch(IOException unavailable) { chestProblem=unavailable; }
            this.digitalChest=chest;this.chestFailure=chestProblem;
            GregTechResourceOperations owner=null;IOException failure=null;
            try { owner=profiles.composeResourceOperations(this); }
            catch(IOException unavailable) { failure=unavailable; }
            this.resourceOwner=owner;this.resourceOwnerFailure=failure;
            this.localActions=profiles.composeLocalActions(this,owner);
        }
        void requireView()throws IOException {
            if(energyStore!=null)energyStore.requireAvailable();
            if(chestFailure!=null)throw chestFailure;
            if(fluidFailure!=null)throw fluidFailure;
            if(modeFailure!=null)throw modeFailure;
            if(resourceOwnerFailure!=null)throw resourceOwnerFailure;
        }
        public java.util.List<GregTechResourceOperations.LocalAction> localResourceActions() throws IOException {
            if(resourceOwnerFailure!=null)throw resourceOwnerFailure;
            return localActions;
        }
        GregTechResourceOperations resourceOperations()throws IOException {
            if(resourceOwnerFailure!=null)throw resourceOwnerFailure;
            return resourceOwner;
        }

        /** 下游只观察当前Definition绑定原型，避免重读实时全局表。 */
        public Object prototype() { return prototype; }

        public ItemStack stack() throws IOException {
            return restoreProduct(item);
        }
        public ItemStack stack(SemanticValue state) throws IOException {
            return restoreProduct(GregTechMaceratorBinding.productKey(this, state, item));
        }
        private ItemStack restoreProduct(MaterialContainer.Key key) throws IOException {
            ItemStack stack = ForgeStoredItems.restore(key, 1);
            if (stack == null || Item.itemRegistry.getObject(key.identity) != stack.getItem())
                throw new ForgeBlockContent.HostEncodingGap("GT成品已失去完整重建能力");
            return stack;
        }

        public boolean matches(TileEntity tile) throws ReflectiveOperationException {
            if (tile == null || !inherits(tile.getClass(), pipe ? "gregtech.api.metatileentity.BaseMetaPipeEntity" : "gregtech.api.metatileentity.BaseMetaTileEntity")) return false;
            // 同 class、同 canonical 的旧新控制器与 Tesla 尺寸仍属于不同注册原型。
            if (((Number) tile.getClass().getMethod("getMetaTileID").invoke(tile)).intValue() != id) return false;
            Object meta = tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
            return registry[id] == prototype && profiles.runtimeClassMatches(this, meta)
                && GregTechNativeMachineIdentity.matches(id, prototype, meta, nativeCanonical,
                    ((gregtech.api.interfaces.metatileentity.IMetaTileEntity) meta).getMetaName());
        }

        public GregTechFluidFacts fluidFacts() { return fluidFacts; }
        long resourceCapacity(String key) throws IOException {
            if (key.equals("stored_energy") && GregTechStandardControllerType.find(prototype) == GregTechStandardControllerType.NANO_COMPLEX) {
                GregTechMetaBindings.Binding source = profiles.requiredBinding(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMultiblockProfile.ID);
                if (!(source instanceof GregTechMultiblockBinding)) throw new ForgeBlockContent.HostEncodingGap("Nano主控缺少固定纯容量来源");
                return ((GregTechMultiblockBinding) source).pureEnergyCapacity(this);
            }
            if (key.equals("stored_steam") && energyStore != null && energyStore.preservesRawSteam()) return energyStore.nominalSteamCapacity();
            if (key.equals("stored_energy") && energyStore != null) return energyStore.nominalCapacity();
            if (key.equals("fluid") && multiInput != null) return multiInput.capacity();
            if (key.equals("fluid") && fluidTank != null) return fluidTank.capacity();
            String method = key.equals("stored_energy") ? "maxEUStore" : key.equals("stored_steam") ? "maxSteamStore" : "getCapacity";
            try {
                long capacity = ((Number) prototype.getClass().getMethod(method).invoke(prototype)).longValue();
                if (family.equals("fluid_pipe") && method.equals("getCapacity")) {
                    int channels = prototype.getClass().getField("mPipeAmount").getInt(prototype);
                    if (channels <= 0) throw new IOException("GT管线没有可用流体通道");
                    capacity /= channels;
                }
                return capacity;
            } catch (ReflectiveOperationException error) {
                throw new ForgeBlockContent.HostEncodingGap("GT原型未声明资源容量能力：" + key);
            }
        }

        /** 自定义连接和默认模式回调由其专属适配器承担。 */
        public String placementProblem() {
            try {
                if (prototype instanceof gregtech.api.interfaces.metatileentity.IConnectable) {
                    String owner = virtualOwner(prototype.getClass(), "connect", int.class, ForgeDirection.class);
                    if (!owner.equals("gregtech.api.metatileentity.MetaPipeEntity")
                        && !owner.equals("gregtech.api.metatileentity.implementations.MTEFrame"))
                        return "GT原型的连接回调尚未确认UNKNOWN侧无邻格副作用";
                }
                String defaults = virtualOwner(prototype.getClass(), "initDefaultModes", void.class, NBTTagCompound.class);
                if (!defaults.equals("gregtech.api.metatileentity.CommonMetaTileEntity")
                    && !defaults.equals("gregtech.api.metatileentity.MetaPipeEntity")
                    && !defaults.equals("gregtech.api.metatileentity.implementations.MTEBasicMachine")
                    && !(defaults.equals("gregtech.api.metatileentity.implementations.MTEHatchInputBus")
                        && profiles.has(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles.INPUT_BUS))
                    && !(defaults.equals(GregTechHatchBindings.INPUT) && GregTechHatchBindings.inputPrototype(prototype)
                        && profiles.has(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHatchProfiles.FLUID_INPUT_ID))
                    && !(defaults.equals("gregtech.api.metatileentity.implementations.MTEHatchMaintenance") && GregTechDroneBinding.isDownlink(prototype)
                        && profiles.has(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDroneProfiles.DOWNLINK_ID))
                    && !profiles.permitsLocalDefaultModes(this, defaults))
                    return "GT原型的默认模式回调尚未确认单格施工边界";
                return "";
            } catch (ReflectiveOperationException error) { return "GT原型缺少已声明的放置回调ABI"; }
        }

        public boolean place(ItemStack stack, EntityPlayer player, World world, int[] p) throws ReflectiveOperationException, IOException {
            String problem = placementProblem();
            if (!problem.isEmpty()) throw new ForgeBlockContent.HostEncodingGap(problem);
            if (!(world instanceof net.minecraft.world.WorldServer)) throw new ForgeBlockContent.HostEncodingGap("GT施工需要服务端世界");
            preflightInstalledPower(world, null);
            // 每次独立创建，避免沿用缓存假玩家的潜行、工具和副手；真实玩家只提供归属。
            EntityPlayer worker = new net.minecraftforge.common.util.FakePlayer((net.minecraft.world.WorldServer) world,
                new com.mojang.authlib.GameProfile(player.getUniqueID(), player.getCommandSenderName())) {
                @Override public String getDisplayName() { return player.getDisplayName(); }
            };
            worker.setLocationAndAngles(player.posX, player.posY, player.posZ, player.rotationYaw, player.rotationPitch);
            worker.setSneaking(false);
            for (int slot = 0; slot < worker.inventory.getSizeInventory(); slot++)
                if (worker.inventory.getStackInSlot(slot) != null) throw new ForgeBlockContent.HostEncodingGap("GT施工假玩家库存不是空库存");
            if (Loader.isModLoaded("backhand") && gregtech.crossmod.backhand.Backhand.getOffhandItem(worker) != null)
                throw new ForgeBlockContent.HostEncodingGap("GT施工假玩家副手不是空手");
            // UNKNOWN 在已核 MetaPipeEntity.connect 中直接返回；非潜行隔离普通机的邻格连接分支。
            // 最后参数是成品 mID，世界 metadata 由 ItemMachines 内部选择。
            return (Boolean) stack.getItem().getClass().getMethod("placeBlockAt", ItemStack.class, EntityPlayer.class,
                World.class, int.class, int.class, int.class, int.class, float.class, float.class, float.class, int.class)
                .invoke(stack.getItem(), stack, worker, world, p[0], p[1], p[2], ForgeDirection.UNKNOWN.ordinal(), .5F, .5F, .5F, id);
        }

        private void preflightInstalledPower(World world, TileEntity candidate) throws IOException {
            if (!pipe) {
                if (nativeEncoding.power == null) throw new ForgeBlockContent.HostEncodingGap("GT 新机缺少电气端点刷新能力");
                nativeEncoding.power.preflight(world, candidate);
            } else if ("cable".equals(family)) {
                nativeEncoding.joints.requireCableUpdate(world);
            }
        }

        /** 只登记已完成配置且读回一致的新载体，原位调整交给 GT 正常处理。 */
        public void scheduleInstalledPower(TileEntity tile) throws IOException {
            if (!pipe) nativeEncoding.power.installed(tile);
            else if ("cable".equals(family)) nativeEncoding.joints.cableInstalled(tile);
        }

        public void preflightPipePlacement(SemanticValue state, World world, int[] position) throws IOException {
            if (pipe) nativeEncoding.joints.placement(this, state, world, position);
        }
    }

    /** 原生默认模式就位后，先主朝向再最终输出面，避免setMainFacing连带改动输出面。 */
    public static void configure(TileEntity tile, SemanticValue state) throws ReflectiveOperationException, IOException {
        from(ForgeBlockContent.snapshot()).configureBound(tile, state);
    }

    /** 仅以本快照核对原生 canonical 与来源 mID，正式状态仍只接受语义名。 */
    String sourceNameBound(String canonical, NBTTagCompound data) {
        String name = names.resolve(canonical, data);
        return machines.containsKey(name) ? name : null;
    }
    /** 命名能力缺口只产生拒绝状态；不填充可被当作有效身份的 machine。 */
    SemanticValue sourceGapBound(String canonical, NBTTagCompound data) {
        String problem = names.sourceProblem(canonical, data);
        if (problem == null && data != null && data.hasKey("mID", 3)) {
            int id = data.getInteger("mID");
            String semantic = names.semantic(id);
            if (semantic != null && sourceNameBound(canonical, data) == null)
                problem = "GT注册来源未对应固定定义：mID=" + id + ", actualcanonical=" + canonical
                    + ", expectedcanonical=" + names.canonical(id) + ", semantic=" + semantic + ", fixeddefinition=" + machines.containsKey(semantic);
        }
        return problem == null ? null : SemanticValue.properties(
            SemanticValue.property("semantic_gap", SemanticValue.text(problem)),
            SemanticValue.property("semantic_complete", SemanticValue.bool(false)),
            SemanticValue.property("block_entity", SemanticValue.bool(true)));
    }
    public String contractBound(String name) {
        Definition definition = machines.get(name);
        if (definition == null) return null;
        return definition.family.equals("basic") ? club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts.BASIC_MACHINE
            : definition.pipe ? club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts.META_PIPE : club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts.META_TILE;
    }
    /** 捕获snapshot持有本adapter；布局由固定模块提供，不在正文配额前复制NBT或访问代理。 */
    public int captureInventorySlotsBound(TileEntity tile) throws IOException {
        if (tile == null) return -1;
        try {
            Object meta = tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
            if (meta == null) return -1;
            int id = ((Number) tile.getClass().getMethod("getMetaTileID").invoke(tile)).intValue();
            Definition definition = machines.get(names.semantic(id));
            // 未能唯一解析的GT来源仍保留原NBT，由内容解释交付身份缺口。
            if (definition == null || !definition.matches(tile)) return -1;
            int slots = definition.profiles.captureInventorySlots(definition, meta);
            if (slots >= 0) return slots;
            return tile instanceof net.minecraft.inventory.IInventory ? ((net.minecraft.inventory.IInventory) tile).getSizeInventory() : -1;
        } catch (ForgeBlockContent.HostEncodingGap unavailable) {
            // 个别能力缺口保留原NBT，正文按所属模块交付semantic_gap；不得尝试代理库存。
            return -1;
        } catch (ReflectiveOperationException failure) {
            throw new IOException("GT捕获本地库存尺寸失败", cause(failure));
        }
    }
    public SemanticValue captureBound(String name, NBTTagCompound data, int slots) throws IOException { return captureBound(name, data, slots, true); }
    public SemanticValue captureBound(String name, NBTTagCompound data, int slots, boolean fresh) throws IOException {
        return captureBound(name, data, slots, fresh, null);
    }
    SemanticValue captureBound(String name, NBTTagCompound data, int slots, boolean fresh, SemanticValue observations) throws IOException {
        Definition definition = machines.get(name);
        if (definition == null || !name.equals(names.resolve(definition.nativeCanonical, data))) return null;
        return GregTechMetaContent.capture(definition, name, data, slots, fresh, observations);
    }

    /** 本次用途固定身份的只读选择；先取现场id再核双向meta，不保存或借用原型。 */
    Definition observedDefinitionBound(TileEntity tile) throws IOException {
        if (tile == null) return null;
        try {
            int id = ((Number) tile.getClass().getMethod("getMetaTileID").invoke(tile)).intValue();
            Definition definition = machines.get(names.semantic(id));
            if (definition == null || tile.getClass().getMethod("getMetaTileEntity").invoke(tile) == null) return null;
            return definition.matches(tile) ? definition : null;
        } catch (NoSuchMethodException absent) { return null; }
        catch (ReflectiveOperationException failure) { throw new IOException("GT固定现场身份读取失败", cause(failure)); }
    }

    private SemanticValue captureLiveResourceObservation(net.minecraft.world.chunk.Chunk chunk, int x, int y, int z) throws IOException {
        // 仅消费已持有区块同格实体，不触发加载或借用原型资源。
        TileEntity tile = chunk.chunkTileEntityMap.get(new ChunkPosition(x & 15, y, z & 15));
        if (tile == null || tile.getWorldObj() != chunk.worldObj || tile.xCoord != x || tile.yCoord != y || tile.zCoord != z) return null;
        try {
            Definition definition = observedDefinitionBound(tile);
            if (definition == null) return null;
            Object meta = tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
            return definition.profiles.captureLiveResourceObservation(definition, meta);
        } catch (NoSuchMethodException absent) { return null; }
        catch (ReflectiveOperationException failure) { throw new IOException("GT现场资源身份读取失败", cause(failure)); }
    }

    private SemanticValue captureHatchAppearance(net.minecraft.world.chunk.Chunk chunk, int x, int y, int z) throws IOException {
        // 已持有区块上的同格查询不会触发外部加载或新建方块实体。
        TileEntity tile = chunk.chunkTileEntityMap.get(new ChunkPosition(x & 15, y, z & 15));
        if (tile == null || tile.getWorldObj() != chunk.worldObj || tile.xCoord != x || tile.yCoord != y || tile.zCoord != z
            || !inherits(tile.getClass(), "gregtech.api.metatileentity.BaseMetaTileEntity")) return null;
        try {
            int id = ((Number) tile.getClass().getMethod("getMetaTileID").invoke(tile)).intValue();
            if (id != 9415 && id != 9416) return null;
            Definition definition = machines.get(names.semantic(id));
            if (definition == null || !definition.matches(tile)) return null;
            Object meta = tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
            return GregTechHatchBindings.captureAppearanceObservation(definition, tile, meta);
        } catch (NoSuchMethodException | IllegalAccessException unavailable) {
            expectedFailure(unavailable);
            return null;
        } catch (ReflectiveOperationException failure) {
            throw new IOException("GT仓机壳现场身份读取失败", failure);
        }
    }
    public void configureBound(TileEntity tile, SemanticValue state) throws ReflectiveOperationException, IOException { configureBound(tile, state, null); }
    public void configureBound(TileEntity tile, SemanticValue state, EntityPlayer actor) throws ReflectiveOperationException, IOException { configure(tile, state, definition(state), actor); }
    /** 本仓施工内部入口：只在已预扣且正常成品放置成功后调用，原位配置继续使用configureBound。 */
    public void configureInstalledBound(TileEntity tile, SemanticValue state, EntityPlayer actor, java.util.function.BooleanSupplier live)
        throws ReflectiveOperationException, IOException {
        Definition machine = definition(state);
        if (tile == null || live == null || !live.getAsBoolean()) throw new ForgeBlockContent.HostEncodingGap("GT新装配置授权已失效");
        World world = tile.getWorldObj();
        GregTechActors.require(world, actor);
        if (tile.isInvalid() || world.getTileEntity(tile.xCoord, tile.yCoord, tile.zCoord) != tile || !machine.matches(tile)
            || !machine.pipe && !actor.getUniqueID().equals(tile.getClass().getMethod("getOwnerUuid").invoke(tile)))
            throw new ForgeBlockContent.HostEncodingGap("GT新装配置的现场或玩家归属变化");
        state = machine.profiles.normalize(state);
        String problem = problemState(state);
        if (!problem.isEmpty()) throw new ForgeBlockContent.HostEncodingGap(problem);
        Object meta = tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
        if (!live.getAsBoolean()) throw new ForgeBlockContent.HostEncodingGap("GT新装初值写入前授权已失效");
        machine.profiles.initializeInstalledConfiguration(machine, state, meta);
        if (!live.getAsBoolean()) throw new ForgeBlockContent.HostEncodingGap("GT新装正常配置前授权已失效");
        configureBound(tile, state, actor);
    }
    public SemanticValue observeBound(TileEntity tile) throws IOException { return GregTechMetaContent.observe(tile, machines, names); }
    SemanticValue observeBound(TileEntity tile, String canonical, NBTTagCompound data) throws IOException { return GregTechMetaContent.observe(tile, machines, names, canonical, data); }

    private static EntityPlayer configurationActor(World world, java.util.UUID actor) throws IOException {
        if (actor == null) return null;
        return GregTechActors.find(world, actor);
    }

    private static void configure(TileEntity tile, SemanticValue state, Definition definition, EntityPlayer actor) throws ReflectiveOperationException, IOException {
        GregTechCoverContent.preflightDerivedConfiguration(tile, state, definition.covers);
        state = definition.profiles.normalize(state);
        Object meta = tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
        // 先校验固定profile和现场空闲边界，再改任何共同字段。
        definition.profiles.preflight(definition, state, meta);
        definition.profiles.preflightActor(definition, state, meta, actor);
        GregTechResourceOperations resources = definition.profiles.resourceOperations(definition);
        if (resources != null) resources.beforeConfiguration(tile, state, definition);
        GregTechLongDistanceBinding.ConfigurationGuard endpoint=definition.longDistanceFacts==null?null:GregTechLongDistanceBinding.configurationGuard(definition,meta);
        GregTechMetaCommonConfiguration.WorkPermission work = GregTechMetaCommonConfiguration.prepareWorkPermission(tile, state, definition);
        String main = SemanticFields.text(state, "main_facing");
        if (main != null && !Boolean.TRUE.equals(meta.getClass().getMethod("setMainFacing", ForgeDirection.class).invoke(meta, direction(main))))
            throw new IllegalStateException("GT原生主朝向配置未受理");
        String facing = SemanticFields.text(state, "facing");
        if (facing != null && (!club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMultiblockProfile.ID.equals(definition.profiles.creativeDirectProfile(definition))
            || tile.getClass().getMethod("getFrontFacing").invoke(tile) != direction(facing)))
            tile.getClass().getMethod("setFrontFacing", ForgeDirection.class).invoke(tile, direction(facing));
        if (work == null && SemanticFields.get(state, "work_allowed") != null)
            tile.getClass().getMethod(SemanticFields.flag(state, "work_allowed") ? "enableWorking" : "disableWorking").invoke(tile);
        for (String[] field : new String[][] { { "auto_output_items", "mItemTransfer" }, { "auto_output_fluids", "mFluidTransfer" },
            { "input_from_output_side", "mAllowInputFromOutputSide" }, { "filter_disabled", "mDisableFilter" }, { "multi_stack_disabled", "mDisableMultiStack" } })
            if (SemanticFields.get(state, field[0]) != null) meta.getClass().getField(field[1]).setBoolean(meta, SemanticFields.flag(state, field[0]));
        GregTechMetaContent.configure(tile, state, definition, actor);
        if(endpoint!=null)endpoint.verify();
        if (work != null) work.apply();
        tile.markDirty();
    }

    private static ForgeDirection direction(String direction) {
        return ForgeDirection.valueOf(direction.toUpperCase(java.util.Locale.ROOT));
    }

    /** 目标用途必须按已解释的身份取得宿主快照，不能借其它合同的能力。 */
    public static ForgeGregTechMachines from(ForgeBlockContent content, String identity) {
        ForgeBlockContent.Adapter adapter = content.adapter(identity);
        return adapter instanceof ForgeGregTechMachines ? (ForgeGregTechMachines) adapter : unavailable();
    }
    /** 仅供尚未解析身份的原始来源查命名表；解析后的操作使用逐身份入口。 */
    public static ForgeGregTechMachines from(ForgeBlockContent content) {
        for (String contract : new String[] {club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts.BASIC_MACHINE, club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts.META_TILE, club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts.META_PIPE}) {
            ForgeBlockContent.Adapter adapter = content.adapter(contract);
            if (adapter instanceof ForgeGregTechMachines) return (ForgeGregTechMachines) adapter;
        }
        return unavailable();
    }
    @Override public club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction.Access inventory(TileEntity tile, Interpretation owner) { return inventory(tile, owner, null); }
    @Override public club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction.Access inventory(TileEntity tile, Interpretation owner, java.util.UUID actor) { return GregTechMetaContent.inventory(tile, owner, machines.get(SemanticFields.text(owner.state, "machine")), actor); }
    @Override public String installationIdentity(String identity) { return HOST; }
    @Override public boolean customInstallation() { return true; }
    @Override public boolean customInstallation(club.heiqi.qz_architect.core.construction.ConstructionStatus.Mode mode) { return mode == club.heiqi.qz_architect.core.construction.ConstructionStatus.Mode.SURVIVAL; }
    @Override public boolean canConfigure(club.heiqi.qz_architect.core.construction.ConstructionData.Actual before,
        club.heiqi.qz_architect.core.construction.ConstructionStatus.Mode mode, ForgeBlockContent content) {
        if (before == null || before.target == null || before.target.interpretation == null || !before.tileEntity || before.state == null
            || !before.identity.equals(before.target.interpretation.identity)) return false;
        if (mode == club.heiqi.qz_architect.core.construction.ConstructionStatus.Mode.CREATIVE) {
            try {
                Definition definition = definition(before.target.interpretation.state);
                // 直配型号仅走所属profile规划，不借资源或通用配置fallback进入原生重载。
                if (definition.profiles.creativeDirectProfile(definition) != null)
                    return club.heiqi.qz_architect.gtnh.forge.construction.GregTechMetaConfigurationConstruction.canConfigure(before, mode, content, ForgeGregTechMachines::preflightProfiles);
                if (!definition.profiles.permitsReload(GregTechConfiguration.Role.EXISTING_LOAD)) return false;
            } catch (ForgeBlockContent.HostEncodingGap unavailable) { return false; }
        }
        if(club.heiqi.qz_architect.gtnh.forge.construction.GregTechResourceConstruction.canConfigure(before,mode,content))return true;
        if (club.heiqi.qz_architect.gtnh.forge.construction.GregTechMetaConfigurationConstruction.canConfigure(before, mode, content, ForgeGregTechMachines::preflightProfiles)) return true;
        if (mode == club.heiqi.qz_architect.core.construction.ConstructionStatus.Mode.CREATIVE) {
            String current = SemanticFields.text(before.state, "machine"), desired = SemanticFields.text(before.target.interpretation.state, "machine");
            return current != null && current.equals(desired) && problemState(before.target.interpretation.state).isEmpty();
        }
        if (mode != club.heiqi.qz_architect.core.construction.ConstructionStatus.Mode.SURVIVAL) return false;
        club.heiqi.qz_architect.core.construction.ConstructionCapability.Plan local =
            club.heiqi.qz_architect.gtnh.forge.construction.GregTechCoverConstruction.local(before, mode, false, covers);
        return local != null && local.action != null;
    }
    @Override public boolean configure(TileEntity tile, NBTTagCompound fresh, SemanticValue state, int metadata) throws IOException { return configure(tile, fresh, state, metadata, null); }
    @Override public boolean configure(TileEntity tile, NBTTagCompound fresh, SemanticValue state, int metadata, java.util.UUID actor) throws IOException {
        EntityPlayer operator = configurationActor(tile == null ? null : tile.getWorldObj(), actor);
        Definition machine = definition(state);
        GregTechCoverContent.preflightDerivedConfiguration(tile, state, machine.covers);
        if (metadata != machine.baseType || tile == null || !inherits(tile.getClass(), machine.pipe
            ? "gregtech.api.metatileentity.BaseMetaPipeEntity" : "gregtech.api.metatileentity.BaseMetaTileEntity"))
            throw new ForgeBlockContent.HostEncodingGap("GT创造配置的载体类型不符");
        String direct = machine.profiles.creativeDirectProfile(machine);
        if (direct != null) {
            configureCreativeDirect(tile, state, machine, direct, operator);
            return false; // 同一MTE已完成写入，宿主不再消费fresh。
        }
        Object configurationMeta = null;
        if (ordinaryLocalConfiguration(machine)) try {
            configurationMeta = tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
            if (configurationMeta != null && !machine.matches(tile)) throw new ForgeBlockContent.HostEncodingGap("本地配置的现场原型与固定目标不符");
        } catch (ReflectiveOperationException failure) { throw new IOException("本地配置的现场身份读取失败", cause(failure)); }
        machine.profiles.preflightActor(machine, state, configurationMeta, operator);
        GregTechResourceOperations resources = machine.profiles.resourceOperations(machine);
        if (resources != null) try {
            if (!machine.matches(tile)) throw new ForgeBlockContent.HostEncodingGap("GT资源原位恢复的固定原型不符");
            Object meta = tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
            resources.preflightRewrite(meta, resources.configurationState(meta,state));
        } catch (ReflectiveOperationException failure) { throw new IOException("GT资源原位恢复检查失败", cause(failure)); }
        if (resources == null && machine.digitalChest == null && machine.compressedInput==null && !machine.profiles.resourceMaterials(state).isEmpty()) throw new ForgeBlockContent.HostEncodingGap("GT所属成品资源恢复尚无付费供给能力");
        if (resources == null && machine.digitalChest == null && machine.compressedInput==null && !nativeResourceContents(tile).isEmpty()) throw new ForgeBlockContent.HostEncodingGap("GT已有所属成品资源保留，仅可同资源原位配置");
        GregTechCoverContent.preflightInstallation(machine, state, covers);
        // 正式附件与既有连接的拒绝发生在原生readFromNBT之前，fresh尚未提交。
        GregTechCoverContent.prepareRestore(this, tile, machine.prototype(), state, metadata, covers);
        if(machine.compressedInput!=null)try{
            // 同TE只可保留现场相同槽的既有零身份；编码器本身不猜新建/保留角色。
            Object meta=tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
            machine.compressedInput.requireRetainedZero(meta,state);
        }catch(ReflectiveOperationException failure){throw new IOException("压缩库创造原位配置资格读取失败",cause(failure));}
        writeState(state, fresh, machine, true);
        return true;
    }
    private void configureCreativeDirect(TileEntity tile, SemanticValue state, Definition machine, String profile, EntityPlayer operator) throws IOException {
        World world = tile.getWorldObj();
        GregTechActors.require(world, operator);
        state = machine.profiles.normalize(state);
        String problem = problemState(state);
        if (!problem.isEmpty()) throw new ForgeBlockContent.HostEncodingGap(problem);
        SemanticValue target = GregTechMetaProfiles.values(state, profile);
        try {
            if (!operator.capabilities.isCreativeMode || world.getTileEntity(tile.xCoord, tile.yCoord, tile.zCoord) != tile || !machine.matches(tile))
                throw new ForgeBlockContent.HostEncodingGap("GT创造直配需要同址同型的现场载体及创造模式操作者");
            java.lang.reflect.Method owner = tile.getClass().getMethod("getOwnerUuid"), getMeta = tile.getClass().getMethod("getMetaTileEntity");
            Object priorOwner = owner.invoke(tile), meta = getMeta.invoke(tile);
            boolean controller = club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMultiblockProfile.ID.equals(profile);
            Object inventory = controller ? meta.getClass().getMethod("getRealInventory").invoke(meta) : null;
            ItemStack[] contents = controller ? copyInventory((ItemStack[]) inventory) : null;
            SemanticValue resources = controller ? GregTechMetaContent.readResources(tile, machines, names) : null;
            if (Boolean.TRUE.equals(tile.getClass().getMethod("privateAccess").invoke(tile)) && !operator.getUniqueID().equals(priorOwner))
                throw new ForgeBlockContent.HostEncodingGap("GT创造直配的私有载体归属不符");
            SemanticValue observed = observeBound(tile);
            if (target == null || observed == null || !SemanticFields.flag(observed, "semantic_complete"))
                throw new ForgeBlockContent.HostEncodingGap("GT创造直配缺少完整现场或目标配置");
            SemanticValue projected = GregTechMetaContent.observation(observed, state, machine.profiles);
            if (!sameCreativeDirectRemainder(creativeDirectComparison(directComparison(state), machine, controller),
                creativeDirectComparison(directComparison(projected), machine, controller), profile))
                throw new ForgeBlockContent.HostEncodingGap("GT创造直配只允许改变所属配置，现场其它正式状态须一致");
            GregTechMetaBindings.Binding binding = machine.profiles.binding(profile);
            if (controller) {
                machine.profiles.preflight(machine, state, meta);
                machine.profiles.preflightActor(machine, state, meta, operator);
                machine.profiles.machineConfiguration().preflight(state, meta);
                String retainedFront = GregTechCoverContent.retainedFrontProblem(machine, observed, state);
                if (!retainedFront.isEmpty()) throw new ForgeBlockContent.HostEncodingGap(retainedFront);
                GregTechMetaContent.configureControllerDirect(tile, state, machine, meta, observed, operator);
            } else {
                binding.preflight(machine, target, meta);
                binding.preflightActor(machine, target, meta, operator);
                if (!target.equals(GregTechMetaProfiles.values(observed, profile))) binding.apply(machine, target, meta, operator);
            }
            SemanticValue after = observeBound(tile);
            boolean matches = after != null && (controller
                ? directComparison(state).equals(directComparison(GregTechMetaContent.observation(after, state, machine.profiles)))
                : target.equals(GregTechMetaProfiles.values(after, profile)));
            if (!matches || !SemanticFields.flag(after, "semantic_complete")
                || !sameCreativeDirectRemainder(creativeDirectComparison(observed, machine, controller), creativeDirectComparison(after, machine, controller), profile)
                || getMeta.invoke(tile) != meta || controller && (meta.getClass().getMethod("getRealInventory").invoke(meta) != inventory
                    || !sameInventory((ItemStack[]) inventory, contents)
                    || !java.util.Objects.equals(resources, GregTechMetaContent.readResources(tile, machines, names)))
                || world.getTileEntity(tile.xCoord, tile.yCoord, tile.zCoord) != tile || !machine.matches(tile)
                || !java.util.Objects.equals(priorOwner, owner.invoke(tile)))
                throw new IOException("GT创造直配未完整读回同一载体和所属配置");
            tile.markDirty();
            world.markBlockForUpdate(tile.xCoord, tile.yCoord, tile.zCoord);
        } catch (ReflectiveOperationException failure) {
            throw new IOException("GT创造直配无法核对载体身份", cause(failure));
        }
    }
    private SemanticValue directComparison(SemanticValue state) {
        return new Interpretation(contractBound(SemanticFields.text(state, "machine")), state, true,
            java.util.Collections.emptyList(), java.util.Collections.emptyList(), "", null, false, "").comparisonState();
    }
    private static ItemStack[] copyInventory(ItemStack[] inventory) {
        ItemStack[] result = new ItemStack[inventory.length];
        for (int i = 0; i < result.length; i++) result[i] = inventory[i] == null ? null : inventory[i].copy();
        return result;
    }
    private static boolean sameInventory(ItemStack[] inventory, ItemStack[] before) {
        if (inventory.length != before.length) return false;
        for (int i = 0; i < before.length; i++) if (!ItemStack.areItemStacksEqual(inventory[i], before[i])) return false;
        return true;
    }
    private static SemanticValue creativeDirectComparison(SemanticValue state, Definition machine, boolean controller) {
        if (!controller) return state;
        SemanticValue profiles = SemanticFields.get(state, "profiles");
        if (profiles != null) state = SemanticFields.with(state, "profiles", SemanticFields.without(profiles, machine.profiles.configuration().profileIds.toArray(new String[0])));
        for (String key : machine.profiles.configuration().commonFields) state = SemanticFields.without(state, key);
        for (String key : club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaState.MACHINE_FLAGS.keySet()) state = SemanticFields.without(state, key);
        return state;
    }
    public static boolean sameCreativeDirectRemainder(SemanticValue left, SemanticValue right, String profile) {
        SemanticValue leftProfiles = SemanticFields.get(left, "profiles"), rightProfiles = SemanticFields.get(right, "profiles");
        return leftProfiles != null && rightProfiles != null
            && SemanticFields.without(left, "profiles").equals(SemanticFields.without(right, "profiles"))
            && SemanticFields.without(leftProfiles, profile).equals(SemanticFields.without(rightProfiles, profile));
    }
    private static void preflightProfiles(Definition definition, SemanticValue state, Object meta) throws IOException {
        definition.profiles.preflight(definition, state, meta);
    }

    /** 只持有本次原生load缺席目标的真实资源回证；不投影Actual，不恢复运行态。 */
    private SemanticValue retainedResources(TileEntity tile, SemanticValue target) throws IOException {
        try { if (tile == null || tile.getClass().getMethod("getMetaTileEntity").invoke(tile) == null) return null; }
        catch (ReflectiveOperationException failure) { throw new IOException("GT配置前资源身份读取失败", cause(failure)); }
        SemanticValue resources = GregTechMetaContent.readResources(tile, machines, names);
        SemanticValue wanted = SemanticFields.get(target, "resources");
        if (resources == null) return SemanticValue.properties();
        Map<String, SemanticValue> held = new java.util.TreeMap<>(resources.propertyValues());
        if (wanted != null && wanted.type == SemanticValue.Type.PROPERTIES) held.keySet().removeAll(wanted.propertyValues().keySet());
        return SemanticFields.value(held);
    }
    private void verifyRetainedResources(TileEntity tile, SemanticValue target, SemanticValue held) throws IOException {
        if (held != null && !held.equals(retainedResources(tile, target))) throw new IOException("GT未声明资源目标的真实存量在原生load后变化");
    }
    private static final class ChestToken {
        final ForgeGregTechMachines owner; final Definition definition; final TileEntity tile; final SemanticValue state; final int metadata;
        final SemanticValue retained;
        ChestToken(ForgeGregTechMachines owner, Definition definition, TileEntity tile, SemanticValue state, int metadata) throws IOException { this.owner=owner;this.definition=definition;this.tile=tile;this.state=state;this.metadata=metadata;this.retained=owner.retainedResources(tile,state); }
    }
    private void afterChest(TileEntity tile, SemanticValue state, int metadata, ChestToken token) throws IOException {
        if (token.owner!=this || token.tile!=tile || token.metadata!=metadata || !token.state.equals(state)) throw new IOException("数字箱token不属于本次正式目标");
        try {
            if (!token.definition.matches(tile) || tile.getWorldObj()==null || tile.getWorldObj().getTileEntity(tile.xCoord,tile.yCoord,tile.zCoord)!=tile) throw new IOException("数字箱原生读取后主体变化");
            Object meta=tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
            token.definition.digitalChest.write(meta,state,false);
            verifyRetainedResources(tile,state,token.retained);
            tile.markDirty();tile.getWorldObj().markBlockForUpdate(tile.xCoord,tile.yCoord,tile.zCoord);
        } catch (ReflectiveOperationException failure) { throw new IOException("数字箱原生读取后恢复失败",cause(failure)); }
    }
    private static final class DigitalToken {
        final ForgeGregTechMachines owner; final Definition definition; final TileEntity tile; final SemanticValue state; final int metadata;
        final SemanticValue retained;
        DigitalToken(ForgeGregTechMachines owner, Definition definition, TileEntity tile, SemanticValue state, int metadata) throws IOException {
            this.owner = owner; this.definition = definition; this.tile = tile; this.state = state; this.metadata = metadata;this.retained=owner.retainedResources(tile,state);
        }
    }
    private void afterDigital(TileEntity tile, SemanticValue state, int metadata, DigitalToken token) throws IOException {
        if (token.owner != this || token.tile != tile || token.metadata != metadata || !token.state.equals(state))
            throw new IOException("数字罐恢复token不属于本次目标与主体");
        try {
            if (!token.definition.matches(tile) || tile.getWorldObj() == null
                || tile.getWorldObj().getTileEntity(tile.xCoord, tile.yCoord, tile.zCoord) != tile) throw new IOException("数字罐恢复后身份或世界引用不符");
            Object meta = tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
            token.definition.fluidTank.afterLoad(token.definition, meta, state);
            GregTechDigitalTankBinding.verify(token.definition, meta, state);
            verifyRetainedResources(tile,state,token.retained);
            tile.markDirty(); tile.getWorldObj().markBlockForUpdate(tile.xCoord, tile.yCoord, tile.zCoord);
        } catch (ReflectiveOperationException failure) { throw new IOException("数字罐原生读取后资源覆盖失败", cause(failure)); }
    }
    /** 固定目标的配置回证；完整恢复显式区分初放与最终主体，token只属于本次宿主步骤。 */
    private static final class ConfigurationToken {
        final ForgeGregTechMachines owner;
        final Definition definition;
        final TileEntity tile;
        final SemanticValue state;
        final int metadata;
        final GregTechResourceOperations resources;
        final Object resourceToken;
        final GregTechConfiguration.Role role;
        final SemanticValue retained;
        final Object previousMeta;
        ConfigurationToken(ForgeGregTechMachines owner, Definition definition, TileEntity tile, SemanticValue state, int metadata) throws IOException {
            this(owner,definition,tile,state,metadata,null,null);
        }
        ConfigurationToken(ForgeGregTechMachines owner, Definition definition, TileEntity tile, SemanticValue state, int metadata, GregTechResourceOperations resources, Object resourceToken) throws IOException {
            this(owner,definition,tile,state,metadata,resources,resourceToken,GregTechConfiguration.Role.EXISTING_LOAD);
        }
        ConfigurationToken(ForgeGregTechMachines owner, Definition definition, TileEntity tile, SemanticValue state, int metadata, GregTechResourceOperations resources, Object resourceToken, GregTechConfiguration.Role role) throws IOException {
            this.owner = owner; this.definition = definition; this.tile = tile; this.state = state; this.metadata = metadata;
            this.resources = resources; this.resourceToken = resourceToken; this.role = java.util.Objects.requireNonNull(role);
            this.retained=owner.retainedResources(tile,state);
            try {
                Object meta = tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
                definition.profiles.preflightReload(definition, state, tile, meta, role);
                // 两族拥有原生全局关系；只持本步骤旧引用，读取成功后由所属模块结束旧生命周期。
                previousMeta=GregTechMagicalAbsorberBinding.supported(definition.prototype())||GregTechMagLevPylonBinding.supported(definition.prototype())
                    ?meta:null;
            } catch (ReflectiveOperationException failure) { throw new IOException("GT原生重载前实例读取失败",cause(failure)); }
        }
        /** 履行本阶段已固定的配置与资源交付意图；世界身份校验由外层先完成。 */
        void applyReloadedConfiguration(EntityPlayer operator) throws IOException, ReflectiveOperationException {
            // 重新从当前TE读取MTE，再应用公开setter和本机重检；不猜测mMachine或任何运行状态。
            Object resourceMeta = tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
            GregTechMagicalAbsorberBinding.afterReload(definition, previousMeta, resourceMeta);
            GregTechMagLevPylonBinding.afterReload(definition, previousMeta, resourceMeta);
            SemanticValue configuration = resources == null ? definition.profiles.configurationState(definition,state,resourceMeta)
                : resources.configurationState(resourceMeta,state);
            // 初放阶段只应用当前可独立成立的配置；完整关系目标仍由原token持有，最终阶段沿原生坐标入口建立。
            int legacyPhase = role == GregTechConfiguration.Role.RESTORE_PLACEMENT ? 0
                : role == GregTechConfiguration.Role.RESTORE_FINAL ? 1 : -1;
            configuration = GregTechCraftingInputBinding.restorationState(definition, configuration, legacyPhase);
            configuration = GregTechEnergyContent.restorationState(definition, configuration, legacyPhase);
            configuration = GregTechTargetEndpointBinding.restorationState(definition, configuration, legacyPhase);
            owner.configure(tile, configuration, definition, operator);
            // 创造初放主体还会被宿主替换；真实产物只恢复到最终主体，避免下一阶段销毁初放cache。
            if (resources != null && role != GregTechConfiguration.Role.RESTORE_PLACEMENT)
                resources.finishRestore(tile,state,definition,resourceToken);
        }
        /** 每个所属回证点重新读取当前MTE，保持原生回调之间的生命周期边界。 */
        void verifyReloadedState() throws IOException, ReflectiveOperationException {
            if(GregTechHatchBindings.mufflerPrototype(definition.prototype())){
                Object current=tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
                GregTechHatchBindings.mufflerNativeAvailable(definition,current);
                SemanticValue expectedCovers=SemanticFields.get(state,"covers");
                if(expectedCovers!=null&&!expectedCovers.equals(GregTechCoverContent.observe(tile,definition.covers)))throw new IOException("Muffler原load后完整附件读回不符");
            }
            if(definition.longDistanceFacts!=null){
                GregTechLongDistanceBinding.verifyRestored(definition,tile.getClass().getMethod("getMetaTileEntity").invoke(tile),state,false);
                SemanticValue expectedCovers=SemanticFields.get(state,"covers");
                if(expectedCovers!=null&&!expectedCovers.equals(GregTechCoverContent.observe(tile,definition.covers)))throw new IOException("长距端点原load后附件完整读回不符");
            }
            if(GregTechHatchBindings.inputPrototype(definition.prototype())) {
                Object current=tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
                if(definition.multiInput!=null)definition.multiInput.verifyRestored(current,state);
                else definition.fluidTank.verifyRestored(definition,current,state);
                SemanticValue expectedCovers=SemanticFields.get(state,"covers");
                if(expectedCovers!=null&&!expectedCovers.equals(GregTechCoverContent.observe(tile,definition.covers)))throw new IOException("输入仓原load后盖板读回不符");
            }
            if (definition.profiles.singleTank() != null) {
                Object current = tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
                definition.fluidTank.verifyRestored(definition,current,state);
            }
            definition.profiles.verifyReload(definition, state, tile,
                tile.getClass().getMethod("getMetaTileEntity").invoke(tile), role);
            if (definition.energyStore != null) {
                // 背景及盖板属于独立owner；新MTE能源读回不能替代它们的完整恢复确认。
                SemanticValue expectedCovers = SemanticFields.get(state,"covers");
                if (expectedCovers != null && !expectedCovers.equals(GregTechCoverContent.observe(tile,definition.covers)))
                    throw new IOException("能源仓原生加载后盖板完整读回不符");
            }
            owner.verifyRetainedResources(tile,state,retained);
        }
    }

    private static boolean ordinaryLocalConfiguration(Definition definition) {
        Object prototype=definition.prototype();
        return definition.basicFluid != null || definition.profiles.supportsProfileConfiguration(definition) || definition.energyStore != null && definition.energyStore.localConfiguration() || GregTechHatchBindings.inputPrototype(prototype) || GregTechHatchBindings.mufflerPrototype(prototype);
    }
    private static boolean restoreConfiguration(Definition definition) {
        return ordinaryLocalConfiguration(definition) || !definition.pipe && definition.profiles.machineConfiguration().available();
    }
    @Override public Object prepareConfiguration(TileEntity tile, SemanticValue state, int metadata) throws IOException { return prepareConfiguration(tile, state, metadata, null); }
    @Override public Object prepareConfiguration(TileEntity tile, SemanticValue state, int metadata, java.util.UUID actor) throws IOException {
        Object delegate = prepareNativeConfiguration(tile, state, metadata, actor);
        return GregTechCoverContent.prepareNativeReload(this, tile, state, metadata, covers, delegate);
    }
    private Object prepareNativeConfiguration(TileEntity tile, SemanticValue state, int metadata, java.util.UUID actor) throws IOException {
        EntityPlayer operator = configurationActor(tile == null ? null : tile.getWorldObj(), actor);
        Definition desired = definition(state);
        // 预检消费同一固定profile归一视图；token继续持原始请求，供afterConfiguration核对身份。
        GregTechCoverContent.preflightDerivedConfiguration(tile, state, desired.covers);
        if (ordinaryLocalConfiguration(desired)) {
            return prepareExistingLocalConfiguration(tile, state, metadata, operator, desired);
        }
        desired.profiles.preflightActor(desired,state,null,operator);
        if (desired.digitalChest != null) {
            if (metadata!=desired.baseType) throw new ForgeBlockContent.HostEncodingGap("数字箱创造配置metadata不符");
            try {
                if (!desired.matches(tile)) throw new ForgeBlockContent.HostEncodingGap("数字箱原位恢复必须保持同一原型");
                desired.digitalChest.validateExistingLayout(tile.getClass().getMethod("getMetaTileEntity").invoke(tile),state);
            } catch (ReflectiveOperationException failure) { throw new IOException("数字箱创造配置只读检查失败",cause(failure)); }
            return new ChestToken(this,desired,tile,state,metadata);
        }
        if (GregTechDigitalTankBinding.supported(desired.prototype())) {
            if (metadata != desired.baseType) throw new ForgeBlockContent.HostEncodingGap("数字罐创造配置metadata不符");
            desired.profiles.preflight(desired, state, null);
            GregTechDigitalTankBinding.restorable(state);
            return new DigitalToken(this, desired, tile, state, metadata);
        }
        GregTechCoverContent.RestoreToken pipe = GregTechCoverContent.prepareRestore(this, tile, desired.prototype(), state, metadata, covers);
        if (pipe != null) return pipe;
        if (!GregTechAlignmentBinding.supported(desired.prototype())) {
            if (desired.pipe || !desired.profiles.machineConfiguration().available()) return null;
            if (metadata != desired.baseType) throw new ForgeBlockContent.HostEncodingGap("共同配置载体metadata不符");
            try {
                Object meta = tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
                // 宿主先准备fresh，再由原load绑定mID/MTE；新载体不能要求预先匹配目标。
                if (meta != null) {
                    if (!desired.matches(tile)) throw new ForgeBlockContent.HostEncodingGap("共同配置原位覆写须保持固定原型");
                    if (desired.energyStore != null && desired.energyStore.basic()) {
                        desired.energyStore.raw(tile);
                        if (desired.energyStore.steamPowered()) desired.energyStore.rawSteam(tile);
                    }
                }
                preflightProfiles(desired, state, meta);
                return new ConfigurationToken(this, desired, tile, state, metadata);
            } catch (ReflectiveOperationException failure) { throw new IOException("GT共同配置载体资格读取失败", cause(failure)); }
        }
        try {
            // 新建载体允许尚未绑定MTE；既有同类控制器核真实现场姿态limits。
            Object meta = tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
            preflightProfiles(desired, state, GregTechAlignmentBinding.supported(meta) ? meta : null);
            return new ConfigurationToken(this, desired, tile, state, metadata);
        } catch (ReflectiveOperationException error) { throw new IOException("GT创造配置前置身份读取失败", cause(error)); }
    }

    /** 原位配置先投影现场可保持的资源，再准备既有载体的重载回证。 */
    private ConfigurationToken prepareExistingLocalConfiguration(TileEntity tile, SemanticValue state, int metadata,
        EntityPlayer operator, Definition desired) throws IOException {
        if (metadata != desired.baseType) throw new ForgeBlockContent.HostEncodingGap("本地配置族创造配置metadata不符");
        try {
            Object meta = tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
            GregTechResourceOperations resources = desired.profiles.resourceOperations(desired);
            if (meta == null && resources == null && desired.profiles.permitsEmptyCarrier(desired)) {
                // 原生load尚未绑定MTE；配置模块只核目标，load后对新的当前MTE走正常setter。
                desired.profiles.preflight(desired, state, null);
                desired.profiles.preflightActor(desired, state, null, operator);
                return new ConfigurationToken(this, desired, tile, state, metadata);
            }
            if (!desired.matches(tile)) throw new ForgeBlockContent.HostEncodingGap("本地配置族原位配置必须保持原型身份");
            SemanticValue configuration = resources != null ? resources.configurationState(meta, state)
                : desired.profiles.configurationState(desired, state, meta);
            desired.profiles.preflight(desired, configuration, meta);
            // 既有载体沿当前配置判定正常操作，不能以新机缺省替代现场的可保持值。
            desired.profiles.preflightActor(desired, configuration, meta, operator);
            if (resources != null) {
                resources.preflightRewrite(meta, configuration);
                // false保留既有载体语义；资源回证先于ConfigurationToken内的重载检查准备。
                return new ConfigurationToken(this, desired, tile, state, metadata, resources,
                    resources.prepareRestore(meta, state, false));
            }
            if (GregTechHatchBindings.inputPrototype(desired.prototype())) {
                if (GregTechMultiInputBinding.supported(desired.prototype())) {
                    if (desired.multiInput == null) throw new ForgeBlockContent.HostEncodingGap("MultiInput创造恢复缺少固定Store");
                    desired.multiInput.require(state);
                    desired.multiInput.read(meta);
                } else {
                    if (desired.fluidTank == null) throw new ForgeBlockContent.HostEncodingGap("输入仓创造恢复缺少固定Tank");
                    desired.fluidTank.require(state);
                    desired.fluidTank.stored(meta);
                }
            }
            if (GregTechHatchBindings.mufflerPrototype(desired.prototype())) GregTechHatchBindings.mufflerNativeAvailable(desired, meta);
            if (desired.energyStore != null) {
                desired.energyStore.raw(tile);
                if (desired.energyStore.steamPowered()) desired.energyStore.rawSteam(tile);
            }
        } catch (ReflectiveOperationException failure) {
            throw new IOException("本地配置族创造配置只读资格检查失败", cause(failure));
        }
        return new ConfigurationToken(this, desired, tile, state, metadata);
    }

    @Override public void afterConfiguration(TileEntity tile, SemanticValue state, int metadata, Object token) throws IOException { afterConfiguration(tile, state, metadata, token, null); }
    @Override public void afterConfiguration(TileEntity tile, SemanticValue state, int metadata, Object token, java.util.UUID actor) throws IOException {
        Object delegate = GregTechCoverContent.afterConfigurationReload(this, tile, state, metadata, covers, token);
        verifyReloadedConfiguration(tile, state, metadata, delegate, actor, false);
    }
    private void verifyReloadedConfiguration(TileEntity tile, SemanticValue state, int metadata, Object token,
        java.util.UUID actor, boolean restoring) throws IOException {
        if (token == null) return;
        EntityPlayer operator = configurationActor(tile == null ? null : tile.getWorldObj(), actor);
        if (token instanceof ChestToken) { afterChest(tile,state,metadata,(ChestToken)token);return; }
        if (token instanceof DigitalToken) { afterDigital(tile, state, metadata, (DigitalToken) token); return; }
        if (token instanceof GregTechCoverContent.RestoreToken) {
            Definition desired = definition(state);
            try { if (!desired.matches(tile)) throw new IOException("管道原生读取后的固定定义不符"); }
            catch (ReflectiveOperationException failure) { throw new IOException("管道读取后身份ABI失败", cause(failure)); }
            GregTechCoverContent.afterRestore(this, tile, desired.prototype(), state, metadata, covers, (GregTechCoverContent.RestoreToken) token);
            return;
        }
        if (!(token instanceof ConfigurationToken)) throw new IOException("GT创造配置token类型不符");
        ConfigurationToken prepared = (ConfigurationToken) token;
        if (prepared.owner != this || prepared.tile != tile || prepared.metadata != metadata || !prepared.state.equals(state))
            throw new IOException("GT创造配置目标或载体已变化");
        if (restoring == (prepared.role == GregTechConfiguration.Role.EXISTING_LOAD))
            throw new IOException("GT配置token的原位或完整恢复角色不符");
        try {
            if (!prepared.definition.matches(tile) || tile.getWorldObj() == null
                || tile.getWorldObj().getTileEntity(tile.xCoord, tile.yCoord, tile.zCoord) != tile)
                throw new IOException("GT原生读取后的控制器或世界引用不符");
            prepared.applyReloadedConfiguration(operator);
            prepared.verifyReloadedState();
            Object meta = tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
            if (GregTechAlignmentBinding.supported(prepared.definition.prototype()) && !ordinaryLocalConfiguration(prepared.definition))
                meta.getClass().getMethod("onMachineBlockUpdate").invoke(meta);
            tile.getWorldObj().markBlockForUpdate(tile.xCoord, tile.yCoord, tile.zCoord);
        } catch (ReflectiveOperationException error) { throw new IOException("GT原生读取后配置刷新失败", cause(error)); }
    }

    @Override public String problem(SemanticValue state) { return problemState(state); }
    @Override public club.heiqi.qz_architect.core.construction.ConstructionData.Capability construction(club.heiqi.qz_architect.core.construction.ConstructionData.Capability delegate, ForgeBlockContent content) {
        club.heiqi.qz_architect.core.construction.ConstructionCapability machine = new club.heiqi.qz_architect.gtnh.forge.construction.ForgeGregTechConstruction((club.heiqi.qz_architect.core.construction.ConstructionCapability) delegate, content);
        club.heiqi.qz_architect.core.construction.ConstructionCapability attachments = new club.heiqi.qz_architect.gtnh.forge.construction.GregTechCoverConstruction(machine, content, covers);
        club.heiqi.qz_architect.core.construction.ConstructionCapability configured = new club.heiqi.qz_architect.gtnh.forge.construction.GregTechMetaConfigurationConstruction(attachments, content, ForgeGregTechMachines::preflightProfiles);
        return new club.heiqi.qz_architect.gtnh.forge.construction.GregTechResourceConstruction(configured,content);
    }
    @Override public club.heiqi.qz_architect.core.construction.ConstructionCapability.Outcome install(net.minecraft.world.WorldServer world, int[] p, club.heiqi.qz_architect.core.construction.ConstructionCapability.Action action, ForgeBlockContent content, java.util.UUID actor, java.util.function.BooleanSupplier live) throws IOException {
        club.heiqi.qz_architect.core.construction.ConstructionCapability.Outcome resource=club.heiqi.qz_architect.gtnh.forge.construction.GregTechResourceConstruction.executeLocal(world,p,action,content,actor,live);
        if(resource!=null)return resource;
        club.heiqi.qz_architect.core.construction.ConstructionCapability.Outcome local = club.heiqi.qz_architect.gtnh.forge.construction.GregTechMetaConfigurationConstruction.executeLocal(world, p, action, content, actor, live, ForgeGregTechMachines::preflightProfiles);
        return local == null ? club.heiqi.qz_architect.gtnh.forge.construction.ForgeGregTechConstruction.execute(world, p, action, content, actor, live) : local;
    }
    @Override public boolean ownerMatches(net.minecraft.world.WorldServer world, int[] p, club.heiqi.qz_architect.core.construction.ConstructionData.Target target, ForgeBlockContent content, java.util.UUID actor) throws IOException { return club.heiqi.qz_architect.gtnh.forge.construction.ForgeGregTechConstruction.ownerMatches(world, p, target, content, actor); }
    @Override
    public void describeSite(Interpretation subject, SiteInspection.Description details) {
        if (!subject.problem.isEmpty()) details.unknown(subject.problem);
        SemanticValue state = subject.state;
        String machine = SemanticFields.text(state, "machine");
        if (machine != null) {
            details.identity(machine);
        }
        // 基础机器以主面定位；独立的 facing 是输出面。两者都已随实例姿态变换。
        if (GregTechContracts.BASIC_MACHINE.equals(subject.identity)) {
            details.field("facing", SemanticFields.text(state, "main_facing"));
            details.field("output", SemanticFields.text(state, "facing"));
        }

        SemanticValue pose = GregTechMetaProfiles.values(state, GregTechAlignmentProfile.ID);
        if (pose == null) {
            pose = GregTechMetaProfiles.values(state, GregTechBaseFacingProfile.ID);
        }
        if (pose != null) {
            details.field("facing", SemanticFields.text(pose, "forward"));
            details.field("up", SemanticFields.text(pose, "up"));
            SemanticValue mirrored = SemanticFields.get(pose, "mirrored");
            if (mirrored != null && mirrored.type == SemanticValue.Type.BOOLEAN) {
                details.field("mirrored", Boolean.toString(mirrored.bits() != 0));
            }
        }

        describeSides(state, "connections", details);
        describeSides(state, "input_disabled", details);
        SemanticValue flags = SemanticFields.get(state, "connection_flags");
        if (flags != null && flags.type == SemanticValue.Type.INT) {
            details.field("connection_flags", Long.toString(flags.bits()));
        }

        SemanticValue attachments = SemanticFields.get(state, "covers");
        if (attachments != null) {
            for (String side : GregTechMetaState.SIDES) {
                SemanticValue cover = SemanticFields.get(attachments, side);
                if (cover != null) {
                    details.field("cover." + side, coverIdentity(cover));
                }
            }
        }
    }

    private static void describeSides(SemanticValue state, String key, SiteInspection.Description details) {
        SemanticValue sides = SemanticFields.get(state, key);
        if (sides == null) {
            return;
        }
        if (sides.type != SemanticValue.Type.LIST) {
            details.unknown("GT 侧面集合格式无效：" + key);
            return;
        }
        // 缺省集合不参与比较，显式空集合则表示没有选中任何侧面。
        List<String> names = new ArrayList<>();
        for (SemanticValue side : sides.list()) {
            if (side.type != SemanticValue.Type.TEXT || !GregTechMetaState.SIDES.contains(side.text())
                || names.contains(side.text())) {
                details.unknown("GT 侧面集合含未知或重复方向：" + key);
                return;
            }
            names.add(side.text());
        }
        details.field(key, names.isEmpty() ? "none" : String.join(",", names));
    }

    private static String coverIdentity(SemanticValue cover) {
        SemanticValue item = SemanticFields.get(cover, "item");
        String identity = SemanticFields.text(item, "identity");
        SemanticValue damage = SemanticFields.get(item, "damage");
        if (identity != null && damage != null && damage.type == SemanticValue.Type.INT) {
            return identity + "#" + damage.bits();
        }
        return SemanticFields.text(cover, "profile");
    }

    @Override public Interpretation observe(ForgeBlockContent content, String host, int metadata, TileEntity tile, Interpretation target) throws IOException {
        SemanticValue machine = observeBound(tile);
        if (machine == null) return null;
        Definition bound = machines.get(SemanticFields.text(machine, "machine"));
        String contract = bound.family.equals("basic") ? club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts.BASIC_MACHINE
            : bound.pipe ? club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts.META_PIPE : club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts.META_TILE;
        // 先解释真实actual并保留错误与材料；target接管产生的稀疏图只用于比较，不能再interpret。
        Interpretation actual = content.semantics().interpret(new club.heiqi.qz_architect.core.content.ContentRecord(new club.heiqi.qz_architect.core.content.RecordRef(club.heiqi.qz_architect.core.content.ContentRecord.ENTRY, 0), contract, machine), club.heiqi.qz_architect.core.space.SpatialTransform.identity(1, 1, 1));
        if (target == null || !club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaSemantics.supports(target.identity)) return actual;
        String conflict = club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCoverState.retainedOutputProblem(target.state, actual.state);
        if (conflict.isEmpty() && SemanticFields.get(target.state, "covers") == null
            && SemanticFields.text(target.state, "machine") != null
            && SemanticFields.text(target.state, "machine").equals(SemanticFields.text(actual.state, "machine")))
            conflict = GregTechCoverContent.retainedFrontProblem(bound, actual.state, target.state);
        SemanticValue compared = GregTechMetaContent.observation(actual.state, target.state, bound.profiles);
        return new Interpretation(actual.identity, compared, actual.tileEntity, actual.materials, actual.returned, actual.role,
            actual.hasCompanion ? new int[] {actual.companionX, actual.companionY, actual.companionZ} : null, actual.dependent,
            actual.problem.isEmpty() ? conflict : actual.problem, actual.localState, actual.localBasis(), actual.components, actual.relations, actual.semanticComplete);
    }
    /** 不以用户配置完整性判断物品是否存在，来源关系gap不能允许删除已消费成品。 */
    private String nativeResourceContents(TileEntity tile) throws IOException { return nativeResourceContents(tile, true, null); }
    private String nativeResourceContents(TileEntity tile, boolean checkEnergy, ForgeBlockContent.RestoreContext replacement) throws IOException {
        if (tile == null) return "";
        String canonical = GregTechCapture.basicMachineName(tile);
        if (canonical == null) return "";
        NBTTagCompound source = new NBTTagCompound(); tile.writeToNBT(source);
        String name = names.resolve(canonical, source); Definition definition = machines.get(name);
        if (definition == null) throw new ForgeBlockContent.HostEncodingGap("GT资源保护无法确认现场命名原型");
        return nativeResourceContents(tile, checkEnergy, replacement, source, definition);
    }
    private String nativeResourceContents(TileEntity tile, boolean checkEnergy, ForgeBlockContent.RestoreContext replacement,
        NBTTagCompound source, Definition definition) throws IOException {
        // 升级等量不是整机无损证明：没有Store只代表尚未承担迁移，未知能源非零也须保留。
        // 原生缺根按零；错误类型明确拒绝，避免getLong把不受支持的根资料当成零。
        for (String root : new String[] {"mStoredEnergy", "mStoredSteam"})
            if (source.hasKey(root) && !source.hasKey(root, 4)) throw new ForgeBlockContent.HostEncodingGap("GT移除前原始能源根不是LONG：" + root);
        // 此保护不受已承担能源的复扫开关影响，EU与蒸汽分别按所属能力判断。
        if ((definition.energyStore == null || !definition.energyStore.preservesRawEnergy())
            && source.getLong("mStoredEnergy") != 0) return "stored_energy";
        if ((definition.energyStore == null || !definition.energyStore.preservesRawSteam())
            && source.getLong("mStoredSteam") != 0) return "stored_steam";
        if (checkEnergy && definition.energyStore != null && definition.energyStore.preservesRawEnergy()) {
            long eu = definition.energyStore.raw(tile);
            long steam = definition.energyStore.steamPowered() ? definition.energyStore.rawSteam(tile) : 0;
            // 未提供原样迁移raw余额的回执；部分原机携能掉落也会裁剪overcap，保留原机。
            if (eu != 0) return "stored_energy";
            if (steam != 0) return "stored_steam";
        }
        // 812的实际余额属于唯一stored_energy；源载体固有事实不受二次checkEnergy开关豁免。
        if (definition.id == 812) GregTechPowerSubstationBinding.requireCarrierBalance(definition, tile);
        GregTechResourceCarrierChecks.require(definition, tile);
        return definition.profiles.nativeResourceContents(definition, source, replacement);
    }
    @Override public long maximumRestoreWorkspaceBytes() { return GregTechCoverContent.REPLACEMENT_WORKSPACE_BYTES; }
    @Override public void checkRemoval(ForgeBlockContent.RestoreContext context) throws IOException {
        if (context.previous == null) return;
        NBTTagCompound source = new NBTTagCompound(); context.previous.writeToNBT(source);
        String canonical = GregTechCapture.basicMachineName(context.previous);
        if (canonical == null) throw new ForgeBlockContent.HostEncodingGap("GT移除前无法确认旧载体命名身份");
        String name = names.resolve(canonical, source);
        String contract = contractBound(name);
        ForgeGregTechMachines previous = from(context.content, contract);
        Definition definition = previous.machines.get(name);
        if (definition == null) throw new ForgeBlockContent.HostEncodingGap("GT移除前无法固定旧载体所属型号");
        // 原生物理方块共用一个注册名，移除职责必须按旧主体合同选择，目标合同独立分派。
        previous.checkRemoval(context, source, definition);
    }
    private void checkRemoval(ForgeBlockContent.RestoreContext context, NBTTagCompound source, Definition previousDefinition) throws IOException {
        // 待产物不进入蓝图或配置门禁；只有实际移除旧载体时按根存在保留原资料，不解释运行payload。
        previousDefinition.profiles.preflightCarrierRemoval(previousDefinition, context.previous);
        if (previousDefinition.publication.transformerFailure != null) throw previousDefinition.publication.transformerFailure;
        GregTechTransformerLifecycle transformer = previousDefinition.publication.transformer;
        if (transformer != null) transformer.preflightRemoval(context.previous, previousDefinition.baseType);
        for (Object key : source.func_150296_c()) {
            String root = (String) key;
            if (!root.equals("mOutputItemsLength") && !root.equals("mOutputFluidsLength")
                && (root.startsWith("mOutputItem") || root.startsWith("mOutputFluid"))
                && !GregTechDigitalTankBinding.configurationRoot(previousDefinition, source, root))
                throw new ForgeBlockContent.HostEncodingGap("GT完整替换保留现场待产物原资料，尚无迁移/返还能力：" + root);
        }
        String retained = nativeResourceContents(context.previous, true, context, source, previousDefinition);
        Definition target = targetDefinition(context);
        if (target == previousDefinition) GregTechCoverContent.preflightRetainedFrontOnReplacement(context.previous, target, context.target.state);
        // 两阶段恢复会再次替换已带目标能源的主体；只允许同固定原型、正式声明且严格等量的守恒替换。
        if ((retained.equals("stored_energy") || retained.equals("stored_steam")) && sameRestoreEnergy(context))
            retained = nativeResourceContents(context.previous, false, context, source, previousDefinition); // 其它所属资源与待产物继续独立把关。
        String preservedInventory = checkReplacementInventory(context, previousDefinition, target);
        if (!retained.isEmpty() && !retained.equals(preservedInventory))
            throw new ForgeBlockContent.HostEncodingGap("GT完整替换保留所属成品资源，尚无迁移/返还能力：" + retained);
        GregTechCoverContent.checkReplacementRemoval(this, context, covers);
    }
    /** 零数量模板和占槽同样属于现场，整格更换必须证明新主体持有完整相同布局。 */
    private static String checkReplacementInventory(ForgeBlockContent.RestoreContext context, Definition previous, Definition target) throws IOException {
        if (previous.digitalChest == null && previous.compressedInput == null) return "";
        Object oldMeta = inventoryCarrier(context.previous, previous);
        boolean chest = previous.digitalChest != null;
        SemanticValue old = chest ? previous.digitalChest.observe(oldMeta) : previous.compressedInput.read(oldMeta);
        if (old.equals(chest ? GregTechDigitalChestProfile.empty() : GregTechCompressedInputProfile.empty())) return "";
        SemanticValue declared = chest ? GregTechDigitalChestProfile.resource(context.target.state)
            : GregTechCompressedInputProfile.resource(context.target.state);
        if (previous != target || !old.equals(declared) || context.replacement == null)
            throw new ForgeBlockContent.HostEncodingGap("GT完整替换必须保留现场库存的全部槽位和物品身份");
        Object nextMeta = inventoryCarrier(context.replacement, target);
        SemanticValue next = chest ? target.digitalChest.observe(nextMeta) : target.compressedInput.read(nextMeta);
        if (!old.equals(next)) throw new ForgeBlockContent.HostEncodingGap("GT完整替换候选的库存布局与现场不符");
        return chest ? GregTechDigitalChestProfile.RESOURCE : GregTechCompressedInputProfile.RESOURCE;
    }
    private static Object inventoryCarrier(TileEntity tile, Definition definition) throws IOException {
        try {
            if (!definition.matches(tile)) throw new ForgeBlockContent.HostEncodingGap("GT完整替换库存载体原型不符");
            return tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
        } catch (ReflectiveOperationException failure) { throw new IOException("GT完整替换库存载体读取失败", cause(failure)); }
    }
    private Definition targetDefinition(ForgeBlockContent.RestoreContext context) throws IOException {
        if (!club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaSemantics.supports(context.target.semanticIdentity)) return null;
        ForgeGregTechMachines target = from(context.content, context.target.semanticIdentity);
        return target.definition(context.target.state);
    }
    private boolean sameRestoreEnergy(ForgeBlockContent.RestoreContext context) throws IOException {
        // 空气或其它所属内容没有GT成品身份，不进入同原型能源回放例外。
        if (SemanticFields.text(context.target.state, "machine") == null) return false;
        Definition target = targetDefinition(context);
        if (target == null || target.energyStore == null || !target.energyStore.preservesRawEnergy() || context.previous == null) return false;
        try { if (!target.matches(context.previous)) return false; }
        catch (ReflectiveOperationException failure) { throw new IOException("等量能源恢复身份读取失败", cause(failure)); }
        boolean steam = target.energyStore.steamPowered();
        SemanticValue amount = GregTechMetaResources.resource(context.target.state, steam ? "stored_steam" : "stored_energy");
        SemanticValue other = GregTechMetaResources.resource(context.target.state, steam ? "stored_energy" : "stored_steam");
        // 主介质须明确声明等量；另一介质沿Store合同允许缺席或LONG零，不替目标补资源。
        if (amount == null || amount.type != SemanticValue.Type.LONG
            || other != null && (other.type != SemanticValue.Type.LONG || other.bits() != 0)) return false;
        target.energyStore.require(context.target.state);
        return (steam ? target.energyStore.rawSteam(context.previous) : target.energyStore.raw(context.previous)) == amount.bits();
    }
    private static GregTechConfiguration.Role restorationRole(int phase) throws IOException {
        if (phase == 0) return GregTechConfiguration.Role.RESTORE_PLACEMENT;
        if (phase == 1) return GregTechConfiguration.Role.RESTORE_FINAL;
        throw new IOException("GT完整恢复阶段不受支持：" + phase);
    }
    private static final class CoverRestoreToken {
        final ForgeBlockContent.RestoreContext context;
        final Boolean powerPass;
        final Object delegate;
        CoverRestoreToken(ForgeBlockContent.RestoreContext context, Boolean powerPass, Object delegate) {
            this.context = context;
            this.powerPass = powerPass;
            this.delegate = delegate;
        }
    }
    @Override public Object beforeRestore(ForgeBlockContent.RestoreContext context) throws IOException {
        Boolean powerPass = GregTechCoverContent.powerPassOperating(context.previous, covers);
        GregTechCoverContent.prepareMetricsReplacement(context, covers);
        Object delegate = prepareRestore(context);
        return powerPass == null ? delegate : new CoverRestoreToken(context, powerPass, delegate);
    }
    private Object prepareRestore(ForgeBlockContent.RestoreContext context) throws IOException {
        EntityPlayer operator = configurationActor(context.world, context.actor);
        Definition machine = definition(context.target.state);
        GregTechCoverContent.preflightPlacement(context.world, context.x, context.y, context.z, context.target.state, machine.covers);
        GregTechConfiguration.Role role = restorationRole(context.phase);
        if (role == GregTechConfiguration.Role.RESTORE_FINAL) {
            if (!machine.pipe) machine.nativeEncoding.require();
            machine.preflightInstalledPower(context.world, context.replacement);
        }
        SemanticValue configuration = GregTechCraftingInputBinding.restorationState(machine, context.target.state, context.phase);
        configuration = GregTechEnergyContent.restorationState(machine, configuration, context.phase);
        configuration = GregTechTargetEndpointBinding.restorationState(machine, configuration, context.phase);
        GregTechTargetEndpointBinding.preflightRestore(machine, context);
        machine.profiles.preflightActor(machine, configuration, null, operator);
        machine.profiles.preflightLocalInventory(machine, configuration, context.world, context.actor);
        if (GregTechStandardControllerType.find(machine.prototype()) == GregTechStandardControllerType.INDUSTRIAL_CHISEL
            && context.replacement instanceof net.minecraft.inventory.IInventory) {
            net.minecraft.inventory.IInventory inventory = (net.minecraft.inventory.IInventory) context.replacement;
            for (int slot = 0; slot < inventory.getSizeInventory(); slot++)
                if (inventory.getStackInSlot(slot) != null)
                    throw new ForgeBlockContent.HostEncodingGap("工业复印机的保留槽不能安装实物");
        }
        if (context.replacement != null && context.replacement == context.previous) throw new ForgeBlockContent.HostEncodingGap("完整恢复的新载体不能复用旧现场");
        machine.profiles.prepareNewCarrier(machine, context.replacement, operator);
        if (machine.publication.transformerFailure != null) throw machine.publication.transformerFailure;
        GregTechTransformerLifecycle transformer = machine.publication.transformer;
        if (transformer != null) transformer.prepareNew(context.replacement, machine.baseType, operator);
        // 私有盖板频道由新载体实际归属决定；候选必须先取得可信操作人的归属。
        if (!machine.pipe) GregTechCoverContent.preflightReplacementCandidate(context.replacement, context.target.state, machine);
        if (context.phase == 1) GregTechCraftingInputBinding.preflightPlacement(machine, context.target.state, context.world, context.x, context.y, context.z, operator);
        if (context.phase == 0) GregTechAirIntakeBinding.preflightPlacement(machine, context.target.state, context.world);
        if (machine.digitalChest != null) {
            if (context.targetMetadata!=machine.baseType || context.replacement==null) throw new ForgeBlockContent.HostEncodingGap("数字箱完整恢复缺少正确新主体");
            try {
                if (!machine.matches(context.replacement)) throw new ForgeBlockContent.HostEncodingGap("数字箱恢复候选原型不符");
                machine.digitalChest.validateLayout(context.replacement.getClass().getMethod("getMetaTileEntity").invoke(context.replacement),context.target.state,false);
            } catch (ReflectiveOperationException failure) { throw new IOException("数字箱恢复候选检查失败",cause(failure)); }
            return new ChestToken(this,machine,context.replacement,context.target.state,context.targetMetadata);
        }
        GregTechResourceOperations resources = machine.profiles.resourceOperations(machine);
        if (resources != null) resources.preflightRestoreNew(context.target.state);
        if (machine.pipe) machine.nativeEncoding.joints.replacement(machine, context);
        if (resources == null && machine.compressedInput==null && !machine.profiles.resourceMaterials(context.target.state).isEmpty()) throw new ForgeBlockContent.HostEncodingGap("GT完整恢复所属成品资源尚无付费供给能力");
        if (GregTechDigitalTankBinding.supported(machine.prototype())) {
            GregTechDigitalTankBinding.restorable(context.target.state);
            if (context.targetMetadata != machine.baseType || context.replacement == null) throw new ForgeBlockContent.HostEncodingGap("数字罐完整恢复缺少正确新主体");
            try {
                if (!machine.matches(context.replacement)) throw new ForgeBlockContent.HostEncodingGap("数字罐恢复候选原型不符");
                Object meta = context.replacement.getClass().getMethod("getMetaTileEntity").invoke(context.replacement);
                GregTechDigitalTankBinding.verify(machine, meta, context.target.state);
            } catch (ReflectiveOperationException failure) { throw new IOException("数字罐恢复候选只读检查失败", cause(failure)); }
            return new DigitalToken(this, machine, context.replacement, context.target.state, context.targetMetadata);
        }
        if (restoreConfiguration(machine)) {
            return prepareReplacementConfiguration(context, machine, configuration, resources, role);
        }
        if (!machine.pipe) return null;
        if (context.targetMetadata != machine.baseType) throw new ForgeBlockContent.HostEncodingGap("管道完整替换目标metadata与固定定义不符");
        GregTechCoverContent.ReplacementToken token = GregTechCoverContent.prepareReplacement(this, context, machine.prototype(), covers);
        if (token != null) try {
            if (!machine.matches(context.replacement)) throw new ForgeBlockContent.HostEncodingGap("管道替换候选的原型注册身份不符");
        } catch (ReflectiveOperationException failure) { throw new IOException("管道替换候选身份ABI失败", cause(failure)); }
        return token;
    }
    /** 替换候选按阶段配置预检；token仍持有完整目标，供原生load后的配置与资源回证。 */
    private ConfigurationToken prepareReplacementConfiguration(ForgeBlockContent.RestoreContext context,
        Definition machine, SemanticValue configuration, GregTechResourceOperations resources,
        GregTechConfiguration.Role role) throws IOException {
        if (context.targetMetadata != machine.baseType || context.replacement == null)
            throw new ForgeBlockContent.HostEncodingGap("本地配置族完整恢复缺少正确新主体");
        try {
            if (!machine.matches(context.replacement)) throw new ForgeBlockContent.HostEncodingGap("本地配置族恢复候选原型不符");
        } catch (ReflectiveOperationException failure) {
            throw new IOException("本地配置族恢复候选原型检查失败", cause(failure));
        }
        machine.profiles.preflight(machine, configuration, null);
        if (machine.longDistanceFacts != null) {
            try {
                GregTechLongDistanceBinding.verifyRestored(machine,
                    context.replacement.getClass().getMethod("getMetaTileEntity").invoke(context.replacement), context.target.state, true);
            } catch (ReflectiveOperationException failure) {
                throw new IOException("长距端点完整恢复候选本地物品读取失败", cause(failure));
            }
        }
        if (machine.compressedInput != null) machine.compressedInput.require(context.target.state);
        if (GregTechHatchBindings.inputPrototype(machine.prototype())) {
            if (machine.multiInput != null) {
                machine.multiInput.require(context.target.state);
            } else {
                if (machine.fluidTank == null) throw new ForgeBlockContent.HostEncodingGap("输入仓完整恢复缺固定Tank");
                machine.fluidTank.require(context.target.state);
            }
        }
        if (resources != null) {
            try {
                Object meta = context.replacement.getClass().getMethod("getMetaTileEntity").invoke(context.replacement);
                // true按新主体准备完整目标资源；先取得资源回证，再构造持有完整目标与阶段角色的token。
                return new ConfigurationToken(this, machine, context.replacement, context.target.state, context.targetMetadata,
                    resources, resources.prepareRestore(meta, context.target.state, true), role);
            } catch (ReflectiveOperationException failure) {
                throw new IOException("GT新机资源恢复准备失败", cause(failure));
            }
        }
        return new ConfigurationToken(this, machine, context.replacement, context.target.state, context.targetMetadata,
            null, null, role);
    }

    @Override public void afterRestore(ForgeBlockContent.RestoreContext context, Object token) throws IOException {
        finishRestore(context, token);
        if (context.phase == 0) GregTechCoverContent.finishIntermediateSolar(context, covers);
        // 快门替换需即时更新旧锁，但此时刚加载的端点可能还不能建图，仍需最终载体预热。
        if (context.phase == 1) definition(context.target.state).scheduleInstalledPower(context.replacement);
    }
    private void finishRestore(ForgeBlockContent.RestoreContext context, Object token) throws IOException {
        Boolean powerPass = null;
        if (token instanceof CoverRestoreToken) {
            CoverRestoreToken guarded = (CoverRestoreToken) token;
            if (guarded.context != context) throw new IOException("PowerPass 恢复上下文已变化");
            powerPass = guarded.powerPass;
            token = guarded.delegate;
        }
        GregTechCoverContent.afterReplacementReload(context, covers, powerPass);
        if (token == null) return;
        if (token instanceof ConfigurationToken) {
            ConfigurationToken prepared=(ConfigurationToken)token;
            GregTechConfiguration.Role expectedRole = restorationRole(context.phase);
            if (prepared.role != expectedRole) throw new IOException("GT完整恢复阶段与配置token角色不符");
            verifyReloadedConfiguration(context.replacement, context.target.state, context.targetMetadata, token, context.actor, true);
            // 完整配置与资源回证后才收尾中间主体；外接或电池后续新充能仍由原资源门禁保留拒绝。
            if(prepared.role==GregTechConfiguration.Role.RESTORE_PLACEMENT&&GregTechAtmosphericReconditionerBinding.supported(prepared.definition.prototype())
                &&prepared.definition.energyStore!=null)prepared.definition.energyStore.finishIntermediateRestore(context.replacement);
            return;
        }
        if (token instanceof ChestToken) { afterChest(context.replacement,context.target.state,context.targetMetadata,(ChestToken)token);return; }
        if (token instanceof DigitalToken) { afterDigital(context.replacement, context.target.state, context.targetMetadata, (DigitalToken) token); return; }
        Definition machine = definition(context.target.state);
        try {
            if (!machine.pipe || context.targetMetadata != machine.baseType || !machine.matches(context.replacement))
                throw new IOException("管道完整替换后的固定定义不符");
        } catch (ReflectiveOperationException failure) { throw new IOException("管道完整替换写后身份ABI失败", cause(failure)); }
        GregTechCoverContent.afterReplacement(this, context, machine.prototype(), covers, token);
    }
    @Override public void writeTag(ForgeBlockContent content, Interpretation value, NBTTagCompound tag, club.heiqi.qz_architect.core.space.SpatialTransform transform, long x, long y, long z) throws IOException {
        if (club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaSemantics.supports(value.identity)) {
            Definition machine = definition(value.state);
            machine.nativeEncoding.require();
            if(machine.compressedInput!=null)machine.compressedInput.requireNewResource(value.state);
            GregTechResourceOperations resources = machine.profiles.resourceOperations(machine);
            if (resources != null) resources.preflightRestoreNew(value.state);
            // 完整替换由本版本Host的RestoreContext钩子裁决；同TE配置token仍单独使用。
            writeState(value.state, tag, machine, false);
        }
    }
    /** 正式目标覆盖声明维度；fresh来自当前TE，实物库存与未声明维度继续保留。 */
    private void writeState(SemanticValue state, NBTTagCompound tag, Definition machine, boolean existing) throws IOException {
        state = machine.profiles.normalize(state);
        tag.setInteger("mID", machine.id);
        writeDirection(tag, state, "facing", "mFacing", true);
        writeDirection(tag, state, "main_facing", "mMainFacing", false);
        for (String[] mapping : new String[][] { { "work_allowed", "mWorks" },
            { "auto_output_items", "mItemTransfer" }, { "auto_output_fluids", "mFluidTransfer" },
            { "input_from_output_side", "mAllowInputFromOutputSide" }, { "filter_disabled", "mDisableFilter" }, { "multi_stack_disabled", "mDisableMultiStack" } })
            if (SemanticFields.get(state, mapping[0]) != null) tag.setBoolean(mapping[1], SemanticFields.flag(state, mapping[0]) ^ mapping[0].equals("work_allowed"));
        if (!GregTechFluidPipeBinding.supported(machine.prototype()) && machine.basicFluid == null && club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources.resource(state, "fluids") != null) remove(tag, "mFluid", "mFluidOut", "mOutputFluid");
        GregTechMetaCodec.write(state, tag, machine, existing);
        GregTechResourceOperations owner = machine.profiles.resourceOperations(machine);
        if (owner != null) owner.writeBuiltinResources(state, tag, existing);
        if(machine.multiInput!=null && club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources.resource(state,"fluids")!=null)machine.multiInput.writeTag(state,tag);
    }

    @Override public void clearProjected(NBTTagCompound tag, Interpretation value) {
        if(!club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaSemantics.supports(value.identity))return;
        // encodeTag在本回调前已把旧properties变成NBT。完整新TE只从正式owner重编码，
        // 不能等beforeRestore再补救已load的owner/历史/active/light/背景/recipe等来源状态。
        // 同TE configure(fresh)不经过此入口，保留现场归属、历史及原controller派生上下文。
        for(Object key:new ArrayList<>(tag.func_150296_c()))tag.removeTag((String)key);
        Definition machine=machines.get(SemanticFields.text(value.state,"machine"));
        if(machine!=null)machine.nativeEncoding.project(tag); // 不可用时由writeTag明确gap，绝不写版本0。
    }


    private static void remove(NBTTagCompound tag, String... keys) { for (String key : keys) tag.removeTag(key); }
    private static void writeDirection(NBTTagCompound tag, SemanticValue state, String key, String target, boolean shortValue) { String value = SemanticFields.text(state, key); String[] sides = { "down", "up", "north", "south", "west", "east" }; for (int i = 0; i < sides.length; i++) if (sides[i].equals(value)) { if (shortValue) tag.setShort(target, (short) i); else tag.setInteger(target, i); return; } }
}
