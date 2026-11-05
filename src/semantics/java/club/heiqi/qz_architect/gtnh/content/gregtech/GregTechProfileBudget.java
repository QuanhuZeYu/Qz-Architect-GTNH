package club.heiqi.qz_architect.gtnh.content.gregtech;

/** 子费用包含扩展输出；Meta逐项累加，盖板以同族最多六次调用保守计量。 */
final class GregTechProfileBudget {
    private long bytes;
    private boolean unquoted;

    void include(long declared) {
        validate(declared);
        if (declared == -1) unquoted = true;
        else bytes = Math.addExact(bytes, declared);
    }

    void includeCover(long declared) {
        validate(declared);
        if (declared == -1) unquoted = true;
        else bytes = Math.max(bytes, Math.multiplyExact(6, declared));
    }

    private static void validate(long declared) {
        if (declared < -1) throw new IllegalArgumentException("GT profile工作区声明需要非负值或-1");
    }

    long maximumBytes() { return bytes; }

    boolean fullyQuoted() { return !unquoted; }
}
