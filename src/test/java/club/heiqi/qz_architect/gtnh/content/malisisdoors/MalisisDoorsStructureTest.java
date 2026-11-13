package club.heiqi.qz_architect.gtnh.content.malisisdoors;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;

import java.io.IOException;
import java.util.Arrays;

import org.junit.Test;

import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

public class MalisisDoorsStructureTest {
    @Test public void namedDirectionsProduceIndependentGeometricBoundsAndCanonicalCoordinates() throws Exception {
        double[] low = { -.25, .125, -2, Double.NaN }, high = { 3, .75, 2.5, Double.POSITIVE_INFINITY };
        long[] originalLow = bits(low), originalHigh = bits(high);
        SemanticValue attributes = attributes();
        String[] directions = { "none", "down", "up", "north", "south", "west", "east", "unknown", "" };
        double[][] expected = {
            { -.25, .125, -2, 3, .75, 2.5 }, { -.25, .125, -2, 3, .75, 2.5 },
            { -.25, .125, -2, 3, .75, 2.5 }, { -.25, .125, -1.5, 3, .75, 3 },
            { -2, .125, -2, 1.25, .75, 2.5 }, { -1.5, .125, -2, 3, .75, 1.25 },
            { -2, .125, -.25, 2.5, .75, 3 }, { -.25, .125, -2, 3, .75, 2.5 },
            { -.25, .125, -2, 3, .75, 2.5 }
        };
        for (int i = 0; i < directions.length; i++) {
            SemanticValue structure = MalisisDoorsStructure.from(directions[i], low, high, attributes);
            assertEquals(directions[i], SemanticFields.text(structure, "facing"));
            assertSame(attributes, SemanticFields.get(structure, "attributes"));
            assertBounds(expected[i], structure);
            assertArrayEquals(bits(new double[] { -.25, .125, -2, 3, .75, 2.5 }),
                bits(MalisisDoorsStructure.canonicalBounds(structure)));
        }
        assertArrayEquals(originalLow, bits(low));
        assertArrayEquals(originalHigh, bits(high));
        assertEquals(attributes(), attributes);
    }

    @Test public void allSignedAxisPermutationsTransformIntervalsAndKeepUnrelatedContent() throws Exception {
        double[] lower = { -1.5, .125, -2 }, upper = { 3, .75, 1.25 };
        SemanticValue source = fixture("west", box(-1.5, .125, -2, 3, .75, 1.25));
        SemanticValue unknown = SemanticValue.text("未来字段");
        source = SemanticFields.with(source, "unknown", unknown);
        SemanticValue original = source;
        int[][] permutations = { { 1, 2, 3 }, { 1, 3, 2 }, { 2, 1, 3 }, { 2, 3, 1 }, { 3, 1, 2 }, { 3, 2, 1 } };
        String[] negativeDirections = { "west", "down", "north" }, positiveDirections = { "east", "up", "south" };
        int checked = 0;
        for (int[] permutation : permutations) for (int signs = 0; signs < 8; signs++) {
            int[] basis = new int[3];
            double[] expected = new double[6];
            String facing = null;
            for (int worldAxis = 0; worldAxis < 3; worldAxis++) {
                boolean negative = (signs & (1 << worldAxis)) != 0;
                basis[worldAxis] = (negative ? -1 : 1) * permutation[worldAxis];
                int sourceAxis = permutation[worldAxis] - 1;
                // 独立区间几何：反射后 [a,b] 成为 [1-b,1-a]，此样例均为精确二进制分数。
                expected[worldAxis] = negative ? 1 - upper[sourceAxis] : lower[sourceAxis];
                expected[worldAxis + 3] = negative ? 1 - lower[sourceAxis] : upper[sourceAxis];
                if (sourceAxis == 0) facing = negative ? positiveDirections[worldAxis] : negativeDirections[worldAxis];
            }
            SpatialTransform transform = SpatialTransform.restore(5, 7, 9, 100, 200, 300, basis);
            SemanticValue result = MalisisDoorsStructure.transform(source, transform);
            assertBounds(expected, result);
            assertEquals(facing, SemanticFields.text(result, "facing"));
            assertSame(unknown, SemanticFields.get(result, "unknown"));
            assertSame(SemanticFields.get(source, "attributes"), SemanticFields.get(result, "attributes"));
            assertEquals(result, MalisisDoorsStructure.transform(source,
                SpatialTransform.restore(1, 1, 1, -100, -200, -300, basis)));
            assertEquals(original, source);
            checked++;
        }
        assertEquals(48, checked);
    }

