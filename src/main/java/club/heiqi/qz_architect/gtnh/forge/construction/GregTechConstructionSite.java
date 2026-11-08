package club.heiqi.qz_architect.gtnh.forge.construction;

import java.io.IOException;
import java.util.UUID;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Action;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 各GT施工动作共用现场读取；调用方按写入阶段重核权限并归属回执。 */
final class GregTechConstructionSite {
    private GregTechConstructionSite() {}

    static EntityPlayer player(WorldServer world, UUID actor) {
        for (Object candidate : world.playerEntities) if (candidate instanceof EntityPlayer) {
            EntityPlayer player = (EntityPlayer) candidate;
            if (!player.isDead && player.worldObj == world && actor.equals(player.getUniqueID())) return player;
        }
        return null;
    }

    static Interpretation observe(WorldServer world, int[] p, TileEntity tile, Action action, ForgeBlockContent content) throws IOException {
        String host = (String) Block.blockRegistry.getNameForObject(world.getBlock(p[0], p[1], p[2]));
        return content.observeContent(host, world.getBlockMetadata(p[0], p[1], p[2]), tile, action.target.interpretation);
    }

    /** 普通GT机器的privateAccess合同；管道权限由所属动作保持独立判定。 */
    static boolean owner(TileEntity tile, UUID actor) throws ReflectiveOperationException {
        return !(Boolean) tile.getClass().getMethod("privateAccess").invoke(tile)
            || actor.equals(tile.getClass().getMethod("getOwnerUuid").invoke(tile));
    }
}
