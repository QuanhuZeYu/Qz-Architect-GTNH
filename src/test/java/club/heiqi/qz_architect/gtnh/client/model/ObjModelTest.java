package club.heiqi.qz_architect.gtnh.client.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.util.concurrent.CancellationException;

import org.junit.Test;

public class ObjModelTest {
    private static final String VERTICES = "v 0 0 0\nv 2 0 0\nv 0 3 0\n";
    private static final String TEXTURES = "vt 0 0\nvt 1 0\nvt 0 1\n";
    private static final String TRIANGLE = VERTICES + TEXTURES + "f 1/1 2/2 3/3\n";
    private static final String CONCAVE = "v 0 0 0\nv 2 0 0\nv 2 2 0\nv 1 1 0\nv 0 2 0\n"
        + "vt 0 0\nvt 1 0\nvt 1 1\nvt .5 .5\nvt 0 1\nf 1/1 2/2 3/3 4/4 5/5";

    @Test
    public void materialAndNormalStateSurviveCommentsCrLfAndFinalLine() throws Exception {
        String input = VERTICES + TEXTURES + "vn 0 0 1\nusemtl copper\nf 1/1/1 2/2/1 3/3/1\n"
            + "\n# 保留同一次解析的状态\nusemtl glass\nf -1/-1/-1 -2/-2/-1 -3/-3/-1";
        ObjModel model = parse(input.replace("\n", "\r\n"));
        assertEquals(2, model.faceCount());
        assertEquals("copper", model.material(0));
        assertEquals("glass", model.material(1));
        float[][] rows = {{0, 0, 0, 0, 0}, {2, 0, 0, 1, 0}, {0, 3, 0, 0, 1}};
        assertFace(model, 0, rows);
        assertFace(model, 1, new float[][] {rows[2], rows[1], rows[0]});

        assertEquals("", parse(TRIANGLE).material(0));
        problem("OBJ索引超出已声明范围", VERTICES + TEXTURES + "f 1/1/-1 2/2/-1 3/3/-1");
        assertEquals("copper", model.material(0));
        assertFace(model, 0, rows);
    }

    @Test
    public void quadKeepsFourVerticesOptionalNormalsAndAuxiliaryDialect() throws Exception {
        ObjModel model = parse(VERTICES + "v 0 0 4\n" + TEXTURES + "vt .25 .75\n"
            + "o shape\ng front\ns off\nmtllib unused.mtl\nl 1/ignored 2/ignored\n"
            + "f 1/1/ 2/2/ 3/3/ 4/4/ # 空法线合法");
        assertEquals(1, model.faceCount());
        assertFace(model, 0, new float[][] {
            {0, 0, 0, 0, 0}, {2, 0, 0, 1, 0}, {0, 3, 0, 0, 1}, {0, 0, 4, .25f, .75f}
        });
    }

    @Test
    public void concavePolygonPreservesAreaCoverageAndVertexUvPairs() throws Exception {
        ObjModel model = parse(CONCAVE);
        assertEquals(3, model.faceCount());
        double area = 0;
        float[][] original = {{0, 0}, {2, 0}, {2, 2}, {1, 1}, {0, 2}};
        for (int f = 0; f < model.faceCount(); f++) {
            assertEquals(3, model.vertices(f));
            double twiceArea = cross(model, f, model.coordinate(f, 2, 0), model.coordinate(f, 2, 1), 0, 1);
            assertTrue("每个三角面保持正向", twiceArea > 0);
            area += twiceArea / 2;
            for (int v = 0; v < 3; v++) {
                float x = model.coordinate(f, v, 0), y = model.coordinate(f, v, 1);
                boolean found = false;
                for (float[] point : original) if (x == point[0] && y == point[1]) found = true;
                assertTrue("输出顶点来自原多边形", found);
                assertEquals(0, model.coordinate(f, v, 2), 0);
                assertEquals(x / 2, model.texture(f, v, 0), 0);
                assertEquals(y / 2, model.texture(f, v, 1), 0);
            }
        }
        // 独立鞋带公式所得面积为3；覆盖验证不依赖耳切选择的对角线。
        assertEquals(3, area, 0);
        assertTrue(covered(model, .25, .5));
        assertTrue(covered(model, 1.75, .5));
        assertTrue(covered(model, .25, 1.5));
        assertTrue(covered(model, 1.75, 1.5));
        assertFalse(covered(model, 1, 1.75));
    }

