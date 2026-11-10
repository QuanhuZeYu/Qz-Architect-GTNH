package club.heiqi.qz_architect.gtnh.client.appearance;

import java.io.IOException;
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
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechLockerProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechLockerBinding;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 只读原注册图标，按完整工具style选层；复用自有cube与盖板网格，不调用原材质回调。 */
@SideOnly(Side.CLIENT)
public final class GregTechLockerTextures {
    private static final GregTechCubeAbi ABI = new GregTechCubeAbi(GregTechLockerTextures::gap);
    private static final String TYPE = "gregtech.common.tileentities.storage.MTELocker", COMMON = "gregtech.api.metatileentity.CommonMetaTileEntity";
    private GregTechLockerTextures() {}
    public static boolean matches(ForgeGregTechMachines.Definition definition) {
        return definition != null && !definition.pipe && GregTechLockerBinding.supported(definition.prototype());
    }
    public static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition, SemanticValue state, int color, int facing, ForgeBlockContent source) {
        if (!matches(definition) || color < -1 || color > 15 || facing < 2 || facing > 5) throw gap("盔甲柜缺少合法染色或水平前面");
        SemanticValue values = GregTechMetaProfiles.values(state, GregTechLockerProfile.ID);
        String invalid = GregTechLockerProfile.INSTANCE.validate(values, state); if (!invalid.isEmpty()) throw gap(invalid);
        final int tier;
        try { tier = GregTechLockerBinding.requireAppearance(definition); requireAbi(definition.prototype().getClass()); }
        catch (ReflectiveOperationException | IOException | LinkageError unavailable) { club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.expectedFailure(unavailable); throw gap("盔甲柜静态材质ABI不可用：" + unavailable.getClass().getSimpleName(), unavailable); }
        int style = (byte) SemanticFields.get(values, "style").bits();
        Object[][] casings = Textures.BlockIcons.MACHINE_CASINGS; Object[] lockers = Textures.BlockIcons.LOCKERS;
        if (tier < 0 || casings == null || tier >= casings.length || casings[tier] == null || casings[tier].length != 17 || casings[tier][color + 1] == null || lockers == null || lockers.length == 0) throw gap("盔甲柜等级底纹或外观图标缺失");
        final Object background = casings[tier][color + 1], marking = lockers[Math.abs(style % lockers.length)];
        if (marking == null || Textures.BlockIcons.OVERLAY_LOCKER == null) throw gap("盔甲柜正面静态图层缺失");
        final long revision = GregTechMachineResources.revision();
        return GregTechResourceModels.faces(revision, GregTechLockerTextures::gap, side -> {

            List<GregTechMachineTextures.Layer> layers = new ArrayList<>(GregTechMachineTextures.layers(new Object[] {background}, side));
            if (layers.isEmpty()) throw gap("盔甲柜机壳底纹不可见");
            if (side == facing) {
                layers.addAll(GregTechMachineTextures.iconLayers(Textures.BlockIcons.OVERLAY_LOCKER, side, 0xFFFFFF, false));
                layers.addAll(GregTechMachineTextures.layers(new Object[] {marking}, side));
            }

            return Collections.unmodifiableList(layers);
        });
    }
    private static void requireAbi(Class<?> actual) throws ReflectiveOperationException {
        ABI.declaration(actual.getMethod("getTexture", IGregTechTileEntity.class, ForgeDirection.class, ForgeDirection.class, int.class, boolean.class, boolean.class), TYPE, ITexture[].class);
        ABI.declaration(actual.getMethod("getTextureSet", ITexture[].class), TYPE, ITexture[][][].class);
        ABI.declaration(actual.getMethod("renderInWorld", ISBRWorldContext.class), COMMON, boolean.class);
        ABI.declaration(actual.getMethod("getCollisionBoundingBoxFromPool", World.class, int.class, int.class, int.class), COMMON, AxisAlignedBB.class);
    }
    private static VanillaBlockAppearance.Unavailable gap(String detail, Throwable cause) {
        return new VanillaBlockAppearance.Unavailable(detail, cause);
    }
    private static VanillaBlockAppearance.Unavailable gap(String detail) { return new VanillaBlockAppearance.Unavailable(detail); }
}
