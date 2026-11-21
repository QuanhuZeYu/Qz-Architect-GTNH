package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.nbt.NBTTagCompound;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 三个玩家开关；原配方上下文只读核命名事实，背景与recipe原资料由共同观察正规化保留。 */
public final class GregTechMetaInputBusBinding implements GregTechMetaBindings.Binding {
    public static final String TYPE = "gregtech.api.metatileentity.implementations.MTEHatchInputBus";
    private final Map<String, Object> recipes;
    private final GregTechHatchBindings.AppearanceFacts appearance;
    private final Throwable appearanceFailure;
    GregTechMetaInputBusBinding() {
        appearance = null; appearanceFailure = null;
        try {
            Map<?, ?> registered = (Map<?, ?>) Class.forName("gregtech.api.recipe.RecipeMap").getField("ALL_RECIPE_MAPS").get(null);
            Map<String, Object> values = new HashMap<>();
            for (Map.Entry<?, ?> entry : registered.entrySet()) values.put((String) entry.getKey(), entry.getValue());
            recipes = Collections.unmodifiableMap(values);
        } catch (ReflectiveOperationException error) { throw new IllegalStateException("读取GT命名配方表失败", error); }
    }
    private GregTechMetaInputBusBinding(GregTechMetaInputBusBinding root, Object prototype) {
        recipes = root.recipes; GregTechHatchBindings.AppearanceFacts fixed = null; Throwable sourceFailure = null;
        try { fixed = new GregTechHatchBindings.AppearanceFacts(prototype); }
        catch (ReflectiveOperationException | IOException | LinkageError failure) { sourceFailure = GregTechAbi.expectedFailure(failure); }
        appearance = fixed; appearanceFailure = sourceFailure;
    }
    public static boolean supported(Object prototype) { return prototype != null && TYPE.equals(prototype.getClass().getName()); }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) {
        return supported(prototype) ? new GregTechMetaInputBusBinding(this, prototype) : probe(prototype) ? this : null;
    }
    public static int requireAppearance(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechMetaBindings.Binding binding = definition.profiles.binding(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles.INPUT_BUS);
        if (!(binding instanceof GregTechMetaInputBusBinding) || !supported(definition.prototype())) throw new ForgeBlockContent.HostEncodingGap("输入总线外观缺少所属固定 Binding");
        GregTechMetaInputBusBinding own = (GregTechMetaInputBusBinding) binding;
        if (own.appearance == null) throw GregTechAbi.expectedGap("输入总线固定外观事实不可用", own.appearanceFailure);
        own.appearance.definition(definition); return own.appearance.tierValue;
    }
    public boolean probe(Object prototype) {
        // 模式供应器只有真实编码模式槽，正常GUI没有输入总线的排序/过滤/限堆开关。
        return prototype != null && !GregTechPatternProviderBinding.supported(prototype)
            && !GregTechTurbineHousingBinding.supported(prototype)
            && !GregTechCraftingInputBinding.supported(prototype, true) && !GregTechCraftingInputBinding.supported(prototype, false)
            && ForgeGregTechMachines.inherits(prototype.getClass(), TYPE);
    }
    @Override public boolean supportsLocalConfiguration(ForgeGregTechMachines.Definition definition) {
        return GregTechChiselBusBinding.parentConfigurationAvailable(definition) || GregTechGtppBusBinding.parentConfigurationAvailable(definition) || GregTechLensBinding.parentConfigurationAvailable(definition) || GregTechExtrusionBinding.parentConfigurationAvailable(definition) || GregTechElectrodeBinding.parentConfigurationAvailable(definition);
    }
    public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound source, NBTTagCompound physical, int slots) throws IOException {
        for (String key : new String[] {"disableSort", "disableFilter", "disableLimited"})
            if (!source.hasKey(key, 1) || source.getByte(key) < 0 || source.getByte(key) > 1) throw new ForgeBlockContent.HostEncodingGap("GT输入总线缺少明确模式：" + key);
        // 历史 recipeMap 只保来源观察；玩家开关不以旧控制器上下文作捕获门槛。
        return SemanticValue.properties(
            SemanticValue.property("sorting_enabled", SemanticValue.bool(!source.getBoolean("disableSort"))),
            SemanticValue.property("filter_enabled", SemanticValue.bool(!source.getBoolean("disableFilter"))),
            SemanticValue.property("stack_limit_enabled", SemanticValue.bool(!source.getBoolean("disableLimited"))));
    }
    public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        if (meta != null && !probe(meta)) throw new ForgeBlockContent.HostEncodingGap("GT现场没有输入总线能力");
        if (GregTechGtppBusBinding.supported(definition.prototype())) GregTechGtppBusBinding.nativeAvailable(definition, meta == null ? definition.prototype() : meta);
        if (GregTechLensBinding.supported(definition.prototype())) GregTechLensBinding.nativeAvailable(definition, meta);
        if (GregTechExtrusionBinding.supported(definition.prototype())) GregTechExtrusionBinding.nativeAvailable(definition, meta);
        if (GregTechElectrodeBinding.supported(definition.prototype())) GregTechElectrodeBinding.nativeAvailable(definition, meta);
    }
    public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        preflight(definition, values, meta);
        SemanticValue compressed=GregTechCompressedInputBinding.inputPrototype(definition.prototype())?definition.compressedInput.read(meta):null;
        try {
            for (String[] field : new String[][] {{"sorting_enabled", "disableSort"}, {"filter_enabled", "disableFilter"}, {"stack_limit_enabled", "disableLimited"}})
                meta.getClass().getField(field[1]).setBoolean(meta, !SemanticFields.flag(values, field[0]));
            // 机壳背景只由结构形成派生；本binding仅应用玩家可配的输入总线字段。
            if(compressed!=null&&!compressed.equals(definition.compressedInput.read(meta)))throw new IOException("压缩总线输入开关配置改变LONG库存");
        } catch (ReflectiveOperationException error) { throw new IOException("GT输入总线配置失败", ForgeGregTechMachines.cause(error)); }
    }
    static boolean targetItemAllowed(GregTechMetaBindings.Snapshot profiles,SemanticValue state,Object meta,net.minecraft.item.ItemStack item)throws IOException {
        GregTechMetaBindings.Binding binding=profiles.binding(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles.INPUT_BUS);
        if(!(binding instanceof GregTechMetaInputBusBinding))throw new ForgeBlockContent.HostEncodingGap("压缩总线缺固定目标InputBus过滤binding");
        SemanticValue cfg=club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles.values(state,club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles.INPUT_BUS);
        if(cfg==null)throw new ForgeBlockContent.HostEncodingGap("压缩总线目标缺InputBus配置");
        if(meta==null||!binding.probe(meta))throw new ForgeBlockContent.HostEncodingGap("输入总线过滤缺少当前原生context");
        try{
            // 目标只声明过滤开关；recipe是controller当前派生的原对象，不从目标观察值构造。
            Object map=meta.getClass().getField("mRecipeMap").get(meta);
            if(map==null||!SemanticFields.flag(cfg,"filter_enabled"))return true;
            String name=(String)map.getClass().getField("unlocalizedName").get(map);
            if(((GregTechMetaInputBusBinding)binding).recipes.get(name)!=map)throw new ForgeBlockContent.HostEncodingGap("现场recipe不在固定快照");
            return Boolean.TRUE.equals(map.getClass().getMethod("containsInput",net.minecraft.item.ItemStack.class).invoke(map,item));
        }
        catch(ReflectiveOperationException failure){throw new IOException("目标InputBus物品过滤检查失败",ForgeGregTechMachines.cause(failure));}
    }
    @Override public void clearSource(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles.Profile profile,NBTTagCompound tag){
        // fresh来自当前TE时保原controller context；fullnew已由GT.clearProjected清源。
        for(String field:profile.sourceFields())if(!field.equals("recipeMap")&&!club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHatchAppearance.SOURCE_FIELDS.contains(field))tag.removeTag(field);
    }
    public void write(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException {
        preflight(definition, values, null);
        tag.setBoolean("disableSort", !SemanticFields.flag(values, "sorting_enabled"));
        tag.setBoolean("disableFilter", !SemanticFields.flag(values, "filter_enabled"));
        tag.setBoolean("disableLimited", !SemanticFields.flag(values, "stack_limit_enabled"));
        tag.setBoolean("migrationCircuitSlot", true);
    }
}
