package club.heiqi.qz_architect.gtnh.forge.content.enderio.channel;

import static club.heiqi.qz_architect.gtnh.content.enderio.channel.TransceiverSemantics.IDENTITY;
import static club.heiqi.qz_architect.gtnh.content.enderio.channel.TransceiverSemantics.PROVIDER;

import java.io.IOException;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.LinkedList;
import java.util.UUID;

import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Target;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.ContentSemantics;
import club.heiqi.qz_architect.core.content.RecordRef;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.instance.InstanceFacts;
import club.heiqi.qz_architect.core.space.SpatialTransform;
import club.heiqi.qz_architect.gtnh.content.enderio.channel.ChannelLinks;
import club.heiqi.qz_architect.gtnh.content.enderio.channel.TransceiverFilter;
import club.heiqi.qz_architect.gtnh.content.enderio.channel.TransceiverSemantics;
import club.heiqi.qz_architect.gtnh.content.enderio.machine.MachineControls;
import club.heiqi.qz_architect.gtnh.forge.content.enderio.machine.MachineControlCodec;
import club.heiqi.qz_architect.platform.forge.ForgeCaptureSource;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.RestoreContext;
import club.heiqi.qz_architect.platform.forge.content.ForgeSourceInput;
import club.heiqi.qz_architect.platform.forge.content.VanillaCaptureAdapter;
import crazypants.enderio.conduit.item.filter.ItemFilter;
import crazypants.enderio.config.Config;
import crazypants.enderio.machine.transceiver.BlockTransceiver;
import crazypants.enderio.machine.transceiver.ChannelType;
import crazypants.enderio.machine.transceiver.ServerChannelRegister;
import crazypants.enderio.machine.transceiver.TileTransceiver;
import crazypants.enderio.rail.EnderRailController;

