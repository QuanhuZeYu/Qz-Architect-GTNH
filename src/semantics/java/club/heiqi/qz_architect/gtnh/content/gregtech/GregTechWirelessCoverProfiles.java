package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 无线通道、命名门控与控制状态持久保存；网络信号、输出和工作许可属于现场。 */
public final class GregTechWirelessCoverProfiles {
    public static final String RECEIVER_EXTERNAL = "gregtech:advanced_redstone_receiver_external",
        RECEIVER_INTERNAL = "gregtech:advanced_redstone_receiver_internal", CONTROLLER = "gregtech:wireless_controller",
        ADVANCED_CONTROLLER = "gregtech:advanced_wireless_controller";
    // GT频率文本没有独立长度上限；正文沿共同盖板额度准入，不截断通道身份。
    public static final List<String> GATES = Collections.unmodifiableList(Arrays.asList("and", "nand", "or", "nor", "single_source"));
    public static final List<String> STATES = Collections.unmodifiableList(Arrays.asList(
        "enable_with_signal", "disable_with_signal", "disabled", "enable_with_signal_safe", "disable_with_signal_safe"));
    private static final GregTechCoverProfiles.Profile RECEIVER = new WirelessProfile(false), CONTROL = new WirelessProfile(true);

    private GregTechWirelessCoverProfiles() {}
    public static GregTechCoverProfiles.Profile receiver() { return RECEIVER; }
    public static GregTechCoverProfiles.Profile controller() { return CONTROL; }

    /** 空串是公共通道，私有通道保存完整UUID；不按目标机器或施工玩家重新绑定。 */
    public static boolean ownerValid(String value) {
        if (value == null) return false;
        if (value.isEmpty()) return true;
        if (value.length() != 36) return false;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (i == 8 || i == 13 || i == 18 || i == 23) { if (c != '-') return false; }
            else if (!(c >= '0' && c <= '9' || c >= 'a' && c <= 'f')) return false;
        }
        return true;
    }

    private static final class WirelessProfile implements GregTechCoverProfiles.Profile {
        private final boolean controller;
        WirelessProfile(boolean controller) { this.controller = controller; }
        @Override public long maximumInterpretationBytes() { return 0; }
        @Override public String problem(SemanticValue values) {
            if (values == null || values.type != SemanticValue.Type.PROPERTIES || values.propertyValues().size() != (controller ? 4 : 3))
                return "无线接收盖板配置字段不完整";
            SemanticValue channel = SemanticFields.get(values, "channel"), owner = SemanticFields.get(values, "owner");
            if (channel == null || channel.type != SemanticValue.Type.TEXT) return "无线通道需要TEXT";
            if (owner == null || owner.type != SemanticValue.Type.TEXT || !ownerValid(owner.text()))
                return "无线owner需要空串或规范UUID";
            if (!GATES.contains(SemanticFields.text(values, "gate"))) return "无线接收门控未知";
            if (controller && !STATES.contains(SemanticFields.text(values, "state"))) return "无线控制状态未知";
            return "";
        }
        @Override public SemanticValue transform(SemanticValue values, SpatialTransform transform) { return values; }
    }
}
