package club.heiqi.qz_architect.gtnh.client.appearance;

import java.io.IOException;
import java.util.List;
import java.util.function.IntFunction;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.IIconContainer;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHatchProfiles;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechHatchBindings;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 普通消声器两态口层相同，只按正式 front 显示原标记；污染与粒子归原机。 */
@SideOnly(Side.CLIENT)
public final class GregTechMufflerTextures {
    private static final GregTechCubeAbi ABI = new GregTechCubeAbi(GregTechMufflerTextures::gap);
    private static final GregTechResourceModels<Model> MODELS = new GregTechResourceModels<>(GregTechMufflerTextures::gap);
    private GregTechMufflerTextures() {}
    public static boolean matches(ForgeGregTechMachines.Definition definition) { return definition != null && !definition.pipe && GregTechHatchBindings.mufflerPrototype(definition.prototype()); }
    public static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition, SemanticValue state, int color, int facing, ForgeBlockContent source) {
        if (!matches(definition)) throw gap("不属于普通消声器族");
        Model fixed = MODELS.get(definition, revision -> model(definition, revision));
        return GregTechHatchTextures.preparePort(definition, state, fixed.tier, color, facing, fixed.front, source, fixed.revision, "普通消声器");
    }
    private static Model model(ForgeGregTechMachines.Definition definition, long revision) {
        try {
            int tier = GregTechHatchBindings.requireAppearance(definition, GregTechHatchProfiles.APPEARANCE_ID); Class<?> type = definition.prototype().getClass();
            String root = "gregtech.api.metatileentity.", hatch = root + "implementations.MTEHatch";
            ABI.parents(type, hatch, root + "implementations.MTEBasicTank", root + "implementations.MTETieredMachineBlock", root + "MetaTileEntity", root + "CommonMetaTileEntity");
            GregTechHatchTextures.requirePortAbi(type, type.getName(), false);
            if (Textures.BlockIcons.OVERLAY_MUFFLER == null) throw gap("原静态消声器标记未注册");
            return new Model(tier, Textures.BlockIcons.OVERLAY_MUFFLER, revision);
        } catch (ReflectiveOperationException | IOException failure) { throw new VanillaBlockAppearance.Unavailable("普通消声器固定材质不可用", GregTechAbi.expectedFailure(failure)); }
    }
    private static final class Model {
        final int tier; final IIconContainer front; final long revision;
        Model(int tier, IIconContainer front, long revision) { this.tier = tier; this.front = front; this.revision = revision; }
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason) { return new VanillaBlockAppearance.Unavailable("普通消声器外观：" + reason); }
}
