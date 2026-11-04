package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Objects;
import java.util.function.Consumer;
import club.heiqi.qz_architect.core.content.ContentSemantics;
import club.heiqi.qz_architect.core.content.ContentRegistry;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 命名配置族解释盖板行为；旧作业只消费显式Snapshot，不读后续注册。 */
public final class GregTechCoverProfiles {
    public static final String DECORATIVE = "gregtech:decorative_passage", CRAFTING = "gregtech:crafting";
    public interface Profile {
        String problem(SemanticValue configuration);
        SemanticValue transform(SemanticValue configuration, SpatialTransform transform);
    }
    public static final class Snapshot {
        private final ContentRegistry<Profile> profiles;
        private Snapshot(ContentRegistry<Profile> profiles) { this.profiles = profiles.snapshot(); }
        public Profile find(String identity) { return profiles.find(identity); }
        public long revision() { return profiles.revision(); }
    }
    private static ContentRegistry<Profile> registry = new ContentRegistry<>("gregtech:cover_configuration");
    private static final Snapshot DEFAULTS;
    private static Consumer<Snapshot> changed = next -> {};
    static {
        registry.register(DECORATIVE, "qz:gregtech", null, new Passage());
        registry.register(CRAFTING, "qz:gregtech", null, new Empty());
        // 类初始化直接冻结内建配置，避免便捷默认入口与Core持锁安装形成锁环。
        DEFAULTS = new Snapshot(registry);
    }
    private GregTechCoverProfiles() {}
    public static Snapshot defaults() { return DEFAULTS; }
    public static Snapshot snapshot() { synchronized (ContentSemantics.class) { return new Snapshot(registry); } }
    /** 仅MetaSemantics安装纯Java变更通知；必须先预验所属cap，再重发共享同一快照的纯能力。 */
    public static void onChange(Consumer<Snapshot> listener) {
        synchronized (ContentSemantics.class) { changed = Objects.requireNonNull(listener); }
    }
    public static void register(String identity, String provider, String replaces, Profile profile) {
        synchronized (ContentSemantics.class) {
            ContentRegistry<Profile> next = registry.snapshot();
            next.register(identity, provider, replaces, profile);
            // 通知只组合核心纯能力，不能调用Forge；发布预验失败时保留当前注册。
            changed.accept(new Snapshot(next));
            registry = next;
        }
    }
    private static final class Empty implements Profile {
        @Override public String problem(SemanticValue values) {
            return values != null && values.type == SemanticValue.Type.PROPERTIES && values.propertyValues().isEmpty()
                ? "" : "工作台盖板配置必须为空properties";
        }
        @Override public SemanticValue transform(SemanticValue values, SpatialTransform transform) { return values; }
    }
    private static final class Passage implements Profile {
        @Override public String problem(SemanticValue values) {
            if (values == null || values.type != SemanticValue.Type.PROPERTIES || values.propertyValues().size() != 4)
                return "装饰盖板需要四项通行配置";
            for (String field : new String[] { "redstone", "energy", "fluids", "items" }) {
                SemanticValue value = values.propertyValues().get(field);
                if (value == null || value.type != SemanticValue.Type.BOOLEAN) return "盖板通行配置需要BOOLEAN：" + field;
            }
            return "";
        }
        @Override public SemanticValue transform(SemanticValue values, SpatialTransform transform) { return values; }
    }
}
