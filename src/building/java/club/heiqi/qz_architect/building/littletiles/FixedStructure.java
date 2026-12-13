package club.heiqi.qz_architect.building.littletiles;

import java.io.IOException;
import java.lang.reflect.Field;
import java.util.List;
import java.util.function.BooleanSupplier;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;

import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap;

/** LittleTiles 1.6.63 的固定结构连接。只允许主件按受控的两项表查找，避免从件查找失败时自删。 */
final class FixedStructure {
    private static final String TYPE = "com.creativemd.littletiles.common.structure.LittleFixedStructure";

    private FixedStructure() {}

    private static Object field(Object owner, String name) throws ReflectiveOperationException {
        return owner.getClass().getField(name).get(owner);
    }

    // 原生 getTiles() 会触发世界查找。只读阶段直接检查已加载表及待加载表，限制序列化遍历范围。
    static boolean bounded(Object part) throws ReflectiveOperationException {
        if (!Boolean.TRUE.equals(field(part, "isMainBlock"))) return field(part, "coord") != null;
        Object structure = field(part, "structure");
        if (structure == null || !TYPE.equals(structure.getClass().getName())
            || field(structure, "mainTile") != part || field(structure, "dropStack") != null) return false;
        Field loaded = structure.getClass().getSuperclass().getDeclaredField("tiles");
        loaded.setAccessible(true);
        List<?> tiles = (List<?>) loaded.get(structure);
        List<?> pending = (List<?>) field(structure, "tilesToLoad");
        int count = tiles == null ? 0 : tiles.size();
        return count <= 2 && (pending == null ? 0 : pending.size()) == 2 - count;
    }

    static TileEntity prepare(LittleTilesState target, int x, int y, int z) throws IOException {
        if (target.link == null) throw new HostEncodingGap("固定结构成员缺少引用");
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger("x", x);
        tag.setInteger("y", y);
        tag.setInteger("z", z);
        LittleTilesTags.write(tag, target);
        TileEntity tile = TileEntity.createAndLoadEntity(tag);
        if (!target.value().equals(LittleTilesTags.observe(tile).value()))
            throw new HostEncodingGap("固定结构离线读取结果与目标不符");
        return tile;
    }

    private static Object part(TileEntity tile) throws ReflectiveOperationException, IOException {
        List<?> parts = (List<?>) tile.getClass().getMethod("getTiles").invoke(tile);
        if (parts.size() != 1) throw new IOException("固定结构成员数量变化");
        return parts.get(0);
    }

    private static void requireLive(BooleanSupplier live) throws IOException {
        if (!live.getAsBoolean()) throw new IOException("建立固定结构引用期间现场或资格变化");
    }

    static void connect(TileEntity main, TileEntity member, BooleanSupplier live) throws IOException {
        LittleTilesState a = LittleTilesTags.observe(main);
        LittleTilesState b = LittleTilesTags.observe(member);
        FixedLink link = a.link;
        if (link == null || !link.main || !link.pointsTo(b) || !b.link.pointsTo(a)
            || main.xCoord + link.offset(1) != member.xCoord || main.yCoord + link.offset(2) != member.yCoord
            || main.zCoord + link.offset(3) != member.zCoord)
            throw new IOException("固定结构引用与目标坐标不符");
        try {
            Object first = part(main);
            Object second = part(member);
            Object structure = field(first, "structure");
            requireLive(live);
            Object loaded = structure.getClass().getMethod("loadTiles").invoke(structure);
            if (!Boolean.TRUE.equals(loaded) || field(structure, "tilesToLoad") != null
                || field(structure, "mainTile") != first || field(second, "structure") != structure)
                throw new IOException("固定结构主从件未连接");
            requireLive(live);
            LittleTilesBlocks.update(main);
            requireLive(live);
            LittleTilesBlocks.update(member);
            requireLive(live);
            if (part(main) != first || part(member) != second || field(first, "structure") != structure
                || field(second, "structure") != structure) throw new IOException("刷新后固定结构成员变化");
        } catch (ReflectiveOperationException failure) {
            throw new IOException("LittleTiles 固定结构接口不可用", failure);
        }
    }
}
