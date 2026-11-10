package club.heiqi.qz_architect.gtnh.client.appearance;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.List;
import java.util.function.IntFunction;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.IIconContainer;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechSensorBindingBase.Source;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechHeatSensorBinding;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechPHSensorBinding;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechToxicSensorBinding;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechNeutronSensorBinding;

/** 四个传感器按本次profile Binding独立贡献策略；只解释两态共有的静态前口。 */
@SideOnly(Side.CLIENT)
final class GregTechSensorHatchTextures {
    private static final String ROOT = "gregtech.api.metatileentity.";
    private static final GregTechCubeAbi CUBE = new GregTechCubeAbi(GregTechSensorHatchTextures::gap);
    private GregTechSensorHatchTextures() {}

    static final class Heat {
        private static final GregTechResourceModels<Model> MODELS = new GregTechResourceModels<>(GregTechSensorHatchTextures::gap);
        static boolean matches(ForgeGregTechMachines.Definition definition) {
            return GregTechHeatSensorBinding.appearanceMatches(definition);
        }
        static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition,
            SemanticValue state, int color, int facing, ForgeBlockContent source) {
            return GregTechSensorHatchTextures.prepare(definition, state, color, facing, source, MODELS,
                GregTechHeatSensorBinding::requireAppearance, "TEXTURE_FRONT");
        }
    }

    static final class PH {
        private static final GregTechResourceModels<Model> MODELS = new GregTechResourceModels<>(GregTechSensorHatchTextures::gap);
        static boolean matches(ForgeGregTechMachines.Definition definition) {
            return GregTechPHSensorBinding.appearanceMatches(definition);
        }
        static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition,
            SemanticValue state, int color, int facing, ForgeBlockContent source) {
            return GregTechSensorHatchTextures.prepare(definition, state, color, facing, source, MODELS,
                GregTechPHSensorBinding::requireAppearance, "textureFont");
        }
    }

    static final class Toxic {
        private static final GregTechResourceModels<Model> MODELS = new GregTechResourceModels<>(GregTechSensorHatchTextures::gap);
        static boolean matches(ForgeGregTechMachines.Definition definition) {
            return GregTechToxicSensorBinding.appearanceMatches(definition);
        }
        static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition,
            SemanticValue state, int color, int facing, ForgeBlockContent source) {
            return GregTechSensorHatchTextures.prepare(definition, state, color, facing, source, MODELS,
                GregTechToxicSensorBinding::requireAppearance, "textureFont");
        }
    }

    static final class Neutron {
        private static final GregTechResourceModels<Model> MODELS = new GregTechResourceModels<>(GregTechSensorHatchTextures::gap);
        static boolean matches(ForgeGregTechMachines.Definition definition) {
            return GregTechNeutronSensorBinding.appearanceMatches(definition);
        }
        static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition,
            SemanticValue state, int color, int facing, ForgeBlockContent source) {
            return GregTechSensorHatchTextures.prepare(definition, state, color, facing, source, MODELS,
                GregTechNeutronSensorBinding::requireAppearance, "textureFont");
        }
    }

    private interface SourceLookup { Source require(ForgeGregTechMachines.Definition definition) throws IOException; }

    private static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition,
        SemanticValue state, int color, int facing, ForgeBlockContent source, GregTechResourceModels<Model> models,
        SourceLookup lookup, String iconField) {
        final Source fixed;
        try {
            fixed = lookup.require(definition);
            GregTechHatchTextures.requireEmptyTextures(definition.prototype());
        } catch (ReflectiveOperationException | IOException | LinkageError unavailable) {
            throw unavailable("固定来源或空材质集不可用", unavailable);
        }
        Model model = models.get(definition, revision -> new Model(fixed, iconField, revision));
        return GregTechHatchTextures.preparePort(definition, state, fixed.tierValue, color, facing, model.front, source,
            model.revision, "传感器");
    }

    /** 缓存值只留图标和资源代次，不反向持有Definition或其固定快照。 */
    private static final class Model {
        final IIconContainer front;
        final long revision;
        Model(Source source, String iconField, long revision) {
            this.revision = revision;
            try {
                Class<?> type = source.type;
                if (type != Class.forName(type.getName(), false, Textures.BlockIcons.class.getClassLoader()))
                    throw gap("原型classSpace不符");
                CUBE.parents(type, ROOT + "implementations.MTEHatch", ROOT + "implementations.MTEBasicTank",
                    ROOT + "implementations.MTETieredMachineBlock", ROOT + "MetaTileEntity", ROOT + "CommonMetaTileEntity");
                GregTechHatchTextures.requirePortAbi(type, type.getName(), false);
                Field field = type.getDeclaredField(iconField);
                if (field.getType() != IIconContainer.class || !Modifier.isStatic(field.getModifiers()) || !Modifier.isFinal(field.getModifiers()))
                    throw gap("前口图标不属原型自身static final资料");
                field.setAccessible(true); front = (IIconContainer) field.get(null);
                if (front == null) throw gap("前口图标尚未注册");
            } catch (ReflectiveOperationException | LinkageError unavailable) {
                throw unavailable("固定外观ABI不可用", unavailable);
            }
        }
    }
    private static VanillaBlockAppearance.Unavailable unavailable(String context, Throwable failure) {
        GregTechAbi.expectedFailure(failure);
        return new VanillaBlockAppearance.Unavailable("传感器" + context, failure);
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason) { return new VanillaBlockAppearance.Unavailable("传感器" + reason); }
}
