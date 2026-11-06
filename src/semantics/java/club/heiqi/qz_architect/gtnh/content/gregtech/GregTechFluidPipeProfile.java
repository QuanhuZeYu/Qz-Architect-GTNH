package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 通道布局只声明位置；真实流体及完整 tag 报价仍归共同 fluids。 */
public final class GregTechFluidPipeProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:fluid_pipe_layout";
    public static final int MAX_CHANNELS = 9;
    public static final GregTechFluidPipeProfile INSTANCE = new GregTechFluidPipeProfile();
    private static final Set<String> SOURCE;
    static {
        Set<String> fields = new LinkedHashSet<>();
        for (int i = 1; i < MAX_CHANNELS; i++) fields.add(root(i));
        SOURCE = Collections.unmodifiableSet(fields);
    }
    private GregTechFluidPipeProfile() {}
    public static SemanticValue values(int count) {
        return SemanticValue.properties(SemanticValue.property("channel_count", SemanticValue.intValue(count)));
    }
    public static SemanticValue values(int count, boolean manualConnections) {
        return SemanticFields.with(values(count), "manual_connections", SemanticValue.bool(manualConnections));
    }
    public static Boolean manualConnections(SemanticValue value) {
        SemanticValue marker = SemanticFields.get(value, "manual_connections");
        return marker == null ? null : marker.type == SemanticValue.Type.BOOLEAN ? marker.bits() != 0 : null;
    }
    /** 只有显式false才表示网络拓扑由原生自动形成；缺席继续沿旧卡含义。 */
    public static boolean automaticTopology(SemanticValue state) {
        SemanticValue value = GregTechMetaProfiles.values(state, ID);
        return Boolean.FALSE.equals(manualConnections(value));
    }
    public static boolean normalCount(int count) { return count == 1 || count == 4 || count == 9; }
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return SOURCE; }
    @Override public String validate(SemanticValue value) {
        SemanticValue count = SemanticFields.get(value, "channel_count");
        SemanticValue marker = SemanticFields.get(value, "manual_connections");
        if (value != null && value.type == SemanticValue.Type.PROPERTIES) for (String key : value.propertyValues().keySet())
            if (!"channel_count".equals(key) && !"manual_connections".equals(key)) return "流体管布局未知字段：" + key;
        return value != null && value.type == SemanticValue.Type.PROPERTIES && value.propertyValues().size() == (marker == null ? 1 : 2)
            && count != null && count.type == SemanticValue.Type.INT && (count.bits() == 0 || normalCount((int) count.bits()))
            && (marker == null || marker.type == SemanticValue.Type.BOOLEAN) ? "" : "流体管布局须为原型默认0或正常单/四/九通道 INT 数量及可选BOOLEAN manual_connections";
    }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return validate(value).isEmpty() ? value : null; }
    @Override public String sourceProblem(SemanticValue source) {
        if (source == null) return "";
        if (source.type != SemanticValue.Type.PROPERTIES) return "流体管来源须为 compound";
        SemanticValue input = SemanticFields.get(source, "mDisableInput");
        if (input != null && input.type != SemanticValue.Type.BYTE) return "流体管来源 mDisableInput 须为原生 BYTE，连接持久布局未定";
        for (String key : source.propertyValues().keySet()) {
            if (!key.startsWith("mFluid")) continue;
            int index = sourceIndex(key);
            if (index < 0 || index >= MAX_CHANNELS) return "流体管未知流体根保留 raw：" + key;
            String problem = GregTechMetaResources.legacyFluidProblem(SemanticFields.get(source, key));
            if (!problem.isEmpty()) return key + ":" + problem;
        }
        return "";
    }
    public static String slot(int index) { return "channel_" + index; }
    public static String root(int index) { return index == 0 ? "mFluid" : "mFluid" + index; }
    public static int index(String slot) {
        if (slot == null) return -1;
        for (int i = 0; i < MAX_CHANNELS; i++) if (slot(i).equals(slot)) return i;
        return -1;
    }
    /** 较新编号仍可成为已知资源；正常可安装范围由原型 Facts 判定。 */
    public static int sourceIndex(String root) {
        if ("mFluid".equals(root)) return 0;
        if (root == null || !root.startsWith("mFluid") || root.length() > 16) return -1;
        String number = root.substring(6);
        if (number.isEmpty() || number.charAt(0) == '0') return -1;
        int value = 0;
        for (int i = 0; i < number.length(); i++) {
            char digit = number.charAt(i); if (digit < '0' || digit > '9') return -1;
            int amount = digit - '0'; if (value > (Integer.MAX_VALUE - amount) / 10) return -1;
            value = value * 10 + amount;
        }
        return value;
    }
    /** 旧卡缺布局时明确采用0（固定原型默认），不从已有流体或机器命名猜通道数。 */
    public static SemanticValue normalize(SemanticValue state, club.heiqi.qz_architect.core.content.ContentRegistry<GregTechMetaProfiles.Profile> snapshot) {
        if (!"fluid_pipe".equals(SemanticFields.text(state, "family"))) return state;
        GregTechMetaProfiles.Profile profile = snapshot.find(ID);
        if (profile == null || !profile.sourceFields().equals(SOURCE) || !profile.resourceKeys().isEmpty() || !profile.validate(values(0)).isEmpty()) return state;
        SemanticValue profiles = SemanticFields.get(state, "profiles"), value = GregTechMetaProfiles.values(state, ID);
        if (profiles != null && profiles.type != SemanticValue.Type.PROPERTIES) return state;
        if (value == null) { value = values(0); state = SemanticFields.with(state, "profiles", SemanticFields.with(profiles, ID, value)); }
        if (!profile.validate(value).isEmpty()) return state;
        if (SemanticFields.get(value, "manual_connections") == null) {
            // GT265 原 MTE save 仅在 GT6 模式同时声明 mDisableInput/mConnections；Base 的网络镜像只含后者。
            // 只按完整来源中前者的存在及 BYTE 类型迁移，不读连接值，也不查询当前运行配置。
            SemanticValue source = SemanticFields.get(state, "properties");
            if (source != null && source.type == SemanticValue.Type.PROPERTIES) {
                SemanticValue input = SemanticFields.get(source, "mDisableInput");
                if (input == null || input.type == SemanticValue.Type.BYTE) {
                    value = SemanticFields.with(value, "manual_connections", SemanticValue.bool(input != null));
                    if (profile.validate(value).isEmpty()) state = SemanticFields.with(state, "profiles", SemanticFields.with(SemanticFields.get(state, "profiles"), ID, value));
                }
            }
        }
        return automaticTopology(state) ? SemanticFields.without(state, "connections", "connection_flags") : state;
    }
    /** 默认布局比较按当前已核原型读取；默认标记不是与实际通道数不同的玩家配置。 */
    public static SemanticValue observation(SemanticValue observed, SemanticValue target) {
        SemanticValue wanted = GregTechMetaProfiles.values(target, ID), current = GregTechMetaProfiles.values(observed, ID);
        if (!INSTANCE.validate(wanted).isEmpty() || !INSTANCE.validate(current).isEmpty()) return observed;
        if (SemanticFields.integer(wanted, "channel_count", -1) == 0) current = SemanticFields.with(current, "channel_count", SemanticValue.intValue(0));
        if (SemanticFields.get(wanted, "manual_connections") == null) current = SemanticFields.without(current, "manual_connections");
        return SemanticFields.with(observed, "profiles", SemanticFields.with(SemanticFields.get(observed, "profiles"), ID, current));
    }
    /** 旧卡没有布局字段时沿原型默认；已有 channel_0 语义保持原意。 */
    public static String layoutProblem(SemanticValue state, int actualCount) {
        SemanticValue value = GregTechMetaProfiles.values(state, ID);
        if (value == null) return "";
        String problem = INSTANCE.validate(value);
        int count = SemanticFields.integer(value, "channel_count", -1);
        return problem.isEmpty() && count != 0 && count != actualCount ? "流体管声明通道数与固定原型不同" : problem;
    }
}
