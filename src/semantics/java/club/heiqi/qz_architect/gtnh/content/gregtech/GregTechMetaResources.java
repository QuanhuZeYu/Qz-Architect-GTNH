package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Map;
import java.util.TreeMap;
import java.util.List;
import java.util.ArrayList;
import club.heiqi.qz_architect.core.content.ContentRegistry;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** resources 是正式资源的唯一权威；旧字段仅在输入正常化时解释。 */
public final class GregTechMetaResources {
    private static final java.util.List<String> KEYS = Arrays.asList("fluids", "stored_energy", "stored_steam");
    private GregTechMetaResources() {}

    public static SemanticValue normalize(SemanticValue state) { return normalize(state,GregTechMetaProfiles.defaults()); }
    public static SemanticValue normalize(SemanticValue state,ContentRegistry<GregTechMetaProfiles.Profile> profiles) {
        if (state == null || state.type != SemanticValue.Type.PROPERTIES) return state;
        SemanticValue value = SemanticFields.get(state, "resources");
        if (value != null && value.type != SemanticValue.Type.PROPERTIES)
            return SemanticFields.with(SemanticFields.without(state, "fluids", "stored_energy", "stored_steam"), "semantic_gap", SemanticValue.text("GT正式resources不是compound"));
        Map<String, SemanticValue> resources = new TreeMap<>();
        if (value != null) resources.putAll(value.propertyValues());
        for (String key : KEYS) {
            SemanticValue legacy = SemanticFields.get(state, key);
            SemanticValue declared = resources.get(key);
            if (key.equals("fluids")) {
                if (legacy != null) legacy = legacyFluids(legacy, SemanticFields.text(state, "family"),GregTechMultiInputProfile.active(state,profiles));
                // 微波机首次 tick 写出一个零量氮等离子占位，蓝图用空槽表达同一资源事实。
                String machine = SemanticFields.text(state, "machine");
                if (machine != null && machine.matches("basicmachine[.]microtransmitter[.]0[3-8]")) {
                    legacy = withoutMicrowavePlaceholder(legacy);
                    declared = withoutMicrowavePlaceholder(declared);
                    if (declared != null) resources.put(key, declared);
                }
                // basic合同没有family字段；配方待产物只保原来源，新建目标采用正常初始态。
                if (SemanticFields.get(state, "family") == null) {
                    if (legacy != null && legacy.type == SemanticValue.Type.PROPERTIES) legacy = SemanticFields.without(legacy, "recipe_output");
                    if (declared != null && declared.type == SemanticValue.Type.PROPERTIES) {
                        declared = SemanticFields.without(declared, "recipe_output");
                        resources.put(key, declared);
                    }
                }
            }
            if (declared != null && legacy != null && !declared.equals(legacy))
                state = SemanticFields.with(state, "semantic_gap", SemanticValue.text("GT资源新旧字段冲突：" + key));
            if (declared == null && legacy != null) resources.put(key, legacy);
        }
        // 来源是旧输入的缺省资料；显式正式资源优先，来源备份保持原样。
        SemanticValue source = SemanticFields.get(state, "properties");
        for (String[] field : new String[][] {{"stored_energy", "mStoredEnergy"}, {"stored_steam", "mStoredSteam"}}) {
            SemanticValue legacy = SemanticFields.get(source, field[1]);
            if (value == null && !resources.containsKey(field[0]) && legacy != null) resources.put(field[0], legacy);
        }
        state = SemanticFields.without(state, "fluids", "stored_energy", "stored_steam");
        return value == null && resources.isEmpty() ? state : SemanticFields.with(state, "resources", SemanticFields.value(resources));
    }

    private static SemanticValue withoutMicrowavePlaceholder(SemanticValue fluids) {
        SemanticValue input = SemanticFields.get(fluids, "input");
        if (input == null || input.type != SemanticValue.Type.PROPERTIES || input.propertyValues().size() != 2
            || !"plasma.nitrogen".equals(SemanticFields.text(input, "fluid"))) return fluids;
        SemanticValue amount = SemanticFields.get(input, "amount");
        return amount != null && amount.type == SemanticValue.Type.INT && amount.bits() == 0
            ? SemanticFields.without(fluids, "input") : fluids;
    }

