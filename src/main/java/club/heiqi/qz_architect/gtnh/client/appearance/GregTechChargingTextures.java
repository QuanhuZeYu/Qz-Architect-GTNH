package club.heiqi.qz_architect.gtnh.client.appearance;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.IntFunction;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.render.ISBRWorldContext;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechChargingBinding;

/** 265电池箱与充电器的两行原型材质由自有cube消费；槽数对应的输出口保留原型差异。 */
@SideOnly(Side.CLIENT)
final class GregTechChargingTextures {
    private static final String CHARGER = "gregtech.common.tileentities.machines.basic.MTECharger",
        TURBO = "gregtech.common.tileentities.machines.basic.MTETurboCharger",
        BUFFER = GregTechChargingBinding.BUFFER,
        TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock",
        COMMON = "gregtech.api.metatileentity.CommonMetaTileEntity";
    private static final Map<ForgeGregTechMachines.Definition, Model> MODELS = new WeakHashMap<>();
    private static long resourceRevision = Long.MIN_VALUE;

    private GregTechChargingTextures() {}

    static boolean matches(ForgeGregTechMachines.Definition definition) {
        if (definition == null || definition.pipe || !GregTechChargingBinding.supported(definition.prototype())) return false;
        String name = definition.prototype().getClass().getName();
        return BUFFER.equals(name) || CHARGER.equals(name) || TURBO.equals(name);
    }

    static synchronized IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition,
        int color, int facing) {
        if (!matches(definition) || color < -1 || color > 15 || facing < 0 || facing > 5)
            throw gap("缺少精确电池设备身份、正式染色或六侧front");
        final int tier;
        try { tier = GregTechChargingBinding.requireAppearance(definition); }
        catch (IOException unavailable) { throw gap(unavailable.getMessage()); }
        long revision = GregTechMachineResources.revision();
        if (resourceRevision != revision) { MODELS.clear(); resourceRevision = revision; }
        Model model = MODELS.get(definition);
        if (model == null) { model = new Model(definition.prototype(), tier, revision); MODELS.put(definition, model); }
        if (model.tier != tier) throw gap("固定原型等级变化");
        Model fixed = model;
        return side -> fixed.layers(side == facing ? 1 : 0, color + 1, side);
    }

    private static final class Model {
        final int tier;
        final long revision;
        final Object[][][] textures;
        final Map<Integer, List<GregTechMachineTextures.Layer>> layers = new HashMap<>();

        Model(Object prototype, int tier, long revision) {
            this.tier = tier; this.revision = revision;
            try {
                Class<?> type = prototype.getClass();
                Field field = verify(type);
                if (type.getField("mTier").getByte(prototype) != tier) throw gap("所属Binding与原型等级不符");
                Object[][][] source = (Object[][][]) field.get(prototype);
                if (source == null || source.length != 2) throw gap("原型材质缺少两行");
                textures = new Object[2][17][];
                for (int row = 0; row < 2; row++) {
                    if (source[row] == null || source[row].length != 17) throw gap("原型材质缺少17种染色");
                    for (int color = 0; color < 17; color++) {
                        Object[] entries = source[row][color];
                        if (entries == null || entries.length != row + 1) throw gap("原型机壳或正面输出口层数变化");
                        for (Object entry : entries) if (entry == null) throw gap("原型机壳或输出口资源缺席");
                        textures[row][color] = entries.clone();
                    }
                }
            } catch (ReflectiveOperationException | SecurityException | LinkageError unavailable) {
                throw gap("原型材质ABI不可用：" + unavailable.getClass().getSimpleName());
            }
        }

        synchronized List<GregTechMachineTextures.Layer> layers(int row, int color, int side) {
            if (row < 0 || row > 1 || color < 0 || color > 16 || side < 0 || side > 5) throw gap("材质行、染色或面越界");
            if (revision != GregTechMachineResources.revision()) throw gap("资源代次变化，等待电池设备重编译");
            int key = (row * 17 + color) * 6 + side;
            List<GregTechMachineTextures.Layer> result = layers.get(key);
            if (result == null) {
                result = GregTechMachineTextures.layers(textures[row][color], side);
                layers.put(key, result);
            }
            return result;
        }
    }

    private static Field verify(Class<?> type) throws ReflectiveOperationException {
        String name = type.getName();
        if (!BUFFER.equals(name) && !CHARGER.equals(name) && !TURBO.equals(name)) throw gap("原型不在精确电池设备类内");
        String[] chain = TURBO.equals(name) ? new String[] {CHARGER, BUFFER, TIERED}
            : CHARGER.equals(name) ? new String[] {BUFFER, TIERED} : new String[] {TIERED};
        Class<?> parent = type.getSuperclass();
        for (String expected : chain) {
            if (parent != Class.forName(expected, false, type.getClassLoader())) throw gap("原型继承闭包变化");
            parent = parent.getSuperclass();
        }
        if (hasType(type, "gregtech.common.render.IMTERenderer") || hasType(type, "com.gtnewhorizon.structurelib.alignment.IAlignmentProvider"))
            throw gap("原型声明额外几何或对齐能力");
        Field tier = type.getField("mTier"), textures = type.getField("mTextures");
        if (!TIERED.equals(tier.getDeclaringClass().getName()) || tier.getType() != byte.class || !immutableInstance(tier)
            || !TIERED.equals(textures.getDeclaringClass().getName()) || textures.getType() != ITexture[][][].class || !immutableInstance(textures))
            throw gap("原型等级或材质不属Tiered final实例字段");
        require(type, "getTexture", BUFFER, ITexture[].class, IGregTechTileEntity.class, ForgeDirection.class, ForgeDirection.class, int.class, boolean.class, boolean.class);
        require(type, "getTextureSet", TURBO.equals(name) ? TURBO : BUFFER, ITexture[][][].class, ITexture[].class);
        require(type, "renderInWorld", COMMON, boolean.class, ISBRWorldContext.class);
        require(type, "getCollisionBoundingBoxFromPool", COMMON, AxisAlignedBB.class, World.class, int.class, int.class, int.class);
        return textures;
    }

    private static boolean immutableInstance(Field field) {
        int flags = field.getModifiers();
        return Modifier.isPublic(flags) && Modifier.isFinal(flags) && !Modifier.isStatic(flags);
    }

    private static void require(Class<?> type, String name, String expected, Class<?> result, Class<?>... parameters) throws ReflectiveOperationException {
        Method method = type.getMethod(name, parameters);
        int flags = method.getModifiers();
        if (!expected.equals(method.getDeclaringClass().getName()) || method.getReturnType() != result || !Modifier.isPublic(flags) || Modifier.isStatic(flags))
            throw gap("原生材质或几何最近声明变化：" + name);
    }

    private static boolean hasType(Class<?> type, String name) {
        if (type == null) return false;
        if (type.getName().equals(name) || hasType(type.getSuperclass(), name)) return true;
        for (Class<?> contract : type.getInterfaces()) if (hasType(contract, name)) return true;
        return false;
    }

    private static VanillaBlockAppearance.Unavailable gap(String reason) {
        return new VanillaBlockAppearance.Unavailable("GT电池设备外观：" + reason);
    }
}
