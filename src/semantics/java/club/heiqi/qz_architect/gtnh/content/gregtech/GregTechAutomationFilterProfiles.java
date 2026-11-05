package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 自动化筛选器只声明用户配置；phantom模板不产生实物材料，真实库存仍由共同库存负责。 */
public final class GregTechAutomationFilterProfiles {
    public static final String FILTER_ID="gregtech:automation_filter", TYPE_ID="gregtech:automation_type_filter";
    public static final String[][] BUFFER_FLAGS={{"emit_energy","bOutput"},{"emit_redstone","bRedstoneIfFull"},
        {"invert_redstone","bInvert"},{"sort","bSortStacks"},{"stocking","bStockingMode"}};
    public static final GregTechMetaProfiles.Profile FILTER=new Fixed(false), TYPE=new Fixed(true);
    public static final int MAX_TEMPLATE_BYTES=65536;
    private GregTechAutomationFilterProfiles() {}
    public static String itemProblem(SemanticValue item) {
        if(item==null||item.type!=SemanticValue.Type.PROPERTIES)return "筛选模板物品不是compound";
        if(item.propertyValues().isEmpty())return "";
        if(!(only(item,"identity","damage","count")||only(item,"identity","damage","count","data")))return "筛选模板需要完整普通物品键与原数量编码";
        String name=SemanticFields.text(item,"identity");SemanticValue damage=SemanticFields.get(item,"damage"),count=SemanticFields.get(item,"count"),data=SemanticFields.get(item,"data");
        if(name==null||!name.contains(":")||name.length()>4096||damage==null||damage.type!=SemanticValue.Type.INT||damage.bits()<0)
            return "筛选模板命名身份或损伤值无效";
        if(count==null||count.type!=SemanticValue.Type.INT||count.bits()<0||count.bits()>Integer.MAX_VALUE)return "筛选模板数量必须为原生0..INT_MAX";
        if(data!=null&&(data.type!=SemanticValue.Type.BYTES||data.bytes().length>MAX_TEMPLATE_BYTES))return "筛选模板完整data无效或超预算";
        return "";
    }
    private static boolean only(SemanticValue value,String...keys){return value!=null&&value.type==SemanticValue.Type.PROPERTIES&&value.propertyValues().keySet().equals(new LinkedHashSet<>(Arrays.asList(keys)));}
    private static final class Fixed implements GregTechMetaProfiles.Profile {
        private final boolean type;
        private final Set<String> source;
        Fixed(boolean type){this.type=type;Set<String> fields=new LinkedHashSet<>();for(String[] flag:BUFFER_FLAGS)fields.add(flag[1]);
            fields.add("mTargetStackSize");fields.add("bInvertFilter");fields.add(type?"bNBTAllowed":"bIgnoreNBT");if(type)fields.add("mPrefix");source=Collections.unmodifiableSet(fields);}
        @Override public Set<String> sourceFields(){return source;}
        @Override public long maximumInterpretationBytes(){return type?8192:4L*9*(MAX_TEMPLATE_BYTES+8192);}
        @Override public String validate(SemanticValue value){
            if(!only(value,"emit_energy","emit_redstone","invert_redstone","sort","stocking","target_stack_size","invert",type?"allow_nbt":"ignore_nbt",type?"prefix":"templates"))return "筛选器需要完整所属配置";
            for(String key:new String[]{"emit_energy","emit_redstone","invert_redstone","sort","stocking","invert",type?"allow_nbt":"ignore_nbt"}){
                SemanticValue flag=SemanticFields.get(value,key);if(flag==null||flag.type!=SemanticValue.Type.BOOLEAN)return "筛选器开关不是BOOLEAN："+key;}
            SemanticValue target=SemanticFields.get(value,"target_stack_size");if(target==null||target.type!=SemanticValue.Type.INT||target.bits()<0||target.bits()>64)return "筛选器目标堆叠量必须为0..64 INT";
            if(type){String prefix=SemanticFields.text(value,"prefix");return prefix!=null&&prefix.matches("[A-Za-z_][A-Za-z0-9_]*")&&prefix.length()<=256?"":"类型筛选器需要稳定prefix命名TEXT";}
            SemanticValue templates=SemanticFields.get(value,"templates");if(templates==null||templates.type!=SemanticValue.Type.LIST||templates.list().size()!=9)return "物品筛选器需要完整九个原模板索引";
            int index=9;for(SemanticValue entry:templates.list()){
                if(!only(entry,"slot","item"))return "筛选模板字段不完整";SemanticValue slot=SemanticFields.get(entry,"slot");
                if(slot==null||slot.type!=SemanticValue.Type.INT||slot.bits()!=index++)return "筛选模板必须保持原9..17索引且不重复";
                String problem=itemProblem(SemanticFields.get(entry,"item"));if(!problem.isEmpty())return problem;}
            return "";
        }
        @Override public SemanticValue transform(SemanticValue values,SpatialTransform transform){return validate(values).isEmpty()?values:null;}
        @Override public String sourceProblem(SemanticValue value){
            if(value==null)return "";if(value.type!=SemanticValue.Type.PROPERTIES)return "筛选器来源不是compound";
            for(String key:source){SemanticValue field=SemanticFields.get(value,key);if(field==null)continue;
                if(key.equals("mTargetStackSize")){if(field.type!=SemanticValue.Type.INT||field.bits()<0||field.bits()>64)return "筛选器原目标堆叠量不是0..64 INT";}
                else if(key.equals("mPrefix")){if(field.type!=SemanticValue.Type.TEXT||field.text().isEmpty())return "类型筛选器原prefix不是非空TEXT";}
                else if(field.type!=SemanticValue.Type.BYTE||field.bits()<0||field.bits()>1)return "筛选器原开关不是0/1 BYTE："+key;
            }
            return "";
        }
    }
}
