package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.Iterator;

import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;

import club.heiqi.qz_architect.core.capture.CaptureRequest;
import club.heiqi.qz_architect.platform.forge.construction.ForgeConstructionChunks;

/** 只在遇到频道后按区块预读选区内端点。与主捕获共用区块占用规则，不要求另一端已经加载。 */
public final class ChannelArea implements AutoCloseable {
    private final WorldServer world;
    private final CaptureRequest request;
    private final ForgeConstructionChunks chunks;
    private int x, z;
    private Iterator<?> tiles;

    public ChannelArea(WorldServer world, CaptureRequest request) {
        this.world = world;
        this.request = request;
        chunks = new ForgeConstructionChunks(world);
        x = Math.toIntExact(request.minX) >> 4;
        z = Math.toIntExact(request.minZ) >> 4;
    }

    public static boolean contains(CaptureRequest area, int x, int y, int z) {
        return x >= area.minX && x <= area.maxX && y >= area.minY && y <= area.maxY
            && z >= area.minZ && z <= area.maxZ;
    }

    public interface Observer {
        void inspect(TileEntity tile) throws IOException;
    }

    public boolean scan(long deadline, Observer observer) throws IOException {
        while (x <= request.maxX >> 4) {
            if (System.nanoTime() >= deadline) return false;
            if (tiles == null) {
                chunks.acquire(x << 4, z << 4);
                tiles = world.getChunkFromChunkCoords(x, z).chunkTileEntityMap.values().iterator();
            }
            while (tiles.hasNext()) {
                if (System.nanoTime() >= deadline) return false;
                TileEntity tile = (TileEntity) tiles.next();
                if (contains(request, tile.xCoord, tile.yCoord, tile.zCoord)) observer.inspect(tile);
            }
            close();
            if (z < request.maxZ >> 4) z++;
            else {
                z = Math.toIntExact(request.minZ) >> 4;
                x++;
            }
        }
        return true;
    }

    @Override public void close() {
        tiles = null;
        chunks.close();
    }
}
