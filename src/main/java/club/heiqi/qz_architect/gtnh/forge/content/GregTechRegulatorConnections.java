package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import net.minecraft.block.Block;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.ChunkPosition;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 原生流体管可因对面调节器而连通。挂拆和主体替换只在无需重建邻管连接时准入。 */
final class GregTechRegulatorConnections {
    private static final String REGULATOR = "gregtech.common.covers.CoverFluidRegulator";
    private GregTechRegulatorConnections() {}

    // 原生canConnect使用instanceof，不看盖板物品或蓝图profile。
    static boolean regulator(Class<?> type) { return ForgeGregTechMachines.inherits(type, REGULATOR); }

    // 未安装候选与新机另由真实格位入口负责，不通过getTileEntity触发补建。
    static boolean installed(TileEntity tile) {
        World world = tile.getWorldObj();
        int x = tile.xCoord, z = tile.zCoord;
        return world != null && world.getChunkProvider().chunkExists(x >> 4, z >> 4)
            && tile == tileAt(world.getChunkFromChunkCoords(x >> 4, z >> 4), x, tile.yCoord, z);
    }
    private static TileEntity tileAt(Chunk chunk, int x, int y, int z) {
        return chunk.chunkTileEntityMap.get(new ChunkPosition(x & 15, y, z & 15));
    }

    static void check(World world, int x, int y, int z, int sides) throws IOException {
        for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS)
            if ((sides & side.flag) != 0) checkSide(world, x, y, z, side);
    }

    static void checkSide(World world, int x, int y, int z, ForgeDirection side) throws IOException {
        if (world == null || world.isRemote) throw gap("调节器安装需要已绑定的服务端世界");
        x += side.offsetX;
        y += side.offsetY;
        z += side.offsetZ;
        if (y < 0 || y >= world.getHeight()) return;
        if (!world.getChunkProvider().chunkExists(x >> 4, z >> 4)) throw gap("调节器所在面邻区块未加载，无法核对流体管连接");
        Chunk chunk = world.getChunkFromChunkCoords(x >> 4, z >> 4);
        // World.getTileEntity会补建缺失方块实体，预检直接只读已加载区块的本地表。
        int localX = x & 15, localZ = z & 15;
        TileEntity neighbor = tileAt(chunk, x, y, z);
        if (neighbor == null || neighbor.isInvalid()) {
            if (ForgeGregTechMachines.HOST.equals(Block.blockRegistry.getNameForObject(chunk.getBlock(localX, y, localZ))))
                throw gap("调节器所在面GT主体缺少有效实体，无法核对流体管连接");
            return;
        }
        if (!GregTechPipeCoverHandling.isPipe(neighbor)) return;
        Object meta = GregTechCoverContent.invoke(neighbor, "getMetaTileEntity", new Class<?>[0]);
        if (meta == null || ForgeGregTechMachines.inherits(meta.getClass(), GregTechFluidPipeBinding.TYPE))
            throw gap("调节器所在面邻接GT流体管，尚未准入挂拆或完整替换");
    }

    private static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
