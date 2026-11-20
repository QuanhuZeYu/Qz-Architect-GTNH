package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.instance.MaterialContainer;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDigitalChestProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.instance.ForgeStoredItems;

/** 一个Store持有整个原tick搬运图；INT原生槽与LONG账户量在写前严格分界。 */
public final class GregTechDigitalChestStore {
    static final String BASE="gregtech.common.tileentities.storage.MTEDigitalChestBase", QUANTUM="gregtech.common.tileentities.storage.MTEQuantumChest";
    private final Class<?> type;
    private final Method count,getTemplate,setCount,setTemplate,capacity,getOutput,setOutput,slotLimit,put,pull,equal,base,front;
    private final Field voidFlag,disableFilter;
    private final GregTechItemNames items;
    private final int limit;
    private final Object prototype;
    private final GregTechMetaFacts.Registry registry;
    private GregTechDigitalChestStore(Object prototype,int id,String canonical,GregTechItemNames items) throws ReflectiveOperationException,IOException {
        this.prototype=prototype;type=prototype.getClass();
        registry=GregTechMetaFacts.registry(prototype,type.getName(),id,canonical,"数字箱");
        count=method(type, "getItemCount", QUANTUM, int.class); setCount=method(type, "setItemCount", QUANTUM, void.class, int.class);
        getTemplate=method(type, "getItemStack", QUANTUM, ItemStack.class); setTemplate=method(type, "setItemStack", QUANTUM, void.class, ItemStack.class);
        capacity=method(type, "getItemCapacity", BASE, int.class); getOutput=method(type, "getExtraItemStack", BASE, ItemStack.class); setOutput=method(type, "setExtraItemStack", BASE, void.class, ItemStack.class);
        Class<?> tile=Class.forName("gregtech.api.interfaces.tileentity.IGregTechTileEntity",false,type.getClassLoader());
        base=method(type,"getBaseMetaTileEntity",GregTechMetaFacts.META,tile);
        front=method(nativeClass(GregTechMetaFacts.BASE),"getFrontFacing",GregTechMetaFacts.BASE,ForgeDirection.class);
        put=method(type, "allowPutStack", BASE, boolean.class, tile, int.class, ForgeDirection.class, ItemStack.class);
        pull=method(type, "allowPullStack", BASE, boolean.class, tile, int.class, ForgeDirection.class, ItemStack.class);
        Class<?> utility=Class.forName("gregtech.api.util.GTUtility",false,type.getClassLoader());
        equal=staticMethod(utility, "areStacksEqual", utility.getName(), boolean.class, ItemStack.class, ItemStack.class);
                slotLimit=method(type,"getStackSizeLimit",GregTechMetaFacts.MTE,int.class,int.class,ItemStack.class);
        Class<?> base=Class.forName(BASE,false,type.getClassLoader()); voidFlag=flag(base,"mVoidOverflow"); disableFilter=flag(base,"mDisableFilter");
        limit=((Number)capacity.invoke(prototype)).intValue(); if(limit<=0) throw gap("数字箱原生INT容量不是正数");
        this.items=java.util.Objects.requireNonNull(items);
    }
    /** 物品映射属于用途事实；原型ABI、注册身份与额定容量保持原发布引用。 */
    GregTechDigitalChestStore withItems(GregTechItemNames items) {
        return this.items == items ? this : new GregTechDigitalChestStore(this, items);
    }
    private GregTechDigitalChestStore(GregTechDigitalChestStore previous, GregTechItemNames items) {
        type=previous.type;prototype=previous.prototype;registry=previous.registry;limit=previous.limit;
        count=previous.count;getTemplate=previous.getTemplate;setCount=previous.setCount;setTemplate=previous.setTemplate;
        capacity=previous.capacity;getOutput=previous.getOutput;setOutput=previous.setOutput;slotLimit=previous.slotLimit;
        put=previous.put;pull=previous.pull;equal=previous.equal;base=previous.base;front=previous.front;
        voidFlag=previous.voidFlag;disableFilter=previous.disableFilter;this.items=java.util.Objects.requireNonNull(items);
    }
    GregTechDigitalChestStore withProfiles(GregTechMetaBindings.Snapshot profiles)throws IOException {
        // 先核原发布容量与布局；用途owner恢复只复用固定ABI/额定值/物品表。
        registry.published("数字箱");nativeAvailable(prototype);
        return profiles.has(GregTechDigitalChestProfile.ID) && profiles.binding(GregTechDigitalChestProfile.ID) instanceof GregTechDigitalChestBinding ? this : null;
    }
    static GregTechDigitalChestStore publish(Object prototype,int id,String canonical,GregTechItemNames items) {
        if(!GregTechDigitalChestBinding.supported(prototype)) return null;
        try{return new GregTechDigitalChestStore(prototype,id,canonical,items);}catch(ReflectiveOperationException|IOException unavailable){return null;}
    }
    public void require(SemanticValue resource) throws IOException {
        try { GregTechDigitalChestProfile.totals(resource); } catch(IllegalArgumentException|ArithmeticException invalid){throw gap(invalid.getMessage());}
        SemanticValue template=SemanticFields.get(resource,"template"); if(!template.propertyValues().isEmpty()) restore(SemanticFields.get(template,"item"),1);
        for(SemanticValue slot:SemanticFields.get(resource,"slots").list()) restore(SemanticFields.get(slot,"item"),1);
    }
    SemanticValue capture(NBTTagCompound source) throws IOException {
        if(source.hasKey("mItemCount")&&!source.hasKey("mItemCount",3)) throw gap("数字箱mItemCount必须为原生INT");
        int bulk=source.getInteger("mItemCount"); if(bulk<0) throw gap("数字箱原生bulk是负数");
        if(source.hasKey("mItemStack")&&!source.hasKey("mItemStack",10)) throw gap("数字箱原生模板不是compound");
        SemanticValue template=source.hasKey("mItemStack")?encoded(source.getCompoundTag("mItemStack")):SemanticValue.properties();
        if(!source.hasKey("Inventory",9)) throw gap("数字箱来源缺少完整原槽列表");
        NBTTagList list=(NBTTagList)source.getTag("Inventory"); if(list.tagCount()>3||list.tagCount()!=0&&list.func_150303_d()!=10) throw gap("数字箱来源槽布局超出原三槽");
        SemanticValue[] slots=new SemanticValue[2]; boolean[] seen=new boolean[3];
        for (int at = 0; at < list.tagCount(); at++) {
            NBTTagCompound entry = list.getCompoundTagAt(at);
            if (!entry.hasKey("IntSlot", 3)) throw gap("数字箱槽下标不是INT");
            int index = entry.getInteger("IntSlot");
            if (index < 0 || index > 2 || seen[index]) throw gap("数字箱槽重复或存在未归属额外槽");
            seen[index] = true;
            if (index < 2) {
                NBTTagCompound raw = (NBTTagCompound) entry.copy();
                raw.removeTag("IntSlot");
                slots[index] = SemanticFields.with(encoded(raw), "slot", SemanticValue.intValue(index));
            }
            // 槽2是原tick派生显示，完整来源仍保留，不进入材料或另一个generic库存unit。
        }
        java.util.List<SemanticValue> physical=new java.util.ArrayList<>(); for(SemanticValue slot:slots) if(slot!=null) physical.add(slot);
        SemanticValue value=SemanticValue.properties(SemanticValue.property("bulk",SemanticValue.intValue(bulk)),SemanticValue.property("template",template),SemanticValue.property("slots",SemanticValue.list(physical)));
        require(value); return value;
    }
    void displayProblem(NBTTagCompound source) throws IOException {
        NBTTagList inventory=source.getTagList("Inventory",10);
        for (int at = 0; at < inventory.tagCount(); at++) {
            NBTTagCompound entry = inventory.getCompoundTagAt(at);
            if (entry.getInteger("IntSlot") != 2) continue;
            NBTTagCompound raw = (NBTTagCompound) entry.copy();
            raw.removeTag("IntSlot");
            SemanticValue display = encoded(raw);
            ItemStack item = restoreStack(display);
            if (item.stackSize > item.getMaxStackSize()) throw gap("数字箱派生显示槽超出原生堆叠范围");
            if (source.hasKey("mItemStack", 10) && !SemanticFields.get(encoded(source.getCompoundTag("mItemStack")), "item").equals(SemanticFields.get(display, "item")))
                throw gap("数字箱派生显示槽含不属于原模板的完整物品资料");
        }
    }
    public SemanticValue observe(Object meta) throws IOException {
        nativeAvailable(meta); IInventory inventory=(IInventory)meta;
        SemanticValue template=stack((ItemStack)call(getTemplate,meta)); java.util.List<SemanticValue> slots=new java.util.ArrayList<>();
        for(int index=0;index<2;index++) { SemanticValue value=stack(inventory.getStackInSlot(index)); if(!value.propertyValues().isEmpty()) slots.add(SemanticFields.with(value,"slot",SemanticValue.intValue(index))); }
        SemanticValue result=SemanticValue.properties(SemanticValue.property("bulk",SemanticValue.intValue((Integer)call(count,meta))),SemanticValue.property("template",template),SemanticValue.property("slots",SemanticValue.list(slots)));
        require(result); return result;
    }
    SemanticValue configuration(Object meta) throws IOException {
        nativeAvailable(meta);
        try{return SemanticValue.properties(SemanticValue.property("void_overflow",SemanticValue.bool(voidFlag.getBoolean(meta))),SemanticValue.property("filter_enabled",SemanticValue.bool(!disableFilter.getBoolean(meta))));}
        catch(IllegalAccessException failure){throw new IOException("读取数字箱配置失败",failure);}
    }
    void preflightConfiguration(Object meta,SemanticValue cfg) throws IOException {
        SemanticValue current=configuration(meta);
        if(SemanticFields.flag(cfg,"void_overflow")&&!SemanticFields.flag(current,"void_overflow"))
            requireVoidSafe(observe(meta),cfg);
    }
    void applyConfiguration(Object meta,SemanticValue cfg) throws IOException {
        nativeAvailable(meta); String problem=new GregTechDigitalChestProfile().validate(cfg); if(!problem.isEmpty())throw gap(problem);
        // 两个exact owner字段只改配置，不loadNBT重设lastTrueCount，资源增量留给原自然tick通知。
        try{voidFlag.setBoolean(meta,SemanticFields.flag(cfg,"void_overflow"));disableFilter.setBoolean(meta,!SemanticFields.flag(cfg,"filter_enabled"));}
        catch(IllegalAccessException failure){throw new IOException("写入数字箱配置失败",failure);}
    }
    public void prepare(Object meta,SemanticValue state,SemanticValue before) throws IOException {
        SemanticValue wanted=GregTechDigitalChestProfile.resource(state); require(wanted); nativeAvailable(meta);
        if(!before.equals(observe(meta))) throw gap("数字箱实际布局已变化");
        try{GregTechDigitalChestProfile.delta(wanted,before);}catch(IllegalArgumentException|ArithmeticException conflict){throw gap(conflict.getMessage());}
        if (validateLocalChange(meta,state,before)) return;
        if (newInput(wanted,before)) inputAllowed(state);
        SemanticValue oldTemplate=SemanticFields.get(SemanticFields.get(before,"template"),"item"),newTemplate=SemanticFields.get(SemanticFields.get(wanted,"template"),"item");
        if(!java.util.Objects.equals(oldTemplate,newTemplate)&&!GregTechDigitalChestProfile.totals(before).isEmpty()) throw gap("数字箱有存量时切换模板尚无已确认AE通知合同，保留现场");
        Object tile=call(base,meta); ForgeDirection side=(ForgeDirection)call(front,tile);
        if(!Boolean.TRUE.equals(call(pull,meta,tile,1,side,(Object)null))) throw gap("数字箱原生外部访问或AE关系资格拒绝");
    }
    public void validateLayout(Object meta,SemanticValue state,boolean survival) throws IOException {
        validateChange(meta,state,GregTechDigitalChestProfile.empty(),survival);
    }
    public void validateExistingLayout(Object meta,SemanticValue state) throws IOException {
        validateChange(meta,state,observe(meta),false);
        preflightConfiguration(meta,GregTechMetaProfiles.values(state,GregTechDigitalChestProfile.ID));
    }
    public void validateLocalLayout(SemanticValue state,SemanticValue before) throws IOException {
        if (!validateLocalChange(prototype,state,before)&&newInput(GregTechDigitalChestProfile.resource(state),before))
            inputAllowed(state);
    }
    /** 等量动作实际只改配置，按现场将继续运行的布局核准。 */
    private boolean validateLocalChange(Object meta,SemanticValue state,SemanticValue before) throws IOException {
        boolean same=GregTechDigitalChestProfile.sameOwnedState(GregTechDigitalChestProfile.resource(state),before);
        validateChange(meta,same?withOwnedResource(state,before):state,before,false);
        return same;
    }
    private void validateChange(Object meta,SemanticValue state,SemanticValue before,boolean survival) throws IOException {
        SemanticValue value=GregTechDigitalChestProfile.resource(state);
        nativeAvailable(meta);
        for(String key:new String[]{"stored_energy","stored_steam"}) { SemanticValue energy=club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources.resource(state,key);
            if(energy!=null&&energy.bits()!=0)throw gap("数字箱owner不承担其它能源资源恢复");
        }
        SemanticValue fluids=club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaResources.resource(state,"fluids");
        if(fluids!=null&&!fluids.propertyValues().isEmpty())throw gap("数字箱owner不承担流体资源恢复");
        SemanticValue cfg=GregTechMetaProfiles.values(state,GregTechDigitalChestProfile.ID); String problem=new GregTechDigitalChestProfile().validate(cfg); if(!problem.isEmpty())throw gap(problem);
        if(value==null)return; // 未声明布局目标仍先核配置与其它资源归属，不读取原型库存。
        require(value);
        if(!GregTechDigitalChestProfile.retainsZeroIdentities(value,before))
            throw gap("数字箱零身份须原位保留或由同键正差额补量");
        int bulk=SemanticFields.integer(value,"bulk",-1);
        if(bulk>limit&&!value.equals(before)) throw gap("数字箱bulk超过原生容量，只能原位保留历史库存");
        ItemStack template=restoreStack(SemanticFields.get(value,"template"));
        if(template!=null&&matter(template))throw gap("数字箱MatterCluster内含转换尚无完整恢复合同");
        SemanticValue in=slot(value,0),out=slot(value,1);
        for(int index=0;index<2;index++) { ItemStack item=restoreStack(index==0?in:out); if(item==null)continue;
            if(matter(item))throw gap("数字箱MatterCluster槽内转换未声明");
            int maximum=Math.min(item.getMaxStackSize(),(Integer)call(slotLimit,meta,index,item));
            if(item.stackSize>maximum)throw gap("数字箱实际槽超过原生单槽上限");
        }
        // 原GT相等允许wildcard damage且只比较普通tag；不能据此吞并不同完整root资料的owner key。
        SemanticValue flowTemplate=bulk>0?SemanticFields.get(SemanticFields.get(value,"template"),"item"):in==null?null:SemanticFields.get(in,"item");
        if(flowTemplate!=null)for(SemanticValue candidate:new SemanticValue[]{in,out}) {
            if(candidate==null)continue;SemanticValue key=SemanticFields.get(candidate,"item");
            if(!flowTemplate.equals(key)&&Boolean.TRUE.equals(call(equal,null,restore(flowTemplate,1),restore(key,1))))
                throw gap("数字箱原tick会合并不同完整物品key，尚无无损恢复合同");
        }
        if(survival) inputAllowed(state);
        requireVoidSafe(value,cfg);
    }
    // 按原insertInputItems判定void-clamp会否销毁待处理输入。
    private void requireVoidSafe(SemanticValue value,SemanticValue cfg) throws IOException {
        SemanticValue in=slot(value,0);
        int bulk=SemanticFields.integer(value,"bulk",-1);
        if(SemanticFields.flag(cfg,"void_overflow")&&in!=null&&SemanticFields.integer(in,"count",0)>0) {
            SemanticValue key=bulk==0?null:SemanticFields.get(SemanticFields.get(value,"template"),"item");
            SemanticValue input=SemanticFields.get(in,"item");
            if(key==null||key.equals(input)||Boolean.TRUE.equals(call(equal,null,restore(key,1),restore(input,1)))) {
                long moved=Math.min((long)SemanticFields.integer(in,"count",0),(long)limit);
                if(Math.addExact((long)bulk,moved)>limit)throw gap("数字箱待处理输入会被void销毁，当前动作保留完整资源");
            }
        }
    }
    /** 仅供generic空库存unit所属主体确认；创造与正式写后读回仍核精确布局。 */
    public boolean sameOwnedTotals(Object meta,SemanticValue target,SemanticValue observed)throws IOException {
        SemanticValue wanted=GregTechDigitalChestProfile.resource(target), held=GregTechDigitalChestProfile.resource(observed);
        if(wanted==null)return true;
        if(held==null||!GregTechDigitalChestProfile.sameOwnedState(wanted,held))return false;
        validateChange(meta,target,wanted,false);
        validateChange(meta,observed,held,false);
        return true;
    }
    public static SemanticValue withoutOwnedResource(SemanticValue state) {
        SemanticValue resources=SemanticFields.get(state,"resources");
        return resources==null?state:SemanticFields.with(state,"resources",SemanticFields.without(resources,GregTechDigitalChestProfile.RESOURCE));
    }
    /** 原配置流程只核现有资源；付费owner随后一次写入目标布局，不扩大其它profile资源权限。 */
    public SemanticValue configurationState(Object meta,SemanticValue state) throws IOException {
        return withOwnedResource(state,observe(meta));
    }
    private static SemanticValue withOwnedResource(SemanticValue state,SemanticValue resource) {
        SemanticValue resources=SemanticFields.get(state,"resources");
        return SemanticFields.with(state,"resources",SemanticFields.with(resources,GregTechDigitalChestProfile.RESOURCE,resource));
    }
    public void write(Object meta,SemanticValue state,boolean survival) throws IOException { write(meta,state,survival,null); }
    public void write(Object meta,SemanticValue state,boolean survival,GregTechResourceOperations.WriteBoundary boundary) throws IOException {
        if(GregTechDigitalChestProfile.resource(state)==null)return; // 缺席不是空布局，配置不写真实存量。
        SemanticValue value=GregTechDigitalChestProfile.resource(state),before=observe(meta);
        boolean configurationOnly=survival&&validateLocalChange(meta,state,before);
        if(!survival)validateChange(meta,state,before,false);
        SemanticValue cfg=GregTechMetaProfiles.values(state,GregTechDigitalChestProfile.ID);
        if(!cfg.equals(configuration(meta)))throw gap("数字箱资源写入前目标配置尚未生效");
        if(configurationOnly||value.equals(before))return;
        boolean inserting=survival&&newInput(value,before);
        if(inserting)inputAllowed(state);
        ItemStack template=restoreStack(SemanticFields.get(value,"template"));
        if(boundary!=null)boundary.begin();call(setTemplate,meta,template);
        if(boundary!=null)boundary.begin();call(setCount,meta,SemanticFields.integer(value,"bulk",0));
        IInventory inventory=(IInventory)meta; ItemStack output=restoreStack(slot(value,1)),input=restoreStack(slot(value,0));
        if(boundary!=null)boundary.begin();call(setOutput,meta,output);
        if(boundary!=null)boundary.begin();inventory.setInventorySlotContents(0,null);
        if(inserting&&input!=null) {
            Object tile=call(base,meta);ForgeDirection side=(ForgeDirection)call(front,tile);
            if(!Boolean.TRUE.equals(call(put,meta,tile,0,side,input))) throw new IOException("数字箱目标配置后原生输入资格拒绝，结果未知");
        }
        if(boundary!=null)boundary.begin();inventory.setInventorySlotContents(0,input);
        ItemStack display=template==null?null:template.copy();if(display!=null)display.stackSize=Math.min(display.getMaxStackSize(),SemanticFields.integer(value,"bulk",0));
        if(boundary!=null)boundary.begin();inventory.setInventorySlotContents(2,display);
        if(!value.equals(observe(meta))||!cfg.equals(configuration(meta)))throw new IOException("数字箱配置或完整布局读回不符");
    }
    void writeTag(SemanticValue value,NBTTagCompound tag) throws IOException {
        require(value);tag.setInteger("mItemCount",SemanticFields.integer(value,"bulk",0));tag.removeTag("mItemStack");
        ItemStack template=restoreStack(SemanticFields.get(value,"template"));if(template!=null)tag.setTag("mItemStack",template.writeToNBT(new NBTTagCompound()));
        NBTTagList list=new NBTTagList();
        for(SemanticValue slot:SemanticFields.get(value,"slots").list()) {ItemStack item=restoreStack(slot);NBTTagCompound raw=item.writeToNBT(new NBTTagCompound());raw.setInteger("IntSlot",SemanticFields.integer(slot,"slot",-1));list.appendTag(raw);}
        tag.setTag("Inventory",list);
    }
    private SemanticValue encoded(NBTTagCompound raw) throws IOException {
        if(!raw.hasKey("id",2)||!raw.hasKey("Damage",2)||!raw.hasKey("Count",1)||raw.getByte("Count")<0)throw gap("数字箱物品原根缺少SHORT身份/损伤与非负BYTE数量");
        int amount=raw.getByte("Count");NBTTagCompound single=(NBTTagCompound)raw.copy();single.setByte("Count",(byte)1);
        ItemStack item=ItemStack.loadItemStackFromNBT(single);if(item==null)throw gap("数字箱物品不能由原普通物品合同恢复");
        SemanticValue value=stack(item);ItemStack restored=restore(SemanticFields.get(value,"item"),1);
        if(!single.equals(restored.writeToNBT(new NBTTagCompound())))throw gap("数字箱物品原根含尚不能无损恢复的资料");
        return SemanticFields.with(value,"count",SemanticValue.intValue(amount));
    }
    private SemanticValue stack(ItemStack item) throws IOException {
        if(item==null)return SemanticValue.properties();int amount=item.stackSize;if(amount<0||amount>127)throw gap("数字箱物品数量超BYTE保存边界");
        SemanticValue spec=GregTechTemplateItems.materialTemplate(item);restore(spec,1);
        return SemanticValue.properties(SemanticValue.property("item",spec),SemanticValue.property("count",SemanticValue.intValue(amount)));
    }
    /** 兼容原单件材料模板入口；完整键编解码归共同模板codec。 */
    static SemanticValue template(ItemStack item)throws IOException {
        return GregTechTemplateItems.materialTemplate(item);
    }
    static ItemStack restoreTemplate(SemanticValue item)throws IOException {
        return GregTechTemplateItems.restoreMaterialTemplate(item);
    }

