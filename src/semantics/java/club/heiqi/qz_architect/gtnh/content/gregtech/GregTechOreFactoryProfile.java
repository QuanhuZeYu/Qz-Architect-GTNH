package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 两代集成矿厂独立配置，原生根不占用共同machineMode所有权。 */
public final class GregTechOreFactoryProfile implements GregTechInvariantProfile {
    public static final String ID = "gregtech:ore_factory";
    public static final GregTechOreFactoryProfile INSTANCE = new GregTechOreFactoryProfile();
    private static final Set<String> ROOTS = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("ssMode", "ssStone", "mode", "doesVoidStone")));
    private GregTechOreFactoryProfile() {}
    @Override public Set<String> sourceFields() { return ROOTS; }
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public String validate(SemanticValue value) {
        if (value == null || value.type != SemanticValue.Type.PROPERTIES || !value.propertyValues().keySet().equals(new LinkedHashSet<>(Arrays.asList("mode", "void_stone")))) return "矿厂配置须仅含mode/void_stone";
        SemanticValue mode = SemanticFields.get(value, "mode"), stone = SemanticFields.get(value, "void_stone");
        if (mode == null || mode.type != SemanticValue.Type.INT || mode.bits() < 0 || mode.bits() > 6) return "矿厂模式须为INT0..6";
        return stone != null && stone.type == SemanticValue.Type.BOOLEAN ? "" : "矿厂石头开关须为BOOLEAN";
    }
    public static SemanticValue values(int mode, boolean stone) { return SemanticValue.properties(SemanticValue.property("mode", SemanticValue.intValue(mode)), SemanticValue.property("void_stone", SemanticValue.bool(stone))); }
}
