package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.fluids.FluidStack;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.material.MaterialDemand;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechFluidMaterials;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHatchProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMultiInputProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 四个持久槽是一份布局和一个INSTALL；只经原GUI逐槽wrapper填入已预扣正差量。 */
public final class GregTechMultiInputBinding implements GregTechMetaBindings.Binding {
    private final AppearanceFacts appearance; private final Throwable appearanceFailure;
    public GregTechMultiInputBinding() { appearance = null; appearanceFailure = null; }
    private GregTechMultiInputBinding(Object prototype) {
        AppearanceFacts fixed = null; Throwable sourceFailure = null;
        try { fixed = new AppearanceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | LinkageError failure) { sourceFailure = GregTechAbi.expectedFailure(failure); }
        appearance = fixed; appearanceFailure = sourceFailure;
    }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return supported(prototype) ? new GregTechMultiInputBinding(prototype) : null; }
    private static AppearanceFacts source(GregTechMetaBindings.Snapshot profiles) throws IOException {
        GregTechMetaBindings.Binding binding = profiles.binding(GregTechMultiInputProfile.ID);
        if (!(binding instanceof GregTechMultiInputBinding)) throw gap("MultiInput缺少所属固定 Binding");
        GregTechMultiInputBinding own = (GregTechMultiInputBinding) binding;
        if (own.appearance == null) throw GregTechAbi.expectedGap("MultiInput外观来源不可用", own.appearanceFailure); return own.appearance;
    }
    public static int requireAppearance(ForgeGregTechMachines.Definition definition) throws IOException {
        AppearanceFacts fixed = source(definition.profiles); fixed.definition(definition); return fixed.tierValue;
    }
    @Override public GregTechResourceOperations.LocalAction localResourceAction(ForgeGregTechMachines.Definition definition) {
        if (definition.multiInput == null) return null;
        return club.heiqi.qz_architect.gtnh.forge.construction.GregTechMultiFluidConstruction.action();
    }
    public static final String TYPE="gregtech.api.metatileentity.implementations.MTEHatchMultiInput", HUMONGOUS="gregtech.api.metatileentity.implementations.MTEHatchQuadrupleHumongous";
    private static final String COMMON="gregtech.api.metatileentity.CommonMetaTileEntity",META="gregtech.api.metatileentity.MetaTileEntity";
    private static final String INPUT=GregTechHatchBindings.INPUT,HATCH="gregtech.api.metatileentity.implementations.MTEHatch",BASIC="gregtech.api.metatileentity.implementations.MTEBasicTank",TIERED="gregtech.api.metatileentity.implementations.MTETieredMachineBlock";
    private static final Set<Integer> HIDDEN=Collections.unmodifiableSet(new java.util.LinkedHashSet<>(Arrays.asList(0,1,2,3)));
    public static boolean supportedType(String type){return TYPE.equals(type)||HUMONGOUS.equals(type);}
    public static boolean supported(Object prototype){return prototype!=null&&supportedType(prototype.getClass().getName());}
    @Override public boolean probe(Object prototype){return supported(prototype);}
    @Override public Set<Integer> hiddenInventorySlots(ForgeGregTechMachines.Definition definition){return HIDDEN;}
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition,NBTTagCompound source,NBTTagCompound physical,int slots)throws IOException {
        if(definition.multiInput==null)throw gap("MultiInput缺少固定四槽ABI");
        String problem=definition.multiInput.sourceProblem(source,slots);if(!problem.isEmpty())throw gap(problem);
        return GregTechMultiInputProfile.values();
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition,SemanticValue values,Object meta)throws IOException {
        String problem=GregTechMultiInputProfile.INSTANCE.validate(values);if(!problem.isEmpty())throw gap(problem);
        if(definition.multiInput==null)throw gap("MultiInput缺少固定四槽Store");
        definition.multiInput.shape(meta==null?definition.prototype():meta);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition,SemanticValue values,Object meta)throws IOException {preflight(definition,values,meta);}
    @Override public void write(ForgeGregTechMachines.Definition definition,SemanticValue values,NBTTagCompound tag)throws IOException {preflight(definition,values,null);projectInventory(tag);}
    public static String required(ForgeGregTechMachines.Definition definition,SemanticValue state) {
        if(!supported(definition.prototype()))return "";
        if(definition.multiInput==null||!definition.profiles.has(GregTechMultiInputProfile.ID)||GregTechMetaProfiles.values(state,GregTechMultiInputProfile.ID)==null)return "MultiInput需要固定四槽事实及明确layout";
        String problem=GregTechMultiInputProfile.INSTANCE.validate(GregTechMetaProfiles.values(state,GregTechMultiInputProfile.ID));if(!problem.isEmpty())return problem;
        SemanticValue inventory=SemanticFields.get(state,"inventory"),items=SemanticFields.get(inventory,"items");
        if(inventory!=null&&(SemanticFields.integer(inventory,"slots",-1)!=4||items==null||items.type!=SemanticValue.Type.LIST||!items.list().isEmpty()))return "MultiInput原四物品格均为非实物槽，正式库存应保总槽4且为空";
        return "";
    }
    static void projectInventory(NBTTagCompound data){data.setTag("Inventory",new NBTTagList());}
    static Store bind(Object[] registry,int id,Object prototype,String canonical,GregTechMetaBindings.Snapshot profiles,GregTechFluidFacts fluids){
        if(!supported(prototype))return null;try{AppearanceFacts fixed=source(profiles);fixed.publication(registry,id,prototype,canonical);return new Store(new Facts(fixed),profiles,fluids);}catch(ReflectiveOperationException|IOException unavailable){ GregTechAbi.expectedFailure(unavailable);return null;}
    }
    private static class AppearanceFacts extends GregTechHatchBindings.AppearanceFacts {
        final boolean humongous;
        AppearanceFacts(Object prototype)throws ReflectiveOperationException,IOException {
            super(prototype); humongous = HUMONGOUS.equals(type.getName());
            int ordinal = id == 200 ? 1 : id >= 710 && id <= 718 ? id - 708 : id == 719 ? 11 : -1;
            if (ordinal < 1 || humongous != (id == 719) || !String.format(java.util.Locale.ROOT, "hatch.multi.input.tier.%02d", ordinal).equals(canonical)
                || tierValue != (humongous ? 13 : ordinal + 3)) throw gap("MultiInput来源不属已核四槽成品");
        }
        AppearanceFacts(AppearanceFacts fixed) { super(fixed); humongous = fixed.humongous; }
    }
    private static final class Facts extends AppearanceFacts {
        final int capacity; final Class<?> wrapperType; final Field capacityField;
        final Item display;final int displayId;final String displayName;
        final Method stored,at,tanks,size,realInventory,save,cap,capacityPerTank,maxType,wrapperFluid,wrapperCapacity,wrapperFill,base,baseMeta,baseId,canFill,steam,energy;
        Facts(AppearanceFacts source)throws ReflectiveOperationException,IOException {
            super(source);
            capacityPerTank=method(type,"getCapacityPerTank",humongous?HUMONGOUS:INPUT,int.class,int.class,int.class);
            capacityField=field(type,"mCapacityPer",TYPE,int.class);capacity=capacityField.getInt(prototype);
            if(capacity<=0||capacity!=(Integer)call(capacityPerTank,prototype,tierValue,4))throw gap("MultiInput每槽容量与所属原生方法不符");
            stored=method(type, "getStoredFluid", TYPE, FluidStack[].class);at=method(type, "getFluid", TYPE, FluidStack.class, int.class);
            cap=method(type, "getCapacity", TYPE, int.class);maxType=method(type, "getMaxType", TYPE, int.class);
            save=method(type, "saveNBTData", TYPE, void.class, NBTTagCompound.class);
            realInventory=method(type, "getRealInventory", COMMON, ItemStack[].class);size=GregTechInventoryAbi.size(type,COMMON);
            steam=method(type, "getSteamVar", META, long.class);energy=method(type, "getEUVar", META, long.class);canFill=method(type, "canTankBeFilled", INPUT, boolean.class);
            Class<?> tile=Class.forName("gregtech.api.metatileentity.BaseMetaTileEntity",false,type.getClassLoader());
            base=method(type, "getBaseMetaTileEntity", META, Class.forName("gregtech.api.interfaces.tileentity.IGregTechTileEntity",false,type.getClassLoader()));
            baseMeta=method(tile, "getMetaTileEntity", tile.getName(), Class.forName("gregtech.api.interfaces.metatileentity.IMetaTileEntity",false,type.getClassLoader()));baseId=method(tile, "getMetaTileID", tile.getName(), int.class);
            Class<?> tankType=Class.forName("com.cleanroommc.modularui.utils.fluid.FluidStackTank",false,type.getClassLoader());wrapperType=Class.forName(TYPE+"$1",false,type.getClassLoader());
            if(wrapperType.getSuperclass()!=tankType)throw gap("MultiInput逐槽wrapper父类变化");
            tanks=method(type, "getFluidTanks", TYPE, Array.newInstance(tankType,0).getClass());

            // 原匿名类本身非public；经public父类Method作正常虚调用，仍dispatch到原override及markDirty，不私反射。
            wrapperFill=method(tankType, "fill", tankType.getName(), int.class, FluidStack.class, boolean.class);
            wrapperFluid=method(wrapperType, "getFluid", tankType.getName(), FluidStack.class);wrapperCapacity=method(wrapperType, "getCapacity", tankType.getName(), int.class);
            Class<?> list=Class.forName("gregtech.api.enums.ItemList",false,type.getClassLoader());display=(Item)call(method(list, "getItem", list.getName(), Item.class),list.getField("Display_Fluid").get(null));
            if(display==null)throw gap("MultiInput原派生显示物品不可用");displayId=Item.getIdFromItem(display);displayName=(String)Item.itemRegistry.getNameForObject(display);if(displayName==null)throw gap("MultiInput派生显示物品缺注册名");
            shape(prototype);
        }
        void shape(Object value)throws IOException {
            try{if(registryField.get(null)!=registry||id<0||id>=registry.length||registry[id]!=prototype||value==null||value.getClass()!=type||tier.getByte(value)!=tierValue||!canonical.equals(call(name,value))||capacityField.getInt(value)!=capacity||(Integer)call(capacityPerTank,value,tierValue,4)!=capacity||(Integer)call(cap,value)!=capacity||(Integer)call(maxType,value)!=4||(Integer)call(size,value)!=4||Item.getItemById(displayId)!=display||Item.itemRegistry.getObject(displayName)!=display)throw gap("MultiInput固定身份/tier/四槽/容量事实变化");}
            catch(IllegalAccessException failure){throw new IOException("MultiInput公开字段读取失败",failure);}
            ItemStack[] items=(ItemStack[])call(realInventory,value);if(items==null||items.length!=4)throw gap("MultiInput原底层库存不是四槽");
            for(ItemStack item:items)if(item!=null&&item.getItem()!=display)throw gap("MultiInput非物理槽含未知物品，保留原资料");
            FluidStack[] fluids=(FluidStack[])call(stored,value);Object wrappers=call(tanks,value);
            if(fluids==null||fluids.length!=4||wrappers==null||Array.getLength(wrappers)!=4)throw gap("MultiInput原存量/包装器数组不是四项");
            for(int i=0;i<4;i++){Object wrapper=Array.get(wrappers,i);if(value==prototype){if(wrapper!=null||fluids[i]!=null)throw gap("MultiInput原型须四null包装器/空存量");}
                else if(wrapper==null||wrapper.getClass()!=wrapperType||(Integer)call(wrapperCapacity,wrapper)!=capacity||call(wrapperFluid,wrapper)!=fluids[i])throw gap("MultiInput现场包装器身份/容量/槽映射不符");}
            if(value!=prototype){Object tile=call(base,value);if(tile==null||call(baseMeta,tile)!=value||(Integer)call(baseId,tile)!=id)throw gap("MultiInput现场载体与MTE身份不符");}
            if((Long)call(steam,value)!=0||(Long)call(energy,value)!=0)throw gap("MultiInput四流体动作保留非零EU/蒸汽");
        }
    }
    public static final class Store {
        private final Facts facts;private final GregTechMetaBindings.Snapshot profiles;private final GregTechFluidFacts fluids;
        private Store(Facts facts,GregTechMetaBindings.Snapshot profiles,GregTechFluidFacts fluids){this.facts=facts;this.profiles=profiles;this.fluids=fluids;}
        Store withProfiles(GregTechMetaBindings.Snapshot profiles,GregTechFluidFacts fluids){return new Store(facts,profiles,fluids);}
        public int capacity(){return facts.capacity;}
        public void shape(Object meta)throws IOException{facts.shape(meta);}
        public String sourceProblem(NBTTagCompound source,int slots)throws IOException {
            if(slots!=4)return "MultiInput来源应保持四个非物理物品格";
            if(!source.hasKey("Inventory",9))return "MultiInput来源缺完整Inventory列表";NBTTagList items=(NBTTagList)source.getTag("Inventory");
            if(items.tagCount()>0&&items.func_150303_d()!=10)return "MultiInput Inventory不是compound列表";boolean[] seen=new boolean[4];
            for(int n=0;n<items.tagCount();n++){NBTTagCompound item=items.getCompoundTagAt(n);if(!item.hasKey("IntSlot",3))return "MultiInput来源物品下标不是INT";int slot=item.getInteger("IntSlot");
                if(slot<0||slot>=4||seen[slot])return "MultiInput来源有越界或重复物品下标";seen[slot]=true;if(!item.hasKey("id",2)||Item.getItemById(item.getShort("id"))!=facts.display)return "MultiInput非物理槽含未知原物品";}
            return "";
        }
        public void require(SemanticValue state)throws IOException {
            String problem=GregTechMultiInputBinding.requiredLayout(state,profiles);if(!problem.isEmpty())throw gap(problem);
            for(String key:new String[]{"stored_energy","stored_steam"}){SemanticValue value=GregTechMetaResources.resource(state,key);if(value!=null&&(value.type!=SemanticValue.Type.LONG||value.bits()!=0))throw gap("MultiInput只支持无EU/蒸汽四流体资源");}
            SemanticValue resources=fluidState(state);problem=GregTechMetaResources.fluidsProblem(resources);if(!problem.isEmpty())throw gap(problem);
            for(String slot:resources.propertyValues().keySet()){if(GregTechMultiInputProfile.index(slot)<0)throw gap("MultiInput未知正式流体槽："+slot);FluidStack stack=desired(SemanticFields.get(resources,slot));if(stack.amount>facts.capacity)throw gap("MultiInput目标超过每槽容量");}
        }
        private FluidStack desired(SemanticValue value)throws IOException {if(value==null)return null;return fluids.stack(GregTechFluidMaterials.decode(new MaterialDemand.Row(GregTechFluidMaterials.ID,0,1,GregTechFluidMaterials.data(value))),SemanticFields.integer(value,"amount",-1));}
        public SemanticValue read(Object meta)throws IOException {
            facts.shape(meta);FluidStack[] raw=(FluidStack[])call(facts.stored,meta);SemanticValue result=SemanticValue.properties();NBTTagCompound saved=new NBTTagCompound();call(facts.save,meta,saved);
            for(int i=0;i<4;i++){if(call(facts.at,meta,i)!=raw[i])throw gap("MultiInput编号getter与原数组不一致");
                if(raw[i]==null){if(saved.hasKey(GregTechMultiInputProfile.sourceRoot(i)))throw gap("MultiInput空槽save出现额外资料");continue;}
                if(raw[i].amount<0||raw[i].amount>facts.capacity)throw gap("MultiInput现场流体数量越界");SemanticValue value=fluids.value(raw[i]).semantic();
                if(!saved.hasKey(GregTechMultiInputProfile.sourceRoot(i),10)||!GregTechMetaCodec.fluidTag(value).equals(saved.getCompoundTag(GregTechMultiInputProfile.sourceRoot(i))))throw gap("MultiInput逐槽原save与公开getter完整读回不符");result=SemanticFields.with(result,GregTechMultiInputProfile.slot(i),value);}
            return result;
        }
        public void requireSurvival(SemanticValue state,SemanticValue before)throws IOException {requireSurvival(state,before,facts.prototype);}
        private void requireSurvival(SemanticValue state,SemanticValue before,Object meta)throws IOException {
            require(state);if(GregTechMetaResources.resource(state,"fluids")==null)return;
            int[] delta=deltas(fluidState(state),before);if(delta==null)throw gap("MultiInput生存保留异种、减少或删除槽位");
            for(int i=0;i<4;i++)if(delta[i]>0&&!GregTechHatchBindings.targetFluidAllowed(profiles,facts.type,state,meta,desired(SemanticFields.get(fluidState(state),GregTechMultiInputProfile.slot(i)))))throw gap("MultiInput目标过滤/recipe拒绝新流体");
        }
        public void preflightConfiguration(ForgeGregTechMachines.Definition definition,SemanticValue state,Object meta)throws IOException {
            if(definition.multiInput!=this)throw gap("MultiInput配置预检不属于固定Definition");
            require(state);profiles.preflight(definition,state,meta);
        }
        public Session prepare(Object meta,SemanticValue state,boolean simulate)throws IOException {
            SemanticValue before=read(meta);requireSurvival(state,before,meta);int[] delta=deltas(fluidState(state),before);if(delta==null)throw gap("MultiInput当前槽布局冲突");
            if(!Boolean.TRUE.equals(call(facts.canFill,meta)))throw gap("MultiInput原输入能力拒绝填充");
            Session session=new Session(this,meta,state,before,delta);if(simulate)session.simulate();return session;
        }
        public void verifyRestored(Object meta,SemanticValue state)throws IOException {require(state);if(GregTechMetaResources.resource(state,"fluids")!=null&&!fluidState(state).equals(read(meta)))throw new IOException("MultiInput新MTE四槽完整资源读回不符");}
        void writeTag(SemanticValue state,NBTTagCompound tag)throws IOException {
            require(state);tag.removeTag("mFluid");for(int i=0;i<4;i++)tag.removeTag(GregTechMultiInputProfile.sourceRoot(i));
            boolean mirror=false;for(int i=0;i<4;i++){SemanticValue value=SemanticFields.get(fluidState(state),GregTechMultiInputProfile.slot(i));if(value==null)continue;NBTTagCompound fluid=GregTechMetaCodec.fluidTag(value);tag.setTag(GregTechMultiInputProfile.sourceRoot(i),fluid);if(!mirror&&SemanticFields.integer(value,"amount",0)>0){tag.setTag("mFluid",fluid.copy());mirror=true;}}
            projectInventory(tag);
        }
    }
    public static final class Uncertain extends IOException {
        public Uncertain(String message){super(message);}
        public Uncertain(String message,Throwable cause){super(message,cause);}
    }
    public static final class Session {
        private final Store owner;private final Object meta,raw,wrappers;private final Object[] fixed;private final SemanticValue state,before;private final int[] delta;
        private Session(Store owner,Object meta,SemanticValue state,SemanticValue before,int[] delta)throws IOException {
            this.owner=owner;this.meta=meta;this.state=state;this.before=before;this.delta=delta;raw=call(owner.facts.stored,meta);wrappers=call(owner.facts.tanks,meta);fixed=new Object[4];for(int i=0;i<4;i++)fixed[i]=Array.get(wrappers,i);
        }
        private void references()throws IOException {owner.shape(meta);if(raw!=call(owner.facts.stored,meta)||wrappers!=call(owner.facts.tanks,meta))throw gap("MultiInput行动中数组引用变化");for(int i=0;i<4;i++)if(fixed[i]!=Array.get(wrappers,i))throw gap("MultiInput行动中逐槽wrapper被替换");}
        public List<Material> materials()throws IOException{return materialDelta(fluidState(state),delta);}
        public void simulate()throws IOException {
            references();if(!before.equals(owner.read(meta)))throw gap("MultiInput四槽expected已变化");
            for(int i=0;i<4;i++)if(delta[i]>0){FluidStack incoming=owner.desired(SemanticFields.get(fluidState(state),GregTechMultiInputProfile.slot(i)));incoming.amount=delta[i];int result;Throwable simulationFailure=null;
                // 原模拟即使抛异常也须回证；只有引用及完整四槽均未变，才可沿用原拒绝回执。
                try{result=(Integer)call(owner.facts.wrapperFill,fixed[i],incoming,false);}
                catch(IOException|RuntimeException failure){simulationFailure=failure;throw failure;}
                finally{
                    boolean unchanged;
                    try{references();unchanged=before.equals(owner.read(meta));}
                    catch(IOException|RuntimeException failure){
                        Uncertain uncertain=new Uncertain("MultiInput原fill(false)后无法确证引用及完整四槽未变",failure);
                        if(simulationFailure!=null)uncertain.addSuppressed(simulationFailure);throw uncertain;
                    }
                    if(!unchanged)throw new Uncertain("MultiInput原fill(false)改变四槽，原生契约失效",simulationFailure);
                }
                if(result!=delta[i])throw gap("MultiInput逐槽模拟拒绝完整差量");}
        }
        /** 首次fill(true)后所有失败向上作为UNKNOWN；不回滚，不猜部分退款。 */
        public List<Material> write()throws IOException { return write(null); }
        public List<Material> write(GregTechResourceOperations.WriteBoundary boundary)throws IOException {
            simulate();SemanticValue expected=before;int[] actual=new int[4];
            for(int i=0;i<4;i++)if(delta[i]>0){references();if(!expected.equals(owner.read(meta)))throw new IOException("MultiInput写入中现场四槽变化");String slot=GregTechMultiInputProfile.slot(i);long held=SemanticFields.integer(SemanticFields.get(expected,slot),"amount",0);
                FluidStack incoming=owner.desired(SemanticFields.get(fluidState(state),slot));incoming.amount=delta[i];if(boundary!=null)boundary.begin();int accepted=(Integer)call(owner.facts.wrapperFill,fixed[i],incoming,true);references();SemanticValue after=owner.read(meta);
                actual[i]=Math.toIntExact(Math.subtractExact((long)SemanticFields.integer(SemanticFields.get(after,slot),"amount",0),held));expected=SemanticFields.with(expected,slot,SemanticFields.get(fluidState(state),slot));
                if(accepted!=delta[i]||actual[i]!=delta[i]||!expected.equals(after))throw new IOException("MultiInput返回、实际差量、完整tag或其它槽守恒读回不符");}
            if(!fluidState(state).equals(owner.read(meta)))throw new IOException("MultiInput四槽正式目标读回不符");return materialDelta(fluidState(state),actual);
        }
    }
    private static String requiredLayout(SemanticValue state,GregTechMetaBindings.Snapshot profiles) {
        state=profiles.normalize(state);String sourceGap=SemanticFields.text(state,"semantic_gap");if(sourceGap!=null&&!sourceGap.isEmpty())return sourceGap;
        if(!profiles.has(GregTechMultiInputProfile.ID)||!profiles.has(GregTechHatchProfiles.FLUID_INPUT_ID)||!profiles.has(GregTechHatchProfiles.APPEARANCE_ID))return "MultiInput缺固定layout/Input/appearance能力";
        SemanticValue appearance=club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHatchAppearance.observed(profiles.normalize(state));
        if(appearance!=null){String invalid=club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHatchAppearance.validate(appearance);if(!invalid.isEmpty())return invalid;}
        for(String id:new String[]{GregTechMultiInputProfile.ID,GregTechHatchProfiles.FLUID_INPUT_ID})if(GregTechMetaProfiles.values(state,id)==null)return "MultiInput缺正式配置："+id;
        return GregTechMultiInputProfile.INSTANCE.validate(GregTechMetaProfiles.values(state,GregTechMultiInputProfile.ID));
    }
    public static SemanticValue fluidState(SemanticValue state){SemanticValue value=GregTechMetaResources.resource(state,"fluids");return value==null?SemanticValue.properties():value;}
    public static int[] deltas(SemanticValue wanted,SemanticValue current)throws IOException {
        int[] result=new int[4];for(int i=0;i<4;i++){String slot=GregTechMultiInputProfile.slot(i);SemanticValue target=SemanticFields.get(wanted,slot),held=SemanticFields.get(current,slot);
            if(held!=null&&(target==null||!Arrays.equals(GregTechFluidMaterials.data(held),GregTechFluidMaterials.data(target))))return null;
            long desired=SemanticFields.integer(target,"amount",0),before=SemanticFields.integer(held,"amount",0);if(desired<before)return null;result[i]=Math.toIntExact(Math.subtractExact(desired,before));}
        return result;
    }
    public static List<Material> materialDelta(SemanticValue wanted,int[] delta)throws IOException {
        List<Material> result=new ArrayList<>();for(int i=0;i<4;i++)if(delta[i]>0){Material value=GregTechFluidMaterials.material(SemanticFields.get(wanted,GregTechMultiInputProfile.slot(i)),delta[i]);int found=-1;
            for(int n=0;n<result.size();n++)if(sameKey(result.get(n),value)){found=n;break;}if(found<0)result.add(value);else{Material old=result.get(found);result.set(found,new Material(old.identity,old.damage,Math.addExact(old.count,value.count),old.data()));}}
        return Collections.unmodifiableList(result);
    }
    public static boolean sameKey(Material a,Material b){return a.identity.equals(b.identity)&&a.damage==b.damage&&Arrays.equals(a.data(),b.data());}
    private static ForgeBlockContent.HostEncodingGap gap(String message){return new ForgeBlockContent.HostEncodingGap(message);}
}