    private ItemStack restoreStack(SemanticValue stack) throws IOException {return stack==null||stack.propertyValues().isEmpty()?null:restore(SemanticFields.get(stack,"item"),SemanticFields.integer(stack,"count",-1));}
    private ItemStack restore(SemanticValue item,int amount) throws IOException {
        String name=SemanticFields.text(item,"identity");Item reference=items.require(name);
        SemanticValue payload=SemanticFields.get(item,"data");byte[] data=payload==null?null:payload.bytes();int damage=SemanticFields.integer(item,"damage",-1);
        ItemStack result=ForgeStoredItems.restore(new MaterialContainer.Key(club.heiqi.qz_architect.platform.forge.instance.ForgeMaterialItems.key(name,damage,data),name,damage,data),1);
        if(result==null||result.getItem()!=reference)throw gap("数字箱物品完整data不能恢复");result.stackSize=amount;return result;
    }
    private void nativeAvailable(Object meta) throws IOException {if(meta==null||meta.getClass()!=type||!(meta instanceof IInventory)||((IInventory)meta).getSizeInventory()!=3||!Integer.valueOf(limit).equals(call(capacity,meta)))throw gap("数字箱现场类型、容量或三槽布局变化");}
    private static boolean matter(ItemStack item){for(Class<?> type=item.getItem().getClass();type!=null;type=type.getSuperclass())if(type.getName().equals("fox.spiteful.avaritia.items.ItemMatterCluster"))return true;return false;}
    private static boolean newInput(SemanticValue target,SemanticValue before) {
        SemanticValue desired=slot(target,0),held=slot(before,0);
        return desired!=null&&SemanticFields.integer(desired,"count",0)>0&&(held==null
            ||!SemanticFields.get(desired,"item").equals(SemanticFields.get(held,"item"))
            ||SemanticFields.integer(desired,"count",0)>SemanticFields.integer(held,"count",0));
    }
    private static void inputAllowed(SemanticValue state)throws IOException {
        SemanticValue value=GregTechDigitalChestProfile.resource(state),in=slot(value,0),out=slot(value,1);if(in==null)return;
        SemanticValue cfg=GregTechMetaProfiles.values(state,GregTechDigitalChestProfile.ID);
        SemanticValue key=SemanticFields.get(in,"item"),template=SemanticFields.get(SemanticFields.get(value,"template"),"item");
        if(SemanticFields.flag(cfg,"filter_enabled")&&(template!=null?!template.equals(key):out!=null&&!SemanticFields.get(out,"item").equals(key)))
            throw gap("数字箱目标过滤拒绝新增输入完整key");
    }
    private static SemanticValue slot(SemanticValue value,int index){for(SemanticValue slot:SemanticFields.get(value,"slots").list())if(SemanticFields.integer(slot,"slot",-1)==index)return slot;return null;}
    private static Field flag(Class<?> owner,String name)throws ReflectiveOperationException,IOException{Field f=owner.getDeclaredField(name);if(f.getType()!=boolean.class||!Modifier.isProtected(f.getModifiers())||Modifier.isFinal(f.getModifiers()))throw gap("数字箱配置字段ABI不符："+name);f.setAccessible(true);return f;}
    private static ForgeBlockContent.HostEncodingGap gap(String reason){return new ForgeBlockContent.HostEncodingGap(reason);}
}
