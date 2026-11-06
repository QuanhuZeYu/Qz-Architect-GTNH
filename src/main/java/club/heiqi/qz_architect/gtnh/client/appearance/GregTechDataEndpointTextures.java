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
import gregtech.api.enums.Dyes;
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
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDataEndpointProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHatchAppearance;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechDataEndpointBinding;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechHatchContext;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 数据端点新放置静止前口。背景观察、图层和盖板网格均复用现有能力，不读取网络活动态。 */
@SideOnly(Side.CLIENT)
public final class GregTechDataEndpointTextures {
    private static final String CONNECTOR = "tectech.thing.metaTileEntity.hatch.MTEHatchDataConnector",
        ITEMS_INPUT = "tectech.thing.metaTileEntity.hatch.MTEHatchDataItemsInput",
        HATCH = "gregtech.api.metatileentity.implementations.MTEHatch", TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock",
        COMMON = "gregtech.api.metatileentity.CommonMetaTileEntity";
    private GregTechDataEndpointTextures() {}
    public static boolean matches(ForgeGregTechMachines.Definition definition) {
        return definition != null && !definition.pipe && GregTechDataEndpointBinding.supported(definition.prototype());
    }
    public static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition, SemanticValue state, int color, int facing, ForgeBlockContent source) {
        if (!matches(definition) || color < -1 || color > 15 || facing < 0 || facing > 5) throw gap("数据端点缺少合法正式染色或前面");
        String invalid = GregTechDataEndpointProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechDataEndpointProfile.ID), state);
        if (!invalid.isEmpty()) throw gap(invalid);
        final int tier; final IIconContainer sideIcon, connectorIcon;
        try {
            tier = GregTechDataEndpointBinding.requireAppearance(definition); Class<?> actual = definition.prototype().getClass();
            requireAbi(actual, definition.id == 15442);
            Class<?> owner = Class.forName(CONNECTOR, false, GregTechDataEndpointTextures.class.getClassLoader());
            sideIcon = icon(owner, "EM_D_SIDES"); connectorIcon = icon(owner, "EM_D_CONN");
            Field textures = actual.getField("mTextures"); Object value = textures.get(definition.prototype());
            int flags = textures.getModifiers();
            // 原Hatch纹理集为空，背景由同用途观察解析。
            if (!textures.getDeclaringClass().getName().equals(TIERED) || textures.getType() != ITexture[][][].class || !Modifier.isPublic(flags) || !Modifier.isFinal(flags) || Modifier.isStatic(flags) || !(value instanceof ITexture[][][]) || ((ITexture[][][]) value).length != 0) throw gap("数据端点原Hatch静态纹理布局变化");
        } catch (ReflectiveOperationException | IOException | LinkageError unavailable) { throw gap("数据端点静态材质事实不可用：" + unavailable.getClass().getSimpleName()); }
        final SemanticValue appearance = GregTechHatchAppearance.observed(state); final GregTechHatchContext contexts = definition.profiles.hatchContext();
        final int texture; try { texture = contexts.textureId(appearance); } catch (IOException unavailable) { throw gap(unavailable.getMessage()); }
        final Object sideTexture = TextureFactory.of(sideIcon, Dyes.getModulation(color, Dyes.MACHINE_METAL.getRGBA()).clone());
        final Object connectorTexture = TextureFactory.of(connectorIcon);
        final long revision = GregTechMachineResources.revision();
        return side -> {
            if (side < 0 || side > 5 || revision != GregTechMachineResources.revision()) throw gap("数据端点资源代次或面已变化，等待重编译");
            Object background = GregTechHatchTextures.background(contexts, appearance, texture, tier, color, source);
            List<GregTechMachineTextures.Layer> layers = new ArrayList<>(GregTechMachineTextures.layers(new Object[] {background}, side));
            if (layers.isEmpty()) throw gap("数据端点背景不可见");
            if (side == facing) layers.addAll(GregTechMachineTextures.layers(new Object[] {sideTexture, connectorTexture}, side));
            if (revision != GregTechMachineResources.revision()) throw gap("数据端点材质准备期间资源代次变化");
            return Collections.unmodifiableList(layers);
        };
    }
    private static IIconContainer icon(Class<?> owner, String name) throws ReflectiveOperationException {
        Field field = owner.getDeclaredField(name); int flags = field.getModifiers();
        if (field.getType() != IIconContainer.class || !Modifier.isPublic(flags) || !Modifier.isStatic(flags) || Modifier.isFinal(flags)) throw gap("数据端点原静态图标声明变化：" + name);
        Object value = field.get(null); if (!(value instanceof IIconContainer)) throw gap("数据端点静止图标尚未注册：" + name);
        return (IIconContainer) value;
    }
    private static void requireAbi(Class<?> type, boolean itemInput) throws ReflectiveOperationException {
        String layers = itemInput ? ITEMS_INPUT : CONNECTOR;
        owner(type.getMethod("getTextureSet", ITexture[].class), HATCH, ITexture[][][].class);
        owner(type.getMethod("getTexturesInactive", ITexture.class), layers, ITexture[].class);
        owner(type.getMethod("getTexturesActive", ITexture.class), layers, ITexture[].class);
        owner(type.getMethod("getTexture", IGregTechTileEntity.class, ForgeDirection.class, ForgeDirection.class, int.class, boolean.class, boolean.class), HATCH, ITexture[].class);
        owner(type.getMethod("renderInWorld", ISBRWorldContext.class), COMMON, boolean.class);
        owner(type.getMethod("getCollisionBoundingBoxFromPool", World.class, int.class, int.class, int.class), COMMON, AxisAlignedBB.class);
    }
    private static void owner(Method method, String expected, Class<?> result) {
        int flags = method.getModifiers();
        if (!expected.equals(method.getDeclaringClass().getName()) || method.getReturnType() != result || !Modifier.isPublic(flags) || Modifier.isStatic(flags)) throw gap("数据端点自有材质原ABI最近声明变化：" + method.getName());
    }
    private static VanillaBlockAppearance.Unavailable gap(String detail) { return new VanillaBlockAppearance.Unavailable(detail); }
}
