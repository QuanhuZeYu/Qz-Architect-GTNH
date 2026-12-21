package club.heiqi.qz_architect.gtnh.forge.content.enderio.conduit;

import static club.heiqi.qz_architect.gtnh.content.enderio.conduit.ConduitSemantics.IDENTITY;
import static club.heiqi.qz_architect.gtnh.content.enderio.conduit.ConduitSemantics.PROVIDER;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;

import net.minecraft.block.Block;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;

import crazypants.enderio.conduit.IConduit;

import club.heiqi.qz_architect.core.construction.ConstructionCapability.Action;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Disposition;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Operation;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Outcome;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.construction.ConstructionData.Target;
import club.heiqi.qz_architect.core.construction.ConstructionStatus.Mode;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.ContentSemantics;
import club.heiqi.qz_architect.core.content.RecordRef;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;
import club.heiqi.qz_architect.gtnh.content.enderio.conduit.ConduitKind;
import club.heiqi.qz_architect.gtnh.content.enderio.conduit.ConduitSemantics;
import club.heiqi.qz_architect.gtnh.forge.ContentMod;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.RestoreContext;
import club.heiqi.qz_architect.platform.forge.content.ForgeSourceInput;
import club.heiqi.qz_architect.platform.forge.content.VanillaCaptureAdapter;

/** 导管束的固定宿主适配。创造在最终载体挂载后接网，生存沿共同单格计划预扣每一种管件。 */
public final class ConduitContent implements ForgeBlockContent.Adapter, ForgeSourceInput.SourceAdapter {
    private static boolean installed;
    private final ConduitCatalog catalog = new ConduitCatalog();

    private ConduitContent() {}

    public static synchronized void install() {
        if (installed) return;
        ConduitContent adapter = new ConduitContent();
        ForgeSourceInput.register(IDENTITY, PROVIDER, null, adapter);
        ForgeBlockContent.register(IDENTITY, PROVIDER, null, adapter);
        installed = true;
    }

    public static void capture(VanillaCaptureAdapter blocks) {
        blocks.registry().register(IDENTITY, PROVIDER, null, (cell, assembler) -> {
            SemanticValue state = ContentMod.ENDER_IO.supports(cell.modVersion) && ConduitCatalog.BLOCK.equals(cell.implementation)
                ? blocks.captureState(cell) : gap("导管束来源版本或实现与固定宿主不符");
            // 通用捕获器已独立保留创造来源。正式记录只交付命名配置，不再附加第二份原生资料。
            return assembler.content(IDENTITY, state);
        });
    }

    @Override
    public ForgeBlockContent.Adapter snapshot(String identity, ContentSemantics semantics) {
        return IDENTITY.equals(identity) && semantics.capability(identity) instanceof ConduitSemantics ? this : null;
    }

    @Override
    public long maximumStateBytes() {
        return 192L * 1024;
    }

    @Override
    public long maximumRestoreWorkspaceBytes() {
        return 256L * 1024;
    }

    @Override
    public SemanticValue decode(String identity, int metadata) {
        if (!IDENTITY.equals(identity) || metadata != 0) return gap("导管束来源载体编码无效");
        return SemanticValue.properties();
    }

    @Override
    public SemanticValue extras(String contract, SemanticValue state, NBTTagCompound data, boolean captured,
        long x, long y, long z) {
        if (!IDENTITY.equals(contract) || SemanticFields.get(state, "semantic_gap") != null)
            return gap("导管束来源身份或编码无效");
        return observe(0, data);
    }

    private static SemanticValue gap(String message) {
        return SemanticValue.properties(
            SemanticValue.property("block_entity", SemanticValue.bool(true)),
            SemanticValue.property("semantic_complete", SemanticValue.bool(true)),
            SemanticValue.property("semantic_gap", SemanticValue.text(message)));
    }

    @Override
    public SemanticValue observe(int metadata, NBTTagCompound data) {
        if (metadata != 0) return gap("导管束现场元数据无效");
        try {
            return ConduitCodec.read(catalog, data);
        } catch (HostEncodingGap invalid) {
            return gap(invalid.getMessage());
        }
    }

    @Override
    public Interpretation observe(ForgeBlockContent content, String identity, int metadata, TileEntity tile,
        Interpretation target) throws IOException {
        SemanticValue state;
        try {
            state = current(identity, metadata, tile, target);
        } catch (HostEncodingGap invalid) {
            state = gap(invalid.getMessage());
        }
        ContentRecord record = new ContentRecord(new RecordRef(ContentRecord.ENTRY, 0), IDENTITY, state);
        return content.semantics().interpret(record, SpatialTransform.identity(1, 1, 1));
    }

