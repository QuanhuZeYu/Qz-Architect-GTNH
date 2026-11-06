package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialState;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** Distributor只表达玩家六面配额；输送游标与计数仅留原raw，Buffer与真实库存归原owner。 */
public final class GregTechDistributorProfile implements GregTechMetaProfiles.Profile {
    public static final String ID="gregtech:item_distributor";
    private static final Set<String> SOURCE=fields("mItemsPerSide","mCurrentSide","mCurrentSideItemCount");
    public static final GregTechDistributorProfile INSTANCE=new GregTechDistributorProfile();
    @Override public Set<String> sourceFields(){return SOURCE;}
    // 配额规范化及六面变换沿Core 8P，无额外固定预留；运行两根只认领、不解析。
    @Override public long maximumInterpretationBytes(){return 0;}
    @Override public SemanticValue normalizeValue(SemanticValue value){
        // 只迁移原三键形状；运行值的类型/内容不再影响配置，坏配额仍交validate报gap。
        return only(value,"quotas","current_face","current_count")
            ?SemanticValue.properties(SemanticValue.property("quotas",SemanticFields.get(value,"quotas"))):value;
    }
    @Override public String validate(SemanticValue value){
        if(!only(value,"quotas"))return "Distributor正式配置只含六面quotas";
        SemanticValue quotas=SemanticFields.get(value,"quotas");
        if(quotas==null||quotas.type!=SemanticValue.Type.PROPERTIES||!quotas.propertyValues().keySet().equals(new LinkedHashSet<>(GregTechMetaState.SIDES)))return "Distributor配额必须包含六个命名世界面";
        for(String face:GregTechMetaState.SIDES)if(!number(SemanticFields.get(quotas,face),SemanticValue.Type.INT,127))return "Distributor配额不是0..127 INT："+face;
        return "";
    }
    @Override public SemanticValue transform(SemanticValue value,SpatialTransform transform){
        value=normalizeValue(value);if(!validate(value).isEmpty())return null;SemanticValue source=SemanticFields.get(value,"quotas"),quotas=SemanticValue.properties();
        for(String face:GregTechMetaState.SIDES){String target=SpatialState.direction(face,transform);if(target==null)return null;quotas=SemanticFields.with(quotas,target,SemanticFields.get(source,face));}
        return SemanticFields.with(value,"quotas",quotas);
    }
    @Override public String sourceProblem(SemanticValue source){
        if(source==null)return "";if(source.type!=SemanticValue.Type.PROPERTIES)return "Distributor来源不是compound";
        SemanticValue quotas=SemanticFields.get(source,"mItemsPerSide");
        if(quotas!=null){if(quotas.type!=SemanticValue.Type.BYTES)return "Distributor原配额不是BYTE_ARRAY";byte[] bytes=quotas.bytes();
            if(bytes.length!=6)return "Distributor原配额数组必须恰好六项";for(byte amount:bytes)if(amount<0)return "Distributor原配额含负BYTE";
        }
        // 配额缺席沿原load的六0默认；mCurrentSide及mCurrentSideItemCount只保raw，不读其值。
        return "";
    }
    private static boolean number(SemanticValue value,SemanticValue.Type type,int maximum){return value!=null&&value.type==type&&value.bits()>=0&&value.bits()<=maximum;}
    private static boolean only(SemanticValue value,String...keys){return value!=null&&value.type==SemanticValue.Type.PROPERTIES&&value.propertyValues().keySet().equals(fields(keys));}
    private static Set<String> fields(String...keys){return Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(keys)));}
}
