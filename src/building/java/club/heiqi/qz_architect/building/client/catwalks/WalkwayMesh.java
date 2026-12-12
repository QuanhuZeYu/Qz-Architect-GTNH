package club.heiqi.qz_architect.building.client.catwalks;

import java.lang.reflect.Method;

import net.minecraft.block.Block;
import net.minecraft.util.IIcon;
import net.minecraftforge.common.util.ForgeDirection;

import club.heiqi.qz_architect.building.catwalks.CatwalkState;
import club.heiqi.qz_architect.client.appearance.AppearanceMesh;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance.Unavailable;
import club.heiqi.qz_architect.client.appearance.VanillaGhostGeometry;

/** 走道用整格薄面，笼梯内收一像素，出入口单独补齐到格边。 */
final class WalkwayMesh {

    private static final double RIM = 1.0 / 16;
    private static final double LIGHT_OFFSET = 1.0 / 1024;

    // 只缓存公开方法，不持有资源包重载前的图标。
    private static final ClassValue<Method> LIGHT = new ClassValue<Method>() {
        @Override
        protected Method computeValue(Class<?> type) {
            try {
                return type.getMethod("getLightIcon", int.class, int.class);
            } catch (NoSuchMethodException failure) {
                throw new Unavailable("缺少 Catwalks 灯带材质接口", failure);
            }
        }
    };

    private final AppearanceMesh.Builder output;
    private final Block block;
    private final CatwalkState state;
    private final double inset;
    private IIcon landingIcon;

    WalkwayMesh(AppearanceMesh.Builder output, Block block, CatwalkState state) {
        this.output = output;
        this.block = block;
        this.state = state;
        inset = state.ladder ? RIM : 0;
    }