    /** 旧合同的宿主槽名和流体NBT字段在这里一次转换，后续只消费命名资源。 */
    private static SemanticValue legacyFluids(SemanticValue fluids, String family,boolean multi) {
        if (fluids.type != SemanticValue.Type.PROPERTIES) return fluids;
        Map<String, SemanticValue> tanks = new TreeMap<>();
        for (Map.Entry<String, SemanticValue> entry : fluids.propertyValues().entrySet()) {
            String tank = entry.getKey();
            if(multi&&tank.equals("mFluid"))continue; // 原父单槽是首正量派生镜像，完整raw仍在properties。
            if(multi){int index=GregTechMultiInputProfile.sourceIndex(tank);if(index>=0)tank=GregTechMultiInputProfile.slot(index);}
            if ("fluid_pipe".equals(family) && GregTechFluidPipeProfile.sourceIndex(tank) >= 0) tank = GregTechFluidPipeProfile.slot(GregTechFluidPipeProfile.sourceIndex(tank));
            else if (tank.equals("mFluid")) tank = "input";
            else if (tank.equals("mFluidOut")) tank = "output";
            else if (tank.equals("mOutputFluid")) tank = "recipe_output";
            SemanticValue fluid = entry.getValue();
            if (fluid.type == SemanticValue.Type.PROPERTIES) {
                Map<String, SemanticValue> fields = new TreeMap<>();
                for (Map.Entry<String, SemanticValue> field : fluid.propertyValues().entrySet()) {
                    String name = field.getKey();
                    if (name.equals("FluidName")) name = "fluid";
                    else if (name.equals("Amount")) name = "amount";
                    else if (name.equals("Tag")) name = "tag";
                    if (fields.put(name, field.getValue()) != null)
                        return SemanticValue.text("GT旧流体资料包含冲突别名");
                }
                fluid = SemanticFields.value(fields);
            }
            if (tanks.put(tank, fluid) != null) return SemanticValue.text("GT旧流体资料包含冲突槽名");
        }
        return SemanticFields.value(tanks);
    }

    /** 资源声明随所属用途固定；关系或历史gap不抹掉成品报价。 */
    static final class Owners {
        final Map<String, GregTechMetaProfiles.Profile> byKey;
        final java.util.Set<GregTechMetaProfiles.Profile> profiles;
        private final Map<GregTechMetaProfiles.Profile, java.util.Set<String>> keysByOwner;

        Owners(ContentRegistry<GregTechMetaProfiles.Profile> registry) {
            byKey = GregTechMetaProfiles.resourceOwners(registry);
            profiles = java.util.Collections.unmodifiableSet(new java.util.LinkedHashSet<>(byKey.values()));
            Map<GregTechMetaProfiles.Profile, java.util.Set<String>> keys = new java.util.LinkedHashMap<>();
            for (Map.Entry<String, GregTechMetaProfiles.Profile> entry : byKey.entrySet()) {
                java.util.Set<String> owned = keys.get(entry.getValue());
                if (owned == null) { owned = new java.util.LinkedHashSet<>(); keys.put(entry.getValue(), owned); }
                owned.add(entry.getKey());
            }
            for (Map.Entry<GregTechMetaProfiles.Profile, java.util.Set<String>> entry : keys.entrySet())
                entry.setValue(java.util.Collections.unmodifiableSet(entry.getValue()));
            keysByOwner = java.util.Collections.unmodifiableMap(keys);
        }
        /** 发布时冻结的键决定完整回调闭包；旧 owner 保持空资源策略的既有调用合同。 */
        boolean reachable(GregTechMetaProfiles.Profile owner, SemanticValue state) {
            if (!(owner instanceof ResourceOnlyProfile)) return true;
            SemanticValue resources = SemanticFields.get(state, "resources");
            for (String key : keysByOwner.get(owner)) if (SemanticFields.get(resources, key) != null) return true;
            return false;
        }
        SemanticValue owned(SemanticValue resources, GregTechMetaProfiles.Profile owner) {
            return projectOwned(resources, keysByOwner.get(owner));
        }
    }
    public static SemanticValue owned(SemanticValue resources, GregTechMetaProfiles.Profile profile) {
        return projectOwned(resources, profile.resourceKeys());
    }
    private static SemanticValue projectOwned(SemanticValue resources, Iterable<String> keys) {
        Map<String, SemanticValue> values = new TreeMap<>();
        for (String key : keys) {
            SemanticValue value = SemanticFields.get(resources, key);
            if (value != null) values.put(key, value);
        }
        return SemanticFields.value(values);
    }
    public static List<Material> materials(SemanticValue state, ContentRegistry<GregTechMetaProfiles.Profile> profiles) {
        return materialsNormalized(normalize(state, profiles), profiles);
    }
    /** 解释器直接复用本用途的正式资源，公共入口负责历史字段迁移。 */
    static List<Material> materialsNormalized(SemanticValue state, ContentRegistry<GregTechMetaProfiles.Profile> profiles) {
        return materialsNormalized(state, new Owners(profiles));
    }

