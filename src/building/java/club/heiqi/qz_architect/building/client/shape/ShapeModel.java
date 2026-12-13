package club.heiqi.qz_architect.building.client.shape;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.resources.IResourceManager;
import net.minecraft.util.ResourceLocation;

import com.google.common.io.ByteStreams;
import com.google.gson.Gson;
import com.google.gson.TypeAdapter;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;

import club.heiqi.qz_architect.building.shape.ShapeState;
import club.heiqi.qz_architect.client.appearance.AppearanceMesh;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance.BudgetUnavailable;

/** .objson 的下标只在所属面内有效。保留局部顶点和原始绕序，资源快照不持有图标。 */
final class ShapeModel {
    private static final int MAX_BYTES = 1024 * 1024;
    private static final int MAX_TRIANGLES = 4096;
    private static final int MAX_VERTICES = 8192;
    private static final TypeAdapter<Geometry> FORMAT = new Gson().getAdapter(Geometry.class);

    private static final class Geometry {
        Face[] faces;
    }

    private static final class Face {
        int texture = -1;
        double[][] vertices;
        int[][] triangles;

        void validate() throws IOException {
            if (texture < 0 || texture > 3 || vertices == null || triangles == null || triangles.length == 0) {
                throw new IOException("无效的材质或面数据");
            }
            for (double[] vertex : vertices) {
                validateVertex(vertex);
            }
            for (int[] triangle : triangles) {
                if (triangle == null || triangle.length != 3) {
                    throw new IOException("三角形需要三个顶点");
                }
                for (int index : triangle) {
                    if (index < 0 || index >= vertices.length) {
                        throw new IOException("三角形顶点下标越界");
                    }
                }
            }
        }

        private static void validateVertex(double[] vertex) throws IOException {
            if (vertex == null || vertex.length != 8) {
                throw new IOException("顶点缺少坐标、法线或纹理坐标");
            }
            // 楼梯扶手与屋檐合法跨格，不能按方块边界裁剪。
            for (double value : vertex) {
                if (!Double.isFinite(value) || Math.abs(value) > 16) {
                    throw new IOException("顶点分量越界");
                }
            }
            double length = Math.sqrt(vertex[3] * vertex[3] + vertex[4] * vertex[4] + vertex[5] * vertex[5]);
            if (length == 0) {
                throw new IOException("顶点法线为零");
            }
            for (int i = 3; i <= 5; i++) {
                vertex[i] /= length;
            }
        }
    }

    /** 资源快照只保留提交顺序。独立三角形仍按原绕序重复末点。 */
    private static final class Quad {
        final int texture;
        final double[] a, b, c, d;

        Quad(int texture, double[] a, double[] b, double[] c, double[] d) {
            this.texture = texture;
            this.a = a;
            this.b = b;
            this.c = c;
            this.d = d;
        }
    }

    private final Quad[] quads;

    private ShapeModel(Face[] faces) throws IOException {
        int triangles = 0;
        int vertices = 0;
        for (Face face : faces) {
            if (face == null) {
                throw new IOException("缺少面数据");
            }
            face.validate();
            triangles += face.triangles.length;
            vertices += face.vertices.length;
            if (triangles > MAX_TRIANGLES || vertices > MAX_VERTICES) {
                throw new IOException("模型几何超出上限");
            }
        }
        // 输入上限始终按原始几何检查，压实只影响每次编译的面额度。
        List<Quad> output = new ArrayList<>(triangles);
        for (Face face : faces) {
            for (int i = 0; i < face.triangles.length; i++) {
                int[] first = face.triangles[i];
                Quad pair = i + 1 < face.triangles.length ? merge(face, first, face.triangles[i + 1]) : null;
                if (pair != null) {
                    output.add(pair);
                    i++;
                } else {
                    double[][] v = face.vertices;
                    output.add(new Quad(face.texture, v[first[0]], v[first[1]], v[first[2]], v[first[2]]));
                }
            }
        }
        quads = output.toArray(new Quad[output.size()]);
    }

