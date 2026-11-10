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
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechPollutionDetectorBinding;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechSensorBindingBase.Source;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 实际getTexture使用Dimensional与正面Frequency；不消费另一路Screen_2的mTextures表。 */
@SideOnly(Side.CLIENT)
public final class GregTechPollutionDetectorTextures {
    private static final GregTechCubeAbi CUBE = new GregTechCubeAbi(GregTechPollutionDetectorTextures::gap);
    private static final GregTechResourceModels<Model> MODELS = new GregTechResourceModels<>(GregTechPollutionDetectorTextures::gap);
    private static final String ICONS = "gtPlusPlus.xmod.gregtech.common.blocks.textures.TexturesGtBlock";
    private GregTechPollutionDetectorTextures() {}
    public static boolean matches(ForgeGregTechMachines.Definition definition) { return GregTechPollutionDetectorBinding.appearanceMatches(definition); }
    public static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition,
        SemanticValue state, int color, int facing, ForgeBlockContent source) {
        if (facing < 0 || facing > 5) throw gap("缺少合法front");
        final Source fixed;
        try { fixed = GregTechPollutionDetectorBinding.requireAppearance(definition); }
        catch (IOException unavailable) { throw unavailable("固定外观来源不可用", unavailable); }
        Model model = MODELS.get(definition, revision -> new Model(fixed, revision));
        // 原getTexture忽略染色、活跃与红石输入；正式front决定Frequency所在世界面。
        return GregTechResourceModels.faces(model.revision, GregTechPollutionDetectorTextures::gap, side -> {
            List<GregTechMachineTextures.Layer> layers = new ArrayList<>(GregTechMachineTextures.iconLayers(model.casing, side, 0xFFFFFF, false));
            layers.addAll(GregTechMachineTextures.iconLayers(side == facing ? model.screen : Textures.GlobalIcons.VOID, side, 0xFFFFFF, false));
            return Collections.unmodifiableList(layers);
        });
    }
    private static final class Model {
        final IIconContainer casing, screen; final long revision;
        Model(Source source, long revision) {
            this.revision = revision;
            try {
                Class<?> type = source.type;
                if (type != Class.forName(GregTechPollutionDetectorBinding.TYPE, false, Textures.BlockIcons.class.getClassLoader()))
                    throw gap("原型classSpace变化");
                CUBE.parents(type, "gregtech.api.metatileentity.implementations.MTETieredMachineBlock",
                    "gregtech.api.metatileentity.MetaTileEntity", "gregtech.api.metatileentity.CommonMetaTileEntity");
                CUBE.geometry(type, false);
                CUBE.method(type, "getTexture", GregTechPollutionDetectorBinding.TYPE, ITexture[].class, IGregTechTileEntity.class,
                    ForgeDirection.class, ForgeDirection.class, int.class, boolean.class, boolean.class);
                Class<?> icons = Class.forName(ICONS, false, type.getClassLoader());
                Class<?> icon = Class.forName(ICONS + "$CustomIcon", false, type.getClassLoader());
                casing = icon(icons, icon, "Casing_Machine_Dimensional");
                screen = icon(icons, icon, "Casing_Machine_Screen_Frequency");
            } catch (ReflectiveOperationException | LinkageError failure) { throw unavailable("固定外观ABI不可用", failure); }
        }
    }
    private static IIconContainer icon(Class<?> owner, Class<?> type, String name) throws ReflectiveOperationException {
        Field field = owner.getField(name); int flags = field.getModifiers();
        if (field.getDeclaringClass() != owner || field.getType() != type || !Modifier.isPublic(flags)
            || !Modifier.isStatic(flags) || !Modifier.isFinal(flags)) throw gap("图标资料声明变化：" + name);
        Object value = field.get(null);
        if (!(value instanceof IIconContainer) || value.getClass() != type) throw gap("图标资料未就绪：" + name);
        return (IIconContainer) value;
    }
    private static VanillaBlockAppearance.Unavailable unavailable(String reason, Throwable failure) {
        GregTechAbi.expectedFailure(failure); return new VanillaBlockAppearance.Unavailable("污染探测器" + reason, failure);
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason) { return new VanillaBlockAppearance.Unavailable("污染探测器" + reason); }
}
