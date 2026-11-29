package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.Objects;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap;

/** 同用途固定事实的不可变准备结果；只保存成功值或预期缺口，现场复核仍归所属事实。 */
final class GregTechPreparedFacts<T> {
    @FunctionalInterface
    interface Factory<T> {
        T prepare() throws ReflectiveOperationException, IOException;
    }

    @FunctionalInterface
    interface Derivation<S, T> {
        T prepare(S source) throws ReflectiveOperationException, IOException;
    }

    private final T value;
    private final String problem;

    private GregTechPreparedFacts(T value, String problem) {
        this.value = value;
        this.problem = problem;
    }

    static <T> GregTechPreparedFacts<T> unavailable(String problem) {
        return new GregTechPreparedFacts<>(null, Objects.requireNonNull(problem, "缺口说明"));
    }

    static <T> GregTechPreparedFacts<T> prepare(String context, Factory<? extends T> factory) {
        try {
            return new GregTechPreparedFacts<>(Objects.requireNonNull(factory.prepare(), "固定事实"), null);
        } catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError failure) {
            return unavailable(context + GregTechAbi.expectedFailure(failure));
        }
    }

    /** 来源缺口原样传播；操作准备失败只影响派生结果，保留已成功的来源能力。 */
    <R> GregTechPreparedFacts<R> derive(String context, Derivation<? super T, ? extends R> factory) {
        if (problem != null) return unavailable(problem);
        return prepare(context, () -> factory.prepare(value));
    }

    T require() throws HostEncodingGap {
        if (problem != null) throw new HostEncodingGap(problem);
        return value;
    }
}
