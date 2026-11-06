package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.List;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 中心用户意图与其已消费成品资源分开；链接、周期和派生实体由原世界维护。 */
public final class GregTechDroneProfiles {
    public static final String CENTRE_ID = "gregtech:drone_centre", DOWNLINK_ID = "gregtech:drone_downlink", RESOURCE = "consumed_drone";
    public static final List<String> ITEMS = Collections.unmodifiableList(Arrays.asList(
        "gregtech:gt.tierdDrone0", "gregtech:gt.tierdDrone1", "gregtech:gt.tierdDrone2", "gregtech:gt.tierdDrone3"));
    public static final List<String> ROTATIONS = Arrays.asList("normal", "clockwise", "upside_down", "counter_clockwise");
    public static final GregTechMultiblockProfile STANDARD = new GregTechMultiblockProfile();
    public static final GregTechMetaProfiles.Profile CENTRE = new Centre(), DOWNLINK = new Downlink();
    private GregTechDroneProfiles() {}
    /** 中心把标准模式包在专属profile内；待产物仍沿同一运行归属，不进入目标或材料。 */
    public static SemanticValue remainingRuntimeSource(SemanticValue state, SemanticValue source,
        club.heiqi.qz_architect.core.content.ContentRegistry<GregTechMetaProfiles.Profile> snapshot) {
        if (source == null || source.type != SemanticValue.Type.PROPERTIES || snapshot.find(CENTRE_ID) != CENTRE
            || !CENTRE.validate(GregTechMetaProfiles.values(state, CENTRE_ID), state).isEmpty()
            || !CENTRE.sourceProblem(GregTechHatchObservation.nativeSource(SemanticFields.get(state, "properties"))).isEmpty()) return source;
        return GregTechMultiblockProfile.withoutPendingSource(source);
    }
    public static SemanticValue item(int grade) {
        if (grade == 0) return SemanticValue.properties();
        return SemanticValue.properties(SemanticValue.property("identity", SemanticValue.text(ITEMS.get(grade - 1))),
            SemanticValue.property("count", SemanticValue.intValue(1)), SemanticValue.property("damage", SemanticValue.intValue(0)),
            SemanticValue.property("has_nbt", SemanticValue.bool(false)), SemanticValue.property("properties", SemanticValue.properties()));
    }
    public static int grade(SemanticValue item) {
        if (SemanticValue.properties().equals(item)) return 0;
        for (int grade = 1; grade <= ITEMS.size(); grade++) if (item(grade).equals(item)) return grade;
        return -1;
    }
    private static boolean only(SemanticValue value, String... keys) {
        return value != null && value.type == SemanticValue.Type.PROPERTIES && value.propertyValues().size() == keys.length
            && Arrays.asList(keys).containsAll(value.propertyValues().keySet());
    }
    private static String flag(SemanticValue value, String key, SemanticValue.Type type) {
        SemanticValue flag = SemanticFields.get(value, key);
        return flag != null && flag.type == type && flag.bits() >= 0 && flag.bits() <= 1 ? "" : "GT Drone开关类型或编码无效：" + key;
    }
    private static String emptyNativeList(SemanticValue source, String key) {
        SemanticValue list = SemanticFields.get(source, key), values = SemanticFields.get(list, "values"), element = SemanticFields.get(list, "element_type");
        return only(list, "element_type", "qz:nbt_kind", "values") && "list".equals(SemanticFields.text(list, "qz:nbt_kind"))
            && element != null && element.type == SemanticValue.Type.INT && (element.bits() == 0 || element.bits() == 10)
            && values != null && values.type == SemanticValue.Type.LIST && values.list().isEmpty()
            ? "" : "GT Drone连接元数据需要目标关系事实，首链只准空表：" + key;
    }
    /** 仅提取玩家的记录开关；生产统计和时钟由原中心维护。 */
    public static String historyProblem(SemanticValue value) {
        if (value == null || value.type != SemanticValue.Type.PROPERTIES) return "GT中心缺少记录开关来源";
        return flag(value, "Active", SemanticValue.Type.BYTE);
    }
    private static final class Centre implements GregTechMetaProfiles.Profile {
        private final Set<String> source;
        Centre() {
            Set<String> fields = new LinkedHashSet<>(STANDARD.sourceFields());
            fields.addAll(Arrays.asList("key", "useRender", "sort", "Group", "activeGroup", "dynamicUpdate", "productionData", "connectionNames", "connectionGroups", "drone"));
            source = Collections.unmodifiableSet(fields);
        }
        @Override public Set<String> sourceFields() { return source; }
        @Override public long maximumInterpretationBytes() { return 0; }
        @Override public Set<String> resourceKeys() { return Collections.singleton(RESOURCE); }
        @Override public String resourceProblem(SemanticValue resources) {
            return grade(SemanticFields.get(resources, RESOURCE)) >= 0 ? "" : "GT中心需要明确空或一件原TierDrone成品资源";
        }
        @Override public List<Material> resourceMaterials(SemanticValue resources) {
            int grade = grade(SemanticFields.get(resources, RESOURCE));
            return grade <= 0 ? Collections.emptyList() : Collections.singletonList(new Material(ITEMS.get(grade - 1), 0, 1));
        }
        @Override public String validate(SemanticValue value) {
            if (!only(value, "standard", "key", "render", "sort", "groups", "active_group", "auto_update", "record_enabled")) return "GT中心需要完整八项用户配置";
            String problem = STANDARD.validate(SemanticFields.get(value, "standard")); if (!problem.isEmpty()) return problem;
            if (SemanticFields.text(value, "key") == null || !Arrays.asList("name", "distance", "status").contains(SemanticFields.text(value, "sort"))) return "GT中心key或排序模式无效";
            for (String key : Arrays.asList("render", "auto_update", "record_enabled")) { problem = flag(value, key, SemanticValue.Type.BOOLEAN); if (!problem.isEmpty()) return problem; }
            SemanticValue groups = SemanticFields.get(value, "groups"), active = SemanticFields.get(value, "active_group");
            if (groups == null || groups.type != SemanticValue.Type.LIST || groups.list().isEmpty() || groups.list().size() > 64) return "GT中心组数需要1..64";
            for (SemanticValue name : groups.list()) if (name.type != SemanticValue.Type.TEXT || name.text().isEmpty()) return "GT中心组名需要非空TEXT，重名合法";
            return active != null && active.type == SemanticValue.Type.INT && active.bits() >= 0 && active.bits() < groups.list().size() ? "" : "GT中心active_group越界";
        }
        @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return validate(value).isEmpty() ? value : null; }
        @Override public String sourceProblem(SemanticValue source) {
            if (source == null) return "";
            String problem = STANDARD.centreSourceProblem(source); if (!problem.isEmpty()) return problem;
            for (String key : Arrays.asList("key", "sort")) { SemanticValue value = SemanticFields.get(source, key); if (value == null || value.type != SemanticValue.Type.TEXT) return "GT中心来源缺少TEXT：" + key; }
            for (String key : Arrays.asList("useRender", "dynamicUpdate")) { problem = flag(source, key, SemanticValue.Type.BYTE); if (!problem.isEmpty()) return problem; }
            if (!Arrays.asList("NAME", "DISTANCE", "STATUS").contains(SemanticFields.text(source, "sort"))) return "GT中心来源排序模式未知";
            SemanticValue groups = SemanticFields.get(source, "Group"), size = SemanticFields.get(groups, "size"), active = SemanticFields.get(source, "activeGroup");
            if (size == null || size.type != SemanticValue.Type.INT || size.bits() < 0 || size.bits() > 64) return "GT中心来源组数无效";
            int count = size.bits() == 0 ? 8 : (int) size.bits();
            if (active == null || active.type != SemanticValue.Type.INT || active.bits() < 0 || active.bits() >= count) return "GT中心来源activeGroup无效";
            for (String key : groups.propertyValues().keySet()) {
                if (key.equals("size")) continue;
                boolean known = false; for (int i = 0; i < count; i++) if (key.equals(String.valueOf(i))) known = true;
                if (!known || SemanticFields.get(groups, key).type != SemanticValue.Type.TEXT) return "GT中心来源组名索引无效：" + key;
            }
            for (String key : Arrays.asList("connectionNames", "connectionGroups")) { problem = emptyNativeList(source, key); if (!problem.isEmpty()) return problem; }
            return historyProblem(SemanticFields.get(source, "productionData"));
        }
    }
    private static final class Downlink implements GregTechMetaProfiles.Profile {
        @Override public Set<String> sourceFields() { return Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("key", "mRotation"))); }
        @Override public long maximumInterpretationBytes() { return 0; }
        @Override public String validate(SemanticValue value) {
            return only(value, "key", "rotation") && SemanticFields.text(value, "key") != null && ROTATIONS.contains(SemanticFields.text(value, "rotation"))
                ? "" : "GT Downlink需要key和命名rotation";
        }
        @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) {
            if (!validate(value).isEmpty()) return null;
            // mRotation依赖共同front；首链只接受不改变世界基底的配置，其他姿态保留明确缺口。
            return Arrays.equals(transform.basis(), new int[] {1, 2, 3}) ? value : null;
        }
        @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform, SemanticValue state) {
            if (!validate(value).isEmpty()) return null;
            String forward = SemanticFields.text(state, "facing");
            if (!GregTechMetaState.SIDES.contains(forward)) return null;
            SemanticValue pose = GregTechAlignmentProfile.rotationPose(forward, ROTATIONS.indexOf(SemanticFields.text(value, "rotation")), 0);
            SemanticValue rotated = new GregTechAlignmentProfile().transform(pose, transform);
            if (rotated == null || SemanticFields.flag(rotated, "mirrored")) return null; // 原Maintenance不保存flip。
            for (int i = 0; i < 4; i++) if (rotated.equals(GregTechAlignmentProfile.rotationPose(SemanticFields.text(rotated, "forward"), i, 0)))
                return SemanticFields.with(value, "rotation", SemanticValue.text(ROTATIONS.get(i)));
            return null;
        }
        @Override public String sourceProblem(SemanticValue source) {
            if (source == null) return "";
            SemanticValue key = SemanticFields.get(source, "key"), rotation = SemanticFields.get(source, "mRotation");
            return key != null && key.type == SemanticValue.Type.TEXT && rotation != null && rotation.type == SemanticValue.Type.BYTE && rotation.bits() >= 0 && rotation.bits() < 4
                ? "" : "GT Downlink来源需要TEXT key和四向BYTE mRotation";
        }
    }
}
