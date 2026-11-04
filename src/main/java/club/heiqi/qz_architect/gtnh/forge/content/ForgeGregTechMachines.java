package club.heiqi.qz_architect.gtnh.forge.content;

import club.heiqi.qz_architect.platform.forge.content.ForgeInventoryCodec;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;
import club.heiqi.qz_architect.platform.forge.content.ForgeSignText;
import club.heiqi.qz_architect.platform.forge.content.ForgeBeaconEffects;
import club.heiqi.qz_architect.platform.forge.content.ForgePlaceableEntityInput;
import club.heiqi.qz_architect.platform.forge.content.ForgeVehicleInput;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeSourceInput;
import club.heiqi.qz_architect.platform.forge.construction.ForgeChestNames;


import java.io.IOException;
import java.util.ArrayList;
import java.lang.reflect.InvocationTargetException;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMachines;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.instance.MaterialContainer;
import club.heiqi.qz_architect.platform.forge.instance.ForgeStoredItems;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.ModContainer;

/** GT加载完成后通过既有内容注册revision发布；每个内容快照共用同一份不可变构造与成品映射。 */
public final class ForgeGregTechMachines implements ForgeBlockContent.Adapter {
    public static final String HOST = "gregtech:gt.blockmachines";
    private static final String API = "gregtech.api.GregTechAPI", BASIC = "gregtech.api.metatileentity.implementations.MTEBasicMachine";
    private static final ForgeGregTechMachines MISSING = new ForgeGregTechMachines(null, Collections.emptyMap(), null, null);
    private static ForgeGregTechMachines published;
    private static boolean assembling;
    private final Object[] registry;
    private final Map<String, Definition> machines;
    private final GregTechMetaBindings.Catalog bindings;
    private final club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaSemantics boundCapability;
    private volatile BoundCache recent;
    private static final class BoundCache {
        final club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaSemantics capability;
        final ForgeGregTechMachines adapter;
        BoundCache(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaSemantics capability, ForgeGregTechMachines adapter) { this.capability = capability; this.adapter = adapter; }
    }
    private ForgeGregTechMachines(Object[] registry, Map<String, Definition> machines, GregTechMetaBindings.Catalog bindings,
        club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaSemantics capability) {
        this.registry = registry;
        this.machines = Collections.unmodifiableMap(new HashMap<>(machines));
        this.bindings = bindings; this.boundCapability = capability;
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
        Map<String, Definition> values = new HashMap<>();
        for (Map.Entry<String, Definition> entry : machines.entrySet())
            values.put(entry.getKey(), new Definition(entry.getValue(), catalog.compose(entry.getValue().prototype)));
        return new ForgeGregTechMachines(registry, values, catalog, capability);
    }

    public static ForgeGregTechMachines unavailable() { return MISSING; }

    /** FML加载完成是GT构造注册的发布边界；后继替换仍经ForgeBlockContent.register使现有缓存失效。 */
    public static void initialize() {
        synchronized (ForgeBlockContent.class) {
            if (assembling) throw new IllegalStateException("GT配置发布不能递归装配");
            assembling = true;
            try { initializeLocked(); } finally { assembling = false; }
        }
    }

