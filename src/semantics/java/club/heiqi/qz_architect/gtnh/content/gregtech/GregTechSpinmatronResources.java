package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Collections;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 独立八槽实物转子库存，普通两槽继续由既有Inventory持有。 */
public final class GregTechSpinmatronResources implements ResourceOnlyProfile {
    public static final String ID = "gregtech:spinmatron_rotors", ROTORS = "spinmatron_rotors";
    public static final GregTechSpinmatronResources INSTANCE = new GregTechSpinmatronResources();
    private GregTechSpinmatronResources() {}
    @Override public Set<String> sourceFields() { return Collections.emptySet(); }
    @Override public Set<String> resourceSourceFields() { return Collections.singleton("inventory"); }
    @Override public Set<String> resourceKeys() { return Collections.singleton(ROTORS); }
    @Override public String validate(SemanticValue value) { return "Spinmatron转子资源没有配置writer"; }
    @Override public SemanticValue transform(SemanticValue value, SpatialTransform transform) { return value; }
    @Override public String resourceProblem(SemanticValue resources) { return ""; }
    public static SemanticValue resources(SemanticValue rotors) { return SemanticValue.properties(SemanticValue.property(ROTORS, rotors)); }
}
