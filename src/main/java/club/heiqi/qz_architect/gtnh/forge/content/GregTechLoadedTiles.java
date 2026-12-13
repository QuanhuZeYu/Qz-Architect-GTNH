package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import net.minecraft.block.Block;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.ChunkPosition;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** World.getTileEntity 会补建缺失实体；预检和延迟通知只读已加载区块的本地表。 */
final class GregTechLoadedTiles {
    private GregTechLoadedTiles() {}

    static boolean installed(TileEntity tile) {
        World world = tile.getWorldObj();
        int x = tile.xCoord, z = tile.zCoord;
        return world != null && world.getChunkProvider().chunkExists(x >> 4, z >> 4)
            && tile == tileAt(world.getChunkFromChunkCoords(x >> 4, z >> 4), x, tile.yCoord, z);
    }

    private static TileEntity tileAt(Chunk chunk, int x, int y, int z) {
        return chunk.chunkTileEntityMap.get(new ChunkPosition(x & 15, y, z & 15));
    }

    static TileEntity neighbor(World world, int x, int y, int z, ForgeDirection side) throws IOException {
        if (world == null || world.isRemote) throw new ForgeBlockContent.HostEncodingGap("管道连接检查需要服务端世界");
        x += side.offsetX;
        y += side.offsetY;
        z += side.offsetZ;
        if (y < 0 || y >= world.getHeight()) return null;
        if (!world.getChunkProvider().chunkExists(x >> 4, z >> 4))
            throw new ForgeBlockContent.HostEncodingGap("邻区块未加载，无法核对流体管连接：" + side);
        Chunk chunk = world.getChunkFromChunkCoords(x >> 4, z >> 4);
        TileEntity tile = tileAt(chunk, x, y, z);
        if (tile != null && !tile.isInvalid()) return tile;
        Block block = chunk.getBlock(x & 15, y, z & 15);
        if (ForgeGregTechMachines.HOST.equals(Block.blockRegistry.getNameForObject(block)))
            throw new ForgeBlockContent.HostEncodingGap("邻接 GT 主体缺少有效实体，无法核对流体管连接：" + side);
        return null;
    }
}
