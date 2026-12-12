package club.heiqi.qz_architect.building.furniture;

import java.io.IOException;
import java.util.Collections;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.ModContainer;

import club.heiqi.qz_architect.building.furniture.FurnitureSemantics.Kind;
import club.heiqi.qz_architect.building.material.BuildingPlacement;
import club.heiqi.qz_architect.content.vanilla.VanillaContracts;
import club.heiqi.qz_architect.core.construction.ConstructionData;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.RecordRef;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;
import club.heiqi.qz_architect.core.content.ContentRegistry;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.RestoreContext;
import club.heiqi.qz_architect.platform.forge.content.ForgeSourceInput;
import club.heiqi.qz_architect.platform.forge.content.InventoryCapture;
import club.heiqi.qz_architect.platform.forge.content.NbtSnapshot;
import club.heiqi.qz_architect.platform.forge.content.VanillaCaptureAdapter;

/** 安装只从当前版本的空家具生成实体。来源实体仅参与识别，不用作恢复模板。 */
public final class FurnitureBlocks implements ForgeBlockContent.Adapter, ForgeSourceInput.SourceAdapter {
    private final FurnitureSemantics type;
    private final Block block;
    private final String version;
    private final String angle;
    private final String inventory;
    private final int slots;
    private final Class<?> tileType;
    private final NBTTagCompound empty;

    private FurnitureBlocks(FurnitureSemantics type, Block block, String version) {
        this.type = type;
        this.block = block;
        this.version = version;
        switch (type.kind) {
            case BOOKCASE:
                angle = "bookcaseAngle";
                inventory = "Inventory";
                slots = 16;
                break;
            case SHELF:
                angle = "genericShelfAngle";
                inventory = "ShelfInventory";
                slots = 4;
                break;
            case POTION:
                angle = "potionshelfAngle";
                inventory = "PotionInventory";
                slots = 12;
                break;
            case SEAT:
                angle = "Angle";
                inventory = "seatInventory";
                slots = 3;
                break;
            default:
                throw new IllegalArgumentException(type.identity);
        }
        TileEntity tile = block.createTileEntity(null, 0);
        tileType = tile == null ? null : tile.getClass();
        empty = new NBTTagCompound();
        if (nativeTile(tile)) tile.writeToNBT(empty);
    }

    private boolean nativeTile(TileEntity tile) {
        return tile instanceof IInventory && tile.getClass() == tileType && !tile.isInvalid()
            && ((IInventory) tile).getSizeInventory() == slots;
    }

    private static String version(String mod) {
        switch (mod) {
            case "BiblioCraft": return "1.11.7";
            case "BiblioWoodsBoP": return "1.9";
            case "BiblioWoodsNatura": return "1.5";
            case "BiblioWoodsForestry": return "1.7";
            default: return "";
        }
    }

    private static boolean supported(String mod) {
        ModContainer entry = Loader.instance().getIndexedModList().get(mod);
        return entry != null && version(mod).equals(entry.getVersion());
    }

    private static Block registered(String id) {
        Block block = (Block) Block.blockRegistry.getObject(id);
        return block != null && id.equals(Block.blockRegistry.getNameForObject(block)) ? block : null;
    }

    public static synchronized void install() {
        if (!supported("BiblioCraft")) return;
        for (FurnitureSemantics type : FurnitureSemantics.types().values()) {
            String id = type.identity;
            String mod = id.substring(0, id.indexOf(':'));
            Block block = registered(id);
            if (block == null || !supported(mod) || ForgeBlockContent.provider(id) != null
                || ForgeSourceInput.extension(id) != null) continue;
            String family = mod.equals("BiblioCraft") ? "jds.bibliocraft.blocks.Block" : "jds.bibliowood.";
            if (!block.getClass().getName().startsWith(family)) continue;
            FurnitureBlocks adapter = new FurnitureBlocks(type, block, version(mod));
            ForgeSourceInput.register(id, FurnitureSemantics.PROVIDER, null, adapter);
            ForgeBlockContent.register(id, FurnitureSemantics.PROVIDER, null, adapter);
        }
    }

