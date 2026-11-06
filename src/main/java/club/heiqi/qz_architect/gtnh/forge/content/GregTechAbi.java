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
        throws ReflectiveOperationException, IOException {
        Method method = type.getMethod(name, arguments);
        int flags = method.getModifiers();
        if (!owner.equals(method.getDeclaringClass().getName()) || method.getReturnType() != result
            || !java.lang.reflect.Modifier.isPublic(flags) || java.lang.reflect.Modifier.isStatic(flags))
            throw new IOException("GT方法声明变化：" + name);
        return method;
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
