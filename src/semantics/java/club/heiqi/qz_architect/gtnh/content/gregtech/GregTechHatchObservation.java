package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Collections;
import java.util.Set;
import club.heiqi.qz_architect.core.content.ContentRegistry;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 背景由控制器形成过程提供；旧配置只在所属观察能力核准后迁为预览资料。 */
final class GregTechHatchObservation {
    static final String OBSERVATIONS = "qz:observations", ID = GregTechHatchProfiles.APPEARANCE_ID;
    private static final String LEGACY_INPUT = "hatch_appearance";
    private GregTechHatchObservation() {}

    private static SemanticValue current(SemanticValue state) {
        return SemanticFields.get(SemanticFields.get(SemanticFields.get(state, "properties"), OBSERVATIONS), ID);
    }
    private static SemanticValue input(SemanticValue state) {
        return SemanticFields.get(SemanticFields.get(state, "profiles"), GregTechMetaProfiles.INPUT_BUS);
    }
    /** 预览读取不查注册表；冲突与非法旧五字段不能通过读取顺序选出一个真值。 */
    static SemanticValue observed(SemanticValue state) {
        SemanticValue properties = SemanticFields.get(state, "properties"), facts = SemanticFields.get(properties, OBSERVATIONS);
        SemanticValue profiles = SemanticFields.get(state, "profiles");
        if (properties != null && properties.type != SemanticValue.Type.PROPERTIES
            || facts != null && facts.type != SemanticValue.Type.PROPERTIES
            || profiles != null && profiles.type != SemanticValue.Type.PROPERTIES) return null;
        SemanticValue value = current(state);
        SemanticValue flat = SemanticFields.get(profiles, ID);
        SemanticValue bus = input(state), legacy = SemanticFields.get(bus, LEGACY_INPUT);
        if (legacy != null && !GregTechMetaProfiles.inputBusProblem(bus).isEmpty()) return null;
        for (SemanticValue candidate : new SemanticValue[] {flat, legacy}) {
            if (candidate == null) continue;
            candidate = GregTechHatchAppearance.normalize(candidate);
            if (value != null && !GregTechHatchAppearance.normalize(value).equals(candidate)) return null;
            value = candidate;
        }
        return GregTechHatchAppearance.normalize(value);
    }

    static SemanticValue normalize(SemanticValue state, ContentRegistry<GregTechMetaProfiles.Profile> snapshot) {
        if (state == null || state.type != SemanticValue.Type.PROPERTIES) return state;
        SemanticValue profiles = SemanticFields.get(state, "profiles"), properties = SemanticFields.get(state, "properties");
        if (profiles != null && profiles.type != SemanticValue.Type.PROPERTIES) return gap(state, "GT配置profiles不是compound");
        SemanticValue facts = SemanticFields.get(properties, OBSERVATIONS), bus = input(state);
        SemanticValue flat = SemanticFields.get(profiles, ID), legacy = SemanticFields.get(bus, LEGACY_INPUT);
        if (facts != null && facts.type != SemanticValue.Type.PROPERTIES) return gap(state, "GT仓背景观测不是命名compound");
        if (legacy != null) {
            String invalid = GregTechMetaProfiles.inputBusProblem(bus);
            if (!invalid.isEmpty()) return gap(state, invalid);
        }
        for (SemanticValue declared : new SemanticValue[] {current(state), flat}) {
            if (declared == null) continue;
            String invalid = check(declared, nativeSource(properties), snapshot);
            if (!invalid.isEmpty()) return gap(state, invalid);
        }
        SemanticValue value = observed(state);
        if (value == null) {
            if (current(state) != null || flat != null || legacy != null) return gap(state, "GT仓新旧背景观测重复冲突");
            return emptyProfiles(state, profiles);
        }
        if (properties != null && properties.type != SemanticValue.Type.PROPERTIES) return gap(state, "GT仓背景来源属性不是compound");
        String invalid = check(value, nativeSource(properties), snapshot);
        if (!invalid.isEmpty()) return gap(state, invalid);
        if (flat != null) profiles = SemanticFields.without(profiles, ID);
        if (legacy != null) profiles = SemanticFields.with(profiles, GregTechMetaProfiles.INPUT_BUS, SemanticFields.without(bus, LEGACY_INPUT));
        facts = SemanticFields.with(facts, ID, value);
        state = SemanticFields.with(state, "properties", SemanticFields.with(properties, OBSERVATIONS, facts));
        return emptyProfiles(state, profiles);
    }

