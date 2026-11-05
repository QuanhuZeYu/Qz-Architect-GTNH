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
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;

/** 两个精确能源模式原型的矩阵资料；Wet按共同工作许可，GT++按活动状态选原行。 */
@SideOnly(Side.CLIENT)
final class GregTechEnergyModeTextures {
    private static final String IMPLEMENTATIONS = "gregtech.api.metatileentity.implementations.", WET = IMPLEMENTATIONS + "MTEWetTransformer",
        TRANSFORMER = IMPLEMENTATIONS + "MTETransformer", TIERED = IMPLEMENTATIONS + "MTETieredMachineBlock",
        BUFFER = "gtPlusPlus.xmod.gregtech.common.tileentities.storage.MTEEnergyBuffer",
        COMMON = "gregtech.api.metatileentity.CommonMetaTileEntity";
    private static final Map<ForgeGregTechMachines.Definition, Model> MODELS = new WeakHashMap<>();
    private static long resourceRevision = Long.MIN_VALUE;
    private GregTechEnergyModeTextures() {}

    static boolean matches(ForgeGregTechMachines.Definition definition) {
        Object prototype = definition.prototype();
        return prototype != null && supported(prototype.getClass().getName());
    }
    private static boolean supported(String type) { return WET.equals(type) || BUFFER.equals(type); }
    static synchronized IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition,
        SemanticValue state, int color, int facing) {
        if (!matches(definition) || definition.pipe) throw gap("不是精确WetTransformer或GT++ EnergyBuffer原型");
        if (color < -1 || color > 15 || facing < 0 || facing > 5) throw gap("能源模式机器缺少合法正式染色或六侧front");
        long revision = GregTechMachineResources.revision();
        if (resourceRevision != revision) { MODELS.clear(); resourceRevision = revision; }
        Model model = MODELS.get(definition);
        if (model == null) { model = new Model(definition.prototype(), revision); MODELS.put(definition, model); }
        Model fixed = model;
        boolean mode;
        if (fixed.wet) {
            SemanticValue work = SemanticFields.get(state, "work_allowed");
            if (work != null && work.type != SemanticValue.Type.BOOLEAN) throw gap("Wet工作许可不是正式BOOLEAN");
            // Base读缺席mWorks为false再取反，工作许可缺省true；half_mode与mActive不影响Wet贴图。
            mode = work == null || SemanticFields.flag(state, "work_allowed");
        } else {
            SemanticValue active = SemanticFields.get(SemanticFields.get(state, "properties"), "mActive");
            if (active != null && (active.type != SemanticValue.Type.BYTE || active.bits() < 0 || active.bits() > 1))
                throw gap("GT++来源mActive不是0/1 BYTE");
            mode = active != null && active.bits() != 0;
        }
        return side -> fixed.layers(row(fixed.wet, mode, facing, side), color + 1, side);
    }
    private static int row(boolean wet, boolean mode, int facing, int side) {
        if (facing < 0 || facing > 5 || side < 0 || side > 5) throw gap("能源模式材质面超出六侧");
        if (wet) return Math.min(2, side) + (side == facing ? 3 : 0) + (mode ? 0 : 6);
        return (mode ? 5 : 0) + (side == facing ? 0 : side == (facing ^ 1) ? 1 : side == 0 ? 2 : side == 1 ? 3 : 4);
    }
    private static final class Model {
        final boolean wet;
        final long revision;
        final Object[][][] textures;
        final Map<Integer, List<GregTechMachineTextures.Layer>> layers = new HashMap<>();
        Model(Object prototype, long revision) {
            this.revision = revision;
            Class<?> type = prototype.getClass(); wet = WET.equals(type.getName());
            try {
                Field field = verify(type);
                int tier = type.getField("mTier").getByte(prototype);
                if (tier < 0 || tier > (wet ? 13 : 9)) throw gap("能源模式等级超出原已发布域");
                Object[][][] source = (Object[][][]) field.get(prototype);
                int rows = wet ? 12 : 10;
                if (source == null || source.length != rows) throw gap("原能源模式矩阵行数不符：" + rows);
                textures = new Object[rows][][];
                for (int row = 0; row < rows; row++) {
                    if (source[row] == null || source[row].length != 17) throw gap("原能源模式矩阵缺少17种染色");
                    textures[row] = new Object[17][];
                    for (int color = 0; color < 17; color++) {
                        Object[] entries = source[row][color];
                        if (entries == null || entries.length != 2 || entries[0] == null || entries[1] == null)
                            throw gap("原能源模式机壳和口层结构不符");
                        textures[row][color] = entries.clone();
                    }
                }
            } catch (ReflectiveOperationException | SecurityException unavailable) { throw gap("265能源模式材质ABI不可用：" + unavailable.getClass().getSimpleName()); }
        }
        synchronized List<GregTechMachineTextures.Layer> layers(int row, int color, int side) {
            if (row < 0 || row >= textures.length || color < 0 || color >= 17 || side < 0 || side > 5) throw gap("能源模式材质行/色/面越界");
            if (revision != GregTechMachineResources.revision()) throw gap("图集或选项代次变化，等待能源模式重编译");
            int key = (row * 17 + color) * 6 + side;
            List<GregTechMachineTextures.Layer> result = layers.get(key);
            if (result == null) {
                // 原静态图标和容器交共同Layer解释，保留RGB/overlay/glow/底面U；不调用原材质方法。
                result = GregTechMachineTextures.layers(textures[row][color], side);
                if (result.isEmpty()) throw gap("能源模式原材质行没有可见层");
                if (revision != GregTechMachineResources.revision()) throw gap("能源模式材质准备期间资源变化");
                layers.put(key, result);
            }
            return result;
        }
    }
    private static Field verify(Class<?> type) throws ReflectiveOperationException {
        if (!supported(type.getName())) throw gap("能源模式未知子类不在精确域");
        boolean wet = WET.equals(type.getName());
        String[] ancestors = wet ? new String[] {TRANSFORMER, TIERED} : new String[] {TIERED};
        Class<?> ancestor = type.getSuperclass();
        for (String expected : ancestors) {
            if (ancestor == null || !expected.equals(ancestor.getName())) throw gap("能源模式精确继承闭包已变化");
            ancestor = ancestor.getSuperclass();
        }
        if (hasType(type, "gregtech.common.render.IMTERenderer") || hasType(type, "com.gtnewhorizon.structurelib.alignment.IAlignmentProvider"))
            throw gap("能源模式原型声明额外几何或对齐能力");
        Field tier = type.getField("mTier"), textures = type.getField("mTextures");
        if (!TIERED.equals(tier.getDeclaringClass().getName()) || tier.getType() != byte.class || !immutableInstance(tier)
            || !TIERED.equals(textures.getDeclaringClass().getName()) || !immutableInstance(textures)) throw gap("能源模式等级/材质不属原Tiered final实例字段");
        Class<?> texture = Class.forName("gregtech.api.interfaces.ITexture", false, type.getClassLoader()), array = Array.newInstance(texture, 0).getClass();
        if (textures.getType() != Array.newInstance(texture, 0, 0, 0).getClass()) throw gap("能源模式原材质字段数组类型变化");
        String textureOwner = wet ? TRANSFORMER : BUFFER;
        require(type, "getTexture", textureOwner, array, IGregTechTileEntity.class, ForgeDirection.class, ForgeDirection.class, int.class, boolean.class, boolean.class);
        require(type, "getTextureSet", type.getName(), Array.newInstance(texture, 0, 0, 0).getClass(), array);
        require(type, "isFacingValid", textureOwner, boolean.class, ForgeDirection.class);
        if (!wet) for (String face : new String[] {"Front", "Back", "Bottom", "Top", "Sides"}) {
            require(type, "get" + face, BUFFER, array, byte.class);
            require(type, "get" + face + "Active", BUFFER, array, byte.class);
        }
        require(type, "renderInWorld", COMMON, boolean.class, ISBRWorldContext.class);
        require(type, "getCollisionBoundingBoxFromPool", COMMON, AxisAlignedBB.class, World.class, int.class, int.class, int.class);
        return textures;
    }
    private static boolean immutableInstance(Field field) { return Modifier.isFinal(field.getModifiers()) && !Modifier.isStatic(field.getModifiers()); }
    private static void require(Class<?> type, String name, String owner, Class<?> result, Class<?>... parameters) throws ReflectiveOperationException {
        Method method = type.getMethod(name, parameters);
        if (!owner.equals(method.getDeclaringClass().getName()) || method.getReturnType() != result) throw gap("能源模式材质声明变化：" + name);
    }
    private static boolean hasType(Class<?> type, String name) {
        if (type == null) return false;
        if (type.getName().equals(name) || hasType(type.getSuperclass(), name)) return true;
        for (Class<?> contract : type.getInterfaces()) if (hasType(contract, name)) return true;
        return false;
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason) { return new VanillaBlockAppearance.Unavailable("GT能源模式外观：" + reason); }
}
