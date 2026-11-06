package club.heiqi.qz_architect.gtnh.client.appearance;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.IntFunction;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.render.ISBRWorldContext;
import gregtech.api.render.TextureFactory;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAirIntakeProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHatchAppearance;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechAirIntakeBinding;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechHatchContext;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 三型Generator前口均为原静止OVERLAY_MUFFLER；背景、六面网格与资源代次沿现有自有外观。 */
@SideOnly(Side.CLIENT)
public final class GregTechAirIntakeTextures {
    private static final String GENERATOR = "gtPlusPlus.xmod.gregtech.api.metatileentity.implementations.MTEHatchFluidGenerator",
        HATCH = "gregtech.api.metatileentity.implementations.MTEHatch", TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock", COMMON = "gregtech.api.metatileentity.CommonMetaTileEntity";
    private GregTechAirIntakeTextures() {}
    public static boolean matches(ForgeGregTechMachines.Definition definition) { return definition != null && !definition.pipe && GregTechAirIntakeBinding.supported(definition.prototype()); }
    public static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition, SemanticValue state, int color, int facing, ForgeBlockContent source) {
        if (!matches(definition) || color < -1 || color > 15 || facing < 0 || facing > 5) throw gap("进气仓缺少合法正式染色或前面");
        String invalid = GregTechAirIntakeProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechAirIntakeProfile.ID), state); if (!invalid.isEmpty()) throw gap(invalid);
        final int tier;
        try {
            tier = GregTechAirIntakeBinding.requireAppearance(definition); Class<?> type = definition.prototype().getClass();
            owner(type.getMethod("getTextureSet", ITexture[].class), HATCH, ITexture[][][].class);
            owner(type.getMethod("getTexturesActive", ITexture.class), GENERATOR, ITexture[].class); owner(type.getMethod("getTexturesInactive", ITexture.class), GENERATOR, ITexture[].class);
            owner(type.getMethod("getTexture", IGregTechTileEntity.class, ForgeDirection.class, ForgeDirection.class, int.class, boolean.class, boolean.class), HATCH, ITexture[].class);
            owner(type.getMethod("renderInWorld", ISBRWorldContext.class), COMMON, boolean.class); owner(type.getMethod("getCollisionBoundingBoxFromPool", World.class, int.class, int.class, int.class), COMMON, AxisAlignedBB.class);
            Field textures = type.getField("mTextures"); Object value = textures.get(definition.prototype()); int flags = textures.getModifiers();
            if (!textures.getDeclaringClass().getName().equals(TIERED) || textures.getType() != ITexture[][][].class || !Modifier.isPublic(flags) || !Modifier.isFinal(flags) || Modifier.isStatic(flags) || !(value instanceof ITexture[][][]) || ((ITexture[][][]) value).length != 0) throw gap("进气仓原Hatch背景纹理布局变化");
        } catch (ReflectiveOperationException | IOException | LinkageError unavailable) { throw gap("进气仓静态材质事实不可用：" + unavailable.getMessage()); }
        final SemanticValue appearance = GregTechHatchAppearance.observed(state); final GregTechHatchContext contexts = definition.profiles.hatchContext(); final int texture;
        try { texture = contexts.textureId(appearance); } catch (IOException unavailable) { throw gap(unavailable.getMessage()); }
        final Object overlay = TextureFactory.of(Textures.BlockIcons.OVERLAY_MUFFLER); final long revision = GregTechMachineResources.revision();
        return side -> {
            if (side < 0 || side > 5 || revision != GregTechMachineResources.revision()) throw gap("进气仓面或资源代次变化，等待重编译");
            Object background = GregTechHatchTextures.background(contexts, appearance, texture, tier, color, source);
            List<GregTechMachineTextures.Layer> layers = new ArrayList<>(GregTechMachineTextures.layers(new Object[] {background}, side)); if (layers.isEmpty()) throw gap("进气仓背景不可见");
            if (side == facing) layers.addAll(GregTechMachineTextures.layers(new Object[] {overlay}, side));
            if (revision != GregTechMachineResources.revision()) throw gap("进气仓材质准备期间资源代次变化"); return Collections.unmodifiableList(layers);
        };
    }
    private static void owner(Method method, String expected, Class<?> result) {
        int flags = method.getModifiers(); if (!expected.equals(method.getDeclaringClass().getName()) || method.getReturnType() != result || !Modifier.isPublic(flags) || Modifier.isStatic(flags)) throw gap("进气仓材质原ABI最近声明变化：" + method.getName());
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason) { return new VanillaBlockAppearance.Unavailable(reason); }
}
