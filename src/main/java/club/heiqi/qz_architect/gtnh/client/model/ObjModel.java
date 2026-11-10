package club.heiqi.qz_architect.gtnh.client.model;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import net.minecraft.client.resources.IResourceManager;
import net.minecraft.util.ResourceLocation;

/** 资源阶段解析的有界CPU模型；不保存宿主模型、材质对象或图形句柄。 */
public final class ObjModel {
    private static final int MAX_CHARS = 8 * 1024 * 1024, MAX_POINTS = 262144, MAX_FACES = 131072, MAX_POLYGON = 256;
    private final List<Face> faces;
    private ObjModel(List<Face> faces) { this.faces = Collections.unmodifiableList(faces); }
    public int faceCount() { return faces.size(); }
    public String material(int face) { return faces.get(face).material; }
    public int vertices(int face) { return faces.get(face).points.length / 3; }
    public float coordinate(int face, int vertex, int axis) { return faces.get(face).points[vertex * 3 + axis]; }
    public float texture(int face, int vertex, int axis) { return faces.get(face).uv[vertex * 2 + axis]; }

    /** 调用方只在资源加载阶段读取IResourceManager，渲染编译直接消费不可变快照。 */
    public static ObjModel load(IResourceManager manager, ResourceLocation source) throws IOException {
        try (Reader reader = new InputStreamReader(manager.getResource(source).getInputStream(), StandardCharsets.UTF_8)) { return parse(reader); }
    }
    public static ObjModel parse(Reader source) throws IOException {
        List<float[]> positions = new ArrayList<>(), textures = new ArrayList<>();
        List<Face> faces = new ArrayList<>();
        String material = "";
        int consumed = 0, lineNumber = 0, normals = 0;
        // 按字符读取并在readLine前限额，避免损坏资源的一条超长行先分配无界字符串。
        BufferedReader input = new BufferedReader(source);
        StringBuilder line = new StringBuilder();
        int code;
        while ((code = input.read()) != -1) {
            if (++consumed > MAX_CHARS) throw new IOException("OBJ资源超过8Mi字符");
            if (code != '\n') {
                if (line.length() >= 65536) throw new IOException("OBJ单行超过65536字符");
                line.append((char) code); continue;
            }
            String text = line.toString(); line.setLength(0); lineNumber++;
            Parsed parsed = line(text, material, positions, textures, normals, faces, lineNumber);
            material = parsed.material; normals = parsed.normals;
        }
        if (line.length() != 0) line(line.toString(), material, positions, textures, normals, faces, ++lineNumber);
        if (faces.isEmpty()) throw new IOException("OBJ没有可呈现面");
        return new ObjModel(faces);
    }
    private static Parsed line(String line, String material, List<float[]> positions, List<float[]> textures, int normals,
        List<Face> faces, int number) throws IOException {
        int comment = line.indexOf('#'); if (comment >= 0) line = line.substring(0, comment);
        String trimmed = line.trim();
        if (trimmed.isEmpty()) return new Parsed(material, normals);
        String[] fields = trimmed.split("\\s+");
        try {
            switch (fields[0]) {
                case "v":
                    if (fields.length < 4 || positions.size() >= MAX_POINTS) throw new IOException("OBJ顶点缺失或超过额度");
                    positions.add(new float[] { scalar(fields[1]), scalar(fields[2]), scalar(fields[3]) }); break;
                case "vt":
                    if (fields.length < 3 || textures.size() >= MAX_POINTS) throw new IOException("OBJ纹理坐标缺失或超过额度");
                    textures.add(new float[] { scalar(fields[1]), scalar(fields[2]) }); break;
                case "vn":
                    if (fields.length != 4 || ++normals > MAX_POINTS) throw new IOException("OBJ法线缺失或超过额度");
                    scalar(fields[1]); scalar(fields[2]); scalar(fields[3]); break;
                case "usemtl":
                    if (fields.length != 2 || fields[1].length() > 256) throw new IOException("OBJ材质名无效");
                    material = fields[1]; break;
                case "f":
                    int count = fields.length - 1;
                    if (count < 3 || count > MAX_POLYGON) throw new IOException("OBJ多边形顶点数量超出3..256");
                    int[][] refs = new int[count][];
                    for (int i = 0; i < count; i++) {
                        String[] ref = fields[i + 1].split("/", -1);
                        if (ref.length < 2 || ref.length > 3 || ref[1].isEmpty()) throw new IOException("OBJ面缺少UV");
                        refs[i] = new int[] { index(ref[0], positions.size()), index(ref[1], textures.size()) };
                        if (ref.length == 3 && !ref[2].isEmpty()) index(ref[2], normals);
                    }
                    if (count <= 4) append(faces, material, refs, positions, textures);
                    else {
                        if (count - 2 > MAX_FACES - faces.size()) throw new IOException("OBJ输出面超过131072额度");
                        float[][] polygon = new float[count][];
                        for (int i = 0; i < count; i++) {
                            float[] point = positions.get(refs[i][0]), uv = textures.get(refs[i][1]);
                            polygon[i] = new float[] { point[0], point[1], point[2], uv[0], uv[1] };
                        }
                        List<float[]> triangles = PolygonTriangulation.triangles(polygon, () -> !Thread.currentThread().isInterrupted());
                        for (int i = 0; i < triangles.size(); i += 4) {
                            float[] points = new float[9], uv = new float[6];
                            for (int v = 0; v < 3; v++) {
                                System.arraycopy(triangles.get(i + v), 0, points, v * 3, 3);
                                System.arraycopy(triangles.get(i + v), 3, uv, v * 2, 2);
                            }
                            faces.add(new Face(material, points, uv));
                        }
                    }
                    break;
                case "l":
                    // 265 blackhole含三条建模辅助线；自有表面网格与原表面绘制只消费f。
                    if (fields.length < 3 || fields.length > MAX_POLYGON + 1) throw new IOException("OBJ辅助线顶点数量无效");
                    for (int i = 1; i < fields.length; i++) index(fields[i].split("/", -1)[0], positions.size());
                    break;
                case "o": case "g": case "s": case "mtllib": break;
                default: throw new IOException("OBJ存在未声明指令：" + fields[0]);
            }
            return new Parsed(material, normals);
        } catch (NumberFormatException invalid) { throw new IOException("OBJ数值无效，行=" + number, invalid); }
    }
    private static float scalar(String text) throws IOException {
        float value = Float.parseFloat(text);
        if (!Float.isFinite(value)) throw new IOException("OBJ包含非有限数值");
        return value;
    }
    private static int index(String text, int size) throws IOException {
        int value = Integer.parseInt(text);
        long result = value > 0 ? (long) value - 1 : (long) size + value;
        if (value == 0 || result < 0 || result >= size) throw new IOException("OBJ索引超出已声明范围");
        return (int) result;
    }
    private static void append(List<Face> faces, String material, int[][] refs, List<float[]> positions, List<float[]> textures) throws IOException {
        if (faces.size() >= MAX_FACES) throw new IOException("OBJ输出面超过131072额度");
        float[] points = new float[refs.length * 3], uv = new float[refs.length * 2];
        for (int i = 0; i < refs.length; i++) {
            System.arraycopy(positions.get(refs[i][0]), 0, points, i * 3, 3);
            System.arraycopy(textures.get(refs[i][1]), 0, uv, i * 2, 2);
        }
        faces.add(new Face(material, points, uv));
    }
    private static final class Face {
        final String material;
        final float[] points, uv;
        Face(String material, float[] points, float[] uv) { this.material = material; this.points = points; this.uv = uv; }
    }
    private static final class Parsed {
        final String material; final int normals;
        Parsed(String material, int normals) { this.material = material; this.normals = normals; }
    }
}