/** 同一份原生能力固定来源、捕获和安装。原生地址只存在于调查与服务器执行期间。 */
public final class TransceiverContent implements ForgeBlockContent.Adapter, ForgeSourceInput.SourceAdapter,
    ForgeCaptureSource.BlockSnapshot, ForgeBlockContent.ConnectionDomain {
    static final String TILE_ID = "blockTransceiverTileEntity";
    // 捕获观测的 64 KiB 加上两个固定长度的实例字段；每个 INT 组号含列表引用至少占 88 字节。
    private static final long MAX_STATE = 66L * 1024;
    static final long MAX_PORTS = MAX_STATE / 88L;
    private static final ForgeCaptureSource.ConnectionFactory SURVEY = TransceiverSurvey::new;
    private static final Field SAVED_CARTS = queue("cartList", NBTTagList.class);
    private static final Field LIVE_CARTS = queue("cartsToSpawn", LinkedList.class);
    private static boolean installed;
    private final Block block;
    private final Item item;
    private final boolean compatible;

    private TransceiverContent() {
        block = (Block) Block.blockRegistry.getObject(IDENTITY);
        item = block == null ? null : Item.getItemFromBlock(block);
        compatible = compatible();
    }

    private boolean compatible() {
        try {
            return block != null && block.getClass() == BlockTransceiver.class && block.hasTileEntity(0)
                && item instanceof ItemBlock && Block.getBlockFromItem(item) == block && ((ItemBlock) item).getMetadata(0) == 0
                && IDENTITY.equals(Block.blockRegistry.getNameForObject(block)) && IDENTITY.equals(Item.itemRegistry.getNameForObject(item))
                && MachineControlCodec.compatible() && new ItemFilter(true).getSizeInventory() == TransceiverFilter.SLOTS
                && Arrays.equals(ChannelType.values(), new ChannelType[] { ChannelType.POWER, ChannelType.ITEM,
                    ChannelType.FLUID, ChannelType.RAIL });
        } catch (RuntimeException | LinkageError missing) {
            return false;
        }
    }

    public static synchronized void install() {
        if (installed) return;
        TransceiverContent adapter = new TransceiverContent();
        ForgeBlockContent.register(IDENTITY, PROVIDER, null, adapter);
        ForgeSourceInput.register(IDENTITY, PROVIDER, null, adapter);
        ForgeCaptureSource.registerSnapshot(IDENTITY, PROVIDER, null, adapter);
        installed = true;
    }

    public static void capture(VanillaCaptureAdapter blocks) {
        blocks.registry().register(IDENTITY, PROVIDER, null, (cell, assembler) -> {
            SemanticValue state = blocks.captureState(cell);
            return assembler.content(IDENTITY, state);
        });
    }

    @Override
    public ForgeBlockContent.Adapter snapshot(String identity, ContentSemantics semantics) {
        return semantics.capability(identity) instanceof TransceiverSemantics ? this : null;
    }

    @Override
    public ForgeCaptureSource.ConnectionFactory connections() {
        return SURVEY;
    }

    @Override
    public int inventorySlots(TileEntity tile) {
        return -1;
    }

    @Override
    public SemanticValue decode(String identity, int metadata) {
        if (!IDENTITY.equals(identity) || metadata != 0) return TransceiverCodec.gap("收发器来源身份或元数据不符");
        if (!compatible) return TransceiverCodec.gap("宿主缺少匹配的收发器接口");
        return SemanticValue.properties();
    }

    @Override
    public SemanticValue extras(String contract, SemanticValue state, NBTTagCompound data, boolean captured,
        long x, long y, long z) {
        String gap = SemanticFields.text(state, "semantic_gap");
        if (gap != null) return TransceiverCodec.gap(gap);
        if (data == null || !TILE_ID.equals(data.getString("id"))) return TransceiverCodec.gap("收发器来源实体类型不符");
        // 旧来源里的地址、数字物品和过滤器类名均不能替代新的命名观测。
        return SemanticValue.properties(SemanticValue.property("block_entity", SemanticValue.bool(true)));
    }

    @Override
    public SemanticValue observations(String contract, SemanticValue state, SemanticValue facts) {
        if (SemanticFields.get(state, "semantic_gap") != null) return state;
        SemanticValue observed = SemanticFields.get(facts, TransceiverSurvey.FACTS);
        if (observed == null || SemanticFields.get(observed, ChannelLinks.SCOPE) != null
            || SemanticFields.get(observed, ChannelLinks.PRIVATE_KEY) != null) {
            return TransceiverCodec.gap("收发器缺少不带实例地址的正式观测");
        }
        String problem = TransceiverSemantics.problem(observed);
        return problem.isEmpty() ? observed : TransceiverCodec.gap(problem);
    }

    @Override
    public SemanticValue observe(int metadata, NBTTagCompound data) {
        return TransceiverCodec.gap("收发器现场比较需要原生主体及频道登记");
    }

    @Override
    public Interpretation observe(ForgeBlockContent content, String identity, int metadata, TileEntity tile,
        Interpretation target) throws IOException {
        SemanticValue state;
        try {
            state = TransceiverChannels.observe(machine(tile, metadata));
        } catch (HostEncodingGap gap) {
            state = TransceiverCodec.gap(gap.getMessage());
        }
        ContentRecord actual = new ContentRecord(new RecordRef(ContentRecord.ENTRY, 0), IDENTITY, state);
        return content.semantics().interpret(actual, SpatialTransform.identity(1, 1, 1));
    }

    @Override
    public String problem(SemanticValue state) {
        if (!compatible) return "宿主缺少匹配的 Ender IO 收发器接口";
        String problem = TransceiverSemantics.problem(state);
        if (!problem.isEmpty()) return problem;
        if (state.memoryBytes() > MAX_STATE) return "收发器配置超过宿主单格上限";
        return MachineControls.placementProblem(state);
    }

    @Override
    public int encode(SemanticValue state) {
        return problem(state).isEmpty() ? 0 : -1;
    }

    @Override
    public long maximumStateBytes() {
        return MAX_STATE;
    }

    @Override
    public long maximumRestoreWorkspaceBytes() {
        // 覆盖独立过滤器、原生频道集合、核对组号及完整现场回读。
        return MAX_STATE * 8L;
    }

    @Override
    public ForgeBlockContent.ConnectionDomain connections(SemanticValue state) {
        return this;
    }

    @Override
    public ForgeBlockContent.ConnectionCheck open(WorldServer world, InstanceFacts instance) {
        return new ForgeBlockContent.ConnectionCheck() {
            @Override
            public boolean ready(SemanticValue state, long deadline) throws HostEncodingGap {
                if (System.nanoTime() >= deadline) return false;
                requireAvailable(state);
                if (!ChannelLinks.project(state, instance).equals(state)) {
                    throw new HostEncodingGap("收发器连接不属于本次施工投影");
                }
                // 在通用放置器扣料、写入之前先确认两个幽灵过滤器和私有域都能安装。
                new Prepared(state, world, instance.owner);
                return true;
            }

            @Override
            public void close() {}
        };
    }

    private void requireAvailable(SemanticValue state) throws HostEncodingGap {
        String problem = problem(state);
        if (!problem.isEmpty()) throw new HostEncodingGap(problem);
        if (block != Block.blockRegistry.getObject(IDENTITY) || item != Item.itemRegistry.getObject(IDENTITY)
            || item != Item.getItemFromBlock(block) || !block.hasTileEntity(0) || !Config.transceiverEnabled) {
            throw new HostEncodingGap("当前收发器方块或安装物品不可用");
        }
        if (ChannelLinks.connected(state) && (SemanticFields.text(state, ChannelLinks.SCOPE) == null
            || ServerChannelRegister.instance == null)) throw new HostEncodingGap("收发器没有可用的实例频道域");
        if (!Config.enderRailEnabled && SemanticFields.get(SemanticFields.get(state, ChannelLinks.LINKS), "RAIL") != null) {
            throw new HostEncodingGap("当前宿主未开启末影轨道");
        }
    }

    private static TileTransceiver machine(TileEntity tile, int metadata) throws HostEncodingGap {
        if (metadata != 0 || tile == null || tile.getClass() != TileTransceiver.class || tile.isInvalid()) {
            throw new HostEncodingGap("收发器主体或元数据不符");
        }
        return (TileTransceiver) tile;
    }

    private static Field queue(String name, Class<?> type) {
        try {
            Field field = EnderRailController.class.getDeclaredField(name);
            if (field.getType() != type) return null;
            field.setAccessible(true);
            return field;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
            return null;
        }
    }

    private static void checkPrevious(TileTransceiver tile, UUID actor) throws IOException {
        TransceiverChannels.checkOwner(tile, actor);
        for (int slot = 0; slot < tile.getSizeInventory(); slot++) {
            if (tile.getStackInSlot(slot) != null) throw new HostEncodingGap("请先清空现场收发器物品缓冲");
        }
        // 读盘后的首个 tick 才把暂存矿车移入活动队列，原生 writeToNBT 只写后者。观察时不能推进运输。
        EnderRailController rail = tile.getRailController();
        if (rail == null || SAVED_CARTS == null || LIVE_CARTS == null) throw new HostEncodingGap("无法核实收发器矿车队列");
        try {
            NBTTagList saved = (NBTTagList) SAVED_CARTS.get(rail);
            LinkedList<?> live = (LinkedList<?>) LIVE_CARTS.get(rail);
            if (saved != null && saved.tagCount() > 0 || live == null || !live.isEmpty()) {
                throw new HostEncodingGap("现场收发器仍有在途矿车");
            }
        } catch (IllegalAccessException failure) {
            throw new HostEncodingGap("无法读取收发器矿车队列");
        }
    }

    @Override
    public boolean ownerMatches(WorldServer world, int[] p, Target target, ForgeBlockContent content, UUID actor) {
        // 收发缓冲区不接受通用库存附件。
        return false;
    }

    @Override
    public void checkRemoval(RestoreContext context) throws IOException {
        TileTransceiver previous = machine(context.previous, context.previousMetadata);
        if (previous.getEnergyStored() != 0) throw new HostEncodingGap("收发器仍有储能，请先放电");
        checkPrevious(previous, context.actor);
    }

    @Override
    public boolean configure(TileEntity tile, NBTTagCompound fresh, SemanticValue state, int metadata, UUID actor)
        throws IOException {
        requireAvailable(state);
        MachineControlCodec.check(machine(tile, metadata), state);
        // 只保留本主体此刻的电量与位置。旧过滤器和频道不得经原生 NBT 加载器反射重建。
        fresh.func_150296_c().retainAll(Arrays.asList("id", "x", "y", "z", "storedEnergyRF"));
        MachineControlCodec.write(fresh, state);
        return true;
    }

    @Override
    public Object prepareConfiguration(TileEntity tile, SemanticValue state, int metadata, UUID actor) throws IOException {
        checkPrevious(machine(tile, metadata), actor);
        return new Prepared(state, tile.getWorldObj(), actor);
    }

    @Override
    public void afterConfiguration(TileEntity tile, SemanticValue state, int metadata, Object token, UUID actor)
        throws IOException {
        finish(machine(tile, metadata), state, (Prepared) token, actor);
    }

    @Override
    public void writeTag(ForgeBlockContent content, Interpretation value, NBTTagCompound tag, SpatialTransform transform,
        long x, long y, long z) throws IOException {
        // 创造复原从冷机开始。显式空库存阻止通用宿主将原格位库存补入新主体。
        tag.func_150296_c().clear();
        tag.setString("id", TILE_ID);
        tag.setTag("Items", new NBTTagList());
        MachineControlCodec.write(tag, value.state);
    }

    @Override
    public ForgeBlockContent.RestoreFactory restoreFactory() {
        return (target, desired, metadata, tag) -> {
            requireAvailable(target.state);
            if (desired != block || metadata != 0 || !TILE_ID.equals(tag.getString("id")) || !tag.hasKey("Items", 9)
                || ((NBTTagList) tag.getTag("Items")).tagCount() != 0 || tag.hasKey("Inventory")) {
                throw new HostEncodingGap("收发器复原主体不符或携带额外库存");
            }
            TileTransceiver tile = new TileTransceiver();
            tile.xCoord = tag.getInteger("x");
            tile.yCoord = tag.getInteger("y");
            tile.zCoord = tag.getInteger("z");
            MachineControlCodec.prepareRestore(tile);
            return tile;
        };
    }

    @Override
    public Object beforeRestore(RestoreContext context) throws IOException {
        SemanticValue state = context.target.state;
        requireAvailable(state);
        MachineControlCodec.check(machine(context.replacement, context.targetMetadata), state);
        return new Prepared(state, context.world, context.actor);
    }

    @Override
    public void afterRestore(RestoreContext context, Object token) throws IOException {
        SemanticValue state = context.target.state;
        TileTransceiver tile = machine(context.replacement, context.targetMetadata);
        // 先铺主体，最终实体挂载后才接通网络，避免中间实体接收物品或在途矿车。
        if (context.phase == 0) {
            state = MachineControlCodec.isolated(tile, state);
            state = SemanticFields.without(state, ChannelLinks.SCOPE, ChannelLinks.PRIVATE_KEY);
            state = SemanticFields.with(state, ChannelLinks.LINKS, SemanticValue.properties());
        }
        finish(tile, state, (Prepared) token, context.actor);
    }

    private void finish(TileTransceiver tile, SemanticValue state, Prepared prepared, UUID actor) throws IOException {
        requireAvailable(state);
        World world = tile.getWorldObj();
        requireCurrent(tile, world);
        MachineControlCodec.apply(tile, state);
        tile.setBufferStacks(SemanticFields.flag(state, "buffer_stacks"));
        tile.setSendItemFilter(prepared.send);
        tile.setRecieveItemFilter(prepared.receive);
        requireCurrent(tile, world);
        TransceiverChannels.apply(tile, state, actor);
        tile.markDirty();
        world.markBlockForUpdate(tile.xCoord, tile.yCoord, tile.zCoord);
        requireCurrent(tile, world);
        if (!state.equals(TransceiverChannels.observe(tile))) throw new IOException("收发器写后配置或频道回读不符");
    }

    private void requireCurrent(TileTransceiver tile, World world) throws IOException {
        if (world == null || world.isRemote || tile.isInvalid() || tile.getWorldObj() != world
            || world.getBlock(tile.xCoord, tile.yCoord, tile.zCoord) != block
            || world.getBlockMetadata(tile.xCoord, tile.yCoord, tile.zCoord) != 0
            || world.getTileEntity(tile.xCoord, tile.yCoord, tile.zCoord) != tile) {
            throw new IOException("收发器配置期间现场主体改变");
        }
    }

    private static final class Prepared {
        final ItemFilter send;
        final ItemFilter receive;

        Prepared(SemanticValue state, World world, UUID actor) throws HostEncodingGap {
            TransceiverChannels.profile(world, actor, state);
            send = TransceiverCodec.prepare(SemanticFields.get(state, TransceiverFilter.SEND));
            receive = TransceiverCodec.prepare(SemanticFields.get(state, TransceiverFilter.RECEIVE));
        }
    }
}
