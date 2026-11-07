package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** GT固定版本的反射入口：只解析符号，版本变化由构造期身份检查发现。 */
final class GregTechAbi {
    private GregTechAbi() {}
    static Class<?> nativeClass(String name) throws ClassNotFoundException {
        return Class.forName(name, false, GregTechAbi.class.getClassLoader());
    }
    static Class<?> nativeClass(String name, ClassLoader loader) throws ClassNotFoundException {
        return Class.forName(name, false, loader);
    }
    static Method method(Class<?> type, String name, String owner, Class<?> result, Class<?>... arguments)
        throws ReflectiveOperationException, IOException { return method(type, name, owner, result, false, arguments); }
    static Method staticMethod(Class<?> type, String name, String owner, Class<?> result, Class<?>... arguments)
        throws ReflectiveOperationException, IOException { return method(type, name, owner, result, true, arguments); }
    private static Method method(Class<?> type, String name, String owner, Class<?> result, boolean global, Class<?>... arguments)
        throws ReflectiveOperationException, IOException {
        Method method = type.getMethod(name, arguments);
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
    static Object call(Method method, Object target, Object... arguments) throws IOException {
        try { return method.invoke(target, arguments); }
        catch (ReflectiveOperationException invalid) { throw new IOException("GT正常调用失败：" + method.getName(), invalid); }
    }
    static Object read(Field field, Object target) throws IOException {
        try { return field.get(target); }
        catch (IllegalAccessException invalid) { throw new IOException("GT固定事实不可读：" + field.getName(), invalid); }
    }
}
