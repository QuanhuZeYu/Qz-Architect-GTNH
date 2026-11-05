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

/** 精确265三种Filter、Chest/Super Buffer、Distributor及Regulator共用原矩阵资料；正式front决定选行。 */
@SideOnly(Side.CLIENT)
final class GregTechBufferTextures {
    private static final String AUTOMATION = "gregtech.common.tileentities.automation.", FILTER = AUTOMATION + "MTEFilter", TYPE = AUTOMATION + "MTETypeFilter", RECIPE = AUTOMATION + "MTERecipeFilter",
        CHEST = AUTOMATION + "MTEChestBuffer", SUPER = AUTOMATION + "MTESuperBuffer", DISTRIBUTOR = AUTOMATION + "MTEItemDistributor",
        REGULATOR = AUTOMATION + "MTERegulator",
        IMPLEMENTATIONS = "gregtech.api.metatileentity.implementations.", SPECIAL = IMPLEMENTATIONS + "MTESpecialFilter",
        FILTER_BASE = IMPLEMENTATIONS + "MTEFilterBase", BUFFER = IMPLEMENTATIONS + "MTEBuffer", TIERED = IMPLEMENTATIONS + "MTETieredMachineBlock",
        COMMON = "gregtech.api.metatileentity.CommonMetaTileEntity";
    private static final int OUTPUT = 0, RIGHT = 1, DOWN = 2, LEFT = 3, UP = 4, FRONT = 5;
    private static final Map<ForgeGregTechMachines.Definition, Model> MODELS = new WeakHashMap<>();
    private static long resourceRevision = Long.MIN_VALUE;
    private GregTechBufferTextures() {}

