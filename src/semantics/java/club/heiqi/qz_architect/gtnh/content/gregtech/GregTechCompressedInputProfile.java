package club.heiqi.qz_architect.gtnh.content.gregtech;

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
    private static boolean configurationShape(SemanticValue value){SemanticValue limit=SemanticFields.get(value,"stack_limit");return only(value,"stack_limit")&&limit.type==SemanticValue.Type.LONG;}
    @Override public String resourceProblem(SemanticValue resources){try{totals(SemanticFields.get(resources,RESOURCE));return "";}catch(IllegalArgumentException|ArithmeticException invalid){return invalid.getMessage();}}
    @Override public List<Material> resourceMaterials(SemanticValue resources){try{return GregTechItemResources.positiveMaterials(totals(SemanticFields.get(resources,RESOURCE)));}catch(IllegalArgumentException|ArithmeticException invalid){return Collections.emptyList();}}
    public static SemanticValue resource(SemanticValue state){return GregTechMetaResources.resource(state,RESOURCE);}
    public static SemanticValue empty(){return value(Collections.emptyList());}
    public static SemanticValue value(List<SemanticValue> slots){return SemanticValue.properties(SemanticValue.property("slots",SemanticValue.list(slots)));}
    public static SemanticValue entry(int slot,SemanticValue item,long count){return SemanticValue.properties(SemanticValue.property("slot",SemanticValue.intValue(slot)),SemanticValue.property("item",item),SemanticValue.property("count",SemanticValue.longValue(count)));}
    public static Map<SemanticValue,Long> totals(SemanticValue value){
        if(!only(value,"slots"))throw bad("压缩库需要唯一slots布局");SemanticValue slots=SemanticFields.get(value,"slots");
        if(slots.type!=SemanticValue.Type.LIST||slots.list().size()>196)throw bad("压缩库slots超出196槽有界布局");
        Map<SemanticValue,Long> totals=new LinkedHashMap<>();int previous=-1;
        for(SemanticValue entry:slots.list()){
            if(!only(entry,"slot","item","count"))throw bad("压缩槽字段需要slot/item/count");SemanticValue slot=SemanticFields.get(entry,"slot"),count=SemanticFields.get(entry,"count");
            if(slot.type!=SemanticValue.Type.INT||slot.bits()<0||slot.bits()>=196||slot.bits()<=previous)throw bad("压缩槽下标必须唯一升序");previous=(int)slot.bits();
            if(count.type!=SemanticValue.Type.LONG||count.bits()<0)throw bad("压缩槽数量必须非负LONG");SemanticValue item=SemanticFields.get(entry,"item");GregTechItemResources.validateItem(item);
            if(count.bits()>0)totals.put(item,Math.addExact(totals.getOrDefault(item,0L),count.bits()));
        }
        return Collections.unmodifiableMap(totals);
    }
    public static SemanticValue slot(SemanticValue value,int index){if(value==null)return null;SemanticValue list=SemanticFields.get(value,"slots");if(list==null||list.type!=SemanticValue.Type.LIST)return null;for(SemanticValue entry:list.list())if(SemanticFields.integer(entry,"slot",-1)==index)return entry;return null;}
    public static Map<SemanticValue,Long> delta(SemanticValue target,SemanticValue before){
        totals(target);
        totals(before);
        SemanticValue[] targetSlots=indexedSlots(target),beforeSlots=indexedSlots(before);
        Map<SemanticValue,Long> totals=new LinkedHashMap<>();
        for(int i=0;i<196;i++){
            SemanticValue wanted=targetSlots[i],held=beforeSlots[i];
            if(held!=null&&(wanted==null
                ||!SemanticFields.get(held,"item").equals(SemanticFields.get(wanted,"item")))){
                throw bad("压缩库生存保留换key/删除/迁位的原槽");
            }
            long delta=Math.subtractExact(amount(wanted),amount(held));
            if(delta<0)throw bad("压缩库生存不得减少任一槽");
            if(delta>0){
                SemanticValue item=SemanticFields.get(wanted,"item");
                totals.put(item,Math.addExact(totals.getOrDefault(item,0L),delta));
            }
        }
        return totals;
    }
    // 仅消费totals已验证的唯一升序布局，保留零数量槽的物品身份。
    private static SemanticValue[] indexedSlots(SemanticValue value){
        SemanticValue[] slots=new SemanticValue[196];
        for(SemanticValue entry:SemanticFields.get(value,"slots").list()){
            slots[SemanticFields.integer(entry,"slot",-1)]=entry;
        }
        return slots;
    }
    public static long amount(SemanticValue entry){SemanticValue count=SemanticFields.get(entry,"count");return count==null?0:count.bits();}
    public static boolean addsZero(SemanticValue target,SemanticValue before) {
        for (SemanticValue wanted : SemanticFields.get(target, "slots").list()) {
            if (amount(wanted) == 0 && slot(before, SemanticFields.integer(wanted, "slot", -1)) == null) return true;
        }
        return false;
    }
    /** 同位恢复只承认现有槽位与完整key的零身份，允许同key已有零槽补入正量。 */
    public static boolean retainsZeroIdentities(SemanticValue target,SemanticValue before) {
        SemanticValue[] wanted = indexedSlots(target), held = indexedSlots(before);
        for (int index = 0; index < wanted.length; index++) {
            if (wanted[index] != null && amount(wanted[index]) == 0 && !wanted[index].equals(held[index])) return false;
            if (held[index] != null && amount(held[index]) == 0
                && !SemanticFields.get(held[index], "item").equals(SemanticFields.get(wanted[index], "item"))) return false;
        }
        return true;
    }
    private static boolean only(SemanticValue value,String...keys){return value!=null&&value.type==SemanticValue.Type.PROPERTIES&&value.propertyValues().keySet().equals(new java.util.LinkedHashSet<>(java.util.Arrays.asList(keys)));}
    private static IllegalArgumentException bad(String message){return new IllegalArgumentException(message);}
}
