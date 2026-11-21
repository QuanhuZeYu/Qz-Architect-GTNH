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
import gtPlusPlus.xmod.gregtech.common.blocks.textures.TexturesGtBlock;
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

/** 自产流体仓沿精确叶声明选择前口图标；背景、六面网格与资源代次沿现有自有外观。 */
@SideOnly(Side.CLIENT)
public final class GregTechAirIntakeTextures {
    private static final GregTechCubeAbi ABI = new GregTechCubeAbi(GregTechAirIntakeTextures::gap);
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
            ABI.declaration(type.getMethod("getTextureSet", ITexture[].class), HATCH, ITexture[][][].class);
            String overlayOwner = definition.id == 31071 ? type.getName() : GENERATOR;
            ABI.declaration(type.getMethod("getTexturesActive", ITexture.class), overlayOwner, ITexture[].class); ABI.declaration(type.getMethod("getTexturesInactive", ITexture.class), overlayOwner, ITexture[].class);
            ABI.declaration(type.getMethod("getTexture", IGregTechTileEntity.class, ForgeDirection.class, ForgeDirection.class, int.class, boolean.class, boolean.class), HATCH, ITexture[].class);
            ABI.declaration(type.getMethod("renderInWorld", ISBRWorldContext.class), COMMON, boolean.class); ABI.declaration(type.getMethod("getCollisionBoundingBoxFromPool", World.class, int.class, int.class, int.class), COMMON, AxisAlignedBB.class);
            Field textures = type.getField("mTextures"); Object value = textures.get(definition.prototype()); int flags = textures.getModifiers();
            if (!textures.getDeclaringClass().getName().equals(TIERED) || textures.getType() != ITexture[][][].class || !Modifier.isPublic(flags) || !Modifier.isFinal(flags) || Modifier.isStatic(flags) || !(value instanceof ITexture[][][]) || ((ITexture[][][]) value).length != 0) throw gap("进气仓原Hatch背景纹理布局变化");
        } catch (ReflectiveOperationException | IOException | LinkageError unavailable) { club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.expectedFailure(unavailable); throw gap("进气仓静态材质事实不可用：" + unavailable.getMessage(), unavailable); }
        final SemanticValue appearance = GregTechHatchAppearance.observed(state); final GregTechHatchContext contexts = definition.profiles.hatchContext(); final int texture;
        try { texture = contexts.textureId(appearance); } catch (IOException unavailable) { throw gap(unavailable.getMessage()); }
        final Object overlay = TextureFactory.of(definition.id == 31071 ? TexturesGtBlock.Overlay_Water : Textures.BlockIcons.OVERLAY_MUFFLER); final long revision = GregTechMachineResources.revision();
        return GregTechResourceModels.faces(revision, GregTechAirIntakeTextures::gap, side -> {

            Object background = GregTechHatchTextures.background(contexts, appearance, texture, tier, color, source);
            List<GregTechMachineTextures.Layer> layers = new ArrayList<>(GregTechMachineTextures.layers(new Object[] {background}, side)); if (layers.isEmpty()) throw gap("进气仓背景不可见");
            if (side == facing) layers.addAll(GregTechMachineTextures.layers(new Object[] {overlay}, side));
             return Collections.unmodifiableList(layers);
        });
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason, Throwable cause) {
        return new VanillaBlockAppearance.Unavailable(reason, cause);
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason) { return new VanillaBlockAppearance.Unavailable(reason); }
}
