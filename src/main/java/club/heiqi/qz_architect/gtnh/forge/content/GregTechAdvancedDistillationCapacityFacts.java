package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

/** 高度属于结构扫描缓存；只读现场结果派生容量，不保存为配置或重跑结构扫描。 */
final class GregTechAdvancedDistillationCapacityFacts {
    private static final String TYPE = "gtPlusPlus.xmod.gregtech.common.tileentities.machines.multi.processing.advanced.MTEAdvDistillationTower";
    private static final String UTILITY = "gregtech.api.util.GTUtility";
    private final Method machineMode, inputVoltage, voltageTier;
    private final Field height;

    GregTechAdvancedDistillationCapacityFacts(Class<?> type) throws ReflectiveOperationException, IOException {
        if (!TYPE.equals(type.getName())) throw gap("不是高级蒸馏精确叶类");
        machineMode = method(type, "getMachineMode", GregTechStandardControllerType.MULTI, int.class);
        inputVoltage = method(type, "getMaxInputVoltage", GregTechStandardControllerType.EXTENDED, long.class);
        Class<?> utility = nativeClass(UTILITY, type.getClassLoader());
        voltageTier = staticMethod(utility, "getTier", UTILITY, byte.class, long.class);
        height = type.getDeclaredField("mHeight");
        if (height.getType() != int.class || !Modifier.isProtected(height.getModifiers())
            || Modifier.isStatic(height.getModifiers()) || Modifier.isFinal(height.getModifiers()))
            throw gap("高度扫描缓存声明变化");
        height.setAccessible(true);
    }

    int expected(Object meta) throws IOException {
        int mode = ((Number) call(machineMode, meta)).intValue();
        if (mode == 0) return 12;
        if (mode != 1) throw gap("高级蒸馏模式超出0/1域");
        int currentHeight = ((Number) read(height, meta)).intValue();
        int tier = ((Number) call(voltageTier, null, ((Number) call(inputVoltage, meta)).longValue())).intValue();
        // 保留原生int加法、float除法、floor及窄化后再乘tier的顺序；扫描缓存不另设推测范围。
        return (int) (2D * Math.floor((currentHeight + 1) / 3F)) * tier;
    }

    private static IOException gap(String reason) {
        return new club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap("GT高级蒸馏容量：" + reason);
    }
}
