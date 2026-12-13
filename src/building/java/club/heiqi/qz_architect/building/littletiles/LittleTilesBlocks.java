package club.heiqi.qz_architect.building.littletiles;

import java.io.IOException;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.ModContainer;
import club.heiqi.qz_architect.building.material.BuildingPlacement;
import club.heiqi.qz_architect.core.construction.ConstructionData;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.ContentRegistry;
import club.heiqi.qz_architect.core.content.ContentSemantics;
import club.heiqi.qz_architect.core.content.RecordRef;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.RestoreContext;
import club.heiqi.qz_architect.platform.forge.content.ForgeSourceInput;
import club.heiqi.qz_architect.platform.forge.content.NbtSnapshot;
import club.heiqi.qz_architect.platform.forge.content.VanillaCaptureAdapter;

public final class LittleTilesBlocks implements ForgeBlockContent.Adapter, ForgeBlockContent.PairedInstallation {
    private static final String ID = LittleTilesSemantics.BLOCK;
    private static final String PROVIDER = LittleTilesSemantics.PROVIDER;
    private static final String VERSION = "1.6.63";
    private static final String CARRIER = "com.creativemd.littletiles.common.blocks.BlockTile";
    private final ForgeSourceInput input;

    private LittleTilesBlocks(ForgeSourceInput input) {
        this.input = input;
    }

    public static synchronized void install() {
        if (block() == null || ForgeSourceInput.extension(ID) != null || ForgeBlockContent.provider(ID) != null) {
            return;
        }
        ForgeSourceInput.register(ID, PROVIDER, null, new Source());
        ForgeBlockContent.register(ID, PROVIDER, null, new LittleTilesBlocks(new ForgeSourceInput()));
    }

    public static Block material(String name) {
        if (name == null || "minecraft:air".equals(name)) {
            return null;
        }
        Block result = (Block) Block.blockRegistry.getObject(name);
        return result != null && name.equals(Block.blockRegistry.getNameForObject(result)) ? result : null;
    }

    public static Block block() {
        ModContainer mod = Loader.instance().getIndexedModList().get("littletiles");
        Block block = material(ID);
        return mod != null && VERSION.equals(mod.getVersion()) && block != null
            && CARRIER.equals(block.getClass().getName()) ? block : null;
    }

    public static void capture(ContentRegistry<VanillaCaptureAdapter.Capability> registry) {
        Block block = material(ID);
        if (block == null || !CARRIER.equals(block.getClass().getName()) || registry.provider(ID) != null) {
            return;
        }
        boolean supported = block() != null;
        if (supported && (!(ForgeSourceInput.extension(ID) instanceof Source)
            || !PROVIDER.equals(ForgeBlockContent.provider(ID)))) {
            return;
        }
        String owner = ForgeBlockContent.provider(ID);
        if (!supported && (ForgeSourceInput.extension(ID) != null || owner != null && !PROVIDER.equals(owner))) {
            return;
        }
        registry.register(ID, PROVIDER, null, (cell, assembler) -> {
            SemanticValue state;
            if (!supported || !VERSION.equals(cell.modVersion) || !CARRIER.equals(cell.implementation)) {
                state = gap("微方块来源不是受支持的 LittleTiles 1.6.63");
            } else if (cell.inventorySlots >= 0 || cell.relations != null || cell.observations != null) {
                state = gap("微方块含未声明的库存、关系或观测");
            } else if (cell.metadata != 0) {
                state = gap("微方块载体元数据无效");
            } else {
                NBTTagCompound data = cell.nbt == null ? null : NbtSnapshot.decode(cell.nbt);
                try {
                    state = LittleTilesTags.read(data, true).value();
                } catch (HostEncodingGap missing) {
                    state = gap(missing.getMessage());
                }
            }
            VanillaCaptureAdapter.remaining(cell, assembler, cell.nbt);
            return assembler.content(ID, state);
        });
    }

    private static SemanticValue gap(String reason) {
        return SemanticValue.properties(SemanticValue.property(ForgeSourceInput.COMPLETE, SemanticValue.bool(true)),
            SemanticValue.property("semantic_gap", SemanticValue.text(reason)));
    }

    private static final class Source implements ForgeSourceInput.SourceAdapter {
        @Override
        public SemanticValue decode(String identity, int metadata) {
            return metadata == 0 ? SemanticValue.properties() : gap("微方块载体元数据无效");
        }

        @Override
        public SemanticValue extras(String contract, SemanticValue state, NBTTagCompound data, boolean captured,
            long x, long y, long z) {
            if (SemanticFields.get(state, "semantic_gap") != null) {
                return state;
            }
            try {
                return LittleTilesTags.read(data).value();
            } catch (HostEncodingGap missing) {
                return gap(missing.getMessage());
            }
        }
    }

    @Override
    public ForgeBlockContent.Adapter snapshot(String identity, ContentSemantics semantics, ForgeSourceInput source) {
        return new LittleTilesBlocks(source);
    }

    @Override
    public SemanticValue observe(int metadata, NBTTagCompound data) {
        try {
            return input.observeContent(ID, metadata, data);
        } catch (IOException failure) {
            throw new IllegalArgumentException("微方块现场映射失败", failure);
        }
    }

    @Override
    public Interpretation observe(ForgeBlockContent content, String identity, int metadata, TileEntity tile,
        Interpretation target) throws IOException {
        SemanticValue state;
        try {
            state = metadata == 0 ? LittleTilesTags.observe(tile).value() : gap("微方块载体元数据无效");
        } catch (HostEncodingGap missing) {
            state = gap(missing.getMessage());
        }
        ContentRecord record = new ContentRecord(new RecordRef(ContentRecord.ENTRY, 0), ID, state);
        return content.semantics().interpret(record, SpatialTransform.identity(1, 1, 1));
    }

