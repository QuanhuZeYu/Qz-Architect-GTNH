package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Collections;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 两个本地能源模式各自只拥有一根用户选择，工作开关、朝向和EU余额仍沿原owner。 */
public final class GregTechEnergyModeProfiles {
    public static final String WET_ID="gregtech:wet_transformer", BUFFER_ID="gtplusplus:energy_buffer";
    public enum Kind { WET, GTPLUS }
    public static final GregTechMetaProfiles.Profile WET=new Fixed(Kind.WET), BUFFER=new Fixed(Kind.GTPLUS);
    private GregTechEnergyModeProfiles() {}
    public static String id(Kind kind){return kind==Kind.WET?WET_ID:BUFFER_ID;}
    public static String sourceField(Kind kind){return kind==Kind.WET?"mHalfMode":"aCurrentOutputAmperage";}
    public static String valueField(Kind kind){return kind==Kind.WET?"half_mode":"output_amps";}
    private static final class Fixed implements GregTechMetaProfiles.Profile {
        private final Kind kind;
        Fixed(Kind kind){this.kind=kind;}
        @Override public Set<String> sourceFields(){return Collections.singleton(sourceField(kind));}
        // 单根校验与复用输出随实际正文线性，沿Core 8P，不追加全族最大payload工作区。
        @Override public long maximumInterpretationBytes(){return 0;}
        @Override public String validate(SemanticValue values){
            if(values==null||values.type!=SemanticValue.Type.PROPERTIES||!values.propertyValues().keySet().equals(Collections.singleton(valueField(kind))))return "能源模式需要所属单字段配置";
            SemanticValue value=SemanticFields.get(values,valueField(kind));
            if(kind==Kind.WET)return value!=null&&value.type==SemanticValue.Type.BOOLEAN?"":"Wet半模式必须为BOOLEAN";
            return value!=null&&value.type==SemanticValue.Type.INT&&value.bits()>=-128&&value.bits()<=127?"":"GT++输出安培必须为signed BYTE全域对应INT";
        }
        @Override public SemanticValue transform(SemanticValue value,SpatialTransform transform){return validate(value).isEmpty()?value:null;}
        @Override public String sourceProblem(SemanticValue source){
            if(source==null)return "";if(source.type!=SemanticValue.Type.PROPERTIES)return "能源模式来源不是compound";
            SemanticValue value=SemanticFields.get(source,sourceField(kind));
            if(value!=null&&value.type!=SemanticValue.Type.BYTE)return "能源模式原字段必须保持BYTE类型："+sourceField(kind);
            if(kind==Kind.GTPLUS&&SemanticFields.get(source,"aStoredEU")!=null)
                return "GT++旧aStoredEU资源别名尚未正规化，保留原来源，不能作为模式免费回放";
            // Wet原getBoolean以非零为true；GT++缺席原fresh默认4，signed负/零也是合法持久模式。
            return "";
        }
    }
}