    private static void initializeLocked() {
        ModContainer mod = Loader.instance().getIndexedModList().get("gregtech");
        if (mod == null || !"5.09.54.265".equals(mod.getVersion())) return;
        if (published != null) return;
        club.heiqi.qz_architect.core.content.ContentSemantics.installProviders();

        try {
            GregTechMetaBindings.Catalog catalog = GregTechMetaBindings.catalog(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaSemantics.profilesSnapshot());
            Object[] prototypes = (Object[]) Class.forName(API).getField("METATILEENTITIES").get(null);
            Map<String, Definition> values = new HashMap<>();
            Set<String> names = new HashSet<>(), duplicate = new HashSet<>();
            for (int id = 0; id < prototypes.length; id++) {
                Object prototype = prototypes[id];
                if (prototype == null) continue;
                String name = (String) prototype.getClass().getMethod("getMetaName").invoke(prototype);
                if (name == null || name.isEmpty()) continue;
                if (!names.add(name)) duplicate.add(name);
                ItemStack stack = (ItemStack) prototype.getClass().getMethod("getStackForm", long.class).invoke(prototype, 1L);
                int type = ((Number) prototype.getClass().getMethod("getTileEntityBaseType").invoke(prototype)).intValue();
                if (stack == null || stack.stackSize != 1 || stack.getItemDamage() != id || type < 0 || type > 15
                    || !stack.getItem().getClass().getName().equals("gregtech.common.blocks.ItemMachines")) continue;
                MaterialContainer.Key key = ForgeStoredItems.key(stack);
                if (key == null || ForgeStoredItems.restore(key, 1) == null) continue;
                values.put(name, new Definition(prototypes, id, type, prototype, key, catalog));
            }
            for (String name : duplicate) values.remove(name);
            publish(new ForgeGregTechMachines(prototypes, values, catalog, null), true);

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
        for (String contract : new String[] {club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts.BASIC_MACHINE, club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts.META_TILE, club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts.META_PIPE}) {
            String owner = contract.equals(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts.BASIC_MACHINE) ? "qz:gregtech" : "qz:gregtech-meta";
            if (!owner.equals(ForgeBlockContent.provider(contract))) throw new IllegalStateException("GT配置重发布不能覆盖已接管内容能力：" + contract);
        }
        return previous.compose(catalog, null);
    }
    static void publishReplacement(ForgeGregTechMachines value) { if (value != null) publish(value, false); }
    private static void publish(ForgeGregTechMachines value, boolean first) {
        for (String contract : new String[] {club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts.META_TILE, club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts.META_PIPE})
            ForgeBlockContent.register(contract, "qz:gregtech-meta", first ? null : "qz:gregtech-meta", value);
        ForgeBlockContent.register(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts.BASIC_MACHINE, "qz:gregtech", first ? null : "qz:gregtech", value);
        GregTechMetaContent.publish(value.machines);
        published = value;
    }

    public static boolean inherits(Class<?> type, String name) {
        for (Class<?> current = type; current != null; current = current.getSuperclass())
            if (current.getName().equals(name)) return true;
        return false;
    }

    public Definition definition(SemanticValue state) throws ForgeBlockContent.HostEncodingGap {
        state = club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaState.normalize(state);
        Definition value = machines.get(SemanticFields.text(state, "machine"));
        if (value == null || registry == null || registry[value.id] != value.prototype)
            throw new ForgeBlockContent.HostEncodingGap("当前GT注册表没有唯一且有效的普通机器构造");
        String problem = value.profiles.problem(state);
        if (!problem.isEmpty()) throw new ForgeBlockContent.HostEncodingGap(problem);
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
        }
        catch (IOException invalid) { throw new ForgeBlockContent.HostEncodingGap(invalid.getMessage()); }
        return value;
    }

