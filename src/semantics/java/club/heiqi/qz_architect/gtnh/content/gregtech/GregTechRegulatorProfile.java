package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** Regulator每个目标槽及模板数量均为配置；模板不是物品材料，电池19仍是普通真实库存。 */
public final class GregTechRegulatorProfile implements GregTechMetaProfiles.Profile {
    public static final String ID="gregtech:item_regulator";
    private static final Set<String> SOURCE;
    static {Set<String> fields=new LinkedHashSet<>();for(int index=1;index<=9;index++)fields.add("mTargetSlot"+index);SOURCE=Collections.unmodifiableSet(fields);}
    public static final GregTechRegulatorProfile INSTANCE=new GregTechRegulatorProfile();
    @Override public Set<String> sourceFields(){return SOURCE;}
    // 模板校验/复用与字节副本随正文线性，沿Core 8P，不追加全registry最大payload预留。
    @Override public long maximumInterpretationBytes(){return 0;}
    @Override public String validate(SemanticValue value){
        if(!only(value,"templates"))return "Regulator需要完整九条目标与模板配置";
        SemanticValue templates=SemanticFields.get(value,"templates");
        if(templates==null||templates.type!=SemanticValue.Type.LIST||templates.list().size()!=9)return "Regulator需要保持原九个模板索引";
        int index=9;
        for(SemanticValue entry:templates.list()){
            if(!only(entry,"slot","target_slot","item"))return "Regulator条目需要原模板索引、signed目标槽与完整物品";
            SemanticValue slot=SemanticFields.get(entry,"slot"),target=SemanticFields.get(entry,"target_slot");
            if(slot==null||slot.type!=SemanticValue.Type.INT||slot.bits()!=index++)return "Regulator模板必须保持原9..17顺序且不重复";
            if(target==null||target.type!=SemanticValue.Type.INT||target.bits()<Integer.MIN_VALUE||target.bits()>Integer.MAX_VALUE)return "Regulator目标槽必须为完整signed INT";
            String problem=GregTechAutomationFilterProfiles.itemProblem(SemanticFields.get(entry,"item"));if(!problem.isEmpty())return problem;
        }
        // target_slot描述邻库存索引而非世界面；负值也能原生持久回证，不按GUI0..99夹取。
        return "";
    }
    @Override public SemanticValue transform(SemanticValue value,SpatialTransform transform){return validate(value).isEmpty()?value:null;}
    @Override public String sourceProblem(SemanticValue source){
        if(source==null)return "";if(source.type!=SemanticValue.Type.PROPERTIES)return "Regulator来源不是compound";
        for(String key:SOURCE){SemanticValue value=SemanticFields.get(source,key);if(value!=null&&value.type!=SemanticValue.Type.INT)return "Regulator原目标不是独立signed INT："+key;}
        // 原load缺键默认为0；不认领虚构mTargetSlots数组或整Inventory，未知来源仍由共同边界保真反馈。
        return "";
    }
    private static boolean only(SemanticValue value,String...keys){return value!=null&&value.type==SemanticValue.Type.PROPERTIES&&value.propertyValues().keySet().equals(new LinkedHashSet<>(Arrays.asList(keys)));}
}
