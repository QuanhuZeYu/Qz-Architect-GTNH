package club.heiqi.qz_architect.gtnh.forge.content.enderio.conduit;

import static club.heiqi.qz_architect.core.content.SemanticFields.get;
import static club.heiqi.qz_architect.core.content.SemanticFields.text;

import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import cpw.mods.fml.common.Loader;
import crazypants.enderio.conduit.ConnectionMode;
import crazypants.enderio.conduit.IConduit;

import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.enderio.conduit.ConduitKind;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap;

/** 两端都已到场时才约束管内连通，外部机器接面仍由原生逻辑决定。比较、接入准备和写后核验共用相同范围。 */
final class ConduitNeighbors {
    private final ConduitCatalog catalog;
    private final World world;
    private final int x;
    private final int y;
    private final int z;
    private final SemanticValue links;

    ConduitNeighbors(ConduitCatalog catalog, World world, int x, int y, int z, SemanticValue state) {
        this.catalog = catalog;
        this.world = world;
        this.x = x;
        this.y = y;
        this.z = z;
        links = get(get(state, "relations"), "conduits");
    }

    private IConduit neighbor(ConduitKind kind, ForgeDirection side) throws HostEncodingGap {
        int nx = x + side.offsetX;
        int ny = y + side.offsetY;
        int nz = z + side.offsetZ;
        // 合法边界外没有邻居；不为探测连接而加载额外区块。
        if (ny < 0 || ny >= world.getHeight() || nx < -30000000 || nx >= 30000000 || nz < -30000000 || nz >= 30000000)
            return null;
        if (!world.blockExists(nx, ny, nz)) throw new HostEncodingGap("导管接入所需邻域尚未就绪");
        if (world.getBlock(nx, ny, nz) != catalog.block) return null;
        TileEntity tile = world.getTileEntity(nx, ny, nz);
        if (tile == null || tile.isInvalid() || tile.getWorldObj() != world || !ConduitCatalog.TILE.equals(tile.getClass().getName()))
            throw new HostEncodingGap("邻接导管束已失效");
        return catalog.bundle.get(tile, catalog.base(kind));
    }

    private boolean connected(ConduitKind kind, ForgeDirection side) {
        return "conduit".equals(text(get(links, kind.family), ConduitCodec.name(side)));
    }

    int isolation(ConduitKind kind, IConduit fresh) throws HostEncodingGap {
        int mask = 0;
        for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
            IConduit other = neighbor(kind, side);
            if (other == null) continue;
            ForgeDirection opposite = side.getOpposite();
            // ME 原生加入会强制打开旧端口；不替玩家改写邻居的禁用面。
            if (kind == ConduitKind.ME && other.getConnectionMode(opposite) != ConnectionMode.IN_OUT) {
                throw new HostEncodingGap("接入 ME 导管会改变相邻导管的端口模式");
            }
            if (!connected(kind, side)) {
                mask |= side.flag;
            } else if (fresh != null) {
                // 原生 onAddedToBundle 询问已有邻管；有微型盖板模组时，此查询依赖尚未挂载的管束。
                if (Loader.isModLoaded("ImmibisMicroblocks") || !other.canConnectToConduit(opposite, fresh)) {
                    throw new HostEncodingGap("无法确认邻管可按目标接通：" + kind.family + "/" + side);
                }
            }
        }
        return mask;
    }

    void verify(ConduitKind kind, IConduit current) throws HostEncodingGap {
        for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
            IConduit other = neighbor(kind, side);
            if (other == null) continue;
            boolean expected = connected(kind, side);
            if (current.containsConduitConnection(side) != expected
                || other.containsConduitConnection(side.getOpposite()) != expected) {
                throw new HostEncodingGap("管束与相邻导管的双向连通状态不符：" + kind.family + "/" + side);
            }
        }
    }
}