    public List<Material> materials(Interpretation content) throws IOException {
        Definition value = definition(content.state);
        return Collections.singletonList(new Material(value.item.identity, value.item.damage, 1, value.item.tag()));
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

    public static final class Definition {
        private final Object[] registry;
        public final int id, baseType;
        private final Object prototype;
        private final MaterialContainer.Key item;
        public final String family;
        public final boolean pipe;
        public final int circuitSlot;
        public final GregTechMetaBindings.Snapshot profiles;

        Definition(Object[] registry, int id, int baseType, Object prototype, MaterialContainer.Key item, GregTechMetaBindings.Catalog catalog) throws ReflectiveOperationException {
            this.registry = registry;
            this.id = id;
            this.baseType = baseType;
            this.prototype = prototype;
            this.item = item;
            this.family = GregTechMetaContent.family(prototype);
            this.pipe = inherits(prototype.getClass(), "gregtech.api.metatileentity.MetaPipeEntity");
            this.circuitSlot = prototype instanceof gregtech.api.interfaces.IConfigurationCircuitSupport
                && ((gregtech.api.interfaces.IConfigurationCircuitSupport) prototype).allowSelectCircuit()
                ? ((gregtech.api.interfaces.IConfigurationCircuitSupport) prototype).getCircuitSlot() : -1;
            this.profiles = catalog.compose(prototype);
        }

        private Definition(Definition previous, GregTechMetaBindings.Snapshot profiles) {
            this.registry = previous.registry; this.id = previous.id; this.baseType = previous.baseType;
            this.prototype = previous.prototype; this.item = previous.item; this.family = previous.family;
            this.pipe = previous.pipe; this.circuitSlot = previous.circuitSlot; this.profiles = profiles;
        }

        /** 下游只观察当前Definition绑定原型，避免重读实时全局表。 */
        public Object prototype() { return prototype; }

        public ItemStack stack() throws IOException {
            ItemStack stack = ForgeStoredItems.restore(item, 1);
            if (stack == null || Item.itemRegistry.getObject(item.identity) != stack.getItem())
                throw new ForgeBlockContent.HostEncodingGap("GT成品已失去完整重建能力");
            return stack;
        }

        public boolean matches(TileEntity tile) throws ReflectiveOperationException {
            if (tile == null || !inherits(tile.getClass(), pipe ? "gregtech.api.metatileentity.BaseMetaPipeEntity" : "gregtech.api.metatileentity.BaseMetaTileEntity")) return false;
            Object meta = tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
            return registry[id] == prototype && meta != null && meta.getClass() == prototype.getClass()
                && prototype.getClass().getMethod("getMetaName").invoke(prototype).equals(meta.getClass().getMethod("getMetaName").invoke(meta));
        }

        long resourceCapacity(String key) throws IOException {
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
                    String owner = prototype.getClass().getMethod("connect", ForgeDirection.class).getDeclaringClass().getName();
                    if (!owner.equals("gregtech.api.metatileentity.MetaPipeEntity")
                        && !owner.equals("gregtech.api.metatileentity.implementations.MTEFrame"))
                        return "GT原型的连接回调尚未确认UNKNOWN侧无邻格副作用";
                }
                String defaults = prototype.getClass().getMethod("initDefaultModes", NBTTagCompound.class).getDeclaringClass().getName();
                if (!defaults.equals("gregtech.api.metatileentity.CommonMetaTileEntity")
                    && !defaults.equals("gregtech.api.metatileentity.MetaPipeEntity")
                    && !defaults.equals("gregtech.api.metatileentity.implementations.MTEBasicMachine")
                    && !(defaults.equals("gregtech.api.metatileentity.implementations.MTEHatchInputBus")
                        && profiles.has(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles.INPUT_BUS)))
                    return "GT原型的默认模式回调尚未确认单格施工边界";
                return "";
            } catch (ReflectiveOperationException error) { return "GT原型缺少已声明的放置回调ABI"; }
        }

        public boolean place(ItemStack stack, EntityPlayer player, World world, int[] p) throws ReflectiveOperationException, IOException {
            String problem = placementProblem();
            if (!problem.isEmpty()) throw new ForgeBlockContent.HostEncodingGap(problem);
            if (!(world instanceof net.minecraft.world.WorldServer)) throw new ForgeBlockContent.HostEncodingGap("GT施工需要服务端世界");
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
    }

    /** 原生默认模式就位后，先主朝向再最终输出面，避免setMainFacing连带改动输出面。 */
    public static void configure(TileEntity tile, SemanticValue state) throws ReflectiveOperationException, IOException {
        from(ForgeBlockContent.snapshot()).configureBound(tile, state);
    }

