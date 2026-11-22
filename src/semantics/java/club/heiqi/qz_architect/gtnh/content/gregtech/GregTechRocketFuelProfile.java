package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 已付燃料时长与历史发电速率的完整资源证据；普通两槽库存归原 owner。 */
public final class GregTechRocketFuelProfile implements ResourceOnlyProfile {
    public static final String ID = "gregtech:rocket_fuel_resources", FUEL = "rocket_fuel";
    public static final String TICKS = "freeFuelTicks", RATE = "euProduction";
    public static final GregTechRocketFuelProfile INSTANCE = new GregTechRocketFuelProfile();
    private static final Set<String> ROOTS = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(TICKS, RATE)));
    private GregTechRocketFuelProfile() {}
    @Override public Set<String> sourceFields() { return Collections.emptySet(); }
    @Override public Set<String> resourceSourceFields() { return ROOTS; }
    @Override public Set<String> resourceKeys() { return Collections.singleton(FUEL); }
    @Override public String validate(SemanticValue value) { return "火箭燃料资源没有可写的配置 profile"; }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return value; }
    // 原生 load 接受任意 signed int；非零及坏类型均保完整证据，由固定 Binding 报当前恢复域缺口。
    // 返回资源错误会使共同捕获丢弃 resources，因此资源保存与恢复资格分开。
    @Override public String resourceProblem(SemanticValue resources) { return ""; }
    public static SemanticValue resources(SemanticValue fuel) {
        return SemanticValue.properties(SemanticValue.property(FUEL, fuel));
    }
}
