package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidStack;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.instance.MaterialContainer;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechLongDistanceProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;

/** 长距端点仅还原正常本地结构；Item公开库存是远端代理，本地残留只读并报价。 */
public final class GregTechLongDistanceBinding implements GregTechMetaBindings.Binding {
    public static final String TYPE="gregtech.common.tileentities.machines.long_distance.MTELongDistancePipelineFluid";
    public static final String ITEM_TYPE="gregtech.common.tileentities.machines.long_distance.MTELongDistancePipelineItem";
    private static final String BASE="gregtech.common.tileentities.machines.long_distance.MTELongDistancePipelineBase";
    private static final String HULL="gregtech.api.metatileentity.implementations.MTEBasicHull", NON_ELECTRIC=HULL+"NonElectric";
    private static final String TANK="gregtech.api.metatileentity.implementations.MTEBasicTank", TIERED="gregtech.api.metatileentity.implementations.MTETieredMachineBlock";
    private static final String META="gregtech.api.metatileentity.MetaTileEntity", COMMON="gregtech.api.metatileentity.CommonMetaTileEntity";
    private static final String PIPE="gregtech:gt.block.longdistancepipe";
    public static boolean item(Object prototype){return prototype!=null&&ITEM_TYPE.equals(prototype.getClass().getName());}
    public static boolean supported(Object prototype){return prototype!=null&&(TYPE.equals(prototype.getClass().getName())||item(prototype));}
    @Override public boolean probe(Object prototype){return supported(prototype);}
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition,Object meta)throws IOException{
        if(!item(definition.prototype()))return -1;
        return facts(definition).localInventory(meta==null?definition.prototype():meta,meta==null).length;
    }
    @Override public ForgeInventoryConstruction.Access localInventory(ForgeGregTechMachines.Definition definition,SemanticValue state,TileEntity tile,Object meta)throws IOException{
        if(!item(definition.prototype()))return null;
        try{if(!definition.matches(tile))throw gap("长距Item库存缺固定本地身份");}
        catch(ReflectiveOperationException failure){throw new IOException("长距Item库存身份读取失败",ForgeGregTechMachines.cause(failure));}
        return facts(definition).localAccess(meta);
    }
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition){return configurationAvailable(definition);}
    @Override public String localConfigurationProblem(ForgeGregTechMachines.Definition definition,SemanticValue state){return required(definition,state);}
    public static boolean configurationAvailable(ForgeGregTechMachines.Definition definition){return definition!=null&&supported(definition.prototype())&&definition.longDistanceFacts!=null&&definition.profiles.has(GregTechLongDistanceProfile.ID);}
    public static String required(ForgeGregTechMachines.Definition definition,SemanticValue state){
        if(!supported(definition.prototype()))return "";
        if(!configurationAvailable(definition))return "长距端点缺少固定本机事实或profile";
        state=definition.profiles.normalize(state);
        String problem=GregTechLongDistanceProfile.INSTANCE.validate(SemanticFields.get(SemanticFields.get(state,"profiles"),GregTechLongDistanceProfile.ID));
        return problem.isEmpty()?definition.longDistanceFacts.targetProblem(state):problem;
    }
    private static Facts facts(ForgeGregTechMachines.Definition definition)throws IOException{if(definition.longDistanceFacts==null)throw gap("长距端点缺固定本机事实");return definition.longDistanceFacts;}
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition,NBTTagCompound source,NBTTagCompound physical,int slots)throws IOException{
        Facts facts=facts(definition);facts.source(source,slots);return facts.value;
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition,SemanticValue value,Object meta)throws IOException{
        String invalid=GregTechLongDistanceProfile.INSTANCE.validate(value);if(!invalid.isEmpty())throw gap(invalid);
        Facts facts=facts(definition);if(!facts.medium.equals(SemanticFields.text(value,"medium")))throw gap("长距medium与固定成品类型不符");
        facts.shape(meta==null?definition.prototype():meta,meta==null);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition,SemanticValue value,Object meta)throws IOException{preflight(definition,value,meta);}
    @Override public void write(ForgeGregTechMachines.Definition definition,SemanticValue value,NBTTagCompound tag)throws IOException{preflight(definition,value,null);}
    @Override public void clearSource(GregTechMetaProfiles.Profile profile,NBTTagCompound tag){
        // 同TE的fresh来自当前现场，保原缓存；fullnew已由共同正式编码清源。不清缓存再凭目标补写。
    }
    static Facts bind(Object[] registry,int id,int metadata,Object prototype,String canonical,MaterialContainer.Key item){
        if(!supported(prototype))return null;
        try{return new Facts(registry,id,metadata,prototype,canonical,item);}
        catch(ReflectiveOperationException|IOException|LinkageError unavailable){org.apache.logging.log4j.LogManager.getLogger(GregTechLongDistanceBinding.class).warn("长距端点固定事实准入失败："+canonical+" #"+id,unavailable);return null;}
    }
    static final class Facts {
        final Object[] registry;final Object prototype;final int id,metadata,itemId,pipeItemId,pipeMetadata;final String canonical,itemName,pipeItemName,medium;final SemanticValue value;final boolean itemMedium;
        final Class<?> type,baseType;final Field registryField,tier,fluid;
        final Item item,pipeItem;final Block pipeBlock;
        final Method name,real,size,get,capacity,energy,steam,euCapacity,steamCapacity,electric,pipeMeta,base,baseMeta,baseId;
        Facts(Object[] registry,int id,int metadata,Object prototype,String canonical,MaterialContainer.Key itemKey)throws ReflectiveOperationException,IOException{
            this.registry=registry;this.prototype=prototype;this.metadata=metadata;this.canonical=canonical;type=prototype.getClass();
            itemMedium=item(prototype);medium=itemMedium?"item":"fluid";this.id=itemMedium?2701:2700;pipeMetadata=itemMedium?1:0;
            value=SemanticValue.properties(SemanticValue.property("medium",SemanticValue.text(medium)));
            if(id!=this.id||!("long.distance.pipeline."+medium).equals(canonical))throw gap("长距端点固定成品ID/canonical不符");
            ClassLoader loader=type.getClassLoader();Class<?> ancestor=type;
            for(String owner:new String[]{type.getName(),BASE,NON_ELECTRIC,HULL,TANK,TIERED,META,COMMON}){
                if(ancestor!=Class.forName(owner,false,loader)||ancestor!=Class.forName(owner,false,GregTechLongDistanceBinding.class.getClassLoader()))throw gap("长距端点父链/classSpace不符："+owner);ancestor=ancestor.getSuperclass();
            }
            Class<?> api=Class.forName("gregtech.api.GregTechAPI",false,loader);registryField=api.getField("METATILEENTITIES");
            int flags=registryField.getModifiers();if(registryField.getDeclaringClass()!=api||!Modifier.isPublic(flags)||!Modifier.isStatic(flags)||!Modifier.isFinal(flags)
                ||!registryField.getType().isArray()||!registryField.getType().getComponentType().getName().equals("gregtech.api.interfaces.metatileentity.IMetaTileEntity"))throw gap("长距端点原注册表声明变化");
            tier=type.getField("mTier");if(tier.getType()!=byte.class||!tier.getDeclaringClass().getName().equals(TIERED)||!Modifier.isPublic(tier.getModifiers())||!Modifier.isFinal(tier.getModifiers())||Modifier.isStatic(tier.getModifiers()))throw gap("长距端点tier声明不符");
            fluid=type.getField("mFluid");if(fluid.getType()!=FluidStack.class||!fluid.getDeclaringClass().getName().equals(TANK)||!Modifier.isPublic(fluid.getModifiers())||Modifier.isStatic(fluid.getModifiers())||Modifier.isFinal(fluid.getModifiers()))throw gap("长距端点继承mFluid声明变化");
            name=owned(type,"getMetaName",COMMON,String.class);real=owned(type,"getRealInventory",COMMON,ItemStack[].class);
            // Item的size/get/set均会checkTarget；只核最近声明，永不调用。实物只读Common.getRealInventory。
            size=itemMedium?null:GregTechInventoryAbi.size(type,COMMON);get=itemMedium?null:GregTechInventoryAbi.get(type,COMMON);
            if(itemMedium){GregTechInventoryAbi.size(type,ITEM_TYPE);GregTechInventoryAbi.get(type,ITEM_TYPE);GregTechInventoryAbi.set(type,ITEM_TYPE);}
            else GregTechInventoryAbi.set(type,META);
            owned(type,"saveNBTData",BASE,void.class,NBTTagCompound.class);owned(type,"loadNBTData",BASE,void.class,NBTTagCompound.class);owned(type,"initDefaultModes",COMMON,void.class,NBTTagCompound.class);
            capacity=owned(type,"getCapacity",HULL,int.class);euCapacity=owned(type,"maxEUStore",NON_ELECTRIC,long.class);steamCapacity=owned(type,"maxSteamStore",META,long.class);
            energy=owned(type,"getEUVar",META,long.class);steam=owned(type,"getSteamVar",META,long.class);electric=owned(type,"isElectric",NON_ELECTRIC,boolean.class);pipeMeta=owned(type,"getPipeMeta",type.getName(),int.class);
            owned(type,"isValidSlot",HULL,boolean.class,int.class);owned(type,"isFacingValid",HULL,boolean.class,ForgeDirection.class);
            Class<?> tileInterface=Class.forName("gregtech.api.interfaces.tileentity.IGregTechTileEntity",false,loader);
            owned(type,"allowPutStack",HULL,boolean.class,tileInterface,int.class,ForgeDirection.class,ItemStack.class);owned(type,"allowPullStack",HULL,boolean.class,tileInterface,int.class,ForgeDirection.class,ItemStack.class);
            // Fluid侧向fill/getTankInfo同样是远端代理；只核声明，不调用。
            if(!itemMedium){owned(type,"fill",TYPE,int.class,ForgeDirection.class,FluidStack.class,boolean.class);
                owned(type,"drain",TYPE,FluidStack.class,ForgeDirection.class,FluidStack.class,boolean.class);owned(type,"drain",TYPE,FluidStack.class,ForgeDirection.class,int.class,boolean.class);}
            base=owned(type,"getBaseMetaTileEntity",META,tileInterface);baseType=Class.forName("gregtech.api.metatileentity.BaseMetaTileEntity",false,loader);
            baseMeta=owned(baseType,"getMetaTileEntity",baseType.getName(),Class.forName("gregtech.api.interfaces.metatileentity.IMetaTileEntity",false,loader));baseId=owned(baseType,"getMetaTileID",baseType.getName(),int.class);
            itemName=itemKey.identity;Object nativeItem=Item.itemRegistry.getObject(itemName);
            if(!(nativeItem instanceof Item)||nativeItem.getClass()!=Class.forName("gregtech.common.blocks.ItemMachines",false,loader)||itemKey.damage!=this.id)throw gap("长距端点本机成品引用不符");
            item=(Item)nativeItem;itemId=Item.getIdFromItem(item);
            Object rawPipe=Block.blockRegistry.getObject(PIPE);if(!(rawPipe instanceof Block)||rawPipe.getClass()!=Class.forName("gregtech.api.items.BlockLongDistancePipe",false,loader))throw gap("长距原管块引用不符");
            pipeBlock=(Block)rawPipe;pipeItem=Item.getItemFromBlock(pipeBlock);pipeItemName=(String)Item.itemRegistry.getNameForObject(pipeItem);pipeItemId=Item.getIdFromItem(pipeItem);
            if(pipeItem==null||pipeItemName==null||pipeItem.getClass()!=Class.forName("gregtech.common.blocks.ItemLongDistancePipe",false,loader))throw gap("长距原管物品引用不符");
            shape(prototype,true);
        }
        void published()throws IOException{
            try{if(registryField.get(null)!=registry||registry.length<=id||registry[id]!=prototype||prototype.getClass()!=type||tier.getByte(prototype)!=1||!canonical.equals(call(name,prototype))
                ||Item.itemRegistry.getObject(itemName)!=item||Item.getItemById(itemId)!=item||!itemName.equals(Item.itemRegistry.getNameForObject(item))
                ||Block.blockRegistry.getObject(PIPE)!=pipeBlock||!PIPE.equals(Block.blockRegistry.getNameForObject(pipeBlock))||Item.getItemFromBlock(pipeBlock)!=pipeItem
                ||Item.itemRegistry.getObject(pipeItemName)!=pipeItem||Item.getItemById(pipeItemId)!=pipeItem)throw gap("长距端点固定注册、原型或成品/管块引用变化");}
            catch(IllegalAccessException failure){throw new IOException("长距固定事实读取失败",failure);}
        }
        ItemStack[] localInventory(Object value,boolean detached)throws IOException{
            published();try{
                if(value==null||value.getClass()!=type||tier.getByte(value)!=1||!canonical.equals(call(name,value))||(!itemMedium&&(Integer)call(size,value)!=1))throw gap("长距端点现场身份/tier/公开槽数变化");
                ItemStack[] slots=(ItemStack[])call(real,value);if(slots==null||slots.length!=1||(!itemMedium&&call(get,value,0)!=slots[0]))throw gap("长距端点本地普通库存不再是一槽");
                if((Integer)call(capacity,value)!=2000||(Long)call(euCapacity,value)!=0||(Long)call(steamCapacity,value)!=0||!Boolean.FALSE.equals(call(electric,value))||(Integer)call(pipeMeta,value)!=pipeMetadata)throw gap("长距端点额定能力变化");
                Object carrier=call(base,value);if(carrier==null||carrier.getClass()!=baseType||call(baseMeta,carrier)!=value||(Integer)call(baseId,carrier)!=id)throw gap("长距端点载体与原MTE引用变化");
                TileEntity tile=(TileEntity)carrier;
                if(tile.getWorldObj()==null){if(!detached)throw gap("长距现场没有服务端世界");}
                else if(tile.getWorldObj().isRemote||tile.getWorldObj().getTileEntity(tile.xCoord,tile.yCoord,tile.zCoord)!=tile||tile.getWorldObj().getBlockMetadata(tile.xCoord,tile.yCoord,tile.zCoord)!=metadata)throw gap("长距现场世界/metadata引用变化");
                return slots;
            }catch(IllegalAccessException failure){throw new IOException("长距本地形状读取失败",failure);}
        }
        void shape(Object value,boolean detached)throws IOException{
            ItemStack[] slots=localInventory(value,detached);
            if(itemMedium&&slots[0]!=null)throw gap("长距Item本地残留物品保留，缺少正常玩家本地库存恢复入口");
            try{if(fluid.get(value)!=null)throw gap("长距端点继承mFluid非空，缺少正常本地流体恢复入口");}
            catch(IllegalAccessException failure){throw new IOException("长距本地持液读取失败",failure);}
            if((Long)call(energy,value)!=0||(Long)call(steam,value)!=0)throw gap("长距非电端点保留异常raw能源，缺少正常恢复入口");
        }
        void source(NBTTagCompound source,int slots)throws IOException{
            published();if(slots!=1)throw gap("长距端点来源须声明真实本地一槽");
            // 四根cache只认raw归属，不解析历史；本地残留仍由共同InventoryCapture保留已知报价。
            if(itemMedium&&source.hasKey("Inventory",9)&&source.getTagList("Inventory",10).tagCount()!=0)throw gap("长距Item本地物品没有正常恢复入口，保留来源与已知报价");
            if(source.hasKey("mFluid"))throw gap("长距端点继承mFluid资料保留，缺少正常本地流体恢复入口");
            for(String field:new String[]{"mStoredEnergy","mStoredSteam"})if(source.hasKey(field)&&(!source.hasKey(field,4)||source.getLong(field)!=0))throw gap("长距非电端点来源能源须为LONG0："+field);
        }
        String targetProblem(SemanticValue state){
            if(!medium.equals(SemanticFields.text(SemanticFields.get(SemanticFields.get(state,"profiles"),GregTechLongDistanceProfile.ID),"medium")))return "长距medium与固定成品类型不符";
            SemanticValue inventory=SemanticFields.get(state,"inventory");if(inventory!=null&&SemanticFields.integer(inventory,"slots",-1)!=1)return "长距端点只拥有真实本地slot0";
            if(itemMedium&&inventory!=null){SemanticValue items=SemanticFields.get(inventory,"items");
                if(items!=null&&(items.type!=SemanticValue.Type.LIST||!items.list().isEmpty()))return "长距Item本地物品没有正常恢复入口，保留来源与已知报价";}
            SemanticValue resources=SemanticFields.get(state,"resources");if(resources!=null){
                if(resources.type!=SemanticValue.Type.PROPERTIES)return "长距端点资源不是compound";
                for(Map.Entry<String,SemanticValue> entry:resources.propertyValues().entrySet()){
                    String key=entry.getKey();SemanticValue value=entry.getValue();
                    if((key.equals("stored_energy")||key.equals("stored_steam"))&&value.type==SemanticValue.Type.LONG&&value.bits()==0)continue;
                    if(key.equals("fluids")&&value.type==SemanticValue.Type.PROPERTIES&&value.propertyValues().isEmpty())continue;
                    return "长距端点无本地流体/能源恢复能力："+key;
                }
            }
            return "";
        }
        ForgeInventoryConstruction.Access localAccess(final Object meta)throws IOException{
            if(!itemMedium)throw gap("仅长距Item需要绕开公开远端库存代理");
            localInventory(meta,false);
            return new ForgeInventoryConstruction.Access(){
                private ItemStack[] slots(){try{return localInventory(meta,false);}catch(IOException failure){throw new IllegalStateException("长距Item本地库存事实变化",failure);}}
                private void slot(int slot){if(slot!=0)throw new IndexOutOfBoundsException("长距Item仅有本地slot0");}
                public int size(){return slots().length;}
                public ItemStack get(int index){slot(index);ItemStack stack=slots()[index];return stack==null?null:stack.copy();}
                // 本地槽缺正常玩家写入入口；仅交普通库存观察完整key/count，不凭数组存在创造writer。
                public boolean accepts(int index,ItemStack stack){slot(index);slots();return false;}
                public int limit(int index,ItemStack stack){slot(index);slots();return 0;}
                public void set(int index,ItemStack stack){slot(index);slots();throw new IllegalStateException("长距Item本地物品没有正常恢复入口");}
            };
        }
        NBTTagCompound retained(Object meta)throws IOException{
            Object carrier=call(base,meta);NBTTagCompound data=new NBTTagCompound();((TileEntity)carrier).writeToNBT(data);
            // 共同玩家设置可改变；cache随合法改朝向触发的原block-update失效，不反复强写。
            for(String key:new String[]{"mFacing","mColor","mWorks","target","target.x","target.y","target.z"})data.removeTag(key);
            return data;
        }
    }
    public static final class ConfigurationGuard {
        private final Facts facts;private final Object meta;private final ItemStack[] slots;private final NBTTagCompound retained;
        private ConfigurationGuard(Facts facts,Object meta)throws IOException{this.facts=facts;this.meta=meta;facts.shape(meta,false);slots=(ItemStack[])call(facts.real,meta);retained=facts.retained(meta);}
        public void verify()throws IOException{facts.shape(meta,false);if(call(facts.real,meta)!=slots||!retained.equals(facts.retained(meta)))throw new IOException("长距本地配置改变原MTE、库存、附件、归属或其它状态");}
    }
    public static ConfigurationGuard configurationGuard(ForgeGregTechMachines.Definition definition,Object meta)throws IOException{return new ConfigurationGuard(facts(definition),meta);}
    static void verifyRestored(ForgeGregTechMachines.Definition definition,Object meta,SemanticValue state,boolean detached)throws IOException{
        facts(definition).shape(meta,detached);
        SemanticValue expected=SemanticFields.get(state,"inventory");
        if(expected!=null){NBTTagCompound data=new NBTTagCompound();((TileEntity)call(facts(definition).base,meta)).writeToNBT(data);
            SemanticValue actual=club.heiqi.qz_architect.platform.forge.content.InventoryCapture.integerSlots(data,"Inventory","IntSlot",1);
            if(!expected.equals(actual))throw new IOException("长距端点本地slot0完整物品读回不符");}
    }
    private static Method owned(Class<?> type,String method,String owner,Class<?> result,Class<?>...arguments)throws ReflectiveOperationException,IOException{
        Method value=type.getMethod(method,arguments);if(!value.getDeclaringClass().getName().equals(owner)||value.getReturnType()!=result||!Modifier.isPublic(value.getModifiers())||Modifier.isStatic(value.getModifiers()))throw gap("长距公开ABI最近声明不符："+method);return value;
    }
    private static Object call(Method method,Object target,Object...arguments)throws IOException{try{return method.invoke(target,arguments);}catch(ReflectiveOperationException|RuntimeException failure){throw new IOException("长距只读本机ABI调用失败："+method.getName(),ForgeGregTechMachines.cause(failure));}}
    private static ForgeBlockContent.HostEncodingGap gap(String message){return new ForgeBlockContent.HostEncodingGap(message);}
}
