package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;

import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.instance.InstanceFacts;

/** 蓝图中只表达本地组和公私域。不保存原生地址，也不把频道中的红石或流体当作资源。 */
public enum GregTechChannel {
    WIRELESS, LEGACY, ENDER_FLUID;

    public static final String LINK = "channel_link";
    public static final int MAX_GROUP = GregTechLegacyWirelessCoverProfiles.MAX_FREQUENCY - 1;

    public static GregTechChannel network(String profile) {
        if (profile == null) return null;
        switch (profile) {
            case GregTechWirelessCoverProfiles.RECEIVER_EXTERNAL:
            case GregTechWirelessCoverProfiles.RECEIVER_INTERNAL:
            case GregTechWirelessCoverProfiles.CONTROLLER:
            case GregTechWirelessCoverProfiles.ADVANCED_CONTROLLER:
            case GregTechWirelessTransmitterCoverProfiles.EXTERNAL:
            case GregTechWirelessTransmitterCoverProfiles.INTERNAL:
            case GregTechWirelessTransmitterCoverProfiles.ACTIVITY:
            case GregTechWirelessTransmitterCoverProfiles.FLUID:
            case GregTechWirelessTransmitterCoverProfiles.ITEM:
            case GregTechWirelessTransmitterCoverProfiles.MAINTENANCE:
                return WIRELESS;
            case GregTechLegacyWirelessCoverProfiles.TRANSMITTER_EXTERNAL:
            case GregTechLegacyWirelessCoverProfiles.TRANSMITTER_INTERNAL:
            case GregTechLegacyWirelessCoverProfiles.RECEIVER_EXTERNAL:
                return LEGACY;
            case GregTechTecTechCoverProfiles.ENDER_FLUID_LINK:
                return ENDER_FLUID;
            default:
                return null;
        }
    }

    public boolean sends(String profile, SemanticValue configuration) {
        if (this == ENDER_FLUID) return SemanticFields.flag(configuration, "export");
        if (this == LEGACY) return !GregTechLegacyWirelessCoverProfiles.RECEIVER_EXTERNAL.equals(profile);
        return !GregTechWirelessCoverProfiles.RECEIVER_EXTERNAL.equals(profile)
            && !GregTechWirelessCoverProfiles.RECEIVER_INTERNAL.equals(profile)
            && !GregTechWirelessCoverProfiles.CONTROLLER.equals(profile)
            && !GregTechWirelessCoverProfiles.ADVANCED_CONTROLLER.equals(profile);
    }

    public static SemanticValue link(int group, boolean restricted) {
        return SemanticValue.properties(SemanticValue.property("group", SemanticValue.intValue(group)),
            SemanticValue.property("private", SemanticValue.bool(restricted)));
    }

    static boolean validLink(String profile, SemanticValue link) {
        if (link == null) return true;
        int group = SemanticFields.integer(link, "group", 0);
        SemanticValue privacy = SemanticFields.get(link, "private");
        return network(profile) != null && group > 0 && group <= MAX_GROUP
            && privacy != null && privacy.type == SemanticValue.Type.BOOLEAN && link.propertyValues().size() == 2;
    }

    static SemanticValue project(ContentRecord record, InstanceFacts instance, GregTechCoverProfiles.Snapshot profiles) {
        SemanticValue covers = SemanticFields.get(record.value, "covers");
        if (covers == null || covers.type != SemanticValue.Type.PROPERTIES) return record.value;
        SemanticValue result = covers;
        for (Map.Entry<String, SemanticValue> entry : covers.propertyValues().entrySet()) {
            SemanticValue cover = entry.getValue();
            String profile = SemanticFields.text(cover, "profile");
            GregTechChannel network = network(profile);
            if (network == null || !GregTechCoverState.entryProblem(cover, profiles).isEmpty()) continue;
            SemanticValue link = instance.construction.retainConnections ? SemanticFields.get(cover, LINK) : null;
            SemanticValue values = SemanticFields.get(cover, "configuration");
            SemanticValue target = network.bind(instance, profile, values, link);
            // 去掉关系标记后可与真实盖板逐字段比较；旧卡仅有原生地址，不具备闭环证据。
            SemanticValue bound = SemanticFields.with(SemanticFields.without(cover, LINK), "configuration", target);
            result = SemanticFields.with(result, entry.getKey(), bound);
        }
        return result == covers ? record.value : SemanticFields.with(record.value, "covers", result);
    }

    private SemanticValue bind(InstanceFacts instance, String profile, SemanticValue values, SemanticValue link) {
        int group = SemanticFields.integer(link, "group", 0);
        boolean restricted = SemanticFields.flag(link, "private");
        // 两种无线红石的空值和零号仍是可用总线。没有连接时收发必须进入不同地址。
        int port = group == 0 ? (sends(profile, values) ? 0 : 1) : group + 1;
        if (this == LEGACY) {
            // 16 位环上平移整个组号空间，同实例的所有组与两个隔离地址均不重叠。
            int frequency = (instance.id.hashCode() + port) & GregTechLegacyWirelessCoverProfiles.MAX_FREQUENCY;
            return SemanticFields.with(SemanticFields.with(values, "frequency", SemanticValue.intValue(frequency)),
                "private_channel", SemanticValue.bool(restricted));
        }
        // 移动同一个预览后再施工，上一处已完工的装置仍在世界中。
        String key = instance.id + ":" + instance.dimension + ":" + java.util.Arrays.toString(instance.transform.cell(0, 0, 0))
            + ":" + java.util.Arrays.toString(instance.transform.basis()) + ":" + name() + ":" + port;
        String address = "qz-" + UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8));
        if (this == ENDER_FLUID) {
            // 末影流体原生以空串为停用值；私有域归新载体的实际所有者。
            return SemanticFields.with(SemanticFields.with(values, "frequency", SemanticValue.text(group == 0 ? "" : address)),
                "private_channel", SemanticValue.bool(restricted));
        }
        return SemanticFields.with(SemanticFields.with(values, "channel", SemanticValue.text(address)),
            "owner", SemanticValue.text(restricted ? instance.owner.toString() : ""));
    }
}
