package club.heiqi.qz_architect.building.client.shape;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import net.minecraft.block.Block;
import net.minecraft.util.IIcon;
import net.minecraftforge.common.util.ForgeDirection;

import club.heiqi.qz_architect.building.shape.ShapeBlocks;
import club.heiqi.qz_architect.building.shape.ShapeState;
import club.heiqi.qz_architect.client.appearance.AppearanceMesh;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance.BudgetUnavailable;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance.Unavailable;
import club.heiqi.qz_architect.client.appearance.VanillaGhostGeometry;

/** 每次编译独占图集引用。横移只作用于位置，法线随安装基旋转。 */
final class ShapeMesh {
    private final AppearanceMesh.Builder output;
    private final ForgeDirection right;
    private final ForgeDirection up;
    private final ForgeDirection back;
    private final double shift;
    private final Surface base;
    private final Surface cover;
    private final float[] shades = new float[6];

    ShapeMesh(ShapeState state, int maximumFaces) {
        if (maximumFaces < 1) {
            throw new BudgetUnavailable("建筑形状暂无可用面额度");
        }
        output = AppearanceMesh.builder().limitQuads(maximumFaces);
        right = ForgeDirection.getOrientation(state.globalFace(5));
        up = ForgeDirection.getOrientation(state.globalFace(1));
        back = ForgeDirection.getOrientation(state.globalFace(3));
        shift = state.offsetX();
        for (int face = 0; face < shades.length; face++) {
            shades[face] = VanillaGhostGeometry.shade(state.globalFace(face));
        }
        base = new Surface(state.base, state.baseMeta);
        cover = state.secondary == null ? base : new Surface(state.secondary, state.secondaryMeta);
    }

    AppearanceMesh build() {
        return output.build();
    }

    static final class Point {
        final double x;
        final double y;
        final double z;

        Point(double x, double y, double z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }

    // 仅在发现原生异形方块并实际请求网格后加载可选客户端接口。
    private static final class Materials {
        private static final Materials INSTANCE = new Materials();
        private Field client;
        private Method emissive;
        private boolean flipBottom;
        private Throwable failure;

        private Materials() {
            try {
                client = Class.forName("gcewing.architecture.ArchitectureCraft").getField("client");
                emissive = client.getType().getMethod("isBlockAndMetaEmissive", Block.class, int.class);
                flipBottom = client.getType().getField("enabledHodgepodgeBottomFaceUVFix").getBoolean(null);
            } catch (ReflectiveOperationException | LinkageError missing) {
                failure = missing;
            }
        }

        boolean fullBright(Block block, int meta) {
            if (failure != null) throw new Unavailable("建筑工艺材质接口不可用", failure);
            try {
                Object owner = client.get(null);
                if (owner == null) throw new Unavailable("建筑工艺材质尚未就绪");
                return Boolean.TRUE.equals(emissive.invoke(owner, block, meta));
            } catch (ReflectiveOperationException error) {
                throw new Unavailable("无法解析建筑工艺材质亮度", error);
            }
        }
    }

    private static final class Surface {
        final IIcon icon;
        final float[] color;
        final boolean fullBright;

        Surface(String name, int meta) {
            Block block = ShapeBlocks.material(name);
            // 该版本按材料北面取单张图标，不按成品的世界朝向选面。
            icon = block == null ? null : block.getIcon(2, meta);
            if (icon == null || "missingno".equals(icon.getIconName())) {
                throw new Unavailable("缺少建筑材料图标：" + name + ":" + meta);
            }
            color = VanillaGhostGeometry.color(block.getRenderColor(meta));
            fullBright = Materials.INSTANCE.fullBright(block, meta);
        }
    }

    // 以局部投影面决定 UV；三角形重复末顶点，不增加另一张重叠面。
    void quad(int face, boolean secondary, Point a, Point b, Point c, Point d) {
        Surface surface = secondary ? cover : base;
        vertex(face, surface, a);
        vertex(face, surface, b);
        vertex(face, surface, c);
        vertex(face, surface, d);
    }

    private void vertex(int face, Surface surface, Point point) {
        double x = point.x - 0.5 + shift;
        double y = point.y - 0.5;
        double z = point.z - 0.5;
        double u = face < 4 ? point.x : point.z;
        if (face == 2 || face == 5) {
            u = 1 - u;
        }
        double v = face < 2 ? point.z : 1 - point.y;
        emit(surface, x, y, z, shades[face], -1, u, v);
    }

    // 偶数槽使用模型 UV，奇数槽按世界面投影。未装饰面时后两槽沿用主材。
    void modelQuad(int texture, double[] a, double[] b, double[] c, double[] d) {
        Surface surface = texture < 2 ? base : cover;
        boolean projected = (texture & 1) != 0;
        vertex(surface, projected, a);
        vertex(surface, projected, b);
        vertex(surface, projected, c);
        vertex(surface, projected, d);
    }

    private void vertex(Surface surface, boolean projected, double[] p) {
        double nx = right.offsetX * p[3] + up.offsetX * p[4] + back.offsetX * p[5];
        double ny = right.offsetY * p[3] + up.offsetY * p[4] + back.offsetY * p[5];
        double nz = right.offsetZ * p[3] + up.offsetZ * p[4] + back.offsetZ * p[5];
        float shade = (float) (nx * nx * VanillaGhostGeometry.shade(5)
            + ny * ny * VanillaGhostGeometry.shade(ny > 0 ? 1 : 0) + nz * nz * VanillaGhostGeometry.shade(3));
        int face = projected ? dominantFace(nx, ny, nz) : -1;
        emit(surface, p[0] + shift, p[1], p[2], shade, face, p[6], p[7]);
    }

    private static int dominantFace(double x, double y, double z) {
        if (Math.abs(y) >= Math.abs(x) && Math.abs(y) >= Math.abs(z)) {
            return y < 0 ? 0 : 1;
        }
        if (Math.abs(x) >= Math.abs(z)) {
            return x < 0 ? 4 : 5;
        }
        return z < 0 ? 2 : 3;
    }

    private void emit(Surface surface, double x, double y, double z, float light, int face, double u, double v) {
        double px = 0.5 + right.offsetX * x + up.offsetX * y + back.offsetX * z;
        double py = 0.5 + right.offsetY * x + up.offsetY * y + back.offsetY * z;
        double pz = 0.5 + right.offsetZ * x + up.offsetZ * y + back.offsetZ * z;
        if (face >= 0) {
            u = face < 4 ? px : pz;
            if (face == 2 || face == 5 || face == 0 && Materials.INSTANCE.flipBottom) {
                u = 1 - u;
            }
            v = face < 2 ? pz : 1 - py;
        }
        float shade = surface.fullBright ? 1F : light;
        output.vertex((float) px, (float) py, (float) pz,
            surface.icon.getInterpolatedU(16 * clampUV(u)),
            surface.icon.getInterpolatedV(16 * clampUV(v)),
            surface.color[0] * shade, surface.color[1] * shade, surface.color[2] * shade, 1F);
    }

    static double clampUV(double value) {
        return Math.max(0, Math.min(1, value));
    }
}
