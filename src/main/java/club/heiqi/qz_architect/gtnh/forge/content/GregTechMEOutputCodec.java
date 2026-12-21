package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import net.minecraft.nbt.NBTTagCompound;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMEOutputProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 输出端点只编码玩家投递策略；drive和真实产出cache分别归库存及所属资源模块。 */
final class GregTechMEOutputCodec {
    // beta-3 和 RC-1 的原生输出条件为 tickCounter > lastOutputTick + 40，NBT 中没有间隔字段。
    static final int FIXED_REFRESH_TICKS = 40;
    private final boolean item;
    private final boolean fixedRefresh;
    private final long baseCapacity;

    GregTechMEOutputCodec(boolean item, boolean fixedRefresh) {
        this.item = item;
        this.fixedRefresh = fixedRefresh;
        // 旧版两类设备共用可被另一种原型改写的静态默认值，按原生成品构造参数分别编码。
        this.baseCapacity = item ? 1600L : 128000L;
    }

    String configurationProblem(SemanticValue value) {
        String problem = (item ? GregTechMEOutputProfile.ITEM : GregTechMEOutputProfile.FLUID).validate(value);
        if (!problem.isEmpty()) return problem;
        if (fixedRefresh && SemanticFields.integer(value, "refresh_ticks", -1) != FIXED_REFRESH_TICKS) {
            return "当前 GT 的 ME 输出刷新间隔固定为 " + FIXED_REFRESH_TICKS + " tick，无法还原其他间隔";
        }
        return "";
    }

    SemanticValue read(NBTTagCompound source) throws IOException {
        for (String key : new String[] {"cacheMode", "checkMode", "additionalConnection"})
            if (!source.hasKey(key, 1) || source.getByte(key) < 0 || source.getByte(key) > 1) throw gap("ME输出缺明确玩家开关：" + key);
        if (!source.hasKey("myPriority", 3)) throw gap("ME 输出优先级不是 INT");
        if (source.hasKey("baseCapacity") && (!source.hasKey("baseCapacity", 4) || source.getLong("baseCapacity") != baseCapacity)) {
            throw gap("ME 输出设备的基础容量与标准成品不符");
        }
        int refresh = FIXED_REFRESH_TICKS;
        if (!fixedRefresh || source.hasKey("refreshTime")) {
            if (!source.hasKey("refreshTime", 3)) throw gap("ME 输出刷新间隔不是 INT");
            refresh = source.getInteger("refreshTime");
        }
        SemanticValue value = value(source.getBoolean("cacheMode"), source.getBoolean("checkMode"),
            source.getInteger("myPriority"), refresh, source.getBoolean("additionalConnection"));
        String problem = configurationProblem(value);
        if (!problem.isEmpty()) throw gap(problem);
        return value;
    }
    SemanticValue value(boolean cache, boolean check, int priority, int refresh, boolean allSides) {
        return SemanticValue.properties(SemanticValue.property("medium", SemanticValue.text(item ? "item" : "fluid")),
            SemanticValue.property("cache_enabled", SemanticValue.bool(cache)), SemanticValue.property("check_enabled", SemanticValue.bool(check)),
            SemanticValue.property("priority", SemanticValue.intValue(priority)), SemanticValue.property("refresh_ticks", SemanticValue.intValue(refresh)),
            SemanticValue.property("all_sides", SemanticValue.bool(allSides)));
    }
    void write(SemanticValue value, NBTTagCompound tag) {
        tag.setBoolean("cacheMode", SemanticFields.flag(value, "cache_enabled"));
        tag.setBoolean("checkMode", SemanticFields.flag(value, "check_enabled"));
        tag.setInteger("myPriority", SemanticFields.integer(value, "priority", 0));
        tag.setLong("baseCapacity", baseCapacity);
        if (fixedRefresh) {
            tag.removeTag("refreshTime");
        } else {
            tag.setInteger("refreshTime", SemanticFields.integer(value, "refresh_ticks", -1));
        }
        tag.setBoolean("additionalConnection", SemanticFields.flag(value, "all_sides"));
    }
    static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