    @Test public void rawDoubleBoundariesKeepSignedZeroAndTheOriginalCenteringRounding() throws Exception {
        SemanticValue zero = MalisisDoorsStructure.from("none", new double[] { 0., -0., 0. },
            new double[] { -0., 0., -0. }, attributes());
        assertBounds(new double[] { -0., -0., -0., 0., 0., 0. }, zero);
        assertArrayEquals(bits(new double[] { -0., -0., -0., 0., 0., 0. }),
            bits(MalisisDoorsStructure.canonicalBounds(zero)));
        assertBounds(new double[] { 0., 0., 0., 0., 0., 0. },
            MalisisDoorsStructure.transform(zero, SpatialTransform.identity(1, 1, 1)));
        SemanticValue tiny = fixture("none", box(Double.MIN_VALUE, -0., .125, Double.MIN_VALUE, -0., .125));
        assertBounds(new double[] { 0., 0., .125, 0., 0., .125 },
            MalisisDoorsStructure.transform(tiny, SpatialTransform.identity(1, 1, 1)));
        double max = Double.MAX_VALUE;
        SemanticValue extreme = MalisisDoorsStructure.from("none", new double[] { -max, -Double.MIN_VALUE, -1 },
            new double[] { max, Double.MIN_VALUE, 1 }, attributes());
        assertBounds(new double[] { -max, -Double.MIN_VALUE, -1, max, Double.MIN_VALUE, 1 }, extreme);
        assertArrayEquals(bits(new double[] { -max, -Double.MIN_VALUE, -1, max, Double.MIN_VALUE, 1 }),
            bits(MalisisDoorsStructure.canonicalBounds(extreme)));
        assertBounds(new double[] { -max, 1, 0, max, 1, 2 }, MalisisDoorsStructure.transform(extreme,
            SpatialTransform.restore(1, 1, 1, 0, 0, 0, new int[] { -1, -2, -3 })));
        double below = Math.nextDown(.5), above = Math.nextUp(.5);
        SemanticValue adjacent = fixture("none", box(below, .5, above, below, .5, above));
        assertBounds(new double[] { below, .5, above, below, .5, above },
            MalisisDoorsStructure.transform(adjacent, SpatialTransform.identity(1, 1, 1)));
    }

