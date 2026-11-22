package club.heiqi.qz_architect.gtnh.client.appearance;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.function.Function;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.render.ISBRWorldContext;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;

/** 标准 cube 的只读声明证明；此类只查 ABI 与字段，不执行原生材质或绘制回调。 */
@SideOnly(Side.CLIENT)
final class GregTechCubeAbi {
    private static final String COMMON = "gregtech.api.metatileentity.CommonMetaTileEntity";
    private final Function<String, VanillaBlockAppearance.Unavailable> gap;

    GregTechCubeAbi(Function<String, VanillaBlockAppearance.Unavailable> gap) { this.gap = gap; }

    Method method(Class<?> type, String name, String owner, Class<?> result, Class<?>... parameters)
        throws ReflectiveOperationException {
        Method method = type.getMethod(name, parameters);
        declaration(method, owner, result);
        return method;
    }

    void declaration(Method method, String owner, Class<?> result) {
        int flags = method.getModifiers();
        if (!owner.equals(method.getDeclaringClass().getName()) || method.getReturnType() != result
            || !Modifier.isPublic(flags) || Modifier.isStatic(flags))
            throw gap.apply("原生方法最近公开实例声明变化：" + method.getName() + "，需要" + owner);
    }

    Field immutableField(Class<?> type, String name, String owner, Class<?> value) throws ReflectiveOperationException {
        Field field = type.getField(name);
        if (!owner.equals(field.getDeclaringClass().getName()) || field.getType() != value || !immutableInstance(field))
            throw gap.apply("原生只读字段声明变化：" + name + "，需要" + owner);
        return field;
    }

    void parents(Class<?> type, String... owners) throws ReflectiveOperationException {
        Class<?> parent = type.getSuperclass();
        for (String owner : owners) {
            if (parent != Class.forName(owner, false, type.getClassLoader()))
                throw gap.apply("原型精确父链变化：" + owner);
            parent = parent.getSuperclass();
        }
    }

    void geometry(Class<?> type, boolean aligned) throws ReflectiveOperationException {
        if (hasType(type, "gregtech.common.render.IMTERenderer")
            || !aligned && hasType(type, "com.gtnewhorizon.structurelib.alignment.IAlignmentProvider"))
            throw gap.apply("原型声明额外几何或未表达的对齐能力：" + type.getName());
        cubeBody(type);
    }

    /** 控制器本体的标准绘制与碰撞证明；额外运行部件的准入由所属几何范围单独负责。 */
    void cubeBody(Class<?> type) throws ReflectiveOperationException {
        method(type, "renderInWorld", COMMON, boolean.class, ISBRWorldContext.class);
        method(type, "getCollisionBoundingBoxFromPool", COMMON, AxisAlignedBB.class, World.class, int.class, int.class, int.class);
    }

    /** rows、每格层数和可空规则归族；共同层验证17色并复制原矩阵。0允许空，-1要求至少一层。 */
    Object[][][] matrix(Object[][][] source, int rows, java.util.function.IntUnaryOperator counts) {
        if (source == null || source.length != rows) throw gap.apply("原型矩阵行数不符：" + rows);
        Object[][][] copy = new Object[rows][17][];
        for (int row = 0; row < rows; row++) {
            if (source[row] == null || source[row].length != 17) throw gap.apply("原型矩阵缺少17种染色");
            int count = counts.applyAsInt(row);
            for (int color = 0; color < 17; color++) {
                Object[] entries = source[row][color];
                if (count != 0) {
                    if (entries == null || (count < 0 ? entries.length == 0 : entries.length != count))
                        throw gap.apply("原型矩阵图层数变化，行：" + row);
                    for (Object entry : entries) if (entry == null) throw gap.apply("原型矩阵含空图层");
                }
                copy[row][color] = entries == null ? null : entries.clone();
            }
        }
        return copy;
    }

    static boolean immutableInstance(Field field) {
        int flags = field.getModifiers();
        return Modifier.isPublic(flags) && Modifier.isFinal(flags) && !Modifier.isStatic(flags);
    }

    static boolean hasType(Class<?> type, String name) {
        if (type == null) return false;
        if (type.getName().equals(name) || hasType(type.getSuperclass(), name)) return true;
        for (Class<?> contract : type.getInterfaces()) if (hasType(contract, name)) return true;
        return false;
    }
}
