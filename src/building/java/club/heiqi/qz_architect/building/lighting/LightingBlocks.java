package club.heiqi.qz_architect.building.lighting;

import java.io.IOException;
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

import club.heiqi.qz_architect.building.material.BuildingPlacement;
import club.heiqi.qz_architect.building.material.MissingBuildingBlock;
import club.heiqi.qz_architect.core.construction.ConstructionData;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.ContentRegistry;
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

public final class LightingBlocks implements ForgeBlockContent.Adapter, ForgeSourceInput.SourceAdapter {
    private final LampTags tags;
    private final Block block;
    private final String version;

    private LightingBlocks(LampTags tags, Block block) {
        this.tags = tags;
        this.block = block;
        this.version = mod(tags.lamp).getVersion();
    }

    private static ModContainer mod(Lamp lamp) {
        return Loader.instance().getIndexedModList().get(lamp.identity.substring(0, lamp.identity.indexOf(':')));
    }

    public static Block block(Lamp lamp) {
        LampTags tags = LampTags.valueOf(lamp.name());
        ModContainer mod = mod(lamp);
        if (mod == null) return null;
        if (!tags.supportsVersion(mod.getVersion()) && !(mod.getSource() != null
            && "extrautilities-1.2.12.jar".equals(mod.getSource().getName()) && tags.supportsVersion("1.2.12"))) {
            return null;
        }
        Block block = (Block) Block.blockRegistry.getObject(lamp.identity);
        return block != null && lamp.identity.equals(Block.blockRegistry.getNameForObject(block))
            && tags.blockClass.equals(block.getClass().getName()) ? block : null;
    }

    public static synchronized void install() {
        for (LampTags tags : LampTags.values()) {
            String name = tags.lamp.identity;
            if (ForgeSourceInput.extension(name) != null || ForgeBlockContent.provider(name) != null) continue;
            Block block = block(tags.lamp);
            if (block == null) {
                MissingBuildingBlock.missing(name, LightingSemantics.PROVIDER);
                continue;
            }
            LightingBlocks adapter = new LightingBlocks(tags, block);
            ForgeSourceInput.register(name, LightingSemantics.PROVIDER, null, adapter);
            ForgeBlockContent.register(name, LightingSemantics.PROVIDER, null, adapter);
        }
    }

    public static void capture(ContentRegistry<VanillaCaptureAdapter.Capability> registry) {
        for (Lamp lamp : Lamp.values()) {
            String name = lamp.identity;
            if (registry.provider(name) != null) continue;
            ForgeSourceInput.SourceAdapter adapter = ForgeSourceInput.extension(name);
            if (!(adapter instanceof LightingBlocks)) continue;
            LightingBlocks source = (LightingBlocks) adapter;
            registry.register(name, LightingSemantics.PROVIDER, null, (cell, assembler) -> {
                SemanticValue value;
                if (!source.version.equals(cell.modVersion) || !source.tags.blockClass.equals(cell.implementation)) {
                    value = gap("灯具实现或发行版本不符");
                } else if (cell.relations != null || cell.observations != null || cell.inventorySlots > (lamp.flood() ? 1 : -1)) {
                    value = gap("灯具带有未声明的附加关系或容器");
                } else {
                    value = source.observe(cell.metadata, cell.nbt == null ? null : NbtSnapshot.decode(cell.nbt));
                }
                // 完整灯体语义不需要原始附件，避免携带所有者、光节点坐标或库存。
                return assembler.content(name, value);
            });
        }
    }

    private static SemanticValue gap(String reason) {
        return SemanticValue.properties(
            SemanticValue.property(ForgeSourceInput.COMPLETE, SemanticValue.bool(true)),
            SemanticValue.property("semantic_gap", SemanticValue.text(reason)));
    }

    @Override
    public boolean requiresFloor(Interpretation target) {
        return tags == LampTags.TORCH;
    }

    @Override
    public boolean requiresSource() {
        return false;
    }

    @Override
    public SemanticValue decode(String contract, int metadata) {
        return SemanticValue.properties(SemanticValue.property("lamp_meta", SemanticValue.intValue(metadata)));
    }

    @Override
    public SemanticValue extras(String contract, SemanticValue state, NBTTagCompound data, boolean captured,
        long x, long y, long z) {
        return observe(SemanticFields.integer(state, "lamp_meta", -1), data);
    }

    @Override
    public SemanticValue observe(int metadata, NBTTagCompound data) {
        try {
            return tags.read(metadata, data).value;
        } catch (HostEncodingGap missing) {
            return gap(missing.getMessage());
        }
    }

    @Override
    public Interpretation observe(ForgeBlockContent content, String identity, int metadata, TileEntity tile,
        Interpretation target) throws IOException {
        NBTTagCompound tag = null;
        if (tile != null && !tile.isInvalid() && tags.tileClass.equals(tile.getClass().getName())) {
            tag = new NBTTagCompound();
            tile.writeToNBT(tag);
        }
        ContentRecord record = new ContentRecord(new RecordRef(ContentRecord.ENTRY, 0), identity, observe(metadata, tag));
        return content.semantics().interpret(record, SpatialTransform.identity(1, 1, 1));
    }

