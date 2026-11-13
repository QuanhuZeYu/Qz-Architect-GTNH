package club.heiqi.qz_architect.gtnh.testing;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.InvocationTargetException;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Properties;
import java.util.Set;
import net.minecraft.launchwrapper.Launch;
import net.minecraft.launchwrapper.LaunchClassLoader;

/** 真实 Forge 注册表测试的隔离承载；scenario 与目标代码共同由 LaunchClassLoader 加载。 */
public final class ForgeTestRuntime {
    private ForgeTestRuntime() {}

    /** 调用 scenario 的公开静态无参方法；scenario 可声明为测试文件内的 public static 嵌套类。 */
    public static synchronized void run(Class<?> scenario, String method) throws Exception {
        Thread thread = Thread.currentThread();
        ClassLoader previousContext = thread.getContextClassLoader();
        LaunchClassLoader previousLaunch = Launch.classLoader;
        try (LaunchClassLoader loader = new LaunchClassLoader(classpath(scenario.getClassLoader(), previousContext))) {
            Launch.classLoader = loader;
            thread.setContextClassLoader(loader);
            try {
                initialize(loader);
                Class.forName(scenario.getName(), true, loader).getMethod(method).invoke(null);
            } catch (InvocationTargetException failure) {
                Throwable cause = failure.getCause();
                if (cause instanceof Exception) throw (Exception) cause;
                if (cause instanceof Error) throw (Error) cause;
                throw new AssertionError(cause);
            } finally {
                thread.setContextClassLoader(previousContext);
                Launch.classLoader = previousLaunch;
            }
        }
    }

    private static URL[] classpath(ClassLoader scenario, ClassLoader context) throws IOException {
        Set<URL> urls = new LinkedHashSet<URL>();
        collect(scenario, urls);
        collect(context, urls);
        // 新版 worker 可直接使用 AppClassLoader；其实际启动路径由 java.class.path 提供。
        for (String entry : System.getProperty("java.class.path", "").split(File.pathSeparator)) {
            if (!entry.isEmpty()) urls.add(new File(entry).toURI().toURL());
        }
        if (urls.isEmpty()) throw new IllegalStateException("测试 worker 未提供可用的 classpath");
        return urls.toArray(new URL[urls.size()]);
    }

    private static void collect(ClassLoader loader, Set<URL> urls) {
        for (ClassLoader current = loader; current != null; current = current.getParent()) {
            if (current instanceof URLClassLoader) {
                for (URL url : ((URLClassLoader) current).getURLs()) urls.add(url);
            }
        }
    }

    private static void initialize(LaunchClassLoader loader) throws Exception {
        // 原 Loader 构造器把自身 classloader 转为 LaunchClassLoader，仅赋 Launch 静态字段不足以初始化。
        Properties version = new Properties();
        try (InputStream input = loader.getResourceAsStream("fmlversion.properties")) {
            if (input == null) throw new IOException("测试 classpath 缺少 FML 版本资料");
            version.load(input);
        }
        Object[] data = new Object[] {
            version.getProperty("fmlbuild.major.number"), version.getProperty("fmlbuild.minor.number"),
            version.getProperty("fmlbuild.revision.number"), version.getProperty("fmlbuild.build.number"),
            version.getProperty("fmlbuild.mcversion"), version.getProperty("fmlbuild.mcpversion"),
            new File(System.getProperty("user.dir")), new ArrayList<String>()
        };
        loader.loadClass("cpw.mods.fml.common.Loader").getMethod("injectData", Object[].class)
            .invoke(null, (Object) data);
        // FluidRegistry 的原生静态初始化依赖已注册的 Blocks.water / lava。
        loader.loadClass("net.minecraft.init.Bootstrap").getMethod("func_151354_b").invoke(null);
    }
}