    @Test
    public void numericFailuresKeepLineNumberCauseAndFiniteDomain() throws Exception {
        IOException badVertex = problem("OBJ数值无效，行=3", "# 注释\r\n\r\nv oops 0 0");
        assertTrue(badVertex.getCause() instanceof NumberFormatException);
        IOException badIndex = problem("OBJ数值无效，行=7", VERTICES + TEXTURES + "f 2147483648/1 2/2 3/3");
        assertTrue(badIndex.getCause() instanceof NumberFormatException);
        assertEquals(null, problem("OBJ包含非有限数值", "v NaN 0 0").getCause());
        problem("OBJ包含非有限数值", "vt 0 Infinity");
        problem("OBJ索引超出已声明范围", VERTICES + TEXTURES + "f -2147483648/1 2/2 3/3");
    }

    @Test
    public void faceValidationKeepsFirstReferenceFailure() throws Exception {
        String prefix = VERTICES + TEXTURES;
        problem("OBJ面缺少UV", prefix + "f oops//1 2/2 3/3");
        problem("OBJ索引超出已声明范围", prefix + "f 0/1 2// 3/3");
        problem("OBJ索引超出已声明范围", prefix + "f 1/0 2/2 3/3");
        problem("OBJ索引超出已声明范围", prefix + "f 1/1/1 2/2 3/3");
        problem("OBJ多边形顶点数量超出3..256", prefix + "f oops// 2//");
        problem("OBJ 多边形没有可解释的平面", "v 0 0 0\nvt 0 0\nf 1/1 1/1 1/1 1/1 1/1");
        problem("OBJ存在未声明指令：curv", "curv 1 2");
        problem("OBJ没有可呈现面", "# 只有注释");
    }

    @Test
    public void callerReaderStaysOpenAndIoFailureKeepsIdentity() throws Exception {
        TrackedReader success = new TrackedReader(TRIANGLE);
        assertEquals(1, ObjModel.parse(success).faceCount());
        assertFalse(success.closed);
        TrackedReader malformed = new TrackedReader("v oops 0 0");
        problem("OBJ数值无效，行=1", malformed);
        assertFalse(malformed.closed);
        IOException original = new IOException("读取失败原对象");
        boolean[] closed = {false};
        Reader failed = new Reader() {
            @Override public int read(char[] buffer, int offset, int length) throws IOException { throw original; }
            @Override public void close() { closed[0] = true; }
        };
        try {
            ObjModel.parse(failed);
            fail("应传播Reader的IOException");
        } catch (IOException actual) {
            assertSame(original, actual);
        }
        assertFalse(closed[0]);
    }

    @Test
    public void interruptIsObservedOnlyInsidePolygonEarClipping() throws Exception {
        boolean interruptedBefore = Thread.interrupted();
        try {
            Thread.currentThread().interrupt();
            assertEquals(1, parse(TRIANGLE).faceCount());
            assertEquals(1, parse(TRIANGLE.replace("3/3\n", "3/3 1/1\n")).faceCount());
            TrackedReader cancelled = new TrackedReader(CONCAVE);
            try {
                ObjModel.parse(cancelled);
                fail("五边形耳切应取消");
            } catch (CancellationException expected) {
                assertTrue(Thread.currentThread().isInterrupted());
            }
            assertFalse(cancelled.closed);
            problem("OBJ索引超出已声明范围", CONCAVE.replace("f 1/1", "f 0/1"));
            problem("OBJ 多边形没有可解释的平面", "v 0 0 0\nvt 0 0\nf 1/1 1/1 1/1 1/1 1/1");
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
            if (interruptedBefore) Thread.currentThread().interrupt();
        }
    }

