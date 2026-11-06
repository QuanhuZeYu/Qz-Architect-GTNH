package club.heiqi.qz_architect.gtnh.content.gregtech;

import club.heiqi.qz_architect.core.content.ContentRegistry;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 配方表由所属控制器绑定，输入仓只提供观察；三个/一个玩家开关仍由原profile独立维护。 */
public final class GregTechRecipeContext {
    public static final String ID = "gregtech:recipe_context";
    private static final String OBSERVATIONS = "qz:observations", LEGACY = "recipe_map";
    private static final String[] OWNERS = {GregTechMetaProfiles.INPUT_BUS, GregTechHatchProfiles.FLUID_INPUT_ID};
    private static final java.util.regex.Pattern LEGACY_RECIPE = java.util.regex.Pattern.compile("(.+)_[0-9]+_[0-9]+_[0-9]+_[0-9]+_[0-9]+");
    private GregTechRecipeContext() {}

    private static SemanticValue current(SemanticValue state) {
        return SemanticFields.get(SemanticFields.get(SemanticFields.get(state, "properties"), OBSERVATIONS), ID);
    }
    private static SemanticValue values(SemanticValue state, String id) {
        return SemanticFields.get(SemanticFields.get(state, "profiles"), id);
    }
    public static SemanticValue observed(SemanticValue state) {
        SemanticValue result = current(state);
        for (String id : OWNERS) {
            SemanticValue candidate = SemanticFields.get(values(state, id), LEGACY);
            if (candidate == null) continue;
            if (result != null && !result.equals(candidate)) return null;
            result = candidate;
        }
        return result != null && result.type == SemanticValue.Type.TEXT ? result : null;
    }
    public static SemanticValue normalize(SemanticValue state, ContentRegistry<GregTechMetaProfiles.Profile> snapshot) {
        if (state == null || state.type != SemanticValue.Type.PROPERTIES) return state;
        if (SemanticFields.get(values(state, GregTechMetaProfiles.INPUT_BUS), "hatch_appearance") != null)
            state = GregTechHatchObservation.normalize(state, snapshot);
        SemanticValue profiles = SemanticFields.get(state, "profiles"), properties = SemanticFields.get(state, "properties");
        if (profiles != null && profiles.type != SemanticValue.Type.PROPERTIES) return gap(state, "GT配置profiles不是compound");
        if (properties != null && properties.type != SemanticValue.Type.PROPERTIES) return gap(state, "GT配方上下文来源不是compound");
        if (ambiguous(state)) return gap(state, "GT配方上下文重复声明输入总线和液体输入仓owner");
        SemanticValue facts = SemanticFields.get(properties, OBSERVATIONS), candidate = current(state);
        if (facts != null && facts.type != SemanticValue.Type.PROPERTIES) return gap(state, "GT配方上下文观测不是命名compound");
        for (String id : OWNERS) {
            SemanticValue cfg = values(state, id), legacy = SemanticFields.get(cfg, LEGACY);
            if (legacy == null) continue;
            String invalid = id.equals(GregTechMetaProfiles.INPUT_BUS) ? GregTechMetaProfiles.inputBusProblem(cfg) : GregTechHatchProfiles.fluidInputProblem(cfg, true);
            if (!invalid.isEmpty()) return gap(state, invalid);
            if (candidate != null && !candidate.equals(legacy)) return gap(state, "GT新旧配方上下文重复冲突");
            candidate = legacy;
        }
        // 新捕获也可从所属profile已认领的同一原生TEXT补观察，不查询世界或注册表LIVE。
        if (candidate == null && owner(state) != null) {
            candidate = SemanticFields.get(properties, "recipeMap");
            if (candidate != null && candidate.type == SemanticValue.Type.TEXT) candidate = SemanticValue.text(nativeRecipeName(candidate.text()));
        }
        if (candidate == null) return state;
        String invalid = check(state, candidate, snapshot);
        if (!invalid.isEmpty()) return gap(state, invalid);
        for (String id : OWNERS) {
            SemanticValue cfg = values(state, id);
            if (SemanticFields.get(cfg, LEGACY) != null) profiles = SemanticFields.with(profiles, id, SemanticFields.without(cfg, LEGACY));
        }
        facts = SemanticFields.with(facts, ID, candidate);
        state = SemanticFields.with(state, "properties", SemanticFields.with(properties, OBSERVATIONS, facts));
        return SemanticFields.with(state, "profiles", profiles);
    }
    static boolean ambiguous(SemanticValue state) {
        return values(state, GregTechMetaProfiles.INPUT_BUS) != null && values(state, GregTechHatchProfiles.FLUID_INPUT_ID) != null;
    }
    private static String owner(SemanticValue state) {
        String result = null;
        for (String id : OWNERS) if (values(state, id) != null) {
            if (result != null) return null;
            result = id;
        }
        return result;
    }
    private static String check(SemanticValue state, SemanticValue value, ContentRegistry<GregTechMetaProfiles.Profile> snapshot) {
        if (value.type != SemanticValue.Type.TEXT) return "GT配方上下文必须为TEXT，空文本表示尚未绑定";
        String id = owner(state);
        if (id == null) return "GT配方上下文需要唯一所属输入仓profile";
        GregTechMetaProfiles.Profile profile = snapshot.find(id);
        if (profile == null || !profile.sourceFields().contains("recipeMap")) return "GT配方上下文缺少固定来源owner：" + id;
        SemanticValue cfg = values(state, id);
        if (SemanticFields.get(cfg, LEGACY) != null) cfg = SemanticFields.without(cfg, LEGACY);
        String invalid = profile.validate(cfg);
        if (!invalid.isEmpty()) return id + ":" + invalid;
        SemanticValue properties = SemanticFields.get(state, "properties");
        invalid = profile.sourceProblem(GregTechHatchObservation.nativeSource(properties));
        if (!invalid.isEmpty()) return id + ":" + invalid;
        SemanticValue raw = SemanticFields.get(properties, "recipeMap");
        return raw != null && !raw.equals(value) && (raw.type != SemanticValue.Type.TEXT || !nativeRecipeName(raw.text()).equals(value.text()))
            ? "GT配方上下文与原来源recipeMap冲突" : "";
    }
    /** 仅用于原生recipeMap来源；GT265旧标识同一find/group(1)规则，不改正式TEXT。 */
    private static String nativeRecipeName(String source) {
        java.util.regex.Matcher legacy = LEGACY_RECIPE.matcher(source);
        return legacy.find() ? legacy.group(1) : source;
    }
    public static String problem(SemanticValue state, ContentRegistry<GregTechMetaProfiles.Profile> snapshot) {
        state = normalize(state, snapshot);
        String gap = SemanticFields.text(state, "semantic_gap");
        if (gap != null) return gap;
        SemanticValue value = current(state);
        return value == null ? "" : check(state, value, snapshot);
    }
    public static boolean hasObserved(SemanticValue state, ContentRegistry<GregTechMetaProfiles.Profile> snapshot) {
        state = normalize(state, snapshot);
        return current(state) != null && SemanticFields.get(state, "semantic_gap") == null && check(state, current(state), snapshot).isEmpty();
    }
    static SemanticValue nativeSource(SemanticValue source) {
        if (source == null || source.type != SemanticValue.Type.PROPERTIES) return source;
        SemanticValue facts = SemanticFields.get(source, OBSERVATIONS);
        if (SemanticFields.get(facts, ID) == null) return source;
        facts = SemanticFields.without(facts, ID);
        source = facts.propertyValues().isEmpty() ? SemanticFields.without(source, OBSERVATIONS) : SemanticFields.with(source, OBSERVATIONS, facts);
        return source.propertyValues().isEmpty() ? null : source;
    }
    static SemanticValue remainingSource(SemanticValue state, SemanticValue source, ContentRegistry<GregTechMetaProfiles.Profile> snapshot) {
        return hasObserved(state, snapshot) ? nativeSource(source) : source;
    }
    private static SemanticValue gap(SemanticValue state, String problem) {
        String previous = SemanticFields.text(state, "semantic_gap");
        if (previous != null && previous.contains(problem)) return state;
        return SemanticFields.with(state, "semantic_gap", SemanticValue.text(previous == null || previous.isEmpty() ? problem : previous + ";" + problem));
    }
}
