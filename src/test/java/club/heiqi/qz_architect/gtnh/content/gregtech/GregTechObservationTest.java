package club.heiqi.qz_architect.gtnh.content.gregtech;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

import club.heiqi.qz_architect.core.content.ContentRegistry;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

public class GregTechObservationTest {
    private final ContentRegistry<GregTechMetaProfiles.Profile> profiles = GregTechMetaProfiles.defaults();

    @Test public void machineObservationKeepsActualValuesOnlyForDeclaredResourceDimensions() {
        SemanticValue raw = fields("mStoredEnergy", SemanticValue.longValue(7), "mStoredSteam", SemanticValue.longValue(11));
        SemanticValue observed = SemanticFields.with(fullMachine(), "properties", raw);
        observed = SemanticFields.with(observed, "source", SemanticValue.text("原生捕获"));
        observed = SemanticFields.with(observed, "semantic_gap", SemanticValue.text("所属能力缺口"));
        observed = SemanticFields.with(observed, "color", SemanticValue.intValue(3));
        SemanticValue target = machine(fields("stored_energy", SemanticValue.longValue(0)));

        SemanticValue result = GregTechMachines.observation(observed, target, profiles);

        assertEquals(fields("stored_energy", SemanticValue.longValue(7)), get(result, "resources"));
        assertNull(get(result, "color"));
        assertSame(raw, get(result, "properties"));
        assertEquals(SemanticValue.text("原生捕获"), get(result, "source"));
        assertEquals(SemanticValue.text("所属能力缺口"), get(result, "semantic_gap"));
        assertEquals(get(fullMachine(), "resources"), get(observed, "resources"));
        assertEquals(SemanticValue.intValue(3), get(observed, "color"));
        assertEquals(machine(fields("stored_energy", SemanticValue.longValue(0))), target);
    }

    @Test public void absentTargetResourcesRemoveTheObservationDimension() {
        SemanticValue observed = fullMachine();
        SemanticValue target = machine(null);

        assertNull(get(GregTechMachines.observation(observed, target, profiles), "resources"));
        assertNull(get(GregTechMetaResources.observation(observed, target), "resources"));
        assertEquals(fullMachine(), observed);
        assertEquals(machine(null), target);
    }

    @Test public void explicitlyEmptyResourcesBlockLegacySourcePromotion() {
        SemanticValue raw = fields("mStoredEnergy", SemanticValue.longValue(0));
        SemanticValue target = SemanticFields.with(machine(SemanticValue.properties()), "properties", raw);
        SemanticValue observed = fullMachine();

        assertEquals(SemanticValue.properties(), get(GregTechMachines.observation(observed, target, profiles), "resources"));
        assertEquals(SemanticValue.properties(), get(GregTechMetaResources.observation(observed, target), "resources"));
        assertSame(raw, get(target, "properties"));
        assertEquals(SemanticValue.properties(), get(target, "resources"));
        assertEquals(fullMachine(), observed);
    }

    @Test public void publicResourceObservationStillMigratesLegacyRootsAndSourceDefaults() {
        SemanticValue observed = fields("stored_energy", SemanticValue.longValue(7),
            "stored_steam", SemanticValue.longValue(11), "fluids", fields("mFluid", legacyFluid("water", 10)));
        SemanticValue raw = fields("mStoredEnergy", SemanticValue.longValue(0));
        SemanticValue target = fields("properties", raw);

        SemanticValue result = GregTechMetaResources.observation(observed, target);

        assertEquals(fields("resources", fields("stored_energy", SemanticValue.longValue(7))), result);
        assertEquals(fields("stored_energy", SemanticValue.longValue(7), "stored_steam", SemanticValue.longValue(11),
            "fluids", fields("mFluid", legacyFluid("water", 10))), observed);
        assertEquals(fields("properties", raw), target);
    }

