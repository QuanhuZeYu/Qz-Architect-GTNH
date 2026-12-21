package club.heiqi.qz_architect.building.binnie;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.ModContainer;

import club.heiqi.qz_architect.building.material.BuildingPlacement;
import club.heiqi.qz_architect.core.construction.ConstructionData;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.ContentRegistry;
import club.heiqi.qz_architect.core.content.RecordRef;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.instance.MaterialContainer;
import club.heiqi.qz_architect.core.space.SpatialTransform;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.RestoreContext;
import club.heiqi.qz_architect.platform.forge.content.ForgeSourceInput;
import club.heiqi.qz_architect.platform.forge.content.NbtSnapshot;
import club.heiqi.qz_architect.platform.forge.content.VanillaCaptureAdapter;
import club.heiqi.qz_architect.platform.forge.instance.ForgeStoredItems;

/** 世界元数据固定为零，方块实体只承载 Binnie 的扩展编号。 */
public final class BinnieBlocks implements ForgeBlockContent.Adapter, ForgeSourceInput.SourceAdapter {
    private static final List<String> VERSIONS = Arrays.asList(
        "2.3.4", "2.4.4", "2.4.7", "2.4.8", "2.5.22", "2.5.23", "2.5.24", "2.6.32",
        "2.6.34", "2.6.47", "2.6.48", "2.6.51", "2.6.52", "2.6.54");
    private static final Map<String, BinnieBlocks> INSTALLED = new HashMap<>();
    private static final String TILE = "binnie.core.block.TileEntityMetadata";
    private static final String TILE_ID = "binnie.tile.metadata";
    private static final List<String> KEYS = Arrays.asList("id", "x", "y", "z", "meta");
    private final String identity;
    private final Block block;
    private final BinniePalette palette;

    private BinnieBlocks(String identity, Block block, BinniePalette palette) {
        this.identity = identity;
        this.block = block;
        this.palette = palette;
    }

    private static String implementation(String id) {
        switch (id) {
            case BinnieSemantics.WOOD:
                return "binnie.extratrees.carpentry.BlockCarpentry";
            case BinnieSemantics.PANEL:
                return "binnie.extratrees.carpentry.BlockCarpentryPanel";
            case BinnieSemantics.GLASS:
                return "binnie.extratrees.carpentry.BlockStainedDesign";
            case BinnieSemantics.CERAMIC:
                return "binnie.botany.ceramic.BlockCeramic";
            case BinnieSemantics.STAINED:
                return "binnie.botany.ceramic.BlockStained";
            case BinnieSemantics.PATTERN:
                return "binnie.botany.ceramic.BlockCeramicPatterned";
            case BinnieSemantics.BRICK:
                return "binnie.botany.ceramic.BlockCeramicBrick";
            default:
                return "";
        }
    }

    private static Block registered(String id) {
        Block block = (Block) Block.blockRegistry.getObject(id);
        if (block == null || !id.equals(Block.blockRegistry.getNameForObject(block))) return null;
        return implementation(id).equals(block.getClass().getName()) ? block : null;
    }

    public static synchronized void install() {
        for (String id : BinnieSemantics.identities()) {
            Block block = registered(id);
            if (block == null || ForgeSourceInput.extension(id) != null || ForgeBlockContent.provider(id) != null) {
                continue;
            }
            ModContainer mod = Loader.instance().getIndexedModList().get(id.substring(0, id.indexOf(':')));
            if (mod == null || !VERSIONS.contains(mod.getVersion())) continue;
            BinniePalette palette;
            try {
                palette = new BinniePalette(id, block);
            } catch (ReflectiveOperationException | LinkageError missing) {
                // 由建筑模块统一登记缺失宿主，捕获仍能给出明确原因。
                continue;
            }
            BinnieBlocks adapter = new BinnieBlocks(id, block, palette);
            ForgeSourceInput.register(id, BinnieSemantics.PROVIDER, null, adapter);
            ForgeBlockContent.register(id, BinnieSemantics.PROVIDER, null, adapter);
            INSTALLED.put(id, adapter);
        }
    }