    public String contractBound(String name) {
        Definition definition = machines.get(name);
        if (definition == null) return null;
        return definition.family.equals("basic") ? club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts.BASIC_MACHINE
            : definition.pipe ? club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts.META_PIPE : club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts.META_TILE;
    }
    public SemanticValue captureBound(String name, NBTTagCompound data, int slots) throws IOException { return GregTechMetaContent.capture(machines.get(name), name, data, slots); }
    public void configureBound(TileEntity tile, SemanticValue state) throws ReflectiveOperationException, IOException { configure(tile, state, definition(state)); }
    public SemanticValue observeBound(TileEntity tile) throws IOException { return GregTechMetaContent.observe(tile, machines); }

    private static void configure(TileEntity tile, SemanticValue state, Definition definition) throws ReflectiveOperationException, IOException {
        state = club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaState.normalize(state);
        Object meta = tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
        String main = SemanticFields.text(state, "main_facing");
        if (main != null && !Boolean.TRUE.equals(meta.getClass().getMethod("setMainFacing", ForgeDirection.class).invoke(meta, direction(main))))
            throw new IllegalStateException("GT原生主朝向配置未受理");
        if (SemanticFields.text(state, "facing") != null) tile.getClass().getMethod("setFrontFacing", ForgeDirection.class).invoke(tile, direction(SemanticFields.text(state, "facing")));
        if (SemanticFields.get(state, "work_allowed") != null)
            tile.getClass().getMethod(SemanticFields.flag(state, "work_allowed") ? "enableWorking" : "disableWorking").invoke(tile);
        for (String[] field : new String[][] { { "auto_output_items", "mItemTransfer" }, { "auto_output_fluids", "mFluidTransfer" },
            { "input_from_output_side", "mAllowInputFromOutputSide" }, { "filter_disabled", "mDisableFilter" }, { "multi_stack_disabled", "mDisableMultiStack" } })
            if (SemanticFields.get(state, field[0]) != null) meta.getClass().getField(field[1]).setBoolean(meta, SemanticFields.flag(state, field[0]));
        GregTechMetaContent.configure(tile, state, definition);
        tile.markDirty();
    }

    private static ForgeDirection direction(String direction) {
        return ForgeDirection.valueOf(direction.toUpperCase(java.util.Locale.ROOT));
    }

