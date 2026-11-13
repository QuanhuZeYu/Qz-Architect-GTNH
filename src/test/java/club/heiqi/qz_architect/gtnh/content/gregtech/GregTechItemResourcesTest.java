package club.heiqi.qz_architect.gtnh.content.gregtech;

import static org.junit.Assert.*;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

public class GregTechItemResourcesTest {
    private static final String SHAPE = "数字箱物品缺少完整普通材料键";
    private static final String VALUE = "数字箱物品identity/damage/完整data无效或超预算";

    @Test public void digitalChestKeepsCompleteKeysCountsAndFirstOccurrenceOrder() {
        SemanticValue a = item(new byte[] {1}), b = item(new byte[] {2});
        SemanticValue layout = chest(a, 5, slot(0, a, 2), slot(1, b, 3));
        List<Material> result = new GregTechDigitalChestProfile().resourceMaterials(
            resource(GregTechDigitalChestProfile.RESOURCE, layout));
        assertMaterials(result, 7, 3);
        assertImmutable(result);
    }

    @Test public void compressedSlotsKeepCompleteKeysAndLongCounts() {
        SemanticValue a = item(new byte[] {1}), b = item(new byte[] {2});
        SemanticValue layout = compressed(
            GregTechCompressedInputProfile.entry(0, a, 5),
            GregTechCompressedInputProfile.entry(1, a, 2),
            GregTechCompressedInputProfile.entry(2, b, 3));
        List<Material> result = GregTechCompressedInputProfile.INSTANCE.resourceMaterials(
            resource(GregTechCompressedInputProfile.RESOURCE, layout));
        assertMaterials(result, 7, 3);
        assertImmutable(result);
        List<Material> large = GregTechCompressedInputProfile.INSTANCE.resourceMaterials(resource(
            GregTechCompressedInputProfile.RESOURCE, compressed(GregTechCompressedInputProfile.entry(0, a, 2147483648L))));
        assertEquals(2147483648L, large.get(0).count);
    }

    @Test public void meCanonicalCacheMergesOnlyEqualCompleteKeysAndUsesCanonicalOrder() {
        SemanticValue a = item(new byte[] {1}), b = item(new byte[] {2});
        SemanticValue cache = GregTechMEOutputResources.canonical(true, Arrays.asList(
            GregTechMEOutputResources.entry(b, 3), GregTechMEOutputResources.entry(a, 5),
            GregTechMEOutputResources.entry(a, 2)));
        assertEquals("", GregTechMEOutputResources.validate(true, cache));
        List<Material> result = GregTechMEOutputResources.materials(true, cache);
        assertMaterials(result, 7, 3);
        assertImmutable(result);
    }

    @Test public void positiveProjectionFiltersBeforeValidatingKeysAndPreservesMapOrder() {
        Map<SemanticValue, Long> totals = new LinkedHashMap<>();
        totals.put(null, 0L);
        totals.put(SemanticValue.text("未消费的坏键"), -1L);
        totals.put(item(new byte[] {2}), 3L);
        totals.put(item(new byte[] {1}), Long.MAX_VALUE);
        List<Material> result = GregTechDigitalChestProfile.materials(totals);
        assertEquals(2, result.size());
        assertMaterial(result.get(0), 3, new byte[] {2});
        assertMaterial(result.get(1), Long.MAX_VALUE, new byte[] {1});
        assertImmutable(result);
        assertEquals(4, totals.size());
    }

    @Test public void positiveBadKeyKeepsHistoricalShapeDiagnostic() {
        assertKeyRejected(null, SHAPE);
        assertKeyRejected(SemanticValue.properties(SemanticValue.property("identity", SemanticValue.text("test:item"))), SHAPE);
        assertKeyRejected(SemanticFields.with(item(null), "extra", SemanticValue.bool(true)), SHAPE);
    }