    static List<Material> materialsNormalized(SemanticValue state, Owners owners) {
        List<Material> materials = new ArrayList<>();
        SemanticValue resources = SemanticFields.get(state, "resources");
        for (GregTechMetaProfiles.Profile profile : owners.profiles) {
            if (!owners.reachable(profile, state)) continue;
            SemanticValue values = owners.owned(resources, profile);
            if (!values.propertyValues().isEmpty() && profile.resourceProblem(values).isEmpty()) materials.addAll(profile.resourceMaterials(values));
        }
        return java.util.Collections.unmodifiableList(materials);
    }
    public static String legacyFluidProblem(SemanticValue fluid) {
        return fluidsProblem(legacyFluids(SemanticValue.properties(SemanticValue.property("input", fluid)), null, false));
    }

    public static SemanticValue observation(SemanticValue observed, SemanticValue target) {
        return observationNormalized(normalize(observed), normalize(target));
    }

    /** 固定用途已归一双方状态后，只筛选目标声明的正式资源维度。 */
    static SemanticValue observationNormalized(SemanticValue observed, SemanticValue target) {
        SemanticValue wanted = SemanticFields.get(target, "resources");
        SemanticValue current = SemanticFields.get(observed, "resources");
        if (wanted == null) return SemanticFields.without(observed, "resources");
        if (current == null || current.type != SemanticValue.Type.PROPERTIES) return observed;
        Map<String, SemanticValue> fields = new TreeMap<>(current.propertyValues());
        fields.keySet().retainAll(wanted.propertyValues().keySet());
        return SemanticFields.with(observed, "resources", SemanticFields.value(fields));
    }

    public static SemanticValue resource(SemanticValue state, String key) {
        return SemanticFields.get(SemanticFields.get(normalize(state), "resources"), key);
    }

    public static String problem(SemanticValue state) { return problem(state, GregTechMetaProfiles.defaults()); }
    public static String problem(SemanticValue state, ContentRegistry<GregTechMetaProfiles.Profile> profiles) {
        return problem(state, profiles, null);
    }

    static String problem(SemanticValue state, ContentRegistry<GregTechMetaProfiles.Profile> profiles, Owners fixedOwners) {
        SemanticValue resources = SemanticFields.get(state, "resources");
        if (resources == null) resources = SemanticValue.properties();
        if (resources.type != SemanticValue.Type.PROPERTIES) return "GT正式resources不是compound";
        Owners owners = fixedOwners == null ? new Owners(profiles) : fixedOwners;
        for (String key : resources.propertyValues().keySet())
            if (!KEYS.contains(key) && !owners.byKey.containsKey(key)) return "GT含未声明的正式资源：" + key;
        for (GregTechMetaProfiles.Profile owner : owners.profiles) {
            if (!owners.reachable(owner, state)) continue;
            SemanticValue values = owners.owned(resources, owner);
            if (values.propertyValues().isEmpty()) continue; // owner配置存在不等于本用途声明资源目标。
            String problem = owner.resourceProblem(values);
            if (!problem.isEmpty()) return problem;
        }
        for (String key : Arrays.asList("stored_energy", "stored_steam")) {
            SemanticValue value = SemanticFields.get(resources, key);
            if (value != null && (value.type != SemanticValue.Type.LONG || value.bits() < 0)) return "GT能源状态类型或数量错误：" + key;
        }
        SemanticValue fluids=SemanticFields.get(resources,"fluids");
        if(GregTechMultiInputProfile.active(state,profiles)&&fluids!=null&&fluids.type==SemanticValue.Type.PROPERTIES)
            for(String slot:fluids.propertyValues().keySet())if(GregTechMultiInputProfile.index(slot)<0)return "MultiInput含额外正式流体槽，保留原声明："+slot;
        return fluidsProblem(fluids);
    }