    @Test
    public void pointQuotaAcceptsLastPointAndRejectsBeforeScalarParsing() throws Exception {
        StringBuilder input = new StringBuilder();
        for (int i = 0; i < 262144; i++) input.append("v 0 0 0\n");
        input.append("vt 0 0\nf 262144/1 -1/1 1/1\n");
        assertEquals(1, parse(input.toString()).faceCount());
        input.append("v oops 0 0");
        problem("OBJ顶点缺失或超过额度", input.toString());
    }

    @Test
    public void faceQuotaAcceptsLastFaceAndChecksReferencesBeforeOverflow() throws Exception {
        StringBuilder input = new StringBuilder("v 0 0 0\nvt 0 0\n");
        for (int i = 0; i < 131072; i++) input.append("f 1/1 1/1 1/1\n");
        String full = input.toString();
        assertEquals(131072, parse(full).faceCount());
        problem("OBJ输出面超过131072额度", full + "f 1/1 1/1 1/1");
        problem("OBJ面缺少UV", full + "f 1// 1/1 1/1");
    }

    @Test
    public void lineAndCharacterQuotasUseActualReaderInput() throws Exception {
        StringBuilder line = new StringBuilder("#");
        while (line.length() < 65536) line.append('x');
        assertEquals(1, parse(line + "\n" + TRIANGLE).faceCount());
        problem("OBJ单行超过65536字符", line + "x\n" + TRIANGLE);
        StringBuilder input = new StringBuilder(TRIANGLE);
        while (input.length() < 8388608) {
            int remaining = 8388608 - input.length();
            int count = Math.min(65536, remaining);
            for (int i = 0; i < count; i++) input.append('#');
            if (input.length() < 8388608) input.append('\n');
        }
        assertEquals(8388608, input.length());
        assertEquals(1, parse(input.toString()).faceCount());
        problem("OBJ资源超过8Mi字符", input + "x");
    }

    private static ObjModel parse(String text) throws IOException { return ObjModel.parse(new StringReader(text)); }

    private static IOException problem(String message, String text) throws Exception {
        return problem(message, new StringReader(text));
    }

    private static IOException problem(String message, Reader reader) throws Exception {
        try {
            ObjModel.parse(reader);
            fail("应拒绝：" + message);
        } catch (IOException actual) {
            assertEquals(message, actual.getMessage());
            return actual;
        }
        throw new AssertionError("未拒绝输入");
    }

    private static void assertFace(ObjModel model, int face, float[][] rows) {
        assertEquals(rows.length, model.vertices(face));
        for (int v = 0; v < rows.length; v++) {
            for (int axis = 0; axis < 3; axis++) assertEquals(rows[v][axis], model.coordinate(face, v, axis), 0);
            for (int axis = 0; axis < 2; axis++) assertEquals(rows[v][axis + 3], model.texture(face, v, axis), 0);
        }
    }

    private static double cross(ObjModel model, int face, double x, double y, int a, int b) {
        double ax = model.coordinate(face, a, 0), ay = model.coordinate(face, a, 1);
        double bx = model.coordinate(face, b, 0), by = model.coordinate(face, b, 1);
        return (bx - ax) * (y - ay) - (by - ay) * (x - ax);
    }

    private static boolean covered(ObjModel model, double x, double y) {
        for (int f = 0; f < model.faceCount(); f++) {
            if (cross(model, f, x, y, 0, 1) >= 0 && cross(model, f, x, y, 1, 2) >= 0
                && cross(model, f, x, y, 2, 0) >= 0) return true;
        }
        return false;
    }

    private static final class TrackedReader extends StringReader {
        boolean closed;
        TrackedReader(String text) { super(text); }
        @Override public void close() { closed = true; super.close(); }
    }
}
