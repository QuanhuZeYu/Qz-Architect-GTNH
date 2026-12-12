package club.heiqi.qz_architect.building.shape;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;

import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap;

/** 1.12.19 的方块实体与锯台成品只有形状和主材相同，姿态、断连与副材由安装负责。 */
final class ShapeTags {

    private static final String TYPE = "gcewing.shape";
    private static final Set<String> KEYS = new HashSet<>(Arrays.asList(
        "id", "x", "y", "z", "Shape", "BaseName", "BaseData", "Name2", "Data2",
        "side", "turn", "offsetX", "Disconnected"));

    private ShapeTags() {}

    static boolean nativeTile(TileEntity tile) {
        return tile != null && "gcewing.architecture.common.tile.TileShape".equals(tile.getClass().getName());
    }

    static ShapeState read(NBTTagCompound tag) throws HostEncodingGap {
        if (tag == null || !TYPE.equals(tag.getString("id")) || !tag.hasKey("Shape", 3)
            || !tag.hasKey("BaseName", 8) || !tag.hasKey("BaseData", 3)) {
            throw new HostEncodingGap("建筑工艺异形块缺少完整形状或主材");
        }
        for (Object key : tag.func_150296_c()) {
            if (!KEYS.contains(key)) {
                throw new HostEncodingGap("建筑工艺异形块含未声明的附加字段：" + key);
            }
        }
        boolean secondary = tag.hasKey("Name2") || tag.hasKey("Data2");
        if (secondary && (!tag.hasKey("Name2", 8) || !tag.hasKey("Data2", 3))) {
            throw new HostEncodingGap("建筑工艺异形块副材数据不完整");
        }
        if (tag.hasKey("Disconnected") && !tag.hasKey("Disconnected", 3)) {
            throw new HostEncodingGap("建筑工艺断连标记类型无效");
        }
        return new ShapeState(tag.getInteger("Shape"), tag.getString("BaseName"), tag.getInteger("BaseData"),
            secondary ? tag.getString("Name2") : null, tag.getInteger("Data2"),
            optionalByte(tag, "side"), optionalByte(tag, "turn"), optionalByte(tag, "offsetX"),
            tag.getInteger("Disconnected"));
    }

    private static byte optionalByte(NBTTagCompound tag, String key) throws HostEncodingGap {
        if (tag.hasKey(key) && !tag.hasKey(key, 1)) {
            throw new HostEncodingGap("建筑工艺姿态字段类型无效：" + key);
        }
        return tag.getByte(key);
    }

    static void product(NBTTagCompound tag, ShapeState state) {
        tag.setInteger("Shape", state.shape);
        tag.setString("BaseName", state.base);
        tag.setInteger("BaseData", state.baseMeta);
    }

    static void write(NBTTagCompound tag, ShapeState state) {
        tag.setString("id", TYPE);
        product(tag, state);
        tag.setByte("side", (byte) state.side);
        tag.setByte("turn", (byte) state.turn);
        tag.setByte("offsetX", (byte) state.offset);
        tag.setInteger("Disconnected", state.disabledConnections);
        if (state.secondary == null) {
            tag.removeTag("Name2");
            tag.removeTag("Data2");
        } else {
            tag.setString("Name2", state.secondary);
            tag.setInteger("Data2", state.secondaryMeta);
        }
    }

    // 原生读取可能将未知编号回退为屋顶、缺失材质回退为木板，须从真实主体读回。
    static void verify(TileEntity tile, ShapeState expected) throws HostEncodingGap {
        if (!nativeTile(tile)) {
            throw new HostEncodingGap("建筑工艺异形块实体类型不符");
        }
        NBTTagCompound tag = new NBTTagCompound();
        tile.writeToNBT(tag);
        if (!expected.value().equals(read(tag).value())) {
            throw new HostEncodingGap("建筑工艺异形块原生读取结果与目标不符");
        }
    }
}
