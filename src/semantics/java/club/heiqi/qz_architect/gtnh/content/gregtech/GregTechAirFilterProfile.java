package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 空气过滤玩家配置；size零值仅为原生首次tick前的最大范围别名。 */
public final class GregTechAirFilterProfile implements GregTechInvariantProfile {
    public static final String ID = "gregtech:air_filter";
    public static final GregTechAirFilterProfile INSTANCE = new GregTechAirFilterProfile();
    private static final Set<String> SOURCE = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("mode", "size")));
    private GregTechAirFilterProfile() {}
    @Override public Set<String> sourceFields() { return SOURCE; }
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public String validate(SemanticValue value) { return validate(value, 7); }
    public String validate(SemanticValue value, int maximum) {
        if (value == null || value.type != SemanticValue.Type.PROPERTIES || value.propertyValues().size() != 2) return "空气过滤需要mode与size配置";
        SemanticValue mode = SemanticFields.get(value, "mode"), size = SemanticFields.get(value, "size");
        if (mode == null || mode.type != SemanticValue.Type.INT || mode.bits() < 0 || mode.bits() > 1) return "空气过滤mode须为0或1";
        return size != null && size.type == SemanticValue.Type.INT && size.bits() >= 1 && size.bits() <= maximum && size.bits() % 2 == 1
            ? "" : "空气过滤size须为本型号正常奇数范围";
    }
    @Override public String validate(SemanticValue value, SemanticValue state) {
        String machine = SemanticFields.text(state, "machine"); int maximum;
        if ("multimachine.airfilter.01".equals(machine)) maximum = 3;
        else if ("multimachine.airfilter.02".equals(machine)) maximum = 5;
        else if ("multimachine.airfilter.03".equals(machine)) maximum = 7;
        else return "空气过滤配置不属于固定三型号";
        return validate(value, maximum);
    }
    public static SemanticValue values(int mode, int size) {
        return SemanticValue.properties(SemanticValue.property("mode", SemanticValue.intValue(mode)), SemanticValue.property("size", SemanticValue.intValue(size)));
    }
}
