package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 四个维护成品的本地布局。物理姿态由既有alignment唯一表达，维修与vis缓冲沿正常生命周期。 */
public final class GregTechMaintenanceProfile implements GregTechInvariantProfile {
    public static final String ID = "gregtech:maintenance";
    public static final GregTechMaintenanceProfile INSTANCE = new GregTechMaintenanceProfile();
    private static final Set<String> SOURCE = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(
        "mRotation", "mFluid")));
    private GregTechMaintenanceProfile() {}
    private static final Entry[] MACHINES = {
        new Entry(90, "hatch.maintenance", 1, 1, false),
        new Entry(111, "hatch.maintenance.auto", 6, 4, true),
        new Entry(15753, "hatch.maintenance.magic", 5, 1, false),
        new Entry(15497, "debug.tt.maintenance", 8, 1, false)
    };

    private static final class Entry {
        final int id, tier, slots;
        final String name;
        final boolean automatic;
        Entry(int id, String name, int tier, int slots, boolean automatic) {
            this.id = id; this.name = name; this.tier = tier; this.slots = slots; this.automatic = automatic;
        }
    }

    private static Entry find(int id) {
        for (Entry entry : MACHINES) if (entry.id == id) return entry;
        return null;
    }

    private static Entry find(String machine) {
        for (Entry entry : MACHINES) if (entry.name.equals(machine)) return entry;
        return null;
    }

    public static String machine(int id) { Entry entry = find(id); return entry == null ? null : entry.name; }
    public static int nativeId(String machine) { Entry entry = find(machine); return entry == null ? -1 : entry.id; }
    public static int tier(int id) { Entry entry = find(id); return entry == null ? -1 : entry.tier; }
    public static int slots(int id) { Entry entry = find(id); return entry == null ? -1 : entry.slots; }
    public static boolean automatic(int id) { Entry entry = find(id); return entry != null && entry.automatic; }
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return SOURCE; }
    @Override public String validate(SemanticValue value) { return value != null && value.type == SemanticValue.Type.PROPERTIES && value.propertyValues().isEmpty() ? "" : "维护marker须为空配置"; }
    @Override public String validate(SemanticValue value, SemanticValue state) {
        String invalid = validate(value); if (!invalid.isEmpty()) return invalid;
        int id = nativeId(SemanticFields.text(state, "machine")); if (id < 0) return "维护marker只属于四个固定成品";
        SemanticValue pose = GregTechMetaProfiles.values(state, GregTechAlignmentProfile.ID);
        invalid = new GregTechAlignmentProfile().validate(pose); if (!invalid.isEmpty()) return invalid;
        // 镜像属于合法纯语义；原生无flip的安装资格由宿主MaintenanceCodec裁决。
        SemanticValue inventory = SemanticFields.get(state, "inventory"); if (inventory == null) return "";
        if (SemanticFields.integer(inventory, "slots", -1) != slots(id)) return "维护库存须保持原生backing槽数";
        SemanticValue items = SemanticFields.get(inventory, "items"); if (items == null || items.type != SemanticValue.Type.LIST) return "维护库存缺少items";
        for (SemanticValue entry : items.list()) {
            int slot = SemanticFields.integer(entry, "slot", -1);
            if (!automatic(id) || slot < 0 || slot >= slots(id)) return "维护工具交互phantom不属于真实材料槽";
        }
        return "";
    }
}
