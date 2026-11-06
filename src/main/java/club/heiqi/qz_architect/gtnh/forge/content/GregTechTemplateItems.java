package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.instance.MaterialContainer;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAutomationFilterProfiles;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.instance.ForgeMaterialItems;
import club.heiqi.qz_architect.platform.forge.instance.ForgeStoredItems;

/** Filter/Regulator共用完整模板codec；名称事实在Definition初发布固定，重组复用且执行核原Item引用。 */
final class GregTechTemplateItems {
    private final Map<String,Item> items;
    GregTechTemplateItems()throws IOException{
        Map<String,Item> frozen=new HashMap<>();
        for(Object raw:Item.itemRegistry)if(raw instanceof Item){Item item=(Item)raw;String name=(String)Item.itemRegistry.getNameForObject(item);if(name==null||frozen.put(name,item)!=null)throw gap("模板物品注册名不唯一");}
        items=Collections.unmodifiableMap(frozen);
    }
    ItemStack decode(NBTTagCompound raw)throws IOException{
        if(!raw.hasKey("id",2)||!raw.hasKey("Damage",2)||!raw.hasKey("Count",1)&&!raw.hasKey("Count",3))throw gap("模板原生身份或Count BYTE/INT类型无效");
        int count=raw.hasKey("Count",3)?raw.getInteger("Count"):raw.getByte("Count");if(count<0)throw gap("模板负数量不属于原GT可往返范围");
        NBTTagCompound single=(NBTTagCompound)raw.copy();single.setByte("Count",(byte)1);
        ItemStack nativeItem=ItemStack.loadItemStackFromNBT(single);if(nativeItem==null)throw gap("模板命名物品缺席");
        ItemStack result=restore(item(nativeItem));
        if(!single.equals(result.writeToNBT(new NBTTagCompound())))throw gap("模板额外根资料不能无损恢复");
        result.stackSize=count;return result;
    }
    SemanticValue item(ItemStack stack)throws IOException{
        if(stack==null)return SemanticValue.properties();if(stack.stackSize<0)throw gap("模板现场数量为负");
        ItemStack single=stack.copy();single.stackSize=1;MaterialContainer.Key key=ForgeStoredItems.key(single);if(key==null)throw gap("模板完整普通key不可用");
        SemanticValue value=SemanticValue.properties(SemanticValue.property("identity",SemanticValue.text(key.identity)),SemanticValue.property("damage",SemanticValue.intValue(key.damage)),SemanticValue.property("count",SemanticValue.intValue(stack.stackSize)));
        byte[] data=key.tag();if(data!=null)value=SemanticFields.with(value,"data",SemanticValue.bytes(data));restore(value);return value;
    }
    ItemStack restore(SemanticValue value)throws IOException{
        String problem=GregTechAutomationFilterProfiles.itemProblem(value);if(!problem.isEmpty())throw gap(problem);if(value.propertyValues().isEmpty())return null;
        String name=SemanticFields.text(value,"identity");Item reference=items.get(name);if(reference==null||Item.itemRegistry.getObject(name)!=reference)throw gap("模板物品原生引用变化："+name);
        int damage=SemanticFields.integer(value,"damage",-1);SemanticValue payload=SemanticFields.get(value,"data");byte[] data=payload==null?null:payload.bytes();
        MaterialContainer.Key key=new MaterialContainer.Key(ForgeMaterialItems.key(name,damage,data),name,damage,data);ItemStack stack=ForgeStoredItems.restore(key,1);
        MaterialContainer.Key actual=stack==null?null:ForgeStoredItems.key(stack);
        if(actual==null||stack.getItem()!=reference||!key.identity.equals(actual.identity)||key.damage!=actual.damage||!Arrays.equals(key.tag(),actual.tag()))throw gap("模板完整普通key不能原样往返");
        // 物品身份用单件规范化，独立数量0..INT_MAX保存在模板；0不等null，也不作为物品材料。
        stack.stackSize=SemanticFields.integer(value,"count",-1);return stack;
    }
    static NBTTagCompound encode(ItemStack stack)throws IOException{
        if(stack==null||stack.stackSize<0)throw gap("模板编码需要非空且非负原数量");
        ItemStack single=stack.copy();single.stackSize=1;NBTTagCompound raw=single.writeToNBT(new NBTTagCompound());
        // GT载体库存对>127以同名INT Count覆盖vanilla BYTE；先单件写根再补数量，绝不截断大模板。
        if(stack.stackSize>127)raw.setInteger("Count",stack.stackSize);else raw.setByte("Count",(byte)stack.stackSize);
        return raw;
    }
    private static ForgeBlockContent.HostEncodingGap gap(String reason){return new ForgeBlockContent.HostEncodingGap(reason);}
}