    @Test public void builtInMultiInputMigratesNumberedSlotsAndExcludesParentMirror() {
        SemanticValue layout = fields("gregtech:multi_input_layout", fields("slot_count", SemanticValue.intValue(4)));
        SemanticValue raw = fields("mFluid", legacyFluid("water", 10), "mFluid0", legacyFluid("water", 10),
            "mFluid3", legacyFluid("lava", 2));
        SemanticValue observed = fields("machine", SemanticValue.text("gt.blockmachines.hatch.multiinput"),
            "profiles", layout, "properties", raw, "fluids", raw);
        SemanticValue target = fields("profiles", layout, "resources",
            fields("fluids", fields("input_0", fluid("water", 0))));
        SemanticValue expected = fields("fluids", fields("input_0", fluid("water", 10), "input_3", fluid("lava", 2)));

        SemanticValue machineResult = GregTechMachines.observation(observed, target, profiles);
        SemanticValue publicResult = GregTechMetaResources.observation(observed, target);

        assertEquals(expected, get(machineResult, "resources"));
        assertEquals(expected, get(publicResult, "resources"));
        assertEquals(layout, get(machineResult, "profiles"));
        assertSame(raw, get(machineResult, "properties"));
        assertSame(raw, get(publicResult, "properties"));
        assertNull(get(machineResult, "fluids"));
        assertSame(raw, get(observed, "fluids"));
        assertEquals(fields("profiles", layout, "resources", fields("fluids", fields("input_0", fluid("water", 0)))), target);
    }

    @Test public void malformedTargetResourcesKeepTheOriginalShapeException() {
        SemanticValue observed = fullMachine();
        SemanticValue target = machine(SemanticValue.text("坏资源形状"));

        IllegalStateException machineFailure = assertThrows(IllegalStateException.class,
            () -> GregTechMachines.observation(observed, target, profiles));
        IllegalStateException publicFailure = assertThrows(IllegalStateException.class,
            () -> GregTechMetaResources.observation(observed, target));

        assertEquals("值类型：TEXT，需要：PROPERTIES", machineFailure.getMessage());
        assertEquals("值类型：TEXT，需要：PROPERTIES", publicFailure.getMessage());
        assertEquals(fullMachine(), observed);
        assertEquals(machine(SemanticValue.text("坏资源形状")), target);
    }

    @Test public void malformedObservedResourcesKeepTheValueSourceAndDiagnostic() {
        SemanticValue raw = fields("mStoredEnergy", SemanticValue.longValue(7));
        SemanticValue observed = fields("resources", SemanticValue.text("坏资源形状"), "properties", raw,
            "source", SemanticValue.text("原生捕获"));
        SemanticValue target = machine(fields("stored_energy", SemanticValue.longValue(0)));

        SemanticValue machineResult = GregTechMachines.observation(observed, target, profiles);
        SemanticValue publicResult = GregTechMetaResources.observation(observed, target);

        for (SemanticValue result : new SemanticValue[] {machineResult, publicResult}) {
            assertEquals(SemanticValue.text("坏资源形状"), get(result, "resources"));
            assertEquals(SemanticValue.text("GT正式resources不是compound"), get(result, "semantic_gap"));
            assertSame(raw, get(result, "properties"));
            assertEquals(SemanticValue.text("原生捕获"), get(result, "source"));
        }
        assertNull(get(observed, "semantic_gap"));
        assertEquals(SemanticValue.text("坏资源形状"), get(observed, "resources"));
    }

    private static SemanticValue fullMachine() {
        return machine(fields("stored_energy", SemanticValue.longValue(7), "stored_steam", SemanticValue.longValue(11),
            "fluids", fields("input", fluid("water", 10))));
    }

    private static SemanticValue machine(SemanticValue resources) {
        SemanticValue value = fields("machine", SemanticValue.text("gt.blockmachines.basicmachine.macerator.tier.01"));
        return resources == null ? value : SemanticFields.with(value, "resources", resources);
    }

    private static SemanticValue fluid(String name, int amount) {
        return fields("fluid", SemanticValue.text(name), "amount", SemanticValue.intValue(amount));
    }

    private static SemanticValue legacyFluid(String name, int amount) {
        return fields("FluidName", SemanticValue.text(name), "Amount", SemanticValue.intValue(amount));
    }

    private static SemanticValue get(SemanticValue value, String name) {
        return SemanticFields.get(value, name);
    }

    private static SemanticValue fields(Object... pairs) {
        SemanticValue.Property[] properties = new SemanticValue.Property[pairs.length / 2];
        for (int i = 0; i < properties.length; i++)
            properties[i] = SemanticValue.property((String) pairs[i * 2], (SemanticValue) pairs[i * 2 + 1]);
        return SemanticValue.properties(properties);
    }
}
