package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechExoFoundryProfile;

/** 默认配置冷态的独立容量；原生容量getter会扫描结构，只核ABI。 */
final class GregTechExoFoundryCapacityFacts {
    private static final String UTILITY = "gregtech.api.util.GTUtility";
    private final GregTechExoFoundryFacts.Source source;
    private final Field tier, parallelScale;
    private final GregTechEnergyHatchFacts energy;
    private final Method voltageTier;

    GregTechExoFoundryCapacityFacts(Class<?> type, Object prototype) throws ReflectiveOperationException, IOException {
        if (!GregTechExoFoundryFacts.matches(prototype) || prototype.getClass() != type)
            throw GregTechExoFoundryFacts.gap("独立容量精确原型变化");
        source = new GregTechExoFoundryFacts.Source(prototype);
        method(type, "getMaxParallelRecipes", GregTechExoFoundryFacts.TYPE, int.class);
        // 此getter中层会removeIf清理原始能源舱列表，故只核ABI，不调用。
        method(type, "getMaxInputVoltage", GregTechExoFoundryFacts.PARENT, long.class);
        energy = new GregTechEnergyHatchFacts(type);
        voltageTier = staticMethod(nativeClass(UTILITY, type.getClassLoader()), "getTier", UTILITY, byte.class, long.class);
        tier = source.derived.get("tier");
        parallelScale = source.derived.get("parallelScaleAdj");
    }

    int expected(Object meta) throws IOException {
        source.registry.published("铸造厂独立容量");
        source.shape(meta);
        GregTechExoFoundryFacts.requireDefault(source.configuration(meta));
        source.requireCold(meta);
        Object data = read(source.data, meta);
        if (!GregTechExoFoundryProfile.Processing.coldTier((Integer) read(tier, data)))
            throw GregTechExoFoundryFacts.gap("独立容量首版只支持构造或失败结构的默认冷态");
        float scale = (Float) read(parallelScale, data);
        if (Float.floatToRawIntBits(scale) != Float.floatToRawIntBits(16.0F)
            || !Integer.valueOf(16).equals(read(source.derived.get("parallelScaleBase"), data))
            || !Integer.valueOf(0).equals(read(source.derived.get("parallelScaleAdditive"), data))
            || Float.floatToRawIntBits((Float) read(source.derived.get("parallelScaleMultiplier"), data)) != Float.floatToRawIntBits(1.0F))
            throw GregTechExoFoundryFacts.gap("独立容量并行缓存尚未归默认构造态");
        long voltage = energy.voltage(meta);
        int voltageLevel = ((Number) call(voltageTier, null, voltage)).intValue();
        // 先将FLOAT提升为double再floor/相乘，最后按原生d2i窄化，不钳成至少1。
        return (int) (Math.floor((double) scale) * (double) voltageLevel);
    }
}