    public static void capture(ContentRegistry<VanillaCaptureAdapter.Capability> registry) {
        for (String id : FurnitureSemantics.types().keySet()) {
            if (registered(id) == null || registry.provider(id) != null) continue;
            ForgeSourceInput.SourceAdapter source = ForgeSourceInput.extension(id);
            if (source != null && !(source instanceof FurnitureBlocks)) continue;
            FurnitureBlocks adapter = (FurnitureBlocks) source;
            registry.register(id, FurnitureSemantics.PROVIDER, null, (cell, assembler) -> {
                if (adapter == null || !adapter.version.equals(cell.modVersion)
                    || !adapter.block.getClass().getName().equals(cell.implementation)
                    || cell.inventorySlots != adapter.slots || cell.relations != null || cell.observations != null) {
                    return assembler.content(id, FurnitureSemantics.gap("家具版本、实现、槽数或关系不符"));
                }
                NBTTagCompound tag = cell.nbt == null ? null : NbtSnapshot.decode(cell.nbt);
                SemanticValue state = adapter.observe(cell.metadata, tag);
                if (adapter.occupied(tag) && !locked(tag)) {
                    SemanticValue items = InventoryCapture.ordinary(tag, adapter.inventory, "Slot", adapter.slots);
                    if (items != null) {
                        assembler.attachment(cell.x, cell.y, cell.z, VanillaContracts.INVENTORY, items);
                    }
                }
                return assembler.content(id, state);
            });
        }
    }

    private boolean occupied(NBTTagCompound tag) {
        return tag != null && tag.hasKey(inventory, 9) && ((NBTTagList) tag.getTag(inventory)).tagCount() > 0;
    }

    private static boolean locked(NBTTagCompound tag) {
        return tag.getBoolean("locked") || !tag.getString("lockee").isEmpty();
    }

    @Override
    public boolean requiresSource() {
        return false;
    }

    @Override
    public SemanticValue decode(String identity, int metadata) {
        return SemanticValue.properties(SemanticValue.property("wood", SemanticValue.intValue(metadata)));
    }

    @Override
    public SemanticValue extras(String id, SemanticValue state, NBTTagCompound tag, boolean captured,
        long x, long y, long z) {
        SemanticValue wood = SemanticFields.get(state, "wood");
        return observe(wood == null || wood.type != SemanticValue.Type.INT ? -1 : (int) wood.bits(), tag);
    }

    @Override
    public Interpretation observe(ForgeBlockContent content, String identity, int metadata, TileEntity tile,
        Interpretation target) throws IOException {
        NBTTagCompound tag = null;
        if (nativeTile(tile)) {
            tag = new NBTTagCompound();
            tile.writeToNBT(tag);
        }
        ContentRecord record = new ContentRecord(new RecordRef(ContentRecord.ENTRY, 0), identity,
            observe(metadata, tag));
        return content.semantics().interpret(record, SpatialTransform.identity(1, 1, 1));
    }

    @Override
    public SemanticValue observe(int metadata, NBTTagCompound tag) {
        if (tag == null || !empty.hasKey("id", 8) || !tag.hasKey(angle, 3) || !tag.hasKey(inventory, 9)) {
            return FurnitureSemantics.gap("家具缺少原生实体、方向或库存");
        }
        if (locked(tag)) return FurnitureSemantics.gap("家具受锁或所有权保护");
        if (occupied(tag)) return FurnitureSemantics.gap("家具展示物或配件缺少可核账的初装能力");
        int orientation = tag.getInteger(angle);
        boolean top = tag.getBoolean("RendersTop");
        NBTTagCompound expected = configured(orientation, top);
        expected.setInteger("x", tag.getInteger("x"));
        expected.setInteger("y", tag.getInteger("y"));
        expected.setInteger("z", tag.getInteger("z"));
        if (!expected.equals(tag)) return FurnitureSemantics.gap("家具含额外贴面、连接、偏移或未知字段");
        return type.value(metadata, orientation, top);
    }

