package club.heiqi.qz_architect.gtnh.client.appearance;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.IntFunction;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.IIconContainer;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechGtppBusProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHatchAppearance;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechGtppBusBinding;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechHatchContext;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 复用实际Hatch世界面选择；Steam输出未被该选择读取的mTextures矩阵不投射到预览。 */
public final class GregTechGtppBusTextures {
    private static final String HATCH = "gregtech.api.metatileentity.implementations.MTEHatch", TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock";
    private GregTechGtppBusTextures() {}
    public static boolean matches(ForgeGregTechMachines.Definition definition) { return definition != null && !definition.pipe && GregTechGtppBusProfile.tier(definition.id) >= 0 && GregTechGtppBusBinding.supported(definition.prototype()) && definition.prototype().getClass().getName().equals(GregTechGtppBusBinding.type(definition.id)); }
    public static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition, SemanticValue state, int color, int facing, ForgeBlockContent source) {
        final long revision = GregTechMachineResources.revision();
        if (!matches(definition) || color < -1 || color > 15 || facing < 0 || facing > 5 || !definition.profiles.has(GregTechGtppBusProfile.ID)
            || !GregTechGtppBusProfile.values(definition.id).equals(GregTechMetaProfiles.values(state, GregTechGtppBusProfile.ID))) throw gap("精确成品/固有布局/染色或前向不符");
        final boolean input = GregTechGtppBusProfile.input(definition.id); final int tier = GregTechGtppBusProfile.tier(definition.id);
        Object prototype = definition.prototype(); Class<?> type = prototype.getClass();
        try {
            Field tierField = type.getField("mTier");
            Method inactive = type.getMethod("getTexturesInactive", gregtech.api.interfaces.ITexture.class);
            Method texture = type.getMethod("getTexture", gregtech.api.interfaces.tileentity.IGregTechTileEntity.class, net.minecraftforge.common.util.ForgeDirection.class, net.minecraftforge.common.util.ForgeDirection.class, int.class, boolean.class, boolean.class);
            if (!TIERED.equals(tierField.getDeclaringClass().getName()) || tierField.getType() != byte.class || tierField.getByte(prototype) != tier || !HATCH.equals(texture.getDeclaringClass().getName())
                || !(input ? "gregtech.api.metatileentity.implementations.MTEHatchInputBus" : "gregtech.api.metatileentity.implementations.MTEHatchOutputBus").equals(inactive.getDeclaringClass().getName())
                || !GregTechGtppBusProfile.machine(definition.id).equals(type.getMethod("getMetaName").invoke(prototype))) throw gap("原生Hatch静止图层声明变化");
        } catch (java.lang.reflect.InvocationTargetException failure) {
            throw new IllegalStateException("GregTechGtppBusTextures原生材质事实执行失败：id=" + definition.id + "，type=" + type.getName(), failure.getCause());
        } catch (ReflectiveOperationException unavailable) { throw gap("静止材质ABI不可用：" + unavailable.getClass().getSimpleName()); }
        final GregTechHatchContext contexts = definition.profiles.hatchContext(); final SemanticValue appearance = GregTechHatchAppearance.observed(state); final int texture;
        try { texture = contexts.textureId(appearance); } catch (IOException unavailable) { throw gap(unavailable.getMessage()); }
        final boolean indicators = GregTechMachineResources.hatchIndicators();
        final IIconContainer pipe = input ? Textures.BlockIcons.OVERLAY_PIPE_IN : Textures.BlockIcons.OVERLAY_PIPE_OUT;
        final IIconContainer sign = input ? Textures.BlockIcons.ITEM_IN_SIGN : Textures.BlockIcons.ITEM_OUT_SIGN;
        IIconContainer[] colors = Textures.BlockIcons.OVERLAY_PIPE_COLORS;
        final IIconContainer marker = input && colors != null && colors.length == 17 ? colors[color + 1] : null;
        if (pipe == null || indicators && sign == null || input && marker == null) throw gap("原静止图标未注册");
        return GregTechResourceModels.faces(revision, GregTechGtppBusTextures::gap, side -> {
            if (side < 0 || side > 5) throw new IllegalArgumentException("GT++总线材质面超出六侧");
            Object background = GregTechHatchTextures.background(contexts, appearance, texture, tier, color, source);
            List<GregTechMachineTextures.Layer> layers = new ArrayList<>(GregTechMachineTextures.layers(new Object[] {background}, side));
            if (layers.isEmpty()) throw gap("机壳背景不可见");
            if (side == facing) {
                layers.addAll(GregTechMachineTextures.iconLayers(pipe, side, 0xFFFFFF, false));
                if (input) layers.addAll(GregTechMachineTextures.iconLayers(marker, side, 0xFFFFFF, false));
                if (indicators) layers.addAll(GregTechMachineTextures.iconLayers(sign, side, 0xFFFFFF, false));
            }
            return Collections.unmodifiableList(layers);
        });
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason) { return new VanillaBlockAppearance.Unavailable("GT++总线外观：" + reason); }
}
