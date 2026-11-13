package club.heiqi.qz_architect.gtnh.client.appearance;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

import java.io.StringReader;

import org.junit.Test;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import club.heiqi.qz_architect.client.appearance.AppearanceMesh;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.gtnh.client.model.ObjModel;

public class GregTechEffectGeometryTest {
    private static final String TRIANGLE = "v 0.1 0.2 0.3\nv 0.4 0.5 0.6\nv 0.7 0.8 0.9\n"
        + "vt 0 0\nvt 1 0\nvt 0 1\nf 1/1 2/2 3/3\n";
    private static final String BLACKHOLE = "v 4 0 0\nv 0 4 0\nv 0 0 4\nv -4 0 0\n"
        + "vt 0.5 0.9\nvt 0.9 0.9\nvt 0.9 0.1\nvt 0.5 0.5\nf 1/1 2/2 3/3 4/4\n";
    private static final String UV_PROBLEM = "GT特效OBJ的UV超出当前atlas静态材质范围";
    private static final String ZERO_PROBLEM = "GT黑洞模型含无法解释的零长度变形顶点";
    private static final int[] MIRRORED = {-1, 2, 3};
    private static final int[] DOWN = {1, -2, 3};
    private static final int[] IDENTITY = {1, 2, 3};

    @Test
    public void triangleKeepsRoundedCenterAndMirroredPadding() throws Exception {
        AppearanceMesh.Builder out = prefix().limitQuads(2);
        AppearanceMesh before = out.build();
        obj(out, parse(TRIANGLE), 3);
        AppearanceMesh actual = out.build();
        assertEquals(2, actual.getQuadCount());
        assertPrefix(before, actual);
        // 独立按Y轴四分之一转计算，逐次FLOAT中心化；直接代原坐标会使Y末位变为0x4039999a。
        assertEquals(0x40399999, Float.floatToIntBits(actual.get(4, 1)));
        assertRows(actual, 4, new float[][] {
            {-2.1999998092651367f, 2.8999998569488525f, -1.6000001430511475f, .12503905594348907f, .12507812678813934f, .25f, .5f, .75f, .4f},
            {-2.1999998092651367f, 2.8999998569488525f, -1.6000001430511475f, .12503905594348907f, .12507812678813934f, .25f, .5f, .75f, .4f},
            {-1.3000000715255737f, 2, -.6999999284744263f, .18746094405651093f, .18742187321186066f, .25f, .5f, .75f, .4f},
            {-.40000003576278687f, 1.0999999046325684f, .19999992847442627f, .12503905594348907f, .18742187321186066f, .25f, .5f, .75f, .4f}
        });
    }

    @Test
    public void negativeScaleKeepsInwardSurfaceAndSameSourceOrder() throws Exception {
        AppearanceMesh.Builder out = AppearanceMesh.builder();
        obj(out, parse(TRIANGLE), -3);
        // 负缩放是虫洞内向表面的语义；来源仍为3、3、2、1，只由basis决定绕序。
        assertRows(out.build(), 0, new float[][] {
            {3.1999998092651367f, -1.8999998569488525f, 2.6000001430511475f, .12503905594348907f, .12507812678813934f, .25f, .5f, .75f, .4f},
            {3.1999998092651367f, -1.8999998569488525f, 2.6000001430511475f, .12503905594348907f, .12507812678813934f, .25f, .5f, .75f, .4f},
            {2.3000001907348633f, -1, 1.6999999284744263f, .18746094405651093f, .18742187321186066f, .25f, .5f, .75f, .4f},
            {1.4000000953674316f, -.09999996423721313f, .8000000715255737f, .12503905594348907f, .18742187321186066f, .25f, .5f, .75f, .4f}
        });
    }

    @Test
    public void blackholeKeepsAllFourUvRegionsAndAtlasColors() throws Exception {
        AppearanceMesh.Builder out = prefix().limitQuads(2);
        AppearanceMesh before = out.build();
        GregTechEffectGeometry.blackhole(out, parse(BLACKHOLE), new AtlasIcon(), DOWN, .25);
        AppearanceMesh actual = out.build();
        assertEquals(2, actual.getQuadCount());
        assertPrefix(before, actual);
        // 长度4经稳定性变形得到轴距1.475；独立按正负X四分之一转计算四个区域。
        assertRows(actual, 4, new float[][] {
            {-.9750000238418579f, .5f, .5f, .15625f, .15625f, 1, 1, 1, 1},
            {.5f, 1.975000023841858f, .5f, .18121875822544098f, .1811874955892563f, .7f, .425f, .0215f, 1},
            {.5f, .5f, -.9750000238418579f, .18121875822544098f, .1313125044107437f, .7f, .425f, .0215f, 1},
            {1.975000023841858f, .5f, .5f, .15625f, .1313125044107437f, .7f, .425f, .0215f, 1}
        });
    }

    @Test
    public void objChecksLaterUvBeforeEarlierTransformedOverflow() throws Exception {
        ObjModel model = parse(TRIANGLE.replace("vt 0 1", "vt 1.01 1"));
        AppearanceMesh.Builder out = prefix();
        AppearanceMesh before = out.build();
        unavailable(UV_PROBLEM, () -> obj(out, model, 1e40));
        assertUnchanged(before, out);
    }

