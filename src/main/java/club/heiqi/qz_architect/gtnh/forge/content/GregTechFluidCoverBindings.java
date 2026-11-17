package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCoverFluidProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCoverProfiles;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** GT265限流配置读写只涉及cover自身；沿共同构造、计账、安装与回证通路。 */
public final class GregTechFluidCoverBindings {
    private GregTechFluidCoverBindings() {}

    public static GregTechCoverBindings.Binding limiter() {
        // GT265原生保存仅一个FLOAT threshold；配置同样只有一个FLOAT。
        return GregTechCoverObservation.fixed(GregTechCoverBindings.standard("gregtech.common.covers.CoverFluidLimiter", 0, true,
            new LimiterData(), new GregTechCoverBindings.Hooks() {}), "gregtech.common.covers.CoverFluidLimiter", 1, 0, 1, 0);
    }

    private static final class LimiterData implements GregTechCoverBindings.Data {
        private final GregTechCoverProfiles.Profile profile = GregTechCoverFluidProfiles.limiter();
        @Override public SemanticValue decode(NBTBase data) throws IOException {
            if (!(data instanceof NBTTagCompound)) throw gap("流体限流盖板来源配置需要COMPOUND");
            NBTTagCompound tag = (NBTTagCompound) data;
            if (tag.func_150296_c().size() != 1 || !tag.hasKey("threshold", 5))
                throw gap("流体限流盖板来源需要唯一FLOAT threshold");
            SemanticValue values = SemanticFields.with(SemanticValue.properties(), "fill_threshold",
                SemanticValue.floatBits(Float.floatToRawIntBits(tag.getFloat("threshold"))));
            String problem = profile.problem(values);
            if (!problem.isEmpty()) throw gap(problem);
            return values;
        }
        @Override public NBTBase encode(SemanticValue values) throws IOException {
            String problem = profile.problem(values);
            if (!problem.isEmpty()) throw gap(problem);
            NBTTagCompound tag = new NBTTagCompound();
            // 原生UI按百分比显示，螺丝刀累加会产生更细的FLOAT；不能经整数百分比归一。
            tag.setFloat("threshold", Float.intBitsToFloat((int) SemanticFields.get(values, "fill_threshold").bits()));
            return tag;
        }
    }
    private static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
