package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 电弧炉大小为原生结构扫描缓存；模式通过正常公开getter读取，事实推导不触发扫描或交互切换。 */
final class GregTechArcFurnaceCapacityFacts {
    private final Class<?> type;
    private final Field size;
    private final Method mode, inputVoltage, voltageTier;
    GregTechArcFurnaceCapacityFacts(Class<?> type) throws ReflectiveOperationException, IOException {
        this.type = type;
        if (!GregTechStandardControllerType.GTPP_ARC_FURNACE_LEGACY.type.equals(type.getName())) throw gap("精确类型变化");
        size = type.getDeclaredField("mSize");
        int flags = size.getModifiers();
        if (size.getType() != int.class || !Modifier.isPrivate(flags) || Modifier.isStatic(flags) || Modifier.isFinal(flags))
            throw gap("结构大小字段声明变化");
        size.setAccessible(true);
        mode = GregTechAbi.method(type, "getMachineMode", GregTechStandardControllerType.MULTI, int.class);
        inputVoltage = GregTechAbi.method(type, "getMaxInputVoltage", GregTechStandardControllerType.EXTENDED, long.class);
        String utility = "gregtech.api.util.GTUtility";
        voltageTier = GregTechAbi.staticMethod(GregTechAbi.nativeClass(utility, type.getClassLoader()), "getTier", utility, byte.class, long.class);
    }
    int expected(Object meta) throws IOException {
        if (meta == null || meta.getClass() != type) throw gap("现场精确类变化");
        int scannedSize = (Integer) GregTechAbi.read(size, meta);
        if (scannedSize != 0 && scannedSize != 3 && scannedSize != 5 && scannedSize != 7)
            throw gap("结构大小超出原生扫描域0/3/5/7：" + scannedSize);
        int selectedMode = (Integer) GregTechAbi.call(mode, meta);
        if (selectedMode < 0 || selectedMode > 1) throw gap("模式超出0/1：" + selectedMode);
        long voltage = (Long) GregTechAbi.call(inputVoltage, meta);
        // 原生getTier对低值（含负值）返回0，大于V[14]返回15；保留其纯读分级规则。
        int tier = (Byte) GregTechAbi.call(voltageTier, null, voltage);
        if (tier < 0 || tier > 15) throw gap("电压等级超出0..15：" + tier);
        // size门槛只限制交互nextMachineMode；恢复模式1不要求此刻已经扫描成7。
        return scannedSize * (selectedMode == 1 ? 8 : 1) * tier;
    }
    private static ForgeBlockContent.HostEncodingGap gap(String reason) {
        return new ForgeBlockContent.HostEncodingGap("GT电弧炉容量：" + reason);
    }
}
