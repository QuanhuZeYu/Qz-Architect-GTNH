package club.heiqi.qz_architect.building.client.lighting;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemDye;
import net.minecraft.util.IIcon;

import club.heiqi.qz_architect.building.lighting.Lamp;
import club.heiqi.qz_architect.building.lighting.LightingBlocks;
import club.heiqi.qz_architect.building.lighting.LightingSemantics;
import club.heiqi.qz_architect.client.PreviewPart;
import club.heiqi.qz_architect.client.appearance.AppearanceMesh;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance.Unavailable;
import club.heiqi.qz_architect.client.appearance.VanillaGhostGeometry;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;

/** 只预览无外部信号时的灯面。电网和远程光源由安装现场决定。 */
public final class LightingAppearance implements VanillaBlockAppearance.Renderer {
    private final Lamp lamp;
    private final Block block;

    private LightingAppearance(Lamp lamp, Block block) {
        this.lamp = lamp;
        this.block = block;
    }

    public static void install(VanillaBlockAppearance models) {
        for (Lamp lamp : Lamp.values()) {
            Block block = LightingBlocks.block(lamp);
            if (block != null) {
                models.registry().register(lamp.identity, LightingSemantics.PROVIDER, null,
                    new LightingAppearance(lamp, block));
            }
        }
    }

    @Override
    public AppearanceMesh compile(PreviewPart part, PreviewPart.Cell cell, boolean terrain) {
        return compile(part, cell, terrain, Integer.MAX_VALUE);
    }

    @Override
    public AppearanceMesh compile(PreviewPart part, PreviewPart.Cell cell, boolean terrain, int maximumFaces) {
        Interpretation value = part.contentStates.get(new PreviewPart.Key(cell.x, cell.y, cell.z));
        if (value == null || !value.semanticComplete || !lamp.identity.equals(value.identity)) {
            throw new Unavailable("缺少完整灯具解释");
        }
        Lamp.State state = lamp.decode(value.state);
        if (state == null) throw new Unavailable("未知灯具姿态");
        AppearanceMesh.Builder output = AppearanceMesh.builder().limitQuads(maximumFaces);
        if (lamp == Lamp.CHANDELIER) {
            IIcon icon = block.getIcon(0, 0);
            VanillaGhostGeometry.quad(null, output, icon, new double[][] {
                { 0, 1, 0 }, { 0, 0, 0 }, { 1, 0, 1 }, { 1, 1, 1 } }, true);
            VanillaGhostGeometry.quad(null, output, icon, new double[][] {
                { 1, 1, 0 }, { 1, 0, 0 }, { 0, 0, 1 }, { 0, 1, 1 } }, true);
        } else {
            box(output, state);
        }
        return output.build();
    }

    private void box(AppearanceMesh.Builder output, Lamp.State state) {
        double[] min = { 0, 0, 0 };
        double[] max = { 1, 1, 1 };
        if (lamp == Lamp.TORCH) {
            inset(min, max, 0, 0.25);
            inset(min, max, 2, 0.25);
        } else if (lamp == Lamp.STRIP || lamp == Lamp.DISC) {
            int normal = state.facing < 2 ? 1 : state.facing < 4 ? 2 : 0;
            int length = "xyz".indexOf(Lamp.axis(state.facing, state.turned));
            double thickness = lamp == Lamp.DISC ? 0.05 : 0.1875;
            if ((state.facing & 1) == 0) min[normal] = 1 - thickness;
            else max[normal] = thickness;
            for (int axis = 0; axis < 3; axis++) {
                if (axis == normal) continue;
                if (lamp == Lamp.DISC) inset(min, max, axis, 0.35);
                else if (state.metadata == 0 && axis != length) inset(min, max, axis, 0.3125);
            }
        }
        float[] tint = VanillaGhostGeometry.color(state.dye == 16 ? 0xffffff : ItemDye.field_150922_c[15 - state.dye]);
        for (int side = 0; side < 6; side++) {
            boolean lens = lamp == Lamp.PANEL || lamp == Lamp.TORCH || side == state.facing;
            IIcon icon = icon(state, side);
            if (icon == null) throw new Unavailable("灯具纹理不可用：" + lamp.identity);
            float light = lens && (lamp == Lamp.TORCH || state.inverted && !state.electric && !lamp.flood())
                ? 1 : VanillaGhostGeometry.shade(side);
            if (lamp == Lamp.DISC && lens && (!state.inverted || state.electric)) light *= 0.45F;
            VanillaGhostGeometry.boundedFace(output, side, icon, 0, 0, 0, min[0], min[1], min[2], max[0], max[1],
                max[2], light * (lens ? tint[0] : 1), light * (lens ? tint[1] : 1), light * (lens ? tint[2] : 1));
        }
    }

    private IIcon icon(Lamp.State state, int side) {
        if (lamp == Lamp.PANEL) return block.getIcon(side, state.damage);
        if (lamp == Lamp.DISC) return block.getIcon(side == state.facing ? 1 : 2, 0);
        // 小灯仅提供实体渲染材质，使用已拼入方块图集的外壳与灯面。
        if (lamp == Lamp.STRIP) return (side == state.facing ? Blocks.quartz_block : Blocks.iron_block).getIcon(side, 0);
        return block.getIcon(side, lamp.flood() ? state.facing : 0);
    }

    private static void inset(double[] min, double[] max, int axis, double amount) {
        min[axis] = amount;
        max[axis] = 1 - amount;
    }
}
