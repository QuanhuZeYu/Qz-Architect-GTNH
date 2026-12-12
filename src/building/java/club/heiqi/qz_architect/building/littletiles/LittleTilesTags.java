package club.heiqi.qz_architect.building.littletiles;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;

import club.heiqi.qz_architect.building.littletiles.LittleTilesState.Box;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.instance.MaterialContainer;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap;
import club.heiqi.qz_architect.platform.forge.instance.ForgeStoredItems;

/** 仅处理 1.6.63 的独立长方体；不转存原生结构、切角或嵌套实体。 */
final class LittleTilesTags {
    private static final String TYPE = "LittleTilesTileEntity";
    private static final String[] BOUNDS = { "minX", "minY", "minZ", "maxX", "maxY", "maxZ" };

    private LittleTilesTags() {}

    static LittleTilesState read(NBTTagCompound data) throws HostEncodingGap {
        if (data == null || !TYPE.equals(data.getString("id")) || !data.hasKey("tilesCount", 3)) {
            throw new HostEncodingGap("微方块缺少载体或分件数量");
        }
        int count = data.getInteger("tilesCount");
        if (count <= 0 || count > LittleTilesState.MAX_BOXES) {
            throw new HostEncodingGap("微方块单格分件数量超出支持范围：" + count);
        }
        int fields = count + 2;
        for (String coordinate : new String[] { "x", "y", "z" }) {
            if (data.hasKey(coordinate, 3)) {
                fields++;
            }
        }
        if (data.func_150296_c().size() != fields) {
            throw new HostEncodingGap("微方块载体含额外状态");
        }
        List<Box> boxes = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            boxes.add(readBox(data.getCompoundTag("t" + i)));
        }
        LittleTilesState state = LittleTilesState.checked(boxes);
        if (state == null) {
            throw new HostEncodingGap("微方块材质无效、箱体越界或重叠");
        }
        return state;
    }

    private static Box readBox(NBTTagCompound tag) throws HostEncodingGap {
        if (tag.hasKey("isStructure") || tag.hasKey("main")) {
            throw new HostEncodingGap("微方块结构需要跨格恢复");
        }
        if (tag.hasKey("cutoutType") || tag.hasKey("disableCollision")) {
            throw new HostEncodingGap("微方块切角或特殊碰撞不能按普通成品安装");
        }
        String type = tag.getString("tID");
        boolean colored = "BlockTileColored".equals(type);
        if (!colored && !"BlockTileBlock".equals(type)) {
            throw new HostEncodingGap("微方块含嵌套实体或未知分件");
        }
        if (!tag.hasKey("block", 8) || !tag.hasKey("meta", 3) || !tag.hasKey("bSize", 3)
            || tag.getInteger("bSize") != 1 || colored && !tag.hasKey("color", 3)) {
            throw new HostEncodingGap("微方块分件材质、颜色或箱体数量无效");
        }
        int[] bounds = new int[BOUNDS.length];
        for (int i = 0; i < bounds.length; i++) {
            String key = "bBox0" + BOUNDS[i];
            if (!tag.hasKey(key, 3)) {
                throw new HostEncodingGap("微方块箱体坐标不完整");
            }
            bounds[i] = tag.getInteger(key);
        }
        Box box = new Box(tag.getString("block"), tag.getInteger("meta"),
            colored ? tag.getInteger("color") : null, bounds);
        if (!tag.equals(tile(box))) {
            throw new HostEncodingGap("微方块角点不一致或含额外状态");
        }
        return box;
    }

    private static NBTTagCompound tile(Box box) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("tID", box.color == null ? "BlockTileBlock" : "BlockTileColored");
        tag.setString("block", box.block);
        tag.setInteger("meta", box.meta);
        if (box.color != null) {
            tag.setInteger("color", box.color);
        }
        tag.setInteger("bSize", 1);
        tag.setInteger("cVecx", box.minX);
        tag.setInteger("cVecy", box.minY);
        tag.setInteger("cVecz", box.minZ);
        int[] bounds = { box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ };
        for (int i = 0; i < bounds.length; i++) {
            tag.setInteger("bBox0" + BOUNDS[i], bounds[i]);
        }
        return tag;
    }

    static void write(NBTTagCompound tag, LittleTilesState state) {
        tag.setString("id", TYPE);
        tag.setInteger("tilesCount", state.boxes.size());
        int index = 0;
        for (Box box : state.boxes) {
            tag.setTag("t" + index, tile(box));
            index++;
        }
    }

    static List<Material> products(Block block, LittleTilesState state) throws IOException {
        List<Material> products = new ArrayList<>(state.boxes.size());
        for (Box box : state.boxes) {
            // 原生 getDrop 保留角点和边界，另写尺寸。不能只按体积或材质抵扣。
            NBTTagCompound tag = tile(box);
            tag.setInteger("sizex", box.maxX - box.minX);
            tag.setInteger("sizey", box.maxY - box.minY);
            tag.setInteger("sizez", box.maxZ - box.minZ);
            ItemStack stack = new ItemStack(block, 1, 0);
            stack.setTagCompound(tag);
            MaterialContainer.Key key = ForgeStoredItems.key(stack);
            ItemStack restored = key == null ? null : ForgeStoredItems.restore(key, 1);
            if (restored == null || !ItemStack.areItemStacksEqual(stack, restored)) {
                throw new HostEncodingGap("微方块成品不能无损还原");
            }
            products.add(new Material(key.identity, key.damage, 1, key.tag()));
        }
        return products;
    }

    static NBTTagCompound snapshot(TileEntity tile) throws HostEncodingGap {
        return snapshot(tile, false);
    }

    // 新安装的容器允许暂时为空，现场观察和覆盖前核验仍要求完整的独立分件。
    static void prepare(TileEntity tile, NBTTagCompound fresh) throws HostEncodingGap {
        NBTTagCompound old = snapshot(tile, true);
        if (!old.equals(fresh)) throw new HostEncodingGap("微方块配置前现场已变化");
        int count = old.getInteger("tilesCount");
        if (count == 0) {
            if (!TYPE.equals(old.getString("id")) || !old.hasKey("tilesCount", 3)) {
                throw new HostEncodingGap("无法识别微方块空载体");
            }
            for (Object key : old.func_150296_c()) {
                if (!"id".equals(key) && !"x".equals(key) && !"y".equals(key) && !"z".equals(key)
                    && !"tilesCount".equals(key)) throw new HostEncodingGap("微方块空载体含额外状态");
            }
        } else {
            read(old);
            for (int i = 0; i < count; i++) fresh.removeTag("t" + i);
        }
    }

    private static NBTTagCompound snapshot(TileEntity tile, boolean allowEmpty) throws HostEncodingGap {
        if (tile == null || tile.isInvalid() || !tile.getClass().getName().equals(
            "com.creativemd.littletiles.common.tileentity.TileEntityLittleTiles")) {
            throw new HostEncodingGap("微方块实体类型不符");
        }
        // 原生序列化会遍历所有分件；先按实时列表排除超量与嵌套实体。
        try {
            List<?> tiles = (List<?>) tile.getClass().getMethod("getTiles").invoke(tile);
            if (tiles == null || !allowEmpty && tiles.isEmpty() || tiles.size() > LittleTilesState.MAX_BOXES) {
                throw new HostEncodingGap("现场微方块分件数量超出支持范围");
            }
            for (Object part : tiles) {
                String type = part == null ? "" : part.getClass().getName();
                if (!type.equals("com.creativemd.littletiles.common.utils.LittleTileBlock")
                    && !type.equals("com.creativemd.littletiles.common.utils.LittleTileBlockColored")
                    || part.getClass().getField("isStructureBlock").getBoolean(part)) {
                    throw new HostEncodingGap("现场微方块含结构或特殊分件");
                }
            }
        } catch (ReflectiveOperationException failure) {
            throw new HostEncodingGap("微方块现场接口不可用");
        }
        NBTTagCompound tag = new NBTTagCompound();
        tile.writeToNBT(tag);
        return tag;
    }
}
