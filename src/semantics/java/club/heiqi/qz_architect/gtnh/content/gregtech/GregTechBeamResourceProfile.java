package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 原始typed已收束流、粒子缓存及已消费配方进度；非空资产没有克隆writer。 */
public final class GregTechBeamResourceProfile implements ResourceOnlyProfile {
    public static final String ID="gregtech:beam_resources",KEY="beam_particles";
    public static final GregTechBeamResourceProfile INSTANCE=new GregTechBeamResourceProfile();
    public static final Set<String> ROOTS=Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("energy","rate","particleId","focus","iniParticleEnergy","iniParticleRate","iniParticleId","iniParticleFocus","boostActive","accelerationCycleCounter","bufferMapInitialized","currentRecipeCurrentAmountA","currentRecipeCurrentAmountB","currentRecipeMaxAmountA","currentRecipeMaxAmountB","currentRecipeParticleIDA","currentRecipeParticleIDB","storedParticleID","storedBeamEnergy","cumulativeBeamRate","storedBeamFocus","mMaxProgresstime","mProgresstime","mActive","mOutputItemsLength","mOutputFluidsLength")));
    private GregTechBeamResourceProfile() {}
    @Override public Set<String> sourceFields() { return Collections.emptySet(); }
    @Override public Set<String> resourceSourceFields() { return ROOTS; }
    @Override public Set<String> resourceKeys() { return Collections.singleton(KEY); }
    @Override public String validate(SemanticValue value) { return "束流资源没有配置writer"; }
    @Override public SemanticValue transform(SemanticValue value,SpatialTransform transform) { return value; }
    @Override public String resourceProblem(SemanticValue resources) { return ""; }
    public static SemanticValue resources(SemanticValue raw) { return SemanticValue.properties(SemanticValue.property(KEY,raw)); }
}
