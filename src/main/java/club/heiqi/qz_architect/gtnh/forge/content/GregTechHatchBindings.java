package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Method;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.tileentity.TileEntity;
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
import club.heiqi.qz_architect.platform.forge.content.InventoryCapture;

/** 265标准仓室只组合精确持久闭包；probe固定反射ABI，命名事实消费所属Definition。 */
public final class GregTechHatchBindings implements GregTechMetaBindings.Binding {
    public static final String INPUT = "gregtech.api.metatileentity.implementations.MTEHatchInput";
    public static final String MUFFLER = "gregtech.api.metatileentity.implementations.MTEHatchMuffler";
    public static final String HUMONGOUS = "bartworks.common.tileentities.tiered.MTEHumongousInputHatch";
    public static final String OUTPUT = "gregtech.api.metatileentity.implementations.MTEHatchOutput";
    public static final String OUTPUT_BUS = "gregtech.api.metatileentity.implementations.MTEHatchOutputBus";
    public static final String ENERGY = "gregtech.api.metatileentity.implementations.MTEHatchEnergy", DYNAMO = "gregtech.api.metatileentity.implementations.MTEHatchDynamo";
    public static final String DYNAMO_BUFFER = "gtPlusPlus.xmod.gregtech.api.metatileentity.implementations.MTEHatchDynamoBuffer";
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
    private final AppearanceFacts appearance;
    private final Throwable appearanceFailure;
    private volatile Map<Class<?>, Access> accesses = Collections.emptyMap();
    private GregTechHatchBindings(Kind kind, GregTechMetaProfiles.Profile profile) {
        this.kind = kind; this.profile = profile; appearance = null; appearanceFailure = null;
    }
    private GregTechHatchBindings(GregTechHatchBindings root, AppearanceFacts appearance, Throwable failure) {
        kind = root.kind; profile = root.profile; accesses = root.accesses; this.appearance = appearance; appearanceFailure = failure;
    }
    public static GregTechHatchBindings appearance() { return new GregTechHatchBindings(Kind.APPEARANCE, GregTechHatchProfiles.APPEARANCE); }
    public static GregTechHatchBindings fluidOutput() { return new GregTechHatchBindings(Kind.FLUID, GregTechHatchProfiles.FLUID_OUTPUT); }
    public static GregTechHatchBindings itemOutput() { return new GregTechHatchBindings(Kind.ITEM, GregTechHatchProfiles.ITEM_OUTPUT); }
    public static GregTechHatchBindings fluidInput() { return new GregTechHatchBindings(Kind.INPUT, GregTechHatchProfiles.FLUID_INPUT); }
    private static boolean inputType(String type) { return INPUT.equals(type) || GregTechBwFluidHatchBinding.INPUT.equals(type) || HUMONGOUS.equals(type) || GregTechMultiInputBinding.supportedType(type) || GregTechSolidifierBinding.TYPE.equals(type) || GregTechAirIntakeBinding.supportedType(type); }
    public static boolean inputPrototype(Object prototype) { return prototype != null && inputType(prototype.getClass().getName()); }
    static boolean humongous(Object prototype) { return prototype != null && HUMONGOUS.equals(prototype.getClass().getName()); }
    private static boolean fluidType(String type) { return OUTPUT.equals(type) || GregTechVoidBinding.FLUID.equals(type) || GregTechBwFluidHatchBinding.OUTPUT.equals(type); }
    private static boolean itemType(String type) { return OUTPUT_BUS.equals(type) || GregTechCompressedInputBinding.OUTPUT_TYPE.equals(type) || GregTechGtppBusBinding.outputType(type); }
    private static boolean energyType(String type) { return GregTechEnergyContent.hatchType(type); }
    /** 已核本地能源端口精确类型；缓冲动力仓复用Dynamo储能，不借多安培运行配置准入。 */
    public static boolean energyHatch(ForgeGregTechMachines.Definition definition) { return definition.energyStore != null && definition.energyStore.hatch(); }
    /** 普通Muffler仅九个已核原型，未知高级排气仓不借appearance准入。 */
    public static boolean mufflerPrototype(Object prototype) { return prototype != null && MUFFLER.equals(prototype.getClass().getName()); }
    /** 仅供共同wrapper选择已核分支；实际受理仍须检查Definition固定profile与完整目标。 */
    public static boolean outputPrototype(Object prototype) {
        return prototype != null && (fluidType(prototype.getClass().getName()) || itemType(prototype.getClass().getName()));
    }
    /** 标准仓、既有downlink及固定本地能源仓能力的配置入口，输出分类仍保持原范围。 */
    public static boolean configurationPrototype(ForgeGregTechMachines.Definition definition) {
        Object prototype=definition.prototype();
        return inputType(prototype.getClass().getName()) || outputPrototype(prototype) || GregTechDroneBinding.isDownlink(prototype) || energyHatch(definition) || mufflerPrototype(prototype);
    }
    private boolean accepts(Class<?> type) {
        String name = type.getName();
        return kind == Kind.FLUID ? fluidType(name) : kind == Kind.ITEM ? itemType(name) : kind == Kind.INPUT ? inputType(name)
            : inputType(name) || fluidType(name) || itemType(name) || GregTechDroneBinding.DOWNLINK.equals(name) || energyType(name) || MUFFLER.equals(name);
    }
    public static boolean standardFluidInput(Object prototype) {
        return prototype != null && (INPUT.equals(prototype.getClass().getName()) || humongous(prototype) || GregTechBwFluidHatchBinding.INPUT.equals(prototype.getClass().getName()));
    }
    public static boolean standardFluidOutput(Object prototype) {
        return prototype != null && (OUTPUT.equals(prototype.getClass().getName()) || GregTechBwFluidHatchBinding.OUTPUT.equals(prototype.getClass().getName()));
    }
    public static boolean standardItemOutput(Object prototype) { return prototype != null && OUTPUT_BUS.equals(prototype.getClass().getName()); }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) {
        if (prototype == null) return null;
        if (kind == Kind.APPEARANCE) {
            if (!probe(prototype)) return null;
            if (!mufflerPrototype(prototype) && !GregTechNonConsumableBinding.supported(prototype)) return this;
        } else if (!accepts(prototype.getClass())) return null;
        if ((kind == Kind.FLUID || kind == Kind.INPUT) && GregTechBwFluidHatchBinding.supported(prototype)) {
            probe(prototype); return new GregTechBwFluidHatchBinding(prototype, this);
        }
        boolean fixed = kind == Kind.APPEARANCE ? mufflerPrototype(prototype) || GregTechNonConsumableBinding.supported(prototype)
            : kind == Kind.INPUT ? standardFluidInput(prototype)
            : kind == Kind.FLUID ? standardFluidOutput(prototype) : standardItemOutput(prototype);
        if (!fixed) return probe(prototype) ? this : null;
        // 最小来源先固定；配置 Access 的失败保留为所属操作能力缺口。
        AppearanceFacts source = null; Throwable sourceFailure = null;
        try {
            if (GregTechNonConsumableBinding.supported(prototype)) source = new NonConsumableAppearance(prototype);
            else if (mufflerPrototype(prototype)) source = new MufflerAppearance(prototype);
            else if (humongous(prototype)) source = new HumongousAppearance(prototype);
            else source = new AppearanceFacts(prototype);
        }
        catch (ReflectiveOperationException | IOException | LinkageError failure) { sourceFailure = GregTechAbi.expectedFailure(failure); }
        if (kind != Kind.APPEARANCE) probe(prototype);
        return new GregTechHatchBindings(this, source, sourceFailure);
    }
    static AppearanceFacts appearance(GregTechMetaBindings.Snapshot profiles, String profile) throws IOException {
        GregTechMetaBindings.Binding binding = profiles.binding(profile);
        if (binding instanceof GregTechBwFluidHatchBinding) return ((GregTechBwFluidHatchBinding) binding).appearance();
        if (!(binding instanceof GregTechHatchBindings)) throw gap("标准仓缺少本用途外观来源 Binding");
        GregTechHatchBindings fixed = (GregTechHatchBindings) binding;
        if (fixed.appearance == null) throw GregTechAbi.expectedGap("标准仓固定外观事实不可用", fixed.appearanceFailure);
        return fixed.appearance;
    }
    public static int requireAppearance(ForgeGregTechMachines.Definition definition, String profile) throws IOException {
        AppearanceFacts fixed = appearance(definition.profiles, profile); fixed.definition(definition); return fixed.tierValue;
    }
    @Override public java.util.Set<Integer> hiddenInventorySlots(ForgeGregTechMachines.Definition definition) {
        return humongous(definition.prototype())?Collections.singleton(2):Collections.emptySet();
    }
    @Override public boolean requiresConfiguration() { return kind != Kind.APPEARANCE; }
    @Override public boolean requiredFor(Object prototype) {
        return kind == Kind.APPEARANCE ? probe(prototype) : prototype != null && accepts(prototype.getClass());
    }
    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        return configurationPrototype(definition) ? requiredProfiles(definition, state) : "";
    }
    @Override public boolean probe(Object prototype) {
        // 观察只消费固定来源资料；配置ABI、容量与真实库存由所属binding独立准入。
        if(kind==Kind.APPEARANCE)return prototype!=null&&(GregTechVoidBinding.supported(prototype)||GregTechChargingBinding.batteryHatchType(prototype.getClass().getName())||accepts(prototype.getClass())
            ||ForgeGregTechMachines.inherits(prototype.getClass(),"gregtech.api.metatileentity.implementations.MTEHatchInputBus")
            ||GregTechHeatSensorBinding.supported(prototype)||GregTechPHSensorBinding.supported(prototype)
            ||GregTechRotorAssemblyBinding.supported(prototype)||GregTechNonConsumableBinding.supported(prototype)
            ||GregTechToxicSensorBinding.supported(prototype)||GregTechNeutronSensorBinding.supported(prototype)
            ||GregTechElectrodeDetectorBinding.supported(prototype)||GregTechBlackHoleUtilityBinding.supported(prototype)||GregTechMagnetBinding.supported(prototype)||GregTechMEInputBinding.supported(prototype)||GregTechMEOutputBinding.supported(prototype)||GregTechDataAccessBinding.supported(prototype)||GregTechDataEndpointBinding.supported(prototype)||GregTechMaintenanceBinding.supported(prototype)||GregTechRackBinding.supported(prototype)||GregTechObjectHolderBinding.supported(prototype)||GregTechUncertaintyBinding.supported(prototype)||GregTechCokeBinding.hatch(prototype)||GregTechAdvancedMufflerBinding.supported(prototype)||GregTechLensBinding.supported(prototype)||GregTechLockedFluidHatchBinding.supported(prototype));
        if (prototype == null || !accepts(prototype.getClass())) return false;
        synchronized (this) {
            Access published = accesses.get(prototype.getClass());
            if (published != null) {
                try { published.nativeAvailable(prototype); return true; }
                catch (IOException unavailable) { GregTechAbi.expectedFailure(unavailable); return false; }
            }
            try {
                Access access = new Access(prototype.getClass(), kind);
                access.nativeAvailable(prototype);
                Map<Class<?>, Access> next = new HashMap<>(accesses);
                next.put(prototype.getClass(), access);
                accesses = Collections.unmodifiableMap(next);
                return true;
            } catch (ReflectiveOperationException | LinkageError | IOException unavailable) { GregTechAbi.expectedFailure(unavailable); return false; }
        }
    }
    private Access access(ForgeGregTechMachines.Definition definition) throws IOException {
        Access access = accesses.get(definition.prototype().getClass());
        if (access == null) throw gap("GT仓原型不在已发布的精确binding快照内");
        return access;
    }
    /** 非消耗舱原生存档跳过 MTEHatch，背景只取同一次现场快照。 */
    @Override public Optional<SemanticValue> captureObserved(ForgeGregTechMachines.Definition definition, SemanticValue observations) throws IOException {
        if (kind != Kind.APPEARANCE || !GregTechNonConsumableBinding.supported(definition.prototype())) return null;
        SemanticValue fact = SemanticFields.get(observations, GregTechHatchProfiles.APPEARANCE_ID);
        SemanticValue page = SemanticFields.get(fact, "page"), index = SemanticFields.get(fact, "index");
        if (page == null || page.type != SemanticValue.Type.INT || index == null || index.type != SemanticValue.Type.INT)
            return Optional.empty();
        try {
            return Optional.of(definition.profiles.hatchContext().capture((int) page.bits(), (int) index.bits()));
        } catch (ForgeBlockContent.HostEncodingGap unavailable) {
            return Optional.empty();
        }
    }

    static SemanticValue captureAppearanceObservation(ForgeGregTechMachines.Definition definition, TileEntity tile, Object meta) throws IOException {
        if (!GregTechNonConsumableBinding.supported(definition.prototype())) return null;
        GregTechMetaBindings.Binding entry = definition.profiles.binding(GregTechHatchProfiles.APPEARANCE_ID);
        if (!(entry instanceof GregTechHatchBindings)) return null;
        AppearanceFacts facts = ((GregTechHatchBindings) entry).appearance;
        if (!(facts instanceof NonConsumableAppearance)) return null;
        try {
            return SemanticValue.properties(SemanticValue.property(GregTechHatchProfiles.APPEARANCE_ID,
                ((NonConsumableAppearance) facts).observe(definition, tile, meta)));
        } catch (IOException unavailable) {
            // 这里只降级明确的观察缺口和 GregTechAbi 包装的反射访问失败。
            if (!(unavailable instanceof ForgeBlockContent.HostEncodingGap)
                && !(unavailable.getCause() instanceof IllegalAccessException)) throw unavailable;
            expectedFailure(unavailable);
            return null;
        }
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
        if (kind == Kind.APPEARANCE) {
            requireAppearanceShape(definition, null);
            return definition.profiles.hatchContext().capture(source);
        }
        if (kind == Kind.FLUID) {
            // 来源损坏交单项gap保留原根，缺根沿原生默认模式0。
            if (source.hasKey("mMode") && !source.hasKey("mMode", 1)) throw gap("GT输出仓来源mMode必须是BYTE");
            int mode = source.getByte("mMode");
            if (mode < 0 || mode >= NATIVE_MODES.length) throw gap("GT输出仓来源mMode超出固定模式域：" + mode);
            String fluid = source.hasKey("lockedFluidName") ? source.getString("lockedFluidName") : "";
            access.fluid(fluid, definition);
            return GregTechHatchProfiles.fluidOutput(NATIVE_MODES[mode], fluid);
        }
        if (kind == Kind.INPUT) {
            // 历史 recipeMap 不作为配置或资源门槛；实际供液仍核现场原对象与目标过滤。
            // recipeMap保留在共同properties，由固定纯观察owner迁移；正式配置仅过滤开关。
            return SemanticValue.properties(SemanticValue.property("filter_enabled",SemanticValue.bool(!source.getBoolean("disableFilter"))));
        }
        // lockedItem在独立字段，不在Inventory中；不修改physical，也不产生物品需求。
        return GregTechHatchProfiles.itemOutput(source.hasKey("lockedItem")
            ? access.item(source.getCompoundTag("lockedItem"), definition) : SemanticValue.properties());
    }
    /** 所属流体仓派生直接读回固定配置事实，不依赖首次tick前的save省略行为。 */
    SemanticValue readFluidInput(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        Access access = access(definition); access.nativeAvailable(meta);
        return SemanticValue.properties(SemanticValue.property("filter_enabled", SemanticValue.bool(access.filterEnabled(meta))));
    }
    SemanticValue readFluidOutput(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        Access access = access(definition); access.nativeAvailable(meta);
        return access.fluidState(meta, definition);
    }
    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        String problem = profile.validate(values);
        if (!problem.isEmpty()) throw gap(problem);
        if(kind==Kind.APPEARANCE){
            requireAppearanceShape(definition, meta);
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
        if (kind == Kind.ITEM) access.stack(SemanticFields.get(values, "locked_item"), definition);
    }
    private static void requireAppearanceShape(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
        if (GregTechDataEndpointBinding.supported(definition.prototype())) GregTechDataEndpointBinding.requireHatchShape(definition, meta);
        if (GregTechRackBinding.supported(definition.prototype())) GregTechRackBinding.requireHatchShape(definition, meta);
        if (GregTechRotorAssemblyBinding.supported(definition.prototype())) GregTechRotorAssemblyBinding.requireHatchShape(definition, meta);
        if (GregTechObjectHolderBinding.supported(definition.prototype())) GregTechObjectHolderBinding.requireHatchShape(definition, meta);
        if (GregTechUncertaintyBinding.supported(definition.prototype())) GregTechUncertaintyBinding.requireHatchShape(definition, meta);
        if (GregTechAirIntakeBinding.supported(definition.prototype())) GregTechAirIntakeBinding.requireHatchShape(definition, meta);
        if (GregTechCokeBinding.hatch(definition.prototype())) GregTechCokeBinding.requireHatchShape(definition, meta);
        if (GregTechMagnetBinding.supported(definition.prototype())) GregTechMagnetBinding.requireHatchShape(definition, meta);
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
            call(access.setItem, meta, access.stack(SemanticFields.get(values, "locked_item"), definition));
            ItemStack actual = (ItemStack) call(access.getItem, meta);
            SemanticValue observed = actual == null ? SemanticValue.properties() : access.item(actual.writeToNBT(new NBTTagCompound()), definition);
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
        if (specific == null && !energyHatch(definition) && !mufflerPrototype(definition.prototype())) return "GT仓配置不属于已核精确仓室族";
        String appearance=requiredAppearance(definition,state);if(!appearance.isEmpty())return appearance;
        if(specific!=null&&(!definition.profiles.has(specific)||GregTechMetaProfiles.values(state,specific)==null))
            return "GT仓目标缺少固定配置能力："+specific;
        if(GregTechMultiInputBinding.supportedType(type)){String problem=GregTechMultiInputBinding.required(definition,state);if(!problem.isEmpty())return problem;}
        if(GregTechCompressedInputBinding.OUTPUT_TYPE.equals(type)){String problem=GregTechCompressedInputBinding.required(definition,state);if(!problem.isEmpty())return problem;}
        if (HUMONGOUS.equals(type)) {
            if(definition.inputFacts==null||definition.fluidTank==null)return "Humongous缺少固定三槽布局或2B单槽流体能力";
            String problem=definition.inputFacts.targetProblem(state);if(!problem.isEmpty())return problem;
        }
        if(mufflerPrototype(definition.prototype())){
            if(definition.mufflerFacts==null)return "Muffler缺少固定零槽零资源事实";
            return definition.mufflerFacts.targetProblem(state);
        }
        if (energyHatch(definition)) {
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
        if (!energyHatch(definition)) return;
        GregTechMetaBindings.Binding binding = definition.profiles.binding(GregTechHatchProfiles.APPEARANCE_ID);
        if (binding == null) throw gap("能源仓缺少所属固定外观ABI");
        if (meta == null || meta.getClass() != definition.prototype().getClass() || !(meta instanceof net.minecraft.inventory.IInventory)
            || ((net.minecraft.inventory.IInventory)meta).getSizeInventory() != 0) throw gap("能源仓原生身份或零槽布局变化");
        // APPEARANCE只发布观察能力，不发布配置Access；能源原生事实由固定energyStore负责。
    }
    /** 只读核固定Input binding内的目标recipe/filter；不临时修改现场再模拟fill。 */
    static boolean targetFluidAllowed(GregTechMetaBindings.Snapshot profiles, Class<?> type, SemanticValue state,Object meta, net.minecraftforge.fluids.FluidStack fluid) throws IOException {
        GregTechMetaBindings.Binding host = profiles.binding(GregTechHatchProfiles.FLUID_INPUT_ID);
        GregTechBwFluidHatchBinding bw = host instanceof GregTechBwFluidHatchBinding ? (GregTechBwFluidHatchBinding) host : null;
        if (bw != null) host = bw.delegate();
        if (!(host instanceof GregTechHatchBindings) || ((GregTechHatchBindings) host).kind != Kind.INPUT)
            throw gap("输入仓缺少固定目标流体资格binding");
        Access access = ((GregTechHatchBindings) host).accesses.get(type);
        SemanticValue values = GregTechMetaProfiles.values(state, GregTechHatchProfiles.FLUID_INPUT_ID);
        if (access == null || values == null) throw gap("输入仓目标资格不在所属固定快照内");
        String problem = GregTechHatchProfiles.FLUID_INPUT.validate(values); if (!problem.isEmpty()) throw gap(problem);
        if(meta==null||meta.getClass()!=type)throw gap("输入仓过滤缺少当前原生context");
        if (bw != null) return bw.targetAllowed(meta, fluid);
        if (GregTechAirIntakeBinding.supportedType(type.getName())) return GregTechAirIntakeBinding.targetFluidAllowed(profiles, type, meta, fluid);
        Object recipe = access.currentRecipe(meta);
        return !SemanticFields.flag(values, "filter_enabled") || recipe == null || Boolean.TRUE.equals(call(access.containsFluid, recipe, fluid));
    }
    private static byte nativeMode(String mode) throws IOException {
        for (byte index = 0; index < NATIVE_MODES.length; index++) if (NATIVE_MODES[index].equals(mode)) return index;
        throw gap("GT输出仓没有目标命名模式的原生编码");
    }
    /** 共同身份值只固定注册、等级与成品；型号规则由所属叶来源补充。 */
    static class AppearanceFacts {
        final Object prototype; final Class<?> type; final GregTechMetaFacts.Registry registered; final Object[] registry; final Field registryField, tier;
        final Method name; final int id, metadata, tierValue, itemId; final String canonical, itemName; final Item item;
        AppearanceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; type = prototype.getClass();
            tier = field(type, "mTier", TIERED, byte.class);
            if (!Modifier.isFinal(tier.getModifiers())) throw gap("标准仓等级不是 final 来源事实");
            tierValue = tier.getByte(prototype); if (tierValue < 0 || tierValue >= 15) throw gap("标准仓等级超出纹理资料域");
            name = method(type, "getMetaName", COMMON, String.class); canonical = (String) call(name, prototype);
            ItemStack form = (ItemStack) call(method(type, "getStackForm", META, ItemStack.class, long.class), prototype, 1L);
            if (form == null || form.getItem() == null || form.stackSize != 1 || form.hasTagCompound()
                || form.getItem().getClass() != nativeClass("gregtech.common.blocks.ItemMachines")) throw gap("标准仓缺少原注册成品");
            id = form.getItemDamage(); item = form.getItem(); itemName = (String) Item.itemRegistry.getNameForObject(item); itemId = Item.getIdFromItem(item);
            if (itemName == null || canonical == null) throw gap("标准仓成品或原型缺命名身份");
            GregTechMetaFacts.Registry fixed = GregTechMetaFacts.registry(prototype, type.getName(), id, canonical, "标准仓");
            registered = fixed; registry = fixed.table; registryField = fixed.field;
            if (!Modifier.isFinal(registryField.getModifiers())) throw gap("标准仓注册表不是 final 声明");
            metadata = (Byte) call(method(type, "getTileEntityBaseType", TIERED, byte.class), prototype);
            identity();
        }
        AppearanceFacts(AppearanceFacts fixed) {
            prototype = fixed.prototype; type = fixed.type; registered = fixed.registered; registry = fixed.registry; registryField = fixed.registryField; tier = fixed.tier; name = fixed.name;
            id = fixed.id; metadata = fixed.metadata; tierValue = fixed.tierValue; itemId = fixed.itemId; canonical = fixed.canonical; itemName = fixed.itemName; item = fixed.item;
        }
        final void identity() throws IOException {
            if (read(registryField, null) != registry || id < 0 || id >= registry.length || registry[id] != prototype || prototype.getClass() != type
                || ((Byte) read(tier, prototype)).intValue() != tierValue || !canonical.equals(call(name, prototype))
                || Item.itemRegistry.getObject(itemName) != item || Item.getItemById(itemId) != item || !itemName.equals(Item.itemRegistry.getNameForObject(item)))
                throw gap("标准仓固定注册、等级或成品身份变化");
        }
        void published() throws IOException { identity(); }
        final void definition(ForgeGregTechMachines.Definition definition) throws IOException {
            identity();
            if (definition == null || definition.prototype() != prototype || definition.pipe || definition.id != id || definition.baseType != metadata || !canonical.equals(definition.nativeCanonical))
                throw gap("标准仓外观不属于本用途固定 Definition");
            ItemStack form = definition.stack();
            if (form.getItem() != item || form.getItemDamage() != id || form.stackSize != 1 || form.hasTagCompound()) throw gap("标准仓固定成品引用变化");
        }
        final void publication(Object[] registry, int id, Object prototype, String canonical) throws IOException {
            if (this.registry != registry || this.id != id || this.prototype != prototype || !this.canonical.equals(canonical)) throw gap("标准仓操作事实未消费同用途来源");
            identity();
        }
    }
    private static final class NonConsumableAppearance extends AppearanceFacts {
        private final Field page, index;
        private final GregTechMetaFacts.Carrier carrier;

        NonConsumableAppearance(Object prototype) throws ReflectiveOperationException, IOException {
            super(prototype);
            Class<?> hatch = nativeClass(HATCH, type.getClassLoader());
            if (id != 9415 && id != 9416 || type.getSuperclass().getSuperclass() != hatch)
                throw gap("非消耗舱固定背景身份变化");
            carrier = GregTechMetaFacts.carrier(type);
            page = textureField(hatch, "texturePage");
            index = textureField(hatch, "textureIndex");
        }

        private static Field textureField(Class<?> hatch, String name) throws NoSuchFieldException, IOException {
            Field field = hatch.getDeclaredField(name);
            int flags = field.getModifiers();
            if (field.getType() != int.class || !Modifier.isPrivate(flags) || Modifier.isStatic(flags))
                throw gap("非消耗舱原生背景字段声明变化：" + name);
            field.setAccessible(true);
            return field;
        }

        SemanticValue observe(ForgeGregTechMachines.Definition definition, TileEntity tile, Object meta) throws IOException {
            definition(definition);
            if (meta == null || meta.getClass() != type || !canonical.equals(call(name, meta))
                || carrier.live(meta, id, metadata, false, "非消耗舱背景") != tile)
                throw gap("非消耗舱背景现场身份变化");
            return SemanticValue.properties(SemanticValue.property("page", SemanticValue.intValue((Integer) read(page, meta))),
                SemanticValue.property("index", SemanticValue.intValue((Integer) read(index, meta))));
        }
    }
    private static final class MufflerAppearance extends AppearanceFacts {
        MufflerAppearance(Object prototype) throws ReflectiveOperationException, IOException {
            super(prototype);
            if (id < 91 || id > 99 || tierValue != id - 90 || !String.format(java.util.Locale.ROOT, "hatch.muffler.tier.%02d", tierValue).equals(canonical))
                throw gap("Muffler仅接已发布九型");
        }
    }
    private static final class HumongousAppearance extends AppearanceFacts {
        HumongousAppearance(Object prototype) throws ReflectiveOperationException, IOException {
            super(prototype);
            if (id != 12799 || tierValue != 13 || !"humongousinputhatch".equals(canonical)) throw gap("Humongous仅接已发布单型");
        }
    }

    /** 仅初次发布绑定本机成品与原型身份；普通profile/盖板重组直接沿用。 */
    static final class MufflerFacts extends AppearanceFacts {
        final Class<?> baseType; final Field fluid;
        final Method realInventory,capacity,euCapacity,steamCapacity,energy,steam,base,baseMeta,baseId;final Method[] containerModes;
        MufflerFacts(AppearanceFacts source,club.heiqi.qz_architect.core.instance.MaterialContainer.Key itemKey)throws ReflectiveOperationException,IOException {
            super(source);
            Class<?> parent=type;for(String expected:new String[]{MUFFLER,HATCH,TANK,TIERED,META,COMMON}){
                if(parent!=Class.forName(expected,false,type.getClassLoader()))throw gap("Muffler原父链/classSpace变化");parent=parent.getSuperclass();
            }
            fluid=mutable(type,"mFluid",TANK,net.minecraftforge.fluids.FluidStack.class);
            realInventory=method(type,"getRealInventory",COMMON,ItemStack[].class);
            GregTechInventoryAbi.size(type,COMMON);GregTechInventoryAbi.get(type,COMMON);GregTechInventoryAbi.set(type,META); // setter最近声明者是Meta，不能按底层数组猜Common。
            capacity=method(type,"getCapacity",COMMON,int.class);euCapacity=method(type,"maxEUStore",META,long.class);steamCapacity=method(type,"maxSteamStore",META,long.class);
            energy=method(type,"getEUVar",META,long.class);steam=method(type,"getSteamVar",META,long.class);
            containerModes=new Method[]{method(type,"doesFillContainers",HATCH,boolean.class),method(type,"doesEmptyContainers",HATCH,boolean.class),method(type,"canTankBeFilled",HATCH,boolean.class),method(type,"canTankBeEmptied",HATCH,boolean.class)};
            base=method(type,"getBaseMetaTileEntity",META,Class.forName("gregtech.api.interfaces.tileentity.IGregTechTileEntity",false,type.getClassLoader()));
            baseType=Class.forName("gregtech.api.metatileentity.BaseMetaTileEntity",false,type.getClassLoader());
            baseMeta=method(baseType,"getMetaTileEntity",baseType.getName(),Class.forName("gregtech.api.interfaces.metatileentity.IMetaTileEntity",false,type.getClassLoader()));baseId=method(baseType,"getMetaTileID",baseType.getName(),int.class);
            if (!itemName.equals(itemKey.identity) || itemKey.damage != id) throw gap("Muffler操作成品与固定来源不符");
            shape(prototype);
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
    static MufflerFacts bindMuffler(Object[] registry,int id,int metadata,Object prototype,String canonical,club.heiqi.qz_architect.core.instance.MaterialContainer.Key item,GregTechMetaBindings.Snapshot profiles) {
        if(!mufflerPrototype(prototype))return null;
        try{AppearanceFacts source=appearance(profiles,GregTechHatchProfiles.APPEARANCE_ID);source.publication(registry,id,prototype,canonical);if(!(source instanceof MufflerAppearance)||source.metadata!=metadata)throw gap("Muffler缺少同用途来源");return new MufflerFacts(source,item);}catch(ReflectiveOperationException|IOException unavailable){
            GregTechAbi.expectedFailure(unavailable);
            org.apache.logging.log4j.LogManager.getLogger(GregTechHatchBindings.class).warn("Muffler固定原生事实准入失败："+canonical+" #"+id,unavailable);return null;
        }
    }
    /** 原型构造4槽，newMetaEntity经Input(String...)创建3槽；只0/1是真实库存。 */
    static final class InputFacts extends AppearanceFacts {
        final Method realInventory; final Item display; final int displayId; final String displayName;
        InputFacts(AppearanceFacts source)throws ReflectiveOperationException,IOException {
            super(source);
            Class<?> root=type;for(String expected:new String[]{HUMONGOUS,INPUT,HATCH,TANK,TIERED,META,COMMON}) {
                if(root==null||root!=Class.forName(expected,false,type.getClassLoader()))throw gap("Humongous父链或classSpace变化");root=root.getSuperclass();
            }
            realInventory=method(type,"getRealInventory",COMMON,ItemStack[].class);
            GregTechInventoryAbi.size(type,COMMON);
            for(String method:new String[]{"getInputSlot","getOutputSlot","getStackDisplaySlot"})method(type,method,TANK,int.class);
            method(type,"isValidSlot",TANK,boolean.class,int.class);
            if(!Integer.valueOf(0).equals(call(type.getMethod("getInputSlot"),prototype))||!Integer.valueOf(1).equals(call(type.getMethod("getOutputSlot"),prototype))||!Integer.valueOf(2).equals(call(type.getMethod("getStackDisplaySlot"),prototype)))throw gap("Humongous原输入/输出/显示槽变化");
            Method empty=method(type,"doesEmptyContainers",INPUT,boolean.class),fill=method(type,"doesFillContainers",HATCH,boolean.class);
            if(!Boolean.TRUE.equals(call(empty,prototype))||!Boolean.FALSE.equals(call(fill,prototype)))throw gap("Humongous原容器倒空/填充行为变化");
            Class<?> list=Class.forName("gregtech.api.enums.ItemList",false,type.getClassLoader());Object value=list.getField("Display_Fluid").get(null);
            display=(Item)call(method(list,"getItem",list.getName(),Item.class),value);
            if(display==null)throw gap("Humongous原流体显示物品未发布");
            displayId=Item.getIdFromItem(display);displayName=(String)Item.itemRegistry.getNameForObject(display);
            if(!display.getClass().getName().equals("gregtech.common.items.ItemFluidDisplay")||displayName==null)throw gap("Humongous原流体显示物品注册事实不可用");
            shape(prototype);
        }
        void published()throws IOException {
            super.published();
            if(Item.getItemById(displayId)!=display||Item.itemRegistry.getObject(displayName)!=display)throw gap("Humongous派生显示物品引用变化");
        }
        void shape(Object meta)throws IOException {
            published();try {
                if(meta==null||meta.getClass()!=type||tier.getByte(meta)!=tierValue||!canonical.equals(call(name,meta))||!(meta instanceof net.minecraft.inventory.IInventory))throw gap("Humongous现场身份/tier不是固定原型");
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
    static InputFacts bindInput(Object[] registry,int id,Object prototype,String canonical,GregTechMetaBindings.Snapshot profiles) {
        if(!humongous(prototype))return null;
        try{AppearanceFacts source=appearance(profiles,GregTechHatchProfiles.FLUID_INPUT_ID);source.publication(registry,id,prototype,canonical);if(!(source instanceof HumongousAppearance))throw gap("Humongous缺少同用途来源");return new InputFacts(source);}catch(ReflectiveOperationException|IOException unavailable){GregTechAbi.expectedFailure(unavailable);return null;}
    }
    private static final class Access {
        final Class<?> type;
        final Method getMode, setMode, getFluid, setFluid, fluidName, getItem, setItem;
        final Field disableFilter, recipeMap;
        final Method containsFluid;
        final GregTechRecipeMapSnapshot recipes;
        Access(Class<?> type, Kind kind) throws ReflectiveOperationException, IOException {
            this.type = type;
            String name = type.getName(), owner = energyType(name) || MUFFLER.equals(name) ? name : GregTechDroneBinding.DOWNLINK.equals(name) ? GregTechDroneBinding.DOWNLINK : inputType(name) ? INPUT : fluidType(name) ? OUTPUT : OUTPUT_BUS;
            if (!name.equals(owner) && !HUMONGOUS.equals(name) && !GregTechMultiInputBinding.supportedType(name) && !GregTechSolidifierBinding.TYPE.equals(name) && !GregTechCompressedInputBinding.OUTPUT_TYPE.equals(name) && !GregTechGtppBusBinding.outputType(name) && !GregTechAirIntakeBinding.supportedType(name) && !GregTechVoidBinding.FLUID.equals(name) && !GregTechBwFluidHatchBinding.OUTPUT.equals(name) && !GregTechBwFluidHatchBinding.INPUT.equals(name)) throw gap("GT仓只接受已核精确输入/输出类，未知派生保留缺口");
            if (kind == Kind.INPUT) {
                Class<?> recipeType = Class.forName("gregtech.api.recipe.RecipeMap", false, type.getClassLoader());
                containsFluid = method(recipeType, "containsInput", recipeType.getName(), boolean.class, net.minecraftforge.fluids.FluidStack.class);
                disableFilter = mutable(type, "disableFilter", INPUT, boolean.class);
                recipeMap = mutable(type, "mRecipeMap", INPUT, recipeType);
                Field registry = recipeType.getField("ALL_RECIPE_MAPS");
                if (registry.getDeclaringClass() != recipeType || !Modifier.isStatic(registry.getModifiers())
                    || !Map.class.isAssignableFrom(registry.getType())) throw gap("GT命名配方表注册ABI已变化");
                recipes = new GregTechRecipeMapSnapshot(recipeType, registry);
            } else { containsFluid = null; disableFilter = null; recipeMap = null; recipes = null; }
            if (kind == Kind.FLUID) {
                Class<?> fluidType = Class.forName("net.minecraftforge.fluids.Fluid", false, type.getClassLoader());
                getMode = method(type, "getMode", OUTPUT, byte.class); setMode = method(type, "setMode", OUTPUT, void.class, byte.class);
                getFluid = method(type, "getLockedFluid", OUTPUT, fluidType); setFluid = method(type, "setLockedFluid", OUTPUT, void.class, fluidType);
                fluidName = fluidType.getMethod("getName");
            } else {
                getMode = null; setMode = null; getFluid = null; setFluid = null; fluidName = null;
            }
            if (kind == Kind.ITEM) {
                getItem = method(type, "getLockedItem", OUTPUT_BUS, ItemStack.class);
                setItem = method(type, "setLockedItem", OUTPUT_BUS, void.class, ItemStack.class);
            } else { getItem = null; setItem = null; }
        }
        void nativeAvailable(Object meta) throws IOException {
            if (meta == null || meta.getClass() != type) throw gap("GT仓现场类与固定原型不符");
            if(MUFFLER.equals(type.getName())&&(!(meta instanceof net.minecraft.inventory.IInventory)||((net.minecraft.inventory.IInventory)meta).getSizeInventory()!=0))throw gap("Muffler原公开库存必须为零槽");
            if (energyType(type.getName()) && (!(meta instanceof net.minecraft.inventory.IInventory) || ((net.minecraft.inventory.IInventory)meta).getSizeInventory() != 0))
                throw gap("能源仓原生库存不再是零槽布局");
        }
        void applyInput(Object meta, SemanticValue values) throws IOException {
            try {
                disableFilter.setBoolean(meta, !SemanticFields.flag(values, "filter_enabled"));
            } catch (IllegalAccessException failure) { throw new IOException("写入GT输入仓公开配置字段失败", failure); }
        }
        boolean filterEnabled(Object meta)throws IOException{try{return !disableFilter.getBoolean(meta);}catch(IllegalAccessException failure){throw new IOException("读回GT过滤开关失败",failure);}}
        Object currentRecipe(Object meta)throws IOException{
            try{Object recipe=recipeMap.get(meta);if(recipe!=null&&recipes.fixedMap.get((String)recipes.nameField.get(recipe))!=recipe)throw gap("GT输入仓当前配方表不在固定命名快照内");return recipe;}
            catch(IllegalAccessException failure){throw new IOException("读取GT现场派生配方上下文失败",failure);}
        }
        Object fluid(String name, ForgeGregTechMachines.Definition definition) throws IOException {
            if (name.isEmpty()) return null;
            // 输出过滤独立于真实持液能力，虚空仓也消费本用途流体版本。
            return definition.fluidFacts().fluid(name);
        }
        SemanticValue fluidState(Object meta, ForgeGregTechMachines.Definition definition) throws IOException {
            int mode = ((Byte) call(getMode, meta)).intValue();
            if (mode < 0 || mode >= NATIVE_MODES.length) throw gap("GT现场输出仓原生模式超出固定域");
            Object nativeFluid = call(getFluid, meta); String name = nativeFluid == null ? "" : (String) call(fluidName, nativeFluid);
            if (nativeFluid != null && fluid(name, definition) != nativeFluid) throw gap("GT现场锁定流体不在固定命名快照内");
            return GregTechHatchProfiles.fluidOutput(NATIVE_MODES[mode], name);
        }
        SemanticValue item(NBTTagCompound tag, ForgeGregTechMachines.Definition definition) throws IOException {
            if (!tag.hasKey("id", 2) || !tag.hasKey("Count", 1) || tag.getByte("Count") != 1 || !tag.hasKey("Damage", 2))
                throw gap("GT锁定物品来源不是完整原生单件物品");
            SemanticValue value = InventoryCapture.item(tag);
            if (value == null) throw gap("GT锁定物品缺少完整命名语义");
            value = SemanticFields.without(value, "source");
            String name = SemanticFields.text(value, "identity");
            if ((short) definition.itemNames().id(name) != tag.getShort("id"))
                throw gap("GT锁定物品来源身份不在固定注册快照内");
            String problem = GregTechHatchProfiles.ITEM_OUTPUT.validate(GregTechHatchProfiles.itemOutput(value));
            if (!problem.isEmpty()) throw gap(problem);
            return value;
        }
        ItemStack stack(SemanticValue value, ForgeGregTechMachines.Definition definition) throws IOException {
            if (value.propertyValues().isEmpty()) return null;
            String name = SemanticFields.text(value, "identity");
            Item frozen = definition.itemNames().require(name);
            NBTTagCompound encoded = ForgeInventoryCodec.itemTag(value);
            if ((short) definition.itemNames().id(name) != encoded.getShort("id")) throw gap("GT物品注册代际变化，需重新发布binding");
            ItemStack stack = ForgeInventoryCodec.stack(value);
            if (stack.getItem() != frozen || stack.stackSize != 1
                || !value.equals(item(stack.writeToNBT(new NBTTagCompound()), definition))) throw gap("GT公开物品载体不能完整保持目标锁定属性");
            return stack;
        }
    }
    private static Field mutable(Class<?> type, String name, String owner, Class<?> valueType) throws ReflectiveOperationException, IOException {
        Field field = type.getField(name);
        if (!field.getDeclaringClass().getName().equals(owner) || field.getType() != valueType
            || Modifier.isStatic(field.getModifiers()) || Modifier.isFinal(field.getModifiers())) throw gap("GT仓公开配置字段ABI已变化：" + name);
        return field;
    }
    private static ForgeBlockContent.HostEncodingGap gap(String problem) { return new ForgeBlockContent.HostEncodingGap(problem); }
}
