package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 玩家选择的命名工作模式；原生整数、配方表与缓存生命周期归所属宿主Binding。 */
public final class GregTechMachineModeProfile implements GregTechInvariantProfile {
    public static final String ID = "gregtech:machine_mode";
    public static final String ORE_WASHING = "ore_washing", SIMPLE_WASHING = "simple_washing", CHEMICAL_BATH = "chemical_bath";
    public static final String PACKAGER = "packager", UNPACKAGER = "unpackager";
    public static final String ELECTROMAGNETIC_SEPARATOR = "electromagnetic_separator", POLARIZER = "polarizer";
    public static final String DISTILLATION = "distillation", DISTILLERY = "distillery";
    public static final String BENDER = "bender", FORMING_PRESS = "forming_press";
    public static final String VACUUM_FURNACE = "vacuum_furnace", CHEMICAL_DEHYDRATOR = "chemical_dehydrator";
    public static final String MASS_FABRICATING = "mass_fabricating", RECYCLING = "recycling";
    public static final String ARC = "arc", PLASMA = "plasma";
    public static final String FURNACE = "furnace", BLASTING = "blasting", SMOKING = "smoking";
    public static final GregTechMachineModeProfile INSTANCE = new GregTechMachineModeProfile();
    private static final Set<String> FIELDS = Collections.singleton("mode");
    private static final Set<String> SOURCE = Collections.unmodifiableSet(new LinkedHashSet<>(
        Arrays.asList("machineMode", "mMode", "packageMode", "polarizerMode", "mFormingMode", "mPackageMode", "mDehydratorMode", "mChemicalMode", "mPlasmaMode")));
    private GregTechMachineModeProfile() {}
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return SOURCE; }
    @Override public String validate(SemanticValue value) {
        if (value == null || value.type != SemanticValue.Type.PROPERTIES || !value.propertyValues().keySet().equals(FIELDS))
            return "GT工作模式配置只含mode";
        String mode = SemanticFields.text(value, "mode");
        return ORE_WASHING.equals(mode) || SIMPLE_WASHING.equals(mode) || CHEMICAL_BATH.equals(mode) || PACKAGER.equals(mode) || UNPACKAGER.equals(mode)
            || ELECTROMAGNETIC_SEPARATOR.equals(mode) || POLARIZER.equals(mode) || DISTILLATION.equals(mode) || DISTILLERY.equals(mode)
            || BENDER.equals(mode) || FORMING_PRESS.equals(mode) || VACUUM_FURNACE.equals(mode) || CHEMICAL_DEHYDRATOR.equals(mode)
            || MASS_FABRICATING.equals(mode) || RECYCLING.equals(mode)
            || FURNACE.equals(mode) || BLASTING.equals(mode) || SMOKING.equals(mode)
            || ARC.equals(mode) || PLASMA.equals(mode)
            ? "" : "GT工作模式须使用已声明的模式名";
    }
    public static SemanticValue value(String mode) {
        return SemanticValue.properties(SemanticValue.property("mode", SemanticValue.text(mode)));
    }
}
