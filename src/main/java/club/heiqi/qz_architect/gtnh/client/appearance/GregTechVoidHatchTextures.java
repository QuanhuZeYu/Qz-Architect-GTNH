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
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechVoidBinding;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechVoidProfile;

/** 两类虚空仓只在正式前口叠同一静态类型标记；过滤与销毁活动不参与图层。 */
@SideOnly(Side.CLIENT)
public final class GregTechVoidHatchTextures {
    private static final GregTechResourceModels<Model> MODELS = new GregTechResourceModels<>(GregTechVoidHatchTextures::gap);
    private GregTechVoidHatchTextures() {}
    public static boolean matches(ForgeGregTechMachines.Definition definition) { return definition != null && !definition.pipe && GregTechVoidBinding.supported(definition.prototype()); }
    public static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition, SemanticValue state, int color, int facing, ForgeBlockContent source) {
        if (!matches(definition)) throw gap("不属于虚空仓族");
        Model fixed = MODELS.get(definition, revision -> model(definition, revision));
        GregTechStandardHatchTextures.requireProfile(definition, state, GregTechVoidProfile.ID);
        return GregTechHatchTextures.preparePort(definition, state, fixed.tier, color, facing, fixed.front, source, fixed.revision, "虚空仓");
    }
    private static Model model(ForgeGregTechMachines.Definition definition, long revision) {
        try {
            int tier = GregTechVoidBinding.requireAppearance(definition); Class<?> type = definition.prototype().getClass();
            GregTechHatchTextures.requirePortAbi(type, type.getName(), false);
            boolean item = GregTechVoidBinding.ITEM.equals(type.getName());
            IIconContainer front = item ? Textures.BlockIcons.ITEM_VOID_SIGN : Textures.BlockIcons.FLUID_VOID_SIGN;
            if (front == null) throw gap("原静态虚空标记未注册");
            return new Model(tier, front, revision);
        } catch (ReflectiveOperationException | IOException failure) { throw new VanillaBlockAppearance.Unavailable("虚空仓固定材质不可用", GregTechAbi.expectedFailure(failure)); }
    }
    private static final class Model {
        final int tier; final IIconContainer front; final long revision;
        Model(int tier, IIconContainer front, long revision) { this.tier = tier; this.front = front; this.revision = revision; }
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason) { return new VanillaBlockAppearance.Unavailable("虚空仓外观：" + reason); }
}
