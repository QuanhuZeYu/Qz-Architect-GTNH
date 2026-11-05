package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.instance.MaterialContainer;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAutomationFilterProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAutomationFilterProfiles.Kind;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;
import club.heiqi.qz_architect.platform.forge.instance.ForgeMaterialItems;
import club.heiqi.qz_architect.platform.forge.instance.ForgeStoredItems;

/** exact三族的普通配置；已知phantom/reserved投影不以配置成功为前提，绝不吞真实0..8。 */
public final class GregTechAutomationFilterBinding implements GregTechMetaBindings.Binding {
    private static final String FILTER="gregtech.common.tileentities.automation.MTEFilter", TYPE="gregtech.common.tileentities.automation.MTETypeFilter", RECIPE="gregtech.common.tileentities.automation.MTERecipeFilter";
    private static final String BUFFER="gregtech.api.metatileentity.implementations.MTEBuffer", BASE="gregtech.api.metatileentity.implementations.MTEFilterBase", SPECIAL="gregtech.api.metatileentity.implementations.MTESpecialFilter";
    private final Kind kind;
    public GregTechAutomationFilterBinding(boolean type){this(type?Kind.TYPE:Kind.ITEM);}
    public GregTechAutomationFilterBinding(Kind kind){this.kind=java.util.Objects.requireNonNull(kind);}
    private static Kind kind(Object prototype){
        if(prototype==null)return null;String name=prototype.getClass().getName();
        return name.equals(FILTER)?Kind.ITEM:name.equals(TYPE)?Kind.TYPE:name.equals(RECIPE)?Kind.RECIPE:null;
    }
    public static boolean supported(Object prototype){return kind(prototype)!=null;}
    static String id(Object prototype){Kind kind=kind(prototype);return kind==Kind.ITEM?GregTechAutomationFilterProfiles.FILTER_ID:kind==Kind.TYPE?GregTechAutomationFilterProfiles.TYPE_ID:GregTechAutomationFilterProfiles.RECIPE_ID;}
    private GregTechMetaProfiles.Profile profile(){return kind==Kind.ITEM?GregTechAutomationFilterProfiles.FILTER:kind==Kind.TYPE?GregTechAutomationFilterProfiles.TYPE:GregTechAutomationFilterProfiles.RECIPE;}
    @Override public boolean probe(Object prototype){return kind(prototype)==kind;}
    @Override public Set<Integer> hiddenInventorySlots(ForgeGregTechMachines.Definition definition){
        Set<Integer> slots=new LinkedHashSet<>();for(int index=9;index<(kind==Kind.ITEM?19:11);index++)slots.add(index);return Collections.unmodifiableSet(slots);
    }
    public static String requiredProfiles(ForgeGregTechMachines.Definition definition,SemanticValue state){
        if(!supported(definition.prototype()))return "";String id=id(definition.prototype());
        if(definition.filterFacts==null||!definition.profiles.has(id)||GregTechMetaProfiles.values(state,id)==null)return "自动化筛选器缺少所属完整配置与固定原生事实";
        SemanticValue inventory=SemanticFields.get(state,"inventory");
        if(inventory!=null){
            SemanticValue entries=SemanticFields.get(inventory,"items");
            if(SemanticFields.integer(inventory,"slots",-1)!=definition.filterFacts.slots||entries==null||entries.type!=SemanticValue.Type.LIST)return "筛选器真实库存必须保持原总槽数和物理投影";
            for(SemanticValue entry:entries.list()){SemanticValue slot=SemanticFields.get(entry,"slot");
                if(slot==null||slot.type!=SemanticValue.Type.INT||slot.bits()<0||slot.bits()>=9)return "筛选器phantom/保留位不能同时声明为真实库存";
            }
        }
        return "";
    }
    private Facts facts(ForgeGregTechMachines.Definition definition)throws IOException{
        if(definition.filterFacts==null||definition.filterFacts.kind!=kind)throw gap("自动化筛选器缺少固定ABI/命名事实");return definition.filterFacts;
    }
    static Facts bind(Object prototype){if(!supported(prototype))return null;try{return new Facts(prototype);}catch(ReflectiveOperationException|IOException unavailable){return null;}}
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition,NBTTagCompound source,NBTTagCompound physical,int slots)throws IOException{
        Facts facts=facts(definition);if(slots!=facts.slots)throw gap("筛选器原总槽数不符");
        String problem=profile().sourceProblem(ForgeSemanticNbt.project(source));if(!problem.isEmpty())throw gap(problem);
        ItemStack[] ghosts=facts.sourceGhosts(source);
        SemanticValue result=SemanticValue.properties();
        for(String[] flag:GregTechAutomationFilterProfiles.BUFFER_FLAGS)result=SemanticFields.with(result,flag[0],SemanticValue.bool(source.getBoolean(flag[1])));
        result=SemanticFields.with(result,"target_stack_size",SemanticValue.intValue(source.getInteger("mTargetStackSize")));
        result=SemanticFields.with(result,"invert",SemanticValue.bool(source.getBoolean("bInvertFilter")));
        result=SemanticFields.with(result,kind==Kind.ITEM?"ignore_nbt":"allow_nbt",SemanticValue.bool(source.getBoolean(kind==Kind.ITEM?"bIgnoreNBT":"bNBTAllowed")));
        if(kind==Kind.TYPE){String name=source.hasKey("mPrefix")?source.getString("mPrefix"):"ore";facts.prefix(name);result=SemanticFields.with(result,"prefix",SemanticValue.text(name));}
        else if(kind==Kind.RECIPE){facts.recipeCache(source);result=SemanticFields.with(result,"recipe_map",SemanticValue.text(facts.recipe.sourceName(source.getString("mRecipeMap"))));}
        else result=SemanticFields.with(result,"templates",facts.templates(ghosts));
        return result;
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition,SemanticValue values,Object meta)throws IOException{
        String problem=profile().validate(values);if(!problem.isEmpty())throw gap(problem);Facts facts=facts(definition);
        if(kind==Kind.TYPE)facts.prefix(SemanticFields.text(values,"prefix"));
        else if(kind==Kind.RECIPE)facts.recipe.map(SemanticFields.text(values,"recipe_map"));
        else facts.restoreTemplates(values);
        facts.nativeAvailable(meta==null?definition.prototype():meta);
        if(kind==Kind.RECIPE&&meta!=null)facts.recipe.clearCacheRequired(meta,SemanticFields.text(values,"recipe_map"));
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition,SemanticValue values,Object meta)throws IOException{
        preflight(definition,values,meta);Facts facts=facts(definition);ItemStack[] templates=kind==Kind.ITEM?facts.restoreTemplates(values):null;
        boolean clearCache=kind==Kind.RECIPE&&facts.recipe.clearCacheRequired(meta,SemanticFields.text(values,"recipe_map"));
        for(int index=0;index<5;index++)call(facts.set[index],meta,SemanticFields.flag(values,GregTechAutomationFilterProfiles.BUFFER_FLAGS[index][0]));
        call(facts.set[5],meta,SemanticFields.flag(values,"invert"));call(facts.set[6],meta,SemanticFields.flag(values,kind==Kind.ITEM?"ignore_nbt":"allow_nbt"));
        try{facts.target.setInt(meta,SemanticFields.integer(values,"target_stack_size",-1));}catch(IllegalAccessException failure){throw new IOException("筛选器目标数量字段写入失败",failure);}
        IInventory inventory=(IInventory)meta;
        if(kind==Kind.TYPE){String name=SemanticFields.text(values,"prefix");call(facts.setPrefix,meta,name);if(!name.equals(call(facts.getPrefix,meta)))throw new IOException("类型筛选器prefix setter未保目标名");
            inventory.setInventorySlotContents(9,null);call(facts.rotation,meta,-1);
        }else if(kind==Kind.RECIPE)facts.recipe.apply(meta,SemanticFields.text(values,"recipe_map"),inventory,clearCache);
        else for(int index=0;index<9;index++)inventory.setInventorySlotContents(9+index,templates[index]);
        if(!values.equals(facts.configuration(meta)))throw new IOException("筛选器完整配置或模板读回不符");
    }
    @Override public void write(ForgeGregTechMachines.Definition definition,SemanticValue values,NBTTagCompound tag)throws IOException{
        preflight(definition,values,null);Facts facts=facts(definition);
        for(String[] flag:GregTechAutomationFilterProfiles.BUFFER_FLAGS)tag.setBoolean(flag[1],SemanticFields.flag(values,flag[0]));
        tag.setInteger("mTargetStackSize",SemanticFields.integer(values,"target_stack_size",-1));tag.setBoolean("bInvertFilter",SemanticFields.flag(values,"invert"));
        tag.setBoolean(kind==Kind.ITEM?"bIgnoreNBT":"bNBTAllowed",SemanticFields.flag(values,kind==Kind.ITEM?"ignore_nbt":"allow_nbt"));
        if(kind==Kind.TYPE)tag.setString("mPrefix",SemanticFields.text(values,"prefix"));
        if(kind==Kind.RECIPE){
            String name=SemanticFields.text(values,"recipe_map");if(name.isEmpty())tag.removeTag("mRecipeMap");else tag.setString("mRecipeMap",name);
            // fresh没有所属客户端催化剂事实；不从原source重放旧map缓存。原load会clear，运行态须保持可变List。
            tag.setTag("filteredMachines",new NBTTagList());
        }
        NBTTagList old=tag.getTagList("Inventory",10),kept=new NBTTagList();
        for(int index=0;index<old.tagCount();index++){NBTTagCompound entry=old.getCompoundTagAt(index);int slot=entry.getInteger("IntSlot");
            if(slot<9||slot>=facts.slots)kept.appendTag(entry.copy());}
        if(kind==Kind.ITEM){ItemStack[] templates=facts.restoreTemplates(values);for(int index=0;index<9;index++)if(templates[index]!=null){
            NBTTagCompound entry=templates[index].writeToNBT(new NBTTagCompound());
            // 原CommonBaseMetaTileEntity.saveMetaTileNBT以同名INT覆盖>127的Count；不是夹成1或新增Count4。
            if(templates[index].stackSize>127)entry.setInteger("Count",templates[index].stackSize);
            entry.setInteger("IntSlot",9+index);kept.appendTag(entry);
        }}
        tag.setTag("Inventory",kept);
    }
    /** 固定的是命名选择与对象身份，backend接受集合仍归原Map实时维护；不扫描配方或NEI。 */
    private static final class RecipeFacts {
        final Method getName,setMap,getCache,setCache,getRotation,rotation,legacy;
        final Field selectedMap,mapName;
        final Map<String,Object> maps;
        final Map<?,?> liveMaps;
        RecipeFacts(Class<?> nativeType)throws ReflectiveOperationException,IOException{
            Class<?> mapType=Class.forName("gregtech.api.recipe.RecipeMap",false,nativeType.getClassLoader());
            getName=owned(nativeType,"getRecipeMapName",RECIPE,String.class);
            setMap=owned(nativeType,"setRecipeMap",RECIPE,void.class,String.class);
            getCache=owned(nativeType,"getFilteredMachines",RECIPE,List.class);
            setCache=owned(nativeType,"setFilteredMachines",RECIPE,void.class,List.class);
            getRotation=owned(nativeType,"getRotationIndex",RECIPE,int.class);
            rotation=owned(nativeType,"setRotationIndex",RECIPE,void.class,int.class);
            selectedMap=nativeType.getField("mRecipeMap");
            if(selectedMap.getDeclaringClass()!=nativeType||selectedMap.getType()!=mapType||Modifier.isStatic(selectedMap.getModifiers())||Modifier.isFinal(selectedMap.getModifiers()))throw gap("配方筛选器public map字段ABI不符");
            mapName=mapType.getField("unlocalizedName");
            if(mapName.getDeclaringClass()!=mapType||mapName.getType()!=String.class||!Modifier.isFinal(mapName.getModifiers())||Modifier.isStatic(mapName.getModifiers()))throw gap("配方表持久命名字段ABI不符");
            Field directory=mapType.getField("ALL_RECIPE_MAPS");
            if(directory.getDeclaringClass()!=mapType||directory.getType()!=Map.class||!Modifier.isStatic(directory.getModifiers())||!Modifier.isFinal(directory.getModifiers()))throw gap("配方表公开命名目录ABI不符");
            Object raw=directory.get(null);if(!(raw instanceof Map))throw gap("配方表命名目录不可用");liveMaps=(Map<?,?>)raw;
            legacy=owned(mapType,"getFromOldIdentifier",mapType.getName(),mapType,String.class);
            if(!Modifier.isStatic(legacy.getModifiers()))throw gap("配方表旧名解析不再是静态ABI");
            Map<String,Object> fixed=new HashMap<>();
            for(Map.Entry<?,?> entry:liveMaps.entrySet()){
                if(!(entry.getKey() instanceof String)||!mapType.isInstance(entry.getValue()))throw gap("配方表命名目录成员类型无效");
                String name=(String)entry.getKey();
                if(name.isEmpty()||!name.equals(read(mapName,entry.getValue()))||fixed.put(name,entry.getValue())!=null)throw gap("配方表名称与原对象不唯一");
            }
            maps=Collections.unmodifiableMap(fixed);
        }
        Object map(String name)throws IOException{
            if(name.isEmpty())return null;Object fixed=maps.get(name);
            if(fixed==null||liveMaps.get(name)!=fixed||!name.equals(read(mapName,fixed)))throw gap("配方筛选器map缺席、同名重绑或名称变化："+name);
            return fixed;
        }
        String sourceName(String raw)throws IOException{
            if(raw.isEmpty())return "";Object found=call(legacy,null,raw);
            if(found==null)throw gap("配方筛选器来源含未知非空map："+raw);
            String name=(String)read(mapName,found);
            if(map(name)!=found)throw gap("配方筛选器旧名未解析到固定map对象："+raw);
            return name;
        }
        String configuration(Object meta)throws IOException{
            String name=(String)call(getName,meta);
            if(read(selectedMap,meta)!=map(name))throw gap("配方筛选器map getter与原对象引用不符");
            return name;
        }
        boolean clearCacheRequired(Object meta,String name)throws IOException{
            Object cache=call(getCache,meta);if(!(cache instanceof List))throw gap("配方筛选器轮播缓存不是原List");
            // fresh目标经原load得到空缓存，同map也须清样本并请求原tick重建；已有同map合法缓存可保持。
            return name.isEmpty()||((List<?>)cache).isEmpty()||read(selectedMap,meta)!=map(name)||!name.equals(call(getName,meta));
        }
        void apply(Object meta,String name,IInventory inventory,boolean clearCache)throws IOException{
            Object wanted=map(name);call(setMap,meta,name);
            if(read(selectedMap,meta)!=wanted||!name.equals(call(getName,meta)))throw new IOException("配方筛选器map setter未保命名选择与原对象");
            if(clearCache||name.isEmpty()){
                // 原load会clear此List，不能传Collections.emptyList；缓存不是用户配置，也不从服务端猜NEI图标。
                List<ItemStack> empty=new ArrayList<>();call(setCache,meta,empty);inventory.setInventorySlotContents(9,null);call(rotation,meta,-1);
                Object actual=call(getCache,meta);
                if(actual!=empty||!empty.isEmpty()||inventory.getStackInSlot(9)!=null||!Integer.valueOf(-1).equals(call(getRotation,meta)))
                    throw new IOException("配方筛选器旧map轮播缓存、样本或游标未清空");
            }
        }
        private static Object read(Field field,Object owner)throws IOException{
            try{return field.get(owner);}catch(IllegalAccessException failure){throw new IOException("配方筛选器公开事实读取失败："+field.getName(),failure);}
        }
    }
    /** 只在机器正式发布边界构造；Definition重组复用，不重扫Item、prefix或map。 */
    static final class Facts {
        final Class<?> nativeType;final Kind kind;final int slots;final Method[] get=new Method[7],set=new Method[7];
        final Field target;final Method getPrefix,setPrefix,lookupPrefix,prefixName,rotation;final Map<String,Object> prefixes;final Map<String,Item> items;final RecipeFacts recipe;
        Facts(Object prototype)throws ReflectiveOperationException,IOException{
            nativeType=prototype.getClass();kind=GregTechAutomationFilterBinding.kind(prototype);slots=kind==Kind.ITEM?19:11;
            String[] methods={"Output","RedstoneIfFull","Invert","SortStacks","StockingMode","InvertFilter",kind==Kind.ITEM?"IgnoreNbt":"AllowNbt"};
            for(int index=0;index<7;index++){String owner=index<5?BUFFER:index==5?BASE:kind==Kind.ITEM?FILTER:SPECIAL;
                get[index]=owned(nativeType,"is"+methods[index],owner,boolean.class);set[index]=owned(nativeType,"set"+methods[index],owner,void.class,boolean.class);}
            target=nativeType.getField("mTargetStackSize");if(target.getType()!=int.class||!target.getDeclaringClass().getName().equals(BUFFER)||Modifier.isStatic(target.getModifiers())||Modifier.isFinal(target.getModifiers()))throw gap("筛选器public INT目标字段ABI不符");
            if(kind==Kind.TYPE){Class<?> prefix=Class.forName("gregtech.api.enums.OrePrefixes",false,nativeType.getClassLoader());
                getPrefix=owned(nativeType,"getPrefix",TYPE,String.class);setPrefix=owned(nativeType,"setPrefix",TYPE,void.class,String.class);
                lookupPrefix=owned(prefix,"getPrefix",prefix.getName(),prefix,String.class,prefix);if(!Modifier.isStatic(lookupPrefix.getModifiers()))throw gap("prefix命名查询不再是静态ABI");
                rotation=owned(nativeType,"setRotationIndex",TYPE,void.class,int.class);prefixName=owned(prefix,"getName",prefix.getName(),String.class);
                Field values=prefix.getField("VALUES");if(values.getDeclaringClass()!=prefix||!values.getType().isArray()||values.getType().getComponentType()!=prefix||!Modifier.isStatic(values.getModifiers())||!Modifier.isFinal(values.getModifiers()))throw gap("prefix公开命名目录ABI不符");
                Map<String,Object> names=new HashMap<>();
                // GT265的OrePrefixes已是命名类而非Java enum；固定公开VALUES和getName，绝不依赖ordinal。
                for(Object value:((Object[])values.get(null)).clone()){String name=(String)call(prefixName,value);if(name==null||names.put(name,value)!=null||!name.equals(value.toString()))throw gap("prefix命名目录与持久名不一致");}prefixes=Collections.unmodifiableMap(names);
            }else{getPrefix=null;setPrefix=null;lookupPrefix=null;prefixName=null;rotation=null;prefixes=Collections.emptyMap();}
            recipe=kind==Kind.RECIPE?new RecipeFacts(nativeType):null;
            Map<String,Item> frozen=new HashMap<>();for(Object raw:Item.itemRegistry)if(raw instanceof Item){Item item=(Item)raw;String name=(String)Item.itemRegistry.getNameForObject(item);if(name==null||frozen.put(name,item)!=null)throw gap("筛选模板物品注册名不唯一");}items=Collections.unmodifiableMap(frozen);
            nativeAvailable(prototype);
        }
        void nativeAvailable(Object meta)throws IOException{
            if(meta==null||meta.getClass()!=nativeType||!(meta instanceof IInventory)||((IInventory)meta).getSizeInventory()!=slots)throw gap("筛选器现场exact类或原总槽数变化");
            if(((IInventory)meta).getStackInSlot(slots-1)!=null)throw gap("筛选器保留槽非空，原来源保留");
            if(recipe!=null)recipe.configuration(meta);
        }
        void prefix(String name)throws IOException{Object fixed=prefixes.get(name);if(fixed==null||call(lookupPrefix,null,name,null)!=fixed||!name.equals(call(prefixName,fixed)))throw gap("类型筛选器prefix命名不存在或原引用变化："+name);}
        ItemStack[] sourceGhosts(NBTTagCompound source)throws IOException{
            if(!source.hasKey("Inventory",9))throw gap("筛选器来源缺完整Inventory列表");NBTTagList list=(NBTTagList)source.getTag("Inventory");
            if(list.tagCount()!=0&&list.func_150303_d()!=10)throw gap("筛选器来源Inventory项不是compound");
            boolean[] seen=new boolean[slots];ItemStack[] ghosts=new ItemStack[kind==Kind.ITEM?9:1];
            for(int at=0;at<list.tagCount();at++){NBTTagCompound raw=(NBTTagCompound)list.getCompoundTagAt(at).copy();
                if(!raw.hasKey("IntSlot",3))throw gap("筛选器来源槽下标不是INT");int slot=raw.getInteger("IntSlot");
                if(slot<0||slot>=slots||seen[slot])throw gap("筛选器来源槽重复或超原总槽数");seen[slot]=true;
                if(slot<9)continue;if(slot==slots-1)throw gap("筛选器保留槽非空");raw.removeTag("IntSlot");
                ghosts[slot-9]=decode(raw);
            }
            return ghosts;
        }
        void recipeCache(NBTTagCompound source)throws IOException{
            if(!source.hasKey("filteredMachines"))return;
            NBTTagList cache=(NBTTagList)source.getTag("filteredMachines");
            for(int index=0;index<cache.tagCount();index++){
                NBTTagCompound item=cache.getCompoundTagAt(index);
                // 这里是vanilla列表，与Inventory9的GT INT Count不同；纯source校验已限定BYTE。
                if(!item.hasKey("Count",1))throw gap("配方筛选器轮播缓存不能使用Inventory的INT Count编码");
                decode(item);
            }
        }
        SemanticValue templates(ItemStack[] ghosts)throws IOException{
            List<SemanticValue> result=new ArrayList<>();for(int index=0;index<9;index++)result.add(SemanticValue.properties(SemanticValue.property("slot",SemanticValue.intValue(index+9)),SemanticValue.property("item",item(ghosts[index]))));return SemanticValue.list(result);
        }
        ItemStack[] restoreTemplates(SemanticValue values)throws IOException{ItemStack[] result=new ItemStack[9];int index=0;for(SemanticValue entry:SemanticFields.get(values,"templates").list())result[index++]=restore(SemanticFields.get(entry,"item"));return result;}
        SemanticValue configuration(Object meta)throws IOException{
            nativeAvailable(meta);SemanticValue value=SemanticValue.properties();for(int index=0;index<5;index++)value=SemanticFields.with(value,GregTechAutomationFilterProfiles.BUFFER_FLAGS[index][0],SemanticValue.bool((Boolean)call(get[index],meta)));
            try{value=SemanticFields.with(value,"target_stack_size",SemanticValue.intValue(target.getInt(meta)));}catch(IllegalAccessException failure){throw new IOException("筛选器目标数量字段读取失败",failure);}
            value=SemanticFields.with(value,"invert",SemanticValue.bool((Boolean)call(get[5],meta)));value=SemanticFields.with(value,kind==Kind.ITEM?"ignore_nbt":"allow_nbt",SemanticValue.bool((Boolean)call(get[6],meta)));
            if(kind==Kind.TYPE){String name=(String)call(getPrefix,meta);prefix(name);return SemanticFields.with(value,"prefix",SemanticValue.text(name));}
            if(kind==Kind.RECIPE)return SemanticFields.with(value,"recipe_map",SemanticValue.text(recipe.configuration(meta)));
            IInventory inventory=(IInventory)meta;ItemStack[] ghosts=new ItemStack[9];for(int index=0;index<9;index++)ghosts[index]=inventory.getStackInSlot(9+index);return SemanticFields.with(value,"templates",templates(ghosts));
        }
        private ItemStack decode(NBTTagCompound raw)throws IOException{
            if(!raw.hasKey("id",2)||!raw.hasKey("Damage",2)||!raw.hasKey("Count",1)&&!raw.hasKey("Count",3))throw gap("筛选phantom原生身份或Count BYTE/INT类型无效");
            int amount=raw.hasKey("Count",3)?raw.getInteger("Count"):raw.getByte("Count");
            if(amount<0)throw gap("筛选phantom负数量不属于原GT可往返范围");
            // 先单件规范化完整物品键，再恢复独立数量；零模板存在性不能被普通key的正数入口吞掉。
            NBTTagCompound single=(NBTTagCompound)raw.copy();single.setByte("Count",(byte)1);
            ItemStack item=ItemStack.loadItemStackFromNBT(single);if(item==null)throw gap("筛选模板命名物品缺席");SemanticValue value=item(item);ItemStack restored=restore(value);
            if(!single.equals(restored.writeToNBT(new NBTTagCompound())))throw gap("筛选模板额外根资料不能无损恢复");
            restored.stackSize=amount;return restored;
        }
        private SemanticValue item(ItemStack stack)throws IOException{
            if(stack==null)return SemanticValue.properties();if(stack.stackSize<0)throw gap("筛选phantom现场数量为负");
            ItemStack single=stack.copy();single.stackSize=1;
            MaterialContainer.Key key=ForgeStoredItems.key(single);if(key==null)throw gap("筛选模板完整普通key不可用");
            SemanticValue value=SemanticValue.properties(SemanticValue.property("identity",SemanticValue.text(key.identity)),SemanticValue.property("damage",SemanticValue.intValue(key.damage)),SemanticValue.property("count",SemanticValue.intValue(stack.stackSize)));
            byte[] data=key.tag();if(data!=null)value=SemanticFields.with(value,"data",SemanticValue.bytes(data));restore(value);return value;
        }
        private ItemStack restore(SemanticValue value)throws IOException{
            String problem=GregTechAutomationFilterProfiles.itemProblem(value);if(!problem.isEmpty())throw gap(problem);if(value.propertyValues().isEmpty())return null;
            String name=SemanticFields.text(value,"identity");Item reference=items.get(name);if(reference==null||Item.itemRegistry.getObject(name)!=reference)throw gap("筛选模板物品原生引用变化："+name);
            int damage=SemanticFields.integer(value,"damage",-1);SemanticValue payload=SemanticFields.get(value,"data");byte[] data=payload==null?null:payload.bytes();
            MaterialContainer.Key key=new MaterialContainer.Key(ForgeMaterialItems.key(name,damage,data),name,damage,data);ItemStack stack=ForgeStoredItems.restore(key,1);
            MaterialContainer.Key actual=stack==null?null:ForgeStoredItems.key(stack);
            if(actual==null||stack.getItem()!=reference||!key.identity.equals(actual.identity)||key.damage!=actual.damage||!java.util.Arrays.equals(key.tag(),actual.tag()))throw gap("筛选模板完整普通key不能原样往返");
            // phantom数量0..INT_MAX不影响匹配或材料；GT原INT Count支持大数量，0也不是空模板。
            stack.stackSize=SemanticFields.integer(value,"count",-1);return stack;
        }
    }
    private static Method owned(Class<?> type,String name,String owner,Class<?> returns,Class<?>...args)throws ReflectiveOperationException,IOException{Method method=type.getMethod(name,args);if(!method.getDeclaringClass().getName().equals(owner)||method.getReturnType()!=returns)throw gap("筛选器公开ABI不符："+name);return method;}
    private static Object call(Method method,Object owner,Object...args)throws IOException{try{return method.invoke(owner,args);}catch(ReflectiveOperationException failure){throw new IOException("筛选器原生调用失败："+method.getName(),ForgeGregTechMachines.cause(failure));}}
    private static ForgeBlockContent.HostEncodingGap gap(String reason){return new ForgeBlockContent.HostEncodingGap(reason);}
}
