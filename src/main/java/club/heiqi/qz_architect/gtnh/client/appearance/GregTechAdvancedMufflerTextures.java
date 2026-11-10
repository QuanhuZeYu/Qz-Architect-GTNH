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
import club.heiqi.qz_architect.gtnh.forge.content.GregTechAdvancedMufflerBinding;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 高级消声器保留共同背景与原前口排气层；真实滤芯、污染及粒子归原机运行。 */
@SideOnly(Side.CLIENT)
final class GregTechAdvancedMufflerTextures {
    private static final GregTechResourceModels<Model> MODELS = new GregTechResourceModels<>(GregTechAdvancedMufflerTextures::gap);
    private static final GregTechCubeAbi ABI = new GregTechCubeAbi(GregTechAdvancedMufflerTextures::gap);
    private static final String ROOT = "gregtech.api.metatileentity.", HATCH = ROOT + "implementations.MTEHatch";
    private GregTechAdvancedMufflerTextures() {}

    static boolean matches(ForgeGregTechMachines.Definition definition) {
        return GregTechAdvancedMufflerBinding.matchesAppearance(definition);
    }
    static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition,
        SemanticValue state, int color, int facing, ForgeBlockContent source) {
        Model model = MODELS.get(definition, revision -> model(definition, revision));
        return GregTechHatchTextures.preparePort(definition, state, model.tier, color, facing, model.icon, source, model.revision, "高级消声器");
    }
    private static Model model(ForgeGregTechMachines.Definition definition, long revision) {
        if (!matches(definition)) throw gap("缺少所属固定 Binding");
        final int tier; final IIconContainer icon;
        try {
            tier = GregTechAdvancedMufflerBinding.requireAppearance(definition);
            Class<?> type = definition.prototype().getClass();
            if (type != Class.forName(type.getName(), false, Textures.BlockIcons.class.getClassLoader())) throw gap("精确 classSpace 不符");
            ABI.parents(type, HATCH + "Muffler", HATCH, ROOT + "implementations.MTEBasicTank",
                ROOT + "implementations.MTETieredMachineBlock", ROOT + "MetaTileEntity", ROOT + "CommonMetaTileEntity");
            GregTechHatchTextures.requirePortAbi(type, type.getName(), false);
            GregTechHatchTextures.requireEmptyTextures(definition.prototype());
            String ownerName = "gtPlusPlus.xmod.gregtech.common.blocks.textures.TexturesGtBlock";
            Class<?> owner = Class.forName(ownerName, false, type.getClassLoader()), iconType = Class.forName(ownerName + "$CustomIcon", false, type.getClassLoader());
            if (!IIconContainer.class.isAssignableFrom(iconType)) throw gap("原 CustomIcon 接口变化");
            Field field = owner.getDeclaredField("Overlay_Hatch_Muffler_Adv"); int flags = field.getModifiers();
            if (field.getType() != iconType || !Modifier.isPublic(flags) || !Modifier.isStatic(flags) || !Modifier.isFinal(flags)) throw gap("原排气图标不属公开 static final 资料");
            icon = (IIconContainer) field.get(null);
            if (icon == null || icon.getClass() != iconType) throw gap("原排气图标缺席或 exact 类型变化");
        } catch (ReflectiveOperationException | IOException | SecurityException | LinkageError unavailable) {
            GregTechAbi.expectedFailure(unavailable); throw new VanillaBlockAppearance.Unavailable("高级消声器外观 ABI 不可用", unavailable);
        }
        return new Model(tier, icon, revision);
    }
    private static final class Model {
        final int tier; final IIconContainer icon; final long revision;
        Model(int tier, IIconContainer icon, long revision) { this.tier = tier; this.icon = icon; this.revision = revision; }
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason) { return new VanillaBlockAppearance.Unavailable("高级消声器外观：" + reason); }
}
