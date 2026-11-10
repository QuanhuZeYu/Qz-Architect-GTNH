package club.heiqi.qz_architect.gtnh.client.appearance;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.enums.MaterialIconRegistry;
import gregtech.api.enums.TextureSet;
import gregtech.api.interfaces.IIconContainer;
import gregtech.api.interfaces.IOreMaterial;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.implementations.MTECable;
import gregtech.api.render.ISBRWorldContext;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechGtppCableBinding;

/** 只提供GT++原型的静态材质事实；自有PipeAppearance负责现有图层、几何和资源代次。 */
@SideOnly(Side.CLIENT)
final class GregTechGtppCableTextures {
    private static final GregTechCubeAbi ABI = new GregTechCubeAbi(GregTechGtppCableTextures::gap);
    private static final String TYPE = GregTechGtppCableBinding.TYPE, CABLE = GregTechGtppCableBinding.CABLE,
        PIPE = "gregtech.api.metatileentity.MetaPipeEntity";
    private GregTechGtppCableTextures() {}
    static boolean matches(ForgeGregTechMachines.Definition definition) {
        return definition != null && definition.pipe && "cable".equals(definition.family) && GregTechGtppCableBinding.supported(definition.prototype());
    }
    static Facts describe(ForgeGregTechMachines.Definition definition) {
        if (!matches(definition)) throw gap("不属于GT++ Cable所属材质");
        try {
            GregTechGtppCableBinding.requireDefinition(definition);
            Object prototype = definition.prototype(); Class<?> actual = prototype.getClass();
            if (actual != Class.forName(TYPE, false, GregTechGtppCableTextures.class.getClassLoader()) || actual.getSuperclass() != MTECable.class) throw gap("GT++ Cable材质classSpace或父链变化");
            requireAbi(actual); MTECable cable = (MTECable) prototype; TextureSet textureSet; short[] rgba;
            if (cable.mMaterial != null) {
                // 此构造分支的原getTexture委托标准Cable，不能改用GT++构造rgb。
                textureSet = cable.mMaterial.mIconSet; rgba = cable.mMaterial.mRGBa;
            } else {
                // requireAbi已核固定公开getter；反射读取避免编译器链接Cable父系的部署期额外能力接口。
                Object value = actual.getMethod("getMaterial").invoke(prototype);
                if (!(value instanceof IOreMaterial) || !"gtPlusPlus.core.material.Material".equals(value.getClass().getName())) throw gap("GT++ Cable缺少自定义静态Material");
                IOreMaterial material = (IOreMaterial) value;
                textureSet = material.getTextureSet();
                Field color = actual.getDeclaredField("rgb"); int flags = color.getModifiers();
                if (color.getType() != short[].class || !Modifier.isPrivate(flags) || !Modifier.isFinal(flags) || Modifier.isStatic(flags)) throw gap("GT++ Cable只读rgb声明变化");
                color.setAccessible(true); rgba = (short[]) color.get(prototype);
            }
            int index = MaterialIconRegistry.IconType.WIRE.ordinal();
            if (textureSet == null || textureSet.mTextures == null || index >= textureSet.mTextures.length || textureSet.mTextures[index] == null) throw gap("GT++ Cable缺少实际WIRE图标");
            if (!Float.isFinite(cable.mThickNess) || cable.mThickNess <= 0 || cable.mThickNess > 1 || rgba == null || rgba.length != 4) throw gap("GT++ Cable直径或颜色形状变化");
            for (short component : rgba) if (component < 0 || component > 255) throw gap("GT++ Cable颜色越界");
            return new Facts(cable.mThickNess, cable.mInsulated, textureSet.mTextures[index], rgba);
        } catch (java.lang.reflect.InvocationTargetException failure) {
            throw new IllegalStateException("GregTechGtppCableTextures原生材质事实执行失败：id=" + definition.id + "，type=" + definition.prototype().getClass().getName(), failure.getCause());
        } catch (ReflectiveOperationException | IOException | LinkageError invalid) { club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.expectedFailure(invalid); throw new VanillaBlockAppearance.Unavailable("GT++ Cable固定材质事实不可用：" + invalid.getClass().getSimpleName(), invalid); }
    }
    private static void requireAbi(Class<?> actual) throws ReflectiveOperationException {
        ABI.declaration(actual.getMethod("renderInWorld", ISBRWorldContext.class), PIPE, boolean.class);
        ABI.declaration(actual.getMethod("getThickness"), PIPE, float.class);
        ABI.declaration(actual.getMethod("getCollisionThickness"), CABLE, float.class);
        ABI.declaration(actual.getMethod("renderInside", ForgeDirection.class), CABLE, boolean.class);
        ABI.declaration(actual.getMethod("getTexture", IGregTechTileEntity.class, ForgeDirection.class, int.class, int.class, boolean.class, boolean.class), TYPE, ITexture[].class);
        ABI.declaration(actual.getMethod("getMaterial"), TYPE, IOreMaterial.class);
        Method implementation = actual.getDeclaredMethod("getTextureGTPP", int.class, boolean.class);
        if (implementation.getReturnType() != ITexture[].class || !Modifier.isPrivate(implementation.getModifiers()) || Modifier.isStatic(implementation.getModifiers())) throw gap("GT++ Cable原静态材质分支声明变化");
    }
    static final class Facts {
        final float thickness;
        final boolean insulated;
        final IIconContainer wireIcon;
        private final short[] rgba;
        private Facts(float thickness, boolean insulated, IIconContainer wireIcon, short[] rgba) {
            this.thickness = thickness; this.insulated = insulated; this.wireIcon = wireIcon; this.rgba = rgba.clone();
        }
        short[] rgba() { return rgba.clone(); }
    }
    private static VanillaBlockAppearance.Unavailable gap(String detail) { return new VanillaBlockAppearance.Unavailable(detail); }
}
