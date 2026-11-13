package club.heiqi.qz_architect.gtnh.content.gregtech;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;

import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

public class GregTechCoverStateTest {
    private static final String ID = GregTechCoverProfiles.CRAFTING;
    private static final String PROVIDER = "qz:cover-state-test";
    private static final SpatialTransform IDENTITY = SpatialTransform.identity(1, 1, 1);

    @Test public void publicTransformMovesSixDistinctCoversAndPreservesSourcesAndEmptyReferences() {
        SemanticValue configuration = SemanticValue.properties();
        SemanticValue down = cover(1, configuration), up = cover(2, configuration);
        SemanticValue north = cover(3, configuration), south = cover(4, configuration);
        SemanticValue west = cover(5, configuration), east = cover(6, configuration);
        SemanticValue covers = fields("down", down, "up", up, "north", north, "south", south, "west", west, "east", east);
        SemanticValue source = fields("native_side", SemanticValue.intValue(4));
        SemanticValue properties = fields("gt.covers", SemanticValue.text("原始来源保留"));
        SemanticValue state = fields("covers", covers, "source", source, "properties", properties);
        GregTechCoverProfiles.Snapshot snapshot = GregTechCoverProfiles.defaults();

        // 独立向量期望：(x,y,z)→(z,y,-x)，以及(x,y,z)→(-x,y,z)。
        SemanticValue rotated = GregTechCoverState.transform(state,
            SpatialTransform.restore(1, 1, 1, 0, 0, 0, new int[] {3, 2, -1}), snapshot);
        assertEquals(fields("down", down, "up", up, "west", north, "east", south, "south", west, "north", east),
            SemanticFields.get(rotated, "covers"));
        SemanticValue reflected = GregTechCoverState.transform(state,
            SpatialTransform.restore(1, 1, 1, 0, 0, 0, new int[] {-1, 2, 3}), snapshot);
        assertEquals(fields("down", down, "up", up, "north", north, "south", south, "east", west, "west", east),
            SemanticFields.get(reflected, "covers"));
        for (SemanticValue result : Arrays.asList(rotated, reflected)) {
            assertSame(source, SemanticFields.get(result, "source"));
            assertSame(properties, SemanticFields.get(result, "properties"));
        }
        assertSame(covers, SemanticFields.get(state, "covers"));
        assertEquals(fields("down", cover(1, configuration), "up", cover(2, configuration),
            "north", cover(3, configuration), "south", cover(4, configuration),
            "west", cover(5, configuration), "east", cover(6, configuration)), covers);

        SemanticValue absent = fields("source", source);
        assertSame(absent, GregTechCoverState.transform(absent, IDENTITY, snapshot));
        SemanticValue empty = SemanticValue.properties();
        SemanticValue emptyState = fields("covers", empty, "source", source);
        SemanticValue emptyResult = GregTechCoverState.transform(emptyState, IDENTITY, snapshot);
        assertNotSame(emptyState, emptyResult);
        assertNotSame(empty, SemanticFields.get(emptyResult, "covers"));
        assertEquals(empty, SemanticFields.get(emptyResult, "covers"));
        assertSame(source, SemanticFields.get(emptyResult, "source"));
    }

    @Test public void fixedSnapshotsInvokeEachOriginalConfigurationOnceAfterAllInputsAreChecked() {
        GregTechCoverProfiles.Profile original = GregTechCoverProfiles.snapshot().find(ID);
        RecordingProfile old = new RecordingProfile("old"), next = new RecordingProfile("new");
        GregTechCoverProfiles.register(ID, PROVIDER, "qz:gregtech", old);
        try {
            GregTechCoverProfiles.Snapshot oldSnapshot = GregTechCoverProfiles.snapshot();
            GregTechCoverProfiles.register(ID, PROVIDER, PROVIDER, next);
            GregTechCoverProfiles.Snapshot newSnapshot = GregTechCoverProfiles.snapshot();
            SemanticValue a = SemanticValue.text("a"), b = SemanticValue.text("b"), c = SemanticValue.text("c");
            SemanticValue state = fields("covers", fields("up", cover(3, c), "east", cover(2, b), "down", cover(1, a)));
            SemanticValue oldResult = GregTechCoverState.transform(state, IDENTITY, oldSnapshot);
            assertEquals(Arrays.asList("check:a", "check:b", "check:c", "transform:a", "check:old:a",
                "transform:b", "check:old:b", "transform:c", "check:old:c"), old.events);
            assertEquals(0, next.inputs.size());
            assertInputs(old, a, b, c);
            SemanticValue newResult = GregTechCoverState.transform(state, IDENTITY, newSnapshot);
            assertInputs(next, a, b, c);
            assertEquals(Arrays.asList("check:a", "check:b", "check:c", "transform:a", "check:new:a",
                "transform:b", "check:new:b", "transform:c", "check:new:c"), next.events);
            assertEquals(fields("down", cover(1, SemanticValue.text("old:a")), "east", cover(2, SemanticValue.text("old:b")),
                "up", cover(3, SemanticValue.text("old:c"))), SemanticFields.get(oldResult, "covers"));
            assertEquals(fields("down", cover(1, SemanticValue.text("new:a")), "east", cover(2, SemanticValue.text("new:b")),
                "up", cover(3, SemanticValue.text("new:c"))), SemanticFields.get(newResult, "covers"));
            assertInputs(old, a, b, c);
            assertSame(a, SemanticFields.get(SemanticFields.get(SemanticFields.get(state, "covers"), "down"), "configuration"));
        } finally {
            GregTechCoverProfiles.register(ID, "qz:gregtech", PROVIDER, original);
        }
    }

