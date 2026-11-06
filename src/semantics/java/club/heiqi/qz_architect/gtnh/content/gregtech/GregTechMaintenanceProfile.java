package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 四个维护成品的本地布局。物理姿态由既有alignment唯一表达，维修与vis缓冲沿正常生命周期。 */
public final class GregTechMaintenanceProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:maintenance";
    public static final GregTechMaintenanceProfile INSTANCE = new GregTechMaintenanceProfile();
    private static final Set<String> SOURCE = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(
        "mRotation", "mFluid", "airBuffer", "earthBuffer", "fireBuffer", "waterBuffer", "orderBuffer", "entropyBuffer",
        "wrench", "screwdriver", "softMallet", "hardHammer", "solderingTool", "crowbar")));
    private GregTechMaintenanceProfile() {}
    public static String machine(int id) { return id == 90 ? "hatch.maintenance" : id == 111 ? "hatch.maintenance.auto" : id == 15753 ? "hatch.maintenance.magic" : id == 15497 ? "debug.tt.maintenance" : null; }
    public static int nativeId(String machine) { for (int id : new int[] {90, 111, 15753, 15497}) if (machine(id).equals(machine)) return id; return -1; }
    public static int tier(int id) { return id == 90 ? 1 : id == 111 ? 6 : id == 15753 ? 5 : id == 15497 ? 8 : -1; }
    public static int slots(int id) { return tier(id) < 0 ? -1 : id == 111 ? 4 : 1; }
    public static boolean automatic(int id) { return id == 111; }
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return SOURCE; }
    @Override public String sourceProblem(SemanticValue source) {
        if (source == null) return "";
        if (source.type != SemanticValue.Type.PROPERTIES) return "维护来源须为compound";
        SemanticValue rotation = SemanticFields.get(source, "mRotation");
        // 本族只验证玩家姿态；继承mFluid和魔法维修过程仅保raw，不要求可供给罐或已修状态。
        return rotation == null || rotation.type == SemanticValue.Type.BYTE && rotation.bits() >= 0 && rotation.bits() <= 3 ? "" : "维护来源mRotation须为四向BYTE";
    }
    @Override public String validate(SemanticValue value) { return value != null && value.type == SemanticValue.Type.PROPERTIES && value.propertyValues().isEmpty() ? "" : "维护marker须为空配置"; }
    @Override public String validate(SemanticValue value, SemanticValue state) {
        String invalid = validate(value); if (!invalid.isEmpty()) return invalid;
        int id = nativeId(SemanticFields.text(state, "machine")); if (id < 0) return "维护marker只属于四个固定成品";
        SemanticValue pose = GregTechMetaProfiles.values(state, GregTechAlignmentProfile.ID);
        invalid = new GregTechAlignmentProfile().validate(pose); if (!invalid.isEmpty()) return invalid;
        if (SemanticFields.flag(pose, "mirrored")) return "维护原生姿态不支持镜像";
        SemanticValue inventory = SemanticFields.get(state, "inventory"); if (inventory == null) return "";
        if (SemanticFields.integer(inventory, "slots", -1) != slots(id)) return "维护库存须保持原生backing槽数";
        SemanticValue items = SemanticFields.get(inventory, "items"); if (items == null || items.type != SemanticValue.Type.LIST) return "维护库存缺少items";
        for (SemanticValue entry : items.list()) {
            int slot = SemanticFields.integer(entry, "slot", -1);
            if (!automatic(id) || slot < 0 || slot >= slots(id)) return "维护工具交互phantom不属于真实材料槽";
        }
        return "";
    }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return validate(value).isEmpty() ? value : null; }
}