    private NBTTagCompound configured(int orientation, boolean top) {
        NBTTagCompound tag = (NBTTagCompound) empty.copy();
        tag.setInteger(angle, orientation);
        if (type.kind == Kind.SHELF) tag.setBoolean("RendersTop", top);
        return tag;
    }

    @Override
    public int encode(SemanticValue state) {
        return type.wood(state);
    }

    @Override
    public String problem(SemanticValue state) {
        int wood = encode(state);
        if (wood < 0) return "家具不是受支持的空载成品";
        Item item = Item.getItemFromBlock(block);
        if (block != registered(type.identity) || !block.hasTileEntity(wood) || !(item instanceof ItemBlock)
            || !type.identity.equals(Item.itemRegistry.getNameForObject(item)) || item.getMetadata(wood) != wood
            || type.wood(observe(wood, empty)) < 0) return "家具实体或对应木种成品不可用";
        return "";
    }

    private int require(SemanticValue state) throws HostEncodingGap {
        String problem = problem(state);
        if (!problem.isEmpty()) throw new HostEncodingGap(problem);
        return encode(state);
    }

    @Override
    public List<Material> materials(Interpretation value) throws HostEncodingGap {
        return Collections.singletonList(new Material(type.identity, require(value.state), 1));
    }

    @Override
    public ConstructionData.Capability construction(ConstructionData.Capability delegate, ForgeBlockContent content) {
        return BuildingPlacement.wrap(delegate, content);
    }

    @Override
    public void writeTag(ForgeBlockContent content, Interpretation value, NBTTagCompound tag,
        SpatialTransform transform, long x, long y, long z) throws IOException {
        require(value.state);
        NBTTagCompound fresh = configured(type.angle(value.state), SemanticFields.flag(value.state, "top"));
        for (Object key : fresh.func_150296_c()) {
            String name = (String) key;
            if (!name.equals("x") && !name.equals("y") && !name.equals("z")) {
                tag.setTag(name, fresh.getTag(name));
            }
        }
    }

    @Override
    public boolean configure(TileEntity tile, NBTTagCompound tag, SemanticValue state, int metadata) throws IOException {
        if (require(state) != metadata || tile.getBlockMetadata() != metadata) {
            throw new HostEncodingGap("家具配置前木种与目标不符");
        }
        SemanticValue current = inspect(tile, metadata);
        if (!current.equals(observe(metadata, tag))) {
            throw new HostEncodingGap("家具配置快照与现场不符");
        }
        if (current.equals(state)) return false;
        tag.setInteger(angle, type.angle(state));
        if (type.kind == Kind.SHELF) tag.setBoolean("RendersTop", SemanticFields.flag(state, "top"));
        return true;
    }

    @Override
    public void afterConfiguration(TileEntity tile, SemanticValue state, int metadata, Object token) throws IOException {
        if (!state.equals(inspect(tile, tile.getBlockMetadata()))) {
            throw new HostEncodingGap("家具配置后实测状态不符");
        }
    }

    private SemanticValue inspect(TileEntity tile, int metadata) throws HostEncodingGap {
        if (!nativeTile(tile)) throw new HostEncodingGap("家具实体类型或槽数不符");
        NBTTagCompound tag = new NBTTagCompound();
        tile.writeToNBT(tag);
        SemanticValue measured = observe(metadata, tag);
        require(measured);
        return measured;
    }

    @Override
    public void checkRemoval(RestoreContext context) throws IOException {
        inspect(context.previous, context.previousMetadata);
    }

    @Override
    public Object beforeRestore(RestoreContext context) throws IOException {
        if (!context.target.state.equals(inspect(context.replacement, context.targetMetadata))) {
            throw new HostEncodingGap("家具恢复前实测状态不符");
        }
        return null;
    }

    @Override
    public long maximumRestoreWorkspaceBytes() {
        return maximumStateBytes();
    }
}
