package club.heiqi.qz_architect.gtnh.content.malisisdoors;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;
import club.heiqi.qz_architect.core.space.SpatialTransform.Axis;
import club.heiqi.qz_architect.core.space.SpatialTransform.Frame;

public class MalisisDoorsStateTest {
    private static final String MIXER = "malisisdoors:block_mixer";
    private static final String FACTORY = "malisisdoors:door_factory";
    private static final String DOOR = "malisisdoors:door_acacia";
    private static final String CUSTOM_DOOR = "malisisdoors:custom_door";

    @Test public void accessorsTolerateAbsentMalformedAndWrongTypedFields() {
        for (SemanticValue state : new SemanticValue[] { null, SemanticValue.text("非属性"),
            SemanticValue.bool(true), SemanticValue.properties() }) {
            assertNull(MalisisDoorsState.text(state, "facing"));
            assertFalse(MalisisDoorsState.flag(state, "unoriented"));
        }
        SemanticValue state = fields("facing", SemanticValue.intValue(1), "unoriented", SemanticValue.text("true"),
            "name", SemanticValue.text(""), "enabled", SemanticValue.bool(true), "disabled", SemanticValue.bool(false),
            "numeric", SemanticValue.intValue(1));
        assertNull(MalisisDoorsState.text(state, "facing"));
        assertNull(MalisisDoorsState.text(state, "missing"));
        assertEquals("", MalisisDoorsState.text(state, "name"));
        assertFalse(MalisisDoorsState.flag(state, "unoriented"));
        assertFalse(MalisisDoorsState.flag(state, "numeric"));
        assertFalse(MalisisDoorsState.flag(state, "disabled"));
        assertTrue(MalisisDoorsState.flag(state, "enabled"));
        assertEquals(SemanticValue.text("true"), state.propertyValues().get("unoriented"));
    }

    @Test public void machinesClearOnlyTrueUnorientedAfterLeavingSouthWithoutChangingInput() {
        SpatialTransform turn = identity().rotate(Axis.Y, 1, Frame.WORLD);
        for (String contract : new String[] { MIXER, FACTORY }) {
            SemanticValue source = machine("south", SemanticValue.bool(true));
            assertEquals(machine("east", SemanticValue.bool(false)), MalisisDoorsState.transform(contract, source, turn));
            assertEquals(machine("south", SemanticValue.bool(true)), source);
            for (SemanticValue flag : new SemanticValue[] { SemanticValue.bool(false), SemanticValue.text("true"),
                SemanticValue.intValue(1) }) {
                SemanticValue unchangedFlag = machine("south", flag);
                assertEquals(machine("east", flag), MalisisDoorsState.transform(contract, unchangedFlag, turn));
                assertEquals(machine("south", flag), unchangedFlag);
            }
            SemanticValue missing = fields("facing", SemanticValue.text("south"));
            assertEquals(fields("facing", SemanticValue.text("east")), MalisisDoorsState.transform(contract, missing, turn));
            assertEquals(fields("facing", SemanticValue.text("south")), missing);
        }
    }

    @Test public void southAndOtherFamiliesKeepTheUnorientedFlag() {
        for (String contract : new String[] { MIXER, FACTORY }) {
            SemanticValue south = machine("south", SemanticValue.bool(true));
            assertEquals(south, MalisisDoorsState.transform(contract, south, identity()));
            assertEquals(south, MalisisDoorsState.transform(contract, machine("west", SemanticValue.bool(true)),
                identity().rotate(Axis.Y, 1, Frame.WORLD)));
        }
        for (String contract : new String[] { DOOR, "malisisdoors:acaciaFenceGate", "malisisdoors:player_sensor",
            "malisisdoors:mixed_block", "malisisdoors:vanishing_block" }) {
            SemanticValue source = machine("south", SemanticValue.bool(true));
            assertEquals(machine("east", SemanticValue.bool(true)), MalisisDoorsState.transform(contract, source,
                identity().rotate(Axis.Y, 1, Frame.WORLD)));
            assertEquals(machine("south", SemanticValue.bool(true)), source);
        }
    }

    @Test public void uprightDoorsPreserveRoleAndReflectHingeButRejectTiltAndInversion() {
        SemanticValue source = fields("facing", SemanticValue.text("east"), "hinge", SemanticValue.text("left"),
            "role", SemanticValue.text("upper"), "open", SemanticValue.bool(true));
        for (String contract : new String[] { DOOR, CUSTOM_DOOR }) {
            assertEquals(fields("facing", SemanticValue.text("west"), "hinge", SemanticValue.text("right"),
                "role", SemanticValue.text("upper"), "open", SemanticValue.bool(true)),
                MalisisDoorsState.transform(contract, source, identity().mirror(Axis.X, Frame.WORLD)));
            assertNull(MalisisDoorsState.transform(contract, source, identity().rotate(Axis.X, 1, Frame.WORLD)));
            assertNull(MalisisDoorsState.transform(contract, source, identity().mirror(Axis.Y, Frame.WORLD)));
        }
        assertEquals(fields("facing", SemanticValue.text("east"), "hinge", SemanticValue.text("left"),
            "role", SemanticValue.text("upper"), "open", SemanticValue.bool(true)), source);
    }

