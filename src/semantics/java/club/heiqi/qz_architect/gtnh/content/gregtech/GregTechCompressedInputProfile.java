package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 本机压缩输入/输出库共用已发布owner；按slot持有完整item/LONG，配置模板与合并视图不另计量。 */
public final class GregTechCompressedInputProfile implements GregTechMetaProfiles.Profile {
    public static final String ID="gregtech:compressed_input_bus",RESOURCE="compressed_items";
    public static final GregTechCompressedInputProfile INSTANCE=new GregTechCompressedInputProfile();
    private static final Set<String> SOURCE=Collections.unmodifiableSet(new java.util.LinkedHashSet<>(java.util.Arrays.asList("inv","stackLimitOverride")));
    private static final String NEGATIVE_LIMIT="本机压缩总线负stack_limit没有正常配置入口，保留原值与已知资源";
    private GregTechCompressedInputProfile() {}
    @Override public long maximumInterpretationBytes(){return 0;}
    @Override public Set<String> sourceFields(){return SOURCE;}
    @Override public Set<String> resourceKeys(){return Collections.singleton(RESOURCE);}
    @Override public Set<String> resourceSourceFields(){return Collections.singleton("inv");}
    @Override public boolean initialResource(String key, club.heiqi.qz_architect.core.construction.ConstructionConfig.InitialContents contents){return contents.inventory;}
    @Override public String validate(SemanticValue value){
        if(!configurationShape(value))return "本机压缩总线stack_limit必须为LONG";
        // 原新机默认stackCapacity；带NBT拆装/普通输出棒可得到0，跨tier输出棒可带更高正值。负值不是容量哨兵。
        return SemanticFields.get(value,"stack_limit").bits()<0?NEGATIVE_LIMIT:"";
    }
    @Override public SemanticValue transform(SemanticValue value,SpatialTransform transform){
        // 不可回放的负值仍按原类型保留，让解释给出配置缺口并继续报价已知资源。
        return configurationShape(value)?value:null;
    }
    private static boolean configurationShape(SemanticValue value){SemanticValue limit=SemanticFields.get(value,"stack_limit");return only(value,"stack_limit")&&limit!=null&&limit.type==SemanticValue.Type.LONG;}
    @Override public String sourceProblem(SemanticValue source){
        if(source==null)return "";if(source.type!=SemanticValue.Type.PROPERTIES)return "本机压缩总线来源不是compound";
        SemanticValue limit=SemanticFields.get(source,"stackLimitOverride"),inv=SemanticFields.get(source,"inv");
        if(limit!=null&&limit.type!=SemanticValue.Type.LONG)return "stackLimitOverride来源不是LONG";
        if(limit!=null&&limit.bits()<0)return NEGATIVE_LIMIT;
        if(inv==null)return ""; // 初装库存缺席时只校验配置；完整捕获仍由所属宿主核原inv。
        if(inv.type!=SemanticValue.Type.PROPERTIES||!inv.propertyValues().keySet().equals(Collections.singleton("inv")))return "压缩总线缺完整inv来源或含额外关系根";
        SemanticValue slots=SemanticFields.get(inv,"inv");
        if(slots!=null&&slots.type==SemanticValue.Type.PROPERTIES){
            // 原生NBT列表沿Host统一投影保留元素类型；正式资源slots仍独立使用LIST。
            SemanticValue values=SemanticFields.get(slots,"values"),element=SemanticFields.get(slots,"element_type");
            if(!only(slots,"qz:nbt_kind","element_type","values")||!"list".equals(SemanticFields.text(slots,"qz:nbt_kind"))
                ||values==null||values.type!=SemanticValue.Type.LIST||element==null||element.type!=SemanticValue.Type.INT
                ||(element.bits()!=10&&(element.bits()!=0||!values.list().isEmpty())))return "压缩库原inv列表类型错误";
            slots=values;
        }
        if(slots==null||slots.type!=SemanticValue.Type.LIST||slots.list().size()>196)return "压缩库原inv不是有界列表";
        Set<Long> seen=new java.util.HashSet<>();
        for(SemanticValue entry:slots.list()){
            if(entry.type!=SemanticValue.Type.PROPERTIES)return "压缩库原槽不是compound";
            SemanticValue index=SemanticFields.get(entry,"index"),count=SemanticFields.get(entry,"Cnt"),template=SemanticFields.get(entry,"Count");
            if(index==null||index.type!=SemanticValue.Type.INT||index.bits()<0||index.bits()>=196||!seen.add(index.bits()))return "压缩库原index缺失/重复/越界";
            SemanticValue id=SemanticFields.get(entry,"id"),damage=SemanticFields.get(entry,"Damage");
            if(id==null||id.type!=SemanticValue.Type.SHORT||damage==null||damage.type!=SemanticValue.Type.SHORT||damage.bits()<0)return "压缩库原物品身份/损伤须SHORT";
            if(count==null||count.type!=SemanticValue.Type.LONG||count.bits()<0||template==null||template.type!=SemanticValue.Type.BYTE||template.bits()!=0)return "压缩库Cnt须非负LONG且Count模板BYTE0";
            for(String key:new String[]{"Req","ReqMade","Craft","UsedPercent"}){SemanticValue value=SemanticFields.get(entry,key);if(value==null)continue;SemanticValue.Type type=key.equals("Craft")?SemanticValue.Type.BYTE:key.equals("UsedPercent")?SemanticValue.Type.FLOAT:SemanticValue.Type.LONG;if(value.type!=type||value.bits()!=0)return "压缩库非实物AE元数据不处于普通默认态："+key;}
            SemanticValue tag=SemanticFields.get(entry,"tag");if(tag!=null&&(tag.type!=SemanticValue.Type.PROPERTIES||tag.propertyValues().isEmpty()))return "AE空tag会折为null或类型错误，保留原来源";
            for(String key:entry.propertyValues().keySet())if(!java.util.Arrays.asList("index","id","Damage","Count","Cnt","Req","Craft","ReqMade","UsedPercent","tag").contains(key))return "压缩库未知AE字段保留来源："+key;
        }
        return "";
    }
    @Override public String resourceProblem(SemanticValue resources){try{totals(SemanticFields.get(resources,RESOURCE));return "";}catch(IllegalArgumentException|ArithmeticException invalid){return invalid.getMessage();}}
    @Override public List<Material> resourceMaterials(SemanticValue resources){try{return GregTechDigitalChestProfile.materials(totals(SemanticFields.get(resources,RESOURCE)));}catch(IllegalArgumentException|ArithmeticException invalid){return Collections.emptyList();}}
    public static SemanticValue resource(SemanticValue state){return GregTechMetaResources.resource(state,RESOURCE);}
    public static SemanticValue empty(){return value(Collections.emptyList());}
    public static SemanticValue value(List<SemanticValue> slots){return SemanticValue.properties(SemanticValue.property("slots",SemanticValue.list(slots)));}
    public static SemanticValue entry(int slot,SemanticValue item,long count){return SemanticValue.properties(SemanticValue.property("slot",SemanticValue.intValue(slot)),SemanticValue.property("item",item),SemanticValue.property("count",SemanticValue.longValue(count)));}
    public static Map<SemanticValue,Long> totals(SemanticValue value){
        if(!only(value,"slots"))throw bad("压缩库需要唯一slots布局");SemanticValue slots=SemanticFields.get(value,"slots");
        if(slots==null||slots.type!=SemanticValue.Type.LIST||slots.list().size()>196)throw bad("压缩库slots超出196槽有界布局");
        Map<SemanticValue,Long> totals=new LinkedHashMap<>();int previous=-1;
        for(SemanticValue entry:slots.list()){
            if(!only(entry,"slot","item","count"))throw bad("压缩槽字段需要slot/item/count");SemanticValue slot=SemanticFields.get(entry,"slot"),count=SemanticFields.get(entry,"count");
            if(slot==null||slot.type!=SemanticValue.Type.INT||slot.bits()<0||slot.bits()>=196||slot.bits()<=previous)throw bad("压缩槽下标必须唯一升序");previous=(int)slot.bits();
            if(count==null||count.type!=SemanticValue.Type.LONG||count.bits()<0)throw bad("压缩槽数量必须非负LONG");SemanticValue item=SemanticFields.get(entry,"item");GregTechDigitalChestProfile.validateItem(item);
            if(count.bits()>0)totals.put(item,Math.addExact(totals.getOrDefault(item,0L),count.bits()));
        }
        return Collections.unmodifiableMap(totals);
    }
    public static SemanticValue slot(SemanticValue value,int index){if(value==null)return null;SemanticValue list=SemanticFields.get(value,"slots");if(list==null||list.type!=SemanticValue.Type.LIST)return null;for(SemanticValue entry:list.list())if(SemanticFields.integer(entry,"slot",-1)==index)return entry;return null;}
    public static Map<SemanticValue,Long> delta(SemanticValue target,SemanticValue before){
        totals(target);totals(before);Map<SemanticValue,Long> totals=new LinkedHashMap<>();
        for(int i=0;i<196;i++){SemanticValue wanted=slot(target,i),held=slot(before,i);if(held!=null&&(wanted==null||!SemanticFields.get(held,"item").equals(SemanticFields.get(wanted,"item"))))throw bad("压缩库生存保留换key/删除/迁位的原槽");long delta=Math.subtractExact(amount(wanted),amount(held));if(delta<0)throw bad("压缩库生存不得减少任一槽");if(delta>0){SemanticValue item=SemanticFields.get(wanted,"item");totals.put(item,Math.addExact(totals.getOrDefault(item,0L),delta));}}
        return totals;
    }
    public static long amount(SemanticValue entry){SemanticValue count=SemanticFields.get(entry,"count");return count==null?0:count.bits();}
    public static boolean addsZero(SemanticValue target,SemanticValue before){for(int i=0;i<196;i++){SemanticValue wanted=slot(target,i);if(wanted!=null&&amount(wanted)==0&&slot(before,i)==null)return true;}return false;}
    private static boolean only(SemanticValue value,String...keys){return value!=null&&value.type==SemanticValue.Type.PROPERTIES&&value.propertyValues().keySet().equals(new java.util.LinkedHashSet<>(java.util.Arrays.asList(keys)));}
    private static IllegalArgumentException bad(String message){return new IllegalArgumentException(message);}
}
