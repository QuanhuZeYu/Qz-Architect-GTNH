package club.heiqi.qz_architect.gtnh.client.appearance;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.List;
import java.util.function.IntFunction;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.IIconContainer;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.render.ISBRWorldContext;
import gregtech.api.render.TextureFactory;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechWorldAcceleratorProfile;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechMonsterRepellentBinding;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechMagLevPylonBinding;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechWorldAcceleratorBinding;

/** 直接 Tiered 零槽设备的静止材质；自有 cube 网格消费固定来源事实与资源代次。 */
@SideOnly(Side.CLIENT)
final class GregTechZeroSlotMachineTextures {
    private static final String COMMON = "gregtech.api.metatileentity.CommonMetaTileEntity";
    private GregTechZeroSlotMachineTextures() {}
    static boolean matches(ForgeGregTechMachines.Definition definition) {
        return definition != null && !definition.pipe && (GregTechWorldAcceleratorBinding.supported(definition.prototype())
            || GregTechMonsterRepellentBinding.supported(definition.prototype()) || GregTechMagLevPylonBinding.supported(definition.prototype()));
    }
    static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition, SemanticValue state, int color) {
        if (!matches(definition) || color < -1 || color > 15) throw gap("零槽设备缺少正式身份或染色");
        boolean accelerator = GregTechWorldAcceleratorBinding.supported(definition.prototype());
        boolean maglev = GregTechMagLevPylonBinding.supported(definition.prototype());
        final int tier; final Object overlay; final Object glow;
        try {
            Class<?> type = definition.prototype().getClass(); String owner = type.getName();
            tier = accelerator ? GregTechWorldAcceleratorBinding.requireAppearance(definition)
                : maglev ? GregTechMagLevPylonBinding.requireAppearance(definition) : GregTechMonsterRepellentBinding.requireAppearance(definition);
            owner(type.getMethod("getTexture", IGregTechTileEntity.class, ForgeDirection.class, ForgeDirection.class, int.class, boolean.class, boolean.class), owner, ITexture[].class);
            owner(type.getMethod("getTextureSet", ITexture[].class), owner, ITexture[][][].class);
            owner(type.getMethod("renderInWorld", ISBRWorldContext.class), COMMON, boolean.class);
            owner(type.getMethod("getCollisionBoundingBoxFromPool", World.class, int.class, int.class, int.class), COMMON, AxisAlignedBB.class);
            if (accelerator) {
                SemanticValue values = GregTechMetaProfiles.values(state, GregTechWorldAcceleratorProfile.ID);
                String invalid = GregTechWorldAcceleratorProfile.INSTANCE.validate(values, state);
                if (!invalid.isEmpty()) throw new IOException(invalid);
                int mode = GregTechWorldAcceleratorProfile.mode(values);
                Field icon = type.getDeclaredField(mode == 0 ? "_mGTIco_Norm_Idle" : "_mGTIco_TE_Idle");
                if (icon.getType() != IIconContainer.class || !Modifier.isStatic(icon.getModifiers()) || !Modifier.isPrivate(icon.getModifiers())) throw new IOException("加速器静态图标声明变化");
                icon.setAccessible(true); Object value = icon.get(null);
                if (!(value instanceof IIconContainer)) throw new IOException("加速器资源图标尚未就绪");
                overlay = TextureFactory.of((IIconContainer) value); glow = null;
            } else if (maglev) {
                overlay = TextureFactory.of(Textures.BlockIcons.OVERLAY_MAGLEV); glow = null;
            } else {
                overlay = TextureFactory.of(Textures.BlockIcons.OVERLAY_TELEPORTER);
                glow = TextureFactory.builder().addIcon(Textures.BlockIcons.OVERLAY_TELEPORTER_GLOW).glow().build();
            }
        } catch (ReflectiveOperationException | IOException | LinkageError unavailable) { throw gap("零槽设备材质事实不可用：" + unavailable.getMessage()); }
        final Object casing = Textures.BlockIcons.MACHINE_CASINGS[tier][color + 1];
        final long revision = GregTechMachineResources.revision();
        return side -> {
            if (side < 0 || side > 5 || revision != GregTechMachineResources.revision()) throw gap("零槽设备面或资源代次变化，等待重编译");
            boolean decorated = accelerator || maglev ? side > 1 : side == 1;
            return GregTechMachineTextures.layers(decorated ? glow == null ? new Object[] {casing, overlay} : new Object[] {casing, overlay, glow} : new Object[] {casing}, side);
        };
    }
    private static void owner(Method method, String expected, Class<?> result) {
        int flags = method.getModifiers();
        if (!expected.equals(method.getDeclaringClass().getName()) || method.getReturnType() != result || !Modifier.isPublic(flags) || Modifier.isStatic(flags)) throw gap("零槽设备材质ABI最近声明变化：" + method.getName());
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason) { return new VanillaBlockAppearance.Unavailable(reason); }
}
