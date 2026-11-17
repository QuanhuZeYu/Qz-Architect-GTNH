package club.heiqi.qz_architect.gtnh.content.gregtech;

import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** Item方向由注册构造固定；Fluid方向相对本面，旋镜只改变外层worldSide。模板只作配置。 */
public final class GregTechCoverFilterProfiles {
    public static final String ITEM = "gregtech:item_filter", FLUID = "gregtech:fluid_filter";
    private GregTechCoverFilterProfiles() {}
    public static GregTechCoverProfiles.Profile item() { return new Item(); }
    public static GregTechCoverProfiles.Profile fluid() { return new Fluid(); }

    private static final class Item implements GregTechCoverProfiles.Profile {
        @Override public long maximumInterpretationBytes() { return 0; }
        @Override public String problem(SemanticValue value) {
            if (!GregTechCoverState.only(value, "whitelist", "item") || value.propertyValues().size() != 2)
                return "物品过滤盖板需要whitelist与完整item模板";
            SemanticValue whitelist = SemanticFields.get(value, "whitelist");
            if (whitelist == null || whitelist.type != SemanticValue.Type.BOOLEAN) return "物品过滤whitelist需要BOOLEAN";
            return GregTechAutomationFilterProfiles.itemProblem(SemanticFields.get(value, "item"));
        }
        @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return value; }
    }
    private static final class Fluid implements GregTechCoverProfiles.Profile {
        @Override public long maximumInterpretationBytes() { return 0; }
        @Override public String problem(SemanticValue value) {
            if (!GregTechCoverState.only(value, "direction", "filter", "opposite", "fluid") || value.propertyValues().size() != 4)
                return "流体过滤盖板需要direction/filter/opposite与命名fluid";
            if (!named(value, "direction", "input", "output")) return "过滤方向需要input/output";
            if (!named(value, "filter", "whitelist", "blacklist")) return "过滤策略需要whitelist/blacklist";
            if (!named(value, "opposite", "block", "allow")) return "非过滤方向需要block/allow";
            String fluid = SemanticFields.text(value, "fluid");
            return fluid != null && fluid.length() <= 4096 ? "" : "流体过滤需要命名TEXT，空文本表示未选择";
        }
        @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return value; }
    }
    private static boolean named(SemanticValue value, String key, String first, String second) {
        String name = SemanticFields.text(value, key); return first.equals(name) || second.equals(name);
    }
}
