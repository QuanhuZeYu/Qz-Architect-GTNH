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

/** 每次编译独占图集引用；局部坐标按安装基变换一次，横移不影响纹理。 */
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
    private static final class Lighting {
        private static final Lighting INSTANCE = new Lighting();
        private Field client;
        private Method emissive;
        private Throwable failure;

        private Lighting() {
            try {
                client = Class.forName("gcewing.architecture.ArchitectureCraft").getField("client");
                emissive = client.getType().getMethod("isBlockAndMetaEmissive", Block.class, int.class);
            } catch (ReflectiveOperationException | LinkageError missing) {
                failure = missing;
            }
        }

        boolean fullBright(Block block, int meta) {
            if (failure != null) throw new Unavailable("建筑工艺材质亮度接口不可用", failure);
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
            fullBright = Lighting.INSTANCE.fullBright(block, meta);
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
        float shade = surface.fullBright ? 1F : shades[face];
        output.vertex((float) (0.5 + right.offsetX * x + up.offsetX * y + back.offsetX * z),
            (float) (0.5 + right.offsetY * x + up.offsetY * y + back.offsetY * z),
            (float) (0.5 + right.offsetZ * x + up.offsetZ * y + back.offsetZ * z),
            surface.icon.getInterpolatedU(16 * u), surface.icon.getInterpolatedV(16 * v),
            surface.color[0] * shade, surface.color[1] * shade, surface.color[2] * shade, 1F);
    }
}
