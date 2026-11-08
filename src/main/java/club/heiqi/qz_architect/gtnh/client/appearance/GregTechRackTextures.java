package club.heiqi.qz_architect.gtnh.client.appearance;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.List;
import java.util.function.IntFunction;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.interfaces.IIconContainer;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.render.ISBRWorldContext;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechRackProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHatchAppearance;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechRackBinding;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 机架的静止前口；世界背景沿Hatch观察，自有Layer承接原注册图标。 */
@SideOnly(Side.CLIENT)
public final class GregTechRackTextures {
    private static final String TYPE = "tectech.thing.metaTileEntity.hatch.MTEHatchRack", HATCH = "gregtech.api.metatileentity.implementations.MTEHatch",
        TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock", COMMON = "gregtech.api.metatileentity.CommonMetaTileEntity";
    private GregTechRackTextures() {}
    public static boolean matches(ForgeGregTechMachines.Definition definition) { return definition != null && !definition.pipe && GregTechRackBinding.supported(definition.prototype()); }
    public static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition, SemanticValue state, int color, int facing, ForgeBlockContent source) {
        if (!matches(definition) || color < -1 || color > 15 || facing < 0 || facing > 5) throw gap("机架缺少合法正式染色或前面");
        String invalid = GregTechRackProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechRackProfile.ID), state);
        if (!invalid.isEmpty()) throw gap(invalid);
        final long revision = GregTechMachineResources.revision(); final int tier; final IIconContainer front;
        try {
            tier = GregTechRackBinding.requireAppearance(definition); Class<?> type = definition.prototype().getClass(); requireAbi(type);
            Field icon = type.getDeclaredField("EM_R"); int flags = icon.getModifiers();
            if (!TYPE.equals(icon.getDeclaringClass().getName()) || icon.getType() != IIconContainer.class || !Modifier.isPrivate(flags) || !Modifier.isStatic(flags) || Modifier.isFinal(flags)) throw gap("机架原静止图标声明变化");
            // 只读原registerIcons已注册的私有图标；不调用原纹理、UI、活动回调或GL。
            icon.setAccessible(true); Object registered = icon.get(null);
            if (!(registered instanceof IIconContainer)) throw gap("机架静止图标尚未注册");
            front = (IIconContainer) registered;
            Field textures = type.getField("mTextures"); Object value = textures.get(definition.prototype()); flags = textures.getModifiers();
            if (!TIERED.equals(textures.getDeclaringClass().getName()) || textures.getType() != ITexture[][][].class || !Modifier.isPublic(flags) || !Modifier.isFinal(flags) || Modifier.isStatic(flags) || !(value instanceof ITexture[][][]) || ((ITexture[][][]) value).length != 0) throw gap("机架原Hatch静态纹理布局变化");
        } catch (ReflectiveOperationException | IOException | LinkageError unavailable) { throw gap("机架静态材质事实不可用：" + unavailable.getClass().getSimpleName()); }
        return GregTechHatchTextures.preparePort(definition.profiles.hatchContext(), GregTechHatchAppearance.observed(state),
            tier, color, facing, front, source, revision, "机架");
    }

    private static void requireAbi(Class<?> type) throws ReflectiveOperationException {
        owner(type.getMethod("getTextureSet", ITexture[].class), HATCH, ITexture[][][].class);
        owner(type.getMethod("getTexturesInactive", ITexture.class), TYPE, ITexture[].class);
        owner(type.getMethod("getTexturesActive", ITexture.class), TYPE, ITexture[].class);
        owner(type.getMethod("getTexture", IGregTechTileEntity.class, ForgeDirection.class, ForgeDirection.class, int.class, boolean.class, boolean.class), HATCH, ITexture[].class);
        owner(type.getMethod("renderInWorld", ISBRWorldContext.class), COMMON, boolean.class);
        owner(type.getMethod("getCollisionBoundingBoxFromPool", World.class, int.class, int.class, int.class), COMMON, AxisAlignedBB.class);
    }
    private static void owner(Method method, String expected, Class<?> result) {
        int flags = method.getModifiers();
        if (!expected.equals(method.getDeclaringClass().getName()) || method.getReturnType() != result || !Modifier.isPublic(flags) || Modifier.isStatic(flags)) throw gap("机架静态材质最近声明变化：" + method.getName());
    }
    private static VanillaBlockAppearance.Unavailable gap(String detail) { return new VanillaBlockAppearance.Unavailable(detail); }
}