    @Test
    public void blackholeChecksEarlierZeroBeforeLaterBadUv() throws Exception {
        ObjModel model = parse(BLACKHOLE.replace("v 4 0 0", "v 0 0 0").replace("vt 0.5 0.5", "vt 1.01 0.5"));
        AppearanceMesh.Builder out = prefix();
        AppearanceMesh before = out.build();
        unavailable(ZERO_PROBLEM, () -> GregTechEffectGeometry.blackhole(out, model, new AtlasIcon(), DOWN, .25));
        assertUnchanged(before, out);
    }

    @Test
    public void blackholeChecksUvBeforeZeroAtSameVertex() throws Exception {
        ObjModel model = parse(BLACKHOLE.replace("v 4 0 0", "v 0 0 0").replace("vt 0.5 0.9", "vt 1.01 0.9"));
        AppearanceMesh.Builder out = prefix();
        AppearanceMesh before = out.build();
        unavailable(UV_PROBLEM, () -> GregTechEffectGeometry.blackhole(out, model, new AtlasIcon(), DOWN, .25));
        assertUnchanged(before, out);
    }

    @Test
    public void objClampsAssetRoundingAtAtlasEdges() throws Exception {
        ObjModel model = parse(TRIANGLE.replace("vt 0 0", "vt -0.00001 1.00001"));
        AppearanceMesh.Builder out = AppearanceMesh.builder();
        GregTechEffectGeometry.obj(out, model, new AtlasIcon(), new GregTechEffectGeometry.Matrix(), IDENTITY, 1, 1, 1, 1);
        AppearanceMesh mesh = out.build();
        assertEquals(Float.floatToIntBits(.12503905594348907f), Float.floatToIntBits(mesh.get(0, 3)));
        assertEquals(Float.floatToIntBits(.12507812678813934f), Float.floatToIntBits(mesh.get(0, 4)));
    }

    @Test
    public void objBudgetIncludesExistingPrefixAndKeepsCompletedFace() throws Exception {
        ObjModel model = parse(TRIANGLE + "f 1/1 2/2 3/3\n");
        AppearanceMesh.Builder out = prefix().limitQuads(2);
        AppearanceMesh before = out.build();
        budget(() -> obj(out, model, 3));
        assertEquals(8, out.getVertexCount());
        assertPrefix(before, out.build());
    }

    @Test
    public void blackholeBudgetIncludesExistingPrefixAndKeepsCompletedFace() throws Exception {
        ObjModel model = parse(BLACKHOLE + "f 1/1 2/2 3/3 4/4\n");
        AppearanceMesh.Builder out = prefix().limitQuads(2);
        AppearanceMesh before = out.build();
        budget(() -> GregTechEffectGeometry.blackhole(out, model, new AtlasIcon(), DOWN, .25));
        assertEquals(8, out.getVertexCount());
        assertPrefix(before, out.build());
    }

    private static ObjModel parse(String text) throws Exception {
        return ObjModel.parse(new StringReader(text));
    }

    private static void obj(AppearanceMesh.Builder out, ObjModel model, double scale) {
        GregTechEffectGeometry.obj(out, model, new AtlasIcon(), new GregTechEffectGeometry.Matrix().scale(scale).rotate(90, 0, 1, 0),
            MIRRORED, .25f, .5f, .75f, .4f);
    }

    private static AppearanceMesh.Builder prefix() {
        AppearanceMesh.Builder out = AppearanceMesh.builder();
        for (int i = 0; i < 4; i++) out.vertex(i, i + 1, i + 2, .2f, .3f, .4f, .5f, .6f, .7f);
        return out;
    }

    private static void assertUnchanged(AppearanceMesh before, AppearanceMesh.Builder out) {
        assertEquals(before.getVertexCount(), out.getVertexCount());
        assertPrefix(before, out.build());
    }

    private static void assertPrefix(AppearanceMesh before, AppearanceMesh actual) {
        for (int i = 0; i < before.getVertexCount(); i++) for (int j = 0; j < AppearanceMesh.FLOATS_PER_VERTEX; j++)
            assertEquals("prefix " + i + "/" + j, Float.floatToIntBits(before.get(i, j)), Float.floatToIntBits(actual.get(i, j)));
    }

    private static void assertRows(AppearanceMesh actual, int first, float[][] expected) {
        assertEquals(first + expected.length, actual.getVertexCount());
        for (int i = 0; i < expected.length; i++) for (int j = 0; j < AppearanceMesh.FLOATS_PER_VERTEX; j++)
            assertEquals("vertex " + i + "/" + j, Float.floatToIntBits(expected[i][j]), Float.floatToIntBits(actual.get(first + i, j)));
    }

    private static void unavailable(String message, Runnable action) {
        try { action.run(); fail("应拒绝无效特效模型"); }
        catch (VanillaBlockAppearance.Unavailable expected) { assertEquals(message, expected.getMessage()); }
    }

    private static void budget(Runnable action) {
        try { action.run(); fail("应拒绝超出共享面预算的几何"); }
        catch (VanillaBlockAppearance.BudgetUnavailable expected) { assertEquals("模型几何超出当前共享面预算", expected.getMessage()); }
    }

    private static final class AtlasIcon extends TextureAtlasSprite {
        AtlasIcon() {
            super("effect-geometry-test");
            setIconWidth(16);
            setIconHeight(8);
            initSprite(256, 128, 32, 16, false);
        }
    }
}
