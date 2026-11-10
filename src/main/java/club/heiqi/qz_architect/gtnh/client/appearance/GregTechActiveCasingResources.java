package club.heiqi.qz_architect.gtnh.client.appearance;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Objects;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;

/** 只追踪本族useOldCoils选项；公共图集、glow、底面修正继续消费MachineResources。 */
@SideOnly(Side.CLIENT)
public final class GregTechActiveCasingResources {
    private static Abi abi;
    private static State state;
    private static long revision;
    private static GregTechAtlasResources.Token failedProbeToken;
    private static boolean instanceRejected;
    private static Object rejectedInstance;
    private GregTechActiveCasingResources() {}
    public static void install() { GregTechMachineResources.install(); ensureInitialized(); }
    public static void publish() { observe(); }
    public static synchronized long revision() { ensureInitialized(); return revision; }
    /** 只消费已发布事实；宿主每tick先publish，查询不重复探测原生选项。 */
    static synchronized void requireAvailable() {
        ensureInitialized();
        if (state.unavailable != null) throw state.unavailable;
    }
    private static synchronized void ensureInitialized() {
        if (state == null) observe();
    }
    private static synchronized void observe() {
        GregTechAtlasResources.Token token = GregTechAtlasResources.token();
        // 符号缺口只随既有资源代次重探测，稳定失败不重复分配反射异常。
        if (failedProbeToken == token) return;
        try {
            if (abi == null) abi = new Abi();
            // ABI一经完整解析即保存；实例缺席不会触发下一tick重复解析。
            Object options = abi.render.get(null);
            if (options == null || options.getClass() != abi.type) {
                if (instanceRejected && rejectedInstance == options) return;
                instanceRejected = true;
                rejectedInstance = options;
                publishState(false, new ReflectiveOperationException(options == null
                    ? "render实例缺席" : "render实例类型变化：" + options.getClass().getName()));
                return;
            }
            boolean oldCoils = abi.oldCoils.getBoolean(options);
            instanceRejected = false;
            rejectedInstance = null;
            publishState(oldCoils, null);
        } catch (ReflectiveOperationException | SecurityException | LinkageError invalid) {
            failedProbeToken = token;
            instanceRejected = false;
            rejectedInstance = null;
            publishState(false, invalid);
        }
    }
    private static void publishState(boolean oldCoils, Throwable failure) {
        String problem = failure == null ? "" : "GT265旧线圈选项ABI不可用：" + failure.getClass().getSimpleName() + "；" + failure.getMessage();
        if (state == null || state.oldCoils != oldCoils || !Objects.equals(state.problem, problem)) {
            long nextRevision = Math.incrementExact(revision);
            state = new State(oldCoils, failure, problem);
            revision = nextRevision;
        }
    }
    private static final class State {
        final boolean oldCoils;
        final Throwable failure;
        final String problem;
        final VanillaBlockAppearance.Unavailable unavailable;
        State(boolean oldCoils, Throwable failure, String problem) {
            this.oldCoils = oldCoils;
            this.failure = failure;
            this.problem = problem;
            unavailable = failure == null ? null : new VanillaBlockAppearance.Unavailable(problem, failure);
        }
    }
    private static final class Abi {
        final Field render, oldCoils;
        final Class<?> type;
        Abi() throws ReflectiveOperationException {
            Class<?> client = Class.forName("gregtech.common.config.Client", false, GregTechActiveCasingResources.class.getClassLoader());
            Field render = client.getField("render");
            if (render.getDeclaringClass() != client || !Modifier.isStatic(render.getModifiers())) throw new ReflectiveOperationException("render声明不符");
            Class<?> type = Class.forName("gregtech.common.config.Client$Render", false, client.getClassLoader());
            Field oldCoils = type.getField("useOldCoils");
            if (render.getType() != type || oldCoils.getDeclaringClass() != type || oldCoils.getType() != boolean.class
                || Modifier.isStatic(oldCoils.getModifiers())) throw new ReflectiveOperationException("useOldCoils声明不符");
            this.render = render;
            this.type = type;
            this.oldCoils = oldCoils;
        }
    }
}