    public static void capture(ContentRegistry<VanillaCaptureAdapter.Capability> registry) {
        for (String id : BinnieSemantics.identities()) {
            if (registered(id) == null || registry.provider(id) != null) continue;
            ForgeSourceInput.SourceAdapter source = ForgeSourceInput.extension(id);
            if (source != null && !(source instanceof BinnieBlocks)) continue;
            registry.register(id, BinnieSemantics.PROVIDER, null, (cell, assembler) -> {
                SemanticValue state;
                if (source == null || !VERSIONS.contains(cell.modVersion) || !implementation(id).equals(cell.implementation)) {
                    state = gap("缺少兼容的 Binnie 注册表：" + id);
                } else if (cell.inventorySlots >= 0 || cell.relations != null || cell.observations != null) {
                    state = gap("Binnie 装饰块出现未声明的库存、关系或观测");
                } else {
                    NBTTagCompound data = cell.nbt == null ? null : NbtSnapshot.decode(cell.nbt);
                    state = ((BinnieBlocks) source).observe(cell.metadata, data);
                }
                VanillaCaptureAdapter.remaining(cell, assembler, cell.nbt);
                return assembler.content(id, state);
            });
        }
    }

    private static SemanticValue gap(String reason) {
        return SemanticValue.properties(
            SemanticValue.property(ForgeSourceInput.COMPLETE, SemanticValue.bool(true)),
            SemanticValue.property("semantic_gap", SemanticValue.text(reason)));
    }

    @Override
    public SemanticValue decode(String contract, int metadata) {
        return metadata == 0 ? SemanticValue.properties() : gap("未知 Binnie 世界元数据：" + metadata);
    }

    @Override
    public SemanticValue extras(String contract, SemanticValue state, NBTTagCompound data, boolean captured,
        long x, long y, long z) {
        String problem = SemanticFields.text(state, "semantic_gap");
        return problem == null ? observe(0, data) : gap(problem);
    }

    @Override
    public SemanticValue observe(int metadata, NBTTagCompound data) {
        if (metadata != 0) return decode(identity, metadata);
        if (data == null || !TILE_ID.equals(data.getString("id")) || !data.hasKey("meta", 3)) {
            return gap("缺少 Binnie 装饰块实体或纹样编号");
        }
        try {
            checkFields(data);
            return palette.decode(data.getInteger("meta")).value();
        } catch (HostEncodingGap missing) {
            return gap(missing.getMessage());
        }
    }

    private static void checkFields(NBTTagCompound tag) throws HostEncodingGap {
        for (Object key : tag.func_150296_c()) {
            if (!KEYS.contains(key)) throw new HostEncodingGap("Binnie 装饰块含未知字段：" + key);
            int type = "id".equals(key) ? 8 : 3;
            if (!tag.hasKey((String) key, type)) throw new HostEncodingGap("Binnie 字段类型不符：" + key);
        }
        if (tag.hasKey("id") && !TILE_ID.equals(tag.getString("id"))) {
            throw new HostEncodingGap("Binnie 装饰块实体身份不符");
        }
    }

    private static boolean nativeTile(TileEntity tile) {
        return tile != null && !tile.isInvalid() && TILE.equals(tile.getClass().getName());
    }

    @Override
    public Interpretation observe(ForgeBlockContent content, String hostIdentity, int metadata, TileEntity tile,
        Interpretation target) throws IOException {
        NBTTagCompound data = null;
        if (nativeTile(tile)) {
            data = new NBTTagCompound();
            tile.writeToNBT(data);
        }
        SemanticValue state = observe(metadata, data);
        ContentRecord record = new ContentRecord(new RecordRef(ContentRecord.ENTRY, 0), identity, state);
        return content.semantics().interpret(record, SpatialTransform.identity(1, 1, 1));
    }

    private int require(SemanticValue state, boolean product) throws HostEncodingGap {
        if (registered(identity) != block || !block.hasTileEntity(0)) {
            throw new HostEncodingGap("缺少 Binnie 装饰块：" + identity);
        }
        return palette.encode(BinnieState.decode(identity, state), product);
    }

    public static int appearance(Interpretation value) throws HostEncodingGap {
        BinnieBlocks adapter = INSTALLED.get(value.identity);
        if (adapter == null) throw new HostEncodingGap("缺少 Binnie 材质表");
        return adapter.require(value.state, false);
    }

    @Override
    public String problem(SemanticValue state) {
        try {
            require(state, false);
            return "";
        } catch (HostEncodingGap missing) {
            return missing.getMessage();
        }
    }

    @Override
    public int encode(SemanticValue state) {
        return problem(state).isEmpty() ? 0 : -1;
    }

    @Override
    public List<Material> materials(Interpretation value) throws IOException {
        int raw = require(value.state, true);
        Item item = Item.getItemFromBlock(block);
        if (item == null || !"binnie.core.block.ItemMetadata".equals(item.getClass().getName())
            || Block.getBlockFromItem(item) != block) throw new HostEncodingGap("缺少 Binnie 成品物品");
        ItemStack stack = new ItemStack(item, 1, raw < Short.MAX_VALUE ? raw : 0);
        if (raw >= Short.MAX_VALUE) {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setInteger("meta", raw);
            stack.setTagCompound(tag);
        }
        MaterialContainer.Key key = ForgeStoredItems.key(stack);
        if (key == null || ForgeStoredItems.restore(key, 1) == null) throw new HostEncodingGap("Binnie 成品无法还原");
        return Collections.singletonList(new Material(key.identity, key.damage, 1, key.tag()));
    }

