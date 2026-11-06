package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** ME输出仓的玩家投递策略；缓存产物与drive各由其资源owner持有。 */
public final class GregTechMEOutputProfile implements GregTechMetaProfiles.Profile {
    public static final String ITEM_ID = "gregtech:me_item_output", FLUID_ID = "gregtech:me_fluid_output";
    public static final GregTechMEOutputProfile ITEM = new GregTechMEOutputProfile(true), FLUID = new GregTechMEOutputProfile(false);
    public static final int MIN_REFRESH_TICKS = 40, MAX_REFRESH_TICKS = Integer.MAX_VALUE / 20 * 20;
    private final boolean item;
    private final Set<String> source;

    private GregTechMEOutputProfile(boolean item) {
        this.item = item;
        Set<String> fields = new LinkedHashSet<>(Arrays.asList("cacheMode", "checkMode", "myPriority", "refreshTime",
            "additionalConnection", "cache", "baseCapacity", "proxy"));
        // 原外层load把旧cache根迁入真实产物；资源解码负责解释，配置不读其形状或数量。
        fields.addAll(item ? Arrays.asList("cachedStack", "cachedItems", "lockedItem") : Arrays.asList("cachedFluids", "mMode", "lockedFluidName"));
        // ME的store/filter、工具与自有GUI均由provider接管；父锁字段只保raw，不是本族玩家配置。
        source = Collections.unmodifiableSet(fields);
    }
    public String id() { return item ? ITEM_ID : FLUID_ID; }
    public String medium() { return item ? "item" : "fluid"; }
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return source; }
    @Override public Set<String> resourceKeys() { return Collections.singleton(GregTechMEOutputResources.resourceKey(item)); }
    @Override public Set<String> resourceSourceFields() { return new java.util.LinkedHashSet<>(item ? java.util.Arrays.asList("cache", "cachedStack", "cachedItems") : java.util.Arrays.asList("cache", "cachedFluids")); }
    @Override public boolean initialResource(String key, club.heiqi.qz_architect.core.construction.ConstructionConfig.InitialContents contents) { return false; }
    @Override public String resourceProblem(SemanticValue resources) {
        SemanticValue cache = SemanticFields.get(resources, GregTechMEOutputResources.resourceKey(item));
        return cache == null ? "ME输出缺少完整缓存资源" : GregTechMEOutputResources.validate(item, cache);
    }
    @Override public List<Material> resourceMaterials(SemanticValue resources) {
        SemanticValue cache = SemanticFields.get(resources, GregTechMEOutputResources.resourceKey(item));
        if (cache == null) return Collections.emptyList();
        try { return GregTechMEOutputResources.materials(item, cache); }
        catch (IllegalArgumentException | ArithmeticException invalid) { return Collections.emptyList(); }
    }
    @Override public String validate(SemanticValue value) {
        if (!only(value, "medium", "cache_enabled", "check_enabled", "priority", "refresh_ticks", "all_sides")
            || !medium().equals(SemanticFields.text(value, "medium"))) return "ME输出配置需要明确媒介与完整投递策略";
        for (String key : Arrays.asList("cache_enabled", "check_enabled", "all_sides")) {
            SemanticValue flag = SemanticFields.get(value, key);
            if (flag == null || flag.type != SemanticValue.Type.BOOLEAN) return "ME输出配置开关不是BOOLEAN：" + key;
        }
        SemanticValue priority = SemanticFields.get(value, "priority"), refresh = SemanticFields.get(value, "refresh_ticks");
        if (priority == null || priority.type != SemanticValue.Type.INT) return "ME输出优先级需要INT";
        return refreshProblem(refresh);
    }
    private static String refreshProblem(SemanticValue refresh) {
        // 两原GUI都是整数秒IntSyncValue乘20；setter的下限不足以证明41ticks是正常玩家配置。
        return refresh == null || refresh.type != SemanticValue.Type.INT || refresh.bits() < MIN_REFRESH_TICKS
            || refresh.bits() > MAX_REFRESH_TICKS || refresh.bits() % 20 != 0
            ? "ME输出刷新间隔必须为40..2147483640内的20倍INT ticks" : "";
    }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) {
        // 连接策略为前面或全部面，不含绝对方向；共同facing由机器语义变换。
        return validate(value).isEmpty() ? value : null;
    }
    @Override public String sourceProblem(SemanticValue raw) {
        if (raw == null) return "";
        if (raw.type != SemanticValue.Type.PROPERTIES) return "ME输出来源不是compound";
        for (String key : Arrays.asList("cacheMode", "checkMode", "additionalConnection")) {
            SemanticValue flag = SemanticFields.get(raw, key);
            if (flag == null || flag.type != SemanticValue.Type.BYTE || flag.bits() < 0 || flag.bits() > 1)
                return "ME输出来源缺明确玩家开关：" + key;
        }
        SemanticValue priority = SemanticFields.get(raw, "myPriority");
        if (priority == null || priority.type != SemanticValue.Type.INT) return "ME输出来源优先级不是INT";
        String refresh = refreshProblem(SemanticFields.get(raw, "refreshTime"));
        if (!refresh.isEmpty()) return refresh;
        // 旧外层缓存是真资源，不是运行镜像；只保raw并明确缺口，已知新cache仍由资源owner独立报价。
        for (String key : item ? Arrays.asList("cachedStack", "cachedItems") : Collections.singletonList("cachedFluids"))
            if (SemanticFields.get(raw, key) != null) return "ME输出旧版缓存尚未归入正式资源：" + key;
        // proxy/baseCapacity及父锁只作来源归属；不以AE活动或网络可用性阻断正常配置。
        return "";
    }
    private static boolean only(SemanticValue value, String... names) {
        return value != null && value.type == SemanticValue.Type.PROPERTIES
            && value.propertyValues().keySet().equals(new LinkedHashSet<>(Arrays.asList(names)));
    }
}
