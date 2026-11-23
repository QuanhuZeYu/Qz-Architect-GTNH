package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 虫洞共享能量、待转移量与处理权益完整证据；没有资产克隆writer。 */
public final class GregTechWormholeResourceProfile implements ResourceOnlyProfile {
    public static final String ID="gregtech:wormhole_resources",KEY="wormhole_assets",LIVE_KEY="wormhole_live_assets";
    public static final GregTechWormholeResourceProfile INSTANCE=new GregTechWormholeResourceProfile();
    public static final Set<String> ROOTS=Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("mLink","liveLink","mActive","mProgresstime","mMaxProgresstime","mOutputItemsLength","mOutputFluidsLength")));
    private GregTechWormholeResourceProfile() {}
    @Override public Set<String> sourceFields() { return Collections.emptySet(); }
    @Override public Set<String> resourceSourceFields() { return ROOTS; }
    @Override public Set<String> resourceKeys() { return Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(KEY,LIVE_KEY))); }
    @Override public String validate(SemanticValue value) { return "虫洞资产不是配置"; }
    @Override public SemanticValue transform(SemanticValue value,SpatialTransform transform) { return value; }
    @Override public String resourceProblem(SemanticValue resources) { return ""; }
    public static SemanticValue resources(SemanticValue raw) { return SemanticValue.properties(SemanticValue.property(KEY,raw)); }
}
