package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialState;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** Distributor六个世界面配额与原持久进度；共同Buffer配置及真实库存由原owner负责。 */
public final class GregTechDistributorProfile implements GregTechMetaProfiles.Profile {
    public static final String ID="gregtech:item_distributor";
    private static final Set<String> SOURCE=fields("mItemsPerSide","mCurrentSide","mCurrentSideItemCount");
    public static final GregTechDistributorProfile INSTANCE=new GregTechDistributorProfile();
    @Override public Set<String> sourceFields(){return SOURCE;}
    // 三根校验及六面变换只产生随正文线性的局部值，沿Core 8P而无额外固定预留。
    @Override public long maximumInterpretationBytes(){return 0;}
    @Override public String validate(SemanticValue value){
        if(!only(value,"quotas","current_face","current_count"))return "Distributor需要六面配额与完整持久进度";
        SemanticValue quotas=SemanticFields.get(value,"quotas");
        if(quotas==null||quotas.type!=SemanticValue.Type.PROPERTIES||!quotas.propertyValues().keySet().equals(new LinkedHashSet<>(GregTechMetaState.SIDES)))return "Distributor配额必须包含六个命名世界面";
        for(String face:GregTechMetaState.SIDES)if(!number(SemanticFields.get(quotas,face),SemanticValue.Type.INT,127))return "Distributor配额不是0..127 INT："+face;
        String current=SemanticFields.text(value,"current_face");
        if(!GregTechMetaState.SIDES.contains(current))return "Distributor当前面必须为六个命名世界面";
        if(!number(SemanticFields.get(value,"current_count"),SemanticValue.Type.INT,127))return "Distributor当前面已发件数不是0..127 INT";
        // 改小或清零quota不重置原进度；count>quota是合法持久暂态，不静态clamp或当缓存丢掉。
        return "";
    }
    @Override public SemanticValue transform(SemanticValue value,SpatialTransform transform){
        if(!validate(value).isEmpty())return null;SemanticValue source=SemanticFields.get(value,"quotas"),quotas=SemanticValue.properties();
        for(String face:GregTechMetaState.SIDES){String target=SpatialState.direction(face,transform);if(target==null)return null;quotas=SemanticFields.with(quotas,target,SemanticFields.get(source,face));}
        String current=SpatialState.direction(SemanticFields.text(value,"current_face"),transform);if(current==null)return null;
        // 已发件数跟随本面；后续仍按原ordinal序列扫描，不把镜像宣称为未来公平顺序的逆转。
        return SemanticFields.with(SemanticFields.with(value,"quotas",quotas),"current_face",SemanticValue.text(current));
    }
    @Override public String sourceProblem(SemanticValue source){
        if(source==null)return "";if(source.type!=SemanticValue.Type.PROPERTIES)return "Distributor来源不是compound";
        SemanticValue quotas=SemanticFields.get(source,"mItemsPerSide");
        if(quotas!=null){if(quotas.type!=SemanticValue.Type.BYTES)return "Distributor原配额不是BYTE_ARRAY";byte[] bytes=quotas.bytes();
            if(bytes.length!=6)return "Distributor原配额数组必须恰好六项";for(byte amount:bytes)if(amount<0)return "Distributor原配额含负BYTE";
        }
        SemanticValue face=SemanticFields.get(source,"mCurrentSide"),count=SemanticFields.get(source,"mCurrentSideItemCount");
        if(face!=null&&!number(face,SemanticValue.Type.BYTE,5))return "Distributor原当前面必须为0..5 BYTE";
        if(count!=null&&!number(count,SemanticValue.Type.BYTE,127))return "Distributor原已发件数必须为0..127 BYTE";
        // 缺席仅沿原load的六0/DOWN/0默认；Host捕获显式表达完整值，错类型绝不getByte截断。
        return "";
    }
    private static boolean number(SemanticValue value,SemanticValue.Type type,int maximum){return value!=null&&value.type==type&&value.bits()>=0&&value.bits()<=maximum;}
    private static boolean only(SemanticValue value,String...keys){return value!=null&&value.type==SemanticValue.Type.PROPERTIES&&value.propertyValues().keySet().equals(fields(keys));}
    private static Set<String> fields(String...keys){return Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(keys)));}
}