    public static ForgeGregTechMachines from(ForgeBlockContent content) {
        for (String contract : new String[] {club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts.BASIC_MACHINE, club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts.META_TILE, club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts.META_PIPE}) {
            ForgeBlockContent.Adapter adapter = content.adapter(contract);
            if (adapter instanceof ForgeGregTechMachines) return (ForgeGregTechMachines) adapter;
        }
        return unavailable();
    }
    @Override public club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction.Access inventory(TileEntity tile, Interpretation owner) { return GregTechMetaContent.inventory(tile, owner); }
    @Override public String installationIdentity(String identity) { return HOST; }
    @Override public boolean customInstallation() { return true; }
    @Override public String problem(SemanticValue state) { return problemState(state); }
    @Override public club.heiqi.qz_architect.core.construction.ConstructionData.Capability construction(club.heiqi.qz_architect.core.construction.ConstructionData.Capability delegate, ForgeBlockContent content) { return new club.heiqi.qz_architect.gtnh.forge.construction.ForgeGregTechConstruction((club.heiqi.qz_architect.core.construction.ConstructionCapability) delegate, content); }
    @Override public club.heiqi.qz_architect.core.construction.ConstructionCapability.Outcome install(net.minecraft.world.WorldServer world, int[] p, club.heiqi.qz_architect.core.construction.ConstructionCapability.Action action, ForgeBlockContent content, java.util.UUID actor, java.util.function.BooleanSupplier live) throws IOException { return club.heiqi.qz_architect.gtnh.forge.construction.ForgeGregTechConstruction.execute(world, p, action, content, actor, live); }
    @Override public boolean ownerMatches(net.minecraft.world.WorldServer world, int[] p, club.heiqi.qz_architect.core.construction.ConstructionData.Target target, ForgeBlockContent content, java.util.UUID actor) throws IOException { return club.heiqi.qz_architect.gtnh.forge.construction.ForgeGregTechConstruction.ownerMatches(world, p, target, content, actor); }
    @Override public Interpretation observe(ForgeBlockContent content, String host, int metadata, TileEntity tile, Interpretation target) throws IOException {
        SemanticValue machine = observeBound(tile);
        if (machine == null) return null;
        Definition bound = machines.get(SemanticFields.text(machine, "machine"));
        String contract = bound.family.equals("basic") ? club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts.BASIC_MACHINE
            : bound.pipe ? club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts.META_PIPE : club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts.META_TILE;
        if (target != null && club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaSemantics.supports(target.identity)) machine = GregTechMetaContent.observation(machine, target.state);
        return content.semantics().interpret(new club.heiqi.qz_architect.core.content.ContentRecord(new club.heiqi.qz_architect.core.content.RecordRef(club.heiqi.qz_architect.core.content.ContentRecord.ENTRY, 0), contract, machine), club.heiqi.qz_architect.core.space.SpatialTransform.identity(1, 1, 1));
    }
    @Override public void writeTag(ForgeBlockContent content, Interpretation value, NBTTagCompound tag, club.heiqi.qz_architect.core.space.SpatialTransform transform, long x, long y, long z) throws IOException {
        SemanticValue state = club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaState.normalize(value.state);
        if (club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaSemantics.supports(value.identity)) {
            ForgeGregTechMachines.Definition machine = definition(state);
            tag.setInteger("mID", machine.id);
            writeDirection(tag, state, "facing", "mFacing", true);
            writeDirection(tag, state, "main_facing", "mMainFacing", false);
            for (String[] mapping : new String[][] { { "work_allowed", "mWorks" },
                { "auto_output_items", "mItemTransfer" }, { "auto_output_fluids", "mFluidTransfer" },
                { "input_from_output_side", "mAllowInputFromOutputSide" }, { "filter_disabled", "mDisableFilter" }, { "multi_stack_disabled", "mDisableMultiStack" } })
                if (SemanticFields.get(state, mapping[0]) != null) tag
                    .setBoolean(mapping[1], SemanticFields.flag(state, mapping[0]) ^ mapping[0].equals("work_allowed"));
            GregTechMetaCodec.write(state, tag, machine);
        }
    }
    @Override public void clearProjected(NBTTagCompound tag, Interpretation value) {
        String identity = value.identity;
        if (club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaSemantics.supports(identity)) {
            remove(
                tag,
                "mID",
                "mFacing",
                "mMainFacing",
                "mWorks",
                "mItemTransfer",
                "mFluidTransfer",
                "mAllowInputFromOutputSide",
                "mDisableFilter", "mDisableMultiStack", "mRedstoneSided", "mStrongRedstone", "mColor",
                "mStoredEnergy", "mStoredSteam", "mFluid", "mFluidOut", "mOutputFluid",
                "mConnections", "mDisableInput", "mLastReceivedFrom",
                "Inventory");
            List<String> fluids = new ArrayList<>();
            for (Object key : tag.func_150296_c()) if (tag.hasKey((String) key, 10)) {
                NBTTagCompound fluid = tag.getCompoundTag((String) key);
                if (fluid.hasKey("FluidName", 8) && fluid.hasKey("Amount", 3)) fluids.add((String) key);
            }
            for (String key : fluids) tag.removeTag(key);
        }
    }


    private static void remove(NBTTagCompound tag, String... keys) { for (String key : keys) tag.removeTag(key); }
    private static void writeDirection(NBTTagCompound tag, SemanticValue state, String key, String target, boolean shortValue) { String value = SemanticFields.text(state, key); String[] sides = { "down", "up", "north", "south", "west", "east" }; for (int i = 0; i < sides.length; i++) if (sides[i].equals(value)) { if (shortValue) tag.setShort(target, (short) i); else tag.setInteger(target, i); return; } }
}
