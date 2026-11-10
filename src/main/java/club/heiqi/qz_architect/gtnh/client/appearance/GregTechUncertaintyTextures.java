package club.heiqi.qz_architect.gtnh.client.appearance;

import java.io.IOException;
import java.lang.reflect.Field;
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
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHatchAppearance;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechUncertaintyProfile;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechHatchContext;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechUncertaintyBinding;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** Uncertainty新机静止前面只叠UC；机壳、图层和盖板复用共同自有网格。 */
@SideOnly(Side.CLIENT)
public final class GregTechUncertaintyTextures {
    private static final GregTechCubeAbi ABI = new GregTechCubeAbi(GregTechUncertaintyTextures::gap);
    private static final String TYPE = "tectech.thing.metaTileEntity.hatch.MTEHatchUncertainty",
        HATCH = "gregtech.api.metatileentity.implementations.MTEHatch", TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock", COMMON = "gregtech.api.metatileentity.CommonMetaTileEntity";
    private GregTechUncertaintyTextures() {}
    public static boolean matches(ForgeGregTechMachines.Definition definition) { return definition != null && !definition.pipe && GregTechUncertaintyBinding.supported(definition.prototype()); }
    public static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition, SemanticValue state, int color, int facing, ForgeBlockContent source) {
        if (!matches(definition) || color < -1 || color > 15 || facing < 0 || facing > 5) throw gap("Uncertainty缺少合法染色或前面");
        String invalid = GregTechUncertaintyProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechUncertaintyProfile.ID), state);
        if (!invalid.isEmpty()) throw gap(invalid);
        final int tier; final IIconContainer screen;
        try {
            tier = GregTechUncertaintyBinding.requireAppearance(definition); Class<?> actual = definition.prototype().getClass();
            requireAbi(actual);
            Class<?> owner = Class.forName(TYPE, false, GregTechUncertaintyTextures.class.getClassLoader());
            Field field = owner.getDeclaredField("ScreenOFF"); int flags = field.getModifiers();
            if (field.getDeclaringClass() != owner || field.getType() != IIconContainer.class || !Modifier.isPrivate(flags) || !Modifier.isStatic(flags) || Modifier.isFinal(flags)) throw gap("Uncertainty原静态ScreenOFF声明变化");
            field.setAccessible(true); Object icon = field.get(null);
            if (!(icon instanceof IIconContainer)) throw gap("Uncertainty原静态UC图标尚未注册"); screen = (IIconContainer) icon;
            Field textures = actual.getField("mTextures"); Object value = textures.get(definition.prototype()); flags = textures.getModifiers();
            if (!textures.getDeclaringClass().getName().equals(TIERED) || textures.getType() != ITexture[][][].class || !Modifier.isPublic(flags) || !Modifier.isFinal(flags) || Modifier.isStatic(flags)
                || !(value instanceof ITexture[][][]) || ((ITexture[][][]) value).length != 0) throw gap("Uncertainty原Hatch纹理集不再为空");
        } catch (ReflectiveOperationException | IOException | LinkageError unavailable) { club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.expectedFailure(unavailable); throw gap("Uncertainty静止材质ABI不可用：" + unavailable.getClass().getSimpleName(), unavailable); }
        final SemanticValue appearance = GregTechHatchAppearance.observed(state); final GregTechHatchContext contexts = definition.profiles.hatchContext();
        return GregTechHatchTextures.preparePort(contexts, appearance, tier, color, facing, screen, source,
            GregTechMachineResources.revision(), "Uncertainty");
    }
    private static void requireAbi(Class<?> type) throws ReflectiveOperationException {
        ABI.declaration(type.getMethod("getTextureSet", ITexture[].class), HATCH, ITexture[][][].class);
        ABI.declaration(type.getMethod("getTexturesInactive", ITexture.class), TYPE, ITexture[].class);
        ABI.declaration(type.getMethod("getTexturesActive", ITexture.class), TYPE, ITexture[].class);
        ABI.declaration(type.getMethod("getTexture", IGregTechTileEntity.class, ForgeDirection.class, ForgeDirection.class, int.class, boolean.class, boolean.class), HATCH, ITexture[].class);
        ABI.declaration(type.getMethod("renderInWorld", ISBRWorldContext.class), COMMON, boolean.class);
        ABI.declaration(type.getMethod("getCollisionBoundingBoxFromPool", World.class, int.class, int.class, int.class), COMMON, AxisAlignedBB.class);
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason, Throwable cause) {
        return new VanillaBlockAppearance.Unavailable(reason, cause);
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason) { return new VanillaBlockAppearance.Unavailable(reason); }
}