    @Test public void halfPlaneContentsExchangeHalvesButCannotBecomeVerticalPlanes() {
        for (String contract : new String[] { "malisisdoors:iron_trapdoor", "malisisdoors:rustyHatch" }) {
            for (String half : new String[] { "top", "bottom" }) {
                SemanticValue source = fields("facing", SemanticValue.text("south"), "half", SemanticValue.text(half));
                assertEquals(fields("facing", SemanticValue.text("south"), "half",
                    SemanticValue.text("top".equals(half) ? "bottom" : "top")),
                    MalisisDoorsState.transform(contract, source, identity().mirror(Axis.Y, Frame.WORLD)));
                assertNull(MalisisDoorsState.transform(contract, source, identity().rotate(Axis.X, 1, Frame.WORLD)));
                assertEquals(fields("facing", SemanticValue.text("south"), "half", SemanticValue.text(half)), source);
            }
        }
    }

    @Test public void sensorMixedAndVanishingSupportAllSixFacingsWhileUprightFamiliesRejectTilt() {
        String[] expected = { "south", "east", "north", "west", "down", "up" };
        SpatialTransform[] transforms = { identity(), identity().rotate(Axis.Y, 1, Frame.WORLD),
            identity().rotate(Axis.Y, 2, Frame.WORLD), identity().rotate(Axis.Y, 3, Frame.WORLD),
            identity().rotate(Axis.X, 1, Frame.WORLD), identity().rotate(Axis.X, 3, Frame.WORLD) };
        SemanticValue source = fields("facing", SemanticValue.text("south"));
        for (String contract : new String[] { "malisisdoors:player_sensor", "malisisdoors:mixed_block",
            "malisisdoors:vanishing_block" }) {
            for (int i = 0; i < transforms.length; i++) {
                assertEquals(contract + " " + expected[i], fields("facing", SemanticValue.text(expected[i])),
                    MalisisDoorsState.transform(contract, source, transforms[i]));
            }
            assertNull(MalisisDoorsState.transform(contract, fields("facing", SemanticValue.text("diagonal")), identity()));
        }
        for (String contract : new String[] { MIXER, FACTORY, DOOR, "malisisdoors:acaciaFenceGate" }) {
            assertNull(MalisisDoorsState.transform(contract, source, transforms[4]));
        }
        assertEquals(fields("facing", SemanticValue.text("south")), source);
    }

    @Test public void actualDoorRolesFindOnlyOppositePartnersAndUnknownContractsReject() {
        SemanticValue upper = fields("role", SemanticValue.text("upper"));
        SemanticValue lower = fields("role", SemanticValue.text("lower"));
        SemanticValue malformed = fields("role", SemanticValue.intValue(1));
        for (String contract : new String[] { DOOR, CUSTOM_DOOR }) {
            assertArrayEquals(new int[] { 0, -1, 0 }, MalisisDoorsState.companionOffset(contract, upper));
            assertArrayEquals(new int[] { 0, 1, 0 }, MalisisDoorsState.companionOffset(contract, lower));
            assertArrayEquals(new int[] { 0, 1, 0 }, MalisisDoorsState.companionOffset(contract, malformed));
            assertNull(MalisisDoorsState.companionOffset(contract, null));
        }
        assertTrue(MalisisDoorsState.matchesCompanion(upper, lower));
        assertTrue(MalisisDoorsState.matchesCompanion(lower, upper));
        assertFalse(MalisisDoorsState.matchesCompanion(upper, upper));
        assertFalse(MalisisDoorsState.matchesCompanion(lower, lower));
        assertFalse(MalisisDoorsState.matchesCompanion(upper, malformed));
        assertFalse(MalisisDoorsState.matchesCompanion(null, lower));
        assertNull(MalisisDoorsState.companionOffset(MIXER, lower));
        assertNull(MalisisDoorsState.companionOffset("malisisdoors:unknown", lower));
        assertNull(MalisisDoorsState.transform("malisisdoors:unknown", lower, identity()));
        assertNull(MalisisDoorsState.transform(DOOR, null, identity()));
        assertNull(MalisisDoorsState.transform(DOOR, SemanticValue.text("非属性"), identity()));
        assertEquals(fields("role", SemanticValue.text("upper")), upper);
        assertEquals(fields("role", SemanticValue.text("lower")), lower);
    }

    private static SpatialTransform identity() {
        return SpatialTransform.identity(1, 1, 1);
    }

    private static SemanticValue machine(String facing, SemanticValue unoriented) {
        return fields("facing", SemanticValue.text(facing), "unoriented", unoriented,
            "properties", fields("source", SemanticValue.text("保留来源")));
    }

    private static SemanticValue fields(Object... entries) {
        SemanticValue.Property[] properties = new SemanticValue.Property[entries.length / 2];
        for (int i = 0; i < properties.length; i++)
            properties[i] = SemanticValue.property((String) entries[i * 2], (SemanticValue) entries[i * 2 + 1]);
        return SemanticValue.properties(properties);
    }
}
