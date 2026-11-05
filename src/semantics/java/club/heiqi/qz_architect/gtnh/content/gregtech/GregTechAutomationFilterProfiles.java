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
    public static final String FILTER_ID="gregtech:automation_filter", TYPE_ID="gregtech:automation_type_filter", RECIPE_ID="gregtech:automation_recipe_filter";
    public static final String[][] BUFFER_FLAGS={{"emit_energy","bOutput"},{"emit_redstone","bRedstoneIfFull"},
        {"invert_redstone","bInvert"},{"sort","bSortStacks"},{"stocking","bStockingMode"}};
    public static final int MAX_TEMPLATE_BYTES=65536, MAX_CACHE_BYTES=262144;
    public enum Kind { ITEM, TYPE, RECIPE }
    // Fixed构造读取BUFFER_FLAGS；依赖声明必须先于实例，避免首次类加载空指针。
    public static final GregTechMetaProfiles.Profile FILTER=new Fixed(Kind.ITEM), TYPE=new Fixed(Kind.TYPE), RECIPE=new Fixed(Kind.RECIPE);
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
    /** 催化剂名单只是原轮播缓存；它用vanilla BYTE Count，不能套Inventory的GT INT覆盖编码。 */
    private static String cacheProblem(SemanticValue cache){
        SemanticValue values=SemanticFields.get(cache,"values"),element=SemanticFields.get(cache,"element_type");
        if(!only(cache,"qz:nbt_kind","element_type","values")||!"list".equals(SemanticFields.text(cache,"qz:nbt_kind"))
            ||values==null||values.type!=SemanticValue.Type.LIST||element==null||element.type!=SemanticValue.Type.INT
            ||element.bits()!=10&&(element.bits()!=0||!values.list().isEmpty()))return "配方筛选器filteredMachines缓存不是compound列表";
        if(cache.memoryBytes()>MAX_CACHE_BYTES)return "配方筛选器filteredMachines缓存超过所属来源预算";
        for(SemanticValue stack:values.list()){
            SemanticValue item=SemanticFields.get(stack,"id"),damage=SemanticFields.get(stack,"Damage"),count=SemanticFields.get(stack,"Count");
            if(stack.type!=SemanticValue.Type.PROPERTIES||item==null||item.type!=SemanticValue.Type.SHORT||damage==null||damage.type!=SemanticValue.Type.SHORT
                ||count==null||count.type!=SemanticValue.Type.BYTE||count.bits()<0)return "配方筛选器轮播缓存需要正常vanilla物品根与非负BYTE Count";
        }
        return "";
    }
    private static boolean only(SemanticValue value,String...keys){return value!=null&&value.type==SemanticValue.Type.PROPERTIES&&value.propertyValues().keySet().equals(new LinkedHashSet<>(Arrays.asList(keys)));}
    private static final class Fixed implements GregTechMetaProfiles.Profile {
        private final Kind kind;
        private final Set<String> source;
        Fixed(Kind kind){this.kind=kind;Set<String> fields=new LinkedHashSet<>();for(String[] flag:BUFFER_FLAGS)fields.add(flag[1]);
            fields.add("mTargetStackSize");fields.add("bInvertFilter");fields.add(kind==Kind.ITEM?"bIgnoreNBT":"bNBTAllowed");
            if(kind==Kind.TYPE)fields.add("mPrefix");
            if(kind==Kind.RECIPE){fields.add("mRecipeMap");fields.add("filteredMachines");}
            source=Collections.unmodifiableSet(fields);
        }
        @Override public Set<String> sourceFields(){return source;}
        // 本地校验、复用输出与临时字节复制随记录线性，已由Core 8P覆盖；无独立额外工作区。
        @Override public long maximumInterpretationBytes() { return 0; }
        @Override public String validate(SemanticValue value){
            if(!only(value,"emit_energy","emit_redstone","invert_redstone","sort","stocking","target_stack_size","invert",kind==Kind.ITEM?"ignore_nbt":"allow_nbt",kind==Kind.ITEM?"templates":kind==Kind.TYPE?"prefix":"recipe_map"))return "筛选器需要完整所属配置";
            for(String key:new String[]{"emit_energy","emit_redstone","invert_redstone","sort","stocking","invert",kind==Kind.ITEM?"ignore_nbt":"allow_nbt"}){
                SemanticValue flag=SemanticFields.get(value,key);if(flag==null||flag.type!=SemanticValue.Type.BOOLEAN)return "筛选器开关不是BOOLEAN："+key;}
            SemanticValue target=SemanticFields.get(value,"target_stack_size");if(target==null||target.type!=SemanticValue.Type.INT||target.bits()<0||target.bits()>64)return "筛选器目标堆叠量必须为0..64 INT";
            if(kind==Kind.RECIPE){String map=SemanticFields.text(value,"recipe_map");return map!=null&&map.length()<=4096?"":"配方筛选器需要命名recipe_map TEXT，空文本表示未选择";}
            if(kind==Kind.TYPE){String prefix=SemanticFields.text(value,"prefix");return prefix!=null&&prefix.matches("[A-Za-z_][A-Za-z0-9_]*")&&prefix.length()<=256?"":"类型筛选器需要稳定prefix命名TEXT";}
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
                else if(key.equals("mRecipeMap")){if(field.type!=SemanticValue.Type.TEXT||field.text().length()>4096)return "配方筛选器原map不是预算内TEXT";}
                else if(key.equals("filteredMachines")){String problem=cacheProblem(field);if(!problem.isEmpty())return problem;}
                else if(field.type!=SemanticValue.Type.BYTE||field.bits()<0||field.bits()>1)return "筛选器原开关不是0/1 BYTE："+key;
            }
            return "";
        }
    }
}