    private SemanticValue current(String identity, int metadata, TileEntity tile, Interpretation target) throws HostEncodingGap {
        if (!IDENTITY.equals(identity) || tile == null || tile.isInvalid() || tile.getWorldObj() == null
            || !ConduitCatalog.TILE.equals(tile.getClass().getName()) || catalog.bundle == null) {
            throw new HostEncodingGap("无有效的现场导管束");
        }
        catalog.bundle.checkReadable(tile);
        NBTTagCompound data = new NBTTagCompound();
        tile.writeToNBT(data);
        SemanticValue state = observe(metadata, data);
        if (target == null || !IDENTITY.equals(target.identity) || !target.semanticComplete) return state;
        SemanticValue pipes = SemanticFields.get(target.state, "conduits");
        if (pipes == null || !pipes.equals(SemanticFields.get(state, "conduits"))) return state;
        // 通用比较忽略 relations；对已到场的同族管件额外核对两端，避免把手动断开误判为已满足。
        catalog.check(target.state);
        ConduitNeighbors neighbors = new ConduitNeighbors(catalog, tile.getWorldObj(), tile.xCoord, tile.yCoord, tile.zCoord, target.state);
        for (SemanticValue pipe : pipes.propertyValues().values()) {
            ConduitKind kind = ConduitKind.of(pipe);
            IConduit current = catalog.bundle.get(tile, catalog.base(kind));
            if (current == null) throw new HostEncodingGap("现场管位已变化");
            neighbors.verify(kind, current);
        }
        return state;
    }

    @Override
    public boolean ownerMatches(WorldServer world, int[] p, Target target, ForgeBlockContent content, UUID actor) {
        return false;
    }

    @Override
    public String problem(SemanticValue state) {
        return catalog.problem(state);
    }

    @Override
    public int encode(SemanticValue state) {
        return problem(state).isEmpty() ? 0 : -1;
    }

    @Override
    public List<Material> materials(Interpretation value) throws HostEncodingGap {
        String problem = problem(value.state);
        if (!problem.isEmpty()) throw new HostEncodingGap(problem);
        return value.materials;
    }

    @Override
    public void writeTag(ForgeBlockContent content, Interpretation target, NBTTagCompound tag, SpatialTransform transform,
        long x, long y, long z) throws HostEncodingGap {
        String problem = problem(target.state);
        if (!problem.isEmpty()) throw new HostEncodingGap(problem);
        // 来源含类名、网络缓存、物品、能量和玩家编号。工厂只需要载体标识及宿主随后写入的坐标。
        for (Object key : new ArrayList<>(tag.func_150296_c())) {
            tag.removeTag((String) key);
        }
        tag.setString("id", ConduitCatalog.TILE_ID);
    }

    @Override
    public ForgeBlockContent.RestoreFactory restoreFactory() {
        return (target, block, metadata, tag) -> {
            if (block != catalog.block || metadata != 0 || !IDENTITY.equals(target.semanticIdentity)
                || !ConduitCatalog.TILE_ID.equals(tag.getString("id")) || !tag.hasKey("x", 3) || !tag.hasKey("y", 3)
                || !tag.hasKey("z", 3) || tag.func_150296_c().size() != 4) throw new HostEncodingGap("导管载体恢复资料无效");
            catalog.check(target.state);
            TileEntity tile = block.createTileEntity(null, metadata);
            catalog.bundle.requireEmpty(tile);
            tile.xCoord = tag.getInteger("x");
            tile.yCoord = tag.getInteger("y");
            tile.zCoord = tag.getInteger("z");
            return tile;
        };
    }

    @Override
    public void checkRemoval(RestoreContext context) throws HostEncodingGap {
        // 完整替换直接卸下 TE，不能代替原生工具对已联网管束的逐端拆除。
        if (context.previousBlock != catalog.block || context.previousMetadata != 0 || catalog.bundle == null)
            throw new HostEncodingGap("旧导管束与固定宿主不符");
        catalog.bundle.requireEmpty(context.previous);
    }

    @Override
    public Object beforeRestore(RestoreContext context) throws HostEncodingGap {
        if (context.content.adapter(IDENTITY) != this || context.targetBlock != catalog.block || context.targetMetadata != 0
            || context.phase != 0 && context.phase != 1) throw new HostEncodingGap("导管恢复目标或阶段无效");
        catalog.bundle.requireEmpty(context.replacement);
        ConduitAssembly assembly = new ConduitAssembly(catalog, context.world, context.x, context.y, context.z,
            context.target.state, context.actor);
        assembly.check();
        return assembly;
    }