    /** 纯电成品按资源形状、蒸汽、流体顺序核对；所属诊断由 profile 提供。 */
    static String pureElectricProblem(SemanticValue resources, String shapeProblem, String steamProblem, String fluidProblem) {
        if (resources == null) return "";
        if (resources.type != SemanticValue.Type.PROPERTIES) return shapeProblem;
        SemanticValue steam = SemanticFields.get(resources, "stored_steam"), fluids = SemanticFields.get(resources, "fluids");
        if (steam != null && (steam.type != SemanticValue.Type.LONG || steam.bits() != 0)) return steamProblem;
        return fluids == null || fluids.type == SemanticValue.Type.PROPERTIES && fluids.propertyValues().isEmpty() ? "" : fluidProblem;
    }

    public static String fluidsProblem(SemanticValue fluids) {
        if (fluids == null) return "";
        if (fluids.type != SemanticValue.Type.PROPERTIES) return "GT流体状态不是命名槽位compound";
        for (Map.Entry<String, SemanticValue> tank : fluids.propertyValues().entrySet()) {
            if (tank.getKey().isEmpty()) return "GT流体槽位名为空";
            String problem = fluidProblem(tank.getValue());
            if (!problem.isEmpty()) return tank.getKey() + ":" + problem;
        }
        return "";
    }

    public static String fluidProblem(SemanticValue fluid) {
        if (fluid == null || fluid.type != SemanticValue.Type.PROPERTIES) return "GT流体不是compound";
        String identity = SemanticFields.text(fluid, "fluid");
        SemanticValue amount = SemanticFields.get(fluid, "amount");
        if (identity == null || identity.isEmpty() || amount == null || amount.type != SemanticValue.Type.INT || amount.bits() < 0)
            return "GT流体缺少命名身份或非负INT数量";
        SemanticValue tag = SemanticFields.get(fluid, "tag");
        if (tag != null && tag.type != SemanticValue.Type.PROPERTIES) return "GT流体tag不是compound";
        for (String field : fluid.propertyValues().keySet())
            if (!Arrays.asList("fluid", "amount", "tag").contains(field)) return "GT流体含未声明的扩展配置：" + field;
        return "";
    }

    /** 只比较目标已经声明的资源，Actual自然保留完整resources子树。 */
    public static String mismatch(SemanticValue target, SemanticValue observed) {
        SemanticValue resources = SemanticFields.get(normalize(target), "resources");
        if (resources == null || resources.type != SemanticValue.Type.PROPERTIES || resources.propertyValues().isEmpty()) return "";
        SemanticValue actual = SemanticFields.get(normalize(observed), "resources");
        for (String key : resources.propertyValues().keySet()) {
            SemanticValue desired = SemanticFields.get(resources, key);
            if (!desired.equals(SemanticFields.get(actual, key))) return key;
        }
        return "";
    }

    public static String contents(SemanticValue state) { return contents(state, GregTechMetaProfiles.defaults()); }
    public static String contents(SemanticValue state, ContentRegistry<GregTechMetaProfiles.Profile> profiles) {
        // 一次判定只消费同一用途快照正规化的资源树，旧流体布局也不借默认Profile重解释。
        SemanticValue resources = SemanticFields.get(normalize(state, profiles), "resources");
        for (String key : Arrays.asList("stored_energy", "stored_steam")) {
            SemanticValue value = SemanticFields.get(resources, key);
            if (value != null && value.bits() > 0) return key;
        }
        SemanticValue fluids = SemanticFields.get(resources, "fluids");
        if (fluids != null && fluids.type == SemanticValue.Type.PROPERTIES && !fluids.propertyValues().isEmpty()) return "fluids";
        for (Map.Entry<String, GregTechMetaProfiles.Profile> entry : GregTechMetaProfiles.resourceOwners(profiles).entrySet()) {
            SemanticValue values = owned(resources, entry.getValue());
            if (!values.propertyValues().isEmpty() && !entry.getValue().resourceMaterials(values).isEmpty()) return entry.getKey();
        }
        return "";
    }
}

/** 包内资源职责：不提供配置值，资源键缺席时没有 owner 策略副作用，也不从 raw 隐式提升资源。 */
interface ResourceOnlyProfile extends GregTechMetaProfiles.Profile {
    /**
     * 固定上界未报价时，按当前原记录声明完整调用的额外工作区，含保留输出与资源副本。
     * 事前只读语义形状，不做正规化、校验或负载复制；-1仍走未知能力的保守回退。
     */
    default long interpretationWorkspaceBytes(SemanticValue state) { return -1; }
}
