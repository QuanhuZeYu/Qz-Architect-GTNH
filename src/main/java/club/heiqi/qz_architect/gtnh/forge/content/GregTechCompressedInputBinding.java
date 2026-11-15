package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import gregtech.api.interfaces.IOutputBus;
import gregtech.api.util.GTUtility;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCompressedInputProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDigitalChestProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHatchProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeInventoryCodec;

/** exact本机BusInventory；仅原insertAEItem定点付费，不借配方INT代理、全局ME或强制写。 */
public final class GregTechCompressedInputBinding implements GregTechMetaBindings.Binding {
    private final AppearanceFacts appearance;
    private final GregTechConfiguration.Declaration configuration;
    private final Throwable appearanceFailure;
    public GregTechCompressedInputBinding() {
        appearance = null; appearanceFailure = null;
        configuration = declaration(Collections.singleton(GregTechCompressedInputProfile.ID));
    }
    private GregTechCompressedInputBinding(Object prototype) {
        configuration = declaration(java.util.Arrays.asList(configurationIds(prototype)));
        AppearanceFacts fixed = null; Throwable sourceFailure = null;
        try { fixed = new AppearanceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | LinkageError failure) { sourceFailure = GregTechAbi.expectedFailure(failure); }
        appearance = fixed; appearanceFailure = sourceFailure;
    }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) { return supported(prototype) ? new GregTechCompressedInputBinding(prototype) : null; }
    private static GregTechConfiguration.Declaration declaration(java.util.Collection<String> ids) {
        return new GregTechConfiguration.Declaration(ids, Collections.emptySet(), false,
            java.util.EnumSet.allOf(GregTechConfiguration.Role.class));
    }
    @Override public GregTechConfiguration.Declaration configurationDeclaration() { return configuration; }
    @Override public SemanticValue configurationState(ForgeGregTechMachines.Definition definition, SemanticValue state, Object meta) throws IOException {
        return store(definition).configurationState(meta, state);
    }
    @Override public void preflightReload(ForgeGregTechMachines.Definition definition, SemanticValue state, net.minecraft.tileentity.TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        Store fixed = store(definition);
        fixed.require(state);
        if (meta == null) throw gap("压缩总线重载缺少已绑定MTE");
        if (call(fixed.facts.base, meta) != tile) throw gap("压缩总线重载候选不是本步骤载体");
        if (role == GregTechConfiguration.Role.EXISTING_LOAD) fixed.read(meta);
        else {
            // 未挂世界候选只核固定布局和原生保存；raw0是ghost，不能按实物库存计料。
            fixed.shape(meta);
            fixed.ordinary(meta);
        }
    }
    @Override public void verifyReload(ForgeGregTechMachines.Definition definition, SemanticValue state, net.minecraft.tileentity.TileEntity tile, Object meta, GregTechConfiguration.Role role) throws IOException {
        store(definition).verifyRestored(definition, meta, state);
        SemanticValue expectedCovers = SemanticFields.get(state, "covers");
        if (expectedCovers != null && !expectedCovers.equals(GregTechCoverContent.observe(tile, definition.covers)))
            throw new IOException("压缩总线原load后附件读回不符");
    }
    private static GregTechCompressedInputBinding source(GregTechMetaBindings.Snapshot profiles) throws IOException {
        GregTechMetaBindings.Binding binding = profiles.binding(GregTechCompressedInputProfile.ID);
        if (!(binding instanceof GregTechCompressedInputBinding)) throw gap("压缩总线缺少所属固定 Binding");
        GregTechCompressedInputBinding own = (GregTechCompressedInputBinding) binding;
        if (own.appearance == null) throw GregTechAbi.expectedGap("压缩总线外观来源不可用", own.appearanceFailure); return own;
    }
    public static int requireAppearance(ForgeGregTechMachines.Definition definition) throws IOException {
        AppearanceFacts fixed = source(definition.profiles).appearance; fixed.definition(definition); return fixed.tierValue;
    }
    @Override public GregTechResourceOperations.LocalAction localResourceAction(ForgeGregTechMachines.Definition definition) {
        if (definition.compressedInput == null) return null;
        return club.heiqi.qz_architect.gtnh.forge.construction.GregTechCompressedInputConstruction.action();
    }
    public static final String TYPE="gregtech.api.metatileentity.implementations.MTEHatchInputBusCompressed";
    public static final String OUTPUT_TYPE="gregtech.api.metatileentity.implementations.MTEHatchOutputBusCompressed";
    private static final String OUTPUT=GregTechHatchBindings.OUTPUT_BUS;
    private static final String INPUT="gregtech.api.metatileentity.implementations.MTEHatchInputBus",HATCH="gregtech.api.metatileentity.implementations.MTEHatch",BASIC="gregtech.api.metatileentity.implementations.MTEBasicTank",TIERED="gregtech.api.metatileentity.implementations.MTETieredMachineBlock",META="gregtech.api.metatileentity.MetaTileEntity",COMMON="gregtech.api.metatileentity.CommonMetaTileEntity",AEINV="gregtech.common.inventory.AEInventory";
    public static boolean inputPrototype(Object prototype){return prototype!=null&&TYPE.equals(prototype.getClass().getName());}
    public static boolean outputPrototype(Object prototype){return prototype!=null&&OUTPUT_TYPE.equals(prototype.getClass().getName());}
    public static boolean supported(Object prototype){return inputPrototype(prototype)||outputPrototype(prototype);}
    public static String[] configurationIds(Object prototype){
        return inputPrototype(prototype)?new String[]{GregTechMetaProfiles.INPUT_BUS,GregTechMetaProfiles.CIRCUIT,GregTechCompressedInputProfile.ID}
            :outputPrototype(prototype)?new String[]{club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHatchProfiles.ITEM_OUTPUT_ID,GregTechCompressedInputProfile.ID}:new String[0];
    }
    @Override public boolean requiresConfiguration() { return true; }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) { return required(definition, state); }
    @Override public boolean probe(Object prototype){return supported(prototype);}
    @Override public Set<Integer> hiddenInventorySlots(ForgeGregTechMachines.Definition definition){return inputPrototype(definition.prototype())?Collections.singleton(0):Collections.emptySet();}
    private Store store(ForgeGregTechMachines.Definition definition)throws IOException {if(definition.compressedInput==null)throw gap("压缩总线缺固定AE事实");return definition.compressedInput;}
    @Override public SemanticValue captureResources(ForgeGregTechMachines.Definition definition,NBTTagCompound source)throws IOException {return SemanticValue.properties(SemanticValue.property(GregTechCompressedInputProfile.RESOURCE,store(definition).decode(source).value));}
    @Override public SemanticValue captureLiveResources(ForgeGregTechMachines.Definition definition,Object meta)throws IOException {return SemanticValue.properties(SemanticValue.property(GregTechCompressedInputProfile.RESOURCE,store(definition).read(meta)));}
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition,NBTTagCompound source,NBTTagCompound physical,int slots)throws IOException {
        Store store=store(definition);Decoded decoded=store.decode(source);if(!decoded.problem.isEmpty())throw gap(decoded.problem);
        if(store.facts.policy==Policy.INPUT){if(slots!=0&&slots!=1)throw gap("压缩输入总线来源不能把AE代理当普通库存");}
        else {
            if(slots!=0||!source.hasKey("Inventory",9))throw gap("压缩输出总线来源必须为普通0槽布局，保留原物品raw");
            NBTTagList items=(NBTTagList)source.getTag("Inventory");
            if(items.tagCount()!=0||(items.func_150303_d()!=0&&items.func_150303_d()!=10))throw gap("压缩输出总线来源普通Inventory必须为空compound列表");
        }
        if(source.hasKey("stackLimitOverride")&&!source.hasKey("stackLimitOverride",4))throw gap("stackLimitOverride来源必须为LONG");
        SemanticValue value=SemanticValue.properties(SemanticValue.property("stack_limit",SemanticValue.longValue(source.getLong("stackLimitOverride"))));
        String problem=GregTechCompressedInputProfile.INSTANCE.validate(value);if(!problem.isEmpty())throw gap(problem);
        return value;
    }
    @Override public void preflightResources(ForgeGregTechMachines.Definition definition,SemanticValue resources)throws IOException {store(definition).requireResource(SemanticFields.get(resources,GregTechCompressedInputProfile.RESOURCE));}
    @Override public void preflight(ForgeGregTechMachines.Definition definition,SemanticValue value,Object meta)throws IOException {
        String problem=GregTechCompressedInputProfile.INSTANCE.validate(value);if(!problem.isEmpty())throw gap(problem);store(definition).shape(meta==null?definition.prototype():meta);
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition,SemanticValue value,Object meta)throws IOException {
        preflight(definition,value,meta);Store store=store(definition);SemanticValue before=store.read(meta);ItemStack ghost=store.ghost(meta);NBTTagCompound ordinary=store.ordinary(meta);ordinary.removeTag("stackLimitOverride");long eu=(Long)call(store.facts.energy,meta),steam=(Long)call(store.facts.steam,meta);
        call(store.facts.setLimit,meta,SemanticFields.get(value,"stack_limit").bits());
        NBTTagCompound after=store.ordinary(meta);after.removeTag("stackLimitOverride");
        if(!ordinary.equals(after)||(Long)call(store.facts.getLimit,meta)!=SemanticFields.get(value,"stack_limit").bits()||!before.equals(store.read(meta))||!ItemStack.areItemStacksEqual(ghost,store.ghost(meta))||(Long)call(store.facts.energy,meta)!=eu||(Long)call(store.facts.steam,meta)!=steam)throw new IOException("压缩总线限额setter改变原库、ghost或能源");
    }
    @Override public void write(ForgeGregTechMachines.Definition definition,SemanticValue value,NBTTagCompound tag)throws IOException {preflight(definition,value,null);tag.setLong("stackLimitOverride",SemanticFields.get(value,"stack_limit").bits());if(outputPrototype(definition.prototype()))tag.setTag("Inventory",new NBTTagList());}
    @Override public void writeResources(ForgeGregTechMachines.Definition definition,SemanticValue resources,NBTTagCompound tag)throws IOException {store(definition).writeResource(SemanticFields.get(resources,GregTechCompressedInputProfile.RESOURCE),tag);}
    public static String required(ForgeGregTechMachines.Definition definition,SemanticValue state) {
        if(!supported(definition.prototype()))return "";
        if(definition.compressedInput==null)return "压缩总线缺固定AE库存事实";
        String appearance=GregTechHatchBindings.requiredAppearance(definition,state);if(!appearance.isEmpty())return appearance;
        for(String id:definition.compressedInput.configurationProfileIds())if(!definition.profiles.has(id)||GregTechMetaProfiles.values(state,id)==null)return "压缩总线缺固定配置："+id;
        SemanticValue inventory=SemanticFields.get(state,"inventory"),items=SemanticFields.get(inventory,"items");if(inventory!=null&&(SemanticFields.integer(inventory,"slots",-1)!=(inputPrototype(definition.prototype())?1:0)||items==null||items.type!=SemanticValue.Type.LIST||!items.list().isEmpty()))return "压缩总线正式普通库存须保持本族backing且items为空";
        return GregTechCompressedInputProfile.INSTANCE.validate(GregTechMetaProfiles.values(state,GregTechCompressedInputProfile.ID));
    }
    static Store bind(Object[] registry,int id,Object prototype,String canonical,GregTechMetaBindings.Snapshot profiles){
        if(!supported(prototype))return null;
        try{GregTechCompressedInputBinding own=source(profiles);AppearanceFacts fixed=own.appearance;fixed.publication(registry,id,prototype,canonical);return new Store(fixed.policy==Policy.INPUT?new InputFacts(fixed):new OutputFacts(fixed),profiles,own.configuration.profileIds);}
        catch(ReflectiveOperationException|IOException unavailable){ GregTechAbi.expectedFailure(unavailable);
            // 只在事实发布失败处保留原异常；现场仍使用固定快照，不重探或以宽owner回退。
            org.apache.logging.log4j.LogManager.getLogger(GregTechCompressedInputBinding.class).warn("本机压缩总线原生事实准入失败："+canonical+" #"+id,unavailable);
            return null;
        }
    }
    private enum Policy { INPUT, OUTPUT }
    /** 两族只共用本地AE存量ABI；布局、普通配置和原生声明分别由自己的事实子类核准。 */
    private static class AppearanceFacts extends GregTechHatchBindings.AppearanceFacts {
        final Policy policy; final int ordinal;
        AppearanceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            super(prototype); policy = inputPrototype(prototype) ? Policy.INPUT : Policy.OUTPUT;
            ordinal = id - (policy == Policy.INPUT ? 2751 : 2743); String direction = policy == Policy.INPUT ? "input" : "output";
            String expected = String.format(java.util.Locale.ROOT, ordinal < 4 ? "hatch.comp-" + direction + "-bus.tier.%02d" : "hatch.quantum-" + direction + "-bus.tier.%02d", ordinal < 4 ? ordinal : ordinal - 4);
            if (ordinal < 0 || ordinal >= 8 || tierValue != ordinal + 6 || !expected.equals(canonical)) throw gap("压缩总线来源不属本族八个 exact 成品");
        }
        AppearanceFacts(AppearanceFacts fixed) { super(fixed); policy = fixed.policy; ordinal = fixed.ordinal; }
    }
    private abstract static class Facts extends AppearanceFacts {
        final int slots; final long stackCapacity; final Class<?> aeType,busType;
        final Field slotCount,capacity,array; final Method ae,getLimit,setLimit,size,realInventory,getSlots,getAE,insert,slotLimit,save,serialize,aeCreate,aeCount,aeSetCount,aeSave,aeSameType,energy,steam,base,baseMeta,baseId,handler;
        Facts(AppearanceFacts source)throws ReflectiveOperationException,IOException {
            super(source); String exact = type.getName();
            slotCount=field(type,"slotCount",exact,int.class);capacity=field(type,"stackCapacity",exact,long.class);slots=slotCount.getInt(prototype);stackCapacity=capacity.getLong(prototype);
            long[] specs={256L,2048L,16384L,131072L,2097152L,Integer.MAX_VALUE/64L,Integer.MAX_VALUE*64L,Long.MAX_VALUE/64L};if(slots!=(tierValue+1)*(tierValue+1)||stackCapacity!=specs[ordinal])throw gap("压缩总线槽数/额定堆数与发布规格不符");
            Class<?> inv=Class.forName(AEINV,false,type.getClassLoader());aeType=Class.forName("appeng.util.item.AEItemStack",false,type.getClassLoader());busType=Class.forName(exact+"$BusInventory",false,type.getClassLoader());if(busType.getSuperclass()!=inv)throw gap("压缩总线BusInventory父类变化");
            Class<?> iae=Class.forName("appeng.api.storage.data.IAEItemStack",false,type.getClassLoader()),aeStack=Class.forName("appeng.util.item.AEStack",false,type.getClassLoader()),stackInterface=Class.forName("appeng.api.storage.data.IAEStack",false,type.getClassLoader());
            ae=method(type, "getAEInventory", exact, inv);getLimit=method(type, "getStackLimitOverride", exact, long.class);setLimit=method(type, "setStackLimitOverride", exact, void.class, long.class);
             // 核各自声明；调用仍经public AEInventory虚分派。
            size=GregTechInventoryAbi.size(type,policy==Policy.INPUT?exact:COMMON);realInventory=method(type, "getRealInventory", COMMON, ItemStack[].class);
            handler=method(type, "getInventoryHandler", exact, Class.forName("com.cleanroommc.modularui.utils.item.IItemHandlerModifiable",false,type.getClassLoader()));
            getSlots=method(inv, "getSlots", AEINV, int.class);getAE=method(inv, "getAEStackInSlot", AEINV, iae, int.class);
            insert=method(inv, "insertAEItem", AEINV, iae, int.class, iae, boolean.class, boolean.class);slotLimit=method(inv, "getAESlotLimit", AEINV, long.class, int.class, iae);
            array=field(inv,"inventory",inv.getName(),Array.newInstance(iae,0).getClass());
            save=method(type, "saveNBTData", exact, void.class, NBTTagCompound.class);serialize=method(inv, "writeToNBT", AEINV, NBTTagCompound.class, NBTTagCompound.class);
            aeCreate=staticMethod(aeType, "create", aeType.getName(), aeType, ItemStack.class);
            aeCount=method(aeType, "getStackSize", aeStack.getName(), long.class);aeSetCount=method(aeType, "setStackSize", aeStack.getName(), stackInterface, long.class);aeSave=method(aeType, "writeToNBT", aeType.getName(), void.class, NBTTagCompound.class);aeSameType=iae.getMethod("isSameType",ItemStack.class);
            energy=method(type, "getEUVar", META, long.class);steam=method(type, "getSteamVar", META, long.class);
            base=method(type, "getBaseMetaTileEntity", META, Class.forName("gregtech.api.interfaces.tileentity.IGregTechTileEntity",false,type.getClassLoader()));Class<?> tile=Class.forName("gregtech.api.metatileentity.BaseMetaTileEntity",false,type.getClassLoader());baseMeta=method(tile, "getMetaTileEntity", tile.getName(), Class.forName("gregtech.api.interfaces.metatileentity.IMetaTileEntity",false,type.getClassLoader()));baseId=method(tile, "getMetaTileID", tile.getName(), int.class);
        }
        abstract int ordinarySlots(boolean prototype);
        abstract void layout(Object meta,ItemStack[] raw,Object inventory)throws IOException;
        void shape(Object meta)throws IOException {
            try{if(registryField.get(null)!=registry||id<0||id>=registry.length||registry[id]!=prototype||meta==null||meta.getClass()!=type||tier.getByte(meta)!=tierValue||slotCount.getInt(meta)!=slots||capacity.getLong(meta)!=stackCapacity||!canonical.equals(call(name,meta))||(Integer)call(size,meta)!=0)throw gap("压缩总线固定身份/槽数/容量或原公开库存状态变化");
                ItemStack[] raw=(ItemStack[])call(realInventory,meta);Object inventory=call(ae,meta);
                if(raw==null||raw.length!=ordinarySlots(meta==prototype))throw gap("压缩总线底层普通库存布局与本族事实不符");
                if(meta==prototype){if(inventory!=null||call(handler,meta)!=null)throw gap("压缩总线原型AE库/handler应为null");}
                else{if(inventory==null||inventory.getClass()!=busType||(Integer)call(getSlots,inventory)!=slots||Array.getLength(array.get(inventory))!=slots)throw gap("压缩总线现场AE类/槽数不符");
                    Object tile=call(base,meta);if(tile==null||call(baseMeta,tile)!=meta||(Integer)call(baseId,tile)!=id)throw gap("压缩总线原载体身份变化");}
                layout(meta,raw,inventory);
                if((Long)call(energy,meta)!=0||(Long)call(steam,meta)!=0)throw gap("压缩总线本地库存能力不承担非零EU/steam");
            }catch(IllegalAccessException failure){throw new IOException("压缩总线公开事实读取失败",failure);}
        }
    }
    private static final class InputFacts extends Facts {
        final Class<?> proxyType;
        InputFacts(AppearanceFacts source)throws ReflectiveOperationException,IOException {
            super(source);
            proxyType=Class.forName(TYPE+"$1",false,type.getClassLoader());
            for(String field:new String[]{"disableSort","disableFilter","disableLimited"}){Field cfg=type.getField(field);if(!cfg.getDeclaringClass().getName().equals(INPUT)||cfg.getType()!=boolean.class||Modifier.isStatic(cfg.getModifiers())||Modifier.isFinal(cfg.getModifiers()))throw gap("压缩输入总线父配置字段ABI不符："+field);}
            Field recipe=type.getField("mRecipeMap");if(!recipe.getDeclaringClass().getName().equals(INPUT)||!recipe.getType().getName().equals("gregtech.api.recipe.RecipeMap")||Modifier.isStatic(recipe.getModifiers())||Modifier.isFinal(recipe.getModifiers()))throw gap("压缩输入总线父recipe字段ABI不符");

            shape(prototype);
        }
        @Override int ordinarySlots(boolean prototype){return prototype?0:1;}
        @Override void layout(Object meta,ItemStack[] raw,Object inventory)throws IOException {
            if(meta==prototype)return;
            if(raw[0]!=null&&raw[0].stackSize!=0)throw gap("压缩输入总线raw0不是零数量ghost");
            Object proxy=call(handler,meta);if(proxy==null||proxy.getClass()!=proxyType)throw gap("压缩输入总线现场handler不是原proxy");
        }
    }
    private static final class OutputFacts extends Facts {
        OutputFacts(AppearanceFacts source)throws ReflectiveOperationException,IOException {
            super(source);

            // MetaTileEntity在Common之上覆写setter；反射getMethod按最近public声明者核，不按底层数组实现猜。
            GregTechInventoryAbi.set(type,META);

            shape(prototype);
        }
        @Override int ordinarySlots(boolean prototype){return 0;}
        @Override void layout(Object meta,ItemStack[] raw,Object inventory)throws IOException {
            if(meta!=prototype&&call(handler,meta)!=inventory)throw gap("压缩输出总线handler必须为原本机AE库，不是输入proxy");
        }
    }
    private static final class Decoded {final SemanticValue value;final String problem;Decoded(SemanticValue value,String problem){this.value=value;this.problem=problem;}}
    public static final class Store {
        private final Facts facts;private final GregTechMetaBindings.Snapshot profiles;
        private final Set<String> configurationProfileIds;
        private Store(Facts facts,GregTechMetaBindings.Snapshot profiles,Set<String> configurationProfileIds){this.facts=facts;this.profiles=profiles;this.configurationProfileIds=configurationProfileIds;}
        Store withProfiles(GregTechMetaBindings.Snapshot profiles){return new Store(facts,profiles,configurationProfileIds);}
        /** 所属固定Binding的有序配置维度；用途派生沿用同一不可变声明。 */
        public Set<String> configurationProfileIds(){return configurationProfileIds;}
        public int slots(){return facts.slots;}
        public int ordinarySlots(){return facts.ordinarySlots(false);}
        NBTTagCompound ordinary(Object meta)throws IOException {facts.shape(meta);NBTTagCompound source=new NBTTagCompound();call(facts.save,meta,source);source.removeTag("inv");return source;}
        public void shape(Object meta)throws IOException{facts.shape(meta);}
        ItemStack ghost(Object meta)throws IOException {facts.shape(meta);if(facts.policy==Policy.OUTPUT)return null;ItemStack raw=((ItemStack[])call(facts.realInventory,meta))[0];return raw==null?null:raw.copy();}
        private Decoded decode(NBTTagCompound source)throws IOException {
            List<SemanticValue> entries=new ArrayList<>();String problem="";
            if(!source.hasKey("inv",10)||!source.getCompoundTag("inv").hasKey("inv",9))return new Decoded(GregTechCompressedInputProfile.empty(),"压缩库缺完整inv.inv列表");
            NBTTagCompound root=source.getCompoundTag("inv");NBTTagList list=(NBTTagList)root.getTag("inv");
            if(root.func_150296_c().size()!=1||list.tagCount()>facts.slots||list.tagCount()>0&&list.func_150303_d()!=10)problem="压缩库inv布局/额外根不符合固定槽数";
            int[] seen=new int[facts.slots];for(int i=0;i<list.tagCount();i++){NBTTagCompound raw=list.getCompoundTagAt(i);int index=raw.hasKey("index",3)?raw.getInteger("index"):-1;if(index>=0&&index<seen.length)seen[index]++;}
            SemanticValue[] slots=new SemanticValue[facts.slots];
            for(int i=0;i<list.tagCount();i++){NBTTagCompound raw=list.getCompoundTagAt(i);int index=raw.hasKey("index",3)?raw.getInteger("index"):-1;
                if(index<0||index>=seen.length||seen[index]!=1){problem="压缩库index缺失/重复/越界，保留raw";continue;}
                try{if(!raw.hasKey("Cnt",4)||raw.getLong("Cnt")<0||!raw.hasKey("Count",1)||raw.getByte("Count")!=0)throw gap("AE Count须BYTE0、Cnt须非负LONG");
                    NBTTagCompound item=(NBTTagCompound)raw.copy();for(String key:new String[]{"index","Cnt","Req","Craft","ReqMade","UsedPercent"})item.removeTag(key);item.setByte("Count",(byte)1);
                    ItemStack stack=ItemStack.loadItemStackFromNBT(item);if(stack==null)throw gap("压缩库原物品身份不可恢复");SemanticValue template=GregTechTemplateItems.materialTemplate(stack);
                    try{GregTechDigitalChestProfile.validateItem(template);}catch(IllegalArgumentException invalid){throw gap(invalid.getMessage());}
                    if(!item.equals(GregTechTemplateItems.restoreMaterialTemplate(template).writeToNBT(new NBTTagCompound())))throw gap("AE模板有未知额外根/不可恢复编码");
                    slots[index]=GregTechCompressedInputProfile.entry(index,template,raw.getLong("Cnt"));
                    String flags=flags(raw);if(!flags.isEmpty())problem=flags;
                    Object ae=create(template,raw.getLong("Cnt"));NBTTagCompound normal=new NBTTagCompound();call(facts.aeSave,ae,normal);normal.setByte("Count",(byte)1);for(String key:new String[]{"Cnt","Req","Craft","ReqMade","UsedPercent"})normal.removeTag(key);
                    if(!item.equals(normal))problem="AE正规化改变完整item键（含空tag折null），保留raw";
                }catch(IOException invalid){problem="压缩库槽"+index+":"+invalid.getMessage();}
            }
            java.util.Set<SemanticValue> overflow=new java.util.HashSet<>();Map<SemanticValue,Long> totals=new LinkedHashMap<>();
            for(SemanticValue entry:slots)if(entry!=null){SemanticValue key=SemanticFields.get(entry,"item");try{totals.put(key,Math.addExact(totals.getOrDefault(key,0L),GregTechCompressedInputProfile.amount(entry)));}catch(ArithmeticException invalid){overflow.add(key);problem="压缩库同完整key合计超过LONG，保留其它已知key与raw";}}
            for(SemanticValue entry:slots)if(entry!=null&&!overflow.contains(SemanticFields.get(entry,"item")))entries.add(entry);
            return new Decoded(GregTechCompressedInputProfile.value(entries),problem);
        }
        public void requireResource(SemanticValue value)throws IOException {
            try{GregTechCompressedInputProfile.totals(value);}catch(IllegalArgumentException|ArithmeticException invalid){throw gap(invalid.getMessage());}
            List<SemanticValue> known=new ArrayList<>();
            for(SemanticValue entry:SemanticFields.get(value,"slots").list()){
                if(SemanticFields.integer(entry,"slot",-1)>=facts.slots)throw gap("压缩库正式槽超固定AE布局");SemanticValue key=SemanticFields.get(entry,"item");Object ae=create(key,GregTechCompressedInputProfile.amount(entry));
                NBTTagCompound tag=new NBTTagCompound();call(facts.aeSave,ae,tag);NBTTagCompound raw=templateTag(key);for(String field:new String[]{"Cnt","Req","Craft","ReqMade","UsedPercent"})tag.removeTag(field);tag.setByte("Count",(byte)1);
                if(!raw.equals(tag))throw gap("AE无法无损表示正式完整item键，包含空tag折null边界");
                for(SemanticValue previous:known)if(!previous.equals(key)&&Boolean.TRUE.equals(call(facts.aeSameType,ae,GregTechTemplateItems.restoreMaterialTemplate(previous))))throw gap("AE等价合并不同正式完整key，不能无损计量");
                known.add(key);
            }
        }
        public void require(SemanticValue state)throws IOException {
            for(String id:configurationProfileIds)if(!profiles.has(id)||GregTechMetaProfiles.values(state,id)==null)throw gap("压缩库缺固定或正式配置："+id);
            String cfg=GregTechCompressedInputProfile.INSTANCE.validate(GregTechMetaProfiles.values(state,GregTechCompressedInputProfile.ID));if(!cfg.isEmpty())throw gap(cfg);if(GregTechCompressedInputProfile.resource(state)!=null)requireResource(GregTechCompressedInputProfile.resource(state));
            SemanticValue resources=SemanticFields.get(state,"resources");if(resources!=null)for(String key:resources.propertyValues().keySet()){
                if(key.equals(GregTechCompressedInputProfile.RESOURCE))continue;SemanticValue value=SemanticFields.get(resources,key);
                if((key.equals("stored_energy")||key.equals("stored_steam"))&&value.type==SemanticValue.Type.LONG&&value.bits()==0||key.equals("fluids")&&value.type==SemanticValue.Type.PROPERTIES&&value.propertyValues().isEmpty())continue;throw gap("压缩库不承担额外资源："+key);}
        }
        public SemanticValue read(Object meta)throws IOException {
            facts.shape(meta);if(meta==facts.prototype)throw gap("压缩总线原型nullAE不能作现场存量");Object inventory=call(facts.ae,meta);NBTTagCompound save=new NBTTagCompound();call(facts.save,meta,save);Decoded result=decode(save);if(!result.problem.isEmpty())throw gap(result.problem);
            Object array;try{array=facts.array.get(inventory);}catch(IllegalAccessException failure){throw new IOException("读取原公开AE数组失败",failure);}
            for(int i=0;i<facts.slots;i++){Object stack=Array.get(array,i);if(stack!=call(facts.getAE,inventory,i))throw gap("压缩库数组与编号getter不符");SemanticValue entry=GregTechCompressedInputProfile.slot(result.value,i);
                if((stack==null)!=(entry==null)||stack!=null&&(stack.getClass()!=facts.aeType||(Long)call(facts.aeCount,stack)!=GregTechCompressedInputProfile.amount(entry)))throw gap("压缩库Cnt与原AE getter不符");}
            return result.value;
        }
        public SemanticValue configurationState(Object meta,SemanticValue target)throws IOException {return SemanticFields.with(target,"resources",SemanticFields.with(SemanticFields.get(target,"resources"),GregTechCompressedInputProfile.RESOURCE,read(meta)));}
        public void preflightConfiguration(ForgeGregTechMachines.Definition definition,Object meta,SemanticValue target)throws IOException {require(target);definition.profiles.preflight(definition,configurationState(meta,target),meta);}
        public void requireSurvival(SemanticValue state,SemanticValue before)throws IOException {
            require(state);if(GregTechCompressedInputProfile.resource(state)==null)return;
            long[] delta=deltas(state,before);long limit=SemanticFields.get(GregTechMetaProfiles.values(state,GregTechCompressedInputProfile.ID),"stack_limit").bits();
            SemanticValue target=GregTechCompressedInputProfile.resource(state);boolean limited=facts.policy==Policy.INPUT&&SemanticFields.flag(GregTechMetaProfiles.values(state,GregTechMetaProfiles.INPUT_BUS),"stack_limit_enabled");
            for(int i=0;i<delta.length;i++)if(delta[i]>0){SemanticValue entry=GregTechCompressedInputProfile.slot(target,i),key=SemanticFields.get(entry,"item");ItemStack item=GregTechTemplateItems.restoreMaterialTemplate(key);long cap;
                try{cap=Math.multiplyExact((long)item.getMaxStackSize(),limit);}catch(ArithmeticException overflow){throw gap("目标stack_limit乘物品maxStack超LONG");}
                if(cap<=0||GregTechCompressedInputProfile.amount(entry)>cap)throw gap("目标限额不容纳正差量");
                requireItemAllowed(state,facts.prototype,item);
                if(limited)for(int j=0;j<i;j++){SemanticValue earlier=GregTechCompressedInputProfile.slot(target,j);if(earlier!=null&&key.equals(SemanticFields.get(earlier,"item")))throw gap("原limited模式拒同key第二槽，保留现场");}
            }
        }
        private void requireItemAllowed(SemanticValue state,Object meta,ItemStack item)throws IOException {
            if(facts.policy==Policy.INPUT){
                if(!GregTechMetaInputBusBinding.targetItemAllowed(profiles,state,meta,item))throw gap("压缩输入总线当前过滤/recipe拒绝该物品");
                return;
            }
            SemanticValue config=GregTechMetaProfiles.values(state,GregTechHatchProfiles.ITEM_OUTPUT_ID);
            String problem=GregTechHatchProfiles.ITEM_OUTPUT.validate(config);if(!problem.isEmpty())throw gap(problem);
            GTUtility.ItemId id=GTUtility.ItemId.create(item);SemanticValue locked=SemanticFields.get(config,"locked_item");
            // 与原ItemEjectionHelper相同：只限制本次新增，原库在改锁前形成的其它key仍保留。
            if(!locked.propertyValues().isEmpty()&&!id.matches(ForgeInventoryCodec.stack(locked)))throw gap("压缩输出总线目标锁拒绝新增物品的完整键");
            if(meta!=facts.prototype){
                if(!(meta instanceof IOutputBus))throw gap("压缩输出总线缺原本机过滤接口");
                IOutputBus output=(IOutputBus)meta;
                if(output.isFiltered()&&!output.isFilteredToItem(id))throw gap("压缩输出总线当前锁拒绝新增物品的完整键");
            }
        }
        public Session prepare(Object meta,SemanticValue target,boolean simulate)throws IOException {require(target);SemanticValue before=read(meta);requireSurvival(target,before);long[] delta=deltas(target,before);Session session=new Session(this,meta,target,before,delta);session.limits();if(simulate)session.simulate();return session;}
        private long[] deltas(SemanticValue state,SemanticValue before)throws IOException {SemanticValue target=GregTechCompressedInputProfile.resource(state);try{GregTechCompressedInputProfile.delta(target,before);}catch(IllegalArgumentException|ArithmeticException conflict){throw gap(conflict.getMessage());}if(GregTechCompressedInputProfile.addsZero(target,before))throw gap("压缩库新增零数量身份没有正常配置入口");long[] result=new long[facts.slots];for(int i=0;i<result.length;i++)result[i]=Math.subtractExact(GregTechCompressedInputProfile.amount(GregTechCompressedInputProfile.slot(target,i)),GregTechCompressedInputProfile.amount(GregTechCompressedInputProfile.slot(before,i)));return result;}
        public void verifyRestored(ForgeGregTechMachines.Definition definition,Object meta,SemanticValue target)throws IOException {require(target);if(GregTechCompressedInputProfile.resource(target)!=null&&!GregTechCompressedInputProfile.resource(target).equals(read(meta)))throw new IOException("压缩库native新MTE完整Cnt/key布局读回不符");if(facts.policy==Policy.INPUT)GregTechMetaCircuitBinding.verify(definition,target,meta);
            else{
                String id=club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHatchProfiles.ITEM_OUTPUT_ID;GregTechMetaBindings.Binding binding=profiles.binding(id);NBTTagCompound source=ordinary(meta);
                if(binding==null||!Objects.equals(GregTechMetaProfiles.values(target,id),binding.capture(definition,source,(NBTTagCompound)source.copy(),0)))throw new IOException("压缩输出总线原load后完整锁定物品读回不符");
            }
        }
        /** 完整新恢复没有原库可保留，必须在编码/移除前核准。 */
        public void requireNewResource(SemanticValue state)throws IOException {if(GregTechCompressedInputProfile.resource(state)!=null)requireFreshResource(GregTechCompressedInputProfile.resource(state));}
        /** 原位配置可保留已经自然形成的零身份，不能从空/正量或其它key新造一个零身份。 */
        public void requireRetainedZero(Object meta,SemanticValue state)throws IOException {
            require(state);if(GregTechCompressedInputProfile.resource(state)==null)return;
            SemanticValue before=read(meta),target=GregTechCompressedInputProfile.resource(state);
            for(SemanticValue entry:SemanticFields.get(target,"slots").list())if(GregTechCompressedInputProfile.amount(entry)==0){
                SemanticValue held=GregTechCompressedInputProfile.slot(before,SemanticFields.integer(entry,"slot",-1));
                if(!entry.equals(held))throw gap("压缩库原位配置只能保留原槽完整相同的自然零身份");
            }
        }
        private void requireFreshResource(SemanticValue value)throws IOException {
            try{GregTechCompressedInputProfile.totals(value);}catch(IllegalArgumentException|ArithmeticException invalid){throw gap(invalid.getMessage());}
            // 自然运行的零身份可读取并保原库；fresh编码不能把内部残余重造为玩家零模板配置。
            for(SemanticValue entry:SemanticFields.get(value,"slots").list())
                if(GregTechCompressedInputProfile.amount(entry)==0)throw gap("压缩库零数量身份尚无正常玩法的完整恢复能力，保留来源与已知资源");
            requireResource(value);
        }
        void writeResource(SemanticValue value,NBTTagCompound tag)throws IOException {requireResource(value);NBTTagList list=new NBTTagList();for(SemanticValue entry:SemanticFields.get(value,"slots").list()){Object ae=create(SemanticFields.get(entry,"item"),GregTechCompressedInputProfile.amount(entry));NBTTagCompound raw=new NBTTagCompound();call(facts.aeSave,ae,raw);raw.setInteger("index",SemanticFields.integer(entry,"slot",-1));list.appendTag(raw);}NBTTagCompound inv=new NBTTagCompound();inv.setTag("inv",list);tag.setTag("inv",inv);}
        private Object create(SemanticValue key,long count)throws IOException {Object ae=call(facts.aeCreate,null,GregTechTemplateItems.restoreMaterialTemplate(key));if(ae==null||ae.getClass()!=facts.aeType)throw gap("AEItemStack.create未返回固定原类型");call(facts.aeSetCount,ae,count);return ae;}
        private NBTTagCompound templateTag(SemanticValue key)throws IOException{return GregTechTemplateItems.restoreMaterialTemplate(key).writeToNBT(new NBTTagCompound());}
    }
    public static final class Session {
        private final Store store;private final Object meta,inventory,array,backing,proxy;private final SemanticValue state,before;private final long[] delta;private final ItemStack ghost;private final NBTTagCompound ordinary;private final ItemStack[] templates;
        Session(Store store,Object meta,SemanticValue state,SemanticValue before,long[] delta)throws IOException {this.store=store;this.meta=meta;this.state=state;this.before=before;this.delta=delta;inventory=call(store.facts.ae,meta);backing=call(store.facts.realInventory,meta);proxy=call(store.facts.handler,meta);try{array=store.facts.array.get(inventory);}catch(IllegalAccessException failure){throw new IOException("AE公开数组读取失败",failure);}ghost=store.ghost(meta);ordinary=store.ordinary(meta);templates=new ItemStack[delta.length];
            for(int i=0;i<delta.length;i++)if(delta[i]>0)templates[i]=GregTechTemplateItems.restoreMaterialTemplate(SemanticFields.get(GregTechCompressedInputProfile.slot(GregTechCompressedInputProfile.resource(state),i),"item"));
        }
        private void references()throws IOException {store.shape(meta);
            for(int i=0;i<templates.length;i++)if(templates[i]!=null){SemanticValue key=SemanticFields.get(GregTechCompressedInputProfile.slot(GregTechCompressedInputProfile.resource(state),i),"item");
                if(net.minecraft.item.Item.itemRegistry.getObject(SemanticFields.text(key,"identity"))!=templates[i].getItem())throw gap("压缩库本次完整物品原生引用变化");}
            try{if(call(store.facts.ae,meta)!=inventory||store.facts.array.get(inventory)!=array||call(store.facts.realInventory,meta)!=backing||call(store.facts.handler,meta)!=proxy||!ItemStack.areItemStacksEqual(ghost,store.ghost(meta))||!ordinary.equals(store.ordinary(meta)))throw gap("压缩库行动中库/ghost引用或内容变化");}catch(IllegalAccessException failure){throw new IOException("AE数组引用读取失败",failure);}}
        private Object input(int slot)throws IOException {
            store.requireItemAllowed(state,meta,templates[slot]);
            Object value=call(store.facts.aeCreate,null,templates[slot].copy());
            if(value==null||value.getClass()!=store.facts.aeType)throw gap("本次AE输入不是固定原类型");call(store.facts.aeSetCount,value,delta[slot]);return value;
        }
        void limits()throws IOException {
            long limit=SemanticFields.get(GregTechMetaProfiles.values(state,GregTechCompressedInputProfile.ID),"stack_limit").bits();SemanticValue target=GregTechCompressedInputProfile.resource(state);
            boolean limited=store.facts.policy==Policy.INPUT&&SemanticFields.flag(GregTechMetaProfiles.values(state,GregTechMetaProfiles.INPUT_BUS),"stack_limit_enabled");
            for(int i=0;i<delta.length;i++)if(delta[i]>0){SemanticValue entry=GregTechCompressedInputProfile.slot(target,i),key=SemanticFields.get(entry,"item");ItemStack item=GregTechTemplateItems.restoreMaterialTemplate(key);long capacity;
                try{capacity=Math.multiplyExact((long)item.getMaxStackSize(),limit);}catch(ArithmeticException overflow){throw gap("目标stack_limit与物品maxStack乘法超LONG");}
                if(capacity<=0||GregTechCompressedInputProfile.amount(entry)>capacity)throw gap("目标stack_limit不容纳本槽正差量");
                if(limited)for(int j=0;j<i;j++){SemanticValue earlier=GregTechCompressedInputProfile.slot(target,j);if(earlier!=null&&key.equals(SemanticFields.get(earlier,"item")))throw gap("原limited模式拒绝同key第二槽，保留现场");}
            }
        }
        public List<Material> materials(){return GregTechDigitalChestProfile.materials(GregTechCompressedInputProfile.delta(GregTechCompressedInputProfile.resource(state),before));}
        public void simulate()throws IOException {
            references();limits();if(!before.equals(store.read(meta)))throw gap("压缩库expected四维布局已变化");
            for(int i=0;i<delta.length;i++)if(delta[i]>0){Object input=input(i);long nativeLimit=(Long)call(store.facts.slotLimit,inventory,i,input);long configured=SemanticFields.get(GregTechMetaProfiles.values(state,GregTechCompressedInputProfile.ID),"stack_limit").bits();ItemStack template=GregTechTemplateItems.restoreMaterialTemplate(SemanticFields.get(GregTechCompressedInputProfile.slot(GregTechCompressedInputProfile.resource(state),i),"item"));if(nativeLimit!=Math.multiplyExact((long)template.getMaxStackSize(),configured))throw gap("原getAESlotLimit与checked目标限额不符");
                Object remainder;
                try{remainder=call(store.facts.insert,inventory,i,input,true,false);}
                catch(IOException failure){
                    try{references();if(!before.equals(store.read(meta)))throw new Uncertain("原AE模拟异常并改变整库存量");}
                    catch(Uncertain changed){throw changed;}catch(IOException unreadable){throw new Uncertain("原AE模拟异常后无法确认wholebus不变");}
                    throw failure;
                }
                try{references();if(!before.equals(store.read(meta)))throw new Uncertain("原AE模拟改变整库存量");}
                catch(Uncertain changed){throw changed;}catch(IOException unreadable){throw new Uncertain("原AE模拟后库/ghost/引用不可确认");}
                if(remainder!=null)throw gap("原AE定点模拟拒绝全部LONG差量");}
        }
        public List<Material> write()throws IOException { return write(null); }
        public List<Material> write(GregTechResourceOperations.WriteBoundary boundary)throws IOException {
            simulate();SemanticValue expected=before;Map<SemanticValue,Long> used=new LinkedHashMap<>();
            for(int i=0;i<delta.length;i++)if(delta[i]>0){references();if(!expected.equals(store.read(meta)))throw new IOException("压缩库写入中发生重入/现场变化");SemanticValue target=GregTechCompressedInputProfile.slot(GregTechCompressedInputProfile.resource(state),i),key=SemanticFields.get(target,"item");long held=GregTechCompressedInputProfile.amount(GregTechCompressedInputProfile.slot(expected,i));Object input=input(i);if(boundary!=null)boundary.begin();Object remainder=call(store.facts.insert,inventory,i,input,false,false);
                if(remainder!=null&&(remainder.getClass()!=store.facts.aeType||!Boolean.TRUE.equals(call(store.facts.aeSameType,remainder,templates[i]))))throw new IOException("原AE返回余量的完整物品类型不符");long returned=remainder==null?0:(Long)call(store.facts.aeCount,remainder);references();SemanticValue after=store.read(meta);SemanticValue actual=GregTechCompressedInputProfile.slot(after,i);long increase=Math.subtractExact(GregTechCompressedInputProfile.amount(actual),held);
                List<SemanticValue> entries=new ArrayList<>();for(int n=0;n<delta.length;n++){SemanticValue value=n==i?target:GregTechCompressedInputProfile.slot(expected,n);if(value!=null)entries.add(value);}expected=GregTechCompressedInputProfile.value(entries);
                if(returned<0||returned>delta[i]||Math.subtractExact(delta[i],returned)!=delta[i]||increase!=delta[i]||!expected.equals(after))throw new IOException("原AE返回余量/真实Cnt差量/完整key或未写槽守恒不符");used.put(key,Math.addExact(used.getOrDefault(key,0L),increase));}
            if(!GregTechCompressedInputProfile.resource(state).equals(store.read(meta)))throw new IOException("压缩库完整正式布局读回不符");return GregTechDigitalChestProfile.materials(used);
        }
    }
    public static final class Uncertain extends IOException {public Uncertain(String message){super(message);}}
    private static String flags(NBTTagCompound raw){
        if(raw.hasKey("Req")&&(!raw.hasKey("Req",4)||raw.getLong("Req")!=0)||raw.hasKey("Craft")&&(!raw.hasKey("Craft",1)||raw.getByte("Craft")!=0)||raw.hasKey("ReqMade")&&(!raw.hasKey("ReqMade",4)||raw.getLong("ReqMade")!=0)||raw.hasKey("UsedPercent")&&(!raw.hasKey("UsedPercent",5)||Float.floatToIntBits(raw.getFloat("UsedPercent"))!=0))return "AE请求/合成/占用字段不是普通本地默认值，保留raw";return "";
    }
    private static ForgeBlockContent.HostEncodingGap gap(String message){return new ForgeBlockContent.HostEncodingGap(message);}
}
