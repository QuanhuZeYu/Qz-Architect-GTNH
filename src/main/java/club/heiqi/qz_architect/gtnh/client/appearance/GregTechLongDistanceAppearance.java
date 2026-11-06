package club.heiqi.qz_architect.gtnh.client.appearance;

import java.lang.reflect.Array;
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
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.render.ISBRWorldContext;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;

/** MIT；两种长距端点的四行材质资料，网络发现和选中peer不参与图层。 */
@SideOnly(Side.CLIENT)
final class GregTechLongDistanceAppearance {
    private static final String DISTANCE = "gregtech.common.tileentities.machines.long_distance.", FLUID = DISTANCE + "MTELongDistancePipelineFluid", ITEM = DISTANCE + "MTELongDistancePipelineItem",
        BASE = DISTANCE + "MTELongDistancePipelineBase", IMPLEMENTATIONS = "gregtech.api.metatileentity.implementations.",
        NON_ELECTRIC = IMPLEMENTATIONS + "MTEBasicHullNonElectric", HULL = IMPLEMENTATIONS + "MTEBasicHull",
        TANK = IMPLEMENTATIONS + "MTEBasicTank", TIERED = IMPLEMENTATIONS + "MTETieredMachineBlock",
        META = "gregtech.api.metatileentity.MetaTileEntity", COMMON = "gregtech.api.metatileentity.CommonMetaTileEntity";
    private static final Map<ForgeGregTechMachines.Definition, Model> MODELS = new WeakHashMap<>();
    private static long resourceRevision = Long.MIN_VALUE;
    private GregTechLongDistanceAppearance() {}

