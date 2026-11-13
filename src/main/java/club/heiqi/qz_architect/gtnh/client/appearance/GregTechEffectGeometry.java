package club.heiqi.qz_architect.gtnh.client.appearance;

import net.minecraft.util.IIcon;
import club.heiqi.qz_architect.client.appearance.AppearanceMesh;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.client.appearance.VanillaGhostGeometry;
import club.heiqi.qz_architect.gtnh.client.model.ObjModel;

/** 模型中心是块中心；局部矩阵R之后应用世界带符号基底Q，反射同步调整面绕序。 */
final class GregTechEffectGeometry {
    private GregTechEffectGeometry() {}
    static final class Matrix {
        final double[] m = {1, 0, 0, 0, 1, 0, 0, 0, 1};
        Matrix scale(double scale) { for (int i = 0; i < 9; i++) m[i] *= scale; return this; }
        Matrix rotate(double degrees, double x, double y, double z) {
            double largest = Math.max(Math.abs(x), Math.max(Math.abs(y), Math.abs(z)));
            if (largest == 0 || degrees == 0) return this;
            x /= largest; y /= largest; z /= largest;
            double length = Math.sqrt(x * x + y * y + z * z);
            x /= length; y /= length; z /= length;
            double a = Math.toRadians(Math.IEEEremainder(degrees, 360)), c = Math.cos(a), s = Math.sin(a), d = 1 - c;
            double[] r = {c + x*x*d, x*y*d-z*s, x*z*d+y*s, y*x*d+z*s, c+y*y*d, y*z*d-x*s,
                z*x*d-y*s, z*y*d+x*s, c+z*z*d};
            double[] old = m.clone();
            for (int row = 0; row < 3; row++) for (int col = 0; col < 3; col++)
                m[row*3+col] = old[row*3] * r[col] + old[row*3+1] * r[3+col] + old[row*3+2] * r[6+col];
            return this;
        }
        double[] point(double x, double y, double z) {
            return new double[] {m[0]*x+m[1]*y+m[2]*z, m[3]*x+m[4]*y+m[5]*z, m[6]*x+m[7]*y+m[8]*z};
        }
    }
    private static final int[] NORMALS = {-2, 2, -3, 3, -1, 1};
    /** 只有固有上方的模型沿用同一面内对齐规则；轴选择仍由所属族解释。 */
    static int[] basis(String up) {
        switch (up) {
            case "up": return new int[] {1, 2, 3};
            case "down": return new int[] {1, -2, 3};
            case "north": return new int[] {1, 3, -2};
            case "south": return new int[] {1, -3, 2};
            case "west": return new int[] {-2, 1, 3};
            case "east": return new int[] {2, -1, 3};
            default: throw new VanillaBlockAppearance.Unavailable("GT模型固有上方不能映射真实几何：" + up);
        }
    }
    static int side(int[] basis, int sourceSide) {
        int normal = NORMALS[sourceSide];
        for (int world = 0; world < 3; world++) if (Math.abs(basis[world]) == Math.abs(normal)) {
            int target = (basis[world] < 0 ? -1 : 1) * (normal < 0 ? -1 : 1) * (world + 1);
            for (int side = 0; side < NORMALS.length; side++) if (NORMALS[side] == target) return side;
        }
        throw new IllegalStateException("GT模型基底未映射法线");
    }
    private static float coordinate(double value) {
        float result = (float) value;
        if (!Float.isFinite(result)) throw new VanillaBlockAppearance.Unavailable("GT模型顶点超出有限FLOAT坐标范围");
        return result;
    }
    static void append(AppearanceMesh.Builder out, AppearanceMesh mesh, int[] basis) {
        boolean mirror = reflected(basis);
        for (int face = 0; face < mesh.getQuadCount(); face++) for (int corner = 0; corner < 4; corner++) {
            int i = face * 4 + (mirror ? 3 - corner : corner);
            out.vertex(coordinate(.5 + Math.signum(basis[0]) * (mesh.get(i, Math.abs(basis[0]) - 1) - .5)),
                coordinate(.5 + Math.signum(basis[1]) * (mesh.get(i, Math.abs(basis[1]) - 1) - .5)),
                coordinate(.5 + Math.signum(basis[2]) * (mesh.get(i, Math.abs(basis[2]) - 1) - .5)),
                mesh.get(i, 3), mesh.get(i, 4), mesh.get(i, 5), mesh.get(i, 6), mesh.get(i, 7), mesh.get(i, 8));
        }
    }
    private static boolean reflected(int[] basis) {
        int parity = 1;
        for (int i = 0; i < 3; i++) {
            if (basis[i] < 0) parity = -parity;
            for (int j = i + 1; j < 3; j++) if (Math.abs(basis[i]) > Math.abs(basis[j])) parity = -parity;
        }
        return parity < 0;
    }
    static void append(AppearanceMesh.Builder out, AppearanceMesh mesh, Matrix matrix, int[] basis) {
        boolean mirror = reflected(basis);
        for (int face = 0; face < mesh.getQuadCount(); face++) for (int corner = 0; corner < 4; corner++) {
            int index = face*4 + (mirror ? 3-corner : corner);
            double[] p = matrix.point(mesh.get(index, 0)-.5, mesh.get(index, 1)-.5, mesh.get(index, 2)-.5);
            out.vertex(coordinate(.5 + Math.signum(basis[0])*p[Math.abs(basis[0])-1]),
                coordinate(.5 + Math.signum(basis[1])*p[Math.abs(basis[1])-1]),
                coordinate(.5 + Math.signum(basis[2])*p[Math.abs(basis[2])-1]),
                mesh.get(index, 3), mesh.get(index, 4), mesh.get(index, 5), mesh.get(index, 6), mesh.get(index, 7), mesh.get(index, 8));
        }
    }
    static void cube(AppearanceMesh.Builder out, IIcon[] icons, Matrix matrix, int[] basis, float tint) {
        cube(out, icons, matrix, basis, tint, false);
    }
    static void cube(AppearanceMesh.Builder out, IIcon[] icons, Matrix matrix, int[] basis, float tint, boolean directionalShade) {
        AppearanceMesh.Builder cube = AppearanceMesh.builder();
        for (int side = 0; side < 6; side++) {
            if (icons[side] == null) throw new VanillaBlockAppearance.Unavailable("GT特效立方体缺少当前图集面：" + side);
            float color = tint*(directionalShade ? VanillaGhostGeometry.shade(side) : 1);
            VanillaGhostGeometry.boundedFace(cube, side, icons[side], 0, 0, 0, 0, 0, 0, 1, 1, 1, color, color, color);
        }
        append(out, cube.build(), matrix, basis);
    }
    static void quad(AppearanceMesh.Builder out, IIcon icon, Matrix matrix, int[] basis, double[][] points,
        float red, float green, float blue, float alpha, boolean doubleSided) {
        AppearanceMesh.Builder raw = AppearanceMesh.builder();
        double[] us = {0, 0, 16, 16}, vs = {0, 16, 16, 0};
        for (int side = 0; side < (doubleSided ? 2 : 1); side++) for (int corner = 0; corner < 4; corner++) {
            int i = side == 0 ? corner : 3-corner;
            raw.vertex((float) points[i][0], (float) points[i][1], (float) points[i][2],
                icon.getInterpolatedU(us[i]), icon.getInterpolatedV(vs[i]), red, green, blue, alpha);
        }
        append(out, raw.build(), matrix, basis);
    }
    /** 原资产存在小数舍入越界；容许2e-5后钳制，真正的平铺UV不能直接采样相邻atlas区域。 */
    private static double uv(double value) {
        if (!Double.isFinite(value) || value < -2e-5 || value > 1+2e-5)
            throw new VanillaBlockAppearance.Unavailable("GT特效OBJ的UV超出当前atlas静态材质范围");
        return Math.max(0, Math.min(1, value));
    }
    /** 固定相机沿模型+Z、相位为0；按265 UV分区和稳定性重建盘/视界的静态几何。 */
    static void blackhole(AppearanceMesh.Builder out, ObjModel model, IIcon icon, int[] basis, double stability) {
        // 原序预检保持首错，成功后才输出；有限FLOAT的平方和在DOUBLE内，零长等价于三坐标全零。
        for (int face = 0; face < model.faceCount(); face++) for (int corner = 0; corner < 4; corner++) {
            int i = Math.min(corner, model.vertices(face)-1);
            uv(model.texture(face, i, 0));
            uv(model.texture(face, i, 1));
            if (model.coordinate(face, i, 0) == 0 && model.coordinate(face, i, 1) == 0 && model.coordinate(face, i, 2) == 0)
                throw new VanillaBlockAppearance.Unavailable("GT黑洞模型含无法解释的零长度变形顶点");
        }
        boolean mirror = reflected(basis);
        double blend = Math.sqrt(stability);
        Matrix frontRotation = new Matrix().rotate(0, 1, 0, 0);
        Matrix bottomRotation = new Matrix().rotate(-90, 1, 0, 0);
        Matrix backRotation = new Matrix().rotate(90, 1, 0, 0);
        for (int face = 0; face < model.faceCount(); face++) for (int corner = 0; corner < 4; corner++) {
            int i = Math.min(mirror ? 3-corner : corner, model.vertices(face)-1);
            double x = model.coordinate(face, i, 0), y = model.coordinate(face, i, 1), z = model.coordinate(face, i, 2);
            double u = uv(model.texture(face, i, 0)), v = 1-uv(model.texture(face, i, 1));
            double length = Math.sqrt(x*x+y*y+z*z);
            double strength = length > 2.6 ? stability : 1;
            double scale = Math.max(((length-2.6)*strength+2.6)/length, .1)*.5;
            boolean disk = Math.abs(v-.5) > .245;
            boolean back = Math.abs(u-.5) > .245 && disk;
            boolean front = Math.abs(u-.5) < .255 && disk;
            boolean bottom = v < .5 && back;
            // GLSL原函数按列构造旋转矩阵；固定+Z相机时为+X/-X的四分之一转。
            double[] point = (front ? frontRotation : bottom ? bottomRotation : backRotation).point(x*scale, y*scale, z*scale);
            boolean tinted = disk || (v > .66 && !disk);
            float red = tinted ? (float) (.4+.6*blend) : 1;
            float green = tinted ? (float) (.85*blend) : 1;
            float blue = tinted ? (float) (.043*blend) : 1;
            // 保留原raw网格写入时的FLOAT舍入，再按块中心应用带符号基底。
            point[0] = (float) point[0]+.5f;
            point[1] = (float) point[1]+.5f;
            point[2] = (float) point[2]+.5f;
            out.vertex(coordinate(.5 + Math.signum(basis[0])*(point[Math.abs(basis[0])-1]-.5)),
                coordinate(.5 + Math.signum(basis[1])*(point[Math.abs(basis[1])-1]-.5)),
                coordinate(.5 + Math.signum(basis[2])*(point[Math.abs(basis[2])-1]-.5)),
                icon.getInterpolatedU(u*16), icon.getInterpolatedV(v*16), red, green, blue, 1);
        }
    }
    static void obj(AppearanceMesh.Builder out, ObjModel model, IIcon icon, Matrix matrix, int[] basis,
        float red, float green, float blue, float alpha) {
        // 整份模型的UV原本先于变换坐标和输出预算检查，预检沿原面/角顺序保留这一边界。
        for (int face = 0; face < model.faceCount(); face++) {
            int vertices = model.vertices(face);
            if (vertices != 3 && vertices != 4) throw new VanillaBlockAppearance.Unavailable("GT特效共享OBJ快照面型无效");
            for (int corner = 0; corner < 4; corner++) {
                int i = Math.min(corner, vertices - 1);
                uv(model.texture(face, i, 0));
                uv(model.texture(face, i, 1));
            }
        }
        boolean mirror = reflected(basis);
        for (int face = 0; face < model.faceCount(); face++) for (int corner = 0; corner < 4; corner++) {
            int i = Math.min(mirror ? 3-corner : corner, model.vertices(face)-1);
            // FLOAT中心化的舍入属于原网格合同，不能直接把原OBJ坐标交给矩阵。
            float x = model.coordinate(face, i, 0)+.5f, y = model.coordinate(face, i, 1)+.5f, z = model.coordinate(face, i, 2)+.5f;
            double[] point = matrix.point(x-.5, y-.5, z-.5);
            // OBJ 的V向上，方块atlas原图的V向下；PNG由资源包提供。
            out.vertex(coordinate(.5 + Math.signum(basis[0])*point[Math.abs(basis[0])-1]),
                coordinate(.5 + Math.signum(basis[1])*point[Math.abs(basis[1])-1]),
                coordinate(.5 + Math.signum(basis[2])*point[Math.abs(basis[2])-1]),
                icon.getInterpolatedU(uv(model.texture(face, i, 0))*16),
                icon.getInterpolatedV((1-uv(model.texture(face, i, 1)))*16), red, green, blue, alpha);
        }
    }
}
