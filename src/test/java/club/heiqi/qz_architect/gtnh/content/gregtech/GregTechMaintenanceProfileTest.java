package club.heiqi.qz_architect.gtnh.content.gregtech;

import static org.junit.Assert.*;

import java.util.Arrays;
import org.junit.Test;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

public class GregTechMaintenanceProfileTest {
    private static final GregTechMaintenanceProfile PROFILE = GregTechMaintenanceProfile.INSTANCE;
    private static final SemanticValue MARKER = SemanticValue.properties();
    private static final String PHANTOM = "维护工具交互phantom不属于真实材料槽";

    @Test public void fourFinishedMachinesKeepTheirCompletePublicSpecifications() {
        assertMachine(90, "hatch.maintenance", 1, 1, false);
        assertMachine(111, "hatch.maintenance.auto", 6, 4, true);
        assertMachine(15753, "hatch.maintenance.magic", 5, 1, false);
        assertMachine(15497, "debug.tt.maintenance", 8, 1, false);
    }

    @Test public void unknownIdsAndExactNamesKeepTheirFallbacks() {
        for (int id : new int[] {Integer.MIN_VALUE, Integer.MAX_VALUE, -1, 0}) {
            assertNull(GregTechMaintenanceProfile.machine(id));
            assertEquals(-1, GregTechMaintenanceProfile.tier(id));
            assertEquals(-1, GregTechMaintenanceProfile.slots(id));
            assertFalse(GregTechMaintenanceProfile.automatic(id));
        }
        for (String machine : new String[] {null, "", "unknown", "Hatch.maintenance", "hatch.maintenance.AUTO"}) {
            assertEquals(-1, GregTechMaintenanceProfile.nativeId(machine));
        }
    }

    @Test public void markerPoseAndInventoryKeepAdmissionAndFirstProblemOrder() {
        SemanticValue unknown = state("unknown");
        assertEquals("维护marker须为空配置", PROFILE.validate(null, unknown));
        assertEquals("维护marker须为空配置", PROFILE.validate(SemanticValue.bool(false), unknown));
        assertEquals("维护marker须为空配置", PROFILE.validate(
            SemanticValue.properties(SemanticValue.property("extra", SemanticValue.intValue(0))), unknown));
        assertEquals("维护marker只属于四个固定成品", PROFILE.validate(MARKER, unknown));
        assertEquals("维护marker只属于四个固定成品", PROFILE.validate(MARKER, SemanticValue.properties()));
        SemanticValue noPose = SemanticValue.properties(
            SemanticValue.property("machine", SemanticValue.text("hatch.maintenance.auto")),
            SemanticValue.property("inventory", SemanticValue.text("坏库存")));
        assertEquals("GT姿态需要forward/up/mirrored三项", PROFILE.validate(MARKER, noPose));

        for (String machine : new String[] {"hatch.maintenance", "hatch.maintenance.magic", "debug.tt.maintenance"}) {
            SemanticValue manual = state(machine);
            assertEquals("", PROFILE.validate(MARKER, manual));
            assertEquals("", PROFILE.validate(MARKER, withInventory(manual, inventory(1))));
            assertEquals(PHANTOM, PROFILE.validate(MARKER, withInventory(manual, inventory(1, materialSlot(0)))));
        }
        SemanticValue automatic = state("hatch.maintenance.auto");
        assertEquals("", PROFILE.validate(MARKER, automatic));
        assertEquals("", PROFILE.validate(MARKER, withInventory(automatic, inventory(4, materialSlot(0), materialSlot(3)))));
        assertEquals(PHANTOM, PROFILE.validate(MARKER, withInventory(automatic, inventory(4, materialSlot(-1)))));
        assertEquals(PHANTOM, PROFILE.validate(MARKER, withInventory(automatic, inventory(4, materialSlot(4)))));
        SemanticValue badSlotsAndItems = SemanticValue.properties(
            SemanticValue.property("slots", SemanticValue.intValue(1)),
            SemanticValue.property("items", SemanticValue.text("坏items")));
        assertEquals("维护库存须保持原生backing槽数", PROFILE.validate(MARKER, withInventory(automatic, badSlotsAndItems)));
        SemanticValue badItems = SemanticFields.with(badSlotsAndItems, "slots", SemanticValue.intValue(4));
        assertEquals("维护库存缺少items", PROFILE.validate(MARKER, withInventory(automatic, badItems)));
        SemanticValue missingItems = SemanticValue.properties(SemanticValue.property("slots", SemanticValue.intValue(4)));
        assertEquals("维护库存缺少items", PROFILE.validate(MARKER, withInventory(automatic, missingItems)));
    }

    private static void assertMachine(int id, String machine, int tier, int slots, boolean automatic) {
        assertEquals(machine, GregTechMaintenanceProfile.machine(id));
        assertEquals(id, GregTechMaintenanceProfile.nativeId(machine));
        assertEquals(tier, GregTechMaintenanceProfile.tier(id));
        assertEquals(slots, GregTechMaintenanceProfile.slots(id));
        assertEquals(automatic, GregTechMaintenanceProfile.automatic(id));
    }

    private static SemanticValue state(String machine) {
        return SemanticValue.properties(
            SemanticValue.property("machine", SemanticValue.text(machine)),
            SemanticValue.property("profiles", SemanticValue.properties(SemanticValue.property(
                GregTechAlignmentProfile.ID, GregTechAlignmentProfile.pose("north", "up", true)))));
    }

    private static SemanticValue withInventory(SemanticValue state, SemanticValue inventory) {
        return SemanticFields.with(state, "inventory", inventory);
    }

    private static SemanticValue inventory(int slots, SemanticValue... items) {
        return SemanticValue.properties(
            SemanticValue.property("slots", SemanticValue.intValue(slots)),
            SemanticValue.property("items", SemanticValue.list(Arrays.asList(items))));
    }

    private static SemanticValue materialSlot(int slot) {
        return SemanticValue.properties(
            SemanticValue.property("slot", SemanticValue.intValue(slot)),
            SemanticValue.property("item", SemanticValue.properties(
                SemanticValue.property("identity", SemanticValue.text("test:maintenance_material")),
                SemanticValue.property("damage", SemanticValue.intValue(0)),
                SemanticValue.property("count", SemanticValue.intValue(1)))));
    }
}
