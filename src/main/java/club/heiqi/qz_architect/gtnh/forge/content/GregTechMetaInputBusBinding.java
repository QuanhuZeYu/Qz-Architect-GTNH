package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.nbt.NBTTagCompound;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHatchAppearance;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 265输入总线的三个模式、命名配方上下文和当前电路槽编码。 */
final class GregTechMetaInputBusBinding implements GregTechMetaBindings.Binding {
    private static final String TYPE = "gregtech.api.metatileentity.implementations.MTEHatchInputBus";
    private final Map<String, Object> recipes;
    GregTechMetaInputBusBinding() {
        try {
            Map<?, ?> registered = (Map<?, ?>) Class.forName("gregtech.api.recipe.RecipeMap").getField("ALL_RECIPE_MAPS").get(null);
            Map<String, Object> values = new HashMap<>();
            for (Map.Entry<?, ?> entry : registered.entrySet()) values.put((String) entry.getKey(), entry.getValue());
            recipes = Collections.unmodifiableMap(values);
        } catch (ReflectiveOperationException error) { throw new IllegalStateException("读取GT命名配方表失败", error); }
    }
    public boolean probe(Object prototype) { return ForgeGregTechMachines.inherits(prototype.getClass(), TYPE); }
    public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound source, NBTTagCompound physical, int slots) throws IOException {
        for (String key : new String[] {"disableSort", "disableFilter", "disableLimited"})
            if (!source.hasKey(key, 1) || source.getByte(key) < 0 || source.getByte(key) > 1) throw new ForgeBlockContent.HostEncodingGap("GT输入总线缺少明确模式：" + key);
        String recipe = source.hasKey("recipeMap", 8) ? source.getString("recipeMap") : "";
        if (!recipe.isEmpty()) {
            try {
                Object resolved = Class.forName("gregtech.api.recipe.RecipeMap").getMethod("getFromOldIdentifier", String.class).invoke(null, recipe);
                String name = resolved == null ? null : (String) resolved.getClass().getField("unlocalizedName").get(resolved);
                if (name == null || recipes.get(name) != resolved) throw new ForgeBlockContent.HostEncodingGap("GT输入总线配方上下文未在命名注册表声明：" + recipe);
                recipe = name;
            } catch (ReflectiveOperationException error) { throw new IOException("解释GT配方表失败", ForgeGregTechMachines.cause(error)); }
        }
        return SemanticValue.properties(
            SemanticValue.property("sorting_enabled", SemanticValue.bool(!source.getBoolean("disableSort"))),
            SemanticValue.property("filter_enabled", SemanticValue.bool(!source.getBoolean("disableFilter"))),
            SemanticValue.property("stack_limit_enabled", SemanticValue.bool(!source.getBoolean("disableLimited"))),
            SemanticValue.property("recipe_map", SemanticValue.text(recipe)),
            SemanticValue.property("hatch_appearance", GregTechHatchAppearance.inputBusValue(definition.profiles.hatchContext().capture(source))));
    }
    public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        if (meta != null && !probe(meta)) throw new ForgeBlockContent.HostEncodingGap("GT现场没有输入总线能力");
        definition.profiles.hatchContext().preflight(SemanticFields.get(values, "hatch_appearance"), meta);
        String recipe = SemanticFields.text(values, "recipe_map");
        if (!recipe.isEmpty() && !recipes.containsKey(recipe)) throw new ForgeBlockContent.HostEncodingGap("GT输入总线配方上下文未注册：" + recipe);
    }
    public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        preflight(definition, values, meta);
        SemanticValue compressed=GregTechCompressedInputBinding.inputPrototype(definition.prototype())?definition.compressedInput.read(meta):null;
        try {
            for (String[] field : new String[][] {{"sorting_enabled", "disableSort"}, {"filter_enabled", "disableFilter"}, {"stack_limit_enabled", "disableLimited"}})
                meta.getClass().getField(field[1]).setBoolean(meta, !SemanticFields.flag(values, field[0]));
            meta.getClass().getField("mRecipeMap").set(meta, recipes.get(SemanticFields.text(values, "recipe_map")));
            definition.profiles.hatchContext().apply(SemanticFields.get(values, "hatch_appearance"), meta);
            if(compressed!=null&&!compressed.equals(definition.compressedInput.read(meta)))throw new IOException("压缩总线父五字段配置改变LONG库存");
        } catch (ReflectiveOperationException error) { throw new IOException("GT输入总线配置失败", ForgeGregTechMachines.cause(error)); }
    }
    static boolean targetItemAllowed(GregTechMetaBindings.Snapshot profiles,SemanticValue state,net.minecraft.item.ItemStack item)throws IOException {
        GregTechMetaBindings.Binding binding=profiles.binding(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles.INPUT_BUS);
        if(!(binding instanceof GregTechMetaInputBusBinding))throw new ForgeBlockContent.HostEncodingGap("压缩总线缺固定目标InputBus过滤binding");
        SemanticValue cfg=club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles.values(state,club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles.INPUT_BUS);
        if(cfg==null)throw new ForgeBlockContent.HostEncodingGap("压缩总线目标缺InputBus配置");String recipe=SemanticFields.text(cfg,"recipe_map");
        if(!SemanticFields.flag(cfg,"filter_enabled")||recipe.isEmpty())return true;
        Object map=((GregTechMetaInputBusBinding)binding).recipes.get(recipe);if(map==null)throw new ForgeBlockContent.HostEncodingGap("目标recipe不在固定快照");
        try{return Boolean.TRUE.equals(map.getClass().getMethod("containsInput",net.minecraft.item.ItemStack.class).invoke(map,item));}
        catch(ReflectiveOperationException failure){throw new IOException("目标InputBus物品过滤检查失败",ForgeGregTechMachines.cause(failure));}
    }
    public void write(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException {
        preflight(definition, values, null);
        tag.setBoolean("disableSort", !SemanticFields.flag(values, "sorting_enabled"));
        tag.setBoolean("disableFilter", !SemanticFields.flag(values, "filter_enabled"));
        tag.setBoolean("disableLimited", !SemanticFields.flag(values, "stack_limit_enabled"));
        String recipe = SemanticFields.text(values, "recipe_map");
        if (!recipe.isEmpty()) tag.setString("recipeMap", recipe);
        tag.setBoolean("migrationCircuitSlot", true);
        definition.profiles.hatchContext().write(SemanticFields.get(values, "hatch_appearance"), tag);
    }
}
