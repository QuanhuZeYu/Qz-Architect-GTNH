package club.heiqi.qz_architect.gtnh.client.appearance;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

import org.junit.Test;

import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;

public class GregTechMachineTexturesTest {
    private static final double[][] SAMPLES = {{0, 0}, {0, 1}, {1, 0}, {1, 1}, {.2, .7}, {.7, .2}};

    @Test
    public void extendedFollowsFaceTangentsMirrorThenCenterRotation() {
        for (int side = 0; side < 6; side++) for (int rotation = 0; rotation < 4; rotation++)
            for (boolean horizontal : new boolean[] {false, true}) for (boolean fixed : new boolean[] {false, true})
                assertMapping(GregTechMachineTextures.Uv.extended(side, rotation, horizontal, fixed), side, rotation, horizontal);
    }

    @Test
    public void interleavedMappingsKeepEarlierAndRepeatedResults() {
        for (int side = 0; side < 6; side++) for (int rotation = 0; rotation < 4; rotation++)
            for (boolean horizontal : new boolean[] {false, true}) {
                GregTechMachineTextures.Uv held = GregTechMachineTextures.Uv.extended(side, rotation, horizontal, false);
                for (int pass = 0; pass < 3; pass++) {
                    for (int other = 5; other >= 0; other--) for (int turn = 3; turn >= 0; turn--)
                        assertMapping(GregTechMachineTextures.Uv.extended(other, turn, !horizontal, pass % 2 == 0), other, turn, !horizontal);
                    assertMapping(held, side, rotation, horizontal);
                    assertMapping(GregTechMachineTextures.Uv.extended(side, rotation, horizontal, true), side, rotation, horizontal);
                }
            }
    }

    @Test
    public void invalidSidesAndRotationsAreRejected() {
        for (int side : new int[] {Integer.MIN_VALUE, -1, 6, Integer.MAX_VALUE})
            for (int rotation = 0; rotation < 4; rotation++) rejected(side, rotation);
        for (int side = 0; side < 6; side++)
            for (int rotation : new int[] {Integer.MIN_VALUE, -1, 4, Integer.MAX_VALUE}) rejected(side, rotation);
        assertMapping(GregTechMachineTextures.Uv.extended(0, 3, true, true), 0, 3, true);
    }

    private static void rejected(int side, int rotation) {
        for (boolean horizontal : new boolean[] {false, true}) for (boolean fixed : new boolean[] {false, true}) {
            try { GregTechMachineTextures.Uv.extended(side, rotation, horizontal, fixed); fail("应拒绝无效扩展UV索引"); }
            catch (VanillaBlockAppearance.Unavailable expected) {
                assertEquals("GT机器材质：扩展UV的面或旋转无效", expected.getMessage());
            }
        }
    }

    private static void assertMapping(GregTechMachineTextures.Uv actual, int side, int rotation, boolean horizontal) {
        for (double[] point : SAMPLES) {
            double[] expected = expectedUv(side, rotation, horizontal, point[0], point[1]);
            assertEquals("U: " + side + "/" + rotation + "/" + horizontal, expected[0], actual.u(point[0], point[1]), 1e-12);
            assertEquals("V: " + side + "/" + rotation + "/" + horizontal, expected[1], actual.v(point[0], point[1]), 1e-12);
        }
    }

    // 标准面切向已包含底面最终补偿；镜像后绕(1/2,1/2)连续旋转，不依赖生产系数表。
    private static double[] expectedUv(int side, int rotation, boolean horizontal, double s, double t) {
        double u = side == 0 || side == 2 || side == 5 ? 1 - s : s;
        double v = side < 2 ? t : 1 - t;
        if (horizontal) u = 1 - u;
        for (int turn = 0; turn < rotation; turn++) {
            double previousU = u;
            u = v;
            v = 1 - previousU;
        }
        return new double[] {u, v};
    }

}
