package club.heiqi.qz_architect.gtnh.content.enderio.channel;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.regex.Pattern;

import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.instance.InstanceFacts;

/** 蓝图只持有分类型、收发方向和公私域的本地图号。投影时再为整个实例派生独立地址空间。 */
public final class ChannelLinks {
    public static final String LINKS = "channel_links";
    public static final String SCOPE = "channel_scope";
    public static final String PRIVATE_KEY = "private_scope";
    private static final Pattern TOKEN = Pattern.compile("[a-zA-Z0-9_-]{22}");

    public enum Port {
        PUBLIC_SEND(true, false),
        PUBLIC_RECEIVE(false, false),
        PRIVATE_SEND(true, true),
        PRIVATE_RECEIVE(false, true);

        public final boolean send;
        public final boolean restricted;

        Port(boolean send, boolean restricted) {
            this.send = send;
            this.restricted = restricted;
        }
    }

    private ChannelLinks() {}

    /** 收发集合无顺序。按组号规范化后，原生 HashSet 迭代顺序不影响现场比较。 */
    public static final class Builder {
        private final Map<String, Map<String, TreeSet<Integer>>> types = new TreeMap<>();

        public void add(String type, Port port, int group) {
            types.computeIfAbsent(type, ignored -> new TreeMap<>())
                .computeIfAbsent(port.name(), ignored -> new TreeSet<>()).add(group);
        }

        public SemanticValue value() {
            Map<String, SemanticValue> result = new TreeMap<>();
            types.forEach((type, ports) -> {
                Map<String, SemanticValue> values = new TreeMap<>();
                ports.forEach((port, numbers) -> {
                    List<SemanticValue> groups = new ArrayList<>(numbers.size());
                    for (int number : numbers) groups.add(SemanticValue.intValue(number));
                    values.put(port, SemanticValue.list(groups));
                });
                result.put(type, SemanticFields.value(values));
            });
            return SemanticFields.value(result);
        }
    }

    static String problem(SemanticValue state) {
        SemanticValue links = SemanticFields.get(state, LINKS);
        if (links == null || links.type != SemanticValue.Type.PROPERTIES) return "收发器缺少频道关系表";
        boolean restricted = false;
        for (Map.Entry<String, SemanticValue> type : links.propertyValues().entrySet()) {
            if (!Arrays.asList("POWER", "ITEM", "FLUID", "RAIL").contains(type.getKey())) return "未知的收发器频道类型";
            SemanticValue ports = type.getValue();
            if (ports.type != SemanticValue.Type.PROPERTIES || ports.propertyValues().isEmpty()) return "收发器缺少收发方向";
            for (Map.Entry<String, SemanticValue> entry : ports.propertyValues().entrySet()) {
                try {
                    restricted |= Port.valueOf(entry.getKey()).restricted;
                } catch (IllegalArgumentException unknown) {
                    return "未知的收发器频道方向或公私域";
                }
                SemanticValue groups = entry.getValue();
                if (groups.type != SemanticValue.Type.LIST || groups.list().isEmpty()) return "收发器频道分组缺失";
                long last = 0;
                for (SemanticValue group : groups.list()) {
                    if (group.type != SemanticValue.Type.INT || group.bits() <= last) return "收发器组号须为递增正整数";
                    last = group.bits();
                }
            }
        }
        if (SemanticFields.get(state, SCOPE) == null && SemanticFields.get(state, PRIVATE_KEY) == null) return "";
        if (links.propertyValues().isEmpty() || !token(state, SCOPE)) return "收发器实例域无效";
        if (restricted ? !token(state, PRIVATE_KEY) : SemanticFields.get(state, PRIVATE_KEY) != null) {
            return "收发器私有频道归属校验不完整";
        }
        return "";
    }

    private static boolean token(SemanticValue state, String name) {
        String value = SemanticFields.text(state, name);
        return value != null && TOKEN.matcher(value).matches();
    }

    public static boolean connected(SemanticValue state) {
        SemanticValue links = SemanticFields.get(state, LINKS);
        return links != null && links.type == SemanticValue.Type.PROPERTIES && !links.propertyValues().isEmpty();
    }

    /** 可重复投影；来源中的旧域不能指定新目标。关闭连接时清空所有端口，不创建替代总线。 */
    public static SemanticValue project(SemanticValue state, InstanceFacts instance) {
        if (!connected(state) || !problem(state).isEmpty()) return state;
        SemanticValue local = SemanticFields.without(state, SCOPE, PRIVATE_KEY);
        if (!instance.construction.retainConnections) return SemanticFields.with(local, LINKS, SemanticValue.properties());
        String scope = digest("enderio:" + instance.id + ":" + instance.dimension + ":"
            + Arrays.toString(instance.transform.cell(0, 0, 0)) + ":" + Arrays.toString(instance.transform.basis()));
        SemanticValue target = SemanticFields.with(local, SCOPE, SemanticValue.text(scope));
        for (SemanticValue ports : SemanticFields.get(local, LINKS).propertyValues().values()) {
            if (SemanticFields.get(ports, Port.PRIVATE_SEND.name()) != null
                || SemanticFields.get(ports, Port.PRIVATE_RECEIVE.name()) != null) {
                return SemanticFields.with(target, PRIVATE_KEY, SemanticValue.text(privateKey(scope, instance.owner)));
            }
        }
        return target;
    }

    // 用本实例的校验值核对新归属；源玩家名和 UUID 均不进入蓝图或现场比较结果。
    public static String privateKey(String scope, UUID owner) {
        return digest(scope + ":" + owner);
    }

    private static String digest(String key) {
        UUID id = UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8));
        byte[] bytes = ByteBuffer.allocate(16).putLong(id.getMostSignificantBits()).putLong(id.getLeastSignificantBits()).array();
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    // 原生输入框最多 32 字符：22 字符的完整实例摘要，加分隔符、前缀与最多 6 位的正整数组号。
    public static String address(String scope, int group) {
        return "qz-" + scope + "-" + Integer.toString(group, Character.MAX_RADIX);
    }
}
