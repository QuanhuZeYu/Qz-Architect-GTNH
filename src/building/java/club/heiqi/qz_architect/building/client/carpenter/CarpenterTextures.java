package club.heiqi.qz_architect.building.client.carpenter;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;

import club.heiqi.qz_architect.building.carpenter.CarpenterMaterials;
import club.heiqi.qz_architect.building.carpenter.CarpenterSemantics;
import club.heiqi.qz_architect.building.carpenter.CarpenterState;
import club.heiqi.qz_architect.building.carpenter.CarpenterState.Part;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance.Unavailable;
import club.heiqi.qz_architect.client.appearance.VanillaGhostGeometry;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap;

/** 固定 3.7.3 的染料与表层装饰查询入口，图标由每次网格编译从当前图集获取。 */
final class CarpenterTextures {
    private final Method dyeColor;
    private final Method overlayType;
    private final Method overlayIcon;
    private final Method fullSide;

    CarpenterTextures() throws ReflectiveOperationException {
        Class<?> dye = Class.forName("com.carpentersblocks.util.handler.DyeHandler");
        Class<?> overlay = Class.forName("com.carpentersblocks.util.handler.OverlayHandler");
        dyeColor = dye.getMethod("getColor", ItemStack.class);
        overlayType = overlay.getMethod("getOverlayType", ItemStack.class);
        overlayIcon = overlay.getMethod("getOverlayIcon", overlayType.getReturnType(), int.class);
        fullSide = overlay.getMethod("coversFullSide", overlayType.getReturnType(), int.class);
    }

    static final class Surface {
        final IIcon base;
        final IIcon design;
        final IIcon overlay;
        final float[] color;
        final float[] overlayColor;

        Surface(IIcon base, IIcon design, IIcon overlay, int color, int overlayColor) {
            this.base = base;
            this.design = design;
            this.overlay = overlay;
            this.color = VanillaGhostGeometry.color(color);
            this.overlayColor = VanillaGhostGeometry.color(overlayColor);
        }
    }

    Surface surface(CarpenterState state, int slot, int side, boolean flat) {
        try {
            Part cover = state.cover(slot) == null ? state.cover(CarpenterState.BODY) : state.cover(slot);
            IIcon base;
            int color = 0xffffff;
            if (cover == null) {
                base = frame(state, flat);
            } else {
                Block block = Block.getBlockFromItem(CarpenterMaterials.stack(cover).getItem());
                if (block == null || block == Blocks.air) {
                    throw new Unavailable("缺少木匠覆盖方块：" + cover.item);
                }
                base = require(block.getIcon(side, cover.meta), cover.item);
                color = block.getRenderColor(cover.meta);
            }
            Part dye = state.dye(slot);
            if (dye != null) {
                color = (Integer) dyeColor.invoke(null, CarpenterMaterials.stack(dye));
            }
            String name = state.design(slot);
            IIcon design = name.isEmpty() ? null : sprite("designs/chisel/" + name);
            Part overlay = state.overlay(slot);
            IIcon icon = null;
            int tint = 0xffffff;
            if (overlay != null) {
                Object type = overlayType.invoke(null, CarpenterMaterials.stack(overlay));
                String kind = ((Enum<?>) type).name();
                if ("NONE".equals(kind)) {
                    throw new Unavailable("木匠表层装饰不可用：" + overlay.item);
                }
                icon = (IIcon) overlayIcon.invoke(null, type, side);
                // 草、雪等不包住底面；整面替换时不重复提交底层。
                if (icon != null) {
                    require(icon, overlay.item);
                    if ((Boolean) fullSide.invoke(null, type, side)) {
                        base = null;
                    }
                    if ("GRASS".equals(kind)) {
                        tint = Blocks.grass.getRenderColor(0);
                    } else if ("VINE".equals(kind)) {
                        tint = Blocks.vine.getRenderColor(0);
                    }
                }
            }
            return new Surface(base, design, icon, color, tint);
        } catch (HostEncodingGap | ReflectiveOperationException failure) {
            if (failure instanceof InvocationTargetException) {
                Throwable cause = failure.getCause();
                if (cause instanceof RuntimeException) {
                    throw (RuntimeException) cause;
                }
                if (cause instanceof Error) {
                    throw (Error) cause;
                }
            }
            throw new Unavailable("木匠装饰材质不可用，槽位：" + slot, failure);
        }
    }

    private static IIcon frame(CarpenterState state, boolean flat) {
        if (!CarpenterSemantics.SLOPE.equals(state.contract) || flat) {
            return sprite("general/quartered_frame");
        }
        if (state.shape >= 28 && state.shape < 44) {
            return sprite(state.faces(1) ? "slope/oblique_pos" : "slope/oblique_neg");
        }
        return sprite("general/full_frame");
    }

    private static IIcon sprite(String path) {
        String key = "CarpentersBlocks:" + path;
        return require(Minecraft.getMinecraft().getTextureMapBlocks().getAtlasSprite(key), key);
    }

    private static IIcon require(IIcon icon, String name) {
        if (icon == null || "missingno".equals(icon.getIconName())) {
            throw new Unavailable("木匠材质缺失：" + name);
        }
        return icon;
    }
}
