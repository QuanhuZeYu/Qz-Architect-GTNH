package club.heiqi.qz_architect.gtnh.client.appearance;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.IntFunction;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.IIconContainer;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.render.ISBRWorldContext;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechJukeboxProfile;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechJukeboxBinding;

/** MIT；exact 五款唱片机标准 cube 的静态选层，沿既有自有 Layer 解释器生成网格。 */
@SideOnly(Side.CLIENT)
final class GregTechJukeboxTextures {
    private static final String ROOT = "gregtech.api.metatileentity.", BASIC = ROOT + "implementations.MTEBasicMachine",
        TANK = ROOT + "implementations.MTEBasicTank", TIERED = ROOT + "implementations.MTETieredMachineBlock",
        META = ROOT + "MetaTileEntity", COMMON = ROOT + "CommonMetaTileEntity";
    private GregTechJukeboxTextures() {}
    static boolean matches(ForgeGregTechMachines.Definition definition) {
        return definition != null && GregTechJukeboxBinding.supported(definition.prototype());
    }
    static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition, int color, int output) {
        if (!matches(definition) || definition.pipe) throw gap("不是已核 MTEBetterJukebox 标准单格原型");
        if (color < -1 || color > 15 || output < 0 || output > 5) throw gap("缺少合法正式染色或六侧输出面");
        int tier = verify(definition);
        long revision = GregTechMachineResources.revision();
        Object[][] casings = Textures.BlockIcons.MACHINE_CASINGS;
        if (casings == null || tier >= casings.length || casings[tier] == null || casings[tier].length != 17 || casings[tier][color + 1] == null)
            throw gap("原等级或染色机壳底纹缺失");
        // 一次准备固定六面；绘制取层没有分配，旧图集代次由闭包拒绝。
        List<List<GregTechMachineTextures.Layer>> faces = new ArrayList<>(6);
        for (int side = 0; side < 6; side++) {
            List<GregTechMachineTextures.Layer> layers = new ArrayList<>(
                GregTechMachineTextures.layers(new Object[] {casings[tier][color + 1]}, side));
            if (layers.isEmpty()) throw gap("唱片机机壳底纹不可见");
            IIconContainer overlay = side == output ? Textures.BlockIcons.OVERLAY_PIPE_OUT
                : side == 1 ? Textures.BlockIcons.OVERLAY_TOP_JUKEBOX : Textures.BlockIcons.OVERLAY_SIDE_JUKEBOX;
            // 原生 extFacing 查询对无 IAlignmentProvider 的本 MTE 返回 null，顶部沿普通面 UV。
            List<GregTechMachineTextures.Layer> front = GregTechMachineTextures.iconLayers(overlay, side, 0xFFFFFF, false);
            if (front.isEmpty()) throw gap("唱片机静态覆盖层不可见");
            layers.addAll(front); faces.add(Collections.unmodifiableList(layers));
        }
        if (revision != GregTechMachineResources.revision()) throw gap("准备期间图集或选项代次变化");
        List<List<GregTechMachineTextures.Layer>> prepared = Collections.unmodifiableList(faces);
        return side -> {
            if (side < 0 || side > 5) throw gap("材质面超出六侧");
            if (revision != GregTechMachineResources.revision()) throw gap("资源代次变化，等待唱片机材质重编译");
            return prepared.get(side);
        };
    }
    private static int verify(ForgeGregTechMachines.Definition definition) {
        Object prototype = definition.prototype(); Class<?> type = prototype.getClass();
        try {
            ClassLoader loader = type.getClassLoader(); Class<?> current = type;
            for (String owner : new String[] {GregTechJukeboxBinding.TYPE, BASIC, TANK, TIERED, META, COMMON}) {
                if (current == null || current != Class.forName(owner, false, loader)
                    || current != Class.forName(owner, false, GregTechJukeboxTextures.class.getClassLoader())) throw gap("精确继承或 classSpace 闭包变化");
                current = current.getSuperclass();
            }
            if (hasType(type, "gregtech.common.render.IMTERenderer") || hasType(type, "com.gtnewhorizon.structurelib.alignment.IAlignmentProvider"))
                throw gap("声明额外几何或对齐姿态");
            Field tierField = type.getField("mTier"); int modifiers = tierField.getModifiers();
            if (!TIERED.equals(tierField.getDeclaringClass().getName()) || tierField.getType() != byte.class
                || !Modifier.isPublic(modifiers) || !Modifier.isFinal(modifiers) || Modifier.isStatic(modifiers)) throw gap("等级不属已核 public final byte 能力");
            int tier = tierField.getByte(prototype);
            if (tier < 1 || tier > 5 || definition.id != GregTechJukeboxProfile.nativeId(tier)) throw gap("不属已核五款等级或注册身份");
            Method name = require(type, "getMetaName", COMMON, String.class);
            if (!GregTechJukeboxProfile.machine(tier).equals(name.invoke(prototype))) throw gap("原型命名与已核注册身份不符");
            Method baseType = require(type, "getTileEntityBaseType", TIERED, byte.class);
            if (((Byte) baseType.invoke(prototype)).intValue() != definition.baseType) throw gap("原载体 metadata 与 Definition 不符");
            Class<?> texture = Class.forName("gregtech.api.interfaces.ITexture", false, loader), array = Array.newInstance(texture, 0).getClass();
            require(type, "getTexture", GregTechJukeboxBinding.TYPE, array, IGregTechTileEntity.class, ForgeDirection.class,
                ForgeDirection.class, int.class, boolean.class, boolean.class);
            require(type, "getTextureSet", GregTechJukeboxBinding.TYPE, Array.newInstance(texture, 0, 0, 0).getClass(), array);
            require(type, "isFacingValid", BASIC, boolean.class, ForgeDirection.class);
            require(type, "showPipeFacing", BASIC, boolean.class);
            require(type, "renderInWorld", COMMON, boolean.class, ISBRWorldContext.class);
            require(type, "getCollisionBoundingBoxFromPool", COMMON, AxisAlignedBB.class, World.class, int.class, int.class, int.class);
            return tier;
        } catch (ReflectiveOperationException | SecurityException | LinkageError unavailable) {
            throw gap("265 标准 cube 材质 ABI 不可用：" + unavailable.getClass().getSimpleName());
        }
    }
    private static Method require(Class<?> type, String name, String owner, Class<?> result, Class<?>... parameters) throws ReflectiveOperationException {
        Method method = type.getMethod(name, parameters); int modifiers = method.getModifiers();
        if (!owner.equals(method.getDeclaringClass().getName()) || method.getReturnType() != result
            || !Modifier.isPublic(modifiers) || Modifier.isStatic(modifiers)) throw gap("公开材质声明变化：" + name);
        return method;
    }
    private static boolean hasType(Class<?> type, String name) {
        if (type == null) return false;
        if (name.equals(type.getName()) || hasType(type.getSuperclass(), name)) return true;
        for (Class<?> contract : type.getInterfaces()) if (hasType(contract, name)) return true;
        return false;
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason) { return new VanillaBlockAppearance.Unavailable("GT唱片机外观：" + reason); }
}
