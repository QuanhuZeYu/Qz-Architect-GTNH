package club.heiqi.qz_architect.building.carpenter;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.UUID;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap;

/** 只固定正式版的调用入口，开关、物品分类和玩家权限均在使用时询问原生实现。 */
final class CarpenterNative {
    private static final String ROOT = "com.carpentersblocks.";
    private final Method permission;
    private final Constructor<?> owner;
    private final Method setOwner;
    private final Method refresh;
    private final Field sideCovers;
    private final Field chisel;
    private final Field designs;
    private final Field[] enabled;
    private final Method[] accepts;

    enum Kind { COVER, DYE, OVERLAY, LIGHT }

    CarpenterNative() throws ReflectiveOperationException {
        Class<?> features = Class.forName(ROOT + "util.registry.FeatureRegistry");
        Class<?> properties = Class.forName(ROOT + "util.BlockProperties");
        Class<?> tile = Class.forName(ROOT + "tileentity.TEBase");
        Class<?> protection = Class.forName(ROOT + "util.protection.ProtectedObject");
        permission = Class.forName(ROOT + "util.protection.PlayerPermissions").getMethod("hasElevatedPermission",
            Class.forName(ROOT + "util.protection.IProtected"), EntityPlayer.class, boolean.class);
        owner = protection.getConstructor(EntityPlayer.class);
        setOwner = tile.getMethod("setOwner", protection);
        // 宿主在脱离世界时读 NBT，此时原生更新直接返回；挂载后补做同一次更新。
        refresh = tile.getDeclaredMethod("updateWorldAndLighting");
        refresh.setAccessible(true);
        sideCovers = features.getField("enableSideCovers");
        chisel = features.getField("enableChiselDesigns");
        designs = Class.forName(ROOT + "util.handler.DesignHandler").getField("listChisel");
        enabled = new Field[] { features.getField("enableCovers"), features.getField("enableDyeColors"),
            features.getField("enableOverlays"), features.getField("enableIllumination") };
        accepts = new Method[] { properties.getMethod("isCover", ItemStack.class),
            properties.getMethod("isDye", ItemStack.class, boolean.class),
            properties.getMethod("isOverlay", ItemStack.class), properties.getMethod("isIlluminator", ItemStack.class) };
    }

    void check(Kind kind, int side, ItemStack stack) throws HostEncodingGap {
        int index = kind.ordinal();
        try {
            if (!enabled[index].getBoolean(null)
                || kind == Kind.COVER && side < CarpenterState.BODY && !sideCovers.getBoolean(null)) {
                throw new HostEncodingGap("木匠装饰功能未开启：" + kind);
            }
            Object accepted = kind == Kind.DYE ? accepts[index].invoke(null, stack, false)
                : accepts[index].invoke(null, stack);
            if (!Boolean.TRUE.equals(accepted)) {
                throw new HostEncodingGap("木匠原生装饰槽不接受此物品：" + kind);
            }
        } catch (ReflectiveOperationException failure) {
            throw gap(failure);
        }
    }

    void checkDesign(String design) throws HostEncodingGap {
        try {
            if (!design.isEmpty() && (!chisel.getBoolean(null) || !((List<?>) designs.get(null)).contains(design))) {
                throw new HostEncodingGap("木匠雕刻图样不可用：" + design);
            }
        } catch (IllegalAccessException failure) {
            throw gap(failure);
        }
    }

    private static EntityPlayerMP player(World world, UUID actor) throws HostEncodingGap {
        if (world != null && !world.isRemote && actor != null) {
            for (Object entry : world.playerEntities) {
                if (entry instanceof EntityPlayerMP) {
                    EntityPlayerMP player = (EntityPlayerMP) entry;
                    if (player.worldObj == world && !player.isDead && actor.equals(player.getUniqueID())) {
                        return player;
                    }
                }
            }
        }
        throw new HostEncodingGap("木匠方块需要当前世界的在线施工作者");
    }

    void authorize(TileEntity tile, UUID actor) throws HostEncodingGap {
        if (!CarpenterTags.nativeTile(tile)) {
            throw new HostEncodingGap("无法核实木匠旧主体权限");
        }
        try {
            if (!Boolean.TRUE.equals(permission.invoke(null, tile, player(tile.getWorldObj(), actor), false))) {
                throw new HostEncodingGap("施工作者无权替换此木匠方块");
            }
        } catch (ReflectiveOperationException failure) {
            throw gap(failure);
        }
    }

    Object owner(World world, UUID actor) throws HostEncodingGap {
        try {
            return owner.newInstance(player(world, actor));
        } catch (ReflectiveOperationException failure) {
            throw gap(failure);
        }
    }

    void finish(TileEntity tile, CarpenterState expected, Object actor) throws HostEncodingGap {
        try {
            setOwner.invoke(tile, actor);
            refresh.invoke(tile);
            CarpenterTags.verify(tile, expected, actor.toString());
        } catch (ReflectiveOperationException failure) {
            throw gap(failure);
        }
    }

    private static HostEncodingGap gap(ReflectiveOperationException failure) {
        HostEncodingGap gap = new HostEncodingGap("木匠方块原生接口调用失败：" + failure);
        gap.initCause(failure);
        return gap;
    }
}
