package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 普通Buffer只有共同六字段；真实物品归共同库存，过滤族只内部复用帮助而不重复挂此owner。 */
public final class GregTechBufferProfile implements GregTechMetaProfiles.Profile {
    public static final String ID="gregtech:buffer";
    public static final String[][] FLAGS={{"emit_energy","bOutput"},{"emit_redstone","bRedstoneIfFull"},
        {"invert_redstone","bInvert"},{"sort","bSortStacks"},{"stocking","bStockingMode"}};
    public static final Set<String> SOURCE_FIELDS=fields("bOutput","bRedstoneIfFull","bInvert","bSortStacks","bStockingMode","mTargetStackSize");
    private static final Set<String> VALUES=fields("emit_energy","emit_redstone","invert_redstone","sort","stocking","target_stack_size");
    // 构造依赖表先声明，实例不回读Filter或注册表，避免首次初始化顺序环。
    public static final GregTechBufferProfile INSTANCE=new GregTechBufferProfile();
    @Override public Set<String> sourceFields(){return SOURCE_FIELDS;}
    // 本地校验与复用输出随实际正文线性，沿Core 8P；不向全部机器追加最大payload工作区。
    @Override public long maximumInterpretationBytes(){return 0;}
    @Override public String validate(SemanticValue value){
        if(value==null||value.type!=SemanticValue.Type.PROPERTIES||!VALUES.equals(value.propertyValues().keySet()))return "Buffer需要完整共同六字段";
        return commonProblem(value);
    }
    /** Filter既有payload内嵌相同六字段，内部委托而不新增第二来源owner。 */
    public static String commonProblem(SemanticValue value){
        for(String[] mapping:FLAGS){SemanticValue flag=SemanticFields.get(value,mapping[0]);if(flag==null||flag.type!=SemanticValue.Type.BOOLEAN)return "Buffer开关不是BOOLEAN："+mapping[0];}
        SemanticValue target=SemanticFields.get(value,"target_stack_size");
        return target!=null&&target.type==SemanticValue.Type.INT&&target.bits()>=0&&target.bits()<=64?"":"Buffer目标堆叠量必须为0..64 INT";
    }
    @Override public SemanticValue transform(SemanticValue value,SpatialTransform transform){return validate(value).isEmpty()?value:null;}
    @Override public String sourceProblem(SemanticValue source){return commonSourceProblem(source);}
    public static String commonSourceProblem(SemanticValue source){
        if(source==null)return "";if(source.type!=SemanticValue.Type.PROPERTIES)return "Buffer来源不是compound";
        for(String key:SOURCE_FIELDS){SemanticValue value=SemanticFields.get(source,key);if(value==null)continue;
            if(key.equals("mTargetStackSize")){if(value.type!=SemanticValue.Type.INT||value.bits()<0||value.bits()>64)return "Buffer原目标堆叠量不是0..64 INT";}
            else if(value.type!=SemanticValue.Type.BYTE||value.bits()<0||value.bits()>1)return "Buffer原开关不是0/1 BYTE："+key;
        }
        // 原Buffer.load缺省false/0；未认领额外键仍由共同source边界如实反馈。
        return "";
    }
    private static Set<String> fields(String...values){return Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(values)));}
}
