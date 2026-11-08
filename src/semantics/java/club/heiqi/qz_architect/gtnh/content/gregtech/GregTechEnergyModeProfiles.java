package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Collections;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 能源模式只拥有所属用户选择；普通Transformer为空资格，工作开关、朝向和EU余额仍沿原owner。 */
public final class GregTechEnergyModeProfiles {
    public static final String WET_ID="gregtech:wet_transformer", BUFFER_ID="gtplusplus:energy_buffer";
    public static final String TRANSFORMER_ID="gregtech:transformer";
    public enum Kind { WET, GTPLUS, TRANSFORMER, HI_AMP }
    public static final GregTechMetaProfiles.Profile WET=new Fixed(Kind.WET), BUFFER=new Fixed(Kind.GTPLUS), TRANSFORMER=new Fixed(Kind.TRANSFORMER);
    private GregTechEnergyModeProfiles() {}
    public static String id(Kind kind){return kind==Kind.HI_AMP?GregTechHiAmpProfile.ID:kind==Kind.TRANSFORMER?TRANSFORMER_ID:kind==Kind.WET?WET_ID:BUFFER_ID;}
    // 空marker没有原生根；调用者须先分支，禁止把null传入NBT。
    public static String sourceField(Kind kind){return kind==Kind.TRANSFORMER?null:kind==Kind.WET||kind==Kind.HI_AMP?"mHalfMode":"aCurrentOutputAmperage";}
    public static String valueField(Kind kind){return kind==Kind.TRANSFORMER?null:kind==Kind.WET||kind==Kind.HI_AMP?"half_mode":"output_amps";}
    public static int transformerTier(int id){return id>=20&&id<=28?id-20:id>=11220&&id<=11224?id-11211:-1;}
    public static String transformerMachine(int tier){return tier<0||tier>13?null:"transformer.tier."+(tier<10?"0":"")+tier;}
    public static int transformerId(String machine){for(int tier=0;tier<14;tier++)if(transformerMachine(tier).equals(machine))return tier<9?20+tier:11211+tier;return -1;}
    public static int transformerMetadata(int tier){return tier==0?0:tier<=4?1:tier<=8?2:3;}
    private static final class Fixed implements GregTechMetaProfiles.Profile {
        private final Kind kind;
        Fixed(Kind kind){this.kind=kind;}
        @Override public Set<String> sourceFields(){return kind==Kind.TRANSFORMER?Collections.emptySet():Collections.singleton(sourceField(kind));}
        // 单根校验与复用输出随实际正文线性，沿Core 8P，不追加全族最大payload工作区。
        @Override public long maximumInterpretationBytes(){return 0;}
        @Override public String validate(SemanticValue values){
            if(kind==Kind.TRANSFORMER)return values!=null&&values.type==SemanticValue.Type.PROPERTIES&&values.propertyValues().isEmpty()?"":"普通Transformer资格marker须为空compound";
            if(values==null||values.type!=SemanticValue.Type.PROPERTIES||!values.propertyValues().keySet().equals(Collections.singleton(valueField(kind))))return "能源模式需要所属单字段配置";
            SemanticValue value=SemanticFields.get(values,valueField(kind));
            if(kind==Kind.WET)return value!=null&&value.type==SemanticValue.Type.BOOLEAN?"":"Wet半模式必须为BOOLEAN";
            return value!=null&&value.type==SemanticValue.Type.INT&&value.bits()>=-128&&value.bits()<=127?"":"GT++输出安培必须为signed BYTE全域对应INT";
        }
        @Override public String validate(SemanticValue values,SemanticValue state){
            String invalid=validate(values);if(!invalid.isEmpty()||kind!=Kind.TRANSFORMER)return invalid;
            if(transformerId(SemanticFields.text(state,"machine"))<0)return "普通Transformer marker只属于十四个固定成品";
            SemanticValue inventory=SemanticFields.get(state,"inventory"),items=SemanticFields.get(inventory,"items");
            if(inventory!=null&&(inventory.type!=SemanticValue.Type.PROPERTIES||SemanticFields.integer(inventory,"slots",-1)!=0
                ||items==null||items.type!=SemanticValue.Type.LIST||!items.list().isEmpty()))return "普通Transformer只能承担零槽空库存";
            SemanticValue resources=SemanticFields.get(state,"resources");if(resources==null)return "";
            if(resources.type!=SemanticValue.Type.PROPERTIES)return "普通Transformer资源须为compound";
            SemanticValue steam=SemanticFields.get(resources,"stored_steam"),fluids=SemanticFields.get(resources,"fluids");
            if(steam!=null&&(steam.type!=SemanticValue.Type.LONG||steam.bits()!=0))return "普通Transformer不承担蒸汽资源";
            return fluids==null||fluids.type==SemanticValue.Type.PROPERTIES&&fluids.propertyValues().isEmpty()?"":"普通Transformer不承担流体身份";
        }
        @Override public SemanticValue transform(SemanticValue value,SpatialTransform transform){return validate(value).isEmpty()?value:null;}
    }
}
