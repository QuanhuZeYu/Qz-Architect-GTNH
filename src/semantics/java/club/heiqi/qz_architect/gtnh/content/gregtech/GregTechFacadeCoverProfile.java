package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** GT265 的 AE2 饰面只解释保有完整新版标签的物品和四项通行状态。 */
public final class GregTechFacadeCoverProfile {
    public static final String ID = "gregtech:ae2_facade";
    public static final String ITEM = "appliedenergistics2:item.ItemFacade";
    public static final int MAX_NAME = 128;
    private static final String[] PASSAGE = { "redstone", "energy", "fluids", "items" };
    private static final Pattern MOD = Pattern.compile("[A-Za-z0-9_.-]+");
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_./-]+");

    private GregTechFacadeCoverProfile() {}

    public static GregTechCoverProfiles.Profile profile() {
        return new GregTechCoverProfiles.Profile() {
            @Override public String itemProblem(SemanticValue item) { return GregTechFacadeCoverProfile.itemProblem(item); }
            @Override public String problem(SemanticValue value) {
                return flags(value) < 0 ? "AE2 饰面需要四项 BOOLEAN 通行配置" : "";
            }
            @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return value; }
            @Override public long maximumInterpretationBytes() { return 0; }
        };
    }

    public static int flags(SemanticValue value) {
        if (!GregTechCoverState.only(value, PASSAGE) || value.propertyValues().size() != PASSAGE.length) return -1;
        int result = 0;
        for (int i = 0; i < PASSAGE.length; i++) {
            SemanticValue entry = SemanticFields.get(value, PASSAGE[i]);
            if (entry == null || entry.type != SemanticValue.Type.BOOLEAN) return -1;
            if (entry.bits() != 0) result |= 1 << i;
        }
        return result;
    }

    public static SemanticValue configuration(int flags) {
        if (flags < 0 || flags > 15) throw new IllegalArgumentException("AE2 饰面通行位超出低四位");
        SemanticValue.Property[] values = new SemanticValue.Property[PASSAGE.length];
        for (int i = 0; i < values.length; i++)
            values[i] = SemanticValue.property(PASSAGE[i], SemanticValue.bool((flags & (1 << i)) != 0));
        return SemanticValue.properties(values);
    }

    /** 精确保留 Forge 物品 properties 内的 tag 和原始数字引用。 */
    public static String itemProblem(SemanticValue item) {
        String problem = GregTechCoverState.itemProblem(item);
        if (!problem.isEmpty()) return problem;
        SemanticValue properties = SemanticFields.get(item, "properties"), tag = SemanticFields.get(properties, "tag");
        if (!ITEM.equals(SemanticFields.text(item, "identity")) || SemanticFields.integer(item, "damage", -1) != 0
            || !GregTechCoverState.only(properties, "tag") || !GregTechCoverState.only(tag, "x", "modid", "itemname"))
            return "AE2 饰面需要 damage 0 的单件精确饰面物品标签";
        String mod = SemanticFields.text(tag, "modid"), name = SemanticFields.text(tag, "itemname");
        if (!validName(mod, name)) return "AE2 饰面标签缺少有界模组和目标物品名";
        SemanticValue coordinates = SemanticFields.get(tag, "x"), list = SemanticFields.get(coordinates, "values");
        if (!GregTechCoverState.only(coordinates, "qz:nbt_kind", "values")
            || !"int_array".equals(SemanticFields.text(coordinates, "qz:nbt_kind"))
            || list == null || list.type != SemanticValue.Type.LIST || list.list().size() != 2)
            return "AE2 饰面标签 x 需要恰好两个 INT";
        List<SemanticValue> values = list.list();
        if (values.get(0).type != SemanticValue.Type.INT || values.get(1).type != SemanticValue.Type.INT
            || !validCoordinates(values.get(0).bits(), values.get(1).bits()))
            return "AE2 饰面标签 x 的目标物品 ID 或方块 metadata 超界";
        return "";
    }

    public static boolean validName(String mod, String name) {
        return mod != null && name != null && mod.length() <= MAX_NAME && name.length() <= MAX_NAME
            && MOD.matcher(mod).matches() && NAME.matcher(name).matches();
    }

    public static boolean validCoordinates(long itemId, long metadata) {
        return itemId > 0 && itemId <= Short.MAX_VALUE && metadata >= 0 && metadata <= 15;
    }

    public static SemanticValue tagProperties(String mod, String name, int itemId, int metadata) {
        SemanticValue coordinates = SemanticValue.properties(
            SemanticValue.property("qz:nbt_kind", SemanticValue.text("int_array")),
            SemanticValue.property("values", SemanticValue.list(Arrays.asList(SemanticValue.intValue(itemId), SemanticValue.intValue(metadata)))));
        SemanticValue tag = SemanticValue.properties(
            SemanticValue.property("modid", SemanticValue.text(mod)),
            SemanticValue.property("itemname", SemanticValue.text(name)),
            SemanticValue.property("x", coordinates));
        return SemanticValue.properties(SemanticValue.property("tag", tag));
    }
}
