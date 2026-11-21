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
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.render.TextureFactory;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechWirelessChargerBinding;

/** 自有 Cube 只消费固定资源层与正式正面、染色和工作许可。 */
@SideOnly(Side.CLIENT)
final class GregTechWirelessChargerTextures {
    private static final String ICON_OWNER = "gtPlusPlus.xmod.gregtech.common.blocks.textures.TexturesGtBlock";
    private static final GregTechCubeAbi CUBE = new GregTechCubeAbi(GregTechWirelessChargerTextures::gap);
    private GregTechWirelessChargerTextures() {}

    static boolean matches(ForgeGregTechMachines.Definition definition) {
        return definition != null && !definition.pipe && GregTechWirelessChargerBinding.supported(definition.prototype());
    }

    static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition,
        SemanticValue state, int color, int facing) {
        if (!matches(definition) || color < -1 || color > 15 || facing < 0 || facing > 5)
            throw gap("缺少固定机型、染色或正面");
        SemanticValue work = SemanticFields.get(state, "work_allowed");
        if (work == null || work.type != SemanticValue.Type.BOOLEAN) throw gap("缺少明确工作许可");
        final ITexture casing, screen, other;
        try {
            int tier = GregTechWirelessChargerBinding.requireAppearance(definition);
            Class<?> type = definition.prototype().getClass();
            String owner = GregTechWirelessChargerBinding.TYPE;
            CUBE.geometry(type, false);
            CUBE.method(type, "getTexture", owner, ITexture[].class, IGregTechTileEntity.class,
                ForgeDirection.class, ForgeDirection.class, int.class, boolean.class, boolean.class);
            CUBE.method(type, "getTextureSet", owner, ITexture[][][].class, ITexture[].class);
            Class<?> icons = Class.forName(ICON_OWNER, false, type.getClassLoader());
            Class<?> iconType = Class.forName(ICON_OWNER + "$CustomIcon", false, type.getClassLoader());
            casing = Textures.BlockIcons.MACHINE_CASINGS[tier][color + 1];
            if (casing == null) throw gap("原生等级机壳尚未就绪");
            // 原生屏幕只取 isAllowedToWork，充电对象、红石和活跃位都不参与投影。
            screen = icon(icons, iconType, SemanticFields.flag(state, "work_allowed")
                ? "Casing_Machine_Screen_2" : "Casing_Machine_Screen_Inactive");
            other = icon(icons, iconType, "Casing_Machine_Simple_Bottom");
        } catch (ReflectiveOperationException | IOException | LinkageError failure) {
            GregTechAbi.expectedFailure(failure);
            throw new VanillaBlockAppearance.Unavailable("无线充电器固定外观不可用", failure);
        }
        long revision = GregTechMachineResources.revision();
        return GregTechResourceModels.faces(revision, GregTechWirelessChargerTextures::gap, side ->
            GregTechMachineTextures.layers(new Object[] {casing, side == facing ? screen : other}, side));
    }

    private static ITexture icon(Class<?> owner, Class<?> type, String name) throws ReflectiveOperationException {
        Field field = owner.getField(name);
        int flags = field.getModifiers();
        if (field.getDeclaringClass() != owner || field.getType() != type || !Modifier.isStatic(flags) || !Modifier.isFinal(flags))
            throw gap("原生图标声明变化：" + name);
        Object value = field.get(null);
        if (!(value instanceof IIconContainer)) throw gap("原生图标尚未就绪：" + name);
        return TextureFactory.of((IIconContainer) value);
    }

    private static VanillaBlockAppearance.Unavailable gap(String reason) {
        return new VanillaBlockAppearance.Unavailable("无线充电器：" + reason);
    }
}
