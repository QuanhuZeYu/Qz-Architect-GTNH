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

/** 独立分件与固定结构共用箱体编码。只有结构主体携带引用，供料物品始终是独立分件。 */
final class LittleTilesTags {
    private static final String TYPE = "LittleTilesTileEntity";
    private static final String[] BOUNDS = { "minX", "minY", "minZ", "maxX", "maxY", "maxZ" };

    private LittleTilesTags() {}

    static LittleTilesState read(NBTTagCompound data) throws HostEncodingGap {
        return read(data, false);
    }

    static LittleTilesState read(NBTTagCompound data, boolean allowFixed) throws HostEncodingGap {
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
        FixedLink link = null;
        List<Box> boxes = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            NBTTagCompound part = data.getCompoundTag("t" + i);
            if (allowFixed && count == 1 && part.getBoolean("isStructure")) {
                // 只接受恰好一个箱体的两格结构，不复制结构栈、容器或第三方配置。
                if (part.hasKey("stack") || part.func_150296_c().size() > 32) {
                    throw new HostEncodingGap("固定结构含掉落栈或额外配置");
                }
                // 捕获调用者独立解码了本格，附件持有原始字节；直接移除已核对的键，不递归复制未知内容。
                link = extractLink(part);
            }
            boxes.add(readBox(part));
        }
        LittleTilesState state = LittleTilesState.checked(boxes, link);
        if (state == null) {
            throw new HostEncodingGap("微方块材质无效、箱体越界或重叠");
        }
        return state;
    }

    private static FixedLink extractLink(NBTTagCompound part) throws HostEncodingGap {
        boolean main = part.getBoolean("main");
        if (!part.hasKey("isStructure", 1) || part.getByte("isStructure") != 1) {
            throw new HostEncodingGap("微方块结构标记无效");
        }
        part.removeTag("isStructure");
        String prefix = "";
        if (main) {
            if (!part.hasKey("main", 1) || part.getByte("main") != 1 || !"fixed".equals(part.getString("id"))
                || !part.hasKey("count", 3) || part.getInteger("count") != 2) {
                throw new HostEncodingGap("仅支持相邻两格的固定结构");
            }
            part.removeTag("main");
            part.removeTag("id");
            part.removeTag("count");
            // 原生主表顺序不固定，按零偏移和自身最小角判定主项。
            String self = self(part, "i0") ? "i0" : "i1";
            if (!self(part, self)) throw new HostEncodingGap("固定结构缺少主件自身坐标");
            removePoint(part, self);
            prefix = "i0".equals(self) ? "i1" : "i0";
        }
        int axis = 0;
        for (int i = 0; i < 3; i++) {
            int delta = integer(part, prefix + "coord" + "XYZ".charAt(i));
            if (delta == 0) continue;
            if (axis != 0 || delta < -1 || delta > 1) throw new HostEncodingGap("固定结构成员不相邻");
            axis = delta * (i + 1);
        }
        FixedLink link = FixedLink.checked(main, axis, integer(part, prefix + "posx"),
            integer(part, prefix + "posy"), integer(part, prefix + "posz"));
        if (link == null) throw new HostEncodingGap("固定结构指针无效");
        removePoint(part, prefix);
        return link;
    }

    private static int integer(NBTTagCompound part, String key) throws HostEncodingGap {
        if (!part.hasKey(key, 3)) throw new HostEncodingGap("固定结构缺少整数坐标：" + key);
        return part.getInteger(key);
    }

    private static boolean self(NBTTagCompound part, String prefix) throws HostEncodingGap {
        for (int i = 0; i < 3; i++) {
            if (integer(part, prefix + "coord" + "XYZ".charAt(i)) != 0
                || integer(part, prefix + "pos" + "xyz".charAt(i)) != integer(part, "bBox0min" + "XYZ".charAt(i))) {
                return false;
            }
        }
        return true;
    }

    private static void removePoint(NBTTagCompound part, String prefix) throws HostEncodingGap {
        // 1.6.63 省略形状，1.6.67 用空复合表示普通箱体。非空形状不能按矩形安装。
        String shape = prefix + "coordCutout";
        if (part.hasKey(shape)) {
            if (!part.hasKey(shape, 10) || !part.getCompoundTag(shape).func_150296_c().isEmpty()) {
                throw new HostEncodingGap("固定结构引用了非矩形或无效的分件形状");
            }
            part.removeTag(shape);
        }
        for (int i = 0; i < 3; i++) {
            part.removeTag(prefix + "coord" + "XYZ".charAt(i));
            part.removeTag(prefix + "pos" + "xyz".charAt(i));
        }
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
            NBTTagCompound part = tile(box);
            if (state.link != null) writeLink(part, state.link, box);
            tag.setTag("t" + index, part);
            index++;
        }
    }

    private static void writeLink(NBTTagCompound part, FixedLink link, Box box) {
        part.setBoolean("isStructure", true);
        if (link.main) {
            part.setBoolean("main", true);
            part.setString("id", "fixed");
            part.setInteger("count", 2);
            point(part, "i0", null, box.minX, box.minY, box.minZ);
        }
        point(part, link.main ? "i1" : "", link, link.sourceX, link.sourceY, link.sourceZ);
    }

    private static void point(NBTTagCompound part, String prefix, FixedLink link, int x, int y, int z) {
        for (int i = 0; i < 3; i++) {
            part.setInteger(prefix + "coord" + "XYZ".charAt(i), link == null ? 0 : link.offset(i + 1));
        }
        part.setInteger(prefix + "posx", x);
        part.setInteger(prefix + "posy", y);
        part.setInteger(prefix + "posz", z);
    }

    private static void size(NBTTagCompound tag, String axis, int length, boolean byteSizes) throws HostEncodingGap {
        // 仅成品尺寸在旧版用 BYTE。角点、边界、颜色和材质仍沿用统一的 INT 编码。
        if (length <= 0 || byteSizes && length > Byte.MAX_VALUE) {
            throw new HostEncodingGap("微方块成品尺寸超出宿主可表示范围");
        }
        if (byteSizes) {
            tag.setByte(axis, (byte) length);
        } else {
            tag.setInteger(axis, length);
        }
    }

    static List<Material> products(Block block, LittleTilesState state, boolean byteSizes) throws IOException {
        List<Material> products = new ArrayList<>(state.boxes.size());
        for (Box box : state.boxes) {
            // 原生 getDrop 保留角点和边界，另写尺寸。不能只按体积或材质抵扣。
            NBTTagCompound tag = tile(box);
            size(tag, "sizex", box.maxX - box.minX, byteSizes);
            size(tag, "sizey", box.maxY - box.minY, byteSizes);
            size(tag, "sizez", box.maxZ - box.minZ, byteSizes);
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
        return snapshot(tile, false, false);
    }

    static LittleTilesState observe(TileEntity tile) throws HostEncodingGap {
        return read(snapshot(tile, false, true), true);
    }

    static boolean emptyCarrier(TileEntity tile) throws HostEncodingGap {
        NBTTagCompound tag = snapshot(tile, true, false);
        return tag.getInteger("tilesCount") == 0 && empty(tag);
    }

    private static boolean empty(NBTTagCompound tag) {
        if (!TYPE.equals(tag.getString("id")) || !tag.hasKey("tilesCount", 3)) return false;
        for (Object key : tag.func_150296_c()) {
            if (!"id".equals(key) && !"x".equals(key) && !"y".equals(key) && !"z".equals(key)
                && !"tilesCount".equals(key)) return false;
        }
        return true;
    }

    // 新安装的容器允许暂时为空，现场观察和覆盖前核验仍要求完整的独立分件。
    static void prepare(TileEntity tile, NBTTagCompound fresh) throws HostEncodingGap {
        NBTTagCompound old = snapshot(tile, true, false);
        if (!old.equals(fresh)) throw new HostEncodingGap("微方块配置前现场已变化");
        int count = old.getInteger("tilesCount");
        if (count == 0) {
            if (!empty(old)) throw new HostEncodingGap("无法识别微方块空载体");
        } else {
            read(old);
            for (int i = 0; i < count; i++) fresh.removeTag("t" + i);
        }
    }

    private static NBTTagCompound snapshot(TileEntity tile, boolean allowEmpty, boolean allowFixed) throws HostEncodingGap {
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
                    || part.getClass().getField("isStructureBlock").getBoolean(part)
                        && (!allowFixed || tiles.size() != 1 || !FixedStructure.bounded(part))) {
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
