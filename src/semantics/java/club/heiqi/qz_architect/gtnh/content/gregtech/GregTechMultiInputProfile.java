package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.ContentRegistry;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 四槽来源布局只声明位置权威；资源和价格始终由共同fluids负责。 */
public final class GregTechMultiInputProfile implements GregTechInvariantProfile {
    public static final String ID="gregtech:multi_input_layout";
    private static final java.util.List<String> SOURCE_ROOTS=Collections.unmodifiableList(Arrays.asList("mFluid0","mFluid1","mFluid2","mFluid3"));
    private static final Set<String> SOURCE=Collections.unmodifiableSet(new LinkedHashSet<>(SOURCE_ROOTS));
    // 原265逐槽持久根与父类首正量镜像均须在正常配置的原生 load 前保留。
    private static final Set<String> RESOURCE_SOURCE=resourceSources();
    private static Set<String> resourceSources(){
        Set<String> roots=new LinkedHashSet<>();roots.add("mFluid");roots.addAll(SOURCE_ROOTS);return Collections.unmodifiableSet(roots);
    }
    public static final GregTechMultiInputProfile INSTANCE=new GregTechMultiInputProfile();
    private GregTechMultiInputProfile() {}
    public static SemanticValue values(){return SemanticValue.properties(SemanticValue.property("slot_count",SemanticValue.intValue(4)));}
    @Override public long maximumInterpretationBytes(){return 0;}
    @Override public Set<String> sourceFields(){return SOURCE;}
    @Override public Set<String> resourceSourceFields(){return RESOURCE_SOURCE;}
    @Override public String validate(SemanticValue value){return values().equals(value)?"":"MultiInput布局必须明确slot_count INT4";}
    /** 固定snapshot中同一布局声明有效才解释旧编号根，不能按机器命名前缀猜。 */
    public static boolean active(SemanticValue state,ContentRegistry<GregTechMetaProfiles.Profile> snapshot){
        GregTechMetaProfiles.Profile profile=snapshot.find(ID);SemanticValue value=GregTechMetaProfiles.values(state,ID);
        return profile!=null&&INSTANCE.validate(value).isEmpty()&&profile.validate(value).isEmpty()&&profile.sourceFields().equals(SOURCE)
            &&profile.resourceKeys().isEmpty();
    }
    public static String slot(int index){return "input_"+index;}
    public static int index(String slot){for(int i=0;i<SOURCE_ROOTS.size();i++)if(slot(i).equals(slot))return i;return -1;}
    /** 只接受声明的逐槽原根；父mFluid镜像与管道根由各自所属合同解释。 */
    public static String sourceRoot(int index){return SOURCE_ROOTS.get(index);}
    public static int sourceIndex(String root){return SOURCE_ROOTS.indexOf(root);}
}
