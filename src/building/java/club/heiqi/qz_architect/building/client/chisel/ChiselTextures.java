package club.heiqi.qz_architect.building.client.chisel;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;

import club.heiqi.qz_architect.client.appearance.BlockAccess;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance.Unavailable;

/** 仅绑定 2.17.34 的公开变体和材质查询；图标及图集坐标只属于本次编译。 */
final class ChiselTextures {

    private final Method manager;
    private final Method type;
    private final Method icon;
    private final Field disabled;
    private final Field inside;
    private int flags;

    ChiselTextures() throws ReflectiveOperationException {
        Class<?> carvable = Class.forName("com.cricketcraft.chisel.api.ICarvable");
        Class<?> variation = Class.forName("com.cricketcraft.chisel.api.carving.IVariationInfo");
        Class<?> config = Class.forName("team.chisel.config.Configurations");
        manager = carvable.getMethod("getManager", int.class);
        type = variation.getMethod("getType");
        icon = variation.getMethod("getIcon", IBlockAccess.class, int.class, int.class, int.class, int.class);
        disabled = config.getField("disableCTM");
        inside = config.getField("connectInsideCTM");
        flags = readFlags();
    }

    Object variation(BlockAccess.State state) throws ReflectiveOperationException {
        if (state == null || !manager.getDeclaringClass().isInstance(state.block)) {
            throw new Unavailable("Chisel 变体无法映射到当前客户端方块");
        }
        Object value = manager.invoke(state.block, state.metadata);
        if (value == null) {
            throw new Unavailable("Chisel 变体缺失：" + state.metadata);
        }
        return value;
    }

    String type(Object variation) throws ReflectiveOperationException {
        Object value = type.invoke(variation);
        return value instanceof Enum<?> ? ((Enum<?>) value).name() : "CUSTOM";
    }

    private int readFlags() throws IllegalAccessException {
        return (disabled.getBoolean(null) ? 0 : 1) | (inside.getBoolean(null) ? 2 : 0);
    }

    // 与宿主的外观版本一起发布，编译分区时不再逐格反射读取配置。
    boolean publishResources() {
        try {
            int next = readFlags();
            if (next == flags) return false;
            flags = next;
            return true;
        } catch (IllegalAccessException failure) {
            throw new IllegalStateException("Chisel 已绑定的配置字段不可读", failure);
        }
    }

    boolean connected() {
        return (flags & 1) != 0;
    }

    boolean connectInside() {
        return (flags & 2) != 0;
    }

    IIcon face(Object variation, BlockAccess access, int x, int y, int z, int side)
        throws ReflectiveOperationException {
        return requireIcon((IIcon) icon.invoke(variation, access, x, y, z, side), side);
    }

    static IIcon requireIcon(IIcon result, int side) {
        if (result == null || "missingno".equals(result.getIconName())) {
            throw new Unavailable("Chisel 方块面材质缺失：" + side);
        }
        return result;
    }

    static IIcon connectedAtlas(IIcon base) {
        String name = base.getIconName() + "-ctm";
        TextureMap map = Minecraft.getMinecraft().getTextureMapBlocks();
        IIcon result = map == null ? null : map.getAtlasSprite(name);
        if (result == null || !name.equals(result.getIconName())) {
            throw new Unavailable("Chisel 连纹图集缺失：" + name);
        }
        return result;
    }

    static Unavailable unavailable(ReflectiveOperationException failure) {
        if (failure instanceof InvocationTargetException) {
            Throwable cause = failure.getCause();
            if (cause instanceof RuntimeException) {
                throw (RuntimeException) cause;
            }
            if (cause instanceof Error) {
                throw (Error) cause;
            }
        }
        return new Unavailable("Chisel 变体材质接口不可用", failure);
    }
}
