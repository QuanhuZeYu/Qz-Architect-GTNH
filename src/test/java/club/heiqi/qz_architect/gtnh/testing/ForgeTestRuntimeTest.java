package club.heiqi.qz_architect.gtnh.testing;

import static org.junit.Assert.*;

import java.io.IOException;
import net.minecraft.launchwrapper.Launch;
import net.minecraft.launchwrapper.LaunchClassLoader;
import org.junit.Test;

public class ForgeTestRuntimeTest {
    @Test public void restoresReferencesAndPreservesScenarioFailures() throws Exception {
        Thread thread = Thread.currentThread();
        ClassLoader context = thread.getContextClassLoader();
        LaunchClassLoader launch = Launch.classLoader;
        try {
            try {
                ForgeTestRuntime.run(Scenario.class, "success");
            } finally {
                assertSame("成功后恢复线程 context", context, thread.getContextClassLoader());
                assertSame("成功后恢复 Launch", launch, Launch.classLoader);
            }

            try {
                IOException failure = assertThrows(IOException.class,
                    () -> ForgeTestRuntime.run(Scenario.class, "ioFailure"));
                assertSame(IOException.class, failure.getClass());
                assertEquals("场景读取失败", failure.getMessage());
                assertNotNull(failure.getCause());
                assertSame(IllegalArgumentException.class, failure.getCause().getClass());
                assertEquals("原始资料无效", failure.getCause().getMessage());
            } finally {
                assertSame("IOException 后恢复线程 context", context, thread.getContextClassLoader());
                assertSame("IOException 后恢复 Launch", launch, Launch.classLoader);
            }

            try {
                AssertionError failure = assertThrows(AssertionError.class,
                    () -> ForgeTestRuntime.run(Scenario.class, "errorFailure"));
                assertSame(AssertionError.class, failure.getClass());
                assertEquals("场景断言失败", failure.getMessage());
            } finally {
                assertSame("Error 后恢复线程 context", context, thread.getContextClassLoader());
                assertSame("Error 后恢复 Launch", launch, Launch.classLoader);
            }
        } finally {
            thread.setContextClassLoader(context);
            Launch.classLoader = launch;
        }
    }

    public static class Scenario {
        public static void success() {
            assertSame(Scenario.class.getClassLoader(), Thread.currentThread().getContextClassLoader());
            assertSame(Launch.classLoader, Thread.currentThread().getContextClassLoader());
        }

        public static void ioFailure() throws IOException {
            throw new IOException("场景读取失败", new IllegalArgumentException("原始资料无效"));
        }

        public static void errorFailure() {
            throw new AssertionError("场景断言失败");
        }
    }
}
