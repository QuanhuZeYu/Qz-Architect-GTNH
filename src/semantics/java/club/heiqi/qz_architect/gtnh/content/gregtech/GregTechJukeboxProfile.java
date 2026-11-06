package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 265 唱片机的四项 GUI 玩家配置；播放身份、游标和时钟由新生命周期产生。 */
public final class GregTechJukeboxProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "gregtech:jukebox";
    public static final GregTechJukeboxProfile INSTANCE = new GregTechJukeboxProfile();
    private static final Set<String> KEYS = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(
        "loop", "shuffle", "playback_range", "p2p_range")));
    private static final Set<String> SOURCE = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(
        "loopMode", "shuffleMode", "playbackVolume", "p2pVolume")));
    private GregTechJukeboxProfile() {}
    public static String machine(int tier) { return tier >= 1 && tier <= 5 ? "basicmachine.betterjukebox.tier.0" + tier : null; }
    public static int tier(String machine) {
        for (int tier = 1; tier <= 5; tier++) if (machine(tier).equals(machine)) return tier;
        return -1;
    }
    public static int nativeId(int tier) { return tier >= 1 && tier <= 5 ? 14300 + tier : -1; }
    public static double maximumRange(int tier) {
        switch (tier) { case 1: return 80; case 2: return 96; case 3: return 128; case 4: return 144; case 5: return 160; default: return -1; }
    }
    public static SemanticValue values(boolean loop, boolean shuffle, double playbackRange, double p2pRange) {
        return SemanticValue.properties(SemanticValue.property("loop", SemanticValue.bool(loop)),
            SemanticValue.property("shuffle", SemanticValue.bool(shuffle)),
            SemanticValue.property("playback_range", number(playbackRange)), SemanticValue.property("p2p_range", number(p2pRange)));
    }
    public static double range(SemanticValue value, String key) { return Double.longBitsToDouble(SemanticFields.get(value, key).bits()); }
    private static SemanticValue number(double value) { return SemanticValue.doubleBits(Double.doubleToRawLongBits(value)); }
    private static boolean finiteRange(SemanticValue value, double maximum) {
        if (value == null || value.type != SemanticValue.Type.DOUBLE) return false;
        double number = Double.longBitsToDouble(value.bits());
        return Double.isFinite(number) && number >= 0 && number <= maximum && (number != 0 || value.bits() == 0L);
    }
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return SOURCE; }
    @Override public String validate(SemanticValue value) { return validate(value, 5); }
    public static String validate(SemanticValue value, int tier) {
        if (value == null || value.type != SemanticValue.Type.PROPERTIES || !value.propertyValues().keySet().equals(KEYS))
            return "唱片机配置须为循环、随机和两条播放范围";
        for (String key : Arrays.asList("loop", "shuffle")) {
            SemanticValue flag = SemanticFields.get(value, key);
            if (flag == null || flag.type != SemanticValue.Type.BOOLEAN) return "唱片机开关须为 BOOLEAN：" + key;
        }
        double maximum = maximumRange(tier);
        for (String key : Arrays.asList("playback_range", "p2p_range"))
            if (maximum < 0 || !finiteRange(SemanticFields.get(value, key), maximum) || range(value, key) / 16 * 16 != range(value, key))
                return "唱片机范围须为本等级 GUI 闭区间内的有限 DOUBLE：" + key;
        return "";
    }
    @Override public String sourceProblem(SemanticValue source) {
        if (source == null) return "";
        if (source.type != SemanticValue.Type.PROPERTIES) return "唱片机来源须为 compound";
        for (String key : Arrays.asList("loopMode", "shuffleMode")) {
            SemanticValue flag = SemanticFields.get(source, key);
            if (flag != null && (flag.type != SemanticValue.Type.BYTE || flag.bits() != 0 && flag.bits() != 1))
                return "唱片机来源开关须为 0/1 BYTE：" + key;
        }
        for (String key : Arrays.asList("playbackVolume", "p2pVolume")) {
            SemanticValue volume = SemanticFields.get(source, key);
            if (volume != null && !finiteRange(volume, 10)) return "唱片机来源音量须为正常有限 DOUBLE：" + key;
        }
        return "";
    }
    /** 只从通用来源门禁视图移除原生播放身份与运行量；原 properties 树继续保留。 */
    public static SemanticValue remainingRuntimeSource(SemanticValue state, SemanticValue source) {
        int tier = tier(SemanticFields.text(state, "machine"));
        if (source == null || source.type != SemanticValue.Type.PROPERTIES || tier < 0
            || !validate(GregTechMetaProfiles.values(state, ID), tier).isEmpty()) return source;
        return SemanticFields.without(source, "jukeboxUUIDLow", "jukeboxUUIDHigh", "playbackSlot", "discProgressMs");
    }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return validate(value).isEmpty() ? value : null; }
}
