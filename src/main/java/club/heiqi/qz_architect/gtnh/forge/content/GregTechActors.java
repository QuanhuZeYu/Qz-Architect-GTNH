package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.World;
import net.minecraftforge.common.util.FakePlayer;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** GT配置沿真实玩家操作；在线身份由世界维护，各族只指定操作所属世界。 */
final class GregTechActors {
    private GregTechActors() {}

    static EntityPlayerMP require(World world, EntityPlayer player) throws IOException {
        if (world == null || world.isRemote || !(player instanceof EntityPlayerMP) || player instanceof FakePlayer
            || player.worldObj != world || !player.isEntityAlive() || !world.playerEntities.contains(player))
            throw new ForgeBlockContent.HostEncodingGap("GT配置需要目标世界的真实在线玩家");
        return (EntityPlayerMP) player;
    }

    static EntityPlayerMP find(World world, UUID identity) throws IOException {
        if (world != null && identity != null) for (Object entry : world.playerEntities) {
            if (entry instanceof EntityPlayerMP && !(entry instanceof FakePlayer) && identity.equals(((EntityPlayer) entry).getUniqueID()))
                return require(world, (EntityPlayer) entry);
        }
        throw new ForgeBlockContent.HostEncodingGap("GT配置的真实操作者已失效");
    }
}
