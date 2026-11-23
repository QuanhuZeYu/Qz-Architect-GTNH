package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** FX玩家配置、AE任务资产与网络身份意图保持三个独立声明。 */
public final class GregTechMolecularAssemblerProfile implements GregTechInvariantProfile {
    public static final String ID = "gregtech:molecular_assembler_fx", ROOT = "config:hiddenCraftingFX";
    public static final GregTechMolecularAssemblerProfile INSTANCE = new GregTechMolecularAssemblerProfile();
    private GregTechMolecularAssemblerProfile() {}
    // 固定字段校验和不变变换复用原值，父固定项覆盖临时量。
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return Collections.singleton(ROOT); }
    @Override public String validate(SemanticValue value) {
        return value != null && value.type == SemanticValue.Type.PROPERTIES && value.propertyValues().keySet().equals(Collections.singleton("hidden"))
            && SemanticFields.get(value, "hidden").type == SemanticValue.Type.BOOLEAN ? "" : "分子装配厂FX需要完整hidden BOOLEAN";
    }
    public static SemanticValue values(boolean hidden) { return SemanticValue.properties(SemanticValue.property("hidden", SemanticValue.bool(hidden))); }
    public static final class Network implements GregTechInvariantProfile {
        public static final String ID = "gregtech:molecular_assembler_network";
        public static final Network INSTANCE = new Network();
        private Network() {}
        // 网络意图按引用保留；纯语义校验不复制节点来源，宿主恢复另行计费。
        @Override public long maximumInterpretationBytes() { return 0; }
        @Override public Set<String> sourceFields() { return Collections.singleton("proxy"); }
        @Override public String validate(SemanticValue value) {
            if (value == null || value.type != SemanticValue.Type.PROPERTIES || !value.propertyValues().keySet().equals(new LinkedHashSet<>(Arrays.asList("intent", "node_present", "ready")))) return "分子装配厂须完整持有网络意图";
            SemanticValue intent = SemanticFields.get(value, "intent"), node = SemanticFields.get(value, "node_present"), ready = SemanticFields.get(value, "ready");
            return intent.type == SemanticValue.Type.PROPERTIES && node.type == SemanticValue.Type.BOOLEAN && ready.type == SemanticValue.Type.BOOLEAN ? "" : "网络意图须保完整typed源与现场node/ready证据";
        }
        public static SemanticValue values(SemanticValue intent, boolean node, boolean ready) {
            return SemanticValue.properties(SemanticValue.property("intent", intent), SemanticValue.property("node_present", SemanticValue.bool(node)), SemanticValue.property("ready", SemanticValue.bool(ready)));
        }
    }
    public static final class Resources implements ResourceOnlyProfile {
        public static final String ID = "gregtech:molecular_assembler_resources", OUTPUTS = "lma_cached_outputs", JOBS = "lma_ae_jobs";
        public static final Resources INSTANCE = new Resources();
        private Resources() {}
        // 资产树复用原值且不派生材料；输入持有量继续独立计账。
        @Override public long maximumInterpretationBytes() { return 0; }
        @Override public Set<String> sourceFields() { return Collections.emptySet(); }
        @Override public Set<String> resourceSourceFields() { return Collections.singleton("cachedOutputs"); }
        @Override public Set<String> resourceKeys() { return Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(OUTPUTS, JOBS))); }
        @Override public String validate(SemanticValue value) { return "分子任务资源没有配置writer"; }
        @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return value; }
        @Override public String resourceProblem(SemanticValue resources) { return ""; }
        public static SemanticValue resources(SemanticValue outputs, SemanticValue jobs) {
            return SemanticValue.properties(SemanticValue.property(OUTPUTS, outputs), SemanticValue.property(JOBS, jobs));
        }
    }
}
