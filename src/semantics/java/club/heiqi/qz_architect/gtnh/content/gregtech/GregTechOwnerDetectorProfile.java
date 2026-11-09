package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.ContentRegistry;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 玩家检测器只复制扫描模式；身份缓存和在线红石输出由目标载体形成。 */
public final class GregTechOwnerDetectorProfile implements GregTechMetaProfiles.Profile {
    public static final String ID = "tectech:owner_detector", MACHINE = "machine.tt.ownerdetector";
    public static final String ONLINE = "tectech:owner_online";
    public static final int NATIVE_ID = 15480, TIER = 3, METADATA = 1;
    public static final GregTechOwnerDetectorProfile INSTANCE = new GregTechOwnerDetectorProfile();
    private static final String OBSERVATIONS = "qz:observations";
    private static final Set<String> SOURCE = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(
        "eInterDim", "eUUID", "mActive", "mRedstone", "mStrongRedstone", "mRedstoneSided")));
    private GregTechOwnerDetectorProfile() {}
    public static SemanticValue values(boolean interdimensional) {
        return SemanticValue.properties(SemanticValue.property("interdimensional", SemanticValue.bool(interdimensional)));
    }
    @Override public Set<String> sourceFields() { return SOURCE; }
    @Override public long maximumInterpretationBytes() { return 4096; }
    @Override public String validate(SemanticValue value) {
        if (value == null || value.type != SemanticValue.Type.PROPERTIES
            || !value.propertyValues().keySet().equals(Collections.singleton("interdimensional"))) return "玩家检测器须完整声明interdimensional";
        SemanticValue mode = SemanticFields.get(value, "interdimensional");
        return mode != null && mode.type == SemanticValue.Type.BOOLEAN ? "" : "玩家检测器模式须为BOOLEAN";
    }
    @Override public String validate(SemanticValue value, SemanticValue state) {
        String invalid = validate(value); if (!invalid.isEmpty()) return invalid;
        if (!MACHINE.equals(SemanticFields.text(state, "machine"))) return "玩家检测器只属于固定注册成品";
        if (SemanticFields.get(state, "strong_redstone") != null) return "玩家检测器强红石输出属于运行派生态";
        SemanticValue inventory = SemanticFields.get(state, "inventory"), items = SemanticFields.get(inventory, "items");
        if (inventory != null && (inventory.type != SemanticValue.Type.PROPERTIES || SemanticFields.integer(inventory, "slots", -1) != 0
            || items == null || items.type != SemanticValue.Type.LIST || !items.list().isEmpty())) return "玩家检测器须保持零槽空库存";
        SemanticValue resources = SemanticFields.get(state, "resources");
        if (resources == null) return observationProblem(state);
        if (resources.type != SemanticValue.Type.PROPERTIES) return "玩家检测器资源须为compound";
        for (String key : Arrays.asList("stored_energy", "stored_steam")) {
            SemanticValue amount = SemanticFields.get(resources, key);
            if (amount != null && (amount.type != SemanticValue.Type.LONG || amount.bits() != 0)) return "玩家检测器不承载能源：" + key;
        }
        SemanticValue fluids = SemanticFields.get(resources, "fluids");
        if (fluids != null && (fluids.type != SemanticValue.Type.PROPERTIES || !fluids.propertyValues().isEmpty())) return "玩家检测器不承载流体";
        return observationProblem(state);
    }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return validate(value).isEmpty() ? value : null; }
    public static SemanticValue observedOnline(SemanticValue state) {
        return SemanticFields.get(SemanticFields.get(SemanticFields.get(state, "properties"), OBSERVATIONS), ONLINE);
    }
    private static String observationProblem(SemanticValue state) {
        SemanticValue properties = SemanticFields.get(state, "properties"), facts = SemanticFields.get(properties, OBSERVATIONS);
        if (properties != null && properties.type != SemanticValue.Type.PROPERTIES || facts != null && facts.type != SemanticValue.Type.PROPERTIES)
            return "玩家检测器观察须为命名compound";
        SemanticValue online = observedOnline(state), raw = SemanticFields.get(properties, "mActive");
        if (online != null && online.type != SemanticValue.Type.BOOLEAN) return "玩家检测器在线观察须为BOOLEAN";
        if (raw != null && (raw.type != SemanticValue.Type.BYTE || raw.bits() < 0 || raw.bits() > 1)) return "玩家检测器原生活跃态须为BOOLEAN BYTE";
        return online != null && raw != null && (online.bits() != 0) != (raw.bits() != 0) ? "玩家检测器在线观察与原来源冲突" : "";
    }
    /** 固定所属能力只提升同份来源的在线观察，空间变换保留观察，施工writer只消费模式。 */
    static SemanticValue normalizeObservation(SemanticValue state, ContentRegistry<GregTechMetaProfiles.Profile> snapshot) {
        SemanticValue configured = GregTechMetaProfiles.values(state, ID);
        // 缺配置由正式校验反馈；此时报价未纳入所属扩展，观察迁移不调用其解释能力。
        if (configured == null) return state;
        GregTechMetaProfiles.Profile profile = snapshot.find(ID);
        if (!MACHINE.equals(SemanticFields.text(state, "machine")) || profile == null || !profile.sourceFields().contains("mActive")
            || !profile.validate(configured).isEmpty() || !observationProblem(state).isEmpty() || observedOnline(state) != null) return state;
        SemanticValue properties = SemanticFields.get(state, "properties"), raw = SemanticFields.get(properties, "mActive");
        if (raw == null) return state;
        SemanticValue facts = SemanticFields.get(properties, OBSERVATIONS);
        return SemanticFields.with(state, "properties", SemanticFields.with(properties, OBSERVATIONS,
            SemanticFields.with(facts, ONLINE, SemanticValue.bool(raw.bits() != 0))));
    }
}