    void draw(CatwalkAppearance.Neighborhood area, boolean terrain) {
        try {
            Method light = state.lights ? LIGHT.get(block.getClass()) : null;
            if (state.bottom && (!terrain || !area.solid(ForgeDirection.DOWN, 0, ForgeDirection.UP))) {
                surface(ForgeDirection.DOWN, light);
            }
            for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
                if (side.offsetY != 0) {
                    continue;
                }
                if (!state.open(side.ordinal())) {
                    if (state.ladder || !terrain || !area.solid(side, 0, side.getOpposite())) {
                        surface(side, light);
                    }
                } else if (state.ladder) {
                    landing(area, side);
                }
            }
        } catch (ReflectiveOperationException | LinkageError failure) {
            throw new Unavailable("Catwalks 附件材质接口不可用：" + state.identity, failure);
        }
    }

    private void surface(ForgeDirection side, Method light) throws ReflectiveOperationException {
        int face = side.ordinal();
        IIcon icon = block.getIcon(face, state.metadata);
        sheet(side, icon, false);
        if (light != null) {
            sheet(side, (IIcon) light.invoke(block, face, state.metadata), true);
        }
    }

    private void sheet(ForgeDirection side, IIcon icon, boolean light) {
        if (icon == null) {
            throw new Unavailable("缺少 Catwalks 面材质：" + state.identity);
        }
        boolean floor = side == ForgeDirection.DOWN;
        ForgeDirection axis = floor ? ForgeDirection.SOUTH : side;
        if (floor && state.ladder && ForgeDirection.getOrientation(state.direction).offsetX != 0) {
            axis = ForgeDirection.EAST;
        }
        for (int back = 0; back < 2; back++) {
            float shade = light ? 1 : VanillaGhostGeometry.shade(side.ordinal() ^ back);
            double shift = light ? (back == 0 ? LIGHT_OFFSET : -LIGHT_OFFSET) : 0;
            // 底面纹理纵轴向前，立面纵轴向下；外侧绕序相反。
            boolean forward = floor == (back == 0);
            for (int i = 0; i < 4; i++) {
                int corner = forward ? i : 3 - i;
                double u = corner == 1 || corner == 2 ? 1 - inset : inset;
                double edge = floor ? inset : 0;
                double v = corner < 2 ? edge : 1 - edge;
                double depth = floor ? v : 1 - inset + shift;
                double y = floor ? -shift : 1 - v;
                vertex(axis, u, depth, y, icon, u, v, shade);
            }
        }
    }

    private void landing(CatwalkAppearance.Neighborhood area, ForgeDirection side) throws ReflectiveOperationException {
        CatwalkState other = area.at(side, 0);
        ForgeDirection opposite = side.getOpposite();
        boolean connected = other != null && !other.column;
        if (connected && !other.open(opposite.ordinal())) {
            return;
        }
        boolean thin = connected && other.ladder;
        boolean floor = connected ? area.joinsFloor(other, side, opposite)
            : !area.solid(side, 0, opposite) && area.solid(side, -1, ForgeDirection.UP);
        if (landingIcon == null) {
            String field = state.tape ? "landing_tape" : "landing";
            landingIcon = (IIcon) block.getClass().getField(field).get(null);
            if (landingIcon == null) {
                throw new Unavailable("缺少 Catwalks 接驳材质：" + field);
            }
        }
        // 相接的两段窄笼各画自己的一半，宽走道则需要补到角点。
        if (floor && area.joinsFloor(state, ForgeDirection.UNKNOWN, side)
            && !area.solid(ForgeDirection.DOWN, 0, ForgeDirection.UP)) {
            strip(side, thin ? RIM : 0, thin ? 1 - RIM : 1, true);
        }
        ForgeDirection edge = side.offsetX == 0 ? ForgeDirection.WEST : ForgeDirection.NORTH;
        border(area, side, edge, other);
        border(area, side, edge.getOpposite(), other);
    }

    private void border(CatwalkAppearance.Neighborhood area, ForgeDirection side, ForgeDirection edge,
        CatwalkState other) {
        if (state.open(edge.ordinal())) {
            return;
        }
        // 只延长实际能接到的护栏：正邻、侧邻或斜邻的转角。
        if (!wall(other, edge)) {
            CatwalkState adjacent = area.at(edge, 0);
            if (!wall(adjacent, edge.getOpposite()) || wall(adjacent, side)) {
                CatwalkState diagonal = area.at(side, edge, 0);
                if (!wall(diagonal, side.getOpposite()) || wall(diagonal, edge.getOpposite())) {
                    return;
                }
            }
        }
        boolean high = side.offsetZ * edge.offsetX - side.offsetX * edge.offsetZ > 0;
        double along = high ? 1 - RIM : RIM;
        strip(side, along, along, false);
    }

    private static boolean wall(CatwalkState target, ForgeDirection face) {
        return target != null && !target.column && !target.open(face.ordinal());
    }

    private void strip(ForgeDirection axis, double start, double end, boolean floor) {
        for (int back = 0; back < 2; back++) {
            for (int i = 0; i < 4; i++) {
                int corner = back == 0 ? i : 3 - i;
                double along = corner == 1 || corner == 2 ? 1 : 0;
                double across = corner < 2 ? 0 : RIM;
                double y = floor ? 0 : 1 - along;
                double u = floor ? along : across;
                double v = floor ? across : along;
                vertex(axis, along == 0 ? start : end, 1 - across, y, landingIcon, u, v, 1);
            }
        }
    }

    /** 横坐标沿面切向，深度朝格外；内外两遍只倒转绕序，保持镂空纹理重合。 */
    private void vertex(ForgeDirection axis, double along, double depth, double y, IIcon icon, double u, double v,
        float shade) {
        double x = 0.5 + axis.offsetZ * (along - 0.5) + axis.offsetX * (depth - 0.5);
        double z = 0.5 - axis.offsetX * (along - 0.5) + axis.offsetZ * (depth - 0.5);
        output.vertex((float) x, (float) y, (float) z, icon.getInterpolatedU(u * 16), icon.getInterpolatedV(v * 16),
            shade, shade, shade, 1);
    }
}
