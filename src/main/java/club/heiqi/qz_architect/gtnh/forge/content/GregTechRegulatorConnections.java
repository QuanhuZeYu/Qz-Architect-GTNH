package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 原生流体管可因对面调节器而连通。挂拆和主体替换只在无需重建邻管连接时准入。 */
final class GregTechRegulatorConnections {
    private static final String REGULATOR = "gregtech.common.covers.CoverFluidRegulator";
    private GregTechRegulatorConnections() {}

    // 原生canConnect使用instanceof，不看盖板物品或蓝图profile。
    static boolean regulator(Class<?> type) { return ForgeGregTechMachines.inherits(type, REGULATOR); }

    static void check(World world, int x, int y, int z, int sides) throws IOException {
        for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS)
            if ((sides & side.flag) != 0) checkSide(world, x, y, z, side);
    }

    static void checkSide(World world, int x, int y, int z, ForgeDirection side) throws IOException {
        TileEntity neighbor = GregTechLoadedTiles.neighbor(world, x, y, z, side);
        if (!GregTechPipeCoverHandling.isPipe(neighbor)) return;
        Object meta = GregTechCoverContent.invoke(neighbor, "getMetaTileEntity", new Class<?>[0]);
        if (meta == null || ForgeGregTechMachines.inherits(meta.getClass(), GregTechFluidPipeBinding.TYPE))
            throw gap("调节器所在面邻接GT流体管，尚未准入挂拆或完整替换");
    }

    private static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