    @Test public void damageIdentityAndDataTypesKeepHistoricalValueDiagnostic() {
        assertKeyRejected(SemanticFields.with(item(null), "damage", SemanticValue.shortValue((short) 4)), VALUE);
        assertKeyRejected(SemanticFields.with(item(null), "damage", SemanticValue.intValue(-1)), VALUE);
        assertKeyRejected(SemanticFields.with(item(null), "identity", SemanticValue.text("unnamespaced")), VALUE);
        assertKeyRejected(SemanticFields.with(item(null), "data", SemanticValue.text("非BYTES")), VALUE);
    }

    @Test public void dataBudgetAllowsBoundaryAndRejectsNextByteAcrossConsumers() {
        SemanticValue boundary = item(new byte[65536]);
        GregTechDigitalChestProfile.validateItem(boundary);
        assertEquals(65536, GregTechDigitalChestProfile.materials(Collections.singletonMap(boundary, 1L)).get(0).data().length);
        assertEquals(65536, GregTechCompressedInputProfile.INSTANCE.resourceMaterials(resource(
            GregTechCompressedInputProfile.RESOURCE, compressed(GregTechCompressedInputProfile.entry(0, boundary, 1)))).get(0).data().length);
        assertEquals(65536, GregTechMEOutputResources.materials(true, GregTechMEOutputResources.canonical(true,
            Collections.singletonList(GregTechMEOutputResources.entry(boundary, 1)))).get(0).data().length);
        assertKeyRejected(item(new byte[65537]), VALUE);
    }

    @Test public void absentAndEmptyDataRemainDistinctKeysAndMaterialPayloads() {
        SemanticValue absent = item(null), empty = item(new byte[0]);
        Map<SemanticValue, Long> totals = new LinkedHashMap<>();
        totals.put(absent, 2L);
        totals.put(empty, 3L);
        List<Material> result = GregTechDigitalChestProfile.materials(totals);
        assertNotEquals(absent, empty);
        assertEquals(2, result.size());
        assertNull(result.get(0).data());
        assertArrayEquals(new byte[0], result.get(1).data());
    }

    @Test public void materialDataIsIsolatedFromInputAndReadbackMutation() {
        byte[] source = {1};
        SemanticValue key = item(source);
        List<Material> result = GregTechDigitalChestProfile.materials(Collections.singletonMap(key, 2L));
        source[0] = 9;
        byte[] semanticRead = SemanticFields.get(key, "data").bytes();
        semanticRead[0] = 8;
        byte[] materialRead = result.get(0).data();
        materialRead[0] = 7;
        assertArrayEquals(new byte[] {1}, result.get(0).data());
        assertArrayEquals(new byte[] {1}, SemanticFields.get(key, "data").bytes());
        assertArrayEquals(new byte[] {1}, GregTechDigitalChestProfile.materials(Collections.singletonMap(key, 2L)).get(0).data());
    }

    @Test public void longOverflowIsRejectedBeforeProjection() {
        SemanticValue a = item(new byte[] {1}), b = item(new byte[] {2});
        SemanticValue overflowing = compressed(GregTechCompressedInputProfile.entry(0, a, Long.MAX_VALUE),
            GregTechCompressedInputProfile.entry(1, a, 1));
        assertThrows(ArithmeticException.class, () -> GregTechCompressedInputProfile.totals(overflowing));
        assertFalse(GregTechCompressedInputProfile.INSTANCE.resourceProblem(
            resource(GregTechCompressedInputProfile.RESOURCE, overflowing)).isEmpty());
        assertTrue(GregTechCompressedInputProfile.INSTANCE.resourceMaterials(
            resource(GregTechCompressedInputProfile.RESOURCE, overflowing)).isEmpty());
        assertThrows(ArithmeticException.class, () -> GregTechMEOutputResources.canonical(true, Arrays.asList(
            GregTechMEOutputResources.entry(a, Long.MAX_VALUE), GregTechMEOutputResources.entry(b, 1))));
    }