    @Override
    public int encode(SemanticValue state) {
        return LittleTilesState.decode(state) == null ? -1 : 0;
    }

    @Override
    public String problem(SemanticValue state) {
        try {
            visual(state);
            return "";
        } catch (HostEncodingGap missing) {
            return missing.getMessage();
        }
    }

    private static LittleTilesState require(SemanticValue value) throws HostEncodingGap {
        LittleTilesState state = visual(value);
        if (state.link != null) throw new HostEncodingGap("固定结构必须整组安装");
        return state;
    }

    @Override
    public Boolean targetSupported(net.minecraft.world.World world, int[] p, ConstructionData.Target target,
        ForgeBlockContent content) {
        return target.interpretation.pairing != null ? Boolean.TRUE : null;
    }

    @Override
    public boolean adjacent(Interpretation target, int dx, int dy, int dz) {
        LittleTilesState state = LittleTilesState.decode(target.state);
        return state != null && state.link != null && state.link.offset(1) == dx
            && state.link.offset(2) == dy && state.link.offset(3) == dz;
    }

    @Override
    public TileEntity prepareMember(Interpretation target, int x, int y, int z) throws IOException {
        return FixedStructure.prepare(visual(target.state), x, y, z);
    }

    @Override
    public boolean emptyCarrier(TileEntity tile) throws IOException {
        return LittleTilesTags.emptyCarrier(tile);
    }

    @Override
    public void connect(TileEntity main, TileEntity member, java.util.function.BooleanSupplier live) throws IOException {
        FixedStructure.connect(main, member, live);
    }

    private static LittleTilesState visual(SemanticValue value) throws HostEncodingGap {
        LittleTilesState state = LittleTilesState.decode(value);
        if (state == null) {
            throw new HostEncodingGap("微方块目标状态不完整");
        }
        Block carrier = block();
        Item product = carrier == null ? null : Item.getItemFromBlock(carrier);
        if (product == null || Block.getBlockFromItem(product) != carrier || !carrier.hasTileEntity(0)
            || !"com.creativemd.littletiles.common.items.ItemBlockTiles".equals(product.getClass().getName())) {
            throw new HostEncodingGap("缺少 LittleTiles 1.6.63 载体或成品物品");
        }
        for (LittleTilesState.Box box : state.boxes) {
            Block base = material(box.block);
            if (base == null || base.hasTileEntity(box.meta) || !base.getMaterial().isSolid()
                || base.getRenderType() != 0 || Item.getItemFromBlock(base) == null) {
                throw new HostEncodingGap("缺少微方块基材或基材不是普通实体方块：" + box.block);
            }
        }
        return state;
    }

    @Override
    public List<Material> materials(Interpretation value) throws IOException {
        return LittleTilesTags.products(block(), visual(value.state));
    }

    @Override
    public ConstructionData.Capability construction(ConstructionData.Capability delegate, ForgeBlockContent content) {
        return BuildingPlacement.wrap(delegate, content);
    }

    @Override
    public void writeTag(ForgeBlockContent content, Interpretation value, NBTTagCompound tag,
        SpatialTransform transform, long x, long y, long z) throws IOException {
        LittleTilesTags.write(tag, require(value.state));
    }

    @Override
    public boolean configure(TileEntity tile, NBTTagCompound tag, SemanticValue state, int metadata) throws IOException {
        if (metadata != 0) throw new HostEncodingGap("微方块载体元数据不符");
        LittleTilesState target = require(state);
        LittleTilesTags.prepare(tile, tag);
        LittleTilesTags.write(tag, target);
        return true;
    }

    @Override
    public void afterConfiguration(TileEntity tile, SemanticValue state, int metadata, Object token) throws IOException {
        refresh(tile, state);
    }

    @Override
    public void afterRestore(RestoreContext context, Object token) throws IOException {
        refresh(context.replacement, context.target.state);
    }

    private static void refresh(TileEntity tile, SemanticValue expected) throws IOException {
        // 离线读取 NBT 时原生方块不会刷新光照与邻接；挂载后刷新，再按真实分件验收。
        update(tile);
        if (!expected.equals(LittleTilesTags.read(LittleTilesTags.snapshot(tile)).value())) {
            throw new IOException("微方块安装后分件与目标不一致");
        }
    }

    static void update(TileEntity tile) throws IOException {
        try {
            tile.getClass().getMethod("updateTiles").invoke(tile);
        } catch (ReflectiveOperationException failure) {
            throw new IOException("无法刷新已安装的微方块", failure);
        }
    }

    @Override
    public void checkRemoval(RestoreContext context) throws IOException {
        LittleTilesTags.read(LittleTilesTags.snapshot(context.previous));
    }

    @Override
    public Object beforeRestore(RestoreContext context) throws IOException {
        require(context.target.state);
        LittleTilesState actual = LittleTilesTags.read(LittleTilesTags.snapshot(context.replacement));
        if (!context.target.state.equals(actual.value())) {
            throw new HostEncodingGap("微方块原生读取结果与目标不符");
        }
        return null;
    }

    @Override
    public long maximumStateBytes() {
        return 65536L + 4096L * LittleTilesState.MAX_BOXES;
    }

    @Override
    public long maximumRestoreWorkspaceBytes() {
        return maximumStateBytes();
    }
}
