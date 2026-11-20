package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.fluids.FluidStack;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.instance.MaterialContainer;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechLongDistanceProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.construction.ForgeInventoryConstruction;

/** 固定长距端点的本地存量和同格操作，配对由 GT 原生管网维护。 */
public final class GregTechLongDistanceBinding implements GregTechMetaBindings.Binding {
    public static final String TYPE="gregtech.common.tileentities.machines.long_distance.MTELongDistancePipelineFluid";
    public static final String ITEM_TYPE="gregtech.common.tileentities.machines.long_distance.MTELongDistancePipelineItem";
    private static final String HULL="gregtech.api.metatileentity.implementations.MTEBasicHull", NON_ELECTRIC=HULL+"NonElectric";
    private static final String TANK="gregtech.api.metatileentity.implementations.MTEBasicTank", TIERED="gregtech.api.metatileentity.implementations.MTETieredMachineBlock";
    private static final String META="gregtech.api.metatileentity.MetaTileEntity", COMMON="gregtech.api.metatileentity.CommonMetaTileEntity";
    private static final String PIPE="gregtech:gt.block.longdistancepipe";
    private static final String NATIVE_BASE="gregtech.common.tileentities.machines.long_distance.MTELongDistancePipelineBase";
    private static final GregTechConfiguration.Declaration CONFIGURATION = new GregTechConfiguration.Declaration(
        Collections.singleton(GregTechLongDistanceProfile.ID), Arrays.asList("facing", "color", "work_allowed"),
        true, EnumSet.allOf(GregTechConfiguration.Role.class));
    public static boolean item(Object prototype){return prototype!=null&&ITEM_TYPE.equals(prototype.getClass().getName());}
    public static boolean supported(Object prototype){return prototype!=null&&(TYPE.equals(prototype.getClass().getName())||item(prototype));}
    @Override public boolean probe(Object prototype){return supported(prototype);}
    @Override public int captureInventorySlots(ForgeGregTechMachines.Definition definition,Object meta)throws IOException{
        return facts(definition).localInventory(meta==null?definition.prototype():meta,meta==null).length;
    }
    @Override public ForgeInventoryConstruction.Access localInventory(ForgeGregTechMachines.Definition definition,SemanticValue state,TileEntity tile,Object meta)throws IOException{
        Facts facts = facts(definition);
        if (facts.liveCarrier(meta) != tile) throw gap("长距端点库存缺固定本地身份");
        return facts.itemMedium ? facts.localAccess(meta) : new GregTechInventoryAccess(tile, meta, definition, Collections.emptySet());
    }
    @Override public GregTechConfiguration.Declaration configurationDeclaration() { return CONFIGURATION; }
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition){return configurationAvailable(definition);}
    @Override public boolean localFluidSource(ForgeGregTechMachines.Definition definition, String root) { return "mFluid".equals(root); }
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
        Facts facts=facts(definition);facts.source(definition,source,slots);return facts.value;
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition,SemanticValue value,Object meta)throws IOException{
        String invalid=GregTechLongDistanceProfile.INSTANCE.validate(value);if(!invalid.isEmpty())throw gap(invalid);
        Facts facts=facts(definition);if(!facts.medium.equals(SemanticFields.text(value,"medium")))throw gap("长距medium与固定成品类型不符");
        if (meta == null) facts.shape(definition.prototype(), true);
        else {
            facts.inspectLocal(meta, false);
            FluidStack held = facts.localFluid(meta);
            if (held != null && (held.getFluid() == null || held.amount < 0
                || definition.fluidFacts().fluid(held.getFluid().getName()) != held.getFluid()))
                throw gap("长距端点本地持液不属于固定命名流体");
            facts.requireNoActivePair(meta);
        }
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition,SemanticValue value,Object meta)throws IOException{preflight(definition,value,meta);}
    @Override public void write(ForgeGregTechMachines.Definition definition,SemanticValue value,NBTTagCompound tag)throws IOException{preflight(definition,value,null);}
    @Override public void preflightReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile,
        Object meta, GregTechConfiguration.Role role) throws IOException {
        if (meta == null) return; // 未绑定 MTE 的载体沿共同初始化资格。
        Facts facts = facts(definition);
        facts.shape(meta, role != GregTechConfiguration.Role.EXISTING_LOAD);
        if (role == GregTechConfiguration.Role.EXISTING_LOAD) facts.requireNoActivePair(meta);
    }
    @Override public void preflightCarrierRemoval(ForgeGregTechMachines.Definition definition, TileEntity tile) throws IOException {
        Facts facts = facts(definition);
        if (tile == null || tile.getClass() != facts.baseType) throw gap("长距端点离场缺固定载体");
        Object meta = call(facts.baseMeta, tile);
        facts.shape(meta, false);
        facts.requireNoActivePair(meta);
    }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile,NBTTagCompound tag){
        // 此入口只服务会新建 MTE 的原生 load。旧缓存不随新实例重放，同 MTE 的 setter 保持原生行为。
        for (String root : profile.sourceFields()) tag.removeTag(root);
    }
    static Facts bind(Object[] registry,int id,int metadata,Object prototype,String canonical,MaterialContainer.Key item){
        if(!supported(prototype))return null;
        try{return new Facts(registry,id,metadata,prototype,canonical,item);}
        catch(ReflectiveOperationException|IOException|LinkageError unavailable){ GregTechAbi.expectedFailure(unavailable);org.apache.logging.log4j.LogManager.getLogger(GregTechLongDistanceBinding.class).warn("长距端点固定事实准入失败："+canonical+" #"+id,unavailable);return null;}
    }
    static final class Facts {
        final Object[] registry;final Object prototype;final int id,metadata,itemId,pipeItemId,pipeMetadata;final String canonical,itemName,pipeItemName,medium;final SemanticValue value;final boolean itemMedium;
        final Class<?> type,baseType;final Field registryField,tier,fluid,target,sender;
        final Item item,pipeItem;final Block pipeBlock;
        final Method name,real,size,get,capacity,energy,steam,euCapacity,steamCapacity,electric,pipeMeta,base,baseMeta,baseId,dead;
        Facts(Object[] registry,int id,int metadata,Object prototype,String canonical,MaterialContainer.Key itemKey)throws ReflectiveOperationException,IOException{
            this.registry=registry;this.prototype=prototype;this.metadata=metadata;this.canonical=canonical;type=prototype.getClass();
            itemMedium=item(prototype);medium=itemMedium?"item":"fluid";this.id=itemMedium?2701:2700;pipeMetadata=itemMedium?1:0;
            value=SemanticValue.properties(SemanticValue.property("medium",SemanticValue.text(medium)));
            if(id!=this.id||!("long.distance.pipeline."+medium).equals(canonical))throw gap("长距端点固定成品ID/canonical不符");
            ClassLoader loader=type.getClassLoader();
            Class<?> api=Class.forName("gregtech.api.GregTechAPI",false,loader);
            registryField=staticField(api,"METATILEENTITIES",api.getName(),nativeClass("[Lgregtech.api.interfaces.metatileentity.IMetaTileEntity;",loader));
            tier=field(type,"mTier",TIERED,byte.class);
            fluid=field(type,"mFluid",TANK,FluidStack.class);
            Class<?> endpoint = nativeClass(NATIVE_BASE, loader);
            target = pairingField(endpoint, "mTarget", false);
            sender = pairingField(endpoint, "mSender", true);
            dead = method(type, "isDead", NATIVE_BASE, boolean.class);
            name=method(type,"getMetaName",COMMON,String.class);real=method(type,"getRealInventory",COMMON,ItemStack[].class);
            // Item的size/get/set会checkTarget，实物仅消费Common.getRealInventory。
            size=itemMedium?null:GregTechInventoryAbi.size(type,COMMON);get=itemMedium?null:GregTechInventoryAbi.get(type,COMMON);
            capacity=method(type,"getCapacity",HULL,int.class);euCapacity=method(type,"maxEUStore",NON_ELECTRIC,long.class);steamCapacity=method(type,"maxSteamStore",META,long.class);
            energy=method(type,"getEUVar",META,long.class);steam=method(type,"getSteamVar",META,long.class);electric=method(type,"isElectric",NON_ELECTRIC,boolean.class);pipeMeta=method(type,"getPipeMeta",type.getName(),int.class);
            Class<?> tileInterface=Class.forName("gregtech.api.interfaces.tileentity.IGregTechTileEntity",false,loader);
            base=method(type,"getBaseMetaTileEntity",META,tileInterface);baseType=Class.forName("gregtech.api.metatileentity.BaseMetaTileEntity",false,loader);
            baseMeta=method(baseType,"getMetaTileEntity",baseType.getName(),Class.forName("gregtech.api.interfaces.metatileentity.IMetaTileEntity",false,loader));baseId=method(baseType,"getMetaTileID",baseType.getName(),int.class);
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
        TileEntity liveCarrier(Object meta) throws IOException {
            localInventory(meta, false);
            return (TileEntity) call(base, meta);
        }
        ItemStack[] inspectLocal(Object meta, boolean detached) throws IOException {
            ItemStack[] slots = localInventory(meta, detached);
            if ((Long) call(energy, meta) != 0 || (Long) call(steam, meta) != 0)
                throw gap("长距非电端点保留异常raw能源，缺少正常恢复入口");
            return slots;
        }
        FluidStack localFluid(Object meta) throws IOException { return (FluidStack) read(fluid, meta); }
        void shape(Object meta, boolean detached) throws IOException {
            ItemStack[] slots = inspectLocal(meta, detached);
            if (itemMedium && slots[0] != null) throw gap("长距Item本地残留物品只支持原MTE保留，不能重载或移除");
            if (localFluid(meta) != null) throw gap("长距端点本地持液只支持原MTE保留，不能重载或移除");
        }
        void source(ForgeGregTechMachines.Definition definition, NBTTagCompound source, int slots) throws IOException {
            published();
            if (slots != 1) throw gap("长距端点来源须声明真实本地一槽");
            // 正常保存的实物留给共同库存/流体读取器，复用其完整资料和报价。
            if (source.hasKey("mFluid")) {
                NBTTagCompound held = source.getCompoundTag("mFluid");
                if (!source.hasKey("mFluid", 10) || !held.hasKey("FluidName", 8) || held.getString("FluidName").isEmpty()
                    || !held.hasKey("Amount", 3) || held.getInteger("Amount") < 0 || held.hasKey("Tag") && !held.hasKey("Tag", 10))
                    throw gap("长距端点本地持液资料不完整，保留原来源");
                definition.fluidFacts().fluid(held.getString("FluidName"));
            }
            for (String field : new String[] {"mStoredEnergy", "mStoredSteam"})
                if (source.hasKey(field) && (!source.hasKey(field, 4) || source.getLong(field) != 0))
                    throw gap("长距非电端点来源能源须为LONG0：" + field);
        }
        void requireNoActivePair(Object meta) throws IOException {
            World world = ((TileEntity) call(base, meta)).getWorldObj();
            if (world == null) return;
            // checkTarget/debug 会扫管并认领对端；只读取原生已经建立的双向关系。
            Object receiver = read(target, meta);
            if (livePeer(meta, receiver, world) && read(sender, receiver) == meta)
                throw gap("长距发送端存在活动配对，须先通过原生管网解除配对");
            Object origin = read(sender, meta);
            if (livePeer(meta, origin, world) && read(target, origin) == meta)
                throw gap("长距接收端存在活动配对，须先通过原生管网解除配对");
        }
        private boolean livePeer(Object meta, Object peer, World world) throws IOException {
            if (peer == null || peer == meta || peer.getClass() != type || Boolean.TRUE.equals(call(dead, peer))) return false;
            Object carrier = call(base, peer);
            if (carrier == null || carrier.getClass() != baseType || call(baseMeta, carrier) != peer || (Integer) call(baseId, carrier) != id) return false;
            TileEntity tile = (TileEntity) carrier;
            return tile.getWorldObj() == world && world.blockExists(tile.xCoord, tile.yCoord, tile.zCoord);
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
        private ConfigurationGuard(Facts facts, Object meta) throws IOException {
            this.facts = facts;
            this.meta = meta;
            slots = facts.inspectLocal(meta, false);
            facts.requireNoActivePair(meta);
            retained = (NBTTagCompound) facts.retained(meta).copy();
        }
        public void verify() throws IOException {
            if (facts.inspectLocal(meta, false) != slots || !retained.equals(facts.retained(meta)))
                throw new IOException("长距本地配置改变原MTE、库存、持液、附件、归属或其它状态");
        }
    }
    public static ConfigurationGuard configurationGuard(ForgeGregTechMachines.Definition definition,Object meta)throws IOException{return new ConfigurationGuard(facts(definition),meta);}
    static void verifyRestored(ForgeGregTechMachines.Definition definition,Object meta,SemanticValue state,boolean detached)throws IOException{
        facts(definition).shape(meta,detached);
        SemanticValue expected=SemanticFields.get(state,"inventory");
        if(expected!=null){NBTTagCompound data=new NBTTagCompound();((TileEntity)call(facts(definition).base,meta)).writeToNBT(data);
            SemanticValue actual=club.heiqi.qz_architect.platform.forge.content.InventoryCapture.integerSlots(data,"Inventory","IntSlot",1);
            if(!expected.equals(actual))throw new IOException("长距端点本地slot0完整物品读回不符");}
    }
    private static Field pairingField(Class<?> owner, String name, boolean isVolatile) throws ReflectiveOperationException, IOException {
        Field field = owner.getDeclaredField(name);
        int flags = field.getModifiers();
        if (field.getType() != owner || !Modifier.isProtected(flags) || Modifier.isStatic(flags)
            || Modifier.isVolatile(flags) != isVolatile) throw gap("长距配对缓存字段ABI不符：" + name);
        field.setAccessible(true);
        return field;
    }
    private static ForgeBlockContent.HostEncodingGap gap(String message){return new ForgeBlockContent.HostEncodingGap(message);}
}
