package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 分数同位素/产物与已接收FIFO分别保有，非空资源迁移由宿主反馈能力缺口。 */
public final class GregTechDecayWarehouseResourceProfile implements ResourceOnlyProfile {
    public static final String ID = "gregtech:decay_warehouse_resources", BALANCE = "decay_balance", FIFO = "decay_pending_inputs";
    public static final GregTechDecayWarehouseResourceProfile INSTANCE = new GregTechDecayWarehouseResourceProfile();
    private static final Set<String> ROOTS = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("isotope", "product", "storedIsotope", "storedProduct", "pendingInputs")));
    private static final Set<String> KEYS = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(BALANCE, FIFO)));
    private GregTechDecayWarehouseResourceProfile() {}
    // 纯语义保留原资源引用，无负载复制或派生材料；宿主保存与恢复另行计费。
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return Collections.emptySet(); }
    @Override public Set<String> resourceSourceFields() { return ROOTS; }
    @Override public Set<String> resourceKeys() { return KEYS; }
    @Override public String validate(SemanticValue value) { return "衰变资源没有配置writer"; }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return value; }
    // 包括NaN原位和坏typed源均保留；不能以资源校验失败让共同捕获删掉已付资产。
    @Override public String resourceProblem(SemanticValue resources) { return ""; }
    public static SemanticValue resources(SemanticValue balance, SemanticValue fifo) {
        return SemanticValue.properties(SemanticValue.property(BALANCE, balance), SemanticValue.property(FIFO, fifo));
    }
}
