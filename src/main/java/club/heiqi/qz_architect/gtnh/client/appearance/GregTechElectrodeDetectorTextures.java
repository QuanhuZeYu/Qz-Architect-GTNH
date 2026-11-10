package club.heiqi.qz_architect.gtnh.client.appearance;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.IntFunction;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.IIconContainer;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechElectrodeDetectorBinding;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechSensorBindingBase.Source;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 电极检测舱前口按共同active观察叠加发光层，背景与普通图标沿共同Hatch路径。 */
@SideOnly(Side.CLIENT)
public final class GregTechElectrodeDetectorTextures {
    private static final String ROOT = "gregtech.api.metatileentity.";
    private static final GregTechCubeAbi CUBE = new GregTechCubeAbi(GregTechElectrodeDetectorTextures::gap);
    private static final GregTechResourceModels<Model> MODELS = new GregTechResourceModels<>(GregTechElectrodeDetectorTextures::gap);
    private GregTechElectrodeDetectorTextures() {}

    public static boolean matches(ForgeGregTechMachines.Definition definition) {
        return GregTechElectrodeDetectorBinding.appearanceMatches(definition);
    }
    public static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition,
        SemanticValue state, int color, int facing, ForgeBlockContent source) {
        final Source fixed;
        try {
            fixed = GregTechElectrodeDetectorBinding.requireAppearance(definition);
            GregTechHatchTextures.requireEmptyTextures(definition.prototype());
        } catch (ReflectiveOperationException | IOException | LinkageError failure) {
            throw unavailable("固定来源或空材质集不可用", failure);
        }
        Model model = MODELS.get(definition, revision -> new Model(fixed, revision));
        IntFunction<List<GregTechMachineTextures.Layer>> normal = GregTechHatchTextures.preparePort(definition, state,
            fixed.tierValue, color, facing, model.front, source, model.revision, "电极检测舱");
        // 激活只属于来源观察；正式配置不回放mActive，也不借红石输出mIsOn决定外观。
        SemanticValue observed = SemanticFields.get(SemanticFields.get(state, "properties"), "mActive");
        if (observed != null && observed.type != SemanticValue.Type.BYTE) throw gap("来源激活观察须为BYTE");
        boolean active = observed != null && observed.bits() != 0;
        return GregTechResourceModels.faces(model.revision, GregTechElectrodeDetectorTextures::gap, side -> {
            List<GregTechMachineTextures.Layer> layers = new ArrayList<>(normal.apply(side));
            if (active && side == facing) layers.addAll(GregTechMachineTextures.iconLayers(model.glow, side, 0xFFFFFF, true));
            return Collections.unmodifiableList(layers);
        });
    }
    /** 缓存值只持有资源和代次，不反向持有Definition快照。 */
    private static final class Model {
        final IIconContainer front, glow;
        final long revision;
        Model(Source source, long revision) {
            this.revision = revision;
            try {
                Class<?> type = source.type;
                if (type != Class.forName(GregTechElectrodeDetectorBinding.TYPE, false, Textures.BlockIcons.class.getClassLoader()))
                    throw gap("原型classSpace不符");
                CUBE.parents(type, ROOT + "implementations.MTEHatch", ROOT + "implementations.MTEBasicTank",
                    ROOT + "implementations.MTETieredMachineBlock", ROOT + "MetaTileEntity", ROOT + "CommonMetaTileEntity");
                GregTechHatchTextures.requirePortAbi(type, GregTechElectrodeDetectorBinding.TYPE, false);
                front = icon(type, "textureFont", Textures.BlockIcons.OVERLAY_HATCH_HEAT_SENSOR);
                glow = icon(type, "textureFont_Glow", Textures.BlockIcons.OVERLAY_HATCH_HEAT_SENSOR_GLOW);
            } catch (ReflectiveOperationException | LinkageError failure) {
                throw unavailable("固定外观ABI不可用", failure);
            }
        }
    }
    private static IIconContainer icon(Class<?> type, String name, IIconContainer expected) throws ReflectiveOperationException {
        Field field = type.getDeclaredField(name);
        if (field.getType() != IIconContainer.class || !Modifier.isPrivate(field.getModifiers())
            || !Modifier.isStatic(field.getModifiers()) || !Modifier.isFinal(field.getModifiers()))
            throw gap("前口图标不属原型自身private static final资料");
        field.setAccessible(true);
        IIconContainer value = (IIconContainer) field.get(null);
        if (value == null || value != expected) throw gap("前口图标不符已核原资源");
        return value;
    }
    private static VanillaBlockAppearance.Unavailable unavailable(String context, Throwable failure) {
        GregTechAbi.expectedFailure(failure);
        return new VanillaBlockAppearance.Unavailable("电极检测舱" + context, failure);
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason) {
        return new VanillaBlockAppearance.Unavailable("电极检测舱" + reason);
    }
}
