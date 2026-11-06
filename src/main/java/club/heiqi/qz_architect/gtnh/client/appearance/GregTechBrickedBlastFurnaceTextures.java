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
import gregtech.api.interfaces.IIconContainer;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.render.ISBRWorldContext;
import gregtech.api.render.TextureFactory;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAlignmentProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechBrickedBlastFurnaceProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaState;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechBrickedBlastFurnaceBinding;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 原始砖高炉静止砖壳与前口；图标资料经自有Layer/Pose解析，不调用原纹理或renderer。 */
@SideOnly(Side.CLIENT)
public final class GregTechBrickedBlastFurnaceTextures {
    private static final String TYPE = "gregtech.common.tileentities.machines.multi.MTEBrickedBlastFurnace",
        COMMON = "gregtech.api.metatileentity.CommonMetaTileEntity";
    private GregTechBrickedBlastFurnaceTextures() {}
    public static boolean matches(ForgeGregTechMachines.Definition definition) { return definition != null && !definition.pipe && GregTechBrickedBlastFurnaceBinding.supported(definition.prototype()); }
    public static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition, SemanticValue state, int color, int facing, ForgeBlockContent source) {
        if (!matches(definition) || color < -1 || color > 15 || facing < 2 || facing > 5 || !GregTechMetaState.SIDES.get(facing).equals(SemanticFields.text(state, "facing"))) throw gap("砖高炉缺少合法正式染色或水平front");
        String invalid = GregTechBrickedBlastFurnaceProfile.INSTANCE.validate(GregTechMetaProfiles.values(state, GregTechBrickedBlastFurnaceProfile.ID), state);
        if (!invalid.isEmpty()) throw gap(invalid);
        final long revision = GregTechMachineResources.revision(); final Object background, front, glow;
        try {
            GregTechBrickedBlastFurnaceBinding.requireAppearance(definition); requireAbi(definition.prototype().getClass());
            background = TextureFactory.of(icon("MACHINE_CASING_DENSEBRICKS"));
            front = TextureFactory.builder().addIcon(icon("MACHINE_CASING_BRICKEDBLASTFURNACE_INACTIVE")).extFacing().build();
            glow = TextureFactory.builder().addIcon(icon("MACHINE_CASING_BRICKEDBLASTFURNACE_INACTIVE_GLOW")).extFacing().glow().build();
        } catch (ReflectiveOperationException | IOException | LinkageError unavailable) { throw gap("砖高炉静态材质事实不可用：" + unavailable.getClass().getSimpleName()); }
        // 临时UV姿态只由共同front导出；不新增Alignment目标、旋转或镜像存储。
        final GregTechMachineTextures.Pose pose = new GregTechMachineTextures.Pose(GregTechAlignmentProfile.pose(GregTechMetaState.SIDES.get(facing), "up", false));
        if (revision != GregTechMachineResources.revision()) throw gap("砖高炉材质准备期间资源代次变化");
        return side -> {
            if (side < 0 || side > 5 || revision != GregTechMachineResources.revision()) throw gap("砖高炉资源代次或面已变化，等待重编译");
            List<GregTechMachineTextures.Layer> layers = new ArrayList<>(GregTechMachineTextures.layers(new Object[] {background}, side, pose));
            if (layers.isEmpty()) throw gap("砖高炉致密砖背景不可见");
            // 原砖纹不调制color；可选glow缺席或关闭由现有Layer解释器省略。
            if (side == facing) layers.addAll(GregTechMachineTextures.layers(new Object[] {front, glow}, side, pose));
            if (revision != GregTechMachineResources.revision()) throw gap("砖高炉图层准备期间资源代次变化");
            return Collections.unmodifiableList(layers);
        };
    }
    private static IIconContainer icon(String name) throws ReflectiveOperationException {
        Field field = Textures.BlockIcons.class.getField(name); int flags = field.getModifiers(); Object value = field.get(null);
        if (field.getDeclaringClass() != Textures.BlockIcons.class || field.getType() != IIconContainer.class || !Modifier.isPublic(flags) || !Modifier.isStatic(flags) || !Modifier.isFinal(flags) || !(value instanceof IIconContainer)) throw gap("砖高炉原注册图标声明变化：" + name);
        return (IIconContainer) value;
    }
    private static void requireAbi(Class<?> type) throws ReflectiveOperationException {
        owner(type.getMethod("getTexture", IGregTechTileEntity.class, ForgeDirection.class, ForgeDirection.class, int.class, boolean.class, boolean.class), TYPE, ITexture[].class);
        owner(type.getMethod("getCasingTexture"), TYPE, ITexture.class);
        owner(type.getMethod("renderInWorld", ISBRWorldContext.class), COMMON, boolean.class);
        owner(type.getMethod("getCollisionBoundingBoxFromPool", World.class, int.class, int.class, int.class), COMMON, AxisAlignedBB.class);
    }
    private static void owner(Method method, String expected, Class<?> result) {
        int flags = method.getModifiers();
        if (!expected.equals(method.getDeclaringClass().getName()) || method.getReturnType() != result || !Modifier.isPublic(flags) || Modifier.isStatic(flags)) throw gap("砖高炉静态材质最近声明变化：" + method.getName());
    }
    private static VanillaBlockAppearance.Unavailable gap(String detail) { return new VanillaBlockAppearance.Unavailable(detail); }
}
