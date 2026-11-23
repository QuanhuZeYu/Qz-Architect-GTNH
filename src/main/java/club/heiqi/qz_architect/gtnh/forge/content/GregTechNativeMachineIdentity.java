package club.heiqi.qz_architect.gtnh.forge.content;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

/** 注册原型名与原生克隆名分开；正式机器身份始终使用固定注册目录。 */
final class GregTechNativeMachineIdentity {
    private static final String ENGINE = "gregtech.common.tileentities.machines.multi.MTEUniversalChemicalFuelEngine";
    private static final String REGISTERED = "universalchemicalfuelengine";
    private GregTechNativeMachineIdentity() {}

    static String runtimeCanonical(int id, Object prototype, String registered) {
        if (id != 15535 || prototype == null || !ENGINE.equals(prototype.getClass().getName()) || !REGISTERED.equals(registered)) return registered;
        try {
            Class<?> type = prototype.getClass();
            Class<?> carrier = Class.forName("gregtech.api.interfaces.tileentity.IGregTechTileEntity", false, type.getClassLoader());
            Method clone = type.getMethod("newMetaEntity", carrier);
            int flags = clone.getModifiers();
            if (clone.getDeclaringClass() != type || !Modifier.isPublic(flags) || Modifier.isStatic(flags)
                || !"gregtech.api.interfaces.metatileentity.IMetaTileEntity".equals(clone.getReturnType().getName())) return registered;
            type.getConstructor(String.class);
            // GT5.09.54.265该叶newMetaEntity直接调用字符串构造器并固定传入main。
            // 其他id、类、注册名或方法ABI均不取得该克隆别名。
            return "main";
        } catch (ReflectiveOperationException | LinkageError unavailable) {
            return registered;
        }
    }

    static boolean matches(int id, Object prototype, Object actual, String registered, String observed) {
        if (prototype == null || actual == null || actual.getClass() != prototype.getClass()) return false;
        String expected = actual == prototype ? registered : runtimeCanonical(id, prototype, registered);
        return expected != null && expected.equals(observed);
    }
}