    @Test public void inputRejectionPrecedesTransformsAndOutputFailuresStopBeforeLaterSides() {
        GregTechCoverProfiles.Profile original = GregTechCoverProfiles.snapshot().find(ID);
        RecordingProfile profile = new RecordingProfile("result");
        GregTechCoverProfiles.register(ID, PROVIDER, "qz:gregtech", profile);
        try {
            GregTechCoverProfiles.Snapshot snapshot = GregTechCoverProfiles.snapshot();
            SemanticValue a = SemanticValue.text("a"), b = SemanticValue.text("b"), c = SemanticValue.text("c");
            SemanticValue invalid = fields("covers", fields("down", cover(1, a), "up", cover(3, SemanticValue.text("invalid"))));
            assertEquals("测试配置拒绝", assertThrows(IllegalArgumentException.class,
                () -> GregTechCoverState.transform(invalid, IDENTITY, snapshot)).getMessage());
            assertEquals(Arrays.asList("check:a", "check:invalid"), profile.events);
            assertEquals(0, profile.inputs.size());
            SemanticValue state = fields("covers", fields("up", cover(3, c), "down", cover(1, a), "east", cover(2, b)));
            for (boolean nullOutput : new boolean[] {true, false}) {
                profile.events.clear();
                profile.inputs.clear();
                profile.nullOutput = nullOutput;
                profile.rejectOutput = !nullOutput;
                assertEquals("盖板配置变换未保持正式合同", assertThrows(IllegalArgumentException.class,
                    () -> GregTechCoverState.transform(state, IDENTITY, snapshot)).getMessage());
                assertInputs(profile, a, b);
                List<String> expected = new ArrayList<>(Arrays.asList("check:a", "check:b", "check:c",
                    "transform:a", "check:result:a", "transform:b"));
                if (!nullOutput) expected.add("check:invalid");
                assertEquals(expected, profile.events);
                assertSame(b, SemanticFields.get(SemanticFields.get(SemanticFields.get(state, "covers"), "east"), "configuration"));
            }
        } finally {
            GregTechCoverProfiles.register(ID, "qz:gregtech", PROVIDER, original);
        }
    }

    private static void assertInputs(RecordingProfile profile, SemanticValue... expected) {
        assertEquals(expected.length, profile.inputs.size());
        for (int i = 0; i < expected.length; i++) assertSame(expected[i], profile.inputs.get(i));
    }

    private static SemanticValue cover(int damage, SemanticValue configuration) {
        SemanticValue item = fields("identity", SemanticValue.text("minecraft:stone"), "count", SemanticValue.intValue(1),
            "damage", SemanticValue.intValue(damage), "has_nbt", SemanticValue.bool(false), "properties", SemanticValue.properties());
        return fields("item", item, "profile", SemanticValue.text(ID), "configuration", configuration,
            "tick_interval", SemanticValue.intValue(damage));
    }

    private static SemanticValue fields(Object... pairs) {
        SemanticValue.Property[] fields = new SemanticValue.Property[pairs.length / 2];
        for (int i = 0; i < fields.length; i++) fields[i] = SemanticValue.property((String) pairs[2 * i], (SemanticValue) pairs[2 * i + 1]);
        return SemanticValue.properties(fields);
    }

    private static final class RecordingProfile implements GregTechCoverProfiles.Profile {
        final String name;
        final List<String> events = new ArrayList<>();
        final List<SemanticValue> inputs = new ArrayList<>();
        boolean nullOutput, rejectOutput;
        RecordingProfile(String name) { this.name = name; }
        @Override public long maximumInterpretationBytes() { return 0; }
        @Override public String problem(SemanticValue value) {
            events.add("check:" + value.text());
            return "invalid".equals(value.text()) ? "测试配置拒绝" : "";
        }
        @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) {
            events.add("transform:" + value.text());
            inputs.add(value);
            if ("b".equals(value.text())) {
                if (nullOutput) return null;
                if (rejectOutput) return SemanticValue.text("invalid");
            }
            return SemanticValue.text(name + ":" + value.text());
        }
    }
}