    static boolean matches(ForgeGregTechMachines.Definition definition) {
        Object prototype = definition.prototype();
        return prototype != null && (FLUID.equals(prototype.getClass().getName()) && definition.id == 2700
            || ITEM.equals(prototype.getClass().getName()) && definition.id == 2701);
    }
    static synchronized IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition, int color, int facing) {
        if (!matches(definition) || definition.pipe) throw gap("不是精确型号匹配的长距端点原型");
        if (color < -1 || color > 15 || facing < 0 || facing > 5) throw gap("长距离端点缺少合法正式染色或六侧front");
        long revision = GregTechMachineResources.revision();
        if (resourceRevision != revision) { MODELS.clear(); resourceRevision = revision; }
        Model model = MODELS.get(definition);
        if (model == null) { model = new Model(definition.prototype(), revision); MODELS.put(definition, model); }
        Model fixed = model;
        // 成品型号、扳手朝向与喷漆是玩家外观输入；固定原型tier和矩阵只读，不观察网络或运行计数器。
        return side -> fixed.layers(row(facing, side), color + 1, side);
    }
    private static int row(int facing, int side) {
        if (facing < 0 || facing > 5 || side < 0 || side > 5) throw gap("长距离端点材质面超出六侧");
        if (side == facing) return 0;
        if (side == (facing ^ 1)) return 1;
        if (facing < 2) return 2;
        if (facing < 4) return side < 2 ? 2 : 3;
        return 3;
    }
    private static final class Model {
        final Object[][][] textures;
        final long revision;
        final Map<Integer, List<GregTechMachineTextures.Layer>> layers = new HashMap<>();
        Model(Object prototype, long revision) {
            this.revision = revision;
            try {
                Class<?> type = prototype.getClass();
                Field texturesField = verify(type);
                if (type.getField("mTier").getByte(prototype) != 1) throw gap("原长距端点不是固定tier1");
                Object[][][] source = (Object[][][]) texturesField.get(prototype);
                if (source == null || source.length != 4) throw gap("原长距离端点材质不是四行矩阵");
                textures = new Object[4][][];
                for (int row = 0; row < textures.length; row++) {
                    if (source[row] == null || source[row].length != 17) throw gap("原长距离端点材质缺少17种染色");
                    textures[row] = new Object[17][];
                    for (int color = 0; color < 17; color++) {
                        Object[] entries = source[row][color];
                        if (entries == null || entries.length != 2 || entries[0] == null || entries[1] == null)
                            throw gap("原长距离端点机壳和口层结构变化");
                        textures[row][color] = entries.clone();
                    }
                }
            } catch (ReflectiveOperationException | SecurityException unavailable) { throw gap("265长距离端点材质ABI不可用：" + unavailable.getClass().getSimpleName()); }
        }
        synchronized List<GregTechMachineTextures.Layer> layers(int row, int color, int side) {
            if (row < 0 || row >= textures.length || color < 0 || color >= 17 || side < 0 || side > 5) throw gap("长距离材质行/色/面越界");
            if (revision != GregTechMachineResources.revision()) throw gap("图集或选项代次变化，等待长距离端点重编译");
            int key = (row * 17 + color) * 6 + side;
            List<GregTechMachineTextures.Layer> result = layers.get(key);
            if (result == null) {
                // 原前/后基础口层及两种侧面glow组合已在final矩阵中，交现Layer统一解释RGB/UV/pass与选项。
                result = GregTechMachineTextures.layers(textures[row][color], side);
                if (result.isEmpty()) throw gap("长距离端点原材质行不可见");
                if (revision != GregTechMachineResources.revision()) throw gap("长距离端点材质准备期间资源变化");
                layers.put(key, result);
            }
            return result;
        }
    }
    private static Field verify(Class<?> type) throws ReflectiveOperationException {
        if (!FLUID.equals(type.getName()) && !ITEM.equals(type.getName())) throw gap("未知长距离端点子类不在精确域");
        Class<?> ancestor = type.getSuperclass();
        for (String expected : new String[] {BASE, NON_ELECTRIC, HULL, TANK, TIERED, META, COMMON}) {
            if (ancestor == null || !expected.equals(ancestor.getName())) throw gap("长距离端点精确继承闭包已变化");
            ancestor = ancestor.getSuperclass();
        }
        if (hasType(type, "gregtech.common.render.IMTERenderer") || hasType(type, "com.gtnewhorizon.structurelib.alignment.IAlignmentProvider"))
            throw gap("长距离端点声明额外几何或对齐能力");
        Field tier = type.getField("mTier"), textures = type.getField("mTextures");
        if (!TIERED.equals(tier.getDeclaringClass().getName()) || tier.getType() != byte.class || !immutableInstance(tier)
            || !TIERED.equals(textures.getDeclaringClass().getName()) || !immutableInstance(textures)) throw gap("长距离端点等级/材质不属原Tiered final实例字段");
        Class<?> texture = Class.forName("gregtech.api.interfaces.ITexture", false, type.getClassLoader()), array = Array.newInstance(texture, 0).getClass();
        if (textures.getType() != Array.newInstance(texture, 0, 0, 0).getClass()) throw gap("长距离端点原材质字段数组类型变化");
        require(type, "getTexture", BASE, array, IGregTechTileEntity.class, ForgeDirection.class, ForgeDirection.class, int.class, boolean.class, boolean.class);
        require(type, "getTextureSet", BASE, Array.newInstance(texture, 0, 0, 0).getClass(), array);
        require(type, "getTextureOverlays", type.getName(), array);
        require(type, "isFacingValid", HULL, boolean.class, ForgeDirection.class);
        require(type, "renderInWorld", COMMON, boolean.class, ISBRWorldContext.class);
        require(type, "getCollisionBoundingBoxFromPool", COMMON, AxisAlignedBB.class, World.class, int.class, int.class, int.class);
        return textures;
    }
    private static boolean immutableInstance(Field field) { return Modifier.isFinal(field.getModifiers()) && !Modifier.isStatic(field.getModifiers()); }
    private static void require(Class<?> type, String name, String owner, Class<?> result, Class<?>... parameters) throws ReflectiveOperationException {
        Method method = type.getMethod(name, parameters);
        if (!owner.equals(method.getDeclaringClass().getName()) || method.getReturnType() != result) throw gap("长距离端点材质声明变化：" + name);
    }
    private static boolean hasType(Class<?> type, String name) {
        if (type == null) return false;
        if (type.getName().equals(name) || hasType(type.getSuperclass(), name)) return true;
        for (Class<?> contract : type.getInterfaces()) if (hasType(contract, name)) return true;
        return false;
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason) { return new VanillaBlockAppearance.Unavailable("GT长距离端点外观：" + reason); }
}
