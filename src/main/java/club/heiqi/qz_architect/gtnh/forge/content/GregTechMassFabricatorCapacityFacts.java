package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Method;

/** 模式是正式配置；并行容量只按当前模式和电压结果派生，不保存为另一份配置。 */
final class GregTechMassFabricatorCapacityFacts {
    private static final String TYPE = "gtPlusPlus.xmod.gregtech.common.tileentities.machines.multi.production.MTEMassFabricator";
    private static final String UTILITY = "gregtech.api.util.GTUtility";
    private final Method machineMode, inputVoltage, voltageTier;

    GregTechMassFabricatorCapacityFacts(Class<?> type) throws ReflectiveOperationException, IOException {
        if (!TYPE.equals(type.getName())) throw gap("不是物质生成机精确叶类");
        machineMode = method(type, "getMachineMode", GregTechStandardControllerType.MULTI, int.class);
        inputVoltage = method(type, "getMaxInputVoltage", GregTechStandardControllerType.EXTENDED, long.class);
        Class<?> utility = nativeClass(UTILITY, type.getClassLoader());
        voltageTier = staticMethod(utility, "getTier", UTILITY, byte.class, long.class);
    }

    int expected(Object meta) throws IOException {
        int mode = ((Number) call(machineMode, meta)).intValue();
        if (mode == 1) return 64;
        if (mode != 0) throw gap("物质生成机模式超出0/1域");
        int tier = ((Number) call(voltageTier, null, ((Number) call(inputVoltage, meta)).longValue())).intValue();
        return 8 * Math.max(1, tier);
    }

    private static IOException gap(String reason) {
        return new club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap("GT物质生成机容量：" + reason);
    }
}
