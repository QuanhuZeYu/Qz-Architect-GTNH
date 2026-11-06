package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 标准仓室配置与机壳上下文独立于实物库存和流体资源，原生模式编码仅归宿主。 */
public final class GregTechHatchProfiles {
    public static final String APPEARANCE_ID = "gregtech:hatch_appearance";
    public static final String FLUID_OUTPUT_ID = "gregtech:fluid_output_hatch";
    public static final String FLUID_INPUT_ID = "gregtech:fluid_input_hatch";
    public static final String ITEM_OUTPUT_ID = "gregtech:item_output_bus";
    public static final String TIER_DEFAULT = GregTechHatchAppearance.TIER_DEFAULT;
    public static final String ITEMS_STEAM_FLUIDS = "items_steam_fluids", ITEMS_STEAM = "items_steam";
    public static final String STEAM_FLUIDS = "steam_fluids", STEAM = "steam", ITEMS_FLUIDS = "items_fluids";
    public static final String ITEMS = "items", FLUIDS = "fluids", DISABLED = "disabled";
    public static final String ITEMS_LOCKED_FLUID = "items_locked_fluid", LOCKED_FLUID = "locked_fluid";
    public static final GregTechMetaProfiles.Profile APPEARANCE = new Appearance();
    public static final GregTechMetaProfiles.Profile FLUID_OUTPUT = new FluidOutput();
    public static final GregTechMetaProfiles.Profile FLUID_INPUT = new FluidInput();
    public static final GregTechMetaProfiles.Profile ITEM_OUTPUT = new ItemOutput();
    private static final Set<String> MODES = fields(ITEMS_STEAM_FLUIDS, ITEMS_STEAM, STEAM_FLUIDS, STEAM,
        ITEMS_FLUIDS, ITEMS, FLUIDS, DISABLED, ITEMS_LOCKED_FLUID, LOCKED_FLUID);
    private GregTechHatchProfiles() {}

    public static SemanticValue tierDefault() {
        return GregTechHatchAppearance.tierDefault();
    }
    public static SemanticValue fluidInput(boolean filter, String recipe) {
        return SemanticValue.properties(SemanticValue.property("filter_enabled", SemanticValue.bool(filter)),
            SemanticValue.property("recipe_map", SemanticValue.text(recipe)));
    }
    public static SemanticValue fluidOutput(String mode, String lockedFluid) {
        return SemanticValue.properties(SemanticValue.property("mode", SemanticValue.text(mode)),
            SemanticValue.property("locked_fluid", SemanticValue.text(lockedFluid)));
    }
    /** 空compound明确表达未锁定；非空值沿共同完整物品语义，数量恒为一且不参与材料。 */
    public static SemanticValue itemOutput(SemanticValue item) {
        return SemanticValue.properties(SemanticValue.property("locked_item", item));
    }
    public static boolean namedFluid(String name) {
        // Forge流体注册名保持原样，纯语义不借本机注册表限制可解释内容。
        return name != null;
    }

