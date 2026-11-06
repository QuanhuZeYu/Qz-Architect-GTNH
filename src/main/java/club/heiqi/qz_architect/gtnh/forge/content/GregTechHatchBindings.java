package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.lang.reflect.Method;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHatchAppearance;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHatchProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeInventoryCodec;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;
import club.heiqi.qz_architect.platform.forge.content.InventoryCapture;

/** 265标准仓室只组合精确持久闭包；复杂GT类型保持Object，反射与命名能力在probe时冻结。 */
public final class GregTechHatchBindings implements GregTechMetaBindings.Binding {
    public static final String INPUT = "gregtech.api.metatileentity.implementations.MTEHatchInput";
    public static final String MUFFLER = "gregtech.api.metatileentity.implementations.MTEHatchMuffler";
    public static final String HUMONGOUS = "bartworks.common.tileentities.tiered.MTEHumongousInputHatch";
    public static final String OUTPUT = "gregtech.api.metatileentity.implementations.MTEHatchOutput";
    public static final String OUTPUT_BUS = "gregtech.api.metatileentity.implementations.MTEHatchOutputBus";
    public static final String ENERGY = "gregtech.api.metatileentity.implementations.MTEHatchEnergy", DYNAMO = "gregtech.api.metatileentity.implementations.MTEHatchDynamo";
    public static final String ENERGY_MULTI = "tectech.thing.metaTileEntity.hatch.MTEHatchEnergyMulti", DYNAMO_MULTI = "tectech.thing.metaTileEntity.hatch.MTEHatchDynamoMulti";
    private static final String HATCH = "gregtech.api.metatileentity.implementations.MTEHatch";
    private static final String TANK = "gregtech.api.metatileentity.implementations.MTEBasicTank";
    private static final String TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock";
    private static final String META = "gregtech.api.metatileentity.MetaTileEntity";
    private static final String COMMON = "gregtech.api.metatileentity.CommonMetaTileEntity";
    /** 下标只用于宿主BYTE编码，正式负载始终使用右侧命名模式。 */
    private static final String[] NATIVE_MODES = {GregTechHatchProfiles.ITEMS_STEAM_FLUIDS, GregTechHatchProfiles.ITEMS_STEAM,
        GregTechHatchProfiles.STEAM_FLUIDS, GregTechHatchProfiles.STEAM, GregTechHatchProfiles.ITEMS_FLUIDS,
        GregTechHatchProfiles.ITEMS, GregTechHatchProfiles.FLUIDS, GregTechHatchProfiles.DISABLED,
        GregTechHatchProfiles.ITEMS_LOCKED_FLUID, GregTechHatchProfiles.LOCKED_FLUID};
    private enum Kind { APPEARANCE, FLUID, ITEM, INPUT }
    private final Kind kind;
    private final GregTechMetaProfiles.Profile profile;
    private volatile Map<Class<?>, Access> accesses = Collections.emptyMap();
    private GregTechHatchBindings(Kind kind, GregTechMetaProfiles.Profile profile) { this.kind = kind; this.profile = profile; }
    public static GregTechHatchBindings appearance() { return new GregTechHatchBindings(Kind.APPEARANCE, GregTechHatchProfiles.APPEARANCE); }
    public static GregTechHatchBindings fluidOutput() { return new GregTechHatchBindings(Kind.FLUID, GregTechHatchProfiles.FLUID_OUTPUT); }
    public static GregTechHatchBindings itemOutput() { return new GregTechHatchBindings(Kind.ITEM, GregTechHatchProfiles.ITEM_OUTPUT); }
    public static GregTechHatchBindings fluidInput() { return new GregTechHatchBindings(Kind.INPUT, GregTechHatchProfiles.FLUID_INPUT); }
    private static boolean inputType(String type) { return INPUT.equals(type) || HUMONGOUS.equals(type) || GregTechMultiInputBinding.TYPE.equals(type) || GregTechSolidifierBinding.TYPE.equals(type) || GregTechAirIntakeBinding.supportedType(type); }
    public static boolean inputPrototype(Object prototype) { return prototype != null && inputType(prototype.getClass().getName()); }
    static boolean humongous(Object prototype) { return prototype != null && HUMONGOUS.equals(prototype.getClass().getName()); }
    private static boolean fluidType(String type) { return OUTPUT.equals(type); }
    private static boolean itemType(String type) { return OUTPUT_BUS.equals(type) || GregTechCompressedInputBinding.OUTPUT_TYPE.equals(type) || GregTechGtppBusBinding.outputType(type); }
    private static boolean energyType(String type) { return ENERGY.equals(type) || DYNAMO.equals(type) || ENERGY_MULTI.equals(type) || DYNAMO_MULTI.equals(type); }
    /** 仅普通本地能源端口四exact；Tunnel/Wireless/Debug与未知子类不借同名方法准入。 */
    public static boolean energyPrototype(Object prototype) { return prototype != null && energyType(prototype.getClass().getName()); }
    /** 普通Muffler仅九个已核原型，未知高级排气仓不借appearance准入。 */
    public static boolean mufflerPrototype(Object prototype) { return prototype != null && MUFFLER.equals(prototype.getClass().getName()); }
    /** 仅供共同wrapper选择已核分支；实际受理仍须检查Definition固定profile与完整目标。 */
    public static boolean outputPrototype(Object prototype) {
        return prototype != null && (fluidType(prototype.getClass().getName()) || itemType(prototype.getClass().getName()));
    }
    /** 标准仓、既有downlink及四种本地能源端口的配置入口，输出分类仍保持原范围。 */
    public static boolean configurationPrototype(Object prototype) {
        return prototype != null && (inputType(prototype.getClass().getName()) || outputPrototype(prototype) || GregTechDroneBinding.isDownlink(prototype) || energyPrototype(prototype) || mufflerPrototype(prototype));
    }
    private boolean accepts(Class<?> type) {
        String name = type.getName();
        return kind == Kind.FLUID ? fluidType(name) : kind == Kind.ITEM ? itemType(name) : kind == Kind.INPUT ? inputType(name)
            : inputType(name) || fluidType(name) || itemType(name) || GregTechDroneBinding.DOWNLINK.equals(name) || energyType(name) || MUFFLER.equals(name);
    }
    @Override public java.util.Set<Integer> hiddenInventorySlots(ForgeGregTechMachines.Definition definition) {
        return humongous(definition.prototype())?Collections.singleton(2):Collections.emptySet();
    }
    @Override public boolean probe(Object prototype) {
        // 观察只消费固定来源资料；配置ABI、容量与真实库存由所属binding独立准入。
        if(kind==Kind.APPEARANCE)return prototype!=null&&(accepts(prototype.getClass())
            ||ForgeGregTechMachines.inherits(prototype.getClass(),"gregtech.api.metatileentity.implementations.MTEHatchInputBus")
            ||GregTechHeatSensorBinding.supported(prototype)||GregTechPHSensorBinding.supported(prototype)
            ||GregTechToxicSensorBinding.supported(prototype)||GregTechNeutronSensorBinding.supported(prototype)||GregTechMEInputBinding.supported(prototype)||GregTechMEOutputBinding.supported(prototype)||GregTechDataAccessBinding.supported(prototype)||GregTechDataEndpointBinding.supported(prototype)||GregTechMaintenanceBinding.supported(prototype)||GregTechRackBinding.supported(prototype)||GregTechObjectHolderBinding.supported(prototype)||GregTechUncertaintyBinding.supported(prototype)||GregTechCokeBinding.hatch(prototype)||GregTechAdvancedMufflerBinding.supported(prototype));
        if (prototype == null || !accepts(prototype.getClass())) return false;
        synchronized (this) {
            Access published = accesses.get(prototype.getClass());
            if (published != null) {
                try { published.nativeAvailable(prototype); return true; }
                catch (IOException unavailable) { return false; }
            }
            try {
                Access access = new Access(prototype.getClass(), kind);
                access.nativeAvailable(prototype);
                Map<Class<?>, Access> next = new HashMap<>(accesses);
                next.put(prototype.getClass(), access);
                accesses = Collections.unmodifiableMap(next);
                return true;
            } catch (ReflectiveOperationException | LinkageError | IOException unavailable) { return false; }
        }
    }
    private Access access(ForgeGregTechMachines.Definition definition) throws IOException {
        Access access = accesses.get(definition.prototype().getClass());
        if (access == null) throw gap("GT仓原型不在已发布的精确binding快照内");
        return access;
    }
    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound source,
        NBTTagCompound physical, int slots) throws IOException {
        Access access = kind==Kind.APPEARANCE?null:access(definition);
        if (humongous(definition.prototype())) {
            if(definition.inputFacts==null)throw gap("Humongous来源缺少固定布局事实");
            String layout=definition.inputFacts.sourceProblem(source,slots);if(!layout.isEmpty())throw gap(layout);
        }
        if(mufflerPrototype(definition.prototype())) {
            if(definition.mufflerFacts==null)throw gap("Muffler来源缺少固定零槽零资源事实");
            definition.mufflerFacts.source(source,slots);
        }
        if (energyType(definition.prototype().getClass().getName()) && slots != 0) throw gap("能源仓需要原生零槽库存布局");
        NBTTagCompound owned = new NBTTagCompound();
        for (String field : profile.sourceFields()) if (source.hasKey(field)) owned.setTag(field, source.getTag(field).copy());
        String problem = profile.sourceProblem(ForgeSemanticNbt.project(owned));
        if (!problem.isEmpty()) throw gap(problem);
        if (kind == Kind.APPEARANCE) {
            if (GregTechDataEndpointBinding.supported(definition.prototype())) GregTechDataEndpointBinding.requireHatchShape(definition, null);
            if (GregTechRackBinding.supported(definition.prototype())) GregTechRackBinding.requireHatchShape(definition, null);
            if (GregTechObjectHolderBinding.supported(definition.prototype())) GregTechObjectHolderBinding.requireHatchShape(definition, null);
            if (GregTechUncertaintyBinding.supported(definition.prototype())) GregTechUncertaintyBinding.requireHatchShape(definition, null);
            if (GregTechAirIntakeBinding.supported(definition.prototype())) GregTechAirIntakeBinding.requireHatchShape(definition, null);
            if (GregTechCokeBinding.hatch(definition.prototype())) GregTechCokeBinding.requireHatchShape(definition, null);
            return definition.profiles.hatchContext().capture(source);
        }
        if (kind == Kind.FLUID) {
            String fluid = source.hasKey("lockedFluidName") ? source.getString("lockedFluidName") : "";
            access.fluid(fluid, definition);
            return GregTechHatchProfiles.fluidOutput(NATIVE_MODES[source.getByte("mMode")], fluid);
        }
        if (kind == Kind.INPUT) {
            // 历史 recipeMap 不作为配置或资源门槛；实际供液仍核现场原对象与目标过滤。
            // recipeMap保留在共同properties，由固定纯观察owner迁移；正式配置仅过滤开关。
            return SemanticValue.properties(SemanticValue.property("filter_enabled",SemanticValue.bool(!source.getBoolean("disableFilter"))));
        }
        // lockedItem在独立字段，不在Inventory中；不修改physical，也不产生物品需求。
        return GregTechHatchProfiles.itemOutput(source.hasKey("lockedItem")
            ? access.item(source.getCompoundTag("lockedItem")) : SemanticValue.properties());
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        String problem = profile.validate(values);
        if (!problem.isEmpty()) throw gap(problem);
        if(kind==Kind.APPEARANCE){
            if (GregTechDataEndpointBinding.supported(definition.prototype())) GregTechDataEndpointBinding.requireHatchShape(definition, meta);
            if (GregTechRackBinding.supported(definition.prototype())) GregTechRackBinding.requireHatchShape(definition, meta);
            if (GregTechObjectHolderBinding.supported(definition.prototype())) GregTechObjectHolderBinding.requireHatchShape(definition, meta);
            if (GregTechUncertaintyBinding.supported(definition.prototype())) GregTechUncertaintyBinding.requireHatchShape(definition, meta);
            if (GregTechAirIntakeBinding.supported(definition.prototype())) GregTechAirIntakeBinding.requireHatchShape(definition, meta);
            if (GregTechCokeBinding.hatch(definition.prototype())) GregTechCokeBinding.requireHatchShape(definition, meta);
            if(meta!=null&&meta.getClass()!=definition.prototype().getClass())throw gap("背景观察现场类与固定原型不符");
            return; // 观察不借配置setter或实物容量取得资格，也不触发运行行为。
        }
        Access access=access(definition);access.nativeAvailable(meta == null ? definition.prototype() : meta);
        if (GregTechAirIntakeBinding.supported(definition.prototype())) GregTechAirIntakeBinding.nativeAvailable(definition, meta);
        if(humongous(definition.prototype())) {
            if(definition.inputFacts==null)throw gap("Humongous配置缺少固定布局事实");
            definition.inputFacts.shape(meta==null?definition.prototype():meta);
        }
        if(GregTechSolidifierBinding.supported(definition.prototype()))
            GregTechSolidifierBinding.nativeAvailable(definition,meta==null?definition.prototype():meta);
        if(GregTechMultiInputBinding.supported(definition.prototype())) {
            if(definition.multiInput==null)throw gap("MultiInput配置缺少固定布局事实");
            definition.multiInput.shape(meta==null?definition.prototype():meta);
        }
        if(GregTechCompressedInputBinding.outputPrototype(definition.prototype())) {
            if(definition.compressedInput==null)throw gap("压缩输出总线配置缺固定本机库事实");
            definition.compressedInput.shape(meta==null?definition.prototype():meta);
        }
        if (GregTechGtppBusBinding.supported(definition.prototype())) GregTechGtppBusBinding.nativeAvailable(definition, meta == null ? definition.prototype() : meta);
        if(mufflerPrototype(definition.prototype()))mufflerNativeAvailable(definition,meta==null?definition.prototype():meta);
        if (kind == Kind.FLUID) access.fluid(SemanticFields.text(values, "locked_fluid"), definition);
        if (kind == Kind.ITEM) access.stack(SemanticFields.get(values, "locked_item"));
    }
    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        preflight(definition, values, meta);
        if(kind==Kind.APPEARANCE)return; // 观察预检保持只读，任何调用都不触原背景setter。
        if (meta == null) throw gap("GT仓配置缺少现场MTE");
        Access access = access(definition);
        SemanticValue compressed=GregTechCompressedInputBinding.outputPrototype(definition.prototype())?definition.compressedInput.read(meta):null;
        if (kind == Kind.FLUID) {
            call(access.setMode, meta, nativeMode(SemanticFields.text(values, "mode")));
            // setMode会按现场流体选择默认锁；正式锁定身份在其后明确覆盖，零资源不被补充。
            call(access.setFluid, meta, access.fluid(SemanticFields.text(values, "locked_fluid"), definition));
            if (!values.equals(access.fluidState(meta, definition))) throw gap("GT液体输出仓模式或完整锁定身份读回不符");
        } else if (kind == Kind.INPUT) {
            access.applyInput(meta, values);
            if (SemanticFields.flag(values,"filter_enabled")!=access.filterEnabled(meta)) throw gap("GT液体输入仓过滤开关读回不符");
        } else {
            call(access.setItem, meta, access.stack(SemanticFields.get(values, "locked_item")));
            ItemStack actual = (ItemStack) call(access.getItem, meta);
            SemanticValue observed = actual == null ? SemanticValue.properties() : access.item(actual.writeToNBT(new NBTTagCompound()));
            if (!values.equals(GregTechHatchProfiles.itemOutput(observed))) throw gap("GT物品输出总线完整锁定物品读回不符");
        }
        if(compressed!=null&&!compressed.equals(definition.compressedInput.read(meta)))throw new IOException("压缩输出总线锁或背景应用改变LONG资源");
        if(mufflerPrototype(definition.prototype()))mufflerNativeAvailable(definition,meta);
    }
    @Override public void clearSource(GregTechMetaProfiles.Profile profile,NBTTagCompound tag){
        if(kind==Kind.APPEARANCE)return;
        // 派生recipe不从目标重编码；同TE保现场fresh，全新TE已统一清源。
        for(String field:profile.sourceFields())if(kind!=Kind.INPUT||!field.equals("recipeMap"))tag.removeTag(field);
    }
    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException {
        preflight(definition, values, null);
        if(kind==Kind.APPEARANCE)return; // 原生目标只编码正式配置，观察值没有writer。
        if(humongous(definition.prototype()))InputFacts.project(tag);
        if (kind == Kind.FLUID) {
            tag.setByte("mMode", nativeMode(SemanticFields.text(values, "mode")));
            String fluid = SemanticFields.text(values, "locked_fluid");
            if (fluid.isEmpty()) tag.removeTag("lockedFluidName"); else tag.setString("lockedFluidName", fluid);
        } else if (kind == Kind.INPUT) {
            tag.setBoolean("disableFilter", !SemanticFields.flag(values, "filter_enabled"));
        } else {
            SemanticValue item = SemanticFields.get(values, "locked_item");
            if (item.propertyValues().isEmpty()) tag.removeTag("lockedItem");
            else tag.setTag("lockedItem", ForgeInventoryCodec.itemTag(item));
        }
    }
    /** 集成wrapper先核固定能力存在和完整目标；body/resources/covers/owner/expected仍由共同安装链检查。 */
    public static String requiredProfiles(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        String type = definition.prototype().getClass().getName();
        String specific = GregTechDroneBinding.DOWNLINK.equals(type) ? club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDroneProfiles.DOWNLINK_ID : inputType(type) ? GregTechHatchProfiles.FLUID_INPUT_ID : fluidType(type) ? GregTechHatchProfiles.FLUID_OUTPUT_ID : itemType(type) ? GregTechHatchProfiles.ITEM_OUTPUT_ID : null;
        if (specific == null && !energyType(type) && !mufflerPrototype(definition.prototype())) return "GT仓配置不属于已核精确仓室族";
        String appearance=requiredAppearance(definition,state);if(!appearance.isEmpty())return appearance;
        if(specific!=null&&(!definition.profiles.has(specific)||GregTechMetaProfiles.values(state,specific)==null))
            return "GT仓目标缺少固定配置能力："+specific;
        if(GregTechMultiInputBinding.TYPE.equals(type)){String problem=GregTechMultiInputBinding.required(definition,state);if(!problem.isEmpty())return problem;}
        if(GregTechCompressedInputBinding.OUTPUT_TYPE.equals(type)){String problem=GregTechCompressedInputBinding.required(definition,state);if(!problem.isEmpty())return problem;}
        if (HUMONGOUS.equals(type)) {
            if(definition.inputFacts==null||definition.fluidTank==null)return "Humongous缺少固定三槽布局或2B单槽流体能力";
            String problem=definition.inputFacts.targetProblem(state);if(!problem.isEmpty())return problem;
        }
        if(mufflerPrototype(definition.prototype())){
            if(definition.mufflerFacts==null)return "Muffler缺少固定零槽零资源事实";
            return definition.mufflerFacts.targetProblem(state);
        }
        if (energyType(type)) {
            if (definition.energyStore == null) return "能源仓缺少固定原生EU事实";
            SemanticValue inventory = SemanticFields.get(state,"inventory");
            SemanticValue items = SemanticFields.get(inventory,"items");
            if (inventory != null && (SemanticFields.integer(inventory,"slots",-1) != 0 || items == null || items.type != SemanticValue.Type.LIST || !items.list().isEmpty()))
                return "能源仓正式库存必须保持原生零槽真实空布局";
        }
        return "";
    }
    /** 观察能力随所属快照固定；观察缺省不构成可写目标，具名纹理映射只供捕获/预览。 */
    public static boolean observesAppearance(ForgeGregTechMachines.Definition definition){
        return definition!=null&&(definition.profiles.has(GregTechHatchProfiles.APPEARANCE_ID)||definition.profiles.has(GregTechMetaProfiles.INPUT_BUS));
    }
    public static String requiredAppearance(ForgeGregTechMachines.Definition definition,SemanticValue state){
        if(!observesAppearance(definition))return "GT仓缺少固定背景观察能力";
        SemanticValue normalized=definition.profiles.normalize(state);String problem=SemanticFields.text(normalized,"semantic_gap");
        if(problem!=null&&!problem.isEmpty())return problem;
        SemanticValue observed=GregTechHatchAppearance.observed(normalized);
        return observed==null?"":GregTechHatchAppearance.validate(observed);
    }
    public static boolean mufflerConfigurationAvailable(ForgeGregTechMachines.Definition definition){
        return definition!=null&&mufflerPrototype(definition.prototype())&&definition.mufflerFacts!=null&&definition.profiles.has(GregTechHatchProfiles.APPEARANCE_ID);
    }
    public static void mufflerNativeAvailable(ForgeGregTechMachines.Definition definition,Object meta)throws IOException {
        if(!mufflerPrototype(definition.prototype())||definition.mufflerFacts==null)throw gap("Muffler缺固定原生事实");
        definition.mufflerFacts.shape(meta);
    }
    public static void energyNativeAvailable(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        if (!energyPrototype(definition.prototype())) return;
        GregTechMetaBindings.Binding binding = definition.profiles.binding(GregTechHatchProfiles.APPEARANCE_ID);
        if (binding == null) throw gap("能源仓缺少所属固定外观ABI");
        if (meta == null || meta.getClass() != definition.prototype().getClass() || !(meta instanceof net.minecraft.inventory.IInventory)
            || ((net.minecraft.inventory.IInventory)meta).getSizeInventory() != 0) throw gap("能源仓原生身份或零槽布局变化");
        if (binding instanceof GregTechHatchBindings) ((GregTechHatchBindings)binding).access(definition).nativeAvailable(meta);
    }
    /** 只读核固定Input binding内的目标recipe/filter；不临时修改现场再模拟fill。 */
    static boolean targetFluidAllowed(GregTechMetaBindings.Snapshot profiles, Class<?> type, SemanticValue state,Object meta, net.minecraftforge.fluids.FluidStack fluid) throws IOException {
        GregTechMetaBindings.Binding host = profiles.binding(GregTechHatchProfiles.FLUID_INPUT_ID);
        if (!(host instanceof GregTechHatchBindings) || ((GregTechHatchBindings) host).kind != Kind.INPUT)
            throw gap("输入仓缺少固定目标流体资格binding");
        Access access = ((GregTechHatchBindings) host).accesses.get(type);
        SemanticValue values = GregTechMetaProfiles.values(state, GregTechHatchProfiles.FLUID_INPUT_ID);
        if (access == null || values == null) throw gap("输入仓目标资格不在所属固定快照内");
        String problem = GregTechHatchProfiles.FLUID_INPUT.validate(values); if (!problem.isEmpty()) throw gap(problem);
        if(meta==null||meta.getClass()!=type)throw gap("输入仓过滤缺少当前原生context");
        if (GregTechAirIntakeBinding.supportedType(type.getName())) return GregTechAirIntakeBinding.targetFluidAllowed(profiles, type, meta, fluid);
        Object recipe = access.currentRecipe(meta);
        return !SemanticFields.flag(values, "filter_enabled") || recipe == null || Boolean.TRUE.equals(call(access.containsFluid, recipe, fluid));
    }
    private static final Pattern LEGACY_RECIPE=Pattern.compile("(.+)_[0-9]+_[0-9]+_[0-9]+_[0-9]+_[0-9]+");
    static String canonicalRecipe(String source,Map<String,?> recipes)throws IOException{
        if(source.isEmpty())return "";
        Matcher legacy=LEGACY_RECIPE.matcher(source);String name=legacy.find()?legacy.group(1):source;
        if(!recipes.containsKey(name))throw gap("GT输入端来源配方表不在固定命名快照内："+source);
        return name;
    }
    private static byte nativeMode(String mode) throws IOException {
        for (byte index = 0; index < NATIVE_MODES.length; index++) if (NATIVE_MODES[index].equals(mode)) return index;
        throw gap("GT输出仓没有目标命名模式的原生编码");
    }
    /** 仅初次发布绑定本机成品与原型身份；普通profile/盖板重组直接沿用。 */
    static final class MufflerFacts {
        final Object[] registry;final Object prototype;final int id,metadata,tierValue,itemId;final String canonical,itemName;final Item item;final Class<?> type,baseType;
        final Field registryField,tier,fluid;final Method name,realInventory,capacity,euCapacity,steamCapacity,energy,steam,base,baseMeta,baseId;final Method[] containerModes;
        MufflerFacts(Object[] registry,int id,int metadata,Object prototype,String canonical,club.heiqi.qz_architect.core.instance.MaterialContainer.Key itemKey)throws ReflectiveOperationException,IOException {
            this.registry=registry;this.id=id;this.metadata=metadata;this.prototype=prototype;this.canonical=canonical;type=prototype.getClass();tierValue=id-90;
            if(id<91||id>99||!String.format(java.util.Locale.ROOT,"hatch.muffler.tier.%02d",tierValue).equals(canonical))throw gap("Muffler仅接91..99及已发布canonical");
            Class<?> parent=type;for(String expected:new String[]{MUFFLER,HATCH,TANK,TIERED,META,COMMON}){
                if(parent!=Class.forName(expected,false,type.getClassLoader()))throw gap("Muffler原父链/classSpace变化");parent=parent.getSuperclass();
            }
            Class<?> api=Class.forName("gregtech.api.GregTechAPI",false,type.getClassLoader());registryField=api.getField("METATILEENTITIES");
            if(registryField.getDeclaringClass()!=api||!Modifier.isStatic(registryField.getModifiers())||!Modifier.isFinal(registryField.getModifiers())||!registryField.getType().isArray()
                ||!registryField.getType().getComponentType().getName().equals("gregtech.api.interfaces.metatileentity.IMetaTileEntity"))throw gap("Muffler注册表ABI不符");
            tier=type.getField("mTier");if(tier.getType()!=byte.class||!tier.getDeclaringClass().getName().equals(TIERED)||!Modifier.isFinal(tier.getModifiers())||Modifier.isStatic(tier.getModifiers()))throw gap("Muffler tier ABI不符");
            fluid=mutable(type,"mFluid",TANK,net.minecraftforge.fluids.FluidStack.class);
            name=owned(type,"getMetaName",COMMON,String.class);realInventory=owned(type,"getRealInventory",COMMON,ItemStack[].class);
            GregTechInventoryAbi.size(type,COMMON);GregTechInventoryAbi.get(type,COMMON);GregTechInventoryAbi.set(type,META); // setter最近声明者是Meta，不能按底层数组猜Common。
            capacity=owned(type,"getCapacity",COMMON,int.class);euCapacity=owned(type,"maxEUStore",META,long.class);steamCapacity=owned(type,"maxSteamStore",META,long.class);
            energy=owned(type,"getEUVar",META,long.class);steam=owned(type,"getSteamVar",META,long.class);
            containerModes=new Method[]{owned(type,"doesFillContainers",HATCH,boolean.class),owned(type,"doesEmptyContainers",HATCH,boolean.class),owned(type,"canTankBeFilled",HATCH,boolean.class),owned(type,"canTankBeEmptied",HATCH,boolean.class)};
            base=owned(type,"getBaseMetaTileEntity",META,Class.forName("gregtech.api.interfaces.tileentity.IGregTechTileEntity",false,type.getClassLoader()));
            baseType=Class.forName("gregtech.api.metatileentity.BaseMetaTileEntity",false,type.getClassLoader());
            baseMeta=owned(baseType,"getMetaTileEntity",baseType.getName(),Class.forName("gregtech.api.interfaces.metatileentity.IMetaTileEntity",false,type.getClassLoader()));baseId=owned(baseType,"getMetaTileID",baseType.getName(),int.class);
            itemName=itemKey.identity;Object nativeItem=Item.itemRegistry.getObject(itemName);
            if(!(nativeItem instanceof Item)||nativeItem.getClass()!=Class.forName("gregtech.common.blocks.ItemMachines",false,type.getClassLoader())||itemKey.damage!=id)throw gap("Muffler成品不是本次发布ItemMachines/id");
            item=(Item)nativeItem;itemId=Item.getIdFromItem(item);shape(prototype);
        }
        void published()throws IOException {
            try{if(registryField.get(null)!=registry||id<0||id>=registry.length||registry[id]!=prototype||prototype.getClass()!=type||tier.getByte(prototype)!=tierValue||!canonical.equals(call(name,prototype))
                ||Item.itemRegistry.getObject(itemName)!=item||Item.getItemById(itemId)!=item||!itemName.equals(Item.itemRegistry.getNameForObject(item)))throw gap("Muffler固定注册、原型或成品引用变化");}
            catch(IllegalAccessException failure){throw new IOException("Muffler发布事实读取失败",failure);}
        }
        void shape(Object value)throws IOException {
            published();try {
                if(value==null||value.getClass()!=type||tier.getByte(value)!=tierValue||!canonical.equals(call(name,value))||!(value instanceof net.minecraft.inventory.IInventory)
                    ||((net.minecraft.inventory.IInventory)value).getSizeInventory()!=0)throw gap("Muffler现场身份、tier或公开零槽不符");
                ItemStack[] inventory=(ItemStack[])call(realInventory,value);if(inventory==null||inventory.length!=0)throw gap("Muffler底层库存不是原零槽");
                if((Integer)call(capacity,value)!=0||(Long)call(euCapacity,value)!=0||(Long)call(steamCapacity,value)!=0)throw gap("Muffler原生容量不再是全零");
                for(Method mode:containerModes)if(!Boolean.FALSE.equals(call(mode,value)))throw gap("Muffler原固定容器/流体能力变化");
                Object tile=call(base,value);if(tile==null||tile.getClass()!=baseType||call(baseMeta,tile)!=value||(Integer)call(baseId,tile)!=id)throw gap("Muffler载体与MTE引用不符");
                if(fluid.get(value)!=null||(Long)call(energy,value)!=0||(Long)call(steam,value)!=0)throw gap("Muffler保留非空mFluid或raw能源，不能按零资源恢复");
                if(value!=prototype){net.minecraft.tileentity.TileEntity live=(net.minecraft.tileentity.TileEntity)tile;
                    if(live.getWorldObj()==null||live.getWorldObj().isRemote||live.getWorldObj().getTileEntity(live.xCoord,live.yCoord,live.zCoord)!=live||live.getWorldObj().getBlockMetadata(live.xCoord,live.yCoord,live.zCoord)!=metadata)throw gap("Muffler现场world/metadata引用变化");}
            }catch(IllegalAccessException failure){throw new IOException("Muffler原生零资源读取失败",failure);}
        }
        void source(NBTTagCompound source,int slots)throws IOException {
            published();if(slots!=0||!source.hasKey("Inventory",9))throw gap("Muffler来源必须保原零槽Inventory");
            net.minecraft.nbt.NBTTagList list=(net.minecraft.nbt.NBTTagList)source.getTag("Inventory");if(list.tagCount()!=0||(list.func_150303_d()!=0&&list.func_150303_d()!=10))throw gap("Muffler来源Inventory非空或列表类型不符");
            if(source.hasKey("mFluid"))throw gap("Muffler来源含原生持液，保留raw与已知资源");
            for(String field:new String[]{"mStoredEnergy","mStoredSteam"})if(source.hasKey(field)&&(!source.hasKey(field,4)||source.getLong(field)!=0))throw gap("Muffler来源能源必须为LONG0："+field);
        }
        String targetProblem(SemanticValue state) {
            SemanticValue inventory=SemanticFields.get(state,"inventory"),items=SemanticFields.get(inventory,"items");
            if(inventory!=null&&(SemanticFields.integer(inventory,"slots",-1)!=0||items==null||items.type!=SemanticValue.Type.LIST||!items.list().isEmpty()))return "Muffler正式库存只能原零槽空布局";
            SemanticValue resources=SemanticFields.get(state,"resources");if(resources!=null){
                if(resources.type!=SemanticValue.Type.PROPERTIES)return "Muffler正式资源不是compound";
                for(Map.Entry<String,SemanticValue> entry:resources.propertyValues().entrySet()){
                    String key=entry.getKey();SemanticValue value=entry.getValue();
                    if((key.equals("stored_energy")||key.equals("stored_steam"))&&value.type==SemanticValue.Type.LONG&&value.bits()==0)continue;
                    if(key.equals("fluids")&&value.type==SemanticValue.Type.PROPERTIES&&value.propertyValues().isEmpty())continue;
                    return "Muffler不承担非零或未知正式资源："+key;
                }
            }
            return "";
        }
    }
    static MufflerFacts bindMuffler(Object[] registry,int id,int metadata,Object prototype,String canonical,club.heiqi.qz_architect.core.instance.MaterialContainer.Key item) {
        if(!mufflerPrototype(prototype))return null;
        try{return new MufflerFacts(registry,id,metadata,prototype,canonical,item);}catch(ReflectiveOperationException|IOException unavailable){
            org.apache.logging.log4j.LogManager.getLogger(GregTechHatchBindings.class).warn("Muffler固定原生事实准入失败："+canonical+" #"+id,unavailable);return null;
        }
    }
    /** 原型构造4槽，newMetaEntity经Input(String...)创建3槽；只0/1是真实库存。 */
    static final class InputFacts {
        final Object[] registry; final Object prototype; final int id; final Class<?> type;
        final Field tier,registryField; final Method realInventory,name; final Item display; final int displayId; final String displayName;
        InputFacts(Object[] registry,int id,Object prototype,String canonical)throws ReflectiveOperationException,IOException {
            this.registry=registry;this.id=id;this.prototype=prototype;type=prototype.getClass();
            if(id!=12799||!"humongousinputhatch".equals(canonical))throw gap("Humongous仅绑定已发布12799/canonical");
            Class<?> root=type;for(String expected:new String[]{HUMONGOUS,INPUT,HATCH,TANK,TIERED,META,COMMON}) {
                if(root==null||root!=Class.forName(expected,false,type.getClassLoader()))throw gap("Humongous父链或classSpace变化");root=root.getSuperclass();
            }
            Class<?> api=Class.forName("gregtech.api.GregTechAPI",false,type.getClassLoader());registryField=api.getField("METATILEENTITIES");
            if(registryField.getDeclaringClass()!=api||!Modifier.isStatic(registryField.getModifiers())||!Modifier.isFinal(registryField.getModifiers())||!registryField.getType().isArray()
                ||!registryField.getType().getComponentType().getName().equals("gregtech.api.interfaces.metatileentity.IMetaTileEntity"))throw gap("Humongous原注册表ABI变化");
            tier=type.getField("mTier");if(tier.getType()!=byte.class||!tier.getDeclaringClass().getName().equals(TIERED)||!Modifier.isFinal(tier.getModifiers())||Modifier.isStatic(tier.getModifiers()))throw gap("Humongous tier公开ABI变化");
            realInventory=owned(type,"getRealInventory",COMMON,ItemStack[].class);name=owned(type,"getMetaName",COMMON,String.class);
            GregTechInventoryAbi.size(type,COMMON);
            for(String method:new String[]{"getInputSlot","getOutputSlot","getStackDisplaySlot"})owned(type,method,TANK,int.class);
            owned(type,"isValidSlot",TANK,boolean.class,int.class);
            if(!Integer.valueOf(0).equals(call(type.getMethod("getInputSlot"),prototype))||!Integer.valueOf(1).equals(call(type.getMethod("getOutputSlot"),prototype))||!Integer.valueOf(2).equals(call(type.getMethod("getStackDisplaySlot"),prototype)))throw gap("Humongous原输入/输出/显示槽变化");
            Method empty=owned(type,"doesEmptyContainers",INPUT,boolean.class),fill=owned(type,"doesFillContainers",HATCH,boolean.class);
            if(!Boolean.TRUE.equals(call(empty,prototype))||!Boolean.FALSE.equals(call(fill,prototype)))throw gap("Humongous原容器倒空/填充行为变化");
            Class<?> list=Class.forName("gregtech.api.enums.ItemList",false,type.getClassLoader());Object value=list.getField("Display_Fluid").get(null);
            display=(Item)call(owned(list,"getItem",list.getName(),Item.class),value);
            if(display==null)throw gap("Humongous原流体显示物品未发布");
            displayId=Item.getIdFromItem(display);displayName=(String)Item.itemRegistry.getNameForObject(display);
            if(!display.getClass().getName().equals("gregtech.common.items.ItemFluidDisplay")||displayName==null)throw gap("Humongous原流体显示物品注册事实不可用");
            shape(prototype);
        }
        void published()throws IOException {
            try {if(registryField.get(null)!=registry||id<0||id>=registry.length||registry[id]!=prototype||prototype.getClass()!=type
                ||tier.getByte(prototype)!=13||!"humongousinputhatch".equals(call(name,prototype))||Item.getItemById(displayId)!=display||Item.itemRegistry.getObject(displayName)!=display)throw gap("Humongous固定原型或派生显示物品引用变化");}
            catch(IllegalAccessException failure){throw new IOException("Humongous原型发布事实读取失败",failure);}
        }
        void shape(Object meta)throws IOException {
            published();try {
                if(meta==null||meta.getClass()!=type||tier.getByte(meta)!=13||!"humongousinputhatch".equals(call(name,meta))||!(meta instanceof net.minecraft.inventory.IInventory))throw gap("Humongous现场身份/tier不是固定原型");
                int slots=meta==prototype?4:3;ItemStack[] items=(ItemStack[])call(realInventory,meta);
                if(((net.minecraft.inventory.IInventory)meta).getSizeInventory()!=slots||items==null||items.length!=slots)throw gap("Humongous原型须4槽、现场须3槽，不能互套布局");
                for(int slot=0;slot<2;slot++)if(items[slot]!=null&&items[slot].getItem()==display)throw gap("Humongous真槽含原load会丢弃的显示物品，保留原资料");
                if(items[2]!=null&&items[2].getItem()!=display)throw gap("Humongous display2含未知非派生原物品，保留现场");
                if(meta==prototype&&items[3]!=null)throw gap("Humongous原型冗余3含原资料，不能视作现场实物");
            }catch(IllegalAccessException failure){throw new IOException("Humongous公开tier读取失败",failure);}
        }
        String sourceProblem(NBTTagCompound source,int slots)throws IOException {
            published();if(slots!=3)return "Humongous现场来源必须为3槽，原型4槽不是可恢复现场";
            if(!source.hasKey("Inventory",9))return "Humongous来源缺完整Inventory列表";
            net.minecraft.nbt.NBTTagList list=(net.minecraft.nbt.NBTTagList)source.getTag("Inventory");
            if(list.tagCount()>0&&list.func_150303_d()!=10)return "Humongous来源Inventory必须为compound列表";
            boolean[] seen=new boolean[3];
            for(int at=0;at<list.tagCount();at++) {NBTTagCompound item=list.getCompoundTagAt(at);
                if(!item.hasKey("IntSlot",3))return "Humongous来源槽下标必须保持INT";int slot=item.getInteger("IntSlot");
                if(slot<0||slot>=3||seen[slot])return "Humongous来源含旧index3、越界或重复槽，保留完整raw";seen[slot]=true;
                if(slot<2&&item.hasKey("id",2)&&Item.getItemById(item.getShort("id"))==display)return "Humongous真槽含原load会丢弃的显示物品，当前不能无损恢复";
                if(slot==2&&(!item.hasKey("id",2)||Item.getItemById(item.getShort("id"))!=display))return "Humongous display2来源含未知非派生资料";
            }
            return "";
        }
        String targetProblem(SemanticValue state) {
            SemanticValue inventory=SemanticFields.get(state,"inventory");if(inventory==null)return "";
            SemanticValue items=SemanticFields.get(inventory,"items");if(SemanticFields.integer(inventory,"slots",-1)!=3||items==null||items.type!=SemanticValue.Type.LIST)return "Humongous正式库存必须保持总槽3及真实0/1下标";
            for(SemanticValue item:items.list()) {SemanticValue slot=SemanticFields.get(item,"slot");if(slot==null||slot.type!=SemanticValue.Type.INT||slot.bits()<0||slot.bits()>1)return "Humongous派生显示2或旧index3不能声明为实物";}
            return "";
        }
        static void project(NBTTagCompound physical) {
            if(!physical.hasKey("Inventory",9))return;
            net.minecraft.nbt.NBTTagList input=physical.getTagList("Inventory",10),output=new net.minecraft.nbt.NBTTagList();
            for(int at=0;at<input.tagCount();at++) {NBTTagCompound item=input.getCompoundTagAt(at);
                if(item.hasKey("IntSlot",3)&&item.getInteger("IntSlot")>=0&&item.getInteger("IntSlot")<=1)output.appendTag(item.copy());
            }
            // 非物理项仍在完整source；其异常由sourceProblem报告，真0/1不随cfg gap丢报价。
            physical.setTag("Inventory",output);
        }
    }
    static InputFacts bindInput(Object[] registry,int id,Object prototype,String canonical) {
        if(!humongous(prototype))return null;
        try{return new InputFacts(registry,id,prototype,canonical);}catch(ReflectiveOperationException|IOException unavailable){return null;}
    }
    private static final class Access {
        final Class<?> type;
        final Method getMode, setMode, getFluid, setFluid, fluidName, getItem, setItem;
        final Map<String, Object> fluids;
        final Map<String, Item> items;
        final Map<Item, Integer> itemIds;
        final Field disableFilter, recipeMap, recipeName;
        final Method containsFluid;
        final Map<String, Object> recipes;
        Access(Class<?> type, Kind kind) throws ReflectiveOperationException, IOException {
            this.type = type;
            String name = type.getName(), owner = energyType(name) || MUFFLER.equals(name) ? name : GregTechDroneBinding.DOWNLINK.equals(name) ? GregTechDroneBinding.DOWNLINK : inputType(name) ? INPUT : fluidType(name) ? OUTPUT : OUTPUT_BUS;
            if (!name.equals(owner) && !HUMONGOUS.equals(name) && !GregTechMultiInputBinding.TYPE.equals(name) && !GregTechSolidifierBinding.TYPE.equals(name) && !GregTechCompressedInputBinding.OUTPUT_TYPE.equals(name) && !GregTechGtppBusBinding.outputType(name) && !GregTechAirIntakeBinding.supportedType(name)) throw gap("GT仓只接受已核精确输入/输出类，未知派生保留缺口");
            Class<?> root = type;
            String[] ancestors = GregTechAirIntakeBinding.supportedType(name) ? GregTechAirIntakeCodec.ancestors(name) : GregTechCompressedInputBinding.OUTPUT_TYPE.equals(name) || GregTechGtppBusBinding.outputType(name) ? new String[]{name,OUTPUT_BUS,HATCH,TANK,TIERED,META,COMMON} : GregTechMultiInputBinding.TYPE.equals(name) || GregTechSolidifierBinding.TYPE.equals(name) ? new String[] {name,INPUT,HATCH,TANK,TIERED,META,COMMON} : HUMONGOUS.equals(name) ? new String[] {HUMONGOUS, INPUT, HATCH, TANK, TIERED, META, COMMON} : owner.equals(GregTechDroneBinding.DOWNLINK)
                ? new String[] {owner, "gregtech.api.metatileentity.implementations.MTEHatchMaintenance", HATCH, TANK, TIERED, META, COMMON}
                : owner.equals(DYNAMO_MULTI) ? new String[] {owner, DYNAMO, HATCH, TANK, TIERED, META, COMMON}
                : new String[] {owner, HATCH, TANK, TIERED, META, COMMON};
            for (String ancestor : ancestors) {
                if (root == null || !ancestor.equals(root.getName())) throw gap("GT仓持久继承闭包已变化：" + ancestor);
                root = root.getSuperclass();
            }
            String persistenceOwner = GregTechAirIntakeBinding.supportedType(name) ? GregTechAirIntakeCodec.GENERATOR : GregTechCompressedInputBinding.OUTPUT_TYPE.equals(name)||GregTechMultiInputBinding.TYPE.equals(name)?name:energyType(name) || MUFFLER.equals(name) ? HATCH : owner;
            owned(type,"saveNBTData",persistenceOwner,void.class,NBTTagCompound.class);
            owned(type,"loadNBTData",persistenceOwner,void.class,NBTTagCompound.class);
            if (HUMONGOUS.equals(name)) {
                owned(type,"getCapacity",HUMONGOUS,int.class);
                owned(type,"isFluidInputAllowed",INPUT,boolean.class,net.minecraftforge.fluids.FluidStack.class);
                owned(type,"canTankBeFilled",INPUT,boolean.class);owned(type,"canTankBeEmptied",INPUT,boolean.class);
                owned(type,"getCasingTexture",HATCH,Class.forName("gregtech.api.interfaces.ITexture",false,type.getClassLoader()));
            }
            if(MUFFLER.equals(name)) {
                owned(type,"isValidSlot",MUFFLER,boolean.class,int.class);
                owned(type,"isFacingValid",MUFFLER,boolean.class,Class.forName("net.minecraftforge.common.util.ForgeDirection",false,type.getClassLoader()));
                owned(type,"initDefaultModes",COMMON,void.class,NBTTagCompound.class);
                owned(type,"getCasingTexture",HATCH,Class.forName("gregtech.api.interfaces.ITexture",false,type.getClassLoader()));
            }
            if (energyType(name)) {
                owned(type,"isValidSlot",owner.equals(DYNAMO_MULTI) ? DYNAMO : owner,boolean.class,int.class);
                Class<?> direction = Class.forName("net.minecraftforge.common.util.ForgeDirection",false,type.getClassLoader());
                owned(type,"isFacingValid",owner.equals(DYNAMO_MULTI) ? DYNAMO : owner,boolean.class,direction);
                owned(type,"getCasingTexture",HATCH,Class.forName("gregtech.api.interfaces.ITexture",false,type.getClassLoader()));
            }
            Class<?> hatch = Class.forName(HATCH, false, type.getClassLoader());
            requireOwner(hatch.getMethod("saveNBTData", NBTTagCompound.class), HATCH);
            requireOwner(hatch.getMethod("loadNBTData", NBTTagCompound.class), HATCH);
            if (kind == Kind.INPUT) {
                Class<?> recipeType = Class.forName("gregtech.api.recipe.RecipeMap", false, type.getClassLoader());
                containsFluid = owned(recipeType, "containsInput", recipeType.getName(), boolean.class, net.minecraftforge.fluids.FluidStack.class);
                disableFilter = mutable(type, "disableFilter", INPUT, boolean.class);
                recipeMap = mutable(type, "mRecipeMap", INPUT, recipeType);
                recipeName = recipeType.getField("unlocalizedName");
                if (recipeName.getDeclaringClass() != recipeType || recipeName.getType() != String.class
                    || Modifier.isStatic(recipeName.getModifiers()) || !Modifier.isFinal(recipeName.getModifiers())) throw gap("GT配方表命名字段ABI已变化");
                owned(type, "initDefaultModes", INPUT, void.class, NBTTagCompound.class);
                Field registry = recipeType.getField("ALL_RECIPE_MAPS");
                if (registry.getDeclaringClass() != recipeType || !Modifier.isStatic(registry.getModifiers())
                    || !Map.class.isAssignableFrom(registry.getType())) throw gap("GT命名配方表注册ABI已变化");
                Map<?, ?> registered = (Map<?, ?>) registry.get(null);
                Map<String, Object> frozen = new HashMap<>();
                // 与InputBus同用原RecipeMap注册名及旧标识解析，正式值只保留canonical名。
                for (Map.Entry<?, ?> entry : registered.entrySet()) {
                    if (!(entry.getKey() instanceof String) || !recipeType.isInstance(entry.getValue())
                        || !entry.getKey().equals(recipeName.get(entry.getValue())) || ((String) entry.getKey()).isEmpty())
                        throw gap("GT输入仓命名配方表注册事实不完整");
                    frozen.put((String) entry.getKey(), entry.getValue());
                }
                recipes = Collections.unmodifiableMap(frozen);
            } else { containsFluid = null; disableFilter = null; recipeMap = null; recipeName = null; recipes = Collections.emptyMap(); }
            if (kind == Kind.FLUID) {
                Class<?> fluidType = Class.forName("net.minecraftforge.fluids.Fluid", false, type.getClassLoader());
                getMode = owned(type, "getMode", OUTPUT, byte.class); setMode = owned(type, "setMode", OUTPUT, void.class, byte.class);
                getFluid = owned(type, "getLockedFluid", OUTPUT, fluidType); setFluid = owned(type, "setLockedFluid", OUTPUT, void.class, fluidType);
                requireOwner(type.getMethod("lockFluid", boolean.class), OUTPUT);
                requireOwner(type.getMethod("isFluidLocked"), OUTPUT);
                fluidName = fluidType.getMethod("getName");
                Class<?> registry = Class.forName("net.minecraftforge.fluids.FluidRegistry", false, type.getClassLoader());
                Map<?, ?> current = (Map<?, ?>) call(registry.getMethod("getRegisteredFluids"), null);
                Map<String, Object> frozen = new HashMap<>();
                for (Map.Entry<?, ?> entry : current.entrySet()) {
                    if (!(entry.getKey() instanceof String) || !fluidType.isInstance(entry.getValue())
                        || !entry.getKey().equals(call(fluidName, entry.getValue()))) throw gap("GT仓命名流体注册事实不完整");
                    frozen.put((String) entry.getKey(), entry.getValue());
                }
                fluids = Collections.unmodifiableMap(frozen);
            } else {
                getMode = null; setMode = null; getFluid = null; setFluid = null; fluidName = null;
                fluids = Collections.emptyMap();
            }
            if (kind == Kind.ITEM) {
                getItem = owned(type, "getLockedItem", OUTPUT_BUS, ItemStack.class);
                setItem = owned(type, "setLockedItem", OUTPUT_BUS, void.class, ItemStack.class);
                requireOwner(type.getMethod("clearLock"), OUTPUT_BUS);
                Map<String, Item> names = new HashMap<>(); Map<Item, Integer> ids = new IdentityHashMap<>();
                for (Object value : Item.itemRegistry) {
                    if (!(value instanceof Item)) continue;
                    Item item = (Item) value; String identity = (String) Item.itemRegistry.getNameForObject(item);
                    if (identity == null || names.put(identity, item) != null) throw gap("GT锁定物品命名注册事实不唯一");
                    ids.put(item, Item.getIdFromItem(item));
                }
                items = Collections.unmodifiableMap(names); itemIds = Collections.unmodifiableMap(ids);
            } else { getItem = null; setItem = null; items = Collections.emptyMap(); itemIds = Collections.emptyMap(); }
        }
        void nativeAvailable(Object meta) throws IOException {
            if (meta == null || meta.getClass() != type) throw gap("GT仓现场类与固定原型不符");
            if(MUFFLER.equals(type.getName())&&(!(meta instanceof net.minecraft.inventory.IInventory)||((net.minecraft.inventory.IInventory)meta).getSizeInventory()!=0))throw gap("Muffler原公开库存必须为零槽");
            if (energyType(type.getName()) && (!(meta instanceof net.minecraft.inventory.IInventory) || ((net.minecraft.inventory.IInventory)meta).getSizeInventory() != 0))
                throw gap("能源仓原生库存不再是零槽布局");
        }
        Object recipe(String name) throws IOException {
            if (name.isEmpty()) return null;
            Object value = recipes.get(name);
            if (value == null) throw gap("GT输入仓固定能力快照缺少命名配方表：" + name);
            return value;
        }
        String canonicalRecipe(String source)throws IOException{return GregTechHatchBindings.canonicalRecipe(source,recipes);}
        void applyInput(Object meta, SemanticValue values) throws IOException {
            try {
                disableFilter.setBoolean(meta, !SemanticFields.flag(values, "filter_enabled"));
            } catch (IllegalAccessException failure) { throw new IOException("写入GT输入仓公开配置字段失败", failure); }
        }
        boolean filterEnabled(Object meta)throws IOException{try{return !disableFilter.getBoolean(meta);}catch(IllegalAccessException failure){throw new IOException("读回GT过滤开关失败",failure);}}
        Object currentRecipe(Object meta)throws IOException{
            try{Object recipe=recipeMap.get(meta);if(recipe!=null&&recipes.get((String)recipeName.get(recipe))!=recipe)throw gap("GT输入仓当前配方表不在固定命名快照内");return recipe;}
            catch(IllegalAccessException failure){throw new IOException("读取GT现场派生配方上下文失败",failure);}
        }
        Object fluid(String name, ForgeGregTechMachines.Definition definition) throws IOException {
            if (definition.fluidTank != null) return definition.fluidTank.nativeFluid(name);
            return fluid(name);
        }
        Object fluid(String name) throws IOException {
            if (name.isEmpty()) return null;
            Object value = fluids.get(name);
            if (value == null) throw gap("GT仓固定能力快照缺少锁定流体：" + name);
            return value;
        }
        SemanticValue fluidState(Object meta, ForgeGregTechMachines.Definition definition) throws IOException {
            int mode = ((Byte) call(getMode, meta)).intValue();
            if (mode < 0 || mode >= NATIVE_MODES.length) throw gap("GT现场输出仓原生模式超出固定域");
            Object nativeFluid = call(getFluid, meta); String name = nativeFluid == null ? "" : (String) call(fluidName, nativeFluid);
            if (nativeFluid != null && fluid(name, definition) != nativeFluid) throw gap("GT现场锁定流体不在固定命名快照内");
            return GregTechHatchProfiles.fluidOutput(NATIVE_MODES[mode], name);
        }
        SemanticValue item(NBTTagCompound tag) throws IOException {
            if (!tag.hasKey("id", 2) || !tag.hasKey("Count", 1) || tag.getByte("Count") != 1 || !tag.hasKey("Damage", 2))
                throw gap("GT锁定物品来源不是完整原生单件物品");
            SemanticValue value = InventoryCapture.item(tag);
            if (value == null) throw gap("GT锁定物品缺少完整命名语义");
            value = SemanticFields.without(value, "source");
            Item frozen = items.get(SemanticFields.text(value, "identity"));
            if (frozen == null || itemIds.get(frozen) == null || (short) itemIds.get(frozen).intValue() != tag.getShort("id"))
                throw gap("GT锁定物品来源身份不在固定注册快照内");
            String problem = GregTechHatchProfiles.ITEM_OUTPUT.validate(GregTechHatchProfiles.itemOutput(value));
            if (!problem.isEmpty()) throw gap(problem);
            return value;
        }
        ItemStack stack(SemanticValue value) throws IOException {
            if (value.propertyValues().isEmpty()) return null;
            Item frozen = items.get(SemanticFields.text(value, "identity"));
            if (frozen == null) throw gap("GT固定能力快照没有目标锁定物品");
            NBTTagCompound encoded = ForgeInventoryCodec.itemTag(value);
            if ((short) itemIds.get(frozen).intValue() != encoded.getShort("id")) throw gap("GT物品注册代际变化，需重新发布binding");
            ItemStack stack = ForgeInventoryCodec.stack(value);
            if (stack.getItem() != frozen || stack.stackSize != 1
                || !value.equals(item(stack.writeToNBT(new NBTTagCompound())))) throw gap("GT公开物品载体不能完整保持目标锁定属性");
            return stack;
        }
    }
    private static Field mutable(Class<?> type, String name, String owner, Class<?> valueType) throws ReflectiveOperationException, IOException {
        Field field = type.getField(name);
        if (!field.getDeclaringClass().getName().equals(owner) || field.getType() != valueType
            || Modifier.isStatic(field.getModifiers()) || Modifier.isFinal(field.getModifiers())) throw gap("GT仓公开配置字段ABI已变化：" + name);
        return field;
    }
    private static Method owned(Class<?> type, String name, String owner, Class<?> returns, Class<?>... parameters)
        throws ReflectiveOperationException, IOException {
        Method method = type.getMethod(name, parameters); requireOwner(method, owner);
        if (method.getReturnType() != returns) throw gap("GT仓公开方法返回类型已变化：" + name);
        return method;
    }
    private static void requireOwner(Method method, String owner) throws IOException {
        if (!method.getDeclaringClass().getName().equals(owner)) throw gap("GT仓公开方法声明者未准入：" + method.getName());
    }
    private static Object call(Method method, Object target, Object... arguments) throws IOException {
        try { return method.invoke(target, arguments); }
        catch (ReflectiveOperationException | RuntimeException failure) { throw new IOException("GT仓公开API失败：" + method.getName(), ForgeGregTechMachines.cause(failure)); }
    }
    private static ForgeBlockContent.HostEncodingGap gap(String problem) { return new ForgeBlockContent.HostEncodingGap(problem); }
}
