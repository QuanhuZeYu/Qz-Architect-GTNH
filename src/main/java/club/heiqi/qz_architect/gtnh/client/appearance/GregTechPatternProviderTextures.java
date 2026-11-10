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
import club.heiqi.qz_architect.gtnh.forge.content.GregTechPatternProviderBinding;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 样板供应仓只消费固定型号和静态口层，资料内容及运行活动归原机。 */
@SideOnly(Side.CLIENT)
final class GregTechPatternProviderTextures {
    private static final GregTechResourceModels<Model> MODELS = new GregTechResourceModels<>(GregTechPatternProviderTextures::gap);
    private static final GregTechCubeAbi ABI = new GregTechCubeAbi(GregTechPatternProviderTextures::gap);
    private static final String ROOT = "gregtech.api.metatileentity.", HATCH = ROOT + "implementations.MTEHatch";
    private GregTechPatternProviderTextures() {}

    static boolean matches(ForgeGregTechMachines.Definition definition) {
        return definition != null && !definition.pipe && GregTechPatternProviderBinding.supported(definition.prototype());
    }

    static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition,
        SemanticValue state, int color, int facing, ForgeBlockContent source) {
        Model model = MODELS.get(definition, revision -> model(definition, revision));
        return GregTechHatchTextures.preparePort(definition, state, model.tier, color, facing, model.icon, source, model.revision, "样板供应仓");
    }

    private static Model model(ForgeGregTechMachines.Definition definition, long revision) {
        if (!matches(definition)) throw gap("原型不属于所属族");
        final int tier; final IIconContainer icon;
        try {
            tier = GregTechPatternProviderBinding.requireAppearance(definition);
            Class<?> type = definition.prototype().getClass();
            if (type != Class.forName(type.getName(), false, Textures.BlockIcons.class.getClassLoader())) throw gap("精确 classSpace 不符");
            ABI.parents(type, HATCH + "InputBus", HATCH, ROOT + "implementations.MTEBasicTank",
                ROOT + "implementations.MTETieredMachineBlock", ROOT + "MetaTileEntity", ROOT + "CommonMetaTileEntity");
            GregTechHatchTextures.requirePortAbi(type, type.getName(), false);
            GregTechHatchTextures.requireEmptyTextures(definition.prototype());
            Field field = Textures.BlockIcons.class.getDeclaredField("OVERLAY_HATCH_PATTERN_PROVIDER");
            int flags = field.getModifiers();
            if (field.getType() != IIconContainer.class || !Modifier.isPublic(flags) || !Modifier.isStatic(flags) || !Modifier.isFinal(flags))
                throw gap("原图标不属 BlockIcons 公开 static final 资料");
            icon = (IIconContainer) field.get(null);
            if (icon == null) throw gap("原静态前口图标未注册");
        } catch (ReflectiveOperationException | IOException | SecurityException unavailable) { throw gap(unavailable.getMessage()); }
        return new Model(tier, icon, revision);
    }

    private static final class Model {
        final int tier; final IIconContainer icon; final long revision;
        Model(int tier, IIconContainer icon, long revision) { this.tier = tier; this.icon = icon; this.revision = revision; }
    }

    private static VanillaBlockAppearance.Unavailable gap(String reason) { return new VanillaBlockAppearance.Unavailable("样板供应仓外观：" + reason); }
}