    // APPEARANCE注册项只负责观察来源；InputBus三个玩家开关独立认领。
    private static Set<String> fields(String... names) {
        return Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(names)));
    }
    private static boolean only(SemanticValue value, int count, String... names) {
        return value != null && value.type == SemanticValue.Type.PROPERTIES && value.propertyValues().size() == count
            && Arrays.asList(names).containsAll(value.propertyValues().keySet());
    }
    private static String compound(SemanticValue source) {
        return source == null || source.type == SemanticValue.Type.PROPERTIES ? "" : "GT仓来源属性不是compound";
    }
    private abstract static class Fixed implements GregTechMetaProfiles.Profile {
        @Override public long maximumInterpretationBytes() { return 0; }
        private final Set<String> source;
        Fixed(String... fields) { source = fields(fields); }
        @Override public Set<String> sourceFields() { return source; }
        @Override public SemanticValue transform(SemanticValue values, SpatialTransform transform) {
            return validate(values).isEmpty() ? values : null;
        }
    }
    private static final class Appearance extends Fixed {
        Appearance() { super(GregTechHatchAppearance.SOURCE_FIELDS.toArray(new String[0])); }
        @Override public String validate(SemanticValue values) {
            if (values == null || values.type != SemanticValue.Type.PROPERTIES) return "仓室背景观测必须为compound";
            return GregTechHatchAppearance.validate(values);
        }
        @Override public String sourceProblem(SemanticValue source) { return GregTechHatchAppearance.sourceProblem(source); }
    }
    static String fluidInputProblem(SemanticValue values, boolean legacy) {
        boolean recipe = SemanticFields.get(values, "recipe_map") != null;
        if (!only(values, recipe && legacy ? 2 : 1, "filter_enabled", "recipe_map"))
            return "GT液体输入仓正式配置只含过滤开关，旧记录可多配方表";
        SemanticValue filter = SemanticFields.get(values, "filter_enabled");
        if (filter == null || filter.type != SemanticValue.Type.BOOLEAN) return "GT液体输入仓过滤开关必须为BOOLEAN";
        return recipe && SemanticFields.text(values, "recipe_map") == null ? "GT液体输入仓旧配方表必须为TEXT，空文本表示未绑定" : "";
    }
    private static final class FluidInput extends Fixed {
        FluidInput() { super("disableFilter", "recipeMap", "mFluid"); }
        @Override public Set<String> resourceSourceFields() { return Collections.singleton("mFluid"); }
        @Override public String validate(SemanticValue values) {
            return fluidInputProblem(values, false);
        }
        @Override public String sourceProblem(SemanticValue source) {
            String problem = compound(source);
            if (!problem.isEmpty() || source == null) return problem;
            SemanticValue filter = SemanticFields.get(source, "disableFilter"), recipe = SemanticFields.get(source, "recipeMap");
            if (filter == null || filter.type != SemanticValue.Type.BYTE || filter.bits() < 0 || filter.bits() > 1)
                return "GT液体输入仓来源缺少合法BYTE过滤开关";
            if (recipe != null && recipe.type != SemanticValue.Type.TEXT) return "GT液体输入仓来源配方表不是TEXT";
            // 标准Input与Output共用mFluid持久单槽；正式数量与完整tag仍由resources唯一承载。
            SemanticValue tank = SemanticFields.get(source, "mFluid");
            return tank == null ? "" : GregTechMetaResources.legacyFluidProblem(tank);
        }
    }
    private static final class FluidOutput extends Fixed {
        FluidOutput() { super("mMode", "lockedFluidName", "mFluid"); }
        @Override public Set<String> resourceSourceFields() { return Collections.singleton("mFluid"); }
        @Override public String validate(SemanticValue values) {
            if (!only(values, 2, "mode", "locked_fluid") || !MODES.contains(SemanticFields.text(values, "mode")))
                return "GT液体输出仓必须声明命名输出模式和锁定流体";
            return namedFluid(SemanticFields.text(values, "locked_fluid")) ? "" : "GT锁定流体需要完整注册名或明确空文本";
        }
        @Override public String sourceProblem(SemanticValue source) {
            String problem = compound(source);
            if (!problem.isEmpty() || source == null) return problem;
            SemanticValue mode = SemanticFields.get(source, "mMode"), fluid = SemanticFields.get(source, "lockedFluidName");
            if (mode == null || mode.type != SemanticValue.Type.BYTE || mode.bits() < 0 || mode.bits() > 9)
                return "GT输出仓来源缺少合法BYTE模式";
            if (fluid != null && (fluid.type != SemanticValue.Type.TEXT || fluid.text().isEmpty() || !namedFluid(fluid.text())))
                return "GT输出仓来源锁定流体注册名无效";
            SemanticValue tank = SemanticFields.get(source, "mFluid");
            return tank == null ? "" : GregTechMetaResources.legacyFluidProblem(tank);
        }
    }
    private static final class ItemOutput extends Fixed {
        ItemOutput() { super("lockedItem"); }
        @Override public String validate(SemanticValue values) {
            if (!only(values, 1, "locked_item")) return "GT物品输出总线需要唯一locked_item配置";
            SemanticValue item = SemanticFields.get(values, "locked_item");
            if (item != null && item.type == SemanticValue.Type.PROPERTIES && item.propertyValues().isEmpty()) return "";
            if (!only(item, 5, "identity", "count", "damage", "has_nbt", "properties")) return "GT锁定物品缺少完整正式属性";
            String identity = SemanticFields.text(item, "identity");
            SemanticValue count = SemanticFields.get(item, "count"), damage = SemanticFields.get(item, "damage");
            SemanticValue properties = SemanticFields.get(item, "properties"), hasNbt = SemanticFields.get(item, "has_nbt");
            if (identity == null || !identity.matches("[a-z0-9_.-]+:[A-Za-z0-9_./-]+")) return "GT锁定物品缺少命名身份";
            if (count == null || count.type != SemanticValue.Type.INT || count.bits() != 1) return "GT锁定物品配置数量必须为一";
            if (damage == null || damage.type != SemanticValue.Type.INT || damage.bits() < 0) return "GT锁定物品damage需要非负INT";
            if (properties == null || properties.type != SemanticValue.Type.PROPERTIES) return "GT锁定物品properties不是compound";
            for (String key : Arrays.asList("id", "Count", "Damage"))
                if (SemanticFields.get(properties, key) != null) return "GT锁定物品属性重复声明身份字段：" + key;
            if (hasNbt == null || hasNbt.type != SemanticValue.Type.BOOLEAN
                || (hasNbt.bits() != 0) != properties.propertyValues().containsKey("tag")) return "GT锁定物品标签存在性冲突";
            return item.memoryBytes() <= 65536 ? "" : "GT锁定物品配置超过64KiB";
        }
        @Override public String sourceProblem(SemanticValue source) {
            String problem = compound(source);
            if (!problem.isEmpty() || source == null) return problem;
            SemanticValue item = SemanticFields.get(source, "lockedItem");
            if (item == null) return "";
            SemanticValue id = SemanticFields.get(item, "id"), count = SemanticFields.get(item, "Count"), damage = SemanticFields.get(item, "Damage");
            return item.type == SemanticValue.Type.PROPERTIES && id != null && id.type == SemanticValue.Type.SHORT
                && count != null && count.type == SemanticValue.Type.BYTE && count.bits() == 1
                && damage != null && damage.type == SemanticValue.Type.SHORT && damage.bits() >= 0
                ? "" : "GT锁定物品来源需要SHORT身份、单件BYTE数量与非负SHORT损伤";
        }
    }
}
