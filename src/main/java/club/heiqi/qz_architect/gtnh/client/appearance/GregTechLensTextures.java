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
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechLensProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechLensBinding;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 两款透镜仓消费同源身份；Housing 保留输入口，Indicator 使用原正常放置 ON 的 sensor/glow 层。 */
@SideOnly(Side.CLIENT)
final class GregTechLensTextures {
    private static final GregTechResourceModels<Model> MODELS = new GregTechResourceModels<>(GregTechLensTextures::gap);
    private static final GregTechCubeAbi ABI = new GregTechCubeAbi(GregTechLensTextures::gap);
    private static final String ROOT = "gregtech.api.metatileentity.", HATCH = ROOT + "implementations.MTEHatch";
    private GregTechLensTextures() {}

    static boolean matches(ForgeGregTechMachines.Definition definition) {
        return GregTechLensBinding.matchesAppearance(definition);
    }

    static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition,
        SemanticValue state, int color, int facing, ForgeBlockContent source) {
        String problem = GregTechLensProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechLensProfile.ID));
        if (!problem.isEmpty()) throw gap(problem);
        Model model = MODELS.get(definition, revision -> model(definition, revision));
        if (model.housing && GregTechMetaProfiles.values(state, GregTechMetaProfiles.INPUT_BUS) == null) throw gap("缺少父 InputBus 正式配置");
        GregTechHatchTextures.appearance(definition, state, model.tier, color, facing, "透镜仓");
        if (model.housing) {
            boolean indicators = GregTechMachineResources.hatchIndicators();
            if (model.colors[color + 1] == null || indicators && model.indicator == null) throw gap("原输入口染色或指示图标缺席");
            IIconContainer[] fronts = indicators ? new IIconContainer[] {model.port, model.colors[color + 1], model.indicator}
                : new IIconContainer[] {model.port, model.colors[color + 1]};
            return GregTechHatchTextures.preparePort(definition, state, model.tier, color, facing, fronts, source, model.revision, "透镜仓");
        }
        IntFunction<List<GregTechMachineTextures.Layer>> port = GregTechHatchTextures.preparePort(definition, state,
            model.tier, color, facing, model.port, source, model.revision, "透镜仓");
        return GregTechResourceModels.faces(model.revision, GregTechLensTextures::gap, side -> {
            List<GregTechMachineTextures.Layer> layers = new ArrayList<>(port.apply(side));
            if (side == facing) layers.addAll(GregTechMachineTextures.iconLayers(model.glow, side, 0xFFFFFF, true));
            return Collections.unmodifiableList(layers);
        });
    }

    private static Model model(ForgeGregTechMachines.Definition definition, long revision) {
        if (!matches(definition)) throw gap("缺少所属固定 Binding");
        final GregTechLensBinding.AppearanceFacts facts; final IIconContainer port, glow;
        try {
            facts = GregTechLensBinding.requireAppearance(definition);
            Class<?> type = definition.prototype().getClass();
            if (type != Class.forName(type.getName(), false, Textures.BlockIcons.class.getClassLoader())) throw gap("精确 classSpace 不符");
            if (facts.housing) ABI.parents(type, HATCH + "InputBus", HATCH, ROOT + "implementations.MTEBasicTank",
                ROOT + "implementations.MTETieredMachineBlock", ROOT + "MetaTileEntity", ROOT + "CommonMetaTileEntity");
            else ABI.parents(type, HATCH, ROOT + "implementations.MTEBasicTank", ROOT + "implementations.MTETieredMachineBlock",
                ROOT + "MetaTileEntity", ROOT + "CommonMetaTileEntity");
            GregTechHatchTextures.requirePortAbi(type, facts.housing ? HATCH + "InputBus" : type.getName(), false);
            GregTechHatchTextures.requireEmptyTextures(definition.prototype());
            port = facts.housing ? Textures.BlockIcons.OVERLAY_PIPE_IN : icon(type, "textureFont");
            glow = facts.housing ? null : icon(type, "textureFont_Glow");
            if (!facts.housing && (port != Textures.BlockIcons.OVERLAY_HATCH_PH_SENSOR || glow != Textures.BlockIcons.OVERLAY_HATCH_PH_SENSOR_GLOW))
                throw gap("Indicator 原 sensor/glow 图标变化");
        } catch (ReflectiveOperationException | IOException | SecurityException | LinkageError unavailable) {
            GregTechAbi.expectedFailure(unavailable); throw new VanillaBlockAppearance.Unavailable("透镜仓外观 ABI 不可用", unavailable);
        }
        IIconContainer[] colors = facts.housing ? Textures.BlockIcons.OVERLAY_PIPE_COLORS : null;
        IIconContainer indicator = facts.housing ? Textures.BlockIcons.ITEM_IN_SIGN : null;
        if (port == null || !facts.housing && glow == null) throw gap("原前口图标缺席");
        if (facts.housing) {
            if (colors == null || colors.length != 17) throw gap("原输入口染色表缺席");
        }
        return new Model(facts.tier, facts.housing, port, glow, colors == null ? null : colors.clone(), indicator, revision);
    }
    private static IIconContainer icon(Class<?> type, String name) throws ReflectiveOperationException {
        Field field = type.getDeclaredField(name); int flags = field.getModifiers();
        if (field.getType() != IIconContainer.class || !Modifier.isStatic(flags) || !Modifier.isFinal(flags)) throw gap("原前口图标不是自身 static final 资料：" + name);
        field.setAccessible(true); return (IIconContainer) field.get(null);
    }
    private static final class Model {
        final int tier; final boolean housing; final IIconContainer port, glow, indicator; final IIconContainer[] colors; final long revision;
        Model(int tier, boolean housing, IIconContainer port, IIconContainer glow, IIconContainer[] colors, IIconContainer indicator, long revision) {
            this.tier = tier; this.housing = housing; this.port = port; this.glow = glow; this.colors = colors; this.indicator = indicator; this.revision = revision;
        }
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason) { return new VanillaBlockAppearance.Unavailable("透镜仓外观：" + reason); }
}
