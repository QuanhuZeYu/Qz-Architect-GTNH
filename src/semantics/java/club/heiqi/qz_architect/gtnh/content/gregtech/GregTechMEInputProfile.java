package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** ME补货意图独立于AE镜像；模板仅为命名配置，不贡献物品或流体材料。 */
public final class GregTechMEInputProfile implements GregTechMetaProfiles.Profile {
    public static final String ITEM_ID = "gregtech:me_item_input", FLUID_ID = "gregtech:me_fluid_input";
    public static final GregTechMEInputProfile ITEM = new GregTechMEInputProfile(true), FLUID = new GregTechMEInputProfile(false);
    public static final int TEMPLATE_SLOTS = 16;
    private final boolean item;
    private final Set<String> source;
    private GregTechMEInputProfile(boolean item) {
        this.item = item;
        Set<String> fields = new LinkedHashSet<>(Arrays.asList("version", "slots", "proxy", "additionalConnection", "refreshTime"));
        fields.add(item ? "autoStock" : "autoPull"); fields.add(item ? "minAutoPullStackSize" : "minAmount");
        // 旧镜像根仍只有运行归属；不从其数量构造材料或准入条件。
        fields.add(item ? "sizes" : "storedFluids");
        // Fluid继承Input.saveNBTData写此字段，但ME螺丝刀已改为补货策略，
        // 填罐/容器/物品槽入口均关闭，AE模板与补货不消费父过滤；它不是ME玩家配置。
        if (!item) fields.add("disableFilter");
        source = Collections.unmodifiableSet(fields);
    }
    public String id() { return item ? ITEM_ID : FLUID_ID; }
    public String medium() { return item ? "item" : "fluid"; }
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return source; }
    @Override public String validate(SemanticValue value) {
        if (!only(value, "medium", "automatic", "minimum", "refresh_ticks", "all_sides", "templates")
            || !medium().equals(SemanticFields.text(value, "medium"))) return "ME补货配置需要明确媒介与完整玩家策略";
        for (String key : Arrays.asList("automatic", "all_sides")) {
            SemanticValue flag = SemanticFields.get(value, key);
            if (flag == null || flag.type != SemanticValue.Type.BOOLEAN) return "ME补货开关不是BOOLEAN：" + key;
        }
        for (String key : Arrays.asList("minimum", "refresh_ticks")) {
            SemanticValue amount = SemanticFields.get(value, key);
            if (amount == null || amount.type != SemanticValue.Type.INT || amount.bits() < 1) return "ME补货参数需要正INT：" + key;
        }
        SemanticValue templates = SemanticFields.get(value, "templates");
        if (templates == null || templates.type != SemanticValue.Type.LIST || templates.list().size() > TEMPLATE_SLOTS)
            return "ME手动模板必须为有界槽表";
        if (SemanticFields.flag(value, "automatic") && !templates.list().isEmpty()) return "ME自动列举结果不属于正式模板";
        int previous = -1;
        for (SemanticValue entry : templates.list()) {
            SemanticValue slot = SemanticFields.get(entry, "slot"), template = SemanticFields.get(entry, "template");
            if (!only(entry, "slot", "template") || slot == null || slot.type != SemanticValue.Type.INT
                || slot.bits() <= previous || slot.bits() >= TEMPLATE_SLOTS) return "ME模板下标需要唯一升序本地配置位";
            previous = (int) slot.bits();
            String invalid = item ? itemProblem(template) : GregTechMetaResources.fluidProblem(template);
            if (!invalid.isEmpty()) return invalid;
            if (!item && SemanticFields.integer(template, "amount", -1) != 1) return "ME流体模板只声明单单位类型";
        }
        return "";
    }
    private static String itemProblem(SemanticValue value) {
        if (value == null || value.type != SemanticValue.Type.PROPERTIES) return "ME物品模板不是compound";
        String identity = SemanticFields.text(value, "identity");
        SemanticValue damage = SemanticFields.get(value, "damage"), count = SemanticFields.get(value, "count");
        if (identity == null || identity.isEmpty() || damage == null || damage.type != SemanticValue.Type.INT
            || damage.bits() < 0 || damage.bits() > 32767 || count == null || count.type != SemanticValue.Type.INT || count.bits() != 1)
            return "ME物品模板需要完整命名单件物品";
        for (String key : value.propertyValues().keySet()) if (!Arrays.asList("identity", "damage", "count", "properties", "has_nbt", "source").contains(key))
            return "ME物品模板含未声明字段：" + key;
        SemanticValue properties = SemanticFields.get(value, "properties"), nbt = SemanticFields.get(value, "has_nbt");
        if (properties != null && properties.type != SemanticValue.Type.PROPERTIES || nbt != null && nbt.type != SemanticValue.Type.BOOLEAN)
            return "ME物品模板标签形状无效";
        return "";
    }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return validate(value).isEmpty() ? value : null; }
    @Override public String sourceProblem(SemanticValue raw) {
        if (raw == null) return "";
        if (raw.type != SemanticValue.Type.PROPERTIES) return "ME输入来源不是compound";
        for (String key : Arrays.asList(item ? "autoStock" : "autoPull", "additionalConnection")) {
            SemanticValue flag = SemanticFields.get(raw, key);
            if (flag == null || flag.type != SemanticValue.Type.BYTE || flag.bits() < 0 || flag.bits() > 1) return "ME来源缺明确玩家开关：" + key;
        }
        for (String key : Arrays.asList(item ? "minAutoPullStackSize" : "minAmount", "refreshTime")) {
            SemanticValue amount = SemanticFields.get(raw, key);
            if (amount == null || amount.type != SemanticValue.Type.INT || amount.bits() < 1) return "ME来源玩家参数不是正INT：" + key;
        }
        // 自动模式完全不解释slots、extracted、amount、proxy或旧镜像格式。
        if (SemanticFields.get(raw, item ? "autoStock" : "autoPull").bits() != 0) return "";
        SemanticValue version = SemanticFields.get(raw, "version");
        return version != null && version.type == SemanticValue.Type.INT && version.bits() == 1 ? "" : "ME手动模板需要原生v1配置来源";
    }
    public static SemanticValue value(String medium, boolean automatic, int minimum, int refresh, boolean allSides, List<SemanticValue> templates) {
        return SemanticValue.properties(SemanticValue.property("medium", SemanticValue.text(medium)),
            SemanticValue.property("automatic", SemanticValue.bool(automatic)), SemanticValue.property("minimum", SemanticValue.intValue(minimum)),
            SemanticValue.property("refresh_ticks", SemanticValue.intValue(refresh)), SemanticValue.property("all_sides", SemanticValue.bool(allSides)),
            SemanticValue.property("templates", SemanticValue.list(templates)));
    }
    public static SemanticValue entry(int slot, SemanticValue template) {
        return SemanticValue.properties(SemanticValue.property("slot", SemanticValue.intValue(slot)), SemanticValue.property("template", template));
    }
    private static boolean only(SemanticValue value, String... fields) {
        return value != null && value.type == SemanticValue.Type.PROPERTIES
            && value.propertyValues().keySet().equals(new LinkedHashSet<>(Arrays.asList(fields)));
    }
}