    @Override
    public void afterRestore(RestoreContext context, Object token) throws IOException {
        // 首阶段实体还会被替换；在此加入导管会使邻居保留已卸下对象的连接。
        if (context.phase == 0) {
            catalog.bundle.requireEmpty(context.replacement);
            return;
        }
        if (!(token instanceof ConduitAssembly)) throw new IOException("导管最终挂载缺少本次准备的管件");
        ((ConduitAssembly) token).attach(context.replacement, () -> true);
    }

    @Override
    public boolean customInstallation() {
        return true;
    }

    @Override
    public boolean customInstallation(Mode mode) {
        return mode == Mode.SURVIVAL;
    }

    @Override
    public Outcome install(WorldServer world, int[] p, Action action, ForgeBlockContent content, UUID actor,
        BooleanSupplier live) {
        if (!live.getAsBoolean() || content.adapter(IDENTITY) != this || !IDENTITY.equals(action.identity)
            || action.operation != Operation.INSTALL || action.placements.size() != 1 || !action.placements.get(0).tileEntity
            || action.force || !action.returned.isEmpty() || !action.expected.replaceable)
            return unchanged("导管生存安装需要已授权的单格可替换现场");
        Interpretation target = action.target.interpretation;
        if (target == null || !target.semanticComplete || !IDENTITY.equals(target.identity) || !target.state.equals(action.state)
            || !sameMaterials(target, action.materials)) return unchanged("导管生存安装预扣与实际管件不符");
        Block before = world.getBlock(p[0], p[1], p[2]);
        int metadata = world.getBlockMetadata(p[0], p[1], p[2]);
        if (world.getTileEntity(p[0], p[1], p[2]) != null || !before.isReplaceable(world, p[0], p[1], p[2]))
            return unchanged("生存安装保留已有导管和其他主体");
        boolean started = false;
        try {
            ConduitAssembly assembly = new ConduitAssembly(catalog, world, p[0], p[1], p[2], action.state, actor);
            assembly.check();
            if (!live.getAsBoolean() || !sameSite(world, p, before, metadata)) return unchanged("导管写入前现场或授权变化");
            started = true;
            if (!world.setBlock(p[0], p[1], p[2], catalog.block, 0, 0)) {
                if (sameSite(world, p, before, metadata)) return unchanged("原生世界拒绝放置导管束");
                return unknown("放置导管束时现场已变化", null);
            }
            assembly.attach(world.getTileEntity(p[0], p[1], p[2]), live);
        } catch (IOException | RuntimeException | LinkageError failure) {
            if (!started) return unchanged("导管写入前拒绝：" + failure.getMessage());
            return unknown("导管加入或读回异常，保留现场和预扣", failure);
        }
        Throwable updateProblem = null;
        try {
            if (live.getAsBoolean()) world.notifyBlocksOfNeighborChange(p[0], p[1], p[2], catalog.block);
            else updateProblem = new IOException("导管安装完成，邻居通知前授权已失效");
        } catch (RuntimeException failure) {
            updateProblem = failure;
        }
        return new Outcome(Disposition.APPLIED, true, action.materials, Collections.emptyList(), "", updateProblem);
    }

    private static boolean sameMaterials(Interpretation target, List<Material> charged) {
        if (!ConduitSemantics.problem(target.state).isEmpty()) return false;
        SemanticValue pipes = SemanticFields.get(target.state, "conduits");
        if (charged.size() != pipes.propertyValues().size()) return false;
        int index = 0;
        for (SemanticValue pipe : pipes.propertyValues().values()) {
            Material material = charged.get(index++);
            if (material.count != 1 || material.data() != null || !material.identity.equals(SemanticFields.text(pipe, "item"))
                || material.damage != SemanticFields.integer(pipe, "damage", -1)) return false;
        }
        return true;
    }

    private static boolean sameSite(WorldServer world, int[] p, Block block, int metadata) {
        return world.getBlock(p[0], p[1], p[2]) == block && world.getBlockMetadata(p[0], p[1], p[2]) == metadata
            && world.getTileEntity(p[0], p[1], p[2]) == null;
    }

    private static Outcome unchanged(String reason) {
        return new Outcome(Disposition.UNCHANGED, false, Collections.emptyList(), Collections.emptyList(), reason);
    }

    private static Outcome unknown(String reason, Throwable failure) {
        return new Outcome(Disposition.UNKNOWN, false, Collections.emptyList(), Collections.emptyList(), reason, failure);
    }
}