    @Test public void absentInvertedAndMalformedInputsRetainTheirExistingBoundariesAndFirstErrors() throws Exception {
        SemanticValue absent = MalisisDoorsStructure.from("none", null, new double[0], attributes());
        assertNull(SemanticFields.get(absent, "bounds"));
        assertNull(MalisisDoorsStructure.canonicalBounds(absent));
        assertEquals(absent, MalisisDoorsStructure.transform(absent, SpatialTransform.identity(1, 1, 1)));
        double[] low = { 3, 2, 1 }, high = { 0, 0, 0 };
        SemanticValue inverted = MalisisDoorsStructure.from("unknown", low, high, attributes());
        assertBounds(new double[] { 0, 0, 0, 3, 2, 1 }, inverted);
        assertArrayEquals(bits(new double[] { 0, 0, 0, 3, 2, 1 }), bits(MalisisDoorsStructure.canonicalBounds(inverted)));
        assertArrayEquals(bits(new double[] { 3, 2, 1 }), bits(low));
        assertArrayEquals(bits(new double[] { 0, 0, 0 }), bits(high));
        for (int length = 0; length < 3; length++) {
            double[] shortLow = new double[length], shortHigh = new double[length];
            assertThrows(ArrayIndexOutOfBoundsException.class,
                () -> MalisisDoorsStructure.from("none", shortLow, null, attributes()));
            assertThrows(ArrayIndexOutOfBoundsException.class,
                () -> MalisisDoorsStructure.from("none", new double[3], shortHigh, attributes()));
        }
        assertThrows(NullPointerException.class,
            () -> MalisisDoorsStructure.from("none", new double[3], null, attributes()));
        assertReadProblem("多格边界需要六个DOUBLE", SemanticValue.text("坏容器"));
        assertReadProblem("多格边界需要六个DOUBLE", SemanticValue.list(Arrays.asList(SemanticValue.text("坏元素"))));
        assertReadProblem("多格边界类型错误", SemanticValue.list(Arrays.asList(number(Double.NaN), SemanticValue.intValue(0),
            number(0), number(1), number(1), number(1))));
        assertReadProblem("多格边界非法", box(Double.NaN, 0, 0, 1, 1, 1));
        assertReadProblem("多格边界非法", box(0, 0, 0, Double.POSITIVE_INFINITY, 1, 1));
        assertReadProblem("多格边界非法", box(2, 0, 0, 1, 1, 1));
        SemanticValue nonfinite = MalisisDoorsStructure.from("none", new double[] { Double.NaN, 0, 0 },
            new double[] { 1, 1, Double.POSITIVE_INFINITY }, attributes());
        assertBounds(new double[] { Double.NaN, 0, 0, Double.NaN, 1, Double.POSITIVE_INFINITY }, nonfinite);
        SemanticValue wrongDirection = fixture("unknown", SemanticValue.text("坏容器"));
        assertEquals("多格结构缺少命名方向", assertThrows(IOException.class,
            () -> MalisisDoorsStructure.transform(wrongDirection, SpatialTransform.identity(1, 1, 1))).getMessage());
        assertEquals("多格边界需要六个DOUBLE", assertThrows(IOException.class,
            () -> MalisisDoorsStructure.canonicalBounds(wrongDirection)).getMessage());
    }

    private static void assertReadProblem(String message, SemanticValue box) {
        SemanticValue source = fixture("none", box);
        assertEquals(message, assertThrows(IOException.class,
            () -> MalisisDoorsStructure.canonicalBounds(source)).getMessage());
        assertEquals(message, assertThrows(IOException.class,
            () -> MalisisDoorsStructure.transform(source, SpatialTransform.identity(1, 1, 1))).getMessage());
        assertSame(box, SemanticFields.get(source, "bounds"));
    }

    private static void assertBounds(double[] expected, SemanticValue structure) {
        SemanticValue bounds = SemanticFields.get(structure, "bounds");
        assertEquals(6, bounds.list().size());
        long[] actual = new long[6];
        for (int i = 0; i < 6; i++) {
            assertEquals(SemanticValue.Type.DOUBLE, bounds.list().get(i).type);
            actual[i] = bounds.list().get(i).bits();
        }
        assertArrayEquals(bits(expected), actual);
    }

    private static SemanticValue fixture(String facing, SemanticValue bounds) {
        return SemanticValue.properties(SemanticValue.property("facing", SemanticValue.text(facing)),
            SemanticValue.property("bounds", bounds), SemanticValue.property("attributes", attributes()));
    }

    private static SemanticValue attributes() {
        return SemanticValue.properties(SemanticValue.property("name", SemanticValue.text("保留属性")));
    }

    private static SemanticValue box(double... values) {
        SemanticValue[] items = new SemanticValue[values.length];
        for (int i = 0; i < values.length; i++) items[i] = number(values[i]);
        return SemanticValue.list(Arrays.asList(items));
    }

    private static SemanticValue number(double value) {
        return SemanticValue.doubleBits(Double.doubleToRawLongBits(value));
    }

    private static long[] bits(double[] values) {
        long[] bits = new long[values.length];
        for (int i = 0; i < values.length; i++) bits[i] = Double.doubleToRawLongBits(values[i]);
        return bits;
    }

    private static long[] bits(double[][] values) {
        return bits(new double[] { values[0][0], values[0][1], values[0][2], values[1][0], values[1][1], values[1][2] });
    }
}