    private static SemanticValue emptyProfiles(SemanticValue state, SemanticValue profiles) {
        if (profiles == null) return state;
        return profiles.propertyValues().isEmpty() ? SemanticFields.without(state, "profiles") : SemanticFields.with(state, "profiles", profiles);
    }
    /** 只有观测包装而没有原生字段时等同未携带来源，原生compound仍完整交给固定owner。 */
    static SemanticValue nativeSource(SemanticValue properties) {
        properties = GregTechRecipeContext.nativeSource(properties);
        if (properties == null || properties.type != SemanticValue.Type.PROPERTIES) return properties;
        SemanticValue facts = SemanticFields.get(properties, OBSERVATIONS);
        if (SemanticFields.get(facts, ID) == null) return properties;
        facts = SemanticFields.without(facts, ID);
        properties = facts.propertyValues().isEmpty() ? SemanticFields.without(properties, OBSERVATIONS) : SemanticFields.with(properties, OBSERVATIONS, facts);
        return properties.propertyValues().isEmpty() ? null : properties;
    }
    private static String check(SemanticValue value, SemanticValue source, ContentRegistry<GregTechMetaProfiles.Profile> snapshot) {
        GregTechMetaProfiles.Profile owner = snapshot.find(ID);
        if (owner == null) return "GT仓背景缺少所属观察能力：" + ID;
        String invalid = owner.validate(value);
        if (!invalid.isEmpty()) return ID + ":" + invalid;
        invalid = owner.sourceProblem(source);
        return invalid.isEmpty() ? "" : ID + ":" + invalid;
    }
    static String problem(SemanticValue state, ContentRegistry<GregTechMetaProfiles.Profile> snapshot) {
        SemanticValue properties = SemanticFields.get(state, "properties"), facts = SemanticFields.get(properties, OBSERVATIONS);
        if (facts == null) return "";
        if (facts.type != SemanticValue.Type.PROPERTIES) return "GT仓背景观测不是命名compound";
        SemanticValue value = SemanticFields.get(facts, ID);
        return value == null ? "" : check(value, nativeSource(properties), snapshot);
    }
    static boolean hasObserved(SemanticValue state, ContentRegistry<GregTechMetaProfiles.Profile> snapshot) {
        state = normalize(state, snapshot);
        return current(state) != null && SemanticFields.get(state, "semantic_gap") == null && problem(state, snapshot).isEmpty();
    }
    static Set<String> claimedSourceFields(SemanticValue state, ContentRegistry<GregTechMetaProfiles.Profile> snapshot) {
        return hasObserved(state, snapshot) ? snapshot.find(ID).sourceFields() : Collections.emptySet();
    }
    /** 不移除其它观察命名，未知资料继续由原source门禁返回缺口。 */
    static SemanticValue remainingSource(SemanticValue state, SemanticValue source, ContentRegistry<GregTechMetaProfiles.Profile> snapshot) {
        if (!hasObserved(state, snapshot) || source == null || source.type != SemanticValue.Type.PROPERTIES) return source;
        SemanticValue facts = SemanticFields.get(source, OBSERVATIONS);
        if (facts == null || facts.type != SemanticValue.Type.PROPERTIES) return source;
        facts = SemanticFields.without(facts, ID);
        return facts.propertyValues().isEmpty() ? SemanticFields.without(source, OBSERVATIONS) : SemanticFields.with(source, OBSERVATIONS, facts);
    }
    static SemanticValue transform(SemanticValue state, SpatialTransform transform, ContentRegistry<GregTechMetaProfiles.Profile> snapshot, SemanticValue sourceState) {
        SemanticValue value = current(state);
        if (value == null) return state;
        if (!problem(state, snapshot).isEmpty()) return null;
        GregTechMetaProfiles.Profile owner = snapshot.find(ID);
        SemanticValue next = owner.transform(value, transform, sourceState);
        if (next == null || !owner.validate(next).isEmpty()) return null;
        SemanticValue properties = SemanticFields.get(state, "properties"), facts = SemanticFields.get(properties, OBSERVATIONS);
        return SemanticFields.with(state, "properties", SemanticFields.with(properties, OBSERVATIONS, SemanticFields.with(facts, ID, next)));
    }
    private static SemanticValue gap(SemanticValue state, String problem) {
        String previous = SemanticFields.text(state, "semantic_gap");
        if (previous != null && previous.contains(problem)) return state;
        return SemanticFields.with(state, "semantic_gap", SemanticValue.text(previous == null || previous.isEmpty() ? problem : previous + ";" + problem));
    }
}