    // 同面下标共享坐标、法线和 UV。沿反向公共边 AC 拼接 ACD 和 CAB，保留两侧绕序。
    private static Quad merge(Face face, int[] first, int[] second) {
        for (int i = 0; i < 3; i++) {
            int a = first[i], c = first[(i + 1) % 3];
            for (int j = 0; j < 3; j++) {
                if (second[j] != c || second[(j + 1) % 3] != a) continue;
                double[][] v = face.vertices;
                Quad quad = new Quad(face.texture, v[a], v[second[(j + 2) % 3]], v[c], v[first[(i + 2) % 3]]);
                return interpolates(quad) ? quad : null;
            }
        }
        return null;
    }

    /** GL_QUADS 可换对角线。只接受非退化平行四边形，且两条对角线中点的各项插值必须相同。 */
    private static boolean interpolates(Quad quad) {
        double[] a = quad.a, b = quad.b, c = quad.c, d = quad.d;
        boolean projected = (quad.texture & 1) != 0;
        double area = 0;
        for (int i = 0; i < 3; i++) {
            if (Math.abs(a[i] + c[i] - b[i] - d[i]) > 1e-10) return false;
            // 世界投影受安装方向、横移及 UV 钳制影响，每轴成对相等才能保证钳制后仍线性。
            if (projected && !(a[i] == b[i] && c[i] == d[i] || a[i] == d[i] && b[i] == c[i])) return false;
            int j = (i + 1) % 3;
            double cross = (c[i] - a[i]) * (d[j] - b[j]) - (c[j] - a[j]) * (d[i] - b[i]);
            area = Math.max(area, Math.abs(cross));
        }
        if (area < 1e-7) return false;
        // 明暗是旋转后法线的非线性函数。要求法线沿一组对边各自相同，世界投影则要求四点同向。
        boolean alongAB = sameNormal(a, b) && sameNormal(c, d);
        boolean alongAD = sameNormal(a, d) && sameNormal(b, c);
        if (projected) return alongAB && alongAD;
        if (!alongAB && !alongAD) return false;
        for (int i = 6; i < 8; i++) {
            double ac = ShapeMesh.clampUV(a[i]) + ShapeMesh.clampUV(c[i]);
            double bd = ShapeMesh.clampUV(b[i]) + ShapeMesh.clampUV(d[i]);
            if (Math.abs(ac - bd) > 1e-10) return false;
        }
        return true;
    }

    private static boolean sameNormal(double[] a, double[] b) {
        return a[3] == b[3] && a[4] == b[4] && a[5] == b[5];
    }

    static ShapeModel read(IResourceManager resources, ResourceLocation location) throws IOException {
        try (InputStream source = resources.getResource(location).getInputStream();
            InputStream limited = ByteStreams.limit(source, MAX_BYTES);
            JsonReader input = new JsonReader(new InputStreamReader(limited, StandardCharsets.UTF_8))) {
            Geometry geometry = FORMAT.read(input);
            if (input.peek() != JsonToken.END_DOCUMENT || source.read() != -1) {
                throw new IOException("模型超长或含多余数据");
            }
            if (geometry == null || geometry.faces == null || geometry.faces.length == 0) {
                throw new IOException("模型缺少面");
            }
            return new ShapeModel(geometry.faces);
        } catch (IllegalArgumentException | IllegalStateException | com.google.gson.JsonParseException invalid) {
            throw new IOException("模型格式错误", invalid);
        }
    }

    AppearanceMesh compile(ShapeState state, int maximumFaces) {
        if (quads.length > maximumFaces) {
            throw new BudgetUnavailable("建筑形状需要 " + quads.length + " 个面");
        }
        ShapeMesh mesh = new ShapeMesh(state, maximumFaces);
        for (Quad quad : quads) {
            mesh.modelQuad(quad.texture, quad.a, quad.b, quad.c, quad.d);
        }
        return mesh.build();
    }
}