    @Test public void genericProjectionKeepsMutableListAndDoesNotFilterNonpositiveEntries() {
        List<Material> result = GregTechItemResources.materials(Collections.singletonMap(item(new byte[] {1}), 2L));
        assertMaterial(result.get(0), 2, new byte[] {1});
        result.clear();
        assertTrue(result.isEmpty());
        IllegalArgumentException invalid = assertThrows(IllegalArgumentException.class,
            () -> GregTechItemResources.materials(Collections.singletonMap(item(null), 0L)));
        assertEquals("非法材料数量", invalid.getMessage());
        assertThrows(IllegalArgumentException.class,
            () -> GregTechItemResources.materials(Collections.singletonMap(item(null), -1L)));
    }

    private static void assertKeyRejected(SemanticValue key, String message) {
        assertEquals(message, assertThrows(IllegalArgumentException.class,
            () -> GregTechDigitalChestProfile.validateItem(key)).getMessage());
        assertEquals(message, assertThrows(IllegalArgumentException.class,
            () -> GregTechDigitalChestProfile.materials(Collections.singletonMap(key, 1L))).getMessage());
        if (key != null) {
            SemanticValue layout = compressed(GregTechCompressedInputProfile.entry(0, key, 1));
            assertEquals(message, assertThrows(IllegalArgumentException.class,
                () -> GregTechCompressedInputProfile.totals(layout)).getMessage());
            assertEquals(message, GregTechCompressedInputProfile.INSTANCE.resourceProblem(
                resource(GregTechCompressedInputProfile.RESOURCE, layout)));
            assertTrue(GregTechCompressedInputProfile.INSTANCE.resourceMaterials(
                resource(GregTechCompressedInputProfile.RESOURCE, layout)).isEmpty());
            assertEquals(message, assertThrows(IllegalArgumentException.class,
                () -> GregTechMEOutputResources.canonical(true,
                    Collections.singletonList(GregTechMEOutputResources.entry(key, 1)))).getMessage());
        }
    }

    private static void assertMaterials(List<Material> result, long first, long second) {
        assertEquals(2, result.size());
        assertMaterial(result.get(0), first, new byte[] {1});
        assertMaterial(result.get(1), second, new byte[] {2});
    }

    private static void assertMaterial(Material result, long count, byte[] data) {
        assertEquals("test:item", result.identity);
        assertEquals(4, result.damage);
        assertEquals(count, result.count);
        assertArrayEquals(data, result.data());
    }

    private static void assertImmutable(List<Material> result) {
        assertThrows(UnsupportedOperationException.class, () -> result.add(new Material("test:other", 0, 1)));
        assertThrows(UnsupportedOperationException.class, () -> result.remove(0));
    }

    private static SemanticValue item(byte[] data) {
        SemanticValue key = SemanticValue.properties(
            SemanticValue.property("identity", SemanticValue.text("test:item")),
            SemanticValue.property("damage", SemanticValue.intValue(4)));
        return data == null ? key : SemanticFields.with(key, "data", SemanticValue.bytes(data));
    }

    private static SemanticValue slot(int index, SemanticValue item, int count) {
        return SemanticValue.properties(SemanticValue.property("slot", SemanticValue.intValue(index)),
            SemanticValue.property("item", item), SemanticValue.property("count", SemanticValue.intValue(count)));
    }

    private static SemanticValue chest(SemanticValue item, int bulk, SemanticValue... slots) {
        return SemanticValue.properties(SemanticValue.property("bulk", SemanticValue.intValue(bulk)),
            SemanticValue.property("template", SemanticValue.properties(SemanticValue.property("item", item),
                SemanticValue.property("count", SemanticValue.intValue(1)))),
            SemanticValue.property("slots", SemanticValue.list(Arrays.asList(slots))));
    }

    private static SemanticValue compressed(SemanticValue... slots) {
        return GregTechCompressedInputProfile.value(Arrays.asList(slots));
    }

    private static SemanticValue resource(String name, SemanticValue value) {
        return SemanticValue.properties(SemanticValue.property(name, value));
    }
}
