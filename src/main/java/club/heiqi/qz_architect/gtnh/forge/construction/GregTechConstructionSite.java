package club.heiqi.qz_architect.gtnh.forge.construction;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;
import club.heiqi.qz_architect.core.construction.ConstructionCapability.Action;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 各GT施工动作共用材料比较与现场读取；调用方按写入阶段重核权限并归属回执。 */
final class GregTechConstructionSite {
    private GregTechConstructionSite() {}

    /** 按原顺序逐项比较完整材料及数量，不排序或归并。 */
    static boolean sameMaterials(List<Material> first, List<Material> second) {
        if (first.size() != second.size()) return false;
        for (int i = 0; i < first.size(); i++) {
            Material a = first.get(i), b = second.get(i);
            if (!a.identity.equals(b.identity) || a.damage != b.damage || a.count != b.count
                || !Arrays.equals(a.data(), b.data())) return false;
        }
        return true;
    }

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
