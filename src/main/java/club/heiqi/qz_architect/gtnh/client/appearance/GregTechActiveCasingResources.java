package club.heiqi.qz_architect.gtnh.client.appearance;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;

/** 只追踪本族useOldCoils选项；公共图集、glow、底面修正继续消费MachineResources。 */
@SideOnly(Side.CLIENT)
public final class GregTechActiveCasingResources {
    private static Field render, oldCoils;
    private static Class<?> renderType;
    private static boolean known, previous;
    private static long revision;
    private GregTechActiveCasingResources() {}
    public static void install() { GregTechMachineResources.install(); observe(); }
    public static void publish() { observe(); }
    public static synchronized long revision() { observe(); return revision; }
    private static synchronized void observe() {
        try {
            if (render == null) {
                Class<?> client = Class.forName("gregtech.common.config.Client", false, GregTechActiveCasingResources.class.getClassLoader());
                render = client.getField("render");
                if (render.getDeclaringClass() != client || !Modifier.isStatic(render.getModifiers())) throw new ReflectiveOperationException("render声明不符");
                renderType = Class.forName("gregtech.common.config.Client$Render", false, client.getClassLoader());
                oldCoils = renderType.getField("useOldCoils");
                if (render.getType() != renderType || oldCoils.getDeclaringClass() != renderType || oldCoils.getType() != boolean.class
                    || Modifier.isStatic(oldCoils.getModifiers())) throw new ReflectiveOperationException("useOldCoils声明不符");
            }
            Object options = render.get(null);
            if (options == null || options.getClass() != renderType) throw new ReflectiveOperationException("render实例缺席或类型变化");
            boolean value = oldCoils.getBoolean(options);
            if (!known || value != previous) { known = true; previous = value; revision = Math.incrementExact(revision); }
        } catch (ReflectiveOperationException | SecurityException | LinkageError invalid) {
            throw new VanillaBlockAppearance.Unavailable("GT265旧线圈选项ABI不可用：" + invalid.getClass().getSimpleName());
        }
    }
}
