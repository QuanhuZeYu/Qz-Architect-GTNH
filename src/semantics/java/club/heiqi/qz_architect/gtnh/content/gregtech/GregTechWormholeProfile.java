package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Collections;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 超频开关与网络身份分责；共享能量从不作为可克隆配置。 */
public final class GregTechWormholeProfile implements GregTechInvariantProfile {
    public static final String ID="gregtech:wormhole_configuration";
    public static final GregTechWormholeProfile INSTANCE=new GregTechWormholeProfile();
    private GregTechWormholeProfile() {}
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return Collections.singleton("mAllowOverclocks"); }
    @Override public String validate(SemanticValue value) {
        if(value==null||value.type!=SemanticValue.Type.PROPERTIES||!value.propertyValues().keySet().equals(sourceFields())) return "虫洞配置需要完整超频开关";
        SemanticValue flag=SemanticFields.get(value,"mAllowOverclocks");
        return flag.type==SemanticValue.Type.BYTE&&(flag.bits()==0||flag.bits()==1)?"":"虫洞超频开关需要BYTE布尔";
    }
    @Override public String validate(SemanticValue value,SemanticValue state) { String p=validate(value); return p.isEmpty()&&!"multimachine.wormhole".equals(SemanticFields.text(state,"machine"))?"虫洞配置型号不符":p; }
    /** 网络身份是独立意图；频率不意味着拥有该频率的共享能量。 */
    public static final class Network implements GregTechInvariantProfile {
        public static final String ID="gregtech:wormhole_network";
        public static final Network INSTANCE=new Network();
        private Network() {}
        @Override public long maximumInterpretationBytes() { return 0; }
        @Override public Set<String> sourceFields() { return Collections.emptySet(); }
        @Override public String validate(SemanticValue value) {
            if(value==null||value.type!=SemanticValue.Type.PROPERTIES||value.propertyValues().size()!=2) return "虫洞网络需要linked与frequency";
            SemanticValue linked=SemanticFields.get(value,"linked"),frequency=SemanticFields.get(value,"frequency");
            if(linked==null||linked.type!=SemanticValue.Type.BYTE||(linked.bits()!=0&&linked.bits()!=1)||frequency==null||frequency.type!=SemanticValue.Type.LONG) return "虫洞网络身份类型不符";
            return linked.bits()==0&&frequency.bits()!=0?"未链接网络频率须为0":"";
        }
        @Override public String validate(SemanticValue value,SemanticValue state) { String p=validate(value); return p.isEmpty()&&!"multimachine.wormhole".equals(SemanticFields.text(state,"machine"))?"虫洞网络型号不符":p; }
    }
}
