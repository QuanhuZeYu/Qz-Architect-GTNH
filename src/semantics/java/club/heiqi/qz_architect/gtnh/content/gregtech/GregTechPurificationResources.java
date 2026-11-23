package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 已付净水周期权益只作typed资源证据，不转成配置或可复制的新机初值。 */
public final class GregTechPurificationResources implements ResourceOnlyProfile {
    public static final String ID = "gregtech:purification_resources", CYCLE = "purification_cycle";
    public static final GregTechPurificationResources INSTANCE = new GregTechPurificationResources();
    private static final Set<String> ROOTS = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(
        "currentRecipeChance", "effectiveParallel", "mInputFluidConsumed", "mCurrentpH", "mCurrentTemperature",
        "mCyclesCompleted", "mRuinedCycle", "mCycleState", "numSwapsPerformed", "timeUntilNextSwap",
        "controlSignal", "outputMultiplier", "insertedFluidMap", "insertedItems", "correctStartIndex")));
    private GregTechPurificationResources() {}
    @Override public Set<String> sourceFields() { return Collections.emptySet(); }
    @Override public Set<String> resourceSourceFields() { return ROOTS; }
    @Override public Set<String> resourceKeys() { return Collections.singleton(CYCLE); }
    @Override public String validate(SemanticValue value) { return "净水周期资源没有可写配置"; }
    @Override public SemanticValue transform(SemanticValue value, club.heiqi.qz_architect.core.space.SpatialTransform transform) { return value; }
    @Override public String resourceProblem(SemanticValue resources) { return ""; }
    public static SemanticValue resources(SemanticValue cycle) { return SemanticValue.properties(SemanticValue.property(CYCLE, cycle)); }
}