    static boolean matches(ForgeGregTechMachines.Definition definition) {
        Object prototype = definition.prototype();
        return prototype != null && supported(prototype.getClass().getName());
    }
    private static boolean supported(String type) { return FILTER.equals(type) || special(type) || CHEST.equals(type) || SUPER.equals(type) || DISTRIBUTOR.equals(type) || REGULATOR.equals(type); }
    private static int maximumTier(String type) { return CHEST.equals(type) ? 12 : 9; }
    private static boolean special(String type) { return TYPE.equals(type) || RECIPE.equals(type); }
    static synchronized IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition, int color, int facing) {
        if (!matches(definition) || definition.pipe) throw gap("不是已声明的精确Buffer族原型");
        if (color < -1 || color > 15 || facing < 0 || facing > 5) throw gap("Buffer族需要合法正式染色和六侧front");
        long revision = GregTechMachineResources.revision();
        if (resourceRevision != revision) { MODELS.clear(); resourceRevision = revision; }
        Model model = MODELS.get(definition);
        if (model == null) { model = new Model(definition.prototype(), revision); MODELS.put(definition, model); }
        Model fixed = model;
        return side -> fixed.layers(row(fixed.distributor, facing, side), color + 1, side);
    }
    /** Distributor独立两行；其余六族沿Buffer六行箭头，普通图集UV交共同Layer解释。 */
    private static int row(boolean distributor, int facing, int side) {
        if (facing < 0 || facing > 5 || side < 0 || side > 5) throw gap("Buffer族材质面超出六侧");
        if (distributor) return side == facing ? 0 : 1;
        if (side == facing) return FRONT;
        if ((side ^ 1) == facing) return OUTPUT;
        if (facing == 0) return UP;
        if (facing == 1) return DOWN;
        if (facing == 2) return side < 2 ? DOWN : side == 4 ? RIGHT : LEFT;
        if (facing == 3) return side < 2 ? UP : side == 4 ? LEFT : RIGHT;
        if (facing == 4) return side == 1 || side == 3 ? RIGHT : LEFT;
        return side == 1 || side == 3 ? LEFT : RIGHT;
    }
    private static final class Model {
        final Object[][][] textures;
        final boolean distributor;
        final long revision;
        final Map<Integer, List<GregTechMachineTextures.Layer>> layers = new HashMap<>();
        Model(Object prototype, long revision) {
            this.revision = revision;
            Class<?> type = prototype.getClass();
            distributor = DISTRIBUTOR.equals(type.getName());
            try {
                Field field = verify(type);
                int tier = type.getField("mTier").getByte(prototype);
                // 原Chest Buffer单独发布tier10..12；其它六族原型域仍到9。
                if (tier < 0 || tier > maximumTier(type.getName())) throw gap("Buffer族等级超出固定265已发布域");
                Object[][][] source = (Object[][][]) field.get(prototype);
                int rows = distributor ? 2 : 6;
                if (source == null || source.length != rows) throw gap("原Buffer族材质矩阵行数不符：" + rows);
                textures = new Object[source.length][][];
                for (int row = 0; row < source.length; row++) {
                    if (source[row] == null || source[row].length != 17) throw gap("原Buffer材质矩阵缺少17种染色");
                    textures[row] = new Object[source[row].length][];
                    // 原Distributor row0仅机壳＋族图标，row1在中间叠PIPE_OUT，绝不采用六行箭头结构。
                    int entries = distributor ? (row == 0 ? 2 : 3) : (row == OUTPUT || row == FRONT ? 2 : 3);
                    for (int color = 0; color < source[row].length; color++) {
                        if (source[row][color] == null || source[row][color].length != entries)
                            throw gap("原Buffer底纹/箭头/族图标层结构变化");
                        textures[row][color] = source[row][color].clone();
                    }
                }
            } catch (ReflectiveOperationException | SecurityException unavailable) { throw gap("265Buffer族外观ABI不可用：" + unavailable.getClass().getSimpleName()); }
        }
        synchronized List<GregTechMachineTextures.Layer> layers(int row, int color, int side) {
            if (row < 0 || row >= textures.length || color < 0 || color >= 17 || side < 0 || side > 5) throw gap("材质行、染色或worldside越界");
            if (revision != GregTechMachineResources.revision()) throw gap("图集或选项代次变化，等待Buffer族重编译");
            int key = (row * 17 + color) * 6 + side;
            List<GregTechMachineTextures.Layer> result = layers.get(key);
            if (result == null) {
                // 原tIcon和箭头Multi/Rendered资料交已有解码，glow、普通底面U、颜色和未知类型缺口均保留。
                result = GregTechMachineTextures.layers(textures[row][color], side);
                if (result.isEmpty()) throw gap("Buffer族原材质行没有可见层");
                if (revision != GregTechMachineResources.revision()) throw gap("Buffer族材质准备期间资源变化");
                layers.put(key, result);
            }
            return result;
        }
    }
    private static Field verify(Class<?> type) throws ReflectiveOperationException {
        boolean special = special(type.getName());
        if (!supported(type.getName())) throw gap("Buffer族未知派生类不在精确域");
        String[] ancestors = special ? new String[] {SPECIAL, FILTER_BASE, BUFFER, TIERED}
            : FILTER.equals(type.getName()) ? new String[] {FILTER_BASE, BUFFER, TIERED}
            : SUPER.equals(type.getName()) ? new String[] {CHEST, BUFFER, TIERED} : new String[] {BUFFER, TIERED};
        Class<?> current = type.getSuperclass();
        for (String ancestor : ancestors) {
            if (current == null || !ancestor.equals(current.getName())) throw gap("Buffer族精确继承闭包已变化");
            current = current.getSuperclass();
        }
        if (hasType(type, "gregtech.common.render.IMTERenderer") || hasType(type, "com.gtnewhorizon.structurelib.alignment.IAlignmentProvider"))
            throw gap("Buffer族声明额外几何或对齐能力");
        Field tier = type.getField("mTier"), textures = type.getField("mTextures");
        if (!TIERED.equals(tier.getDeclaringClass().getName()) || tier.getType() != byte.class || !immutableInstance(tier)
            || !TIERED.equals(textures.getDeclaringClass().getName()) || !immutableInstance(textures)) throw gap("Buffer族等级/材质不是原Tiered只读字段");
        Class<?> texture = Class.forName("gregtech.api.interfaces.ITexture", false, type.getClassLoader()), array = Array.newInstance(texture, 0).getClass();
        if (textures.getType() != Array.newInstance(texture, 0, 0, 0).getClass()) throw gap("Buffer族原材质字段数组类型变化");
        String textureOwner = DISTRIBUTOR.equals(type.getName()) ? DISTRIBUTOR : BUFFER;
        require(type, "getTexture", textureOwner, array, IGregTechTileEntity.class, ForgeDirection.class, ForgeDirection.class, int.class, boolean.class, boolean.class);
        require(type, "getTextureSet", textureOwner, Array.newInstance(texture, 0, 0, 0).getClass(), array);
        // 七个精确类各自声明族图标＋glow；只读原型已生成的final矩阵。
        require(type, "getOverlayIcon", type.getName(), texture);
        require(type, "isFacingValid", BUFFER, boolean.class, ForgeDirection.class);
        require(type, "renderInWorld", COMMON, boolean.class, ISBRWorldContext.class);
        require(type, "getCollisionBoundingBoxFromPool", COMMON, AxisAlignedBB.class, World.class, int.class, int.class, int.class);
        return textures;
    }
    private static boolean immutableInstance(Field field) { return Modifier.isFinal(field.getModifiers()) && !Modifier.isStatic(field.getModifiers()); }
    private static void require(Class<?> type, String name, String owner, Class<?> result, Class<?>... parameters) throws ReflectiveOperationException {
        Method method = type.getMethod(name, parameters);
        if (!owner.equals(method.getDeclaringClass().getName()) || method.getReturnType() != result) throw gap("Buffer族原材质声明变化：" + name);
    }
    private static boolean hasType(Class<?> type, String name) {
        if (type == null) return false;
        if (type.getName().equals(name) || hasType(type.getSuperclass(), name)) return true;
        for (Class<?> contract : type.getInterfaces()) if (hasType(contract, name)) return true;
        return false;
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason) { return new VanillaBlockAppearance.Unavailable("GT自动Buffer族外观：" + reason); }
}
