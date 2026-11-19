package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 发布器只保存频道与检测策略；网络信号和检测器本面红石由原生tick派生。 */
public final class GregTechWirelessTransmitterCoverProfiles {
    public static final String EXTERNAL = "gregtech:advanced_redstone_transmitter_external",
        INTERNAL = "gregtech:advanced_redstone_transmitter_internal", ACTIVITY = "gregtech:wireless_activity_detector",
        FLUID = "gregtech:wireless_fluid_detector", ITEM = "gregtech:wireless_item_detector",
        MAINTENANCE = "gregtech:wireless_maintenance_detector";
    public static final List<String> ACTIVITY_MODES = Collections.unmodifiableList(Arrays.asList(
        "recipe_progress", "machine_idle", "machine_enabled"));
    public static final List<String> MAINTENANCE_MODES = Collections.unmodifiableList(Arrays.asList(
        "no_issue", "one_issue", "two_issues", "three_issues", "four_issues", "five_issues", "rotor_80", "rotor_100"));

    private GregTechWirelessTransmitterCoverProfiles() {}
    public static Kind transmitter() { return Kind.TRANSMITTER; }
    public static Kind activity() { return Kind.ACTIVITY; }
    public static Kind fluid() { return Kind.FLUID; }
    public static Kind item() { return Kind.ITEM; }
    public static Kind maintenance() { return Kind.MAINTENANCE; }

    /** 两种发送器共享同一纯配置，其余形状与原生检测实体一一对应。 */
    public enum Kind implements GregTechCoverProfiles.Profile {
        TRANSMITTER(3, Collections.emptyList()), ACTIVITY(5, ACTIVITY_MODES), FLUID(5, Collections.emptyList()),
        ITEM(6, Collections.emptyList()), MAINTENANCE(5, MAINTENANCE_MODES);

        public final int fields;
        public final List<String> modes;
        Kind(int fields, List<String> modes) { this.fields = fields; this.modes = modes; }
        public boolean detector() { return this != TRANSMITTER; }
        public boolean quantity() { return this == FLUID || this == ITEM; }
        @Override public long maximumInterpretationBytes() { return 0; }
        @Override public String problem(SemanticValue values) {
            if (values == null || values.type != SemanticValue.Type.PROPERTIES || values.propertyValues().size() != fields)
                return "无线发布盖板配置字段不完整";
            SemanticValue channel = SemanticFields.get(values, "channel"), owner = SemanticFields.get(values, "owner");
            if (channel == null || channel.type != SemanticValue.Type.TEXT) return "无线通道需要TEXT";
            if (owner == null || owner.type != SemanticValue.Type.TEXT || !GregTechWirelessCoverProfiles.ownerValid(owner.text()))
                return "无线owner需要空串或规范UUID";
            if (!typed(values, "invert", SemanticValue.Type.BOOLEAN)) return "无线反相需要BOOLEAN";
            if (detector() && !typed(values, "physical", SemanticValue.Type.BOOLEAN)) return "无线物理输出需要BOOLEAN";
            // 原生setter和现代流体GUI允许有符号阈值；完整保留配置，不按当前容量或目标库存裁剪。
            if (quantity() && !typed(values, "threshold", SemanticValue.Type.INT)) return "无线检测阈值需要INT";
            if (this == ITEM) {
                SemanticValue slot = SemanticFields.get(values, "slot");
                if (slot == null || slot.type != SemanticValue.Type.INT || slot.bits() < -1) return "无线物品检测槽需要-1或非负INT";
            }
            if (!modes.isEmpty() && !modes.contains(SemanticFields.text(values, "mode"))) return "无线检测模式未知";
            return "";
        }
        @Override public SemanticValue transform(SemanticValue values, SpatialTransform transform) { return values; }
    }
    private static boolean typed(SemanticValue values, String key, SemanticValue.Type type) {
        SemanticValue value = SemanticFields.get(values, key);
        return value != null && value.type == type;
    }
}
