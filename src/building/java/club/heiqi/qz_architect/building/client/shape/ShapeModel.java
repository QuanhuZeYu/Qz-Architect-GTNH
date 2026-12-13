package club.heiqi.qz_architect.building.client.shape;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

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

    private final Face[] faces;
    private final int triangleCount;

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
        this.faces = faces;
        triangleCount = triangles;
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
        if (triangleCount > maximumFaces) {
            throw new BudgetUnavailable("建筑形状需要 " + triangleCount + " 个面");
        }
        ShapeMesh mesh = new ShapeMesh(state, maximumFaces);
        for (Face face : faces) {
            for (int[] triangle : face.triangles) {
                mesh.triangle(face.texture, face.vertices[triangle[0]], face.vertices[triangle[1]],
                    face.vertices[triangle[2]]);
            }
        }
        return mesh.build();
    }
}
