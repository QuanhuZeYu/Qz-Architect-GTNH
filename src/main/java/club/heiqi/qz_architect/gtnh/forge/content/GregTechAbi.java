package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** GT固定版本的反射入口：只解析符号，版本变化由构造期身份检查发现。 */
public final class GregTechAbi {
    private GregTechAbi() {}
    static Class<?> nativeClass(String name) throws ClassNotFoundException {
        return Class.forName(name, false, GregTechAbi.class.getClassLoader());
    }
    static Class<?> nativeClass(String name, ClassLoader loader) throws ClassNotFoundException {
        return Class.forName(name, false, loader);
    }
    /** 按 JVM 描述符解析单个虚方法。枚举 GT 叶类方法会在专服解析不相关的客户端贴图类型。 */
    static String virtualOwner(Class<?> type, String name, Class<?> result, Class<?>... arguments)
        throws ReflectiveOperationException {
        java.lang.invoke.MethodHandles.Lookup lookup = java.lang.invoke.MethodHandles.publicLookup();
        java.lang.invoke.MethodType signature = java.lang.invoke.MethodType.methodType(result, arguments);
        return lookup.revealDirect(lookup.findVirtual(type, name, signature)).getDeclaringClass().getName();
    }

    static Method method(Class<?> type, String name, String owner, Class<?> result, Class<?>... arguments)
        throws ReflectiveOperationException, IOException { return method(type, name, owner, result, false, arguments); }
    static Method staticMethod(Class<?> type, String name, String owner, Class<?> result, Class<?>... arguments)
        throws ReflectiveOperationException, IOException { return method(type, name, owner, result, true, arguments); }
    private static Method method(Class<?> type, String name, String owner, Class<?> result, boolean global, Class<?>... arguments)
        throws ReflectiveOperationException, IOException {
        Method method;
        try {
            method = type.getMethod(name, arguments);
        } catch (NoClassDefFoundError missing) {
            // 专服上的部分 GT 子类含客户端贴图签名。仅在无法枚举时按完整描述符核实继承来源。
            if (global || type.getName().equals(owner) || !owner.equals(virtualOwner(type, name, result, arguments))) {
                throw new IOException("GT方法所在类型不完整：" + type.getName() + "." + name, missing);
            }
            method = nativeClass(owner, type.getClassLoader()).getDeclaredMethod(name, arguments);
        }
        if (!owner.equals(method.getDeclaringClass().getName()) || method.getReturnType() != result
            || java.lang.reflect.Modifier.isStatic(method.getModifiers()) != global)
            throw new IOException("GT方法声明变化：" + name);
        return method;
    }
    /** 只在开发名不存在时采用SRG名，声明不符由同一解析入口报告。 */
    static Method mapped(Class<?> type, String name, String srg, String owner, Class<?> result, Class<?>... arguments)
        throws ReflectiveOperationException, IOException {
        try { return method(type, name, owner, result, arguments); }
        catch (NoSuchMethodException unavailable) { return method(type, srg, owner, result, arguments); }
    }
    static Field field(Class<?> type, String name, String owner, Class<?> valueType)
        throws ReflectiveOperationException, IOException { return field(type, name, owner, valueType, false); }
    static Field staticField(Class<?> type, String name, String owner, Class<?> valueType)
        throws ReflectiveOperationException, IOException { return field(type, name, owner, valueType, true); }
    private static Field field(Class<?> type, String name, String owner, Class<?> valueType, boolean global)
        throws ReflectiveOperationException, IOException {
        Field field = type.getField(name);
        if (!owner.equals(field.getDeclaringClass().getName()) || field.getType() != valueType
            || java.lang.reflect.Modifier.isStatic(field.getModifiers()) != global) throw new IOException("GT字段声明变化：" + name);
        return field;
    }
    /** 固定事实只能把预期ABI缺口保存成状态；已准入回调失败和程序错误保留完整异常链。 */
    public static Throwable expectedFailure(Throwable failure) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof java.lang.reflect.InvocationTargetException || cause instanceof RuntimeException)
                throw new IllegalStateException("GT固定事实准备时发生意外失败", failure);
        }
        return failure;
    }
    static club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap expectedGap(String context, Throwable failure) {
        expectedFailure(failure);
        club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap gap =
            new club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap(context);
        gap.initCause(failure);
        return gap;
    }
    static Object call(Method method, Object target, Object... arguments) throws IOException {
        try { return method.invoke(target, arguments); }
        catch (ReflectiveOperationException invalid) { throw new IOException("GT正常调用失败：" + method.getName(), invalid); }
    }
    static Object read(Field field, Object target) throws IOException {
        try { return field.get(target); }
        catch (IllegalAccessException invalid) { throw new IOException("GT固定事实不可读：" + field.getName(), invalid); }
    }
}