    @Override
    public ConstructionData.Capability construction(ConstructionData.Capability delegate, ForgeBlockContent content) {
        return BuildingPlacement.wrap(delegate, content);
    }

    @Override
    public Boolean targetSupported(World world, int[] p, ConstructionData.Target target, ForgeBlockContent content)
        throws IOException {
        if (!BinnieSemantics.PANEL.equals(identity)) return null;
        return supported(world, p[0], p[1], p[2], target.interpretation.state);
    }

    private boolean supported(World world, int x, int y, int z, SemanticValue state) throws HostEncodingGap {
        ForgeDirection side = ForgeDirection.getOrientation(require(state, false) >>> 28);
        x -= side.offsetX;
        y -= side.offsetY;
        z -= side.offsetZ;
        return world.blockExists(x, y, z) && world.getBlock(x, y, z).isSideSolid(world, x, y, z, side);
    }

    @Override
    public void writeTag(ForgeBlockContent content, Interpretation value, NBTTagCompound tag,
        SpatialTransform transform, long x, long y, long z) throws IOException {
        checkFields(tag);
        int raw = require(value.state, false);
        tag.setString("id", TILE_ID);
        tag.setInteger("meta", raw);
    }

    @Override
    public void checkRemoval(RestoreContext context) throws IOException {
        if (context.previousBlock != block || context.previousMetadata != 0) {
            throw new HostEncodingGap("Binnie 旧主体与注册方块不符");
        }
        require(inspect(context.previous), false);
    }

    @Override
    public long maximumRestoreWorkspaceBytes() {
        return maximumStateBytes();
    }

    @Override
    public Object beforeRestore(RestoreContext context) throws IOException {
        if (BinnieSemantics.PANEL.equals(identity)
            && !supported(context.world, context.x, context.y, context.z, context.target.state)) {
            throw new HostEncodingGap("Binnie 拼花面板缺少实心支撑面");
        }
        verify(context.replacement, context.target.state);
        return null;
    }

    @Override
    public void afterRestore(RestoreContext context, Object token) throws IOException {
        verify(context.replacement, context.target.state);
    }

    @Override
    public boolean configure(TileEntity tile, NBTTagCompound tag, SemanticValue state, int metadata) throws IOException {
        if (!nativeTile(tile) || metadata != 0 || tile.getWorldObj() == null || tile.getBlockType() != block
            || tile.getBlockMetadata() != 0) throw new HostEncodingGap("Binnie 配置目标类型不符");
        checkFields(tag);
        if (!TILE_ID.equals(tag.getString("id")) || !tag.hasKey("meta", 3)
            || !tag.hasKey("x") || !tag.hasKey("y") || !tag.hasKey("z")
            || tag.getInteger("x") != tile.xCoord || tag.getInteger("y") != tile.yCoord
            || tag.getInteger("z") != tile.zCoord) throw new HostEncodingGap("Binnie 配置快照与现场不符");
        if (BinnieSemantics.PANEL.equals(identity)
            && !supported(tile.getWorldObj(), tile.xCoord, tile.yCoord, tile.zCoord, state)) {
            throw new HostEncodingGap("Binnie 拼花面板缺少实心支撑面");
        }
        int raw = require(state, false);
        // 新放置的主体尚未配置，零值不一定对应已注册的拼花。
        int previous = tag.getInteger("meta");
        if (previous != 0) palette.decode(previous);
        if (previous == raw) {
            verify(tile, state);
            return false;
        }
        tag.setInteger("meta", raw);
        return true;
    }

    @Override
    public void afterConfiguration(TileEntity tile, SemanticValue state, int metadata, Object token) throws IOException {
        verify(tile, state);
    }

    private SemanticValue inspect(TileEntity tile) throws HostEncodingGap {
        if (!nativeTile(tile)) throw new HostEncodingGap("缺少 Binnie 装饰块实体");
        NBTTagCompound readback = new NBTTagCompound();
        tile.writeToNBT(readback);
        SemanticValue measured = observe(0, readback);
        String problem = SemanticFields.text(measured, "semantic_gap");
        if (problem != null) throw new HostEncodingGap(problem);
        return measured;
    }

    private void verify(TileEntity tile, SemanticValue state) throws HostEncodingGap {
        if (!state.equals(inspect(tile))) throw new HostEncodingGap("Binnie 纹样或方向回读不符");
    }
}
