package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import net.minecraft.nbt.NBTTagCompound;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMEOutputProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 输出端点只编码玩家投递策略；drive和真实产出cache分别归库存及所属资源模块。 */
final class GregTechMEOutputCodec {
    private GregTechMEOutputCodec() {}
    static SemanticValue read(boolean item, NBTTagCompound source) throws IOException {
        for (String key : new String[] {"cacheMode", "checkMode", "additionalConnection"})
            if (!source.hasKey(key, 1) || source.getByte(key) < 0 || source.getByte(key) > 1) throw gap("ME输出缺明确玩家开关：" + key);
        for (String key : new String[] {"myPriority", "refreshTime"})
            if (!source.hasKey(key, 3)) throw gap("ME输出玩家配置不是INT：" + key);
        SemanticValue value = value(item, source.getBoolean("cacheMode"), source.getBoolean("checkMode"),
            source.getInteger("myPriority"), source.getInteger("refreshTime"), source.getBoolean("additionalConnection"));
        String problem = (item ? GregTechMEOutputProfile.ITEM : GregTechMEOutputProfile.FLUID).validate(value);
        if (!problem.isEmpty()) throw gap(problem);
        return value;
    }
    static SemanticValue value(boolean item, boolean cache, boolean check, int priority, int refresh, boolean allSides) {
        return SemanticValue.properties(SemanticValue.property("medium", SemanticValue.text(item ? "item" : "fluid")),
            SemanticValue.property("cache_enabled", SemanticValue.bool(cache)), SemanticValue.property("check_enabled", SemanticValue.bool(check)),
            SemanticValue.property("priority", SemanticValue.intValue(priority)), SemanticValue.property("refresh_ticks", SemanticValue.intValue(refresh)),
            SemanticValue.property("all_sides", SemanticValue.bool(allSides)));
    }
    static void write(SemanticValue value, NBTTagCompound tag) {
        tag.setBoolean("cacheMode", SemanticFields.flag(value, "cache_enabled"));
        tag.setBoolean("checkMode", SemanticFields.flag(value, "check_enabled"));
        tag.setInteger("myPriority", SemanticFields.integer(value, "priority", 0));
        tag.setInteger("refreshTime", SemanticFields.integer(value, "refresh_ticks", -1));
        tag.setBoolean("additionalConnection", SemanticFields.flag(value, "all_sides"));
    }
    static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
