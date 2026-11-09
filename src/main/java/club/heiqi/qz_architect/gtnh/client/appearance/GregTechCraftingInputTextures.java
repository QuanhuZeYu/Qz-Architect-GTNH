package club.heiqi.qz_architect.gtnh.client.appearance;

import java.io.IOException;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.IntFunction;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.IIconContainer;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCraftingInputProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHatchAppearance;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechCraftingInputBinding;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechHatchContext;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 原Hatch前口三层：命名背景、本型号静止图标、颜色标记；两原生工作态相同，不取AE活动态。 */
public final class GregTechCraftingInputTextures {
    private GregTechCraftingInputTextures() {}
    public static boolean matches(ForgeGregTechMachines.Definition definition) {
        return definition != null && !definition.pipe && (definition.id == 2716 ? GregTechCraftingInputBinding.supported(definition.prototype(), true)
            : (definition.id == 2714 || definition.id == 2715) && GregTechCraftingInputBinding.supported(definition.prototype(), false));
    }
    public static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition, SemanticValue state, int color, int facing, ForgeBlockContent source) {
        final long revision = GregTechMachineResources.revision();
        if (!matches(definition) || color < -1 || color > 15 || facing < 0 || facing > 5)
            throw gap("ME合成输入静止外观不属于已核精确注册/染色/前向");
        Object prototype = definition.prototype(); int tier = GregTechCraftingInputProfile.tier(definition.id);
        String profile = definition.id == 2716 ? GregTechCraftingInputProfile.SLAVE_ID : GregTechCraftingInputProfile.MASTER_ID;
        if (!definition.profiles.has(profile)) throw gap("ME合成输入外观缺同一固定所属配置");
        try {
            Field tierField = prototype.getClass().getField("mTier"), textures = prototype.getClass().getField("mTextures");
            if (!tierField.getDeclaringClass().getName().equals("gregtech.api.metatileentity.implementations.MTETieredMachineBlock") || tierField.getType() != byte.class || tierField.getByte(prototype) != tier
                || !textures.getDeclaringClass().getName().equals("gregtech.api.metatileentity.implementations.MTETieredMachineBlock")) throw gap("ME合成输入原静止Hatch布局不符");
            Object value = textures.get(prototype); if (!(value instanceof Object[][][]) || ((Object[][][]) value).length != 0) throw gap("ME合成输入原Hatch纹理集不再为空");
        } catch (ReflectiveOperationException unavailable) { throw gap("ME合成输入静止材质ABI不可用：" + unavailable.getClass().getSimpleName()); }
        final SemanticValue appearance = GregTechHatchAppearance.observed(state); final GregTechHatchContext contexts = definition.profiles.hatchContext();
        final int texture; try { texture = contexts.textureId(appearance); } catch (IOException unavailable) { throw gap(unavailable.getMessage()); }
        IIconContainer[] colors = Textures.BlockIcons.OVERLAY_ME_CRAFTING_INPUT_COLORS;
        final IIconContainer marker = colors != null && colors.length == 17 ? colors[color + 1] : null;
        final IIconContainer overlay = definition.id == 2714 ? Textures.BlockIcons.OVERLAY_ME_CRAFTING_INPUT_BUFFER : definition.id == 2715 ? Textures.BlockIcons.OVERLAY_ME_CRAFTING_INPUT_BUS : Textures.BlockIcons.OVERLAY_ME_CRAFTING_INPUT_SLAVE;
        if (marker == null || overlay == null) throw gap("ME合成输入原静止图标未注册");
        return GregTechResourceModels.faces(revision, GregTechCraftingInputTextures::gap, side -> {
            Object background = GregTechHatchTextures.background(contexts, appearance, texture, tier, color, source);
            List<GregTechMachineTextures.Layer> layers = new ArrayList<>(GregTechMachineTextures.layers(new Object[] {background}, side));
            if (layers.isEmpty()) throw gap("ME合成输入机壳背景不可见");
            if (side == facing) { layers.addAll(GregTechMachineTextures.iconLayers(overlay, side, 0xFFFFFF, false)); layers.addAll(GregTechMachineTextures.iconLayers(marker, side, 0xFFFFFF, false)); }
            return Collections.unmodifiableList(layers);
        });
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason) { return new VanillaBlockAppearance.Unavailable("GT合成输入外观：" + reason); }
}