    @Override
    public String problem(SemanticValue value) {
        int meta = encode(value);
        if (meta < 0) return "灯具型号或安装面无法表达";
        if (block(tags.lamp) != block || !block.hasTileEntity(meta)) return "灯具原生注册或实体能力已变化";
        Item item = Item.getItemFromBlock(block);
        if (!(item instanceof ItemBlock) || !tags.lamp.identity.equals(Item.itemRegistry.getNameForObject(item))) {
            return "缺少灯具成品：" + tags.lamp.identity;
        }
        return "";
    }

    private Lamp.State require(SemanticValue value) throws HostEncodingGap {
        String issue = problem(value);
        if (!issue.isEmpty()) throw new HostEncodingGap(issue);
        return tags.lamp.decode(value);
    }

    @Override
    public int encode(SemanticValue value) {
        Lamp.State state = tags.lamp.decode(value);
        return state == null ? -1 : tags.metadata(state);
    }

    @Override
    public List<Material> materials(Interpretation target) throws IOException {
        return require(target.state).products();
    }

    @Override
    public ConstructionData.Capability construction(ConstructionData.Capability delegate, ForgeBlockContent content) {
        return BuildingPlacement.wrap(delegate, content);
    }

    @Override
    public void writeTag(ForgeBlockContent content, Interpretation value, NBTTagCompound tag,
        SpatialTransform transform, long x, long y, long z) throws IOException {
        Lamp.State state = require(value.state);
        if (tags.lamp.flood()) {
            // 只恢复空载灯体，显式声明空槽，避免宿主在挂载前调用访问世界的原生库存接口。
            if (tag.hasKey("Items") && (!tag.hasKey("Items", 9)
                || ((NBTTagList) tag.getTag("Items")).tagCount() != 0)) {
                throw new HostEncodingGap("投光灯恢复不接收库存附件");
            }
            tag.setTag("Items", new NBTTagList());
        }
        tags.write(tag, state);
    }

    @Override
    public long maximumRestoreWorkspaceBytes() {
        return maximumStateBytes();
    }

    @Override
    public boolean acceptsRestoreMetadata(ForgeBlockContent.RestoreTarget target, int actual, TileEntity previous)
        throws IOException {
        return tags == LampTags.DISC && (actual == 0 || actual == 1)
            && tags.inspectIdle(previous, actual).value.equals(target.state);
    }

    @Override
    public Object beforeRestore(RestoreContext context) throws IOException {
        Lamp.State target = require(context.target.state);
        // 灯体不承接其他主体的库存。显式空槽不能使异类容器绕过原有保留检查。
        if (context.previous instanceof IInventory && (context.previousBlock != block
            || !tags.tileClass.equals(context.previous.getClass().getName()))) {
            throw new HostEncodingGap("灯具不能覆盖其他库存容器");
        }
        if (tags.lamp.flood()) {
            // FloodLights 序列化时读取槽位会刷新世界，只能挂载后回读。
            if (context.replacement == null || context.replacement.isInvalid()
                || !tags.tileClass.equals(context.replacement.getClass().getName())) {
                throw new HostEncodingGap("投光灯实体不符");
            }
        } else {
            tags.verify(context.replacement, context.targetMetadata, target);
        }
        return null;
    }

    @Override
    public void afterRestore(RestoreContext context, Object token) throws IOException {
        if (tags.lamp.flood()) tags.verify(context.replacement, context.targetMetadata, require(context.target.state));
    }

    @Override
    public void checkRemoval(RestoreContext context) throws IOException {
        tags.inspectIdle(context.previous, context.previousMetadata);
    }

    @Override
    public boolean configure(TileEntity tile, NBTTagCompound tag, SemanticValue value, int metadata) throws IOException {
        if (tile == null || !tags.tileClass.equals(tile.getClass().getName())) throw new HostEncodingGap("灯具实体不符");
        // 宿主已设置目标 metadata，大灯新实体仍朝南，原地转向时实体也仍保留旧方向。
        tags.read(metadata, tag, false);
        tags.checkIdle(tag);
        tags.write(tag, require(value));
        return true;
    }

    @Override
    public void afterConfiguration(TileEntity tile, SemanticValue value, int metadata, Object token) throws IOException {
        int actual = tile.getWorldObj().getBlockMetadata(tile.xCoord, tile.yCoord, tile.zCoord);
        tags.verify(tile, actual, require(value));
        if (tags == LampTags.DISC) {
            // 原地读入 NBT 不会刷新灯的红石缓存，交给原生下一刻按现场信号与供电重算。
            block.onNeighborBlockChange(tile.getWorldObj(), tile.xCoord, tile.yCoord, tile.zCoord, block);
        }
    }
}
