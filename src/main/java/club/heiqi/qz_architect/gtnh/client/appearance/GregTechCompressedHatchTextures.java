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
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechCompressedInputBinding;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCompressedInputProfile;

/** 压缩总线保留普通输入/输出口资料，AE槽与模板不进入视觉选择。 */
@SideOnly(Side.CLIENT)
public final class GregTechCompressedHatchTextures {
    private static final GregTechCubeAbi ABI = new GregTechCubeAbi(GregTechCompressedHatchTextures::gap);
    private static final GregTechResourceModels<Model> MODELS = new GregTechResourceModels<>(GregTechCompressedHatchTextures::gap);
    private GregTechCompressedHatchTextures() {}
    public static boolean matches(ForgeGregTechMachines.Definition definition) { return definition != null && !definition.pipe && GregTechCompressedInputBinding.supported(definition.prototype()); }
    public static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition, SemanticValue state, int color, int facing, ForgeBlockContent source) {
        if (!matches(definition)) throw gap("不属于压缩总线族");
        String invalid = GregTechCompressedInputProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechCompressedInputProfile.ID));
        if (!definition.profiles.has(GregTechCompressedInputProfile.ID) || !invalid.isEmpty()) throw gap(invalid.isEmpty() ? "缺少固定正式配置" : invalid);
        Model fixed = MODELS.get(definition, revision -> model(definition, revision));
        IIconContainer[] icons = fixed.input ? GregTechStandardHatchTextures.inputIcons(color, GregTechStandardHatchTextures.indicators(), Textures.BlockIcons.ITEM_IN_SIGN)
            : GregTechStandardHatchTextures.outputIcons(GregTechStandardHatchTextures.indicators(), Textures.BlockIcons.ITEM_OUT_SIGN);
        return GregTechHatchTextures.preparePort(definition, state, fixed.tier, color, facing, icons, source, fixed.revision, "压缩总线");
    }
    private static Model model(ForgeGregTechMachines.Definition definition, long revision) {
        try {
            int tier = GregTechCompressedInputBinding.requireAppearance(definition); Class<?> type = definition.prototype().getClass();
            boolean input = GregTechCompressedInputBinding.TYPE.equals(type.getName());
            String root = "gregtech.api.metatileentity.", hatch = root + "implementations.MTEHatch", owner = hatch + (input ? "InputBus" : "OutputBus");
            ABI.parents(type, owner, hatch, root + "implementations.MTEBasicTank", root + "implementations.MTETieredMachineBlock", root + "MetaTileEntity", root + "CommonMetaTileEntity");
            GregTechHatchTextures.requirePortAbi(type, owner, false); return new Model(tier, input, revision);
        } catch (ReflectiveOperationException | IOException failure) { throw new VanillaBlockAppearance.Unavailable("压缩总线固定材质不可用", GregTechAbi.expectedFailure(failure)); }
    }
    private static final class Model {
        final int tier; final boolean input; final long revision;
        Model(int tier, boolean input, long revision) { this.tier = tier; this.input = input; this.revision = revision; }
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason) { return new VanillaBlockAppearance.Unavailable("压缩总线外观：" + reason); }
}
